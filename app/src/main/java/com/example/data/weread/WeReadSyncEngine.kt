package com.example.data.weread

import com.example.data.local.BookDao
import com.example.data.local.BookEntity
import com.example.data.local.CoverImageStore
import com.example.data.local.ImportedBookBundle
import com.example.data.local.QuoteEntity
import com.example.data.local.TimelineEventEntity
import com.example.data.local.encodeTags
import com.example.data.model.CoverOrientation
import com.example.data.model.CoverType
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import com.example.ui.theme.CoverColorPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Coordinates fetching WeRead shelf, notebooks, highlights, personal thoughts, and cover images,
 * converting them into non-destructive YueJi Room bundles.
 */
class WeReadSyncEngine(
    private val client: WeReadGatewayClient,
    private val bookDao: BookDao,
    private val coverStore: CoverImageStore
) {

    suspend fun sync(
        apiKey: String,
        options: WeReadSyncOptions,
        defaultOrientation: CoverOrientation,
        onProgress: (String) -> Unit
    ): WeReadSyncResult = withContext(Dispatchers.IO) {
        onProgress("正在连接微信读书并拉取书架…")
        val shelf = client.fetchShelf(apiKey)

        val notebooks = if (options.syncNotes) {
            onProgress("正在拉取笔记本目录…")
            runCatching { client.fetchAllNotebooks(apiKey) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val shelfBooksById = shelf.books
            .filter { it.bookId.isNotBlank() }
            .associateBy { it.bookId }

        val notebookById = notebooks
            .filter { it.bookId.isNotBlank() }
            .associateBy { it.bookId }

        // Build map of WeRead bookshelf archive names -> tags per bookId
        val archiveTagsByBookId = mutableMapOf<String, MutableList<String>>()
        shelf.archive.forEach { group ->
            val groupName = group.name.trim().take(24)
            if (groupName.isNotEmpty()) {
                group.bookIds.forEach { bid ->
                    archiveTagsByBookId.getOrPut(bid) { mutableListOf() }.add(groupName)
                }
            }
        }

        // Determine unique target bookIds honoring user's secret-book privacy toggle
        val secretBookIds = shelf.books.filter { it.secret == 1 }.map { it.bookId }.toSet()
        val candidateBookIds = (shelfBooksById.keys + notebookById.keys)
            .filter { bid -> options.includeSecretBooks || bid !in secretBookIds }
            .distinct()

        if (candidateBookIds.isEmpty()) {
            return@withContext WeReadSyncResult(
                totalFetchedBooks = 0,
                addedOrUpdatedBooks = 0,
                addedQuotes = 0,
                downloadedCovers = 0
            )
        }

        val bookmarksByBook = mutableMapOf<String, WeReadBookmarkListResponse>()
        val reviewsByBook = mutableMapOf<String, List<WeReadMineReviewBody>>()
        var skippedNoteBooks = 0

        if (options.syncNotes) {
            val booksWithNotes = candidateBookIds.filter { bid ->
                val nb = notebookById[bid]
                nb != null && (nb.noteCount > 0 || nb.bookmarkCount > 0 || nb.reviewCount > 0)
            }
            booksWithNotes.forEachIndexed { idx, bid ->
                val nb = notebookById[bid]
                val titleHint = shelfBooksById[bid]?.title?.ifBlank { nb?.book?.title }
                    ?: nb?.book?.title
                    ?: bid
                onProgress("正在同步笔记 (${idx + 1}/${booksWithNotes.size})：《${titleHint.take(12)}》")

                var hadError = false
                if ((nb?.noteCount ?: 0) > 0 || (nb?.bookmarkCount ?: 0) > 0) {
                    runCatching { client.fetchBookmarks(apiKey, bid) }
                        .onSuccess { bookmarksByBook[bid] = it }
                        .onFailure { hadError = true }
                }
                if ((nb?.reviewCount ?: 0) > 0) {
                    runCatching { client.fetchAllMyReviews(apiKey, bid) }
                        .onSuccess { reviewsByBook[bid] = it }
                        .onFailure { hadError = true }
                }
                if (hadError) skippedNoteBooks++
            }
        }

        // Download covers only for books that don't already have a local cover image
        val coverFilesByBook = mutableMapOf<String, String>()
        var downloadedCovers = 0
        if (options.syncCovers) {
            val existingBooks = bookDao.getAllBooksWithQuotesOnce().associateBy { it.book.uuid }
            val coverCandidates = candidateBookIds.mapNotNull { bid ->
                val existing = existingBooks["weread_book_$bid"]
                if (!existing?.book?.coverImageFileName.isNullOrBlank()) return@mapNotNull null
                val url = shelfBooksById[bid]?.cover?.takeIf { it.isNotBlank() }
                    ?: notebookById[bid]?.book?.cover?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                bid to url
            }

            coverCandidates.forEachIndexed { idx, (bid, coverUrl) ->
                if (idx % 3 == 0 || idx == coverCandidates.lastIndex) {
                    onProgress("正在保存本地封面 (${idx + 1}/${coverCandidates.size})…")
                }
                val bytes = client.downloadCoverBytes(coverUrl)
                if (bytes != null) {
                    val savedFileName = coverStore.importCoverFromBytes(bytes)
                    if (savedFileName != null) {
                        coverFilesByBook[bid] = savedFileName
                        downloadedCovers++
                    }
                }
            }
        }

        onProgress("正在合并书目、金句与时间线…")
        val bundles = buildBundles(
            bookIds = candidateBookIds,
            shelfBooksById = shelfBooksById,
            notebookById = notebookById,
            archiveTagsByBookId = archiveTagsByBookId,
            bookmarksByBook = bookmarksByBook,
            reviewsByBook = reviewsByBook,
            coverFilesByBook = coverFilesByBook,
            defaultOrientation = defaultOrientation
        )

        val (addedOrUpdatedBooks, addedQuotes) = bookDao.mergeWeReadSyncBundles(bundles)
        WeReadSyncResult(
            totalFetchedBooks = bundles.size,
            addedOrUpdatedBooks = addedOrUpdatedBooks,
            addedQuotes = addedQuotes,
            downloadedCovers = downloadedCovers,
            skippedNoteBooks = skippedNoteBooks
        )
    }

    companion object {
        fun toEpochMillis(rawTimestamp: Long, fallback: Long): Long {
            return when {
                rawTimestamp <= 0L -> fallback
                rawTimestamp < 10_000_000_000L -> rawTimestamp * 1000L
                else -> rawTimestamp
            }
        }

        /**
         * Pure transformation from WeRead DTOs into YueJi Room ImportedBookBundle records.
         */
        fun buildBundles(
            bookIds: List<String>,
            shelfBooksById: Map<String, WeReadShelfBook>,
            notebookById: Map<String, WeReadNotebookItem>,
            archiveTagsByBookId: Map<String, List<String>>,
            bookmarksByBook: Map<String, WeReadBookmarkListResponse>,
            reviewsByBook: Map<String, List<WeReadMineReviewBody>>,
            coverFilesByBook: Map<String, String>,
            defaultOrientation: CoverOrientation = CoverOrientation.VERTICAL,
            nowMillis: Long = System.currentTimeMillis()
        ): List<ImportedBookBundle> {
            return bookIds.mapNotNull { bid ->
                val shelfBook = shelfBooksById[bid]
                val notebook = notebookById[bid]
                val title = (shelfBook?.title?.trim().orEmpty().ifBlank {
                    notebook?.book?.title?.trim().orEmpty()
                }).take(200)
                if (title.isEmpty()) return@mapNotNull null

                val author = (shelfBook?.author?.trim().orEmpty().ifBlank {
                    notebook?.book?.author?.trim().orEmpty()
                }).take(120)

                val category = shelfBook?.category?.trim().orEmpty().ifBlank {
                    notebook?.book?.category?.trim().orEmpty()
                }

                val isFinished = shelfBook?.finishReading == 1 ||
                    notebook?.markedStatus == 1 ||
                    (notebook?.readingProgress ?: 0) >= 100
                val hasStarted = (shelfBook?.readUpdateTime ?: 0L) > 0L ||
                    (notebook?.readingProgress ?: 0) > 0 ||
                    (notebook?.noteCount ?: 0) > 0 ||
                    (notebook?.bookmarkCount ?: 0) > 0 ||
                    (notebook?.reviewCount ?: 0) > 0

                val status = when {
                    isFinished -> ReadingStatus.FINISHED
                    hasStarted -> ReadingStatus.READING
                    else -> ReadingStatus.WANT
                }
                val evaluation = when (status) {
                    ReadingStatus.FINISHED -> StatusEvaluation.FINISHED_GOOD
                    ReadingStatus.READING -> StatusEvaluation.READING_SMOOTH
                    ReadingStatus.WANT -> StatusEvaluation.WANT_CURIOUS
                    ReadingStatus.DROPPED -> StatusEvaluation.DROPPED_BORING
                }

                val rawEventSeconds = maxOf(
                    shelfBook?.readUpdateTime ?: 0L,
                    notebook?.sort ?: 0L,
                    shelfBook?.updateTime ?: 0L
                )
                val eventMillis = toEpochMillis(rawEventSeconds, nowMillis)

                // Assemble chapter lookup map
                val bookmarkResp = bookmarksByBook[bid]
                val chapterMap = bookmarkResp?.chapters
                    ?.associate { it.chapterUid to it.title.trim() }
                    ?: emptyMap()

                val myReviews = reviewsByBook[bid].orEmpty()
                val highlightThoughtsByAbstract = mutableMapOf<String, String>()
                val highlightThoughtsByRange = mutableMapOf<String, String>()
                val standaloneReviews = mutableListOf<String>()
                val extraQuotesFromReviews = mutableListOf<QuoteEntity>()

                // First index reviews by range/abstract to attach onto matching highlights
                myReviews.forEach { rev ->
                    val content = rev.content.trim().take(2000)
                    val abstractText = rev.abstractText?.trim().orEmpty().take(4000)
                    val range = rev.range?.trim().orEmpty()
                    if (abstractText.isNotEmpty()) {
                        if (range.isNotEmpty() && content.isNotEmpty()) {
                            highlightThoughtsByRange[range] = content
                        }
                        if (content.isNotEmpty()) {
                            highlightThoughtsByAbstract[abstractText] = content
                        }
                    } else if (content.isNotEmpty()) {
                        standaloneReviews.add(content)
                    }
                }

                val matchedAbstracts = mutableSetOf<String>()
                val matchedRanges = mutableSetOf<String>()
                val quoteEntities = mutableListOf<QuoteEntity>()

                bookmarkResp?.updated.orEmpty().forEach { bm ->
                    val text = bm.markText.trim().take(4000)
                    if (text.isEmpty()) return@forEach
                    val range = bm.range?.trim().orEmpty()
                    val thought = when {
                        range.isNotEmpty() && highlightThoughtsByRange.containsKey(range) -> {
                            matchedRanges.add(range)
                            highlightThoughtsByRange[range].orEmpty()
                        }
                        highlightThoughtsByAbstract.containsKey(text) -> {
                            matchedAbstracts.add(text)
                            highlightThoughtsByAbstract[text].orEmpty()
                        }
                        else -> ""
                    }
                    val chapterTitle = chapterMap[bm.chapterUid].orEmpty().take(120)
                    val quoteUuid = "weread_bm_${bm.bookmarkId.ifBlank { "${bid}_${text.hashCode()}" }}".take(64)
                    quoteEntities.add(
                        QuoteEntity(
                            id = 0L,
                            uuid = quoteUuid,
                            bookId = 0L,
                            content = text,
                            chapterRef = chapterTitle,
                            thought = thought,
                            createdAt = toEpochMillis(bm.createTime, eventMillis)
                        )
                    )
                }

                // Add any highlight-linked thoughts whose highlight wasn't in bookmarklist
                myReviews.forEach { rev ->
                    val abstractText = rev.abstractText?.trim().orEmpty().take(4000)
                    val range = rev.range?.trim().orEmpty()
                    if (abstractText.isNotEmpty() &&
                        abstractText !in matchedAbstracts &&
                        (range.isEmpty() || range !in matchedRanges)
                    ) {
                        val chapterTitle = rev.chapterName?.trim().orEmpty()
                            .ifBlank { chapterMap[rev.chapterUid].orEmpty() }
                            .take(120)
                        val rvId = rev.reviewId?.takeIf { it.isNotBlank() } ?: "${rev.createTime}_${abstractText.hashCode()}"
                        extraQuotesFromReviews.add(
                            QuoteEntity(
                                id = 0L,
                                uuid = "weread_rv_$rvId".take(64),
                                bookId = 0L,
                                content = abstractText,
                                chapterRef = chapterTitle,
                                thought = rev.content.trim().take(2000),
                                createdAt = toEpochMillis(rev.createTime, eventMillis)
                            )
                        )
                    }
                }
                quoteEntities.addAll(extraQuotesFromReviews)

                val combinedBookReview = standaloneReviews.distinct().joinToString("\n\n").take(10000)
                val progressNote = notebook?.readingProgress?.takeIf { it in 1..99 }
                    ?.let { "微信读书进度 $it%" }
                    .orEmpty()

                val tags = buildList {
                    category.split('-', '/', '·', ' ')
                        .map { it.trim() }
                        .filter { it.length in 2..16 }
                        .take(2)
                        .forEach { add(it) }
                    archiveTagsByBookId[bid].orEmpty().take(3).forEach { add(it) }
                }.distinct()

                val savedCoverFile = coverFilesByBook[bid]
                val paletteIndex = abs(bid.hashCode()) % CoverColorPalette.size
                val colorKey = CoverColorPalette[paletteIndex].key

                val bookEntity = BookEntity(
                    id = 0L,
                    uuid = "weread_book_$bid".take(64),
                    title = title,
                    author = author,
                    platform = "微信读书",
                    status = status.name,
                    statusEvaluation = evaluation.name,
                    mood = evaluation.toLegacyMood().name,
                    rating = null,
                    oneLineNote = "",
                    wantReason = "",
                    readingNote = if (status == ReadingStatus.READING) {
                        combinedBookReview.ifBlank { progressNote }
                    } else "",
                    review = if (status == ReadingStatus.FINISHED) combinedBookReview else "",
                    dropReason = "",
                    tagsSerialized = encodeTags(tags),
                    coverType = if (savedCoverFile != null) CoverType.IMAGE.name else CoverType.SOLID.name,
                    coverColorKey = colorKey,
                    coverOrientation = defaultOrientation.name,
                    coverImageFileName = savedCoverFile,
                    startedAt = if (status == ReadingStatus.READING || status == ReadingStatus.FINISHED) eventMillis else null,
                    finishedAt = if (status == ReadingStatus.FINISHED) eventMillis else null,
                    createdAt = eventMillis,
                    updatedAt = eventMillis
                )

                val timelineNote = when {
                    status == ReadingStatus.FINISHED && combinedBookReview.isNotBlank() -> combinedBookReview.take(120)
                    status == ReadingStatus.FINISHED -> "从微信读书同步（已读完）"
                    progressNote.isNotEmpty() -> "从微信读书同步（$progressNote）"
                    else -> "从微信读书书架同步"
                }

                val timelineEvents = listOf(
                    TimelineEventEntity(
                        id = 0L,
                        uuid = "weread_tl_${bid}_${status.name.lowercase()}".take(64),
                        bookId = 0L,
                        status = status.name,
                        evaluation = evaluation.name,
                        note = timelineNote,
                        eventDate = eventMillis,
                        createdAt = nowMillis
                    )
                )

                ImportedBookBundle(
                    book = bookEntity,
                    quotes = quoteEntities,
                    timelineEvents = timelineEvents
                )
            }
        }
    }
}
