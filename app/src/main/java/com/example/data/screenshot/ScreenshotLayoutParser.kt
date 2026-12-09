package com.example.data.screenshot

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Kotlin parser extracting ONLY book title and author name from upper-half OCR lines
 * across Jinjiang, Qidian, Fanqie, Qimao, WeRead, and Douban Reading detail screenshots.
 *
 * Explicitly excludes OCR lines inside the detected cover rectangle so stylized cover art text
 * (e.g. vertical traditional Chinese titles on Jinjiang covers) never pollutes extraction.
 */
object ScreenshotLayoutParser {

    private val STATUS_BAR_PATTERNS = listOf(
        Regex("^\\d{1,2}:\\d{2}$"),
        Regex(".*(MB/s|KB/s|B/s).*", RegexOption.IGNORE_CASE),
        Regex("^(5G|4G|3G|HD|VoLTE|Wi-?Fi)$", RegexOption.IGNORE_CASE),
        Regex("^\\d{1,3}%?$")
    )

    private val GENERIC_NAV_TITLES = setOf(
        "详情", "书籍详情", "作品详情", "书本详情", "小说详情", "返回", "目录", "评论", "书架"
    )

    private val METADATA_PREFIXES = listOf(
        "类型", "字数", "点击", "积分", "状态", "标签", "最新更新", "更新", "简介", "作品简介",
        "内容简介", "目录", "评论", "评分", "荣誉墙", "秘密花园", "其它", "其他", "ID", "书号",
        "版权", "出版", "出版社", "译者", "出品方", "连载", "完结", "已完结", "连载中", "免费",
        "VIP", "会员", "加入书架", "已在书架", "开始阅读", "立即阅读", "免费阅读", "继续阅读",
        "已收藏", "收藏", "霸王票", "灌溉", "月票", "推荐票", "打赏", "作者专栏", "作者公告",
        "展开", "下载", "分享", "听书", "书友圈", "讨论", "主角", "配角", "一句话简介", "立意",
        "来源", "来自", "全部作品", "关注作者", "签约", "原创"
    )

    private val NON_AUTHOR_EXACT = setOf(
        "作者专栏", "作者公告", "作者有话说", "作者", "关注", "已关注", "全部作品", "开始阅读",
        "加入书架", "已在书架", "免费阅读", "立即阅读", "已收藏", "霸王票", "灌溉", "目录",
        "展开", "评论", "评分", "详情", "书籍详情", "作品详情", "简介", "听书", "下载", "分享"
    )

    private val EXPLICIT_AUTHOR_PREFIX = Regex("^作者\\s*[·•・:：\\-—\\s]\\s*(.+)$")
    private val EXPLICIT_AUTHOR_SUFFIX = Regex("^(.{1,22}?)\\s*(?:著|作者)\\s*[>›»]?$")
    private val AUTHOR_WITH_META_SEP = Regex(
        "^([^·•|｜/\\s]{1,18})\\s*[·•|｜/]\\s*(?:完结|连载|已完结|连载中|玄幻|奇幻|仙侠|都市|言情|科幻|历史|悬疑|轻小说|纯爱|百合|原创|武侠|游戏|体育|现实|短篇|古代|现代|青春|文学|小说|散文|\\d+\\.?\\d*万字).*$"
    )
    private val METADATA_CONTENT_REGEX = Regex(
        "(?:\\d+\\.?\\d*\\s*万字|\\d+\\s*人在读|\\d+\\s*人评分|\\d+\\s*条评论|\\d+\\.\\d+分|\\d{4}-\\d{2}-\\d{2})"
    )

    private val GENRE_OR_STATUS_TOKENS = setOf(
        "完结", "连载", "已完结", "连载中", "完本", "签约", "已签约", "原创", "玄幻", "奇幻",
        "仙侠", "都市", "言情", "科幻", "历史", "悬疑", "轻小说", "纯爱", "百合", "武侠", "游戏",
        "体育", "现实", "短篇", "古代", "现代", "青春", "文学", "小说", "作者专栏", "关注", "已关注"
    )

