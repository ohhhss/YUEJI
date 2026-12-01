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
}
