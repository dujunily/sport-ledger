package com.dongzhang.app.sync

import com.dongzhang.app.core.DavDirs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 坚果云 WebDAV 配置。
 * 密码不是登录密码，是网页版「账户信息 → 安全选项 → 添加应用」生成的**应用密码**。
 */
data class DavConfig(
    val baseUrl: String = DEFAULT_URL,
    val user: String = "",
    val pass: String = "",
    /**
     * 云端数据目录，**只占一层**，代表「这是谁的数据」。
     *
     * 动账和课时簿在这儿分道扬镳：课时簿是一家人的同一本账，所有设备抢同一个文件；
     * 动账是各记各的，同一个坚果云账号下谁填了哪个目录，那个目录就是他自己的数据，
     * 别人不会写进来，也不会被别人覆盖。所以它必须能改，不能写死。
     */
    val dir: String = DavDirs.DEFAULT,
) {
    val configured: Boolean get() = user.isNotBlank() && pass.isNotBlank()

    /** 清洗后的实际目录名，空值/非法字符都已处理 */
    val folder: String get() = DavDirs.sanitize(dir)

    /** 拆分后的路径段，交给 HttpUrl 逐段拼（自动处理中文转义） */
    val segments: List<String> get() = folder.split('/').filter { it.isNotBlank() }

    fun baseHttpUrl(): HttpUrl = (baseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }).toHttpUrl()

    companion object {
        const val DEFAULT_URL = "https://dav.jianguoyun.com/dav/"
    }
}

// ------------------------------------------------------------------ 异常
// 分门别类是为了让上层能说人话：401 是密码错、507 是空间满、412 是别人抢先写了，
// 这些给用户看的提示完全不同，不能都糊成「同步失败」。

class DavAuthException : IOException("认证失败：请使用坚果云「应用密码」而不是登录密码")
class DavPreconditionException : IOException("远端已被其他设备修改（412）")
class DavSpaceException : IOException("坚果云空间不足，请清理（507）")
class DavServerException(val code: Int) : IOException("坚果云服务异常（$code）")
class DavUpgradeException(val remoteVersion: Int) : IOException("远端数据版本 $remoteVersion 高于本机")

/** 远端数据是加密的但本机没有口令（或口令不对）：这不是网络问题，重试也不会好 */
class DavDecryptException(message: String) : IOException(message)

/** 兼容旧调用方：所有 WebDAV 异常都能被一个 catch 兜住 */
open class DavException(val code: Int, message: String) : IOException(message)

data class DavEntry(
    val name: String,
    val isCollection: Boolean,
    val etag: String?,
    val lastModified: Long,
    val size: Long,
)

data class DavPropfind(
    val code: Int,
    val entries: List<DavEntry>,
) {
    val ok: Boolean get() = code == 207
}

data class DavResponse(
    val code: Int,
    val etag: String? = null,
) {
    val ok: Boolean get() = code in 200..299
}

/**
 * 坚果云 WebDAV 客户端。
 * 只用 OkHttp 手写 PROPFIND / MKCOL / PUT / GET / DELETE，不引整套 dav 库——
 * 这里只跟坚果云一家打交道，行为可控。
 *
 * 踩坑约定（都是真机上一头撞出来的，别改回去）：
 * - MKCOL 返回 405 表示「目录已存在」，必须当成功处理
 * - PUT 带 If-Match 做乐观锁，412 表示别的设备刚写过，要重新拉取合并
 * - **ETag 必须原样透传**：坚果云返回的是弱校验器 `W/"..."`，
 *   去掉引号再拼回去会导致每次 PUT 都 412，界面上表现为「同步冲突」
 * - 507 是空间不足，401 是应用密码错（不是登录密码）
 */
object DavClient {

    const val MANIFEST = "manifest.json"
    const val DATA = "data.json"
    /** 备份加密开启后的数据文件名：明文 data.json 会在下一轮被清掉 */
    const val DATA_ENC = "data.enc"
    const val BACKUPS = "backups"
    /** 更新包目录。固定不随数据目录变：更新包是公共的，不按人分 */
    const val UPDATE = "update"

