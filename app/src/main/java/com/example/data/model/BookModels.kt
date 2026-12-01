package com.example.data.model

import java.util.UUID

enum class ReadingStatus(
    val label: String,
    val shortLabel: String,
    val timelineVerb: String,
    val evaluationTitle: String,
    val noteLabel: String,
    val notePlaceholder: String
) {
    WANT(
        label = "想看",
        shortLabel = "想看",
        timelineVerb = "发现想看",
        evaluationTitle = "兴趣程度",
        noteLabel = "为什么期待",
        notePlaceholder = "被什么设定、文案或推文种草了？"
    ),
    READING(
        label = "在读",
        shortLabel = "在读",
        timelineVerb = "开始在读",
        evaluationTitle = "追更体验",
        noteLabel = "追更进度与当下感受",
        notePlaceholder = "看到哪一章了？目前最吸引你的地方是…"
    ),
    FINISHED(
        label = "已读完",
        shortLabel = "读完",
        timelineVerb = "阅读完毕",
        evaluationTitle = "完结评价",
        noteLabel = "读后感",
        notePlaceholder = "写下读完后的整体感想、剧情高光或二刷提醒…"
    ),
    DROPPED(
        label = "弃文",
        shortLabel = "弃文",
        timelineVerb = "中途弃文",
        evaluationTitle = "劝退程度",
        noteLabel = "具体难看 / 踩雷在哪里",
        notePlaceholder = "记录具体劝退点或雷点，避免日后重复踩雷…"
    );

    fun evaluations(): List<StatusEvaluation> =
        StatusEvaluation.entries.filter { it.status == this }

    fun defaultEvaluation(): StatusEvaluation = when (this) {
        WANT -> StatusEvaluation.WANT_CURIOUS
        READING -> StatusEvaluation.READING_SMOOTH
        FINISHED -> StatusEvaluation.FINISHED_GOOD
        DROPPED -> StatusEvaluation.DROPPED_BORING
    }

    companion object {
        fun fromNameOrDefault(name: String?): ReadingStatus =
            entries.firstOrNull { it.name == name } ?: FINISHED
    }
}

/**
 * Context-aware dynamic evaluation tiers tied to each ReadingStatus.
 */
enum class StatusEvaluation(
    val status: ReadingStatus,
    val label: String,
    val weight: Int
) {
    // 想看 — 兴趣程度
    WANT_MEH(ReadingStatus.WANT, "一般般", 1),
    WANT_CURIOUS(ReadingStatus.WANT, "有点期待", 2),
    WANT_EAGER(ReadingStatus.WANT, "非常期待", 3),

    // 在读 — 追更体验
    READING_SLOW(ReadingStatus.READING, "慢热观望", 1),
    READING_SMOOTH(ReadingStatus.READING, "读得很顺", 2),
    READING_HOOKED(ReadingStatus.READING, "上头狂追", 3),

    // 已读完 — 完结评价
    FINISHED_MEH(ReadingStatus.FINISHED, "一般般", 2),
    FINISHED_GOOD(ReadingStatus.FINISHED, "有点好看", 3),
    FINISHED_AMAZING(ReadingStatus.FINISHED, "非常好看", 4),

    // 弃文 — 劝退程度
    DROPPED_SMALL_MINE(ReadingStatus.DROPPED, "小雷", 1),
    DROPPED_MEDIUM_MINE(ReadingStatus.DROPPED, "中雷", 1),
    DROPPED_BIG_MINE(ReadingStatus.DROPPED, "大雷", 0),
    DROPPED_BORING(ReadingStatus.DROPPED, "不好看", 1);

    fun toLegacyMood(): BookMood = when (this) {
        WANT_EAGER, READING_HOOKED, FINISHED_AMAZING -> BookMood.LOVED
        WANT_CURIOUS, READING_SMOOTH, FINISHED_GOOD -> BookMood.LIKED
        WANT_MEH, READING_SLOW, FINISHED_MEH -> BookMood.NEUTRAL
        DROPPED_SMALL_MINE, DROPPED_MEDIUM_MINE, DROPPED_BIG_MINE, DROPPED_BORING -> BookMood.DISLIKED
    }

    companion object {
        fun fromNameOrFallback(name: String?, status: ReadingStatus, legacyMood: BookMood = BookMood.LIKED): StatusEvaluation {
            val direct = entries.firstOrNull { it.name == name }
            if (direct != null && direct.status == status) return direct
            return fromLegacyMood(legacyMood, status)
        }

        fun fromLegacyMood(mood: BookMood, status: ReadingStatus): StatusEvaluation = when (status) {
            ReadingStatus.WANT -> when (mood) {
                BookMood.LOVED -> WANT_EAGER
                BookMood.LIKED -> WANT_CURIOUS
                else -> WANT_MEH
            }
            ReadingStatus.READING -> when (mood) {
                BookMood.LOVED -> READING_HOOKED
                BookMood.LIKED -> READING_SMOOTH
                else -> READING_SLOW
            }
            ReadingStatus.FINISHED -> when (mood) {
                BookMood.LOVED -> FINISHED_AMAZING
                BookMood.LIKED -> FINISHED_GOOD
                else -> FINISHED_MEH
            }
            ReadingStatus.DROPPED -> when (mood) {
                BookMood.DISLIKED -> DROPPED_BIG_MINE
                BookMood.NEUTRAL -> DROPPED_BORING
                else -> DROPPED_SMALL_MINE
            }
        }
    }
}

