package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Dangerous
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Unified thin-stroke Material Outlined icons tailored to every state-specific StatusEvaluation.
 */
fun evaluationIcon(evaluation: StatusEvaluation): ImageVector = when (evaluation) {
    // 想看
    StatusEvaluation.WANT_MEH -> Icons.Outlined.BookmarkBorder
    StatusEvaluation.WANT_CURIOUS -> Icons.Outlined.StarOutline
    StatusEvaluation.WANT_EAGER -> Icons.Outlined.AutoAwesome
    // 在读
    StatusEvaluation.READING_SLOW -> Icons.Outlined.Visibility
    StatusEvaluation.READING_SMOOTH -> Icons.Outlined.MenuBook
    StatusEvaluation.READING_HOOKED -> Icons.Outlined.LocalFireDepartment
    // 已读完
    StatusEvaluation.FINISHED_MEH -> Icons.Outlined.SentimentNeutral
    StatusEvaluation.FINISHED_GOOD -> Icons.Outlined.ThumbUp
    StatusEvaluation.FINISHED_AMAZING -> Icons.Outlined.AutoAwesome
    // 弃文
    StatusEvaluation.DROPPED_SMALL_MINE -> Icons.Outlined.WarningAmber
    StatusEvaluation.DROPPED_MEDIUM_MINE -> Icons.Outlined.ReportProblem
    StatusEvaluation.DROPPED_BIG_MINE -> Icons.Outlined.Dangerous
    StatusEvaluation.DROPPED_BORING -> Icons.Outlined.SentimentDissatisfied
}

@Composable
fun evaluationTintColor(evaluation: StatusEvaluation): Color = when (evaluation) {
    StatusEvaluation.WANT_MEH -> MaterialTheme.colorScheme.onSurfaceVariant
    StatusEvaluation.WANT_CURIOUS -> MaterialTheme.colorScheme.tertiary
    StatusEvaluation.WANT_EAGER -> MaterialTheme.colorScheme.primary

    StatusEvaluation.READING_SLOW -> MaterialTheme.colorScheme.onSurfaceVariant
    StatusEvaluation.READING_SMOOTH -> MaterialTheme.colorScheme.secondary
    StatusEvaluation.READING_HOOKED -> MaterialTheme.colorScheme.primary

    StatusEvaluation.FINISHED_MEH -> MaterialTheme.colorScheme.onSurfaceVariant
    StatusEvaluation.FINISHED_GOOD -> MaterialTheme.colorScheme.secondary
    StatusEvaluation.FINISHED_AMAZING -> MaterialTheme.colorScheme.primary

    StatusEvaluation.DROPPED_BORING -> MaterialTheme.colorScheme.onSurfaceVariant
    StatusEvaluation.DROPPED_SMALL_MINE -> MaterialTheme.colorScheme.tertiary
    StatusEvaluation.DROPPED_MEDIUM_MINE -> MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
    StatusEvaluation.DROPPED_BIG_MINE -> MaterialTheme.colorScheme.error
}

@Composable
fun statusColors(status: ReadingStatus): Pair<Color, Color> = when (status) {
    ReadingStatus.READING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    ReadingStatus.FINISHED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    ReadingStatus.DROPPED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    ReadingStatus.WANT -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun statusAccentDotColor(status: ReadingStatus): Color = when (status) {
    ReadingStatus.WANT -> MaterialTheme.colorScheme.tertiary
    ReadingStatus.READING -> MaterialTheme.colorScheme.primary
    ReadingStatus.FINISHED -> MaterialTheme.colorScheme.secondary
    ReadingStatus.DROPPED -> MaterialTheme.colorScheme.error
}

@Composable
fun StatusPill(
    status: ReadingStatus,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val (bg, fg) = statusColors(status)
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = if (compact) status.shortLabel else status.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 3.dp
            )
        )
    }
}

@Composable
fun EvaluationInlineBadge(
    evaluation: StatusEvaluation,
    rating: Float? = null,
    modifier: Modifier = Modifier
) {
    val tint = evaluationTintColor(evaluation)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = evaluationIcon(evaluation),
            contentDescription = evaluation.label,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = evaluation.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (rating != null) {
            Text(
                text = "· ${String.format(Locale.US, "%.1f", rating)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Dynamic evaluation selector that smoothly adapts its options and iconography to the active ReadingStatus.
 */
@Composable
fun StatusEvaluationSelector(
    status: ReadingStatus,
    selectedEvaluation: StatusEvaluation,
    onSelect: (StatusEvaluation) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = status,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "dynamic_evaluation_selector",
        modifier = modifier.fillMaxWidth()
    ) { activeStatus ->
        val options = activeStatus.evaluations()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { eval ->
                val selected = eval == selectedEvaluation
                val tint = evaluationTintColor(eval)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(eval) }
                        .testTag("eval_option_${eval.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) {
                        tint.copy(alpha = 0.13f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        width = if (selected) 1.25.dp else 0.7.dp,
                        color = if (selected) tint else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = evaluationIcon(eval),
                            contentDescription = eval.label,
                            tint = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = eval.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EditorialHairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.7.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
    )
}

fun formatBytesReadable(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return when {
        kb < 1024.0 -> String.format(Locale.US, "%.1f KB", kb.coerceAtLeast(0.1))
        else -> String.format(Locale.US, "%.2f MB", kb / 1024.0)
    }
}

fun formatTimestampShort(millis: Long): String {
    if (millis <= 0L) return "尚未记录"
    val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA)
    return fmt.format(Date(millis))
}

fun formatDateOnly(millis: Long): String {
    if (millis <= 0L) return ""
    val fmt = SimpleDateFormat("yyyy.MM.dd", Locale.CHINA)
    return fmt.format(Date(millis))
}

fun formatDateSlash(millis: Long): String {
    if (millis <= 0L) return ""
    val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.CHINA)
    return fmt.format(Date(millis))
}

/**
 * Converts a local epoch timestamp into UTC midnight of the same local calendar date,
 * matching Material 3 DatePickerState's UTC-midnight expectation across all timezones.
 */
fun localMillisToUtcPickerMillis(
    localMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): Long {
    val localCal = Calendar.getInstance(timeZone).apply { timeInMillis = localMillis }
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            localCal.get(Calendar.YEAR),
            localCal.get(Calendar.MONTH),
            localCal.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0
        )
        set(Calendar.MILLISECOND, 0)
    }
    return utcCal.timeInMillis
}

/**
 * Converts a Material 3 DatePicker UTC-midnight selection into local midday (12:00) of that
 * exact calendar date so negative UTC offsets and DST transitions never shift the displayed day.
 */
fun utcPickerMillisToLocalMillis(
    utcMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault()
): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    val localCal = Calendar.getInstance(timeZone).apply {
        clear()
        set(
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH),
            utcCal.get(Calendar.DAY_OF_MONTH),
            12,
            0,
            0
        )
        set(Calendar.MILLISECOND, 0)
    }
    return localCal.timeInMillis
}
