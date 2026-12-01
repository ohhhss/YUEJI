package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header + Status Pill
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
                }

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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "使用微信读书官方 Skill API Key，一键把你的书架、阅读状态、划线金句与个人想法无损合并到本地书房（不覆盖你手写的评分、读后感与自定义封面）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Key acquisition helper row
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "如何获取 API Key（wrk- 开头）：",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "访问 weread.qq.com/r/weread-skills 登录微信读书获取个人密钥。密钥仅在本机安全加密保存，绝不随导出备份泄露。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(WEREAD_SKILL_KEY_URL))
                                    )
                                }.onFailure {
                                    copyUrlToClipboard(context, WEREAD_SKILL_KEY_URL)
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("weread_open_portal_button")
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("打开获取页", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(
                            onClick = { copyUrlToClipboard(context, WEREAD_SKILL_KEY_URL) },
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("weread_copy_url_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("复制网址", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Key status or input box
            if (preferences.hasWeReadApiKey && !isEditingKey) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "当前密钥：${preferences.weReadApiKeyPreview ?: "wrk-••••"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                }
            } else {
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    label = { Text("粘贴微信读书 API Key") },
                    placeholder = { Text("例如：wrk-xxxxxxxxxxxxxxxx") },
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
                        IconButton(
                            onClick = { showKeyPlaintext = !showKeyPlaintext }
                        ) {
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
                            .height(42.dp)
                            .testTag("weread_save_key_button")
                    ) {
                        Text("加密保存密钥", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Sync Options
            Text(
                text = "同步范围",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = preferences.weReadSyncNotes,
                    onClick = { onToggleSyncNotes(!preferences.weReadSyncNotes) },
                    enabled = !isSyncing,
                    label = { Text("同步划线与想法") },
                    modifier = Modifier.testTag("weread_opt_notes")
                )
                FilterChip(
                    selected = preferences.weReadSyncCovers,
                    onClick = { onToggleSyncCovers(!preferences.weReadSyncCovers) },
                    enabled = !isSyncing,
                    label = { Text("同步本地封面图") },
                    modifier = Modifier.testTag("weread_opt_covers")
                )
                FilterChip(
                    selected = preferences.weReadIncludeSecretBooks,
                    onClick = { onToggleIncludeSecret(!preferences.weReadIncludeSecretBooks) },
                    enabled = !isSyncing,
                    label = { Text("包含私密书架") },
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