    fun parse(
        lines: List<OcrLineBox>,
        imageWidth: Int,
        fullImageHeight: Int,
        coverRect: PixelRect?
    ): ParsedScreenshotMeta {
        if (lines.isEmpty() || imageWidth <= 0 || fullImageHeight <= 0) {
            return ParsedScreenshotMeta()
        }

        val statusBarCutoffY = (fullImageHeight * 0.042f).roundToInt()
        val upperHalfCutoffY = (fullImageHeight * 0.48f).roundToInt()
        val coverExpandPx = (imageWidth * 0.01f).roundToInt().coerceIn(3, 12)

        // 1. Clean lines: drop status bar, lower-half noise, and ALL lines inside the detected cover art!
        val cleanLines = lines
            .map { it.copy(text = normalizeWhitespace(it.text)) }
            .filter { line ->
                line.text.isNotEmpty() &&
                    line.centerY >= statusBarCutoffY &&
                    line.centerY <= upperHalfCutoffY &&
                    !isStatusBarText(line.text) &&
                    !isInsideCover(line, coverRect, coverExpandPx)
            }
            .sortedWith(compareBy<OcrLineBox> { it.top }.thenBy { it.left })

        if (cleanLines.isEmpty()) return ParsedScreenshotMeta()

        // 2. Look for explicit author line first (helps anchor both Jinjiang and Qidian/Fanqie/WeRead)
        val explicitAuthorHit = findExplicitAuthor(cleanLines, imageWidth, fullImageHeight)

        // 3. Extract Book Title
        val titleHit = findBookTitle(
            lines = cleanLines,
            imageWidth = imageWidth,
            fullImageHeight = fullImageHeight,
            coverRect = coverRect,
            authorLine = explicitAuthorHit?.first
        )

        // 4. Resolve final author (use explicit hit, else positional line directly below title)
        val finalAuthor = explicitAuthorHit?.second
            ?: findPositionalAuthorBelowTitle(
                lines = cleanLines,
                titleLine = titleHit?.first,
                imageWidth = imageWidth,
                fullImageHeight = fullImageHeight
            )
            ?: ""

        val finalTitle = titleHit?.second.orEmpty()

        return ParsedScreenshotMeta(
            title = cleanTitle(finalTitle),
            author = cleanAuthor(finalAuthor)
        )
    }

    private fun findExplicitAuthor(
        lines: List<OcrLineBox>,
        imageWidth: Int,
        fullImageHeight: Int
    ): Pair<OcrLineBox, String>? {
        val headerMaxY = (fullImageHeight * 0.42f).roundToInt()
        val headerLines = lines.filter { it.centerY <= headerMaxY }

        // Priority 1: Explicit "作者·茶倪" / "作者：xxx"
        for (line in headerLines) {
            val match = EXPLICIT_AUTHOR_PREFIX.find(line.text) ?: continue
            val extracted = cleanAuthor(match.groupValues[1])
            if (extracted.isNotEmpty()) return line to extracted
        }

        // Priority 2: Explicit "爱潜水的乌贼 著" / "刘慈欣 作者"
        for (line in headerLines) {
            if (line.text in NON_AUTHOR_EXACT) continue
            val match = EXPLICIT_AUTHOR_SUFFIX.find(line.text) ?: continue
            val candidate = cleanAuthor(match.groupValues[1])
            if (candidate.isNotEmpty() && candidate !in NON_AUTHOR_EXACT) {
                return line to candidate
            }
        }

        // Priority 3: "爱潜水的乌贼 · 奇幻" / "三九音域 | 连载中"
        for (line in headerLines) {
            if (isMetadataLine(line.text)) continue
            val match = AUTHOR_WITH_META_SEP.find(line.text) ?: continue
            val candidate = cleanAuthor(match.groupValues[1])
            if (candidate.isNotEmpty() && candidate !in NON_AUTHOR_EXACT) {
                return line to candidate
            }
        }

        // Priority 4: WeRead / Fanqie chevron author line "余华 >" / "茶倪 ›" in header band
        val arrowRegex = Regex("^([^·•|｜/\\d]{1,18})\\s*[>›»]$")
        for (line in headerLines) {
            if (line.centerY < (fullImageHeight * 0.11f).roundToInt()) continue
            if (line.left > (imageWidth * 0.72f).roundToInt()) continue
            val match = arrowRegex.find(line.text) ?: continue
            val candidate = cleanAuthor(match.groupValues[1])
            if (candidate.isNotEmpty() && candidate !in NON_AUTHOR_EXACT && !isMetadataLine(candidate)) {
                return line to candidate
            }
        }

        return null
    }

