package com.dongzhang.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dongzhang.app.core.DavDirs
import com.dongzhang.app.core.T
import com.dongzhang.app.sync.SyncPhase
import com.dongzhang.app.sync.SyncStatus
import com.dongzhang.app.ui.AppUiState
import com.dongzhang.app.ui.SyncUi
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.CardDivider
import com.dongzhang.app.ui.components.PageHeader
import com.dongzhang.app.ui.components.SectionTitle
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.statusTopInset
import com.dongzhang.app.ui.theme.LocalExtendedColors

/**
 * 同步与备份。界面与操作逻辑完全照课时簿，除了「家庭共享」：
 * 课时簿是一家人的同一本账，所有设备抢同一个文件；动账各记各的，
 * 手机名称决定这台机器的数据落在云端哪个目录。
 *
 * 页面结构（与课时簿「同步与备份」一一对应）：
 * - 坚果云同步：账号行收起/展开、立即同步、仅 Wi-Fi 同步、同步详情入口
 * - 这台手机：手机名称（= 云端目录名）+ 保存名字
 * - 备份加密：AES-GCM 口令加密（可选）
 * - 其他：导出 / 断开坚果云（检查更新独立到「关于」页，它和同步不是一回事）
 */
@Composable
fun SyncScreen(
    state: AppUiState,
    syncUi: SyncUi,
    syncStatus: SyncStatus,
    onBack: () -> Unit,
    onSaveAccount: (user: String, pass: String, phone: String) -> Unit,
    onSavePhone: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onSetBackupEncryption: (Boolean, String) -> Unit,
    onOpenSyncDetail: () -> Unit,
    onExport: () -> Unit,
    onSignOut: () -> Unit,
) {
    val s = state.settings
    val ext = LocalExtendedColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    val configured = s.syncOn && s.syncUser.isNotBlank() && s.syncPass.isNotBlank()

    // 账号配好并且没在报认证错误时就收起来，只留邮箱；要改再点「修改」。
    // 认证失败时强制展开 —— 那时候用户唯一想做的就是去改密码。
    val accountReady = configured && syncStatus.phase != SyncPhase.AUTH_FAILED
    var editingAccount by remember(accountReady) { mutableStateOf(!accountReady) }

    var user by remember(s.syncUser) { mutableStateOf(s.syncUser) }
    var pass by remember(s.syncPass) { mutableStateOf(s.syncPass) }
    var passVisible by remember { mutableStateOf(false) }
    var phone by remember(s.syncPhone) {
        mutableStateOf(s.syncPhone.ifBlank { DavDirs.suggest() })
    }
    var passphrase by remember(s.backupPassphrase) { mutableStateOf(s.backupPassphrase) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = statusTopInset(), bottom = pageBottomInset(24.dp))
    ) {
        PageHeader(
            title = "同步与备份",
            sub = "坚果云账号与备份加密",
            onBack = onBack,
        )

        // ============================== 坚果云同步 ==============================
        SectionTitle(text = "坚果云同步")
        AppCard {
            if (accountReady && !editingAccount) {
                // ---------------- 收起态：邮箱 + 连接状态 + 修改 ----------------
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(ext.successContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.CloudSync,
                            contentDescription = null,
                            tint = ext.success,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            s.syncUser,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        Text(
                            connectSubtitle(s.lastSyncAt, syncStatus),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { editingAccount = true }) { Text("修改") }
                }
            } else {
                // ---------------- 展开态：填账号 / 改密码 ----------------
                if (syncStatus.phase == SyncPhase.AUTH_FAILED) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.dangerContainer)
                            .padding(12.dp),
                    ) {
                        Text(
                            "认证失败（401）",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = ext.danger,
                        )
                        Text(
                            "坚果云 WebDAV 必须使用「应用密码」，不是登录密码。",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                DavField("坚果云账号", user, "you@example.com", KeyboardType.Email) { user = it }
                Spacer(Modifier.height(10.dp))
                PasswordField(pass, passVisible, { pass = it }) { passVisible = !passVisible }
                Text(
                    "应用密码在坚果云网页端「账户信息 → 安全选项」里生成，不是登录密码。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )

                if (!configured) {
                    // 还没配过号才在这里填手机名称；配好之后改名走「这台手机」
                    Spacer(Modifier.height(10.dp))
                    DavField("手机名称", phone, DavDirs.suggest(), KeyboardType.Text) { phone = it }
                    Text(
                        "云端目录固定为 ${DavDirs.displayFor(phone)}，不用填。",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            onSaveAccount(user, pass, phone)
                            keyboard?.hide()
                        },
                        enabled = !syncUi.verifying,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        if (syncUi.verifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (syncUi.verifying) "连接中…" else "保存并连接", maxLines = 1)
                    }
                    if (accountReady) {
                        OutlinedButton(
                            onClick = {
                                // 取消要连输入框一起还原，否则下次「同步」会把改了一半的邮箱存进去
                                user = s.syncUser
                                pass = s.syncPass
                                editingAccount = false
                                keyboard?.hide()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) { Text("取消", maxLines = 1) }
                    }
                }
                syncUi.testResult?.let { r ->
                    Spacer(Modifier.height(10.dp))
                    NoticeRow(r, syncUi.testOk)
                }
            }

            if (configured) {
                CardDivider(startIndent = 0.dp, endIndent = 0.dp)
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("立即同步", fontSize = 14.sp)
                        Text(
                            text = "上次成功：${
                                if (s.lastSyncAt > 0) T.relative(s.lastSyncAt) else "从未同步"
                            }",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = syncStatus.phase != SyncPhase.SYNCING,
                        modifier = Modifier.heightIn(min = 44.dp),
                    ) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (syncStatus.phase == SyncPhase.SYNCING) "同步中…" else "同步")
                    }
                }

                // 顶部状态说不清卡在哪一步；失败原因写在这里，
                // 免得「同步冲突」看起来像是账里真的有两份数据打起来了
                if (syncStatus.phase != SyncPhase.SYNCED && syncStatus.phase != SyncPhase.SYNCING &&
                    syncStatus.message.isNotBlank()
                ) {
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.warningContainer)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = syncStatus.message,
                            fontSize = 12.sp,
                            color = ext.warning,
                        )
                        if (syncStatus.pendingCount > 0) {
                            Text(
                                text = "本机还有 ${syncStatus.pendingCount} 条改动没传上去，下次同步会继续。",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "云端第一次是空的：第一次同步会把本机这份传上去；换手机时填同一个名字，数据自动接上。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("仅 Wi-Fi 同步", fontSize = 14.sp)
                        Text(
                            "后台每 6 小时同步一次，开启后只在 Wi-Fi 下进行",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = s.syncWifiOnly, onCheckedChange = onSetWifiOnly)
                }
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = onOpenSyncDetail,
                    contentPadding = PaddingValues(0.dp),
                ) { Text("查看同步详情与日志 →") }
            }
        }

        // ============================== 这台手机 ==============================
        SectionTitle(text = "这台手机")
        AppCard {
            DavField("这台手机的名字", phone, DavDirs.suggest(), KeyboardType.Text) { phone = it }
            Text(
                "改名 = 换云端目录：数据改放到 ${DavDirs.displayFor(phone)}，旧目录的内容还留在云上，不会丢。",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (s.remoteName.isBlank()) {
                            "云端暂时没有别的设备写入"
                        } else {
                            "云端最后由「${s.remoteName}」写入"
                        },
                        fontSize = 14.sp,
                    )
                    Text(
                        text = if (s.remoteAt > 0) {
                            T.relative(s.remoteAt) + " · 打开 App 会自动拉取"
                        } else {
                            "同一名字的多台设备共用一个目录，这里会显示对方最近一次同步时间"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val changed = phone.trim().isNotBlank() && phone.trim() != s.syncPhone
                OutlinedButton(
                    onClick = {
                        onSavePhone(phone.trim())
                        keyboard?.hide()
                    },
                    enabled = changed,
                    modifier = Modifier.heightIn(min = 44.dp),
                ) { Text("保存名字") }
            }
        }

        // ============================== 备份加密 ==============================
        SectionTitle(text = "备份加密", trailing = { Text("默认关闭", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) })
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "开启后 data.enc 用口令加密（AES-GCM）",
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = s.backupEncrypted,
                    onCheckedChange = { onSetBackupEncryption(it, passphrase) },
                )
            }
            Text(
                text = "提示：坚果云服务端能看到未加密文件的内容，加密仅在你主动开启后生效。" +
                    "口令不会上传，忘记口令将无法恢复远端数据。",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (s.backupEncrypted) {
                Spacer(Modifier.height(10.dp))
                PasswordField(passphrase, false, { passphrase = it }) { }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onSetBackupEncryption(true, passphrase)
                        keyboard?.hide()
                    },
                    enabled = passphrase.trim().isNotBlank(),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) { Text("保存口令") }
            }
        }
        // ============================== 其他 ==============================
        SectionTitle(text = "其他")
        AppCard(contentPadding = PaddingValues(0.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExport)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "导出 JSON 到本地",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text("›", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CardDivider(startIndent = 16.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSignOut)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("断开坚果云", fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
            }
        }

        syncUi.notice?.let { n ->
            Spacer(Modifier.height(12.dp))
            NoticeRow(n, syncUi.noticeOk)
        }

        Spacer(Modifier.height(24.dp))
    }
}

