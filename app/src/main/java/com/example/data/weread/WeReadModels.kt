package com.example.data.weread

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WeReadShelfResponse(
    val errcode: Int = 0,
    val errmsg: String? = null,
    val books: List<WeReadShelfBook> = emptyList(),
    val archive: List<WeReadShelfArchive> = emptyList(),
    val bookCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class WeReadShelfBook(
    val bookId: String = "",
    val title: String = "",
    val author: String = "",
    val cover: String? = null,
    val category: String? = null,
    val readUpdateTime: Long = 0L,
    val finishReading: Int = 0,
    val updateTime: Long = 0L,
    val isTop: Int = 0,
    val secret: Int = 0
)

@JsonClass(generateAdapter = true)
data class WeReadShelfArchive(
    val name: String = "",
    val bookIds: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WeReadNotebooksResponse(
    val errcode: Int = 0,
    val errmsg: String? = null,
    val totalBookCount: Int = 0,
    val totalNoteCount: Int = 0,
    val hasMore: Int = 0,
    val books: List<WeReadNotebookItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WeReadNotebookItem(
    val bookId: String = "",
    val book: WeReadNotebookBookInfo? = null,
    val reviewCount: Int = 0,
    val noteCount: Int = 0,
    val bookmarkCount: Int = 0,
    val readingProgress: Int = 0,
    val markedStatus: Int = 0,
    val sort: Long = 0L
)

@JsonClass(generateAdapter = true)
data class WeReadNotebookBookInfo(
    val bookId: String = "",
    val title: String = "",
    val author: String = "",
    val cover: String? = null,
    val category: String? = null
)

@JsonClass(generateAdapter = true)
data class WeReadBookmarkListResponse(
    val errcode: Int = 0,
    val errmsg: String? = null,
    val updated: List<WeReadBookmark> = emptyList(),
    val chapters: List<WeReadChapter> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WeReadBookmark(
    val bookmarkId: String = "",
    val bookId: String = "",
    val chapterUid: Int = 0,
    val markText: String = "",
    val createTime: Long = 0L,
    val range: String? = null
)

@JsonClass(generateAdapter = true)
data class WeReadChapter(
    val chapterUid: Int = 0,
    val chapterIdx: Int = 0,
    val title: String = ""
)

@JsonClass(generateAdapter = true)
data class WeReadMineReviewsResponse(
    val errcode: Int = 0,
    val errmsg: String? = null,
    val reviews: List<WeReadMineReviewWrapper> = emptyList(),
    val totalCount: Int = 0,
    val hasMore: Int = 0,
    val synckey: Long = 0L
)

@JsonClass(generateAdapter = true)
data class WeReadMineReviewWrapper(
    val reviewId: String? = null,
    val review: WeReadMineReviewBody? = null
)

@JsonClass(generateAdapter = true)
data class WeReadMineReviewBody(
    val reviewId: String? = null,
    val content: String = "",
    @Json(name = "abstract")
    val abstractText: String? = null,
    val range: String? = null,
    val chapterUid: Int = 0,
    val chapterName: String? = null,
    val createTime: Long = 0L,
    val star: Int = -1,
    val isFinish: Int = 0
)

data class WeReadSyncOptions(
    val syncNotes: Boolean = true,
    val syncCovers: Boolean = true,
    val includeSecretBooks: Boolean = false
)

data class WeReadSyncResult(
    val totalFetchedBooks: Int,
    val addedOrUpdatedBooks: Int,
    val addedQuotes: Int,
    val downloadedCovers: Int,
    val skippedNoteBooks: Int = 0
)