    private fun findBookTitle(
        lines: List<OcrLineBox>,
        imageWidth: Int,
        fullImageHeight: Int,
        coverRect: PixelRect?,
        authorLine: OcrLineBox?
    ): Pair<OcrLineBox, String>? {
        val navBarMinY = (fullImageHeight * 0.038f).roundToInt()
        val navBarMaxY = if (coverRect != null) {
            minOf((fullImageHeight * 0.11f).roundToInt(), coverRect.top - 4)
        } else {
            (fullImageHeight * 0.095f).roundToInt()
        }
        val headerMinY = if (coverRect != null) {
            maxOf(navBarMinY, coverRect.top - (fullImageHeight * 0.015f).roundToInt())
        } else {
            (fullImageHeight * 0.075f).roundToInt()
        }

        // Case A: Jinjiang-style centered title inside top navigation bar (strictly above cover)
        val centeredNavCandidate = if (navBarMaxY > navBarMinY) {
            lines
                .filter { line ->
                    line.centerY in navBarMinY..navBarMaxY &&
                        abs(line.centerX - imageWidth / 2) <= (imageWidth * 0.18f).roundToInt() &&
                        line.text !in GENERIC_NAV_TITLES &&
                        !isMetadataLine(line.text) &&
                        line.text.length in 1..28
                }
                .maxByOrNull { it.height }
        } else null

        val headerLinesBesideCover = lines.filter { line ->
            line.centerY in headerMinY..(fullImageHeight * 0.38f).roundToInt() &&
                (coverRect == null || isInTitleZoneRelativeToCover(line, coverRect, imageWidth)) &&
                !isMetadataLine(line.text) &&
                line != authorLine &&
                line.text !in NON_AUTHOR_EXACT
        }

        val jinjiangAuthorAtTop = authorLine != null &&
            EXPLICIT_AUTHOR_PREFIX.containsMatchIn(authorLine.text) &&
            authorLine.centerY <= (fullImageHeight * 0.17f).roundToInt()

        if (centeredNavCandidate != null) {
            val hasProminentTitleAboveAuthor = headerLinesBesideCover.any { cand ->
                authorLine != null &&
                    cand.bottom <= authorLine.top + 6 &&
                    cand.height >= (centeredNavCandidate.height * 0.85f)
            }
            if (jinjiangAuthorAtTop || !hasProminentTitleAboveAuthor) {
                return centeredNavCandidate to centeredNavCandidate.text
            }
        }

        // Case B: Header large-font title (Qidian, Fanqie, Qimao, WeRead, Douban Reading)
        val headerCandidates = headerLinesBesideCover.filter { line ->
            // Exclude narrow right-edge buttons like "作者专栏" or icons
            line.left < (imageWidth * 0.72f).roundToInt() &&
                line.text.length in 1..32 &&
                !METADATA_CONTENT_REGEX.containsMatchIn(line.text) &&
                (authorLine == null || line.top <= authorLine.top + 8)
        }

        if (headerCandidates.isEmpty()) {
            return centeredNavCandidate?.let { it to it.text }
        }

        val maxLineHeight = headerCandidates.maxOf { it.height }.coerceAtLeast(1)
        val scored = headerCandidates.maxByOrNull { line ->
            var score = (line.height.toFloat() / maxLineHeight.toFloat()) * 100f
            // Strongly prefer lines strictly above the detected author line
            if (authorLine != null && line.bottom <= authorLine.top + 6) {
                score += 45f
            }
            // Prefer higher vertical placement within the header card
            val yRatio = line.centerY.toFloat() / fullImageHeight.toFloat()
            score += (0.36f - yRatio).coerceAtLeast(0f) * 80f
            // Prefer reasonable book title length (2..20 chars)
            if (line.text.length in 2..20) score += 15f
            if (line.text.length > 26) score -= 25f
            score
        } ?: return null

        // Check if the book title wraps onto a second line with matching font height & alignment
        val wrappedSecondLine = headerCandidates
            .filter { other ->
                other != scored &&
                    other.top >= scored.bottom - 4 &&
                    other.top <= scored.bottom + (scored.height * 0.85f).roundToInt() &&
                    other.height in (scored.height * 0.75f).roundToInt()..(scored.height * 1.25f).roundToInt() &&
                    (abs(other.left - scored.left) <= (imageWidth * 0.12f).roundToInt() ||
                        abs(other.centerX - scored.centerX) <= (imageWidth * 0.12f).roundToInt()) &&
                    (authorLine == null || other.bottom <= authorLine.top + 4) &&
                    !EXPLICIT_AUTHOR_PREFIX.containsMatchIn(other.text) &&
                    !EXPLICIT_AUTHOR_SUFFIX.containsMatchIn(other.text) &&
                    !AUTHOR_WITH_META_SEP.containsMatchIn(other.text)
            }
            .minByOrNull { it.top }

        val combinedTitle = if (wrappedSecondLine != null && (scored.text.length + wrappedSecondLine.text.length) <= 32) {
            "${scored.text}${wrappedSecondLine.text}"
        } else {
            scored.text
        }
        val anchorLine = wrappedSecondLine ?: scored
        return anchorLine to combinedTitle
    }

