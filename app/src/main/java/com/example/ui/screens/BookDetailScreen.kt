package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BookRecord
import com.example.data.model.QuoteRecord
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import com.example.data.model.TimelineEventRecord
import com.example.ui.components.BookCoverView
import com.example.ui.components.EditorialHairlineDivider
import com.example.ui.components.ReadingTimelineCard
import com.example.ui.components.StatusEvaluationSelector
import com.example.ui.components.StatusTransitionSheet
import com.example.ui.components.TimelineEventEditorSheet
import com.example.ui.components.formatDateOnly
import com.example.ui.components.formatDateSlash
import com.example.ui.theme.LiteraryBookSerifFamily
import com.example.ui.viewmodel.YueJiViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    bookId: Long,
    viewModel: YueJiViewModel,
    onNavigateBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val bookFlow = remember(bookId) { viewModel.observeBook(bookId) }
    val book by bookFlow.collectAsStateWithLifecycle(initialValue = null)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var showCoverSheet by remember { mutableStateOf(false) }
    var showTagSheet by remember { mutableStateOf(false) }
    var showMetaDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReviewSheet by remember { mutableStateOf(false) }

    var editingQuote by remember { mutableStateOf<QuoteRecord?>(null) }
    var showQuoteSheet by remember { mutableStateOf(false) }
    var prefillQuoteText by remember { mutableStateOf<String?>(null) }

    // Status transition & timeline sheets
    var pendingTransitionStatus by remember { mutableStateOf<ReadingStatus?>(null) }
    var editingTimelineEvent by remember { mutableStateOf<TimelineEventRecord?>(null) }
    var showTimelineEditorSheet by remember { mutableStateOf(false) }

    val currentBook = book
    if (currentBook == null) {
        BackHandler(onBack = onNavigateBack)
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("正在翻阅书目…", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    var stateNoteDraft by remember(currentBook.id, currentBook.status) {
        mutableStateOf(
            when (currentBook.status) {
                ReadingStatus.WANT -> currentBook.wantReason
                ReadingStatus.READING -> currentBook.readingNote
                ReadingStatus.FINISHED -> currentBook.review
                ReadingStatus.DROPPED -> currentBook.dropReason
            }
        )
    }
    var notesDirty by remember(currentBook.id, currentBook.status) { mutableStateOf(false) }

    LaunchedEffect(
        currentBook.wantReason,
        currentBook.readingNote,
        currentBook.review,
        currentBook.dropReason,
        currentBook.status
    ) {
        if (!notesDirty) {
            stateNoteDraft = when (currentBook.status) {
                ReadingStatus.WANT -> currentBook.wantReason
                ReadingStatus.READING -> currentBook.readingNote
                ReadingStatus.FINISHED -> currentBook.review
                ReadingStatus.DROPPED -> currentBook.dropReason
            }
        }
    }

    val coverFile = remember(currentBook.coverImageFileName) {
        viewModel.resolveCoverFile(currentBook.coverImageFileName)
    }

    fun persistCurrentStateNote(text: String, silent: Boolean = false) {
        val updated = when (currentBook.status) {
            ReadingStatus.WANT -> currentBook.copy(wantReason = text)
            ReadingStatus.READING -> currentBook.copy(readingNote = text)
            ReadingStatus.FINISHED -> currentBook.copy(review = text)
            ReadingStatus.DROPPED -> currentBook.copy(dropReason = text)
        }
        viewModel.updateBook(updated, silent = silent)
        notesDirty = false
    }

    fun handleBackPress() {
        if (notesDirty) {
            persistCurrentStateNote(stateNoteDraft, silent = true)
        }
        onNavigateBack()
    }

    BackHandler(onBack = ::handleBackPress)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("书目档案", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(
                        onClick = ::handleBackPress,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showCoverSheet = true },
                        modifier = Modifier.testTag("detail_cover_button")
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = "修改封面")
                    }
                    IconButton(
                        onClick = { showMetaDialog = true },
                        modifier = Modifier.testTag("detail_edit_meta_button")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "编辑书名与平台")
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Hero Cover + Core Meta + Status Switcher (switching opens Timeline Transition Sheet)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        BookCoverView(
                            title = currentBook.title,
                            author = currentBook.author,
                            platform = currentBook.platform,
                            coverType = currentBook.coverType,
                            coverColorKey = currentBook.coverColorKey,
                            coverOrientation = currentBook.coverOrientation,
                            imageModel = coverFile,
                            modifier = Modifier
                                .width(104.dp)
                                .clickable { showCoverSheet = true }
                                .testTag("detail_hero_cover")
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = currentBook.title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = LiteraryBookSerifFamily
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = buildList {
                                    if (currentBook.author.isNotBlank()) add(currentBook.author)
                                    add(currentBook.platform)
                                }.joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "首记 ${formatDateSlash(currentBook.createdAt)} · 点下方状态可记录进度变化",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ReadingStatus.entries.forEach { st ->
                                    val selected = currentBook.status == st
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            if (!selected) {
                                                if (notesDirty) {
                                                    persistCurrentStateNote(stateNoteDraft, silent = true)
                                                }
                                                pendingTransitionStatus = st
                                            }
                                        },
                                        label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("detail_status_${st.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Prominent Top Quick-Entry Strip for Review & Quotes (Unmistakable at First Glance)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showReviewSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_top_write_review_button")
                        ) {
                            Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "写${currentBook.status.noteLabel.take(4)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                editingQuote = null
                                prefillQuoteText = null
                                showQuoteSheet = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_top_add_quote_button")
                        ) {
                            Icon(Icons.Outlined.FormatQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "摘录金句（${currentBook.quotes.size}）",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // 3. Dynamic State Evaluation + Current Note / Review + Optional Rating
                item {
                    DetailSectionCard(
                        title = "${currentBook.status.label} · ${currentBook.status.evaluationTitle}与${currentBook.status.noteLabel}",
                        actionLabel = if (notesDirty) "保存" else null,
                        onAction = { persistCurrentStateNote(stateNoteDraft) }
                    ) {
                        StatusEvaluationSelector(
                            status = currentBook.status,
                            selectedEvaluation = currentBook.statusEvaluation,
                            onSelect = { newEval ->
                                viewModel.updateBook(
                                    currentBook.copy(
                                        statusEvaluation = newEval,
                                        mood = newEval.toLegacyMood()
                                    )
                                )
                            }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = stateNoteDraft,
                            onValueChange = {
                                stateNoteDraft = it
                                notesDirty = true
                            },
                            label = { Text(currentBook.status.noteLabel) },
                            placeholder = { Text(currentBook.status.notePlaceholder) },
                            minLines = 3,
                            maxLines = 8,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_review_input")
                        )

                        if (notesDirty) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { persistCurrentStateNote(stateNoteDraft) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("detail_save_notes_button")
                            ) {
                                Text("保存${currentBook.status.noteLabel}", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // Show preserved notes from previous statuses (e.g. why I originally wanted to read it)
                        val archivedNotes = buildList {
                            if (currentBook.status != ReadingStatus.WANT && currentBook.wantReason.isNotBlank()) {
                                add("当初为什么期待" to currentBook.wantReason)
                            }
                            if (currentBook.status != ReadingStatus.READING && currentBook.readingNote.isNotBlank()) {
                                add("追更时记录" to currentBook.readingNote)
                            }
                            if (currentBook.status != ReadingStatus.FINISHED && currentBook.review.isNotBlank()) {
                                add("读后感" to currentBook.review)
                            }
                            if (currentBook.status != ReadingStatus.DROPPED && currentBook.dropReason.isNotBlank()) {
                                add("弃文踩雷记录" to currentBook.dropReason)
                            }
                        }
                        if (archivedNotes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            EditorialHairlineDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            archivedNotes.forEach { (label, content) ->
                                Column(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        EditorialHairlineDivider()
                        Spacer(modifier = Modifier.height(6.dp))

                        // Optional granular 10-point score
                        val currentRating = currentBook.rating
                        if (currentRating == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "精细打分（可选，10 分制）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        val initial = when (currentBook.statusEvaluation) {
                                            StatusEvaluation.FINISHED_AMAZING,
                                            StatusEvaluation.READING_HOOKED,
                                            StatusEvaluation.WANT_EAGER -> 9.0f
                                            StatusEvaluation.FINISHED_GOOD,
                                            StatusEvaluation.READING_SMOOTH,
                                            StatusEvaluation.WANT_CURIOUS -> 8.0f
                                            StatusEvaluation.DROPPED_BIG_MINE -> 3.0f
                                            StatusEvaluation.DROPPED_MEDIUM_MINE -> 4.5f
                                            StatusEvaluation.DROPPED_SMALL_MINE,
                                            StatusEvaluation.DROPPED_BORING -> 5.5f
                                            else -> 6.5f
                                        }
                                        viewModel.updateBook(currentBook.copy(rating = initial))
                                    },
                                    modifier = Modifier.testTag("detail_enable_rating_button")
                                ) {
                                    Text("补充打分")
                                }
                            }
                        } else {
                            var sliderValue by remember(currentRating) { mutableStateOf(currentRating) }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "精细评分：${String.format(Locale.US, "%.1f", sliderValue)} / 10.0",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    TextButton(
                                        onClick = {
                                            viewModel.updateBook(currentBook.copy(rating = null))
                                        }
                                    ) {
                                        Text("清除分数")
                                    }
                                }
                                Slider(
                                    value = sliderValue,
                                    onValueChange = { raw ->
                                        sliderValue = (raw * 2f).roundToInt() / 2f
                                    },
                                    onValueChangeFinished = {
                                        viewModel.updateBook(currentBook.copy(rating = sliderValue))
                                    },
                                    valueRange = 0.5f..10.0f,
                                    steps = 18
                                )
                            }
                        }
                    }
                }

                // 4. Quotes Section (Elevated High for Immediate Visibility)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.section_quotes)}（${currentBook.quotes.size}）",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val clip = clipboard.getText()?.text?.trim()
                                    if (clip.isNullOrBlank()) {
                                        onShowMessage("剪贴板里还没有文字哦")
                                    } else {
                                        editingQuote = null
                                        prefillQuoteText = clip
                                        showQuoteSheet = true
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("detail_quick_paste_quote")
                            ) {
                                Icon(Icons.Outlined.ContentPaste, contentDescription = null, Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("粘贴", style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = {
                                    editingQuote = null
                                    prefillQuoteText = null
                                    showQuoteSheet = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("detail_add_quote_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("摘录", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                if (currentBook.quotes.isEmpty()) {
                    item {
                        Surface(
                            onClick = {
                                editingQuote = null
                                prefillQuoteText = null
                                showQuoteSheet = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "点此或右上角「摘录」，粘贴书里打动你的好句子，它们会在「回顾」页随机重逢。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(currentBook.quotes, key = { it.id }) { quote ->
                        QuoteEditorialCard(
                            quote = quote,
                            onCopy = {
                                val textToCopy = "「${quote.content}」——《${currentBook.title}》"
                                clipboard.setText(AnnotatedString(textToCopy))
                                onShowMessage("已复制金句到剪贴板")
                            },
                            onShare = {
                                val shareText = buildString {
                                    append("「${quote.content}」\n")
                                    append("——《${currentBook.title}》")
                                    if (currentBook.author.isNotBlank()) append(" / ${currentBook.author}")
                                    if (quote.chapterRef.isNotBlank()) append("（${quote.chapterRef}）")
                                    if (quote.thought.isNotBlank()) append("\n\n批注：${quote.thought}")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "分享金句"))
                            },
                            onEdit = {
                                editingQuote = quote
                                prefillQuoteText = null
                                showQuoteSheet = true
                            },
                            onDelete = {
                                viewModel.deleteQuote(currentBook.id, quote.id)
                            }
                        )
                    }
                }

                // 5. Dynamic Chronological Reading Timeline Card
                item {
                    ReadingTimelineCard(
                        events = currentBook.timelineEvents,
                        onAddManualEvent = {
                            editingTimelineEvent = null
                            showTimelineEditorSheet = true
                        },
                        onEditEvent = { event ->
                            editingTimelineEvent = event
                            showTimelineEditorSheet = true
                        }
                    )
                }

                // 6. Tags Section Card
                item {
                    DetailSectionCard(
                        title = stringResource(R.string.section_tags),
                        actionLabel = "编辑标签",
                        onAction = { showTagSheet = true }
                    ) {
                        if (currentBook.tags.isEmpty()) {
                            Text(
                                text = "尚未打标签，点右上角从高频网文标签勾选或自定义（如：值得二刷、设定出彩、HE）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                currentBook.tags.forEach { tag ->
                                    SuggestionChip(
                                        onClick = { showTagSheet = true },
                                        label = { Text("#$tag", style = MaterialTheme.typography.labelMedium) }
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(28.dp)) }
            }
        }
    }

    // Dedicated Quick Review / State Note Editor Sheet (triggered by top "写读后感" button)
    if (showReviewSheet) {
        QuickReviewEditorSheet(
            book = currentBook,
            onDismiss = { showReviewSheet = false },
            onSave = { newNote ->
                stateNoteDraft = newNote
                persistCurrentStateNote(newNote)
            }
        )
    }

    // Status Transition Sheet (auto-logs timeline node with customizable date!)
    val targetTransition = pendingTransitionStatus
    if (targetTransition != null) {
        val existingNoteForTarget = when (targetTransition) {
            ReadingStatus.WANT -> currentBook.wantReason
            ReadingStatus.READING -> currentBook.readingNote
            ReadingStatus.FINISHED -> currentBook.review
            ReadingStatus.DROPPED -> currentBook.dropReason
        }
        StatusTransitionSheet(
            bookTitle = currentBook.title,
            targetStatus = targetTransition,
            initialNote = existingNoteForTarget,
            onDismiss = { pendingTransitionStatus = null },
            onConfirm = { newEval, noteText, eventDate ->
                viewModel.recordStatusTransition(
                    book = currentBook,
                    newStatus = targetTransition,
                    newEvaluation = newEval,
                    noteForState = noteText,
                    eventDate = eventDate
                )
                pendingTransitionStatus = null
            }
        )
    }

    // Manual Timeline Node Add / Edit Sheet
    if (showTimelineEditorSheet) {
        TimelineEventEditorSheet(
            existingEvent = editingTimelineEvent,
            onDismiss = { showTimelineEditorSheet = false },
            onSave = { st, eval, note, dateMillis ->
                viewModel.saveTimelineEvent(
                    bookId = currentBook.id,
                    existingEvent = editingTimelineEvent,
                    status = st,
                    evaluation = eval,
                    note = note,
                    eventDate = dateMillis
                )
            },
            onDelete = editingTimelineEvent?.let { ev ->
                { viewModel.deleteTimelineEvent(currentBook.id, ev.id) }
            }
        )
    }

    if (showCoverSheet) {
        CoverCustomizeSheet(
            book = currentBook,
            currentCoverFile = coverFile,
            onDismiss = { showCoverSheet = false },
            onApplySolidCover = { colorKey, orient ->
                viewModel.switchBookToSolidCover(currentBook, colorKey, orient)
            },
            onPickPhotoUri = { uri ->
                viewModel.updateBookCoverPhoto(currentBook, uri)
            }
        )
    }

    if (showTagSheet) {
        TagManagerSheet(
            currentTags = currentBook.tags,
            onDismiss = { showTagSheet = false },
            onSaveTags = { newTags ->
                viewModel.updateBook(currentBook.copy(tags = newTags))
            }
        )
    }

    if (showQuoteSheet) {
        QuoteEditorSheet(
            existingQuote = editingQuote,
            initialClipboardText = prefillQuoteText,
            onDismiss = { showQuoteSheet = false },
            onSave = { content, chapterRef, thought ->
                viewModel.saveQuote(
                    bookId = currentBook.id,
                    existingQuote = editingQuote,
                    content = content,
                    chapterRef = chapterRef,
                    thought = thought
                )
            }
        )
    }

    if (showMetaDialog) {
        BookMetaEditDialog(
            book = currentBook,
            onDismiss = { showMetaDialog = false },
            onConfirm = { newTitle, newAuthor, newPlatform ->
                viewModel.updateBook(
                    currentBook.copy(
                        title = newTitle,
                        author = newAuthor,
                        platform = newPlatform
                    ),
                    silent = false
                )
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("移出书架？") },
            text = { Text("将同时删除《${currentBook.title}》及其 ${currentBook.quotes.size} 条金句与时间线记录。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteBook(currentBook, onDeleted = onNavigateBack)
                    }
                ) {
                    Text("确认删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickReviewEditorSheet(
    book: BookRecord,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(book.id, book.status) {
        mutableStateOf(
            when (book.status) {
                ReadingStatus.WANT -> book.wantReason
                ReadingStatus.READING -> book.readingNote
                ReadingStatus.FINISHED -> book.review
                ReadingStatus.DROPPED -> book.dropReason
            }
        )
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
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${book.status.label} · ${book.status.noteLabel}",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "《${book.title}》",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "取消")
                }
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(book.status.notePlaceholder) },
                minLines = 5,
                maxLines = 10,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_review_sheet_input")
            )

            Button(
                onClick = {
                    onSave(draft.trim())
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("quick_review_sheet_save")
            ) {
                Text("保存${book.status.noteLabel}", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DetailSectionCard(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction) {
                        Text(actionLabel)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun QuoteEditorialCard(
    quote: QuoteRecord,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                )
                Text(
                    text = quote.content,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = LiteraryBookSerifFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            if (quote.thought.isNotBlank()) {
                Text(
                    text = "批注：${quote.thought}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildList {
                        if (quote.chapterRef.isNotBlank()) add(quote.chapterRef)
                        add(formatDateOnly(quote.createdAt))
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onCopy, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "复制", Modifier.size(16.dp))
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Share, contentDescription = "分享", Modifier.size(16.dp))
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = "编辑", Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "删除",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
