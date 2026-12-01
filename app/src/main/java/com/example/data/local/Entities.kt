package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.BookMood
import com.example.data.model.BookRecord
import com.example.data.model.CoverOrientation
import com.example.data.model.CoverType
import com.example.data.model.QuoteRecord
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import com.example.data.model.TimelineEventRecord

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["updatedAt"])
    ]
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uuid: String,
    val title: String,
    val author: String = "",
    val platform: String = "晋江",
    val status: String = ReadingStatus.READING.name,
    val statusEvaluation: String = StatusEvaluation.READING_SMOOTH.name,
    val mood: String = BookMood.LIKED.name,
    val rating: Float? = null,
    val oneLineNote: String = "",
    val wantReason: String = "",
    val readingNote: String = "",
    val review: String = "",
    val dropReason: String = "",
    val tagsSerialized: String = "",
    val coverType: String = CoverType.SOLID.name,
    val coverColorKey: String = "dailan",
    val coverOrientation: String = CoverOrientation.VERTICAL.name,
    val coverImageFileName: String? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "quotes",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["uuid"], unique = true)
    ]
)
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uuid: String,
    val bookId: Long,
    val content: String,
    val chapterRef: String = "",
    val thought: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "timeline_events",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["eventDate"]),
        Index(value = ["uuid"], unique = true)
    ]
)
data class TimelineEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uuid: String,
    val bookId: Long,
    val status: String,
    val evaluation: String,
    val note: String = "",
    val eventDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

data class BookWithQuotesRow(
    @Embedded val book: BookEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "bookId"
    )
    val quotes: List<QuoteEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "bookId"
    )
    val timelineEvents: List<TimelineEventEntity>
)

private const val TAG_DELIMITER = "\u001F"

fun encodeTags(tags: List<String>): String =
    tags.map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(TAG_DELIMITER)

fun decodeTags(serialized: String): List<String> =
    if (serialized.isBlank()) emptyList()
    else serialized.split(TAG_DELIMITER).map { it.trim() }.filter { it.isNotEmpty() }

fun QuoteEntity.toModel(): QuoteRecord = QuoteRecord(
    id = id,
    uuid = uuid,
    bookId = bookId,
    content = content,
    chapterRef = chapterRef,
    thought = thought,
    createdAt = createdAt
)

fun QuoteRecord.toEntity(): QuoteEntity = QuoteEntity(
    id = id,
    uuid = uuid,
    bookId = bookId,
    content = content,
    chapterRef = chapterRef,
    thought = thought,
    createdAt = createdAt
)

fun TimelineEventEntity.toModel(): TimelineEventRecord {
    val parsedStatus = ReadingStatus.fromNameOrDefault(status)
    return TimelineEventRecord(
        id = id,
        uuid = uuid,
        bookId = bookId,
        status = parsedStatus,
        evaluation = StatusEvaluation.fromNameOrFallback(evaluation, parsedStatus),
        note = note,
        eventDate = eventDate,
        createdAt = createdAt
    )
}

fun TimelineEventRecord.toEntity(): TimelineEventEntity = TimelineEventEntity(
    id = id,
    uuid = uuid,
    bookId = bookId,
    status = status.name,
    evaluation = evaluation.name,
    note = note,
    eventDate = eventDate,
    createdAt = createdAt
)

fun BookWithQuotesRow.toModel(): BookRecord {
    val parsedStatus = ReadingStatus.fromNameOrDefault(book.status)
    val parsedMood = BookMood.fromNameOrDefault(book.mood)
    val parsedEval = StatusEvaluation.fromNameOrFallback(book.statusEvaluation, parsedStatus, parsedMood)
    return BookRecord(
        id = book.id,
        uuid = book.uuid,
        title = book.title,
        author = book.author,
        platform = book.platform,
        status = parsedStatus,
        statusEvaluation = parsedEval,
        mood = parsedEval.toLegacyMood(),
        rating = book.rating,
        oneLineNote = book.oneLineNote,
        wantReason = book.wantReason,
        readingNote = book.readingNote,
        review = book.review,
        dropReason = book.dropReason,
        tags = decodeTags(book.tagsSerialized),
        coverType = CoverType.fromNameOrDefault(book.coverType),
        coverColorKey = book.coverColorKey,
        coverOrientation = CoverOrientation.fromNameOrDefault(book.coverOrientation),
        coverImageFileName = book.coverImageFileName,
        startedAt = book.startedAt,
        finishedAt = book.finishedAt,
        createdAt = book.createdAt,
        updatedAt = book.updatedAt,
        quotes = quotes.sortedByDescending { it.createdAt }.map { it.toModel() },
        timelineEvents = timelineEvents
            .sortedWith(compareBy<TimelineEventEntity> { it.eventDate }.thenBy { it.createdAt })
            .map { it.toModel() }
    )
}

fun BookRecord.toEntity(): BookEntity = BookEntity(
    id = id,
    uuid = uuid,
    title = title,
    author = author,
    platform = platform,
    status = status.name,
    statusEvaluation = statusEvaluation.name,
    mood = statusEvaluation.toLegacyMood().name,
    rating = rating,
    oneLineNote = oneLineNote,
    wantReason = wantReason,
    readingNote = readingNote,
    review = review,
    dropReason = dropReason,
    tagsSerialized = encodeTags(tags),
    coverType = coverType.name,
    coverColorKey = coverColorKey,
    coverOrientation = coverOrientation.name,
    coverImageFileName = coverImageFileName,
    startedAt = startedAt,
    finishedAt = finishedAt,
    createdAt = createdAt,
    updatedAt = updatedAt
)
