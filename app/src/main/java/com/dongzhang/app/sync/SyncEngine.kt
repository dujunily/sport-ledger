package com.dongzhang.app.sync

import com.dongzhang.app.core.DavDirs
import com.dongzhang.app.data.ActivityDef
import com.dongzhang.app.data.AppSettings
import com.dongzhang.app.data.BodyGoal
import com.dongzhang.app.data.BodyMetric
import com.dongzhang.app.data.DongzhangDao
import com.dongzhang.app.data.Goal
import com.dongzhang.app.data.LogEntry
import com.dongzhang.app.data.SettingsStore
import com.dongzhang.app.data.SyncLogEntity
import com.dongzhang.app.data.SyncRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.abs

/**
 * 同步引擎：本地优先 + 记录级双向合并 + 乐观锁。
 *
 * 云端布局（目录 = 这是谁的数据，动账各记各的，不共享）：
 * ```
 * <目录>/manifest.json              谁最后写的、写了多少条
 * <目录>/data.json                  全量快照（gzip）
 * <目录>/backups/data-<时间戳>.json 覆盖前把旧版本存一份，最多 10 份
 * ```
 *
 * 与课时簿唯一的差别就是上面这个「目录」的含义：课时簿是一家人的同一本账，
 * 所有设备写同一个文件；动账是每个人写自己的目录，合并在**同一个人的多台设备之间**
 * 才有意义。合并算法、冲突判定、ETag 乐观锁、退避重试，两边完全一样。
 *
 * 任何时刻只允许一次同步在跑（Mutex）。
 */
