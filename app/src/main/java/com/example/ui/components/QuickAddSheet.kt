package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.data.model.CoverOrientation
import com.example.data.model.CoverType
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import com.example.data.model.WebNovelPresets
import com.example.ui.theme.CoverColorPalette
import com.example.ui.viewmodel.ScreenshotImportUiState
import java.io.File

/**
 * Progressive Quick Entry Sheet:
 * - State-driven dynamic evaluations (想看/在读/已读完/弃文)
 * - Directly visible note box (为什么期待 / 追更感受 / 读后感 / 具体难看在哪里)
 * - Directly visible Quote input with one-tap clipboard paste
 * - Selectable record date for accurate reading timeline logging
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddBookSheet(
    defaultCoverOrientation: CoverOrientation,
    screenshotImportState: ScreenshotImportUiState = ScreenshotImportUiState(),
    onScanScreenshot: (Uri) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        author: String,
        platform: String,
        status: ReadingStatus,
        statusEvaluation: StatusEvaluation,
        stateNote: String,
        initialQuote: String,
        recordDate: Long,
        coverType: CoverType,
        coverColorKey: String,
        coverOrientation: CoverOrientation,
        pickedPhotoUri: Uri?,
        croppedCoverFile: File?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current

    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf(WebNovelPresets.platforms.first()) }
    var customPlatform by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(ReadingStatus.FINISHED) }
    var statusEvaluation by remember { mutableStateOf(ReadingStatus.FINISHED.defaultEvaluation()) }
    var stateNote by remember { mutableStateOf("") }
    var initialQuote by remember { mutableStateOf("") }
    var recordDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var coverType by remember { mutableStateOf(CoverType.SOLID) }
    var coverColorKey by remember { mutableStateOf(CoverColorPalette.random().key) }
    var coverOrientation by remember { mutableStateOf(defaultCoverOrientation) }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var croppedCoverFile by remember { mutableStateOf<File?>(null) }
    var showCoverOptions by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }
    var lastAppliedDraftVersion by remember { mutableLongStateOf(0L) }

    LaunchedEffect(screenshotImportState.draftVersion) {
        val draft = screenshotImportState.draft ?: return@LaunchedEffect
        if (screenshotImportState.draftVersion <= lastAppliedDraftVersion) return@LaunchedEffect
        lastAppliedDraftVersion = screenshotImportState.draftVersion
        if (draft.title.isNotBlank()) {
            title = draft.title
            titleError = false
        }
        if (draft.author.isNotBlank()) {
            author = draft.author
        }
        if (draft.croppedCoverFile != null) {
            croppedCoverFile = draft.croppedCoverFile
            pickedPhotoUri = null
            coverType = CoverType.IMAGE
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            croppedCoverFile = null
            coverType = CoverType.IMAGE
        }
    }

    val screenshotPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onScanScreenshot(uri)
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.quick_add_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "切换阅读状态自动匹配评价，读后感与金句也可直接填写",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("quick_add_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_cancel)
                    )
                }
            }

            // Offline Screenshot Auto-Recognition Strip (Title + Author + Auto-Cropped Cover)
            Surface(
                onClick = {
                    if (!screenshotImportState.isRecognizing) {
                        screenshotPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                },
                enabled = !screenshotImportState.isRecognizing,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("quick_add_scan_screenshot_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DocumentScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_scan_screenshot),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        val subText = when {
                            screenshotImportState.isRecognizing -> stringResource(R.string.status_scanning_screenshot)
                            !screenshotImportState.draft?.feedbackMessage.isNullOrBlank() ->
                                screenshotImportState.draft?.feedbackMessage.orEmpty()
                            else -> stringResource(R.string.subtitle_scan_screenshot)
                        }
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f)
                        )
                    }
                    if (screenshotImportState.isRecognizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = if (screenshotImportState.draftVersion > 0L) "重选截图" else "选截图",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Live miniature cover + Title & Author row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BookCoverView(
                        title = title.ifBlank { "书名预览" },
                        author = author,
                        platform = if (selectedPlatform == "其他" && customPlatform.isNotBlank()) {
                            customPlatform
                        } else selectedPlatform,
                        coverType = coverType,
                        coverColorKey = coverColorKey,
                        coverOrientation = coverOrientation,
                        imageModel = pickedPhotoUri ?: croppedCoverFile,
                        compact = true,
                        modifier = Modifier.width(86.dp)
                    )
                    TextButton(
                        onClick = { showCoverOptions = !showCoverOptions },
                        modifier = Modifier.testTag("quick_add_toggle_cover_options")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showCoverOptions) "收起封面" else "换封面",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            if (titleError && it.isNotBlank()) titleError = false
                        },
                        label = { Text(stringResource(R.string.label_book_title)) },
                        placeholder = { Text(stringResource(R.string.hint_book_title)) },
                        isError = titleError,
                        supportingText = if (titleError) {
                            { Text(stringResource(R.string.error_title_required)) }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_add_title_input")
                    )
                    OutlinedTextField(
                        value = author,
                        onValueChange = { author = it },
                        label = { Text(stringResource(R.string.label_author)) },
                        placeholder = { Text(stringResource(R.string.hint_author)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_add_author_input")
                    )
                }
            }

            // Expandable Cover Customization
            if (showCoverOptions) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "纯色版式 · 零体积更私密",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoverOrientation.entries.forEach { orient ->
                                    FilterChip(
                                        selected = coverType == CoverType.SOLID && coverOrientation == orient,
                                        onClick = {
                                            coverType = CoverType.SOLID
                                            coverOrientation = orient
                                        },
                                        label = {
                                            Text(
                                                text = if (orient == CoverOrientation.VERTICAL) "竖排" else "横排",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        CoverColorSelector(
                            selectedKey = coverColorKey,
                            onSelect = { key ->
                                coverColorKey = key
                                coverType = CoverType.SOLID
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("quick_add_pick_photo_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (pickedPhotoUri != null || croppedCoverFile != null) "重选相册封面" else "自选相册封面",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            if (coverType == CoverType.IMAGE) {
                                TextButton(
                                    onClick = {
                                        coverType = CoverType.SOLID
                                        pickedPhotoUri = null
                                        croppedCoverFile = null
                                    },
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text("恢复纯色")
                                }
                            }
                        }
                    }
                }
            }

            // Platform Selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.label_platform),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WebNovelPresets.platforms.forEach { platform ->
                        val selected = selectedPlatform == platform
                        FilterChip(
                            selected = selected,
                            onClick = { selectedPlatform = platform },
                            label = { Text(platform, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("quick_add_platform_$platform")
                        )
                    }
                }
                if (selectedPlatform == "其他") {
                    OutlinedTextField(
                        value = customPlatform,
                        onValueChange = { customPlatform = it },
                        placeholder = { Text("输入自定义平台名称（可选）") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Reading Status (drives dynamic evaluation + note label below!)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.label_status),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReadingStatus.entries.forEach { st ->
                        val selected = status == st
                        FilterChip(
                            selected = selected,
                            onClick = {
                                status = st
                                if (statusEvaluation.status != st) {
                                    statusEvaluation = st.defaultEvaluation()
                                }
                            },
                            label = {
                                Text(
                                    text = st.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_status_${st.name.lowercase()}")
                        )
                    }
                }
            }

            // Dynamic State-Aware Evaluation Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = status.evaluationTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusEvaluationSelector(
                    status = status,
                    selectedEvaluation = statusEvaluation,
                    onSelect = { statusEvaluation = it }
                )
            }

            // Record Date for Timeline (defaults to today, tap to backdate e.g. 2025/02/04)
            DatePickerFieldChip(
                label = "${status.timelineVerb}日期",
                dateMillis = recordDate,
                onDateSelected = { recordDate = it },
                modifier = Modifier.fillMaxWidth()
            )

            // Directly Visible State-Matched Note / Review Field
            OutlinedTextField(
                value = stateNote,
                onValueChange = { stateNote = it },
                label = { Text("${status.noteLabel}（可选）") },
                placeholder = { Text(status.notePlaceholder) },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_add_note_input")
            )

            // Directly Visible First Quote Field with 1-tap Clipboard Paste
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "摘录金句（可选）",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text?.trim()
                            if (!pasted.isNullOrBlank()) {
                                initialQuote = pasted
                            }
                        },
                        modifier = Modifier.testTag("quick_add_paste_quote_button")
                    ) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = null, Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("粘贴剪贴板", style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedTextField(
                    value = initialQuote,
                    onValueChange = { initialQuote = it },
                    placeholder = { Text("有打动你的句子？可直接粘贴在这里…") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_quote_input")
                )
            }

            // Save Button
            Button(
                onClick = {
                    if (title.isBlank()) {
                        titleError = true
                    } else {
                        val finalPlatform = if (selectedPlatform == "其他" && customPlatform.isNotBlank()) {
                            customPlatform.trim()
                        } else selectedPlatform
                        onSave(
                            title.trim(),
                            author.trim(),
                            finalPlatform,
                            status,
                            statusEvaluation,
                            stateNote.trim(),
                            initialQuote.trim(),
                            recordDate,
                            coverType,
                            coverColorKey,
                            coverOrientation,
                            pickedPhotoUri,
                            croppedCoverFile
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("quick_add_save_button")
            ) {
                Text(
                    text = "收入书架",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
