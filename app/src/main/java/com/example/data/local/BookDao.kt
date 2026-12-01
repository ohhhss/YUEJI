package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class ImportedBookBundle(
    val book: BookEntity,
    val quotes: List<QuoteEntity>,
    val timelineEvents: List<TimelineEventEntity>
)

@Dao
interface BookDao {

    @Transaction
    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    fun observeAllBooksWithQuotes(): Flow<List<BookWithQuotesRow>>

    @Transaction
    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    suspend fun getAllBooksWithQuotesOnce(): List<BookWithQuotesRow>

    @Transaction
    @Query("SELECT * FROM books WHERE id = :bookId")
    fun observeBookWithQuotes(bookId: Long): Flow<BookWithQuotesRow?>

    @Query("SELECT * FROM books WHERE uuid = :uuid LIMIT 1")
    suspend fun getBookByUuid(uuid: String): BookEntity?

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Query("DELETE FROM books")
    suspend fun deleteAllBooks()

    // Quotes
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuote(quote: QuoteEntity): Long

    @Update
    suspend fun updateQuote(quote: QuoteEntity)

    @Query("DELETE FROM quotes WHERE id = :quoteId")
    suspend fun deleteQuoteById(quoteId: Long)

    @Query("SELECT * FROM quotes WHERE uuid = :uuid LIMIT 1")
    suspend fun getQuoteByUuid(uuid: String): QuoteEntity?

    // Reading Timeline Events
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimelineEvent(event: TimelineEventEntity): Long

    @Update
    suspend fun updateTimelineEvent(event: TimelineEventEntity)

    @Query("DELETE FROM timeline_events WHERE id = :eventId")
    suspend fun deleteTimelineEventById(eventId: Long)

    @Query("SELECT * FROM timeline_events WHERE uuid = :uuid LIMIT 1")
    suspend fun getTimelineEventByUuid(uuid: String): TimelineEventEntity?

    @Query("UPDATE books SET updatedAt = :timestamp WHERE id = :bookId")
    suspend fun touchBook(bookId: Long, timestamp: Long = System.currentTimeMillis())

    @Transaction
    suspend fun insertBookWithInitials(
        book: BookEntity,
        initialEvent: TimelineEventEntity,
        initialQuote: QuoteEntity?
    ): Long {
        val bookId = insertBook(book)
        insertTimelineEvent(initialEvent.copy(id = 0L, bookId = bookId))
        if (initialQuote != null && initialQuote.content.isNotBlank()) {
            insertQuote(initialQuote.copy(id = 0L, bookId = bookId))
        }
        return bookId
    }

    @Transaction
    suspend fun updateBookAndInsertTimelineEvent(
        book: BookEntity,
        event: TimelineEventEntity
    ) {
        updateBook(book)
        insertTimelineEvent(event)
    }

    @Transaction
    suspend fun replaceAllBooksAndQuotes(entries: List<ImportedBookBundle>) {
        deleteAllBooks()
        for (bundle in entries) {
            val newBookId = insertBook(bundle.book.copy(id = 0L))
            for (quote in bundle.quotes) {
                insertQuote(quote.copy(id = 0L, bookId = newBookId))
            }
            for (event in bundle.timelineEvents) {
                insertTimelineEvent(event.copy(id = 0L, bookId = newBookId))
            }
        }
    }

    @Transaction
    suspend fun mergeBooksAndQuotes(entries: List<ImportedBookBundle>) {
        for (bundle in entries) {
            val existing = getBookByUuid(bundle.book.uuid)
            val targetBookId = if (existing == null) {
                insertBook(bundle.book.copy(id = 0L))
            } else {
                if (bundle.book.updatedAt > existing.updatedAt) {
                    updateBook(bundle.book.copy(id = existing.id))
                }
                existing.id
            }

            for (quote in bundle.quotes) {
                val existingQuote = getQuoteByUuid(quote.uuid)
                if (existingQuote == null) {
                    insertQuote(quote.copy(id = 0L, bookId = targetBookId))
                } else {
                    updateQuote(quote.copy(id = existingQuote.id, bookId = targetBookId))
                }
            }

            for (event in bundle.timelineEvents) {
                val existingEvent = getTimelineEventByUuid(event.uuid)
                if (existingEvent == null) {
                    insertTimelineEvent(event.copy(id = 0L, bookId = targetBookId))
                } else {
                    updateTimelineEvent(event.copy(id = existingEvent.id, bookId = targetBookId))
                }
            }
        }
    }