class SyncEngine(
    private val dao: DongzhangDao,
    private val settings: SettingsStore,
) {

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val CONFLICT_WINDOW_MS = 5_000L
        const val MAX_BACKUPS = 10
        val CONFLICT_PREFIX = "[冲突副本] "
    }

    private val mutex = Mutex()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    /**
     * @param quiet 后台轮询专用：不把状态改成「同步中…」。
     *              失败仍然会亮出来 —— 离线、限流、密码错这些是该让用户知道的。
     */
    suspend fun sync(trigger: String, quiet: Boolean = false): SyncOutcome {
        val s = settings.current
        if (!s.syncOn || !configured(s)) {
            SyncStatusHolder.update { it.copy(phase = SyncPhase.NOT_CONFIGURED, message = "未配置坚果云账号") }
            return SyncOutcome.NotConfigured
        }
        if (!quiet) log("INFO", "开始同步（$trigger）")

        return mutex.withLock {
            if (!quiet) {
                SyncStatusHolder.update { it.copy(phase = SyncPhase.SYNCING, message = "同步中…") }
            }

            var outcome: SyncOutcome? = null
            var attempt = 0
            while (outcome == null) {
                attempt++
                val cur = settings.current
                try {
                    outcome = attemptSync(cur, trigger, quiet)
                } catch (e: CancellationException) {
                    SyncStatusHolder.update { it.copy(phase = SyncPhase.OFFLINE, message = "同步已取消") }
                    throw e
                } catch (e: DavAuthException) {
                    log("ERROR", "401 认证失败：应用密码错误")
                    outcome = fail(SyncPhase.AUTH_FAILED, "认证失败，请检查坚果云应用密码", false, cur.lastSyncAt)
                } catch (e: DavPreconditionException) {
                    if (attempt >= MAX_ATTEMPTS) {
                        // 说的是「写入被别的设备抢先」，不是账里出现了两份打架的数据。
                        // 挂 CONFLICT 会让人以为数据坏了——其实一条冲突都没有。
                        val why = "云端写入被其他设备抢先（412），已重试 $attempt 次。记录本身没有冲突，稍后自动再试。"
                        log("ERROR", "412 连续 $attempt 次，本轮放弃")
                        SyncStatusHolder.update { it.copy(phase = SyncPhase.SERVER_ERROR, message = why) }
                        outcome = SyncOutcome.Failure(SyncPhase.SERVER_ERROR, why, true)
                    } else {
                        log("WARN", "412 冲突，重新拉取远端（第 $attempt 次重试）")
                        delay(400L * attempt)
                    }
                } catch (e: DavSpaceException) {
                    log("ERROR", "507 空间不足")
                    outcome = fail(SyncPhase.SPACE_FULL, "坚果云空间不足，请清理", false, cur.lastSyncAt)
                } catch (e: DavUpgradeException) {
                    log("ERROR", "远端 schemaVersion=${e.remoteVersion} 高于本机")
                    outcome = fail(SyncPhase.UPGRADE_REQUIRED, "云端数据由更新版本写入，请升级 App", false, cur.lastSyncAt)
                } catch (e: DavDecryptException) {
                    log("ERROR", "备份解密失败：${e.message}")
                    outcome = fail(SyncPhase.SERVER_ERROR, e.message ?: "备份解密失败", false, cur.lastSyncAt)
                } catch (e: DavServerException) {
                    // 503 基本是限流（同一账号请求太密），不是数据有问题
                    val why = when (e.code) {
                        503 -> "坚果云临时限流（503）：请求太密，几分钟后自动再试。这期间照常记在本机。"
                        502, 504 -> "坚果云网关超时（${e.code}），稍后自动再试。"
                        else -> "坚果云服务暂时不可用（${e.code}）"
                    }
                    log("ERROR", "服务端异常 ${e.code}")
                    outcome = fail(SyncPhase.SERVER_ERROR, why, true, cur.lastSyncAt)
                } catch (e: IOException) {
                    log("WARN", "网络异常：${e.javaClass.simpleName}")
                    outcome = fail(SyncPhase.OFFLINE, "网络不可用，稍后自动重试", true, cur.lastSyncAt)
                } catch (e: Exception) {
                    log("ERROR", "同步失败：${e.javaClass.simpleName}")
                    outcome = fail(SyncPhase.SERVER_ERROR, e.message ?: "同步失败", true, cur.lastSyncAt)
                }
            }
            outcome ?: SyncOutcome.Failure(SyncPhase.SERVER_ERROR, "未知错误", true)
        }
    }

    private fun configured(s: AppSettings): Boolean = s.syncUser.isNotBlank() && s.syncPass.isNotBlank()

    private suspend fun fail(
        phase: SyncPhase,
        message: String,
        retryable: Boolean,
        lastSyncAt: Long,
    ): SyncOutcome.Failure {
        val pending = runCatching { dirtyCount(lastSyncAt) }.getOrDefault(0)
        SyncStatusHolder.update { it.copy(phase = phase, message = message, pendingCount = pending) }
        return SyncOutcome.Failure(phase, message, retryable)
    }

    // ------------------------------------------------------------------ 单轮

    private suspend fun attemptSync(s: AppSettings, trigger: String, quiet: Boolean): SyncOutcome {
        val cfg = DavConfig(s.syncUrl, s.syncUser, s.syncPass, folderOf(s))
        val session = DavClient.openSession(cfg)
        val syncStart = System.currentTimeMillis()
        val rootUrl = session.collectionUrl()

        var listing = session.propfind(rootUrl, depth = 1)
        if (listing.code == 404) {
            // 远端目录没了（被人删了或换目录了），重建一次
            log("WARN", "远端目录不见了，重新创建")
            session.ensureDirectories()
            listing = session.propfind(rootUrl, depth = 1)
        }
        when {
            listing.code == 401 || listing.code == 403 -> throw DavAuthException()
            listing.code == 507 -> throw DavSpaceException()
            listing.code >= 500 -> throw DavServerException(listing.code)
        }

        val manifestUrl = session.fileUrl(DavClient.MANIFEST)

        val remoteManifest = session.get(manifestUrl)?.let { bytes ->
            runCatching { json.decodeFromString<Manifest>(bytes.decodeToString()) }.getOrNull()
        }
        if (remoteManifest != null && remoteManifest.schemaVersion > SCHEMA_VERSION) {
            throw DavUpgradeException(remoteManifest.schemaVersion)
        }

        // 云端这份是谁写的：同一个人换设备时，界面上会显示「另一台设备 · 5 分钟前」
        if (remoteManifest != null && remoteManifest.lastDeviceId.isNotBlank() &&
            remoteManifest.lastDeviceId != deviceIdOf(s)
        ) {
            settings.updateRemotePeer(
                remoteManifest.lastDeviceName.ifBlank { "另一台设备" },
                remoteManifest.lastWriteAt,
            )
        }

        // 加密开着就优先找 data.enc；没开就找 data.json。两个名字都认，
        // 这样中途开关加密也能读到对方那份，不至于把旧备份当成空数据。
        val preferredName =
            if (s.backupEncrypted && s.backupPassphrase.isNotBlank()) DavClient.DATA_ENC else DavClient.DATA
        val existing = listing.entries.firstOrNull {
            !it.isCollection && (it.name == DavClient.DATA || it.name == DavClient.DATA_ENC)
        }
        val dataName = existing?.name ?: preferredName
        val dataUrl = session.fileUrl(dataName)
        val dirtyBefore = dirtyCount(s.lastSyncAt)
        val remoteUnchanged = existing != null &&
            remoteManifest != null &&
            remoteManifest.lastWriteAt <= s.lastSyncAt

        if (remoteUnchanged && dirtyBefore == 0) {
            settings.updateSyncResult(s.lastSyncAt, existing?.etag, s.syncConflict)
            if (!quiet) log("INFO", "跳过：远端未变化且本地无改动")
            SyncStatusHolder.update {
                it.copy(
                    phase = SyncPhase.SYNCED,
                    pendingCount = 0,
                    lastSuccessAt = s.lastSyncAt,
                    conflictCount = s.syncConflict,
                    message = "已是最新",
                )
            }
            return SyncOutcome.Fresh
        }

        // ---- 拉远端全量 ----
        val oldBytes = if (existing != null) {
            val (code, body) = session.getWithCode(dataUrl)
            when {
                code == 401 || code == 403 -> throw DavAuthException()
                code == 507 -> throw DavSpaceException()
                code >= 500 -> throw DavServerException(code)
            }
            body
        } else null
        val remoteSnapshot = oldBytes?.takeIf { it.isNotEmpty() }?.let { decodeSnapshot(it, s) }
            ?: DongzhangSnapshot()

        // ---- 本地全量（含墓碑）----
        val localSnapshot = readLocalSnapshot(s)

        // ---- 逐表合并 ----
        val now = System.currentTimeMillis()
        var conflicts = 0

        val (mActivities, c1) = mergeTable(
            localSnapshot.activities, remoteSnapshot.activities, s.lastSyncAt,
            newId = { "act-" + UUID.randomUUID().toString().take(8) },
            toConflictCopy = { a, id -> a.copy(id = id, name = CONFLICT_PREFIX + a.name, updatedAt = now, deleted = false) },
            normalize = { it.copy(id = "", updatedAt = 0L, createdAt = 0L, sortOrder = 0) },
        )
        conflicts += c1

        val (mLogs, c2) = mergeTable(
            localSnapshot.logs, remoteSnapshot.logs, s.lastSyncAt,
            newId = { "log-" + UUID.randomUUID().toString().take(8) },
            // 记录就是个数，两份打架时留一份就够，再造一条副本只会让统计重复计算
            toConflictCopy = null,
            normalize = { it.copy(id = "", updatedAt = 0L) },
        )
        conflicts += c2

        val (mGoals, c3) = mergeTable(
            localSnapshot.goals, remoteSnapshot.goals, s.lastSyncAt,
            newId = { "" },
            // 主键是 activityId，造不出副本，赢者通吃
            toConflictCopy = null,
            normalize = { it.copy(updatedAt = 0L) },
        )
        conflicts += c3

        val (mMetrics, c4) = mergeTable(
            localSnapshot.bodyMetrics, remoteSnapshot.bodyMetrics, s.lastSyncAt,
            newId = { "bm-" + UUID.randomUUID().toString().take(8) },
            toConflictCopy = null,
            normalize = { it.copy(id = "", updatedAt = 0L) },
        )
        conflicts += c4

        val (mBodyGoal, c5) = mergeTable(
            localSnapshot.bodyGoal, remoteSnapshot.bodyGoal, s.lastSyncAt,
            newId = { "1" },
            toConflictCopy = null,
            normalize = { it.copy(updatedAt = 0L) },
        )
        conflicts += c5

        // ---- 落库（同步期间用户的新改动不会被覆盖）----
        applyTable(localSnapshot.activities, mActivities) { dao.upsertActivities(it) }
        applyTable(localSnapshot.logs, mLogs) { dao.upsertLogs(it) }
        applyTable(localSnapshot.goals, mGoals) { dao.upsertGoals(it) }
        applyTable(localSnapshot.bodyMetrics, mMetrics) { dao.upsertMetrics(it) }
        applyTable(localSnapshot.bodyGoal, mBodyGoal) { dao.upsertBodyGoals(it) }

        val merged = DongzhangSnapshot(
            schemaVersion = SCHEMA_VERSION,
            exportedAt = now,
            deviceId = deviceIdOf(s),
            activities = mActivities,
            logs = mLogs,
            goals = mGoals,
            bodyMetrics = mMetrics,
            bodyGoal = mBodyGoal,
        )

        // 覆盖前把远端旧版本留一份
        backupPreviousVersion(session, oldBytes)

        // ---- 上传：先写 .tmp 再正式写，带 If-Match 乐观锁 ----
        val payload = encodeSnapshot(merged, s)
        val tmpUrl = session.fileUrl("$dataName.tmp")
        runCatching { session.put(tmpUrl, payload) }

        var putResult = session.put(
            dataUrl,
            payload,
            ifMatch = existing?.etag,
            ifNoneMatch = existing == null,
        )
        // 坚果云对 PUT + If-None-Match: * 会直接回 412，哪怕文件根本不存在。
        // 于是「云端是空的、第一次上传」被当成冲突，三轮重试全 412。
        // 先确认远端到底有没有：真没有就无条件写。
        if (existing == null && putResult.code == 412) {
            if (session.stat(dataUrl) == null) {
                putResult = session.put(dataUrl, payload)
            }
        }
        // 云端文件还在、ETag 也没变却回 412：说明它不认我们带的 If-Match。
        // 死磕重试永远失败，直接无条件写一次；真并发时 ETag 会变，仍走重试去合并。
        if (putResult.code == 412 && existing != null) {
            val latest = session.stat(dataUrl)?.etag
            if (latest != null && latest == existing.etag) {
                putResult = session.put(dataUrl, payload)
            }
        }
        when {
            putResult.code == 401 || putResult.code == 403 -> throw DavAuthException()
            putResult.code == 412 -> throw DavPreconditionException()
            putResult.code == 507 -> throw DavSpaceException()
            putResult.code >= 500 -> throw DavServerException(putResult.code)
            !putResult.ok -> throw DavServerException(putResult.code)
        }
        runCatching { session.delete(tmpUrl) }

        // 加密开关切换后清掉另一份数据文件：云端只留当前模式那一份，
        // 不然明文 data.json 一直躺在服务端，加密就成了摆设
        val otherName = if (dataName == DavClient.DATA) DavClient.DATA_ENC else DavClient.DATA
        if (listing.entries.any { it.name == otherName }) {
            runCatching { session.delete(session.fileUrl(otherName)) }
        }

        val newEtag = putResult.etag ?: session.stat(dataUrl)?.etag
        val manifest = Manifest(
            schemaVersion = SCHEMA_VERSION,
            lastDeviceId = deviceIdOf(s),
            lastDeviceName = settings.deviceName,
            lastWriteAt = now,
            dataEtag = newEtag,
            recordCount = merged.recordCount,
        )
        val mPut = session.put(manifestUrl, json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
        if (mPut.code == 401 || mPut.code == 403) throw DavAuthException()

        settings.updateSyncResult(syncStart, newEtag, conflicts)
        if (conflicts > 0) log("WARN", "同步成功，发现 $conflicts 条冲突副本")
        else log("INFO", "同步成功，云端 ${merged.recordCount} 条")

        val remaining = dirtyCount(syncStart)
        SyncStatusHolder.update {
            it.copy(
                phase = if (conflicts > 0) SyncPhase.CONFLICT else SyncPhase.SYNCED,
                pendingCount = remaining,
                lastSuccessAt = now,
                conflictCount = conflicts,
                message = when {
                    conflicts > 0 -> "发现 $conflicts 条同步冲突"
                    remaining > 0 -> "已同步，还有 $remaining 条待上传"
                    else -> "已同步 ${merged.recordCount} 条"
                },
            )
        }
        return SyncOutcome.Success
    }

    private fun deviceIdOf(s: AppSettings): String = settings.deviceId

    /** 老版本只存了单层目录，这里统一成「总目录/手机名称」 */
    private fun folderOf(s: AppSettings): String =
        s.syncDir.ifBlank { DavDirs.pathFor(s.syncPhone.ifBlank { DavDirs.DEFAULT }) }

    // ------------------------------------------------------------------ 合并

    /**
     * 记录级双向合并。规则：
     * - 一边有一边没有 → 直接补进来（删掉的那边靠墓碑表达，所以「没有」不等于「删了」）
     * - 两边都有 → updatedAt 新的赢
     * - 两边都自上次同步后改过、时间又几乎同时、内容还不一样 → 真的冲突，留副本
     *
     * 「两边都真的改过」这个判断不能省：只看时间窗的话，另一端单方面的改动被拉过来时
     * 也会凭空多出一条「[冲突副本]」垃圾数据。
     */
    private fun <T : SyncRecord> mergeTable(
        local: List<T>,
        remote: List<T>,
        lastSyncAt: Long,
        newId: () -> String,
        toConflictCopy: ((T, String) -> T)?,
        normalize: (T) -> T,
    ): Pair<List<T>, Int> {
        val localById = local.associateBy { it.syncId }
        val remoteById = remote.associateBy { it.syncId }
        val merged = LinkedHashMap<String, T>()
        var conflicts = 0

        for (id in localById.keys + remoteById.keys) {
            val l = localById[id]
            val r = remoteById[id]
            when {
                l != null && r != null -> {
                    val localWins = l.syncUpdatedAt >= r.syncUpdatedAt
                    val winner = if (localWins) l else r
                    val loser = if (localWins) r else l
                    merged[id] = winner
                    val sameContent = normalize(l) == normalize(r)
                    val concurrent = abs(l.syncUpdatedAt - r.syncUpdatedAt) < CONFLICT_WINDOW_MS
                    val bothChanged = l.syncUpdatedAt > lastSyncAt && r.syncUpdatedAt > lastSyncAt
                    if (!sameContent && concurrent && bothChanged && toConflictCopy != null) {
                        val copyId = newId()
                        if (copyId.isNotBlank() && !merged.containsKey(copyId)) {
                            merged[copyId] = toConflictCopy.invoke(loser, copyId)
                            conflicts++
                        }
                    }
                }
                l != null -> merged[id] = l
                r != null -> merged[id] = r
            }
        }
        return merged.values.toList() to conflicts
    }

    private suspend fun <T : SyncRecord> applyTable(
        currentLocal: List<T>,
        merged: List<T>,
        upsert: suspend (List<T>) -> Unit,
    ) {
        val byId = currentLocal.associateBy { it.syncId }
        val toWrite = merged.filter { rec ->
            val cur = byId[rec.syncId]
            when {
                cur == null -> true
                // 本机比合并结果还新：说明是同步过程中用户刚改的，不能覆盖
                cur.syncUpdatedAt > rec.syncUpdatedAt -> false
                else -> cur != rec
            }
        }
        if (toWrite.isNotEmpty()) upsert(toWrite)
    }

    // ------------------------------------------------------------------ 备份

    private suspend fun backupPreviousVersion(session: DavClient.DavSession, oldBytes: ByteArray?) {
        if (oldBytes == null || oldBytes.isEmpty()) return
        runCatching {
            val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").format(LocalDateTime.now())
            session.put(
                session.collectionUrl(DavClient.BACKUPS, "data-$stamp.json", trailingSlash = false),
                oldBytes,
            )
            val backups = session.propfind(session.collectionUrl(DavClient.BACKUPS), depth = 1)
                .entries.filter { !it.isCollection && it.name.startsWith("data-") }
                .sortedByDescending { it.name }
            backups.drop(MAX_BACKUPS).forEach { e ->
                runCatching {
                    session.delete(session.collectionUrl(DavClient.BACKUPS, e.name, trailingSlash = false))
                }
            }
        }
    }

    // ------------------------------------------------------------------ 编解码

    private fun encodeSnapshot(snapshot: DongzhangSnapshot, s: AppSettings): ByteArray {
        val raw = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val gzipped = gzip(raw)
        return if (s.backupEncrypted && s.backupPassphrase.isNotBlank()) {
            BackupCrypto.encrypt(gzipped, s.backupPassphrase)
        } else {
            gzipped
        }
    }

    private fun decodeSnapshot(bytes: ByteArray, s: AppSettings): DongzhangSnapshot {
        var data = bytes
        if (BackupCrypto.looksEncrypted(data)) {
            if (s.backupPassphrase.isBlank()) {
                throw DavDecryptException("远端数据已加密，请先在同步设置里填写备份口令")
            }
            data = try {
                BackupCrypto.decrypt(data, s.backupPassphrase)
            } catch (e: Exception) {
                // 口令不对时 GCM 校验tag失败，只会抛一个裸的 AEADBadTagException
                throw DavDecryptException("备份解密失败：口令可能不对")
            }
        }
        if (isGzip(data)) data = gunzip(data)
        return json.decodeFromString(data.decodeToString())
    }

    private fun isGzip(b: ByteArray): Boolean = b.size > 2 && b[0] == 0x1F.toByte() && b[1] == 0x8B.toByte()

    private fun gzip(b: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(b) }
        return out.toByteArray()
    }

    private fun gunzip(b: ByteArray): ByteArray =
        GZIPInputStream(ByteArrayInputStream(b)).use { it.readBytes() }

    // ------------------------------------------------------------------ 本地

    suspend fun readLocalSnapshot(s: AppSettings): DongzhangSnapshot = DongzhangSnapshot(
        schemaVersion = SCHEMA_VERSION,
        exportedAt = System.currentTimeMillis(),
        deviceId = settings.deviceId,
        activities = dao.activitiesForSync(),
        logs = dao.logsAllOnce(),
        goals = dao.goalsForSync(),
        bodyMetrics = dao.metricsAllOnce(),
        bodyGoal = dao.bodyGoalForSync(),
    )

    suspend fun dirtyCount(since: Long): Int =
        dao.countDirtyActivities(since) +
            dao.countDirtyLogs(since) +
            dao.countDirtyGoals(since) +
            dao.countDirtyMetrics(since) +
            dao.countDirtyBodyGoal(since)

    /** 同步日志只落本机（详情页展示 + 排障），写失败不影响同步本身 */
    private suspend fun log(level: String, message: String) {
        runCatching {
            dao.insertSyncLog(SyncLogEntity(at = System.currentTimeMillis(), level = level, message = message))
            dao.trimSyncLogs()
        }
    }
}
