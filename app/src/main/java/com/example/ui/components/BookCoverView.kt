package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.CoverOrientation
import com.example.data.model.CoverType
import com.example.ui.theme.CoverColorPalette
import com.example.ui.theme.CoverColorSwatch
import com.example.ui.theme.LiteraryBookSerifFamily
import com.example.ui.theme.coverSwatchByKey

private enum class CoverSizeTier {
    MINI,    // List thumbnails (< 80.dp): title only, omits author/platform to prevent overlap
    COMPACT, // Grid cards & small previews (80.dp..114.dp): title + platform, non-overlapping layout
    FULL     // Hero detail & cover customizer (>= 115.dp): full editorial details
}

/**
 * Handcrafted literary paperback cover component supporting:
 * 1) Optional uploaded local photo cover (via Coil)
 * 2) Custom low-saturation solid-color cover with container-aware HORIZONTAL or VERTICAL typography
 *    that automatically simplifies metadata on miniature list thumbnails so elements never overlap.
 */
@Composable
fun BookCoverView(
    title: String,
    author: String,
    platform: String,
    coverType: CoverType,
    coverColorKey: String,
    coverOrientation: CoverOrientation,
    imageModel: Any? = null,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    compact: Boolean = false
) {
    val swatch = coverSwatchByKey(coverColorKey)
    val shape = RoundedCornerShape(
        topStart = 3.dp,
        bottomStart = 3.dp,
        topEnd = cornerRadius,
        bottomEnd = cornerRadius
    )

    Surface(
        modifier = modifier.aspectRatio(0.68f),
        shape = shape,
        shadowElevation = if (compact) 1.5.dp else 3.dp,
        border = BorderStroke(
            width = 0.6.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        color = swatch.background
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    // Subtle paperback spine crease on the left edge
                    val spineWidth = size.width * 0.08f
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.09f),
                                Color.Black.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            startX = 0f,
                            endX = spineWidth
                        ),
                        topLeft = Offset.Zero,
                        size = Size(spineWidth, size.height)
                    )
                }
        ) {
            if (coverType == CoverType.IMAGE && imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = "$title 封面",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val tier = when {
                    maxWidth < 80.dp -> CoverSizeTier.MINI
                    maxWidth < 115.dp || compact -> CoverSizeTier.COMPACT
                    else -> CoverSizeTier.FULL
                }
                when (coverOrientation) {
                    CoverOrientation.VERTICAL -> VerticalBookbindingCover(
                        title = title.ifBlank { "无题" },
                        author = author,
                        platform = platform,
                        swatch = swatch,
                        tier = tier
                    )
                    CoverOrientation.HORIZONTAL -> HorizontalBookbindingCover(
                        title = title.ifBlank { "无题" },
                        author = author,
                        platform = platform,
                        swatch = swatch,
                        tier = tier
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalBookbindingCover(
    title: String,
    author: String,
    platform: String,
    swatch: CoverColorSwatch,
    tier: CoverSizeTier
) {
    val cleanTitle = title.trim().ifBlank { "无题" }

    // Mini list thumbnail: omit author & platform completely; render a clean single vertical title strip.
    if (tier == CoverSizeTier.MINI) {
        val displayChars = cleanTitle.take(4)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(swatch.background)
                .padding(start = 8.dp, end = 5.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 0.5.dp,
                        color = swatch.accentLine.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(2.dp)
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = Modifier
                        .border(
                            width = 0.6.dp,
                            color = swatch.accentLine.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(1.5.dp)
                        )
                        .padding(horizontal = 3.5.dp, vertical = 4.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(0.5.dp)
                    ) {
                        displayChars.forEach { ch ->
                            Text(
                                text = ch.toString(),
                                fontFamily = LiteraryBookSerifFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp,
                                lineHeight = 11.5.sp,
                                color = swatch.titleInk
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val isFull = tier == CoverSizeTier.FULL
    val maxCharsPerCol = if (isFull) 6 else 5
    val columns = cleanTitle.take(maxCharsPerCol * 2).chunked(maxCharsPerCol)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(swatch.background)
            .padding(
                start = if (isFull) 13.dp else 9.dp,
                end = if (isFull) 10.dp else 7.dp,
                top = if (isFull) 12.dp else 8.dp,
                bottom = if (isFull) 11.dp else 8.dp
            )
    ) {
        // Non-overlapping Column layout: title cartouche takes top region, stamp sits cleanly below.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 0.6.dp,
                    color = swatch.accentLine.copy(alpha = 0.32f),
                    shape = RoundedCornerShape(2.dp)
                )
                .padding(if (isFull) 8.dp else 5.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = Modifier
                        .border(
                            width = 0.8.dp,
                            color = swatch.accentLine.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(2.dp)
                        )
                        .padding(
                            horizontal = if (isFull) 6.dp else 4.dp,
                            vertical = if (isFull) 6.dp else 4.dp
                        )
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isFull) 4.dp else 2.5.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        columns.asReversed().forEach { colText ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(0.5.dp)
                            ) {
                                colText.forEach { ch ->
                                    Text(
                                        text = ch.toString(),
                                        fontFamily = LiteraryBookSerifFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = if (isFull) 13.sp else 10.5.sp,
                                        lineHeight = if (isFull) 15.5.sp else 12.5.sp,
                                        color = swatch.titleInk
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom-left quiet metadata stamp (never overlaps title cartouche)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = if (isFull) 16.dp else 12.dp, height = 1.dp)
                        .background(swatch.accentLine.copy(alpha = 0.7f))
                )
                if (isFull && author.isNotBlank()) {
                    Text(
                        text = author,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = swatch.subtleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = platform,
                    fontSize = if (isFull) 9.sp else 8.sp,
                    lineHeight = if (isFull) 11.5.sp else 10.sp,
                    color = swatch.accentLine,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HorizontalBookbindingCover(
    title: String,
    author: String,
    platform: String,
    swatch: CoverColorSwatch,
    tier: CoverSizeTier
) {
    // Mini list thumbnail: omit platform & author; crisp top rule + title only.
    if (tier == CoverSizeTier.MINI) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(swatch.background)
                .padding(start = 9.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.7.dp)
                        .background(swatch.accentLine.copy(alpha = 0.5f))
                )
                Text(
                    text = title,
                    fontFamily = LiteraryBookSerifFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = swatch.titleInk,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(1.dp)
                    .background(swatch.accentLine.copy(alpha = 0.65f))
            )
        }
        return
    }

    val isFull = tier == CoverSizeTier.FULL
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(swatch.background)
            .padding(
                start = if (isFull) 15.dp else 11.dp,
                end = if (isFull) 12.dp else 8.dp,
                top = if (isFull) 14.dp else 10.dp,
                bottom = if (isFull) 12.dp else 9.dp
            ),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (isFull) 6.dp else 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isFull) 5.dp else 4.dp)
                        .clip(CircleShape)
                        .background(swatch.accentLine)
                )
                Text(
                    text = platform,
                    fontSize = if (isFull) 10.sp else 8.sp,
                    color = swatch.subtleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.7.dp)
                    .background(swatch.accentLine.copy(alpha = 0.45f))
            )
            Spacer(modifier = Modifier.height(if (isFull) 3.dp else 1.dp))
            Text(
                text = title,
                fontFamily = LiteraryBookSerifFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (isFull) 14.5.sp else 11.5.sp,
                lineHeight = if (isFull) 20.sp else 15.sp,
                color = swatch.titleInk,
                maxLines = if (isFull) 4 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(
                modifier = Modifier
                    .width(if (isFull) 22.dp else 16.dp)
                    .height(1.dp)
                    .background(swatch.accentLine.copy(alpha = 0.65f))
            )
            if (isFull && author.isNotBlank()) {
                Text(
                    text = author,
                    fontSize = 10.sp,
                    color = swatch.subtleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CoverColorSelector(
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(CoverColorPalette, key = { it.key }) { swatch ->
            val isSelected = swatch.key == selectedKey
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(swatch.key) }
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .testTag("cover_color_${swatch.key}")
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(swatch.background)
                        .border(
                            width = if (isSelected) 2.dp else 0.8.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "已选${swatch.label}",
                            tint = swatch.titleInk,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = swatch.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
