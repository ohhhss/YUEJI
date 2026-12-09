package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserPreferences

private const val WEREAD_SKILL_KEY_URL = "https://weread.qq.com/r/weread-skills"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeReadSyncCard(
    preferences: UserPreferences,
    isSyncing: Boolean,
    syncStatusText: String?,
    isStudioBusy: Boolean,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onToggleSyncNotes: (Boolean) -> Unit,
    onToggleSyncCovers: (Boolean) -> Unit,
    onToggleIncludeSecret: (Boolean) -> Unit,
    onStartSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Auto-collapse key management & tutorial once a key is saved
    var showKeyManager by remember(preferences.hasWeReadApiKey) {
        mutableStateOf(!preferences.hasWeReadApiKey)
    }
    var isEditingKey by remember(preferences.hasWeReadApiKey) {
        mutableStateOf(!preferences.hasWeReadApiKey)
    }
    var keyDraft by remember { mutableStateOf("") }
    var showKeyPlaintext by remember { mutableStateOf(false) }

    fun submitDraft() {
        val cleaned = keyDraft.trim()
        if (cleaned.isNotEmpty()) {
            onSaveApiKey(cleaned)
            keyDraft = ""
            showKeyPlaintext = false
            isEditingKey = false
            showKeyManager = false
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header: Title + Status Pill + Expandable Key Manager Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudSync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.section_weread_sync),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (preferences.hasWeReadApiKey) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = if (preferences.hasWeReadApiKey) "已配置" else "未配置",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (preferences.hasWeReadApiKey) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (preferences.hasWeReadApiKey) {
                    TextButton(
                        onClick = { showKeyManager = !showKeyManager },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("weread_manage_key_toggle")
                    ) {
                        Text(
                            text = if (showKeyManager) "收起密钥" else "管理密钥",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = if (showKeyManager) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Collapsible Key Management & Acquisition Panel (auto-hidden when key is already saved)
            AnimatedVisibility(visible = !preferences.hasWeReadApiKey || showKeyManager) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (preferences.hasWeReadApiKey && !isEditingKey) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = preferences.weReadApiKeyPreview ?: "wrk-••••",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = { isEditingKey = true },
                                        enabled = !isSyncing,
                                        modifier = Modifier.testTag("weread_replace_key_button")
                                    ) {
                                        Text("更换")
                                    }
                                    TextButton(
                                        onClick = {
                                            onClearApiKey()
                                            isEditingKey = true
                                        },
                                        enabled = !isSyncing,
                                        modifier = Modifier.testTag("weread_clear_key_button")
                                    ) {
                                        Text("清除", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = keyDraft,
                                onValueChange = { keyDraft = it },
                                label = { Text("粘贴微信读书 API Key（wrk- 开头）") },
                                placeholder = { Text("wrk-xxxxxxxxxxxxxxxx") },
                                singleLine = true,
                                enabled = !isSyncing,
                                visualTransformation = if (showKeyPlaintext) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitDraft() }),
                                trailingIcon = {
                                    IconButton(onClick = { showKeyPlaintext = !showKeyPlaintext }) {
                                        Icon(
                                            imageVector = if (showKeyPlaintext) {
                                                Icons.Outlined.VisibilityOff
                                            } else {
                                                Icons.Outlined.Visibility
                                            },
                                            contentDescription = if (showKeyPlaintext) "隐藏密钥" else "显示密钥"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("weread_api_key_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (preferences.hasWeReadApiKey) {
                                    TextButton(
                                        onClick = {
                                            keyDraft = ""
                                            showKeyPlaintext = false
                                            isEditingKey = false
                                        }
                                    ) {
                                        Text(stringResource(R.string.action_cancel))
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                OutlinedButton(
                                    onClick = { submitDraft() },
                                    enabled = keyDraft.trim().isNotEmpty() && !isSyncing,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .testTag("weread_save_key_button")
                                ) {
                                    Text("加密保存", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        // Compact one-row key acquisition link (replaces lengthy tutorial block)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "本机加密存储，不随备份导出",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(WEREAD_SKILL_KEY_URL))
                                            )
                                        }.onFailure {
                                            copyUrlToClipboard(context, WEREAD_SKILL_KEY_URL)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("weread_open_portal_button")
                                ) {
                                    Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("获取密钥", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(
                                    onClick = { copyUrlToClipboard(context, WEREAD_SKILL_KEY_URL) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("weread_copy_url_button")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("复制", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Compact Sync Scope Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = preferences.weReadSyncNotes,
                    onClick = { onToggleSyncNotes(!preferences.weReadSyncNotes) },
                    enabled = !isSyncing,
                    label = { Text("划线与想法", style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("weread_opt_notes")
                )
                FilterChip(
                    selected = preferences.weReadSyncCovers,
                    onClick = { onToggleSyncCovers(!preferences.weReadSyncCovers) },
                    enabled = !isSyncing,
                    label = { Text("本地封面", style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("weread_opt_covers")
                )
                FilterChip(
                    selected = preferences.weReadIncludeSecretBooks,
                    onClick = { onToggleIncludeSecret(!preferences.weReadIncludeSecretBooks) },
                    enabled = !isSyncing,
                    label = { Text("私密书架", style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("weread_opt_secret")
                )
            }

            // Live Progress
            if (isSyncing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = syncStatusText ?: "正在同步微信读书数据…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Primary Sync Button
            Button(
                onClick = onStartSync,
                enabled = preferences.hasWeReadApiKey && !isSyncing && !isStudioBusy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("studio_weread_sync_button")
            ) {
                Icon(Icons.Outlined.CloudSync, contentDescription = null, Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSyncing) "同步进行中…" else stringResource(R.string.action_sync_weread),
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Last Sync Summary
            if (preferences.weReadLastSyncAt > 0L) {
                val summarySuffix = preferences.weReadLastSyncSummary?.let { " · $it" }.orEmpty()
                Text(
                    text = "上次同步：${formatTimestampShort(preferences.weReadLastSyncAt)}$summarySuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun copyUrlToClipboard(context: Context, url: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("WeRead Skill Portal", url))
    Toast.makeText(context, "已复制网址：$url", Toast.LENGTH_SHORT).show()
}