/** 收起态那一行下面的状态说明：说清「通没通、上次什么时候」，而不是只写「已连接」 */
private fun connectSubtitle(lastSyncAt: Long, status: SyncStatus): String = when {
    status.phase == SyncPhase.SYNCING -> "正在同步…"
    status.phase == SyncPhase.AUTH_FAILED -> "上次同步没成功，点「修改」检查应用密码"
    lastSyncAt > 0 -> "已连接 · 上次成功 ${T.relative(lastSyncAt)}"
    else -> "已配置，还没完成第一次同步"
}

/** 同步状态的中文短语，同步详情页也用 */
internal fun syncLabel(s: SyncStatus): String = when (s.phase) {
    SyncPhase.SYNCING -> "同步中"
    SyncPhase.SYNCED -> "已同步"
    SyncPhase.OFFLINE -> "离线，稍后自动重试"
    SyncPhase.AUTH_FAILED -> "账号或应用密码不对"
    SyncPhase.SPACE_FULL -> "坚果云空间不足"
    SyncPhase.UPGRADE_REQUIRED -> "云端数据版本更高，请升级"
    SyncPhase.SERVER_ERROR -> "云端暂时不可用"
    SyncPhase.CONFLICT -> "有 ${s.conflictCount} 条冲突"
    SyncPhase.NOT_CONFIGURED -> "未配置"
}

@Composable
internal fun KeyValueRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            k,
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp),
        )
        Text(v, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun NoticeRow(text: String, ok: Boolean) {
    val ext = LocalExtendedColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (ok) ext.successContainer else ext.dangerContainer)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            fontSize = 12.sp,
            color = if (ok) ext.success else ext.danger,
        )
    }
}

/** 单行输入框，和 App 里其它地方的长相一致 */
@Composable
internal fun DavField(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    onChange: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
internal fun PasswordField(
    value: String,
    visible: Boolean,
    onChange: (String) -> Unit,
    onToggle: (() -> Unit)? = null,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        textStyle = TextStyle(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { inner() }
                if (onToggle != null) {
                    IconButton(onClick = onToggle, modifier = Modifier.size(36.dp)) {
                        Icon(
                            if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "显示密码",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
    )
}
