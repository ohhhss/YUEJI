package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BookFilterState
import com.example.data.model.BookRecord
import com.example.data.model.ReadingStatus
import com.example.data.model.ShelfLayoutMode
import com.example.data.model.StatusEvaluation
import com.example.data.model.TimeRangeFilter
import com.example.ui.components.BookCoverView
import com.example.ui.components.EvaluationInlineBadge
import com.example.ui.components.FilterIntersectionSheet
import com.example.ui.components.QuickAddBookSheet
import com.example.ui.components.StatusPill
import com.example.ui.components.evaluationIcon
import com.example.ui.components.evaluationTintColor
import com.example.ui.components.formatDateSlash
import com.example.ui.viewmodel.BookshelfUiState
import com.example.ui.viewmodel.ScreenshotImportUiState
import com.example.ui.viewmodel.YueJiViewModel
import java.io.File
import java.util.Locale

@Composable
fun BookshelfScreen(
    uiState: BookshelfUiState,
    screenshotImportState: ScreenshotImportUiState = ScreenshotImportUiState(),
    viewModel: YueJiViewModel,
    onOpenBook: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showQuickAdd by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(screenshotImportState.shouldOpenQuickAdd) {
        if (screenshotImportState.shouldOpenQuickAdd) {
            showQuickAdd = true
            viewModel.consumeQuickAddOpenRequest()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Editorial Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = when {
                            uiState.allBooksCount == 0 -> stringResource(R.string.app_tagline)
                            uiState.filter.hasAnyFilter ->
                                "筛选命中 ${uiState.filteredBooks.size} / ${uiState.allBooksCount} 册 · ${uiState.filter.sortOption.label}"
                            else -> "共藏 ${uiState.allBooksCount} 册 · ${uiState.filter.sortOption.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { viewModel.toggleShelfLayoutMode() },
                    modifier = Modifier.testTag("bookshelf_layout_toggle")
                ) {
                    Icon(
                        imageVector = if (uiState.layoutMode == ShelfLayoutMode.GRID) {
                            Icons.Outlined.ViewAgenda
                        } else {
                            Icons.Outlined.GridView
                        },
                        contentDescription = if (uiState.layoutMode == ShelfLayoutMode.GRID) {
                            stringResource(R.string.action_switch_list)
                        } else {
                            stringResource(R.string.action_switch_grid)
                        },
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Single Unified Search + Multi-Dimension Filter Entry
            SearchAndFilterBar(
                query = uiState.filter.query,
                activeFilterCount = uiState.filter.activeFilterCount,
                onQueryChange = { viewModel.updateSearchQuery(it) },
                onOpenFilter = { showFilterSheet = true },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // Active Filter Chips Strip
            if (uiState.filter.activeFilterCount > 0) {
                ActiveFilterChipsRow(
                    filter = uiState.filter,
                    onRemovePlatform = { viewModel.removePlatformFilter(it) },
                    onRemoveStatus = { viewModel.removeStatusFilter(it) },
                    onRemoveEvaluation = { viewModel.removeEvaluationFilter(it) },
                    onRemoveTag = { viewModel.removeTagFilter(it) },
                    onClearRating = { viewModel.clearRatingFilter() },
                    onClearTimeRange = { viewModel.clearTimeRangeFilter() },
                    onClearAll = { viewModel.clearAllFilters() },
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main Shelf Body
            when {
                uiState.isLoaded && uiState.allBooksCount == 0 -> {
                    EmptyBookshelfView(
                        onQuickAdd = { showQuickAdd = true },
                        modifier = Modifier.weight(1f)
                    )
                }
                uiState.isLoaded && uiState.filteredBooks.isEmpty() -> {
                    EmptyFilterResultView(
                        onResetFilters = { viewModel.clearAllFilters() },
                        modifier = Modifier.weight(1f)
                    )
                }
                uiState.layoutMode == ShelfLayoutMode.GRID -> {
                    BookshelfGrid(
                        books = uiState.filteredBooks,
                        resolveCover = { viewModel.resolveCoverFile(it) },
                        onOpenBook = onOpenBook,
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    BookshelfIndexList(
                        books = uiState.filteredBooks,
                        resolveCover = { viewModel.resolveCoverFile(it) },
                        onOpenBook = onOpenBook,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Primary Quick-Add FAB
        ExtendedFloatingActionButton(
            onClick = { showQuickAdd = true },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.action_quick_add),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
                .testTag("bookshelf_quick_add_fab")
        )
    }

    if (showQuickAdd) {
        QuickAddBookSheet(
            defaultCoverOrientation = uiState.defaultCoverOrientation,
            screenshotImportState = screenshotImportState,
            onScanScreenshot = { uri -> viewModel.recognizeScreenshot(uri, openQuickAddSheet = false) },
            onDismiss = {
                showQuickAdd = false
                viewModel.clearScreenshotImportState()
            },
            onSave = { title, author, platform, status, evaluation, stateNote, initialQuote, recordDate, coverType, colorKey, orient, photoUri, croppedFile ->
                viewModel.quickAddBook(
                    title = title,
                    author = author,
                    platform = platform,
                    status = status,
                    statusEvaluation = evaluation,
                    stateNote = stateNote,
                    initialQuote = initialQuote,
                    recordDate = recordDate,
                    coverType = coverType,
                    coverColorKey = colorKey,
                    coverOrientation = orient,
                    pickedPhotoUri = photoUri,
                    croppedCoverFile = croppedFile
                )
                showQuickAdd = false
            }
        )
    }

    if (showFilterSheet) {
        FilterIntersectionSheet(
            currentFilter = uiState.filter,
            availablePlatforms = uiState.availablePlatforms,
            availableTags = uiState.availableTags,
            onDismiss = { showFilterSheet = false },
            onApply = { newFilter ->
                viewModel.updateFilterState(newFilter)
                showFilterSheet = false
            }
        )
    }
}

@Composable
private fun SearchAndFilterBar(
    query: String,
    activeFilterCount: Int,
    onQueryChange: (String) -> Unit,
    onOpenFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.action_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bookshelf_search_input")
                )
            }

            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "清除搜索",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(
                onClick = onOpenFilter,
                modifier = Modifier.testTag("bookshelf_filter_button")
            ) {
                BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Text(activeFilterCount.toString())
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = stringResource(R.string.action_filter),
                        tint = if (activeFilterCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveFilterChipsRow(
    filter: BookFilterState,
    onRemovePlatform: (String) -> Unit,
    onRemoveStatus: (ReadingStatus) -> Unit,
    onRemoveEvaluation: (StatusEvaluation) -> Unit,
    onRemoveTag: (String) -> Unit,
    onClearRating: () -> Unit,
    onClearTimeRange: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(filter.statuses.toList()) { status ->
            InputChip(
                selected = true,
                onClick = { onRemoveStatus(status) },
                label = { Text(status.label) },
                trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, Modifier.size(14.dp)) }
            )
        }
        items(filter.evaluations.toList()) { eval ->
            InputChip(
                selected = true,
                onClick = { onRemoveEvaluation(eval) },
                label = { Text("${eval.status.shortLabel}·${eval.label}") },
                trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, Modifier.size(14.dp)) }
            )
        }
        items(filter.platforms.toList()) { platform ->
            InputChip(
                selected = true,
                onClick = { onRemovePlatform(platform) },
                label = { Text(platform) },
                trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, Modifier.size(14.dp)) }
            )
        }
        if (filter.minRating != null) {
            item {
                InputChip(
                    selected = true,
                    onClick = onClearRating,
                    label = { Text("评分 ${String.format(Locale.US, "%.1f", filter.minRating)}+") },
                    trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, Modifier.size(14.dp)) }
                )
            }
        }
        if (filter.timeRange != TimeRangeFilter.ALL) {
            item {
                InputChip(
                    selected = true,
                    onClick = onClearTimeRange,
                    label = { Text(filter.timeRange.label) },
                    trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, Modifier.size(14.dp)) }
                )
            }
        }
        items(filter.tags.toList()) { tag ->
            InputChip(
                selected = true,
                onClick = { onRemoveTag(tag) },
                label = { Text("#$tag") },
                trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, Modifier.size(14.dp)) }
            )
        }
        item {
            TextButton(onClick = onClearAll) {
                Text(stringResource(R.string.action_clear_filters))
            }
        }
    }
}

