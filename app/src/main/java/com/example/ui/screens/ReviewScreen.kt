package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BookRecord
import com.example.data.model.QuoteWithBook
import com.example.data.model.ReadingInsights
import com.example.data.model.StatCount
import com.example.ui.components.BookCoverView
import com.example.ui.components.EditorialHairlineDivider
import com.example.ui.theme.LiteraryBookSerifFamily
import java.io.File
import java.util.Locale
import kotlin.random.Random

@Composable
fun ReviewScreen(
    insights: ReadingInsights,
    resolveCover: (String?) -> File?,
    onOpenBook: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    if (insights.totalBooks == 0) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 340.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FormatQuote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = stringResource(R.string.empty_review_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.empty_review_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    var quoteSeed by remember(insights.allQuotes.size) {
        mutableIntStateOf(
            if (insights.allQuotes.isNotEmpty()) Random.nextInt(insights.allQuotes.size) else 0
        )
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.nav_review),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "不追连续天数，只留住值得重逢的句子与偏爱线索",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Random Quote Spotlight
            item {
                QuoteSpotlightCard(
                    quotes = insights.allQuotes,
                    currentIndex = quoteSeed,
                    onShuffle = {
                        if (insights.allQuotes.size > 1) {
                            var next = Random.nextInt(insights.allQuotes.size)
                            if (next == quoteSeed) next = (quoteSeed + 1) % insights.allQuotes.size
                            quoteSeed = next
                        }
                    },
                    onOpenBook = onOpenBook,
                    onCopy = { q ->
                        clipboard.setText(AnnotatedString("「${q.quote.content}」——《${q.bookTitle}》"))
                        onShowMessage("已复制金句")
                    },
                    onShare = { q ->
                        val text = "「${q.quote.content}」\n——《${q.bookTitle}》" +
                            if (q.bookAuthor.isNotBlank()) " / ${q.bookAuthor}" else ""
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "分享金句"))
                    }
                )
            }

            // 2. Quiet Typographic Reading Overview
            item {
                ReviewOverviewCard(insights = insights)
            }

            // 3. Re-read Worthy Carousel
            if (insights.rereadWorthyBooks.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.review_reread_list)}（${insights.rereadWorthyBooks.size}）",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(insights.rereadWorthyBooks, key = { it.id }) { book ->
                                RereadMiniCard(
                                    book = book,
                                    coverFile = resolveCover(book.coverImageFileName),
                                    onClick = { onOpenBook(book.id) }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Tag Distribution
            if (insights.topTags.isNotEmpty()) {
                item {
                    StatBarCard(
                        title = stringResource(R.string.review_tag_distribution),
                        subtitle = "你最常为网文贴上的阅读印记",
                        items = insights.topTags,
                        prefix = "#",
                        unit = "本"
                    )
                }
            }

            // 5. Author Tag Concentration
            if (insights.authorTagPatterns.isNotEmpty()) {
                item {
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
                            Text(
                                text = "偏爱作者画像",
                                style = MaterialTheme.typography.titleMedium
                            )
                            insights.authorTagPatterns.forEachIndexed { idx, pattern ->
                                if (idx > 0) EditorialHairlineDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pattern.author,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (pattern.topTags.isNotEmpty()) {
                                            Text(
                                                text = pattern.topTags.joinToString("  ") { "#$it" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Text(
                                        text = "读过 ${pattern.bookCount} 本",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Platform Footprint
            if (insights.platformStats.isNotEmpty()) {
                item {
                    StatBarCard(
                        title = stringResource(R.string.review_platform_distribution),
                        subtitle = "跨平台阅读分布统计",
                        items = insights.platformStats,
                        prefix = "",
                        unit = "本",
                        showPercent = true
                    )
                }
            }

            // 7. Dropped Analysis (Avoid Repeating Landmines)
            if (insights.droppedCount > 0) {
                item {
                    DroppedAnalysisCard(
                        insights = insights,
                        onOpenBook = onOpenBook
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun QuoteSpotlightCard(
    quotes: List<QuoteWithBook>,
    currentIndex: Int,
    onShuffle: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onCopy: (QuoteWithBook) -> Unit,
    onShare: (QuoteWithBook) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        imageVector = Icons.Outlined.FormatQuote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.review_quote_spotlight),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (quotes.size > 1) {
                    TextButton(
                        onClick = onShuffle,
                        modifier = Modifier.testTag("review_shuffle_quote_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.review_next_quote))
                    }
                }
            }

            if (quotes.isEmpty()) {
                Text(
                    text = "在任意书目详情页摘录你喜欢的句子，它们会在这里随机与你重逢。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val safeIndex = currentIndex.coerceIn(0, quotes.lastIndex)
                val item = quotes[safeIndex]

                AnimatedContent(
                    targetState = item,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "quote_spotlight"
                ) { current ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenBook(current.bookId) },
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = current.quote.content,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = LiteraryBookSerifFamily
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "——《${current.bookTitle}》· ${current.platform}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                IconButton(
                                    onClick = { onCopy(current) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "复制", Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onShare(current) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = "分享", Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewOverviewCard(insights: ReadingInsights) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.review_overview),
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricCell(label = "总藏书", value = insights.totalBooks.toString())
                MetricCell(label = "已读完", value = insights.finishedCount.toString())
                MetricCell(label = "在读 / 想看", value = "${insights.readingCount}/${insights.wantCount}")
                MetricCell(
                    label = "均分",
                    value = insights.averageRating?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
                )
            }
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RereadMiniCard(
    book: BookRecord,
    coverFile: File?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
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
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatBarCard(
    title: String,
    subtitle: String,
    items: List<StatCount>,
    prefix: String,
    unit: String,
    showPercent: Boolean = false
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items.forEach { stat ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$prefix${stat.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (showPercent) {
                                "${stat.count} $unit · ${(stat.fraction * 100).toInt()}%"
                            } else {
                                "${stat.count} $unit"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(stat.fraction.coerceIn(0.06f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.78f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DroppedAnalysisCard(
    insights: ReadingInsights,
    onOpenBook: (Long) -> Unit
) {
    val dropRatePct = ((insights.droppedCount.toFloat() / insights.totalBooks.coerceAtLeast(1)) * 100).toInt()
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
                    text = stringResource(R.string.review_dropped_analysis),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "弃文 ${insights.droppedCount} 本（占比 $dropRatePct%）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (insights.droppedEvaluationStats.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    insights.droppedEvaluationStats.forEach { stat ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                        ) {
                            Text(
                                text = "${stat.label} ${stat.count}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (insights.droppedReasonTags.isNotEmpty()) {
                insights.droppedReasonTags.forEach { stat ->
                    val pct = (stat.fraction * 100).toInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "#${stat.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "出现 ${stat.count} 次（占弃文 $pct%）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            val withNotes = insights.droppedBooksWithReason.filter { it.dropReason.isNotBlank() }.take(4)
            if (withNotes.isNotEmpty()) {
                EditorialHairlineDivider()
                withNotes.forEach { book ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onOpenBook(book.id) }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "《${book.title}》",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = book.dropReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