enum class BookMood(val label: String, val subtitle: String, val weight: Int) {
    LOVED("惊艳", "强烈推荐 / 值得二刷", 4),
    LIKED("满足", "读得很顺，整体不错", 3),
    NEUTRAL("一般", "可看可不看，平淡收尾", 2),
    DISLIKED("劝退", "踩雷或后期崩塌", 1);

    companion object {
        fun fromNameOrDefault(name: String?): BookMood =
            entries.firstOrNull { it.name == name } ?: LIKED
    }
}

enum class CoverType {
    SOLID,
    IMAGE;

    companion object {
        fun fromNameOrDefault(name: String?): CoverType =
            entries.firstOrNull { it.name == name } ?: SOLID
    }
}

enum class CoverOrientation(val label: String) {
    HORIZONTAL("横排典雅"),
    VERTICAL("竖排书脊");

    companion object {
        fun fromNameOrDefault(name: String?): CoverOrientation =
            entries.firstOrNull { it.name == name } ?: VERTICAL
    }
}

enum class ThemeMode(val label: String) {
    LIGHT("宣纸浅色"),
    DARK("夜间墨灰"),
    SYSTEM("跟随系统");

    companion object {
        fun fromNameOrDefault(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: LIGHT
    }
}

enum class ShelfLayoutMode(val label: String) {
    GRID("书封网格"),
    LIST("索引清单");

    companion object {
        fun fromNameOrDefault(name: String?): ShelfLayoutMode =
            entries.firstOrNull { it.name == name } ?: GRID
    }
}

enum class BackupFrequency(val label: String, val intervalMillis: Long) {
    OFF("关闭自动备份", Long.MAX_VALUE),
    DAILY("每天自动备份", 24L * 60L * 60L * 1000L),
    WEEKLY("每周自动备份", 7L * 24L * 60L * 60L * 1000L);