    /**
     * Non-destructive merge for WeRead sync:
     * - Inserts newly discovered books with their quotes and timeline milestones.
     * - For already synced books (matched by deterministic uuid), preserves user's manual
     *   statusEvaluation, rating, handwritten notes, custom cover, and custom tags while
     *   merging new WeRead tags, newly added quotes, newly downloaded cover (if previously solid),
     *   and status progression (e.g. WANT -> READING -> FINISHED).
     */
    @Transaction
    suspend fun mergeWeReadSyncBundles(entries: List<ImportedBookBundle>): Pair<Int, Int> {
        var addedOrUpdatedBooks = 0
        var addedQuotes = 0

        for (bundle in entries) {
            val existing = getBookByUuid(bundle.book.uuid)
            val targetBookId = if (existing == null) {
                addedOrUpdatedBooks++
                insertBook(bundle.book.copy(id = 0L))
            } else {
                val mergedTags = encodeTags(decodeTags(existing.tagsSerialized) + decodeTags(bundle.book.tagsSerialized))
                val shouldUpgradeCover = existing.coverImageFileName.isNullOrBlank() &&
                    !bundle.book.coverImageFileName.isNullOrBlank()
                val shouldFillReview = existing.review.isBlank() && bundle.book.review.isNotBlank()
                val shouldFillReadingNote = existing.readingNote.isBlank() && bundle.book.readingNote.isNotBlank()
                val shouldUpgradeToFinished = existing.status != "FINISHED" &&
                    existing.status != "DROPPED" &&
                    bundle.book.status == "FINISHED"
                val shouldUpgradeToReading = existing.status == "WANT" && bundle.book.status == "READING"

                val nextStatus = when {
                    shouldUpgradeToFinished -> "FINISHED"
                    shouldUpgradeToReading -> "READING"
                    else -> existing.status
                }
                val nextEval = when {
                    shouldUpgradeToFinished -> bundle.book.statusEvaluation
                    shouldUpgradeToReading -> bundle.book.statusEvaluation
                    else -> existing.statusEvaluation
                }

                val mergedBook = existing.copy(
                    author = existing.author.ifBlank { bundle.book.author },
                    status = nextStatus,
                    statusEvaluation = nextEval,
                    tagsSerialized = mergedTags,
                    review = if (shouldFillReview) bundle.book.review else existing.review,
                    readingNote = if (shouldFillReadingNote) bundle.book.readingNote else existing.readingNote,
                    coverType = if (shouldUpgradeCover) bundle.book.coverType else existing.coverType,
                    coverImageFileName = if (shouldUpgradeCover) bundle.book.coverImageFileName else existing.coverImageFileName,
                    finishedAt = existing.finishedAt ?: bundle.book.finishedAt,
                    updatedAt = maxOf(existing.updatedAt, bundle.book.updatedAt)
                )
                if (mergedBook != existing) {
                    updateBook(mergedBook)
                    addedOrUpdatedBooks++
                }
                existing.id
            }

            for (quote in bundle.quotes) {
                val existingQuote = getQuoteByUuid(quote.uuid)
                if (existingQuote == null) {
                    insertQuote(quote.copy(id = 0L, bookId = targetBookId))
                    addedQuotes++
                } else if (existingQuote.thought.isBlank() && quote.thought.isNotBlank()) {
                    updateQuote(
                        existingQuote.copy(
                            thought = quote.thought,
                            chapterRef = existingQuote.chapterRef.ifBlank { quote.chapterRef }
                        )
                    )
                }
            }

            for (event in bundle.timelineEvents) {
                val existingEvent = getTimelineEventByUuid(event.uuid)
                if (existingEvent == null) {
                    insertTimelineEvent(event.copy(id = 0L, bookId = targetBookId))
                }
            }
        }
        return addedOrUpdatedBooks to addedQuotes
    }
}
