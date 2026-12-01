package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BookFilterState
import com.example.data.model.BookSortOption
import com.example.data.model.ReadingStatus
import com.example.data.model.TimeRangeFilter
import com.example.data.model.WebNovelPresets

/**
 * Multi-dimension intersection filter sheet combining Sort + Status + Dynamic Evaluation + Platform + Rating + Time Range + Tags.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterIntersectionSheet(
    currentFilter: BookFilterState,
    availablePlatforms: List<String>,
    availableTags: List<String>,
    onDismiss: () -> Unit,
    onApply: (BookFilterState) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(currentFilter) { mutableStateOf(currentFilter) }

    val platformOptions = remember(availablePlatforms) {
        (availablePlatforms + WebNovelPresets.platforms).distinct()
    }
    val ratingThresholds = listOf<Pair<String, Float?>>(
        "不限" to null,
        "6.0+" to 6.0f,
        "7.5+" to 7.5f,
        "8.5+" to 8.5f,
        "9.0+" to 9.0f
    )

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
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "多维组合筛选",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "多条件取交集，快速定位二刷好文或避雷记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Sort order
                FilterSectionBlock(title = "排序方式") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BookSortOption.entries.forEach { option ->
                            FilterChip(
                                selected = draft.sortOption == option,
                                onClick = { draft = draft.copy(sortOption = option) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }

                // Status filter
                FilterSectionBlock(title = "阅读状态") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReadingStatus.entries.forEach { status ->
                            val selected = status in draft.statuses
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    draft = draft.copy(
                                        statuses = if (selected) draft.statuses - status else draft.statuses + status
                                    )
                                },
                                label = { Text(status.label) }
                            )
                        }
                    }
                }

                // Dynamic evaluation filter grouped by status (or matching selected statuses)
                val visibleStatuses = if (draft.statuses.isNotEmpty()) {
                    ReadingStatus.entries.filter { it in draft.statuses }
                } else {
                    ReadingStatus.entries
                }
                FilterSectionBlock(title = "动态阅读评价") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleStatuses.forEach { st ->
                            Text(
                                text = "${st.label} · ${st.evaluationTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                st.evaluations().forEach { ev ->
                                    val selected = ev in draft.evaluations
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            draft = draft.copy(
                                                evaluations = if (selected) draft.evaluations - ev else draft.evaluations + ev
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = evaluationIcon(ev),
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = { Text(ev.label) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Platform filter
                FilterSectionBlock(title = "来源平台") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        platformOptions.forEach { platform ->
                            val selected = platform in draft.platforms
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    draft = draft.copy(
                                        platforms = if (selected) draft.platforms - platform else draft.platforms + platform
                                    )
                                },
                                label = { Text(platform) }
                            )
                        }
                    }
                }

                // Min rating filter
                FilterSectionBlock(title = "评分区间（10分制）") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ratingThresholds.forEach { (label, minVal) ->
                            FilterChip(
                                selected = draft.minRating == minVal,
                                onClick = { draft = draft.copy(minRating = minVal) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // Time range filter
                FilterSectionBlock(title = "记录时间") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimeRangeFilter.entries.forEach { range ->
                            FilterChip(
                                selected = draft.timeRange == range,
                                onClick = { draft = draft.copy(timeRange = range) },
                                label = { Text(range.label) }
                            )
                        }
                    }
                }

                // Tag intersection filter
                if (availableTags.isNotEmpty()) {
                    FilterSectionBlock(title = "标签交集（多选同时满足）") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableTags.forEach { tag ->
                                val selected = tag in draft.tags
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        draft = draft.copy(
                                            tags = if (selected) draft.tags - tag else draft.tags + tag
                                        )
                                    },
                                    label = { Text("#$tag") }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            EditorialHairlineDivider()
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        draft = BookFilterState(query = draft.query)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("filter_reset_button")
                ) {
                    Text(stringResource(R.string.action_reset))
                }
                Button(
                    onClick = { onApply(draft) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.6f)
                        .height(48.dp)
                        .testTag("filter_apply_button")
                ) {
                    Text(
                        text = if (draft.activeFilterCount > 0) {
                            "应用筛选（${draft.activeFilterCount}）"
                        } else {
                            stringResource(R.string.action_apply)
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSectionBlock(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        content()
    }
}
