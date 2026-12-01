package com.example.data.backup

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val schemaVersion: Int = 2,
    val appName: String = "阅迹",
    val exportedAt: Long = System.currentTimeMillis(),
    val books: List<BackupBookDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupBookDto(
    val uuid: String,
    val title: String,
    val author: String = "",
    val platform: String = "晋江",
    val status: String = "READING",
    val statusEvaluation: String? = null,
    val mood: String = "LIKED",
    val rating: Float? = null,
    val oneLineNote: String = "",
    val wantReason: String = "",
    val readingNote: String = "",
    val review: String = "",
    val dropReason: String = "",
    val tags: List<String> = emptyList(),
    val coverType: String = "SOLID",
    val coverColorKey: String = "dailan",
    val coverOrientation: String = "VERTICAL",
    val coverImageFileName: String? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val quotes: List<BackupQuoteDto> = emptyList(),
    val timelineEvents: List<BackupTimelineEventDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupQuoteDto(
    val uuid: String,
    val content: String,
    val chapterRef: String = "",
    val thought: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class BackupTimelineEventDto(
    val uuid: String,
    val status: String,
    val evaluation: String,
    val note: String = "",
    val eventDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)
