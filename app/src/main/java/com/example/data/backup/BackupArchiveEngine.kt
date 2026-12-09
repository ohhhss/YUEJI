package com.example.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.data.local.BookEntity
import com.example.data.local.CoverImageStore
import com.example.data.local.ImportedBookBundle
import com.example.data.local.QuoteEntity
import com.example.data.local.TimelineEventEntity
import com.example.data.local.YueJiDatabase
import com.example.data.local.encodeTags
import com.example.data.model.BookMood
import com.example.data.model.BookRecord
import com.example.data.model.CoverOrientation
import com.example.data.model.CoverType
import com.example.data.model.ImportPreview
import com.example.data.model.LocalBackupSummary
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Three-layer anti-loss backup & dual-track (JSON + Markdown + VACUUM INTO snapshot) archive engine.
 * All local backups are persisted under context.filesDir/auto_backups (never cache).
 */
class BackupArchiveEngine(
    private val context: Context,
    private val database: YueJiDatabase,
    private val coverStore: CoverImageStore
) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val payloadAdapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    private val autoBackupDir: File
        get() = File(context.filesDir, "auto_backups").apply { if (!exists()) mkdirs() }

    private val exportShareDir: File
        get() = File(context.filesDir, "exports").apply { if (!exists()) mkdirs() }

    private fun formatFileTimestamp(date: Date = Date()): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(date)

    private fun formatDisplayDate(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(millis))

    private fun formatTimelineDate(millis: Long): String =
        SimpleDateFormat("yyyy/MM/dd", Locale.CHINA).format(Date(millis))

    fun buildPayload(books: List<BookRecord>): BackupPayload {
        return BackupPayload(
            schemaVersion = 2,
            appName = "阅迹",
            exportedAt = System.currentTimeMillis(),
            books = books.map { book ->
                BackupBookDto(
                    uuid = book.uuid,
                    title = book.title,
                    author = book.author,
                    platform = book.platform,
                    status = book.status.name,
                    statusEvaluation = book.statusEvaluation.name,
                    mood = book.statusEvaluation.toLegacyMood().name,
                    rating = book.rating,
                    oneLineNote = book.oneLineNote,
                    wantReason = book.wantReason,
                    readingNote = book.readingNote,
                    review = book.review,
                    dropReason = book.dropReason,
                    tags = book.tags,
                    coverType = book.coverType.name,
                    coverColorKey = book.coverColorKey,
                    coverOrientation = book.coverOrientation.name,
                    coverImageFileName = book.coverImageFileName,
                    startedAt = book.startedAt,
                    finishedAt = book.finishedAt,
                    createdAt = book.createdAt,
                    updatedAt = book.updatedAt,
                    quotes = book.quotes.map { quote ->
                        BackupQuoteDto(
                            uuid = quote.uuid,
                            content = quote.content,
                            chapterRef = quote.chapterRef,
                            thought = quote.thought,
                            createdAt = quote.createdAt
                        )
                    },
                    timelineEvents = book.timelineEvents.map { ev ->
                        BackupTimelineEventDto(
                            uuid = ev.uuid,
                            status = ev.status.name,
                            evaluation = ev.evaluation.name,
                            note = ev.note,
                            eventDate = ev.eventDate,
                            createdAt = ev.createdAt
                        )
                    }
                )
            }
        )
    }

    fun serializePayloadToJson(books: List<BookRecord>): String {
        return payloadAdapter.toJson(buildPayload(books))
    }

    /**
     * Generates a human-readable, Obsidian/Notion-friendly Markdown archive file for a single book,
     * including dynamic status evaluations, all state notes, full chronological timeline, and quotes.
     */
    fun generateBookMarkdown(book: BookRecord): String {
        val sb = StringBuilder()
        sb.appendLine("---")
        sb.appendLine("title: \"${book.title.replace("\"", "'")}\"")
        if (book.author.isNotBlank()) {
            sb.appendLine("author: \"${book.author.replace("\"", "'")}\"")
        }
        sb.appendLine("platform: \"${book.platform}\"")
        sb.appendLine("status: \"${book.status.label}\"")
        sb.appendLine("evaluation: \"${book.statusEvaluation.label}\"")
        if (book.rating != null) {
            sb.appendLine("rating: ${String.format(Locale.US, "%.1f", book.rating)}")
        }
        if (book.tags.isNotEmpty()) {
            sb.appendLine("tags: [${book.tags.joinToString(", ") { "\"$it\"" }}]")
        }
        sb.appendLine("updated_at: \"${formatDisplayDate(book.updatedAt)}\"")
        sb.appendLine("---")
        sb.appendLine()
        sb.appendLine("# ${book.title}")
        sb.appendLine()
        val metaParts = buildList {
            if (book.author.isNotBlank()) add("作者：${book.author}")
            add("平台：${book.platform}")
            add("状态：${book.status.label}")
            add("${book.status.evaluationTitle}：${book.statusEvaluation.label}")
            if (book.rating != null) add("评分：${String.format(Locale.US, "%.1f", book.rating)} / 10")
        }
        sb.appendLine(metaParts.joinToString(" · "))
        sb.appendLine()

        if (book.tags.isNotEmpty()) {
            sb.appendLine("**标签**：${book.tags.joinToString(" / ") { "#$it" }}")
            sb.appendLine()
        }

        if (book.wantReason.isNotBlank()) {
            sb.appendLine("## 为什么期待")
            sb.appendLine(book.wantReason)
            sb.appendLine()
        }

        if (book.readingNote.isNotBlank()) {
            sb.appendLine("## 追更感受")
            sb.appendLine(book.readingNote)
            sb.appendLine()
        }

        if (book.review.isNotBlank()) {
            sb.appendLine("## 读后感")
            sb.appendLine(book.review)
            sb.appendLine()
        }

        if (book.dropReason.isNotBlank()) {
            sb.appendLine("## 弃文原因")
            sb.appendLine(book.dropReason)
            sb.appendLine()
        }

        if (book.oneLineNote.isNotBlank()) {
            sb.appendLine("## 一句话印象")
            sb.appendLine(book.oneLineNote)
            sb.appendLine()
        }

        if (book.timelineEvents.isNotEmpty()) {
            sb.appendLine("## 阅读时间线")
            sb.appendLine()
            book.timelineEvents.forEach { ev ->
                val dateStr = formatTimelineDate(ev.eventDate)
                val noteSuffix = if (ev.note.isNotBlank()) " — ${ev.note}" else ""
                sb.appendLine("- **$dateStr** · ${ev.status.timelineVerb}（${ev.evaluation.label}）$noteSuffix")
            }
            sb.appendLine()
        }

        if (book.quotes.isNotEmpty()) {
            sb.appendLine("## 金句摘录")
            sb.appendLine()
            book.quotes.forEach { quote ->
                quote.content.lines().forEach { line ->
                    sb.appendLine("> $line")
                }
                val noteMeta = buildList {
                    if (quote.chapterRef.isNotBlank()) add("出处：${quote.chapterRef}")
                    add(formatDisplayDate(quote.createdAt))
                }.joinToString(" · ")
                sb.appendLine(">")
                sb.appendLine("> —— *$noteMeta*")
                if (quote.thought.isNotBlank()) {
                    sb.appendLine()
                    sb.appendLine("批注：${quote.thought}")
                }
                sb.appendLine()
            }
        }
        return sb.toString()
    }

    /**
     * Writes a complete dual-track ZIP archive containing:
     * - yueji_backup.json (lossless structured data for re-import)
     * - books/<title>.md (human-readable Markdown notes per book)
     * - README_阅迹备份说明.md
     * - covers/ (optional user cover images)
     * - yueji_snapshot.db (atomic SQLite VACUUM INTO snapshot)
     */
    suspend fun writeFullZipArchive(
        books: List<BookRecord>,
        outputStream: OutputStream,
        includeDatabaseSnapshot: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val jsonContent = serializePayloadToJson(books)
        val snapshotFile = if (includeDatabaseSnapshot) {
            File(exportShareDir, "tmp_snapshot_${System.currentTimeMillis()}.db")
        } else null

        val snapshotCreated = if (snapshotFile != null) {
            database.createConsistentSnapshot(context, snapshotFile)
        } else false

        try {
            ZipOutputStream(outputStream.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("yueji_backup.json"))
                zip.write(jsonContent.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                val readme = buildString {
                    appendLine("# 阅迹 (YueJi) 私人书房全量备份")
                    appendLine()
                    appendLine("- 导出时间：${formatDisplayDate(System.currentTimeMillis())}")
                    appendLine("- 藏书总数：${books.size} 本")
                    appendLine("- 金句总数：${books.sumOf { it.quotes.size }} 条")
                    appendLine()
                    appendLine("## 文件结构说明")
                    appendLine("- `yueji_backup.json`：完整结构化数据（含动态评价、阅读时间线与金句），可直接导入「阅迹」无损恢复。")
                    appendLine("- `books/`：每本书独立的 Markdown 档案，可直接导入 Obsidian / Bear / Notion 或用任意文本编辑器阅读。")
                    appendLine("- `covers/`：用户主动上传的自定义本地封面图。")
                    appendLine("- `yueji_snapshot.db`：通过 SQLite `VACUUM INTO` 生成的一致性数据库快照。")
                }
                zip.putNextEntry(ZipEntry("README_阅迹备份说明.md"))
                zip.write(readme.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                val usedNames = mutableSetOf<String>()
                books.forEach { book ->
                    val baseName = sanitizeFileName(book.title).ifBlank { "book_${book.id}" }
                    var candidate = baseName
                    var suffix = 2
                    while (candidate in usedNames) {
                        candidate = "${baseName}_$suffix"
                        suffix++
                    }
                    usedNames.add(candidate)

                    zip.putNextEntry(ZipEntry("books/$candidate.md"))
                    zip.write(generateBookMarkdown(book).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }

                val referencedCovers = books.mapNotNull { it.coverImageFileName }.distinct()
                referencedCovers.forEach { coverName ->
                    val file = coverStore.getCoverFile(coverName)
                    if (file != null && file.exists()) {
                        zip.putNextEntry(ZipEntry("covers/${file.name}"))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }

                if (snapshotCreated && snapshotFile != null && snapshotFile.exists()) {
                    zip.putNextEntry(ZipEntry("yueji_snapshot.db"))
                    snapshotFile.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } finally {
            snapshotFile?.delete()
        }
    }

    suspend fun runAutoBackupSnapshot(
        books: List<BookRecord>,
        safTreeUriString: String?
    ): File = withContext(Dispatchers.IO) {
        val stamp = formatFileTimestamp()
        val jsonFile = File(autoBackupDir, "yueji_auto_$stamp.json")
        val zipFile = File(autoBackupDir, "yueji_auto_$stamp.zip")

        val jsonText = serializePayloadToJson(books)
        jsonFile.writeText(jsonText, Charsets.UTF_8)

        FileOutputStream(zipFile).use { fos ->
            writeFullZipArchive(books = books, outputStream = fos, includeDatabaseSnapshot = true)
        }

        pruneDirectoryFiles(autoBackupDir, suffix = ".json", keepLatest = 5)
        pruneDirectoryFiles(autoBackupDir, suffix = ".zip", keepLatest = 3)
        pruneStaleImportTempDirs()

        if (!safTreeUriString.isNullOrBlank()) {
            mirrorZipToSafFolder(Uri.parse(safTreeUriString), zipFile)
        }

        zipFile
    }

    suspend fun createShareableZipFile(books: List<BookRecord>): File = withContext(Dispatchers.IO) {
        pruneDirectoryFiles(exportShareDir, suffix = ".zip", keepLatest = 1)
        pruneStaleImportTempDirs()
        val stamp = formatFileTimestamp()
        val target = File(exportShareDir, "阅迹备份_$stamp.zip")
        FileOutputStream(target).use { fos ->
            writeFullZipArchive(books = books, outputStream = fos, includeDatabaseSnapshot = true)
        }
        target
    }

    fun getLocalBackupSummary(): LocalBackupSummary {
        val files = autoBackupDir.listFiles()?.filter { it.isFile } ?: emptyList()
        val jsonFiles = files.filter { it.name.endsWith(".json") }
        val zipFiles = files.filter { it.name.endsWith(".zip") }
        val newest = files.maxByOrNull { it.lastModified() }
        return LocalBackupSummary(
            jsonSnapshotCount = jsonFiles.size,
            zipArchiveCount = zipFiles.size,
            latestBackupFileName = newest?.name,
            latestBackupTimestamp = newest?.lastModified() ?: 0L,
            totalBackupBytes = files.sumOf { it.length() }
        )
    }

    suspend fun inspectBackupUri(uri: Uri, displayName: String): Result<ImportPreview> =
        withContext(Dispatchers.IO) {
            runCatching {
                pruneStaleImportTempDirs()
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    inspectBackupStream(stream, displayName)
                } ?: error("无法读取所选备份文件")
            }
        }

    /**
     * Parses raw JSON or ZIP backup bytes with strict size caps, entry count caps,
     * and canonical path confinement for extracted cover images.
     */
    internal fun inspectBackupBytes(rawBytes: ByteArray, displayName: String): ImportPreview {
        if (rawBytes.size > MAX_BACKUP_ARCHIVE_BYTES) {
            error("备份文件超过 ${MAX_BACKUP_ARCHIVE_BYTES / (1024 * 1024)} MB 大小上限，已取消解析")
        }
        return inspectBackupStream(rawBytes.inputStream(), displayName)
    }

    private fun inspectBackupStream(rawStream: InputStream, displayName: String): ImportPreview {
        val buffered = BufferedInputStream(rawStream)
        buffered.mark(8)
        val header = ByteArray(4)
        val headerRead = buffered.read(header)
        buffered.reset()

        val lowerName = displayName.lowercase(Locale.US)
        val looksLikeZip = lowerName.endsWith(".zip") ||
            (headerRead >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte())

        var jsonString: String? = null
        var extractedCoversDir: File? = null
        var foundCovers = false

        if (looksLikeZip) {
            val tempCovers = File(exportShareDir, "import_covers_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
            var entryCount = 0
            var totalExtractedBytes = 0L
            try {
                ZipInputStream(buffered).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES) {
                            error("备份压缩包内文件数量超过安全上限（最多 $MAX_ZIP_ENTRIES 项）")
                        }
                        val name = entry.name
                        if (!entry.isDirectory && !name.contains("..") && !name.startsWith("/")) {
                            when {
                                name == "yueji_backup.json" ||
                                    (name.endsWith(".json") && !name.contains('/')) -> {
                                    if (jsonString == null || name == "yueji_backup.json") {
                                        val baos = ByteArrayOutputStream()
                                        val remaining = MAX_TOTAL_EXTRACTED_BYTES - totalExtractedBytes
                                        val copied = copyBounded(
                                            input = zis,
                                            output = baos,
                                            maxBytes = minOf(MAX_JSON_BYTES, remaining)
                                        )
                                        totalExtractedBytes += copied
                                        jsonString = baos.toString(Charsets.UTF_8.name())
                                    }
                                }
                                name.startsWith("covers/") -> {
                                    val relative = name.removePrefix("covers/")
                                    val safeFileName = CoverImageStore.sanitizeSafeCoverFileName(relative)
                                    if (safeFileName != null) {
                                        tempCovers.mkdirs()
                                        val tempRootCanonical = tempCovers.canonicalPath
                                        val out = File(tempCovers, safeFileName)
                                        val outCanonical = out.canonicalPath
                                        if (outCanonical.startsWith(tempRootCanonical + File.separator)) {
                                            val remaining = MAX_TOTAL_EXTRACTED_BYTES - totalExtractedBytes
                                            val copied = FileOutputStream(out).use { fos ->
                                                copyBounded(
                                                    input = zis,
                                                    output = fos,
                                                    maxBytes = minOf(CoverImageStore.MAX_COVER_FILE_BYTES, remaining)
                                                )
                                            }
                                            totalExtractedBytes += copied
                                            if (copied > 0L) {
                                                foundCovers = true
                                            } else {
                                                out.delete()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                if (foundCovers) {
                    extractedCoversDir = tempCovers
                } else {
                    tempCovers.deleteRecursively()
                }
            } catch (e: Exception) {
                tempCovers.deleteRecursively()
                throw e
            }
        } else {
            val jsonBytes = readBytesBounded(buffered, MAX_JSON_BYTES)
            jsonString = jsonBytes.toString(Charsets.UTF_8)
        }

        val parsedJson = jsonString ?: error("未在备份文件中找到有效的 JSON 数据")
        val payload = payloadAdapter.fromJson(parsedJson)
            ?: error("备份 JSON 格式解析失败，请确认来自「阅迹」导出文件")

        if (payload.books.size > MAX_IMPORT_BOOKS) {
            extractedCoversDir?.deleteRecursively()
            error("单次导入书目数量超过上限（最多 $MAX_IMPORT_BOOKS 本）")
        }

        val quoteCount = payload.books.sumOf { it.quotes.size }
        return ImportPreview(
            sourceName = displayName,
            bookCount = payload.books.size,
            quoteCount = quoteCount,
            hasCoverImages = foundCovers,
            exportedAt = payload.exportedAt,
            payloadJson = parsedJson,
            extractedCoverDirPath = extractedCoversDir?.absolutePath
        )
    }

    fun decodePayloadToBundles(payloadJson: String): List<ImportedBookBundle> {
        if (payloadJson.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES) {
            error("备份 JSON 数据超出安全大小限制")
        }
        val payload = payloadAdapter.fromJson(payloadJson)
            ?: error("备份数据解析失败")
        if (payload.books.size > MAX_IMPORT_BOOKS) {
            error("单次导入书目数量超过上限（最多 $MAX_IMPORT_BOOKS 本）")
        }

        val now = System.currentTimeMillis()
        val seenBookUuids = mutableSetOf<String>()
        val seenQuoteUuids = mutableSetOf<String>()
        val seenEventUuids = mutableSetOf<String>()

        return payload.books.map { dto ->
            val parsedStatus = ReadingStatus.fromNameOrDefault(dto.status)
            val parsedMood = BookMood.fromNameOrDefault(dto.mood)
            val resolvedEval = StatusEvaluation.fromNameOrFallback(dto.statusEvaluation, parsedStatus, parsedMood)

            val candidateBookUuid = dto.uuid.trim().take(64).ifBlank { UUID.randomUUID().toString() }
            val resolvedUuid = if (seenBookUuids.add(candidateBookUuid)) {
                candidateBookUuid
            } else {
                UUID.randomUUID().toString().also { seenBookUuids.add(it) }
            }

            val safeCoverName = CoverImageStore.sanitizeSafeCoverFileName(dto.coverImageFileName)
            val parsedCoverType = CoverType.fromNameOrDefault(dto.coverType)
            val resolvedCoverType = if (parsedCoverType == CoverType.IMAGE && safeCoverName != null) {
                CoverType.IMAGE
            } else {
                CoverType.SOLID
            }
            val resolvedCoverOrientation = CoverOrientation.fromNameOrDefault(dto.coverOrientation)
            val validatedRating = dto.rating?.takeIf { it.isFinite() }?.coerceIn(0.5f, 10.0f)
            val safeCreatedAt = dto.createdAt.takeIf { it > 0L } ?: now
            val safeUpdatedAt = dto.updatedAt.takeIf { it > 0L } ?: safeCreatedAt

            val bookEntity = BookEntity(
                id = 0L,
                uuid = resolvedUuid,
                title = dto.title.trim().take(200).ifBlank { "未命名书目" },
                author = dto.author.trim().take(120),
                platform = dto.platform.trim().take(60).ifBlank { "其他" },
                status = parsedStatus.name,
                statusEvaluation = resolvedEval.name,
                mood = resolvedEval.toLegacyMood().name,
                rating = validatedRating,
                oneLineNote = dto.oneLineNote.trim().take(500),
                wantReason = dto.wantReason.trim().take(5000),
                readingNote = dto.readingNote.trim().take(5000),
                review = dto.review.trim().take(10000),
                dropReason = dto.dropReason.trim().take(5000),
                tagsSerialized = encodeTags(dto.tags.map { it.trim().take(32) }.take(50)),
                coverType = resolvedCoverType.name,
                coverColorKey = dto.coverColorKey.trim().take(32).ifBlank { "dailan" },
                coverOrientation = resolvedCoverOrientation.name,
                coverImageFileName = safeCoverName,
                startedAt = dto.startedAt?.takeIf { it > 0L },
                finishedAt = dto.finishedAt?.takeIf { it > 0L },
                createdAt = safeCreatedAt,
                updatedAt = safeUpdatedAt
            )
            val quoteEntities = dto.quotes.take(MAX_QUOTES_PER_BOOK).mapNotNull { q ->
                val cleanedContent = q.content.trim().take(4000)
                if (cleanedContent.isEmpty()) return@mapNotNull null
                val rawQuoteUuid = q.uuid.trim().take(64).ifBlank { UUID.randomUUID().toString() }
                val finalQuoteUuid = if (seenQuoteUuids.add(rawQuoteUuid)) {
                    rawQuoteUuid
                } else {
                    UUID.randomUUID().toString().also { seenQuoteUuids.add(it) }
                }
                QuoteEntity(
                    id = 0L,
                    uuid = finalQuoteUuid,
                    bookId = 0L,
                    content = cleanedContent,
                    chapterRef = q.chapterRef.trim().take(120),
                    thought = q.thought.trim().take(2000),
                    createdAt = q.createdAt.takeIf { it > 0L } ?: safeCreatedAt
                )
            }
            val timelineEntities = if (dto.timelineEvents.isNotEmpty()) {
                dto.timelineEvents.take(MAX_EVENTS_PER_BOOK).map { ev ->
                    val evStatus = ReadingStatus.fromNameOrDefault(ev.status)
                    val evEval = StatusEvaluation.fromNameOrFallback(ev.evaluation, evStatus)
                    val rawEvUuid = ev.uuid.trim().take(64).ifBlank { UUID.randomUUID().toString() }
                    val finalEvUuid = if (seenEventUuids.add(rawEvUuid)) {
                        rawEvUuid
                    } else {
                        UUID.randomUUID().toString().also { seenEventUuids.add(it) }
                    }
                    TimelineEventEntity(
                        id = 0L,
                        uuid = finalEvUuid,
                        bookId = 0L,
                        status = evStatus.name,
                        evaluation = evEval.name,
                        note = ev.note.trim().take(2000),
                        eventDate = ev.eventDate.takeIf { it > 0L } ?: safeCreatedAt,
                        createdAt = ev.createdAt.takeIf { it > 0L } ?: safeCreatedAt
                    )
                }
            } else {
                // Backward-compatible initial milestone for v1 backups
                val initUuid = "${resolvedUuid}_init".let {
                    if (seenEventUuids.add(it)) it else UUID.randomUUID().toString().also { u -> seenEventUuids.add(u) }
                }
                listOf(
                    TimelineEventEntity(
                        id = 0L,
                        uuid = initUuid,
                        bookId = 0L,
                        status = parsedStatus.name,
                        evaluation = resolvedEval.name,
                        note = bookEntity.review.ifBlank { bookEntity.dropReason.ifBlank { bookEntity.oneLineNote } },
                        eventDate = safeCreatedAt,
                        createdAt = safeCreatedAt
                    )
                )
            }
            ImportedBookBundle(
                book = bookEntity,
                quotes = quoteEntities,
                timelineEvents = timelineEntities
            )
        }
    }

    private fun readBytesBounded(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        copyBounded(input, out, maxBytes)
        return out.toByteArray()
    }

    private fun copyBounded(input: InputStream, output: OutputStream, maxBytes: Long): Long {
        if (maxBytes <= 0L) error("备份文件内容超过安全大小上限，已中止解析")
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                error("备份文件内容超过安全大小上限，已中止解析")
            }
            output.write(buffer, 0, read)
        }
        return total
    }

    private fun pruneStaleImportTempDirs(maxAgeMillis: Long = 60L * 60L * 1000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        exportShareDir.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("import_covers_") && it.lastModified() < cutoff }
            ?.forEach { it.deleteRecursively() }
    }

    private fun mirrorZipToSafFolder(treeUri: Uri, zipFile: File) {
        try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/zip",
                zipFile.name
            ) ?: return
            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                zipFile.inputStream().use { it.copyTo(out) }
            }
        } catch (_: Exception) {
            // Gracefully ignore if user revoked folder permission; internal vault remains intact.
        }
    }

    private fun pruneDirectoryFiles(dir: File, suffix: String, keepLatest: Int) {
        val matching = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(suffix) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (matching.size > keepLatest) {
            matching.drop(keepLatest).forEach { it.delete() }
        }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .take(40)
            .trim('_')
    }

    companion object {
        const val MAX_BACKUP_ARCHIVE_BYTES = 200L * 1024L * 1024L
        const val MAX_JSON_BYTES = 30L * 1024L * 1024L
        const val MAX_TOTAL_EXTRACTED_BYTES = 250L * 1024L * 1024L
        // Supports full ZIP archives for up to MAX_IMPORT_BOOKS (each book has 1 .md + 1 cover + metadata)
        const val MAX_ZIP_ENTRIES = 12_000
        const val MAX_IMPORT_BOOKS = 5000
        const val MAX_QUOTES_PER_BOOK = 500
        const val MAX_EVENTS_PER_BOOK = 200
    }
}