@Composable
private fun BookshelfGrid(
    books: List<BookRecord>,
    resolveCover: (String?) -> File?,
    onOpenBook: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 840.dp -> 5
            maxWidth >= 600.dp -> 4
            else -> 3
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(books, key = { it.id }) { book ->
                BookGridCard(
                    book = book,
                    coverFile = resolveCover(book.coverImageFileName),
                    onClick = { onOpenBook(book.id) }
                )
            }
        }
    }
}

@Composable
private fun BookGridCard(
    book: BookRecord,
    coverFile: File?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("book_grid_card_${book.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BookCoverView(
            title = book.title,
            author = book.author,
            platform = book.platform,
            coverType = book.coverType,
            coverColorKey = book.coverColorKey,
            coverOrientation = book.coverOrientation,
            imageModel = coverFile,
            compact = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = book.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(status = book.status, compact = true)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = evaluationIcon(book.statusEvaluation),
                    contentDescription = book.statusEvaluation.label,
                    tint = evaluationTintColor(book.statusEvaluation),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (book.rating != null) {
                        String.format(Locale.US, "%.1f", book.rating)
                    } else {
                        book.statusEvaluation.label
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = evaluationTintColor(book.statusEvaluation),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BookshelfIndexList(
    books: List<BookRecord>,
    resolveCover: (String?) -> File?,
    onOpenBook: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(books, key = { it.id }) { book ->
                BookIndexListCard(
                    book = book,
                    coverFile = resolveCover(book.coverImageFileName),
                    onClick = { onOpenBook(book.id) }
                )
            }
        }
    }
}

@Composable
private fun BookIndexListCard(
    book: BookRecord,
    coverFile: File?,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("book_list_card_${book.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            BookCoverView(
                title = book.title,
                author = book.author,
                platform = book.platform,
                coverType = book.coverType,
                coverColorKey = book.coverColorKey,
                coverOrientation = book.coverOrientation,
                imageModel = coverFile,
                cornerRadius = 6.dp,
                compact = true,
                modifier = Modifier.width(60.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(status = book.status, compact = true)
                }

                Text(
                    text = buildList {
                        if (book.author.isNotBlank()) add(book.author)
                        add(book.platform)
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EvaluationInlineBadge(evaluation = book.statusEvaluation, rating = book.rating)
                    if (book.quotes.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FormatQuote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${book.quotes.size} 句",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (book.timelineEvents.size >= 2) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Timeline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${formatDateSlash(book.timelineEvents.first().eventDate)}→${formatDateSlash(book.timelineEvents.last().eventDate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val notePreview = book.currentStatusNote()
                if (notePreview.isNotBlank()) {
                    Text(
                        text = notePreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (book.tags.isNotEmpty()) {
                    Text(
                        text = book.tags.take(4).joinToString("  ") { "#$it" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyBookshelfView(
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_library_1796096415774),
                    contentDescription = "书房空架插画",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(210.dp)
                        .height(156.dp)
                )
            }
            Text(
                text = stringResource(R.string.empty_bookshelf_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.empty_bookshelf_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onQuickAdd,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_add_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("记下第一本书")
            }
        }
    }
}

@Composable
private fun EmptyFilterResultView(
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.empty_filter_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.empty_filter_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onResetFilters,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(44.dp)
            ) {
                Text(stringResource(R.string.action_clear_filters))
            }
        }
    }
}
