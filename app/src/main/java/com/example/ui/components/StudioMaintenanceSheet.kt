package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.BackupFrequency
import com.example.ui.viewmodel.StudioUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudioMaintenanceSheet(
    uiState: StudioUiState,
    onDismiss: () -> Unit,
    onRecheckDb: () -> Unit,
    onSelectBackupFrequency: (BackupFrequency) -> Unit,
    onChooseSafFolder: () -> Unit,
    onClearSafFolder: () -> Unit,
    onRunBackupNow: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.studio_maintenance_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "阅迹 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · 三层本地防丢失保护",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("maintenance_sheet_close")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_cancel)
                    )
                }
            }

            // Section 1: Privacy & Lossless Upgrade Guarantee
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.studio_privacy_badge),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "无账号注册、无云端上传、不申请宽泛存储权限；藏书、金句与封面仅存于本机持久化沙盒目录。仅当你手动点击「立即同步微信读书」时，才会通过个人加密密钥直连微信读书官方接口。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                        )
                        Text(
                            text = "无损升级说明：每次发版均自动递增版本号并使用同一签名，直接覆盖安装即可自动保留全部藏书、金句、封面与已保存密钥，日常更新无需反复导出导入。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            // Section 2: Database Health Check
            MaintenanceCard(
                title = stringResource(R.string.section_data_health),
                trailing = {
                    TextButton(
                        onClick = onRecheckDb,
                        modifier = Modifier.testTag("studio_recheck_db_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("立即校验")
                    }
                }
            ) {
                val health = uiState.dbHealth
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (health.isHealthy) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = if (health.isHealthy) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = health.checkMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "持久化沙盒存储（清理系统缓存不会误删）· SQLite ${if (health.walEnabled) "WAL 模式" else "标准模式"} · ${if (health.syncFullEnabled) "synchronous=FULL 落盘保护" else "标准同步"} · VACUUM INTO 一致性快照",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "数据库体积：${formatBytesReadable(health.databaseSizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "本地封面：${health.coverFilesCount} 张（${formatBytesReadable(health.coverStorageBytes)}）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Section 3: Internal Auto-Snapshot & External SAF Folder
            MaintenanceCard(title = stringResource(R.string.section_auto_backup)) {
                Text(
                    text = "自动快照默认存于应用内部（滚动保留最近 5 份 JSON 与 3 份 ZIP），用于防止异常闪退或误删；如需卸载重装仍留在手机中，可绑定下方外部目录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackupFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = uiState.preferences.backupFrequency == freq,
                            onClick = { onSelectBackupFrequency(freq) },
                            label = { Text(freq.label) },
                            modifier = Modifier.testTag("backup_freq_${freq.name.lowercase()}")
                        )
                    }
                }

                val summary = uiState.backupSummary
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "内部快照库：JSON ${summary.jsonSnapshotCount}/5 份 · ZIP ${summary.zipArchiveCount}/3 份（共 ${formatBytesReadable(summary.totalBackupBytes)}）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "最近快照：${formatTimestampShort(summary.latestBackupTimestamp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val safLabel = uiState.preferences.safBackupFolderLabel
                        Text(
                            text = if (safLabel != null) {
                                "已绑定外部同步目录：$safLabel"
                            } else {
                                "外部同步目录：未指定（可通过系统 SAF 授权任意手机文件夹）"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (safLabel != null) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onChooseSafFolder,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("studio_choose_saf_folder_button")
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.preferences.safBackupTreeUri == null) "绑定外部目录" else "更换目录",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Button(
                        onClick = onRunBackupNow,
                        enabled = !uiState.isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("studio_run_backup_now_button")
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("立即快照", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (uiState.preferences.safBackupTreeUri != null) {
                    TextButton(
                        onClick = onClearSafFolder,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("解绑外部目录")
                    }
                }
            }

            // Section 4: Backup Format Comparison
            MaintenanceCard(title = "备份格式说明") {
                Text(
                    text = "• 全量 ZIP（换机首选）：包含完整 JSON 数据、本地自定义/同步封面图、每本书独立的 Markdown（可直接导入 Obsidian / Notion 永久阅读）及 SQLite 数据库一致性快照。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "• 仅导出 JSON（轻量纯文本）：仅含书目、评分、标签与金句文本，体积小、适合快速归档，但不包含本地封面图片。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MaintenanceCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                trailing?.invoke()
            }
            content()
        }
    }
}