    private fun findPositionalAuthorBelowTitle(
        lines: List<OcrLineBox>,
        titleLine: OcrLineBox?,
        imageWidth: Int,
        fullImageHeight: Int
    ): String? {
        if (titleLine == null) return null
        val maxGap = maxOf((titleLine.height * 2.8f).roundToInt(), (fullImageHeight * 0.055f).roundToInt())

        val candidate = lines
            .filter { line ->
                line != titleLine &&
                    line.top >= titleLine.bottom - 2 &&
                    line.top <= titleLine.bottom + maxGap &&
                    (abs(line.left - titleLine.left) <= (imageWidth * 0.14f).roundToInt() ||
                        abs(line.centerX - titleLine.centerX) <= (imageWidth * 0.16f).roundToInt()) &&
                    !isMetadataLine(line.text) &&
                    !METADATA_CONTENT_REGEX.containsMatchIn(line.text) &&
                    line.text !in NON_AUTHOR_EXACT &&
                    line.text.length in 1..22
            }
            .minByOrNull { it.top }
            ?: return null

        val cleaned = cleanAuthor(candidate.text)
        return cleaned.takeIf { it.isNotEmpty() && it !in NON_AUTHOR_EXACT }
    }

    private fun isInTitleZoneRelativeToCover(
        line: OcrLineBox,
        coverRect: PixelRect,
        imageWidth: Int
    ): Boolean {
        val isCoverOnLeft = coverRect.centerX < (imageWidth * 0.42f).roundToInt()
        return if (isCoverOnLeft) {
            line.left >= coverRect.right - (imageWidth * 0.04f).roundToInt()
        } else {
            // Top-centered cover: title sits directly below cover
            line.top >= coverRect.bottom - 8
        }
    }

    private fun isInsideCover(line: OcrLineBox, coverRect: PixelRect?, expandPx: Int): Boolean {
        if (coverRect == null) return false
        return coverRect.containsPoint(line.centerX, line.centerY, expandPx) ||
            coverRect.overlapRatioWith(line) >= 0.45f
    }

    private fun isStatusBarText(text: String): Boolean {
        return STATUS_BAR_PATTERNS.any { it.matches(text) }
    }

    private fun isMetadataLine(text: String): Boolean {
        if (text in NON_AUTHOR_EXACT || text in GENERIC_NAV_TITLES) return true
        if (METADATA_PREFIXES.any { prefix ->
                text == prefix ||
                    text.startsWith("$prefix:") ||
                    text.startsWith("$prefix：") ||
                    text.startsWith("$prefix ") ||
                    text.startsWith("$prefix·")
            }
        ) {
            return true
        }
        return false
    }

    private fun normalizeWhitespace(raw: String): String {
        return raw.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()
    }

    private fun cleanTitle(raw: String): String {
        var cleaned = raw.trim()
        if (cleaned.startsWith("《") && cleaned.endsWith("》") && cleaned.length > 2) {
            cleaned = cleaned.substring(1, cleaned.length - 1).trim()
        }
        return cleaned.take(80)
    }

    private fun cleanAuthor(raw: String): String {
        var s = raw.trim()
        s = s.removePrefix("作者").trimStart('·', '•', '・', ':', '：', '-', '—', ' ')
        // Strip trailing UI affordances
        s = s.replace(Regex("\\s*(?:作者专栏|关注作者|已关注|关注|作品|著|作者)\\s*$"), "")
        s = s.trimEnd('>', '›', '»', '·', '•', '・', '|', '｜', '/', ' ')
        // If separated by dot/pipe/slash from genre/status info (e.g. "爱潜水的乌贼 · 奇幻"), keep left author token
        val sepParts = s.split(Regex("\\s*[·•|｜/]\\s*"))
        if (sepParts.size >= 2) {
            val tail = sepParts.drop(1).joinToString(" ")
            if (GENRE_OR_STATUS_TOKENS.any { tail.contains(it) } || tail.contains("万字")) {
                s = sepParts.first().trim()
            }
        }
        return s.trim().take(40)
    }
}
