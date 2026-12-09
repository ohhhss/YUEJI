package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.backup.BackupArchiveEngine
import com.example.data.local.BookDao
import com.example.data.local.CoverImageStore
import com.example.data.local.PreferencesStore
import com.example.data.local.QuoteEntity
import com.example.data.local.TimelineEventEntity
import com.example.data.local.UserPreferences
import com.example.data.local.YueJiDatabase
import com.example.data.local.toEntity
import com.example.data.local.toModel
import com.example.data.model.AuthorTagPattern
import com.example.data.model.BackupFrequency
import com.example.data.model.BookFilterState
import com.example.data.model.BookRecord
import com.example.data.model.BookSortOption
import com.example.data.model.CoverOrientation
import com.example.data.model.DatabaseHealthInfo
import com.example.data.model.ImportMode
import com.example.data.model.ImportPreview
import com.example.data.model.LocalBackupSummary
import com.example.data.model.QuoteRecord
import com.example.data.model.QuoteWithBook
import com.example.data.model.ReadingInsights
import com.example.data.model.ReadingStatus
import com.example.data.model.ShelfLayoutMode
import com.example.data.model.StatCount
import com.example.data.model.StatusEvaluation
import com.example.data.model.ThemeMode
import com.example.data.model.TimeRangeFilter
import com.example.data.model.TimelineEventRecord
import com.example.data.model.WebNovelPresets
import com.example.data.screenshot.OfflineScreenshotBookRecognizer
import com.example.data.screenshot.ScreenshotBookDraft
import com.example.data.weread.WeReadGatewayClient
import com.example.data.weread.WeReadSyncEngine
import com.example.data.weread.WeReadSyncOptions
import com.example.data.weread.WeReadSyncResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class YueJiRepository(
    private val context: Context,
    private val database: YueJiDatabase,
    private val bookDao: BookDao,
    val coverStore: CoverImageStore,
    val backupEngine: BackupArchiveEngine,
    val preferencesStore: PreferencesStore,
    private val weReadSyncEngine: WeReadSyncEngine,
    private val screenshotRecognizer: OfflineScreenshotBookRecognizer
) {

    private val autoBackupMutex = Mutex()
    private val weReadSyncMutex = Mutex()

    val allBooksFlow: Flow<List<BookRecord>> =
        bookDao.observeAllBooksWithQuotes().map { rows -> rows.map { it.toModel() } }

    val preferencesFlow: Flow<UserPreferences> = preferencesStore.preferencesFlow

    fun observeBook(bookId: Long): Flow<BookRecord?> =
        bookDao.observeBookWithQuotes(bookId).map { it?.toModel() }

    suspend fun insertBookWithInitials(
        book: BookRecord,
        recordDate: Long,
        initialStateNote: String,
        initialQuoteContent: String
    ): Long {
        val now = System.currentTimeMillis()
        val trimmedNote = initialStateNote.trim()
        val normalized = book.copy(
            title = book.title.trim(),
            author = book.author.trim(),
            platform = book.platform.trim().ifBlank { "其他" },
            mood = book.statusEvaluation.toLegacyMood(),
            wantReason = if (book.status == ReadingStatus.WANT) trimmedNote else book.wantReason.trim(),
            readingNote = if (book.status == ReadingStatus.READING) trimmedNote else book.readingNote.trim(),
            review = if (book.status == ReadingStatus.FINISHED) trimmedNote else book.review.trim(),
            dropReason = if (book.status == ReadingStatus.DROPPED) trimmedNote else book.dropReason.trim(),
            oneLineNote = book.oneLineNote.trim(),
            tags = book.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            startedAt = if (book.status == ReadingStatus.READING || book.status == ReadingStatus.FINISHED) recordDate else null,
            finishedAt = if (book.status == ReadingStatus.FINISHED) recordDate else null,
            createdAt = recordDate,
            updatedAt = now
        )

        val initialEvent = TimelineEventEntity(
            uuid = UUID.randomUUID().toString(),
            bookId = 0L,
            status = normalized.status.name,
            evaluation = normalized.statusEvaluation.name,
            note = trimmedNote,
            eventDate = recordDate,
            createdAt = now
        )

        val trimmedQuote = initialQuoteContent.trim()
        val initialQuote = if (trimmedQuote.isNotEmpty()) {
            QuoteEntity(
                uuid = UUID.randomUUID().toString(),
                bookId = 0L,
                content = trimmedQuote,
                createdAt = now
            )
        } else null

        return bookDao.insertBookWithInitials(
            book = normalized.toEntity(),
            initialEvent = initialEvent,
            initialQuote = initialQuote
        )
    }

    suspend fun saveBook(book: BookRecord): Long {
        val now = System.currentTimeMillis()
        val normalized = book.copy(
            title = book.title.trim(),
            author = book.author.trim(),
            platform = book.platform.trim().ifBlank { "其他" },
            mood = book.statusEvaluation.toLegacyMood(),
            oneLineNote = book.oneLineNote.trim(),
            wantReason = book.wantReason.trim(),
            readingNote = book.readingNote.trim(),
            review = book.review.trim(),
            dropReason = book.dropReason.trim(),
            tags = book.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            updatedAt = now,
            startedAt = book.startedAt ?: if (book.status == ReadingStatus.READING || book.status == ReadingStatus.FINISHED) now else null,
            finishedAt = if (book.status == ReadingStatus.FINISHED) (book.finishedAt ?: now) else book.finishedAt
        )
        return if (normalized.id == 0L) {
            bookDao.insertBook(normalized.toEntity())
        } else {
            bookDao.updateBook(normalized.toEntity())
            normalized.id
        }
    }

    suspend fun transitionBookStatus(
        book: BookRecord,
        newStatus: ReadingStatus,
        newEvaluation: StatusEvaluation,
        noteForState: String,
        eventDate: Long
    ) {
        val now = System.currentTimeMillis()
        val trimmedNote = noteForState.trim()
        val updatedBook = book.copy(
            status = newStatus,
            statusEvaluation = newEvaluation,
            mood = newEvaluation.toLegacyMood(),
            wantReason = if (newStatus == ReadingStatus.WANT && trimmedNote.isNotEmpty()) trimmedNote else book.wantReason,
            readingNote = if (newStatus == ReadingStatus.READING && trimmedNote.isNotEmpty()) trimmedNote else book.readingNote,
            review = if (newStatus == ReadingStatus.FINISHED && trimmedNote.isNotEmpty()) trimmedNote else book.review,
            dropReason = if (newStatus == ReadingStatus.DROPPED && trimmedNote.isNotEmpty()) trimmedNote else book.dropReason,
            startedAt = if (newStatus == ReadingStatus.READING) (book.startedAt ?: eventDate) else book.startedAt,
            finishedAt = if (newStatus == ReadingStatus.FINISHED) eventDate else book.finishedAt,
            updatedAt = now
        )
        bookDao.updateBookAndInsertTimelineEvent(
            book = updatedBook.toEntity(),
            event = TimelineEventEntity(
                uuid = UUID.randomUUID().toString(),
                bookId = book.id,
                status = newStatus.name,
                evaluation = newEvaluation.name,
                note = trimmedNote,
                eventDate = eventDate,
                createdAt = now
            )
        )
    }

    suspend fun saveTimelineEvent(bookId: Long, event: TimelineEventRecord): Long {
        val cleaned = event.copy(
            bookId = bookId,
            note = event.note.trim(),
            uuid = event.uuid.ifBlank { UUID.randomUUID().toString() }
        )
        val id = if (cleaned.id == 0L) {
            bookDao.insertTimelineEvent(cleaned.toEntity())
        } else {
            bookDao.updateTimelineEvent(cleaned.toEntity())
            cleaned.id
        }
        bookDao.touchBook(bookId)
        return id
    }

    suspend fun deleteTimelineEvent(bookId: Long, eventId: Long) {
        bookDao.deleteTimelineEventById(eventId)
        bookDao.touchBook(bookId)
    }

    suspend fun deleteBook(book: BookRecord) {
        bookDao.deleteBookById(book.id)
        coverStore.deleteCover(book.coverImageFileName)
    }

    suspend fun addOrUpdateQuote(bookId: Long, quote: QuoteRecord): Long {
        val cleaned = quote.copy(
            bookId = bookId,
            content = quote.content.trim(),
            chapterRef = quote.chapterRef.trim(),
            thought = quote.thought.trim(),
            uuid = quote.uuid.ifBlank { UUID.randomUUID().toString() }
        )
        val quoteId = if (cleaned.id == 0L) {
            bookDao.insertQuote(cleaned.toEntity())
        } else {
            bookDao.updateQuote(cleaned.toEntity())
            cleaned.id
        }
        bookDao.touchBook(bookId)
        return quoteId
    }

    suspend fun deleteQuote(bookId: Long, quoteId: Long) {
        bookDao.deleteQuoteById(quoteId)
        bookDao.touchBook(bookId)
    }

    suspend fun importCoverPhoto(uri: Uri): String? = coverStore.importCoverFromUri(uri)

    suspend fun importCoverFromFile(file: File): String? = coverStore.importCoverFromFile(file)

    suspend fun removeCoverPhoto(fileName: String?) = coverStore.deleteCover(fileName)

    suspend fun recognizeBookScreenshot(uri: Uri): ScreenshotBookDraft =
        screenshotRecognizer.recognizeFromUri(uri)

    suspend fun cleanupTempScreenshotCover(file: File?) =
        screenshotRecognizer.cleanupTempCrop(file)

    suspend fun checkDatabaseHealth(): DatabaseHealthInfo {
        val check = database.runIntegrityCheck(context)
        val (coverCount, coverBytes) = coverStore.getStorageStats()
        return DatabaseHealthInfo(
            isHealthy = check.isHealthy,
            walEnabled = check.walEnabled,
            syncFullEnabled = check.syncFullEnabled,
            checkMessage = check.message,
            databaseSizeBytes = check.databaseSizeBytes,
            coverFilesCount = coverCount,
            coverStorageBytes = coverBytes,
            lastCheckedAt = System.currentTimeMillis()
        )
    }

    suspend fun getLocalBackupSummary(): LocalBackupSummary = withContext(Dispatchers.IO) {
        backupEngine.getLocalBackupSummary()
    }

    suspend fun runAutoBackupIfDue(force: Boolean = false): Boolean = autoBackupMutex.withLock {
        val prefs = preferencesFlow.first()
        if (!force && prefs.backupFrequency == BackupFrequency.OFF) return@withLock false
        val now = System.currentTimeMillis()
        if (!force && (now - prefs.lastAutoBackupAt) < prefs.backupFrequency.intervalMillis) {
            return@withLock false
        }
        val books = bookDao.getAllBooksWithQuotesOnce().map { it.toModel() }
        if (!force && books.isEmpty()) return@withLock false
        backupEngine.runAutoBackupSnapshot(books = books, safTreeUriString = prefs.safBackupTreeUri)
        preferencesStore.setLastAutoBackupAt(now)
        true
    }

    suspend fun exportZipToUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val books = bookDao.getAllBooksWithQuotesOnce().map { it.toModel() }
        val out = context.contentResolver.openOutputStream(uri) ?: error("无法写入目标文件")
        out.use { stream ->
            backupEngine.writeFullZipArchive(books = books, outputStream = stream, includeDatabaseSnapshot = true)
        }
        books.size
    }

    suspend fun exportJsonToUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val books = bookDao.getAllBooksWithQuotesOnce().map { it.toModel() }
        val json = backupEngine.serializePayloadToJson(books)
        val out = context.contentResolver.openOutputStream(uri) ?: error("无法写入目标文件")
        out.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
        }
        books.size
    }

    suspend fun createShareableBackupZip(): File {
        val books = bookDao.getAllBooksWithQuotesOnce().map { it.toModel() }
        return backupEngine.createShareableZipFile(books)
    }

    suspend fun inspectImportFile(uri: Uri, displayName: String): Result<ImportPreview> =
        backupEngine.inspectBackupUri(uri, displayName)

    suspend fun executeImport(preview: ImportPreview, mode: ImportMode): Pair<Int, Int> =
        withContext(Dispatchers.IO) {
            val confinedTempDir = resolveConfinedImportCoverDir(preview.extractedCoverDirPath)
            try {
                val bundles = backupEngine.decodePayloadToBundles(preview.payloadJson)

                if (confinedTempDir != null && confinedTempDir.exists() && confinedTempDir.isDirectory) {
                    confinedTempDir.listFiles()?.forEach { coverFile ->
                        if (coverFile.isFile) {
                            coverStore.copyRestoredCover(coverFile, coverFile.name)
                        }
                    }
                }

                when (mode) {
                    ImportMode.MERGE -> bookDao.mergeBooksAndQuotes(bundles)
                    ImportMode.REPLACE -> bookDao.replaceAllBooksAndQuotes(bundles)
                }

                val currentBooks = bookDao.getAllBooksWithQuotesOnce().map { it.toModel() }
                val referenced = currentBooks.mapNotNull { it.coverImageFileName }.toSet()
                coverStore.pruneOrphanCovers(referenced)

                bundles.size to bundles.sumOf { it.quotes.size }
            } finally {
                confinedTempDir?.deleteRecursively()
            }
        }

    suspend fun cleanupImportTempDir(dirPath: String?) = withContext(Dispatchers.IO) {
        resolveConfinedImportCoverDir(dirPath)?.deleteRecursively()
    }

    private fun resolveConfinedImportCoverDir(dirPath: String?): File? {
        if (dirPath.isNullOrBlank()) return null
        val exportsRoot = runCatching { File(context.filesDir, "exports").canonicalPath }.getOrNull() ?: return null
        val candidate = File(dirPath)
        val candidateCanonical = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        if (!candidateCanonical.startsWith(exportsRoot + File.separator)) return null
        if (!candidate.name.startsWith("import_covers_")) return null
        return candidate
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferencesStore.setThemeMode(mode)
    suspend fun setShelfLayoutMode(mode: ShelfLayoutMode) = preferencesStore.setShelfLayoutMode(mode)
    suspend fun setDefaultCoverOrientation(orientation: CoverOrientation) =
        preferencesStore.setDefaultCoverOrientation(orientation)
    suspend fun setBackupFrequency(frequency: BackupFrequency) = preferencesStore.setBackupFrequency(frequency)
    suspend fun setSafBackupTree(uriString: String?, label: String?) =
        preferencesStore.setSafBackupTree(uriString, label)

    suspend fun saveWeReadApiKey(rawKey: String) = preferencesStore.saveWeReadApiKey(rawKey)
    suspend fun clearWeReadApiKey() = preferencesStore.clearWeReadApiKey()
    suspend fun setWeReadSyncNotes(enabled: Boolean) = preferencesStore.setWeReadSyncNotes(enabled)
    suspend fun setWeReadSyncCovers(enabled: Boolean) = preferencesStore.setWeReadSyncCovers(enabled)
    suspend fun setWeReadIncludeSecretBooks(enabled: Boolean) = preferencesStore.setWeReadIncludeSecretBooks(enabled)

    suspend fun syncFromWeRead(onProgress: (String) -> Unit): WeReadSyncResult = weReadSyncMutex.withLock {
        val apiKey = preferencesStore.getWeReadApiKey()
            ?.takeIf { it.isNotBlank() }
            ?: error("请先输入并保存微信读书 API Key")
        val prefs = preferencesFlow.first()
        val options = WeReadSyncOptions(
            syncNotes = prefs.weReadSyncNotes,
            syncCovers = prefs.weReadSyncCovers,
            includeSecretBooks = prefs.weReadIncludeSecretBooks
        )
        val result = weReadSyncEngine.sync(
            apiKey = apiKey,
            options = options,
            defaultOrientation = prefs.defaultCoverOrientation,
            onProgress = onProgress
        )
        val summary = buildString {
            append("共拉取 ${result.totalFetchedBooks} 本书")
            if (result.addedQuotes > 0) append(" · 新增 ${result.addedQuotes} 条摘录")
            if (result.downloadedCovers > 0) append(" · ${result.downloadedCovers} 张封面")
            if (result.skippedNoteBooks > 0) append(" · ${result.skippedNoteBooks} 本笔记稍后重试")
        }
        preferencesStore.recordWeReadSyncResult(
            timestamp = System.currentTimeMillis(),
            summary = summary
        )
        result
    }

    fun applyFilters(books: List<BookRecord>, filter: BookFilterState): List<BookRecord> {
        val now = System.currentTimeMillis()
        val cutoffMillis = when (filter.timeRange) {
            TimeRangeFilter.ALL -> 0L
            TimeRangeFilter.THIS_WEEK -> now - 7L * 24L * 60L * 60L * 1000L
            TimeRangeFilter.THIS_MONTH -> now - 30L * 24L * 60L * 60L * 1000L
            TimeRangeFilter.THIS_YEAR -> now - 365L * 24L * 60L * 60L * 1000L
        }
        val q = filter.query.trim().lowercase()

        val filtered = books.filter { book ->
            val matchesQuery = q.isEmpty() ||
                book.title.lowercase().contains(q) ||
                book.author.lowercase().contains(q) ||
                book.platform.lowercase().contains(q) ||
                book.statusEvaluation.label.lowercase().contains(q) ||
                book.oneLineNote.lowercase().contains(q) ||
                book.wantReason.lowercase().contains(q) ||
                book.readingNote.lowercase().contains(q) ||
                book.review.lowercase().contains(q) ||
                book.dropReason.lowercase().contains(q) ||
                book.tags.any { it.lowercase().contains(q) } ||
                book.quotes.any { it.content.lowercase().contains(q) } ||
                book.timelineEvents.any { it.note.lowercase().contains(q) }

            val matchesPlatform = filter.platforms.isEmpty() || book.platform in filter.platforms
            val matchesStatus = filter.statuses.isEmpty() || book.status in filter.statuses
            val matchesEvaluation = filter.evaluations.isEmpty() || book.statusEvaluation in filter.evaluations
            val matchesTags = filter.tags.isEmpty() || filter.tags.all { it in book.tags }
            val matchesMinRating = filter.minRating == null || (book.rating != null && book.rating >= filter.minRating)
            val matchesTime = cutoffMillis == 0L || book.updatedAt >= cutoffMillis

            matchesQuery && matchesPlatform && matchesStatus && matchesEvaluation &&
                matchesTags && matchesMinRating && matchesTime
        }

        return when (filter.sortOption) {
            BookSortOption.RECENT_UPDATED -> filtered.sortedByDescending { it.updatedAt }
            BookSortOption.RATING_DESC -> filtered.sortedWith(
                compareByDescending<BookRecord> { it.rating ?: -1f }
                    .thenByDescending { it.statusEvaluation.weight }
                    .thenByDescending { it.updatedAt }
            )
            BookSortOption.MOOD_DESC -> filtered.sortedWith(
                compareByDescending<BookRecord> { it.statusEvaluation.weight }
                    .thenByDescending { it.rating ?: -1f }
                    .thenByDescending { it.updatedAt }
            )
            BookSortOption.TITLE_ASC -> filtered.sortedBy { it.title }
        }
    }

    fun computeInsights(books: List<BookRecord>): ReadingInsights {
        if (books.isEmpty()) return ReadingInsights()

        val allQuotes = books.flatMap { book ->
            book.quotes.map { quote ->
                QuoteWithBook(
                    quote = quote,
                    bookId = book.id,
                    bookTitle = book.title,
                    bookAuthor = book.author,
                    platform = book.platform
                )
            }
        }

        val rated = books.mapNotNull { it.rating }
        val avgRating = if (rated.isNotEmpty()) rated.average().toFloat() else null

        val tagCounts = books.flatMap { it.tags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
        val maxTagCount = (tagCounts.firstOrNull()?.value ?: 1).coerceAtLeast(1)
        val topTags = tagCounts.map { (tag, count) ->
            StatCount(tag, count, count.toFloat() / maxTagCount.toFloat())
        }

        val platformGroups = books.groupingBy { it.platform }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
        val platformStats = platformGroups.map { (platform, count) ->
            StatCount(platform, count, count.toFloat() / books.size.toFloat())
        }

        val rereadWorthy = books.filter { book ->
            book.status != ReadingStatus.DROPPED && (
                "值得二刷" in book.tags ||
                    book.statusEvaluation == StatusEvaluation.FINISHED_AMAZING ||
                    (book.rating != null && book.rating >= 8.5f)
                )
        }.sortedWith(
            compareByDescending<BookRecord> { "值得二刷" in it.tags }
                .thenByDescending { it.statusEvaluation == StatusEvaluation.FINISHED_AMAZING }
                .thenByDescending { it.rating ?: 0f }
                .thenByDescending { it.updatedAt }
        )

        val droppedBooks = books.filter { it.status == ReadingStatus.DROPPED }
        val droppedDenom = droppedBooks.size.coerceAtLeast(1)
        val droppedEvalStats = ReadingStatus.DROPPED.evaluations().mapNotNull { ev ->
            val count = droppedBooks.count { it.statusEvaluation == ev }
            if (count == 0) null
            else StatCount(ev.label, count, count.toFloat() / droppedDenom.toFloat())
        }.sortedByDescending { it.count }

        val dropTagMap = droppedBooks.flatMap { book ->
            val relevantTags = book.tags.filter { it in WebNovelPresets.commonDropTags }
            relevantTags.ifEmpty { book.tags.take(2) }
        }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6)

        val droppedReasonTags = dropTagMap.map { (tag, count) ->
            StatCount(tag, count, (count.toFloat() / droppedDenom.toFloat()).coerceIn(0f, 1f))
        }

        val authorTagPatterns = books
            .filter { it.author.isNotBlank() }
            .groupBy { it.author }
            .filter { it.value.size >= 2 }
            .map { (author, authorBooks) ->
                val frequentTags = authorBooks.flatMap { it.tags }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(3)
                    .map { it.key }
                AuthorTagPattern(
                    author = author,
                    bookCount = authorBooks.size,
                    topTags = frequentTags
                )
            }
            .sortedByDescending { it.bookCount }
            .take(4)

        return ReadingInsights(
            totalBooks = books.size,
            finishedCount = books.count { it.status == ReadingStatus.FINISHED },
            readingCount = books.count { it.status == ReadingStatus.READING },
            droppedCount = droppedBooks.size,
            wantCount = books.count { it.status == ReadingStatus.WANT },
            totalQuotes = allQuotes.size,
            averageRating = avgRating,
            topTags = topTags,
            platformStats = platformStats,
            droppedEvaluationStats = droppedEvalStats,
            rereadWorthyBooks = rereadWorthy,
            droppedReasonTags = droppedReasonTags,
            droppedBooksWithReason = droppedBooks.filter { it.dropReason.isNotBlank() || it.tags.isNotEmpty() },
            authorTagPatterns = authorTagPatterns,
            allQuotes = allQuotes
        )
    }

    companion object {
        fun create(context: Context): YueJiRepository {
            val appContext = context.applicationContext
            val db = YueJiDatabase.getInstance(appContext)
            val coverStore = CoverImageStore(appContext)
            val backupEngine = BackupArchiveEngine(appContext, db, coverStore)
            val prefs = PreferencesStore(appContext)
            val weReadClient = WeReadGatewayClient()
            val weReadSyncEngine = WeReadSyncEngine(
                client = weReadClient,
                bookDao = db.bookDao(),
                coverStore = coverStore
            )
            val screenshotRecognizer = OfflineScreenshotBookRecognizer(appContext)
            return YueJiRepository(
                context = appContext,
                database = db,
                bookDao = db.bookDao(),
                coverStore = coverStore,
                backupEngine = backupEngine,
                preferencesStore = prefs,
                weReadSyncEngine = weReadSyncEngine,
                screenshotRecognizer = screenshotRecognizer
            )
        }
    }
}
