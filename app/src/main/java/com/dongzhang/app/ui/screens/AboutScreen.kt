package com.dongzhang.app.ui.screens

import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.dongzhang.app.ui.SyncUi
import com.dongzhang.app.ui.components.AppCard
import com.dongzhang.app.ui.components.PageHeader
import com.dongzhang.app.ui.components.SectionTitle
import com.dongzhang.app.ui.components.pageBottomInset
import com.dongzhang.app.ui.components.statusTopInset
import com.dongzhang.app.update.RemoteUpdate
import com.dongzhang.app.update.UpdateCheck

/**
 * 关于：版本、检查更新、隐私说明。
 *
 * 更新原本挂在「同步与备份」页里，但它和同步不是一回事——同步是搬数据，
 * 更新是搬安装包，只是都借了坚果云这条线。照课时簿拆成独立的「关于」页，
 * 从「设置 → 关于动账」进。
 */
@Composable
fun AboutScreen(
    syncUi: SyncUi,
    configured: Boolean,
    onBack: () -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: (RemoteUpdate) -> Unit,
    onPublishUpdate: (String) -> Unit,
    onRefreshPermission: () -> Unit,
    onOpenInstallPermission: () -> Unit,
) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val versionName = remember(ctx) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            }
            info.versionName ?: "—"
        }.getOrDefault("—")
    }

    // 从「安装未知应用」授权页回来时权限状态会变，回来就重读一次
    LifecycleResumeEffect(Unit) {
        onRefreshPermission()
        onPauseOrDispose { }
    }

    val available = syncUi.updateCheck as? UpdateCheck.Available
    val upToDate = syncUi.updateCheck as? UpdateCheck.UpToDate
    var showPublish by remember { mutableStateOf(false) }
    var publishNotes by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = statusTopInset(), bottom = pageBottomInset(24.dp))
    ) {
        PageHeader(
            title = "关于动账",
            sub = "版本 $versionName · 本地优先的运动与喝水记录",
            onBack = onBack,
        )

        // ============================== 版本与更新 ==============================
        SectionTitle(text = "版本与更新")
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "动账 v$versionName",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            syncUi.checkingUpdate -> "正在检查…"
                            available != null -> "有新版本 v${available.info.versionName}"
                            upToDate != null -> when (val remote = upToDate.remote) {
                                null -> "云端还没有发布过版本"
                                else -> if (remote.versionName == versionName) {
                                    "已是最新版本 · 云端 v${remote.versionName}"
                                } else {
                                    "云端 v${remote.versionName} · 本机更新，可发布覆盖"
                                }
                            }
                            syncUi.updateCheck is UpdateCheck.NotConfigured -> "配置坚果云后可检查更新"
                            else -> "更新包放在你自己的坚果云里"
                        },
                        fontSize = 12.sp,
                        color = if (available != null) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (syncUi.checkingUpdate) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    OutlinedButton(
                        onClick = onCheckUpdate,
                        enabled = !syncUi.updating,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                    ) { Text("检查更新", fontSize = 13.sp) }
                }
            }

            if (available != null) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Text(
                    "新版本 ${available.info.versionName}" +
                        if (available.info.size > 0) " · ${available.info.size / 1024} KB" else "",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                if (available.info.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        available.info.notes,
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (syncUi.updating) {
                    LinearProgressIndicator(
                        progress = { syncUi.updateProgress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "正在下载 ${(syncUi.updateProgress * 100).toInt()}%",
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    Button(
                        onClick = {
                            // 没给「安装未知应用」授权就先跳授权页，回来再点一次即可，不做静默失败
                            if (syncUi.canInstall) onInstallUpdate(available.info)
                            else onOpenInstallPermission()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (syncUi.canInstall) "下载并安装" else "先允许安装应用")
                    }
                }
            }

            syncUi.updateMessage?.let { message ->
                Spacer(Modifier.height(10.dp))
                Text(
                    message,
                    fontSize = 12.sp,
                    color = if (syncUi.updateOk) scheme.primary else scheme.error,
                )
            }
        }

        // ============================== 关于 ==============================
        SectionTitle(text = "关于")
        AppCard {
            AboutRow(
                title = "运动、喝水、体重，一本账",
                body = "记一笔只需要两下；喝水有独立的每日目标与提醒，不混进运动统计。",
            )
            Spacer(Modifier.height(10.dp))
            AboutRow(
                title = "数据不出你的口袋",
                body = "本地优先存储，配置坚果云后同步到你自己的网盘；备份可加口令加密。",
            )
            Spacer(Modifier.height(10.dp))
            AboutRow(
                title = "桌面小组件",
                body = "记一笔、最近记录、喝水三种组件，不打开 App 也能随手记。",
            )
        }

        SectionTitle(text = "隐私说明")
        AppCard {
            Text("隐私说明", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            Spacer(Modifier.height(6.dp))
            Text(
                "App 不收集任何个人信息，没有埋点、没有广告。唯一的网络请求是你自己配置的坚果云 WebDAV。",
                fontSize = 12.sp,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "账号与应用密码加密保存在本机，不会出现在任何日志里。",
                fontSize = 12.sp,
                color = scheme.onSurfaceVariant,
            )
        }

        // 自用分发：把「现在跑的这一版」传上去，另一台手机才有得更新。
        // 普通用户用不到，所以放在最后，且只出现在配了坚果云的机器上。
        if (configured) {
            SectionTitle(text = "分发", trailing = null)
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "把这一版发布到云端",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "上传本机正在运行的 v$versionName 到坚果云 update/，覆盖上一版；" +
                                "另一台手机「检查更新」就能拿到。",
                            fontSize = 11.5.sp,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { showPublish = true }, enabled = !syncUi.updating) {
                        if (syncUi.updating) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("发布", fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }

    if (showPublish) {
        AlertDialog(
            onDismissRequest = { showPublish = false },
            icon = { Icon(Icons.Rounded.Upload, contentDescription = null) },
            title = { Text("发布 v$versionName") },
            text = {
                Column {
                    Text(
                        "把本机正在运行的安装包传到坚果云 update/，会覆盖云端上一版。",
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = publishNotes,
                        onValueChange = { publishNotes = it },
                        label = { Text("更新说明（可选）") },
                        singleLine = false,
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showPublish = false
                    onPublishUpdate(publishNotes.trim())
                    publishNotes = ""
                }) { Text("发布") }
            },
            dismissButton = {
                TextButton(onClick = { showPublish = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun AboutRow(title: String, body: String) {
    Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(2.dp))
    Text(body, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
