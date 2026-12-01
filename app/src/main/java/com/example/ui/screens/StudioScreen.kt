package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BackupFrequency
import com.example.data.model.CoverOrientation
import com.example.data.model.ImportMode
import com.example.data.model.ImportPreview
import com.example.data.model.ShelfLayoutMode
import com.example.data.model.ThemeMode
import com.example.ui.components.EditorialHairlineDivider
import com.example.ui.components.WeReadSyncCard
import com.example.ui.components.formatBytesReadable
import com.example.ui.components.formatTimestampShort
import com.example.ui.viewmodel.StudioUiState
import com.example.ui.viewmodel.YueJiViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    uiState: StudioUiState,
    viewModel: YueJiViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    fun currentExportStamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.exportFullZipToUri(uri)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportJsonToUri(uri)
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val fileName = resolveDisplayName(context, uri)
            viewModel.inspectImportUri(uri, fileName)
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            val label = treeUri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "已授权文件夹" } ?: "已授权文件夹"
            viewModel.bindSafBackupFolder(treeUri, label)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.studio_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "数据主权完全归你，三层本地防丢失保护",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (uiState.isBusy) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // Privacy Pledge Banner
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.studio_privacy_badge),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "无账号注册、无云端上传、不申请宽泛存储权限；藏书与金句仅存于本机持久化沙盒目录。仅当你手动点击「立即同步微信读书」时，才会使用你的个人加密密钥直连微信读书官方接口。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // WeRead Official Skill API Gateway Sync
            item {
                WeReadSyncCard(
                    preferences = uiState.preferences,
                    isSyncing = uiState.isWeReadSyncing,
                    syncStatusText = uiState.weReadSyncStatusText,
                    isStudioBusy = uiState.isBusy,
                    onSaveApiKey = { viewModel.saveWeReadApiKey(it) },
                    onClearApiKey = { viewModel.clearWeReadApiKey() },
                    onToggleSyncNotes = { viewModel.setWeReadSyncNotes(it) },
                    onToggleSyncCovers = { viewModel.setWeReadSyncCovers(it) },
                    onToggleIncludeSecret = { viewModel.setWeReadIncludeSecretBooks(it) },
                    onStartSync = { viewModel.syncFromWeRead() }
                )
            }

            // Appearance & Defaults
            item {
                StudioSectionCard(title = stringResource(R.string.section_appearance)) {
                    Text(
                        text = "主题基调",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.preferences.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    EditorialHairlineDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        text = "默认纯色封面排版",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CoverOrientation.entries.forEach { orient ->
                            FilterChip(
                                selected = uiState.preferences.defaultCoverOrientation == orient,
                                onClick = { viewModel.setDefaultCoverOrientation(orient) },
                                label = { Text(orient.label) }
                            )
                        }
                    }

                    Text(
                        text = "默认书架视图",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShelfLayoutMode.entries.forEach { layout ->
                            FilterChip(
                                selected = uiState.preferences.shelfLayoutMode == layout,
                                onClick = { viewModel.setShelfLayoutMode(layout) },
                                label = { Text(layout.label) }
                            )
                        }
                    }
                }
            }

            // Layer 1: SQLite WAL + Integrity Health
            item {
                StudioSectionCard(
                    title = "第一层 · ${stringResource(R.string.section_data_health)}",
                    trailing = {
                        TextButton(
                            onClick = { viewModel.refreshSystemDiagnostics() },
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
                        text = "存储机制：持久化沙盒目录（清理系统缓存不会误删）· SQLite ${if (health.walEnabled) "WAL 模式" else "标准模式"} · ${if (health.syncFullEnabled) "synchronous=FULL 落盘保护" else "标准同步"} · 备份使用 VACUUM INTO 一致性快照",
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
                            text = "本地图片封面：${health.coverFilesCount} 张（${formatBytesReadable(health.coverStorageBytes)}）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Layer 2: Auto Backup with Retention Pruning + Optional SAF Folder
            item {
                StudioSectionCard(title = "第二层 · ${stringResource(R.string.section_auto_backup)}") {
                    Text(
                        text = "自动快照频率（自动清理旧档，保留最近 5 份 JSON 与 3 份 ZIP）",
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
                                onClick = { viewModel.setBackupFrequency(freq) },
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
                                text = "内部安全备份库：JSON ${summary.jsonSnapshotCount}/5 份 · ZIP ${summary.zipArchiveCount}/3 份（共 ${formatBytesReadable(summary.totalBackupBytes)}）",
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
                                    "外部同步目录：未指定（可选通过系统 SAF 授权任意手机文件夹）"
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
                            onClick = { safFolderLauncher.launch(null) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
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
                            onClick = { viewModel.runManualBackupSnapshotNow() },
                            enabled = !uiState.isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("studio_run_backup_now_button")
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("立即快照", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (uiState.preferences.safBackupTreeUri != null) {
                        TextButton(
                            onClick = { viewModel.clearSafBackupFolder() },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("解绑外部目录")
                        }
                    }
                }
            }

            // Layer 3: Dual-Track Export (JSON + Markdown ZIP) & Lossless Import
            item {
                StudioSectionCard(title = "第三层 · ${stringResource(R.string.section_manual_transfer)}") {
                    Text(
                        text = "全量 ZIP 档案同时包含机器可读的 JSON（用于无损导入）、每本书独立的 Markdown（可直接导入 Obsidian / Notion / Bear 永久阅读）以及 SQLite 一致性快照。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { exportZipLauncher.launch("阅迹全量备份_${currentExportStamp()}.zip") },
                        enabled = !uiState.isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("studio_export_zip_button")
                    ) {
                        Icon(Icons.Outlined.Archive, contentDescription = null, Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_export_zip), fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { viewModel.prepareBackupForSystemShare() },
                        enabled = !uiState.isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("studio_share_backup_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_share_backup))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportJsonLauncher.launch("阅迹数据_${currentExportStamp()}.json") },
                            enabled = !uiState.isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("studio_export_json_button")
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("仅导出 JSON", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                importFileLauncher.launch(
                                    arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")
                                )
                            },
                            enabled = !uiState.isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("studio_import_backup_button")
                        ) {
                            Icon(Icons.Outlined.FileUpload, contentDescription = null, Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("导入 JSON / ZIP", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    val preview = uiState.pendingImportPreview
    if (preview != null) {
        ImportPreviewDialog(
            preview = preview,
            onDismiss = { viewModel.dismissImportPreview() },
            onConfirm = { mode -> viewModel.confirmImport(mode) }
        )
    }
}

@Composable
private fun StudioSectionCard(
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

@Composable
private fun ImportPreviewDialog(
    preview: ImportPreview,
    onDismiss: () -> Unit,
    onConfirm: (ImportMode) -> Unit
) {
    var selectedMode by remember { mutableStateOf(ImportMode.MERGE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("确认导入备份", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "文件：${preview.sourceName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            text = "解析到 ${preview.bookCount} 本书目 · ${preview.quoteCount} 条金句",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (preview.hasCoverImages) {
                            Text(
                                text = "包含自定义本地封面图，将一并恢复",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        preview.exportedAt?.let { ts ->
                            Text(
                                text = "备份时间：${formatTimestampShort(ts)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                ImportMode.entries.forEach { mode ->
                    val selected = selectedMode == mode
                    Surface(
                        onClick = { selectedMode = mode },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            width = if (selected) 1.2.dp else 0.7.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                modifier = Modifier.testTag("import_confirm_button")
            ) {
                Text("开始导入")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "backup_file"
}
