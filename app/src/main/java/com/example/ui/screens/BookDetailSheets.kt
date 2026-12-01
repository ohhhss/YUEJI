package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BookRecord
import com.example.data.model.CoverOrientation
import com.example.data.model.CoverType
import com.example.data.model.QuoteRecord
import com.example.data.model.WebNovelPresets
import com.example.ui.components.BookCoverView
import com.example.ui.components.CoverColorSelector
import com.example.ui.components.EditorialHairlineDivider
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverCustomizeSheet(
    book: BookRecord,
    currentCoverFile: File?,
    onDismiss: () -> Unit,
    onApplySolidCover: (colorKey: String, orientation: CoverOrientation) -> Unit,
    onPickPhotoUri: (Uri) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var colorKey by remember(book.coverColorKey) { mutableStateOf(book.coverColorKey) }
    var orientation by remember(book.coverOrientation) { mutableStateOf(book.coverOrientation) }
    var previewSolid by remember(book.coverType) { mutableStateOf(book.coverType == CoverType.SOLID) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickPhotoUri(uri)
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "自定义书籍封面",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "纯色版式更轻盈私密，也可随时上传本地图片",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                BookCoverView(
                    title = book.title,
                    author = book.author,
                    platform = book.platform,
                    coverType = if (previewSolid) CoverType.SOLID else book.coverType,
                    coverColorKey = colorKey,
                    coverOrientation = orientation,
                    imageModel = if (previewSolid) null else currentCoverFile,
                    modifier = Modifier.width(120.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CoverOrientation.entries.forEach { orient ->
                    FilterChip(
                        selected = previewSolid && orientation == orient,
                        onClick = {
                            previewSolid = true
                            orientation = orient
                        },
                        label = { Text(orient.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            CoverColorSelector(
                selectedKey = colorKey,
                onSelect = { key ->
                    colorKey = key
                    previewSolid = true
                }
            )

            EditorialHairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cover_sheet_pick_photo")
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("上传相册图")
                }
                Button(
                    onClick = {
                        onApplySolidCover(colorKey, orientation)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cover_sheet_save_solid")
                ) {
                    Text("使用纯色封面", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TagManagerSheet(
    currentTags: List<String>,
    onDismiss: () -> Unit,
    onSaveTags: (List<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTags by remember(currentTags) { mutableStateOf(currentTags) }
    var customInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "管理网文标签",
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
                }
            }

            // Custom tag input row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { customInput = it },
                    placeholder = { Text("输入自定义标签，如：克苏鲁、男主疯批…") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tag_custom_input")
                )
                Button(
                    onClick = {
                        val cleaned = customInput.trim().removePrefix("#")
                        if (cleaned.isNotEmpty() && cleaned !in selectedTags) {
                            selectedTags = selectedTags + cleaned
                        }
                        customInput = ""
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("tag_custom_add_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "添加标签")
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val allPresets = remember { WebNovelPresets.tagGroups.flatMap { it.second }.toSet() }
                val customSelected = selectedTags.filter { it !in allPresets }
                if (customSelected.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "已添加的自定义标签",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            customSelected.forEach { tag ->
                                FilterChip(
                                    selected = true,
                                    onClick = { selectedTags = selectedTags - tag },
                                    label = { Text("#$tag") }
                                )
                            }
                        }
                    }
                }

                WebNovelPresets.tagGroups.forEach { (groupName, groupTags) ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = groupName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            groupTags.forEach { tag ->
                                val isSelected = tag in selectedTags
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedTags = if (isSelected) {
                                            selectedTags - tag
                                        } else {
                                            selectedTags + tag
                                        }
                                    },
                                    label = { Text(tag) }
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSaveTags(selectedTags)
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("tag_manager_save_button")
            ) {
                Text("保存标签（已选 ${selectedTags.size} 个）", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteEditorSheet(
    existingQuote: QuoteRecord?,
    initialClipboardText: String? = null,
    onDismiss: () -> Unit,
    onSave: (content: String, chapterRef: String, thought: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current

    var content by remember(existingQuote, initialClipboardText) {
        mutableStateOf(existingQuote?.content ?: initialClipboardText.orEmpty())
    }
    var chapterRef by remember(existingQuote) { mutableStateOf(existingQuote?.chapterRef.orEmpty()) }
    var thought by remember(existingQuote) { mutableStateOf(existingQuote?.thought.orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingQuote == null) "摘录金句" else "编辑金句",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text?.trim()
                            if (!pasted.isNullOrBlank()) {
                                content = pasted
                            }
                        },
                        modifier = Modifier.testTag("quote_paste_clipboard_button")
                    ) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_paste_quote))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
                    }
                }
            }

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                placeholder = { Text(stringResource(R.string.hint_quote_content)) },
                minLines = 3,
                maxLines = 7,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quote_content_input")
            )

            OutlinedTextField(
                value = chapterRef,
                onValueChange = { chapterRef = it },
                placeholder = { Text(stringResource(R.string.hint_quote_chapter)) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = thought,
                onValueChange = { thought = it },
                placeholder = { Text(stringResource(R.string.hint_quote_thought)) },
                maxLines = 3,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (content.isNotBlank()) {
                        onSave(content.trim(), chapterRef.trim(), thought.trim())
                        onDismiss()
                    }
                },
                enabled = content.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("quote_save_button")
            ) {
                Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun BookMetaEditDialog(
    book: BookRecord,
    onDismiss: () -> Unit,
    onConfirm: (title: String, author: String, platform: String) -> Unit
) {
    var title by remember(book.title) { mutableStateOf(book.title) }
    var author by remember(book.author) { mutableStateOf(book.author) }
    var platform by remember(book.platform) { mutableStateOf(book.platform) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑书目信息", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("书名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("作者") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = platform,
                    onValueChange = { platform = it },
                    label = { Text("来源平台") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onConfirm(title.trim(), author.trim(), platform.trim().ifBlank { "其他" })
                        onDismiss()
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
