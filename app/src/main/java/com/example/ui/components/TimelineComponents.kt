package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import com.example.data.model.TimelineEventRecord
import com.example.ui.theme.LoraSerifFamily

/**
 * Editorial vertical paper-book chronological timeline showing a book's journey
 * (e.g. 2025/02/04 发现想看 · 非常期待 -> 2026/03/04 阅读完毕 · 非常好看).
 */
@Composable
fun ReadingTimelineCard(
    events: List<TimelineEventRecord>,
    onAddManualEvent: () -> Unit,
    onEditEvent: (TimelineEventRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timeline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "阅读时间线（${events.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(
                    onClick = onAddManualEvent,
                    modifier = Modifier.testTag("timeline_add_event_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("补记节点")
                }
            }

            if (events.isEmpty()) {
                Text(
                    text = "切换阅读状态时会自动生成时间线节点，也可以点击右上角「补记节点」录入过往日期（如某年某月发现或读完）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    events.forEachIndexed { index, event ->
                        val isLast = index == events.lastIndex
                        TimelineNodeRow(
                            event = event,
                            isLast = isLast,
                            onClick = { onEditEvent(event) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineNodeRow(
    event: TimelineEventRecord,
    isLast: Boolean,
    onClick: () -> Unit
) {
    val dotColor = statusAccentDotColor(event.status)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("timeline_node_${event.id}"),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Vertical timeline rail + circular dot
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(18.dp)
                .fillMaxHeight()
        ) {
            Spacer(modifier = Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (isLast) dotColor else MaterialTheme.colorScheme.background)
                    .border(width = 2.dp, color = dotColor, shape = CircleShape)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }

        // Right milestone content
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 2.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatDateSlash(event.eventDate),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = LoraSerifFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = event.status.timelineVerb,
                        style = MaterialTheme.typography.labelMedium,
                        color = dotColor
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "编辑日期与节点",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
            }

            EvaluationInlineBadge(evaluation = event.evaluation)

            if (event.note.isNotBlank()) {
                Text(
                    text = event.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Clickable date picker pill backed by Material 3 DatePickerDialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerFieldChip(
    label: String,
    dateMillis: Long,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDatePicker by remember { mutableStateOf(false) }

    Surface(
        onClick = { showDatePicker = true },
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.testTag("date_picker_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "$label：${formatDateSlash(dateMillis)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "点击改日期",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = localMillisToUtcPickerMillis(dateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMillis ->
                            onDateSelected(utcPickerMillisToLocalMillis(utcMillis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("取消")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/**
 * Sheet shown when user switches a book's reading status in BookDetailScreen:
 * Lets user set the exact date (defaults to today), pick the new status's dynamic evaluation,
 * and write the corresponding note (e.g. 读后感 or 踩雷原因) — auto-logging a timeline milestone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusTransitionSheet(
    bookTitle: String,
    targetStatus: ReadingStatus,
    initialNote: String,
    onDismiss: () -> Unit,
    onConfirm: (evaluation: StatusEvaluation, note: String, eventDate: Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedEval by remember(targetStatus) { mutableStateOf(targetStatus.defaultEvaluation()) }
    var note by remember(targetStatus) { mutableStateOf(initialNote) }
    var eventDate by remember { mutableLongStateOf(System.currentTimeMillis()) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "切换为「${targetStatus.label}」",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "同步记入《$bookTitle》的阅读时间线",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "取消")
                }
            }

            DatePickerFieldChip(
                label = "${targetStatus.timelineVerb}日期",
                dateMillis = eventDate,
                onDateSelected = { eventDate = it },
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = targetStatus.evaluationTitle,
                    style = MaterialTheme.typography.titleSmall
                )
                StatusEvaluationSelector(
                    status = targetStatus,
                    selectedEvaluation = selectedEval,
                    onSelect = { selectedEval = it }
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("${targetStatus.noteLabel}（可选）") },
                placeholder = { Text(targetStatus.notePlaceholder) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transition_note_input")
            )

            Button(
                onClick = {
                    onConfirm(selectedEval, note.trim(), eventDate)
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("transition_confirm_button")
            ) {
                Text("确认切换并记入时间线", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Sheet for editing an existing timeline milestone (date/status/evaluation/note) or manually backfilling a past node.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineEventEditorSheet(
    existingEvent: TimelineEventRecord?,
    onDismiss: () -> Unit,
    onSave: (status: ReadingStatus, evaluation: StatusEvaluation, note: String, eventDate: Long) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var status by remember(existingEvent) { mutableStateOf(existingEvent?.status ?: ReadingStatus.WANT) }
    var evaluation by remember(existingEvent) {
        mutableStateOf(existingEvent?.evaluation ?: status.defaultEvaluation())
    }
    var note by remember(existingEvent) { mutableStateOf(existingEvent?.note.orEmpty()) }
    var eventDate by remember(existingEvent) {
        mutableLongStateOf(existingEvent?.eventDate ?: System.currentTimeMillis())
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingEvent == null) "补记时间线节点" else "编辑时间线节点",
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "取消")
                }
            }

            DatePickerFieldChip(
                label = "节点日期",
                dateMillis = eventDate,
                onDateSelected = { eventDate = it },
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "当时状态", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReadingStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = {
                                status = st
                                if (evaluation.status != st) {
                                    evaluation = st.defaultEvaluation()
                                }
                            },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = status.evaluationTitle, style = MaterialTheme.typography.titleSmall)
                StatusEvaluationSelector(
                    status = status,
                    selectedEvaluation = evaluation,
                    onSelect = { evaluation = it }
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("${status.noteLabel}（可选）") },
                placeholder = { Text(status.notePlaceholder) },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingEvent != null && onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "删除节点",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Button(
                    onClick = {
                        onSave(status, evaluation, note.trim(), eventDate)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("timeline_event_save_button")
                ) {
                    Text("保存节点", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