    companion object {
        fun fromNameOrDefault(name: String?): BackupFrequency =
            entries.firstOrNull { it.name == name } ?: DAILY
    }
}

enum class TimeRangeFilter(val label: String) {
    ALL("全部时间"),
    THIS_WEEK("近7天"),
    THIS_MONTH("近30天"),
    THIS_YEAR("近一年")
}

enum class BookSortOption(val label: String) {
    RECENT_UPDATED("最近标记"),
    RATING_DESC("评分从高到低"),
    MOOD_DESC("按喜爱程度"),
    TITLE_ASC("按书名排序")
}

enum class ImportMode(val label: String, val description: String) {
    MERGE("智能合并", "保留现有藏书，按记录标识补充新增或更新较新版本"),
    REPLACE("清空并恢复", "清空当前本地记录，完全还原为该备份文件内容")
}

data class QuoteRecord(
    val id: Long = 0L,
    val uuid: String = UUID.randomUUID().toString(),
    val bookId: Long,
    val content: String,
    val chapterRef: String = "",
    val thought: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class TimelineEventRecord(
    val id: Long = 0L,
    val uuid: String = UUID.randomUUID().toString(),
    val bookId: Long,
    val status: ReadingStatus,
    val evaluation: StatusEvaluation,
    val note: String = "",
    val eventDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

data class BookRecord(
    val id: Long = 0L,
    val uuid: String = UUID.randomUUID().toString(),
    val title: String,
    val author: String = "",
    val platform: String = "晋江",
    val status: ReadingStatus = ReadingStatus.READING,
    val statusEvaluation: StatusEvaluation = status.defaultEvaluation(),
    val mood: BookMood = statusEvaluation.toLegacyMood(),
    val rating: Float? = null,
    val oneLineNote: String = "",
    val wantReason: String = "",
    val readingNote: String = "",
    val review: String = "",
    val dropReason: String = "",
    val tags: List<String> = emptyList(),
    val coverType: CoverType = CoverType.SOLID,
    val coverColorKey: String = "dailan",
    val coverOrientation: CoverOrientation = CoverOrientation.VERTICAL,
    val coverImageFileName: String? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val quotes: List<QuoteRecord> = emptyList(),
    val timelineEvents: List<TimelineEventRecord> = emptyList()
) {
    /**
     * Returns the primary note corresponding to the book's current ReadingStatus.
     */
    fun currentStatusNote(): String = when (status) {
        ReadingStatus.WANT -> wantReason.ifBlank { oneLineNote }
        ReadingStatus.READING -> readingNote.ifBlank { oneLineNote }
        ReadingStatus.FINISHED -> review.ifBlank { oneLineNote }
        ReadingStatus.DROPPED -> dropReason.ifBlank { oneLineNote }
    }
}

data class QuoteWithBook(
    val quote: QuoteRecord,
    val bookId: Long,
    val bookTitle: String,
    val bookAuthor: String,
    val platform: String
)

data class BookFilterState(
    val query: String = "",
    val platforms: Set<String> = emptySet(),
    val statuses: Set<ReadingStatus> = emptySet(),
    val evaluations: Set<StatusEvaluation> = emptySet(),
    val tags: Set<String> = emptySet(),
    val minRating: Float? = null,
    val timeRange: TimeRangeFilter = TimeRangeFilter.ALL,
    val sortOption: BookSortOption = BookSortOption.RECENT_UPDATED
) {
    val activeFilterCount: Int
        get() = platforms.size +
            statuses.size +
            evaluations.size +
            tags.size +
            (if (minRating != null) 1 else 0) +
            (if (timeRange != TimeRangeFilter.ALL) 1 else 0)

    val hasAnyFilter: Boolean
        get() = activeFilterCount > 0 || query.isNotBlank()
}

data class StatCount(
    val label: String,
    val count: Int,
    val fraction: Float
)

data class AuthorTagPattern(
    val author: String,
    val bookCount: Int,
    val topTags: List<String>
)

data class ReadingInsights(
    val totalBooks: Int = 0,
    val finishedCount: Int = 0,
    val readingCount: Int = 0,
    val droppedCount: Int = 0,
    val wantCount: Int = 0,
    val totalQuotes: Int = 0,
    val averageRating: Float? = null,
    val topTags: List<StatCount> = emptyList(),
    val platformStats: List<StatCount> = emptyList(),
    val droppedEvaluationStats: List<StatCount> = emptyList(),
    val rereadWorthyBooks: List<BookRecord> = emptyList(),
    val droppedReasonTags: List<StatCount> = emptyList(),
    val droppedBooksWithReason: List<BookRecord> = emptyList(),
    val authorTagPatterns: List<AuthorTagPattern> = emptyList(),
    val allQuotes: List<QuoteWithBook> = emptyList()
)

data class DatabaseHealthInfo(
    val isHealthy: Boolean = true,
    val walEnabled: Boolean = true,
    val syncFullEnabled: Boolean = true,
    val checkMessage: String = "未检测",
    val databaseSizeBytes: Long = 0L,
    val coverFilesCount: Int = 0,
    val coverStorageBytes: Long = 0L,
    val lastCheckedAt: Long = 0L
)

data class LocalBackupSummary(
    val jsonSnapshotCount: Int = 0,
    val zipArchiveCount: Int = 0,
    val latestBackupFileName: String? = null,
    val latestBackupTimestamp: Long = 0L,
    val totalBackupBytes: Long = 0L
)

data class ImportPreview(
    val sourceName: String,
    val bookCount: Int,
    val quoteCount: Int,
    val hasCoverImages: Boolean,
    val exportedAt: Long?,
    val payloadJson: String,
    val extractedCoverDirPath: String? = null
)

object WebNovelPresets {
    val platforms: List<String> = listOf(
        "晋江",
        "起点",
        "番茄",
        "废文",
        "长佩",
        "海棠",
        "七猫",
        "微信读书",
        "豆瓣阅读",
        "其他"
    )

    val tagGroups: List<Pair<String, List<String>>> = listOf(
        "阅读评价" to listOf(
            "值得二刷",
            "设定出彩",
            "文笔极佳",
            "人设带感",
            "节奏紧凑",
            "高开低走",
            "后期崩了",
            "烂尾",
            "慎入踩雷"
        ),
        "风格题材" to listOf(
            "爽文",
            "虐恋",
            "甜宠",
            "强强",
            "无限流",
            "古风权谋",
            "都市现代",
            "悬疑推理",
            "科幻末世",
            "群像",
            "种田日常",
            "仙侠玄幻"
        ),
        "结局与感情线" to listOf(
            "HE",
            "BE",
            "OE",
            "无CP",
            "破镜重圆",
            "追妻火葬场",
            "双向奔赴",
            "先婚后爱",
            "青梅竹马",
            "年下"
        )
    )

    val commonDropTags: Set<String> = setOf(
        "后期崩了", "高开低走", "烂尾", "慎入踩雷", "节奏拖沓", "人设崩塌", "弃读", "弃文"
    )
}
