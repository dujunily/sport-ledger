package com.dongzhang.app.core

/**
 * 云端目录规则。
 *
 * 整体布局（和课时簿一个思路：软件目录固定，不需要用户填）：
 * ```
 * /dongzhang/                  ← 动账的总目录，写死，界面上不出现输入框
 *     <手机名称>/              ← 用户唯一要填的东西，代表「这是谁的数据」
 *         manifest.json
 *         data.json
 *         backups/
 *     update/                  ← 更新包，公共的，不按人分
 * ```
 *
 * 为什么按手机名称分目录而不是共用一个文件：课时簿是全家共享同一本账，
 * 所有设备抢同一个 data.json；动账是各记各的，共用一个文件会把别人的记录混进来。
 * 同一个人换手机时，两台机器填同一个名称，就走同一套合并。
 */
object DavDirs {

    /** 软件总目录，固定不变 */
    const val ROOT = "dongzhang"

    const val DEFAULT = "dongzhang"

    private val ILLEGAL = Regex("""[/\\:*?"<>|]+""")

    /** 清洗单个目录名：非法字符换成连字符，空值回落 */
    fun sanitize(raw: String): String {
        val s = raw.trim().replace(ILLEGAL, "-").trim('-', '.').take(40)
        return s.ifBlank { DEFAULT }
    }

    /** 这台机器的数据目录：总目录 + 手机名称 */
    fun pathFor(phone: String): String = "$ROOT/${sanitize(phone)}"

    /** 界面上显示的云端路径，让人知道数据落在哪 */
    fun displayFor(phone: String): String = "/$ROOT/${sanitize(phone)}/"

    /**
     * 没填过手机名称时的建议值。
     *
     * 优先用用户在系统里给手机起的名字（「设置 → 关于手机 → 设备名称」），
     * 退回机型名。机型是给工厂看的代号（M2102K1AC / 23116PN5BC），
     * 拿它当目录名，用户在坚果云里认不出哪个文件夹是自己的。
     */
    fun suggest(ctx: android.content.Context? = null): String {
        ctx?.let {
            val named = runCatching {
                android.provider.Settings.Global.getString(it.contentResolver, "device_name")
            }.getOrNull()
            if (!named.isNullOrBlank()) return sanitize(named)
        }
        return android.os.Build.MODEL?.takeIf { it.isNotBlank() }?.let { sanitize(it) } ?: DEFAULT
    }
}