    private const val PROPFIND_BODY = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:">
  <d:prop>
    <d:getetag/>
    <d:getlastmodified/>
    <d:getcontentlength/>
    <d:resourcetype/>
  </d:prop>
</d:propfind>"""

    private val xmlType = "application/xml; charset=utf-8".toMediaType()
    private val binType = "application/octet-stream".toMediaType()

    private val httpDateFormats = listOf(
        DateTimeFormatter.RFC_1123_DATE_TIME,
        DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US),
    )

    fun openSession(cfg: DavConfig): DavSession {
        val credential = Credentials.basic(cfg.user, cfg.pass, Charsets.UTF_8)
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                // 预置 Basic Auth，省掉一次 401 往返
                chain.proceed(
                    chain.request().newBuilder()
                        .header("Authorization", credential)
                        .header("User-Agent", "Dongzhang/1.0 (Android)")
                        .build()
                )
            }
            .build()
        return DavSession(client, cfg.baseHttpUrl(), cfg.segments)
    }

    class DavSession(
        private val client: OkHttpClient,
        private val base: HttpUrl,
        private val rootSegments: List<String>,
    ) {

        fun collectionUrl(vararg extra: String, trailingSlash: Boolean = true): HttpUrl {
            var b = base.newBuilder()
            rootSegments.forEach { b = b.addPathSegment(it) }
            extra.filter { it.isNotBlank() }.forEach { b = b.addPathSegment(it) }
            if (trailingSlash) b = b.addPathSegment("")
            return b.build()
        }

        fun fileUrl(name: String): HttpUrl = collectionUrl(name, trailingSlash = false)

        /**
         * 更新包在**固定公共目录**下：`<软件总目录>/update/`。
         * 不跟个人数据目录走 —— 更新包是所有设备共用同一份，按人分开就得每人传一份。
         */
        fun updateDirUrl(): HttpUrl =
            base.newBuilder()
                .addPathSegment(DavDirs.ROOT)
                .addPathSegment(UPDATE)
                .addPathSegment("")
                .build()

        fun updateUrl(name: String): HttpUrl =
            base.newBuilder()
                .addPathSegment(DavDirs.ROOT)
                .addPathSegment(UPDATE)
                .addPathSegment(name)
                .build()

        suspend fun propfind(url: HttpUrl, depth: Int = 1): DavPropfind = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(url)
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(xmlType))
                .header("Depth", depth.toString())
                .build()
            client.newCall(req).execute().use { r ->
                val bytes = r.body?.bytes()
                if (r.code != 207 || bytes == null) DavPropfind(r.code, emptyList())
                else parsePropfind(bytes)
            }
        }

        suspend fun stat(url: HttpUrl): DavEntry? = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(url)
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(xmlType))
                .header("Depth", "0")
                .build()
            client.newCall(req).execute().use { r ->
                if (r.code != 207) return@withContext null
                val bytes = r.body?.bytes() ?: return@withContext null
                parsePropfind(bytes).entries.firstOrNull()
            }
        }

        /** 目录已存在（405）视为成功 */
        suspend fun mkcol(url: HttpUrl): Int = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).method("MKCOL", null).build()).execute().use { it.code }
        }

        suspend fun ensureDirectories() {
            mkcol(collectionUrl())
            mkcol(collectionUrl(BACKUPS))
        }

        suspend fun get(url: HttpUrl): ByteArray? = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { r ->
                if (r.code == 200) r.body?.bytes() else null
            }
        }

        suspend fun getWithCode(url: HttpUrl): Pair<Int, ByteArray?> = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { r ->
                r.code to r.body?.bytes()
            }
        }

        /**
         * 流式下载到文件，边下边回调进度。
         * 更新包是十几 MB 的 APK，一次性读进内存也行，但拿不到进度条，弱网下像卡死。
         */
        suspend fun getToFile(
            url: HttpUrl,
            target: File,
            onProgress: (done: Long, total: Long) -> Unit = { _, _ -> },
        ): Int = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { r ->
                if (r.code != 200) return@withContext r.code
                val body = r.body ?: return@withContext 0
                val total = body.contentLength()
                target.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    target.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            done += n
                            onProgress(done, total)
                        }
                        out.flush()
                    }
                }
                r.code
            }
        }

        suspend fun put(
            url: HttpUrl,
            bytes: ByteArray,
            ifMatch: String? = null,
            ifNoneMatch: Boolean = false,
        ): DavResponse = withContext(Dispatchers.IO) {
            val b = Request.Builder().url(url).put(bytes.toRequestBody(binType))
            // 原样带上，别去引号：坚果云给的是弱校验器 W/"..."
            ifMatch?.let { b.header("If-Match", it) }
            if (ifNoneMatch) b.header("If-None-Match", "*")
            client.newCall(b.build()).execute().use { r ->
                DavResponse(code = r.code, etag = r.header("ETag")?.trim())
            }
        }

        suspend fun delete(url: HttpUrl): Int = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).delete().build()).execute().use { it.code }
        }

        /** 连通性测试：对根目录做一次 Depth:0 的 PROPFIND，坚果云正常返回 207 */
        suspend fun testConnection(): Int = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(base)
                .method("PROPFIND", PROPFIND_BODY.toRequestBody(xmlType))
                .header("Depth", "0")
                .build()
            client.newCall(req).execute().use { it.code }
        }

        private fun parsePropfind(bytes: ByteArray): DavPropfind {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
            val parser = factory.newPullParser()
            parser.setInput(ByteArrayInputStream(bytes), null)

            val entries = mutableListOf<DavEntry>()
            var inResponse = false
            var current = ""
            var href: String? = null
            var isCollection = false
            var etag: String? = null
            var lastModified = 0L
            var size = 0L

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "response" -> {
                            inResponse = true
                            href = null; isCollection = false; etag = null
                            lastModified = 0L; size = 0L
                        }
                        "collection" -> isCollection = true
                        "href" -> current = "href"
                        "getetag" -> current = "etag"
                        "getlastmodified" -> current = "lastmod"
                        "getcontentlength" -> current = "size"
                    }
                    XmlPullParser.TEXT -> {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            when (current) {
                                "href" -> if (inResponse && href == null) href = text
                                "etag" -> etag = text.trim()
                                "lastmod" -> lastModified = parseHttpDate(text)
                                "size" -> size = text.toLongOrNull() ?: 0L
                            }
                            current = ""
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "response" && inResponse) {
                            val raw = href
                            if (raw != null) {
                                val name = raw.trimEnd('/').substringAfterLast('/').let { decode(it) }
                                entries += DavEntry(name, isCollection, etag, lastModified, size)
                            }
                            inResponse = false
                        }
                        current = ""
                    }
                }
                event = parser.next()
            }
            return DavPropfind(207, entries)
        }

        private fun decode(v: String): String = runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault(v)

        private fun parseHttpDate(raw: String?): Long {
            if (raw.isNullOrBlank()) return 0L
            for (f in httpDateFormats) {
                runCatching { return ZonedDateTime.parse(raw, f).toInstant().toEpochMilli() }
            }
            return 0L
        }
    }
}
