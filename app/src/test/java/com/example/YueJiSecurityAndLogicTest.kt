package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupArchiveEngine
import com.example.data.local.CoverImageStore
import com.example.data.local.YueJiDatabase
import com.example.data.model.BookRecord
import com.example.data.model.CoverType
import com.example.data.model.QuoteRecord
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import com.example.data.model.TimelineEventRecord
import com.example.ui.components.localMillisToUtcPickerMillis
import com.example.ui.components.utcPickerMillisToLocalMillis
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class YueJiSecurityAndLogicTest {

    private lateinit var context: android.content.Context
    private lateinit var database: YueJiDatabase
    private lateinit var coverStore: CoverImageStore
    private lateinit var backupEngine: BackupArchiveEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, YueJiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        coverStore = CoverImageStore(context)
        backupEngine = BackupArchiveEngine(context, database, coverStore)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun coverImageStore_rejectsPathTraversalAndNonImageFilenames() {
        val dbDir = File(context.filesDir.parentFile, "databases").apply { mkdirs() }
        val sentinelDb = File(dbDir, "yueji_library.db").apply { writeText("sqlite_header") }

        assertNull(CoverImageStore.sanitizeSafeCoverFileName("../../databases/yueji_library.db"))
        assertNull(CoverImageStore.sanitizeSafeCoverFileName("../secret.jpg"))
        assertNull(CoverImageStore.sanitizeSafeCoverFileName("nested/cover.jpg"))
        assertNull(CoverImageStore.sanitizeSafeCoverFileName("payload.db"))
        assertNull(CoverImageStore.sanitizeSafeCoverFileName(".hidden.jpg"))

        // Even though the target file exists, getCoverFile must block traversal and return null
        assertNull(coverStore.getCoverFile("../../databases/yueji_library.db"))
        assertTrue(sentinelDb.exists())

        // Valid cover filename passes validation
        assertEquals("cover_1a2b3c4d5e6f.jpg", CoverImageStore.sanitizeSafeCoverFileName("cover_1a2b3c4d5e6f.jpg"))
    }

    @Test
    fun backupImport_sanitizesMaliciousCoverPathRatingAndDuplicateUuids() {
        val craftedJson = """
            {
              "schemaVersion": 2,
              "appName": "阅迹",
              "exportedAt": 1738627200000,
              "books": [
                {
                  "uuid": "dup-uuid",
                  "title": "测试书目一",
                  "author": "作者甲",
                  "platform": "晋江",
                  "status": "FINISHED",
                  "statusEvaluation": "FINISHED_AMAZING",
                  "mood": "LOVED",
                  "rating": 99.5,
                  "coverType": "IMAGE",
                  "coverImageFileName": "../../databases/yueji_library.db",
                  "coverOrientation": "INVALID_ORIENTATION",
                  "createdAt": 1738627200000,
                  "updatedAt": 1738627200000,
                  "quotes": [],
                  "timelineEvents": []
                },
                {
                  "uuid": "dup-uuid",
                  "title": "测试书目二",
                  "author": "作者乙",
                  "platform": "起点",
                  "status": "DROPPED",
                  "statusEvaluation": "DROPPED_BIG_MINE",
                  "mood": "DISLIKED",
                  "rating": -5.0,
                  "coverType": "SOLID",
                  "coverImageFileName": null,
                  "createdAt": 0,
                  "updatedAt": 0,
                  "quotes": [],
                  "timelineEvents": []
                }
              ]
            }
        """.trimIndent()

        val bundles = backupEngine.decodePayloadToBundles(craftedJson)
        assertEquals(2, bundles.size)

        val first = bundles[0].book
        assertNull(first.coverImageFileName)
        assertEquals(CoverType.SOLID.name, first.coverType)
        assertEquals(10.0f, first.rating)

        val second = bundles[1].book
        assertNotEquals(first.uuid, second.uuid)
        assertEquals(0.5f, second.rating)
        assertTrue(second.createdAt > 0L)
    }

    @Test
    fun backupImport_blocksZipSlipEntriesAndExcessiveZipEntryCount() {
        // 1. Zip-Slip cover entry should be ignored safely and never written outside exports/import_covers_*
        val validJson = backupEngine.serializePayloadToJson(
            listOf(
                BookRecord(
                    title = "安全测试",
                    platform = "晋江",
                    status = ReadingStatus.WANT,
                    statusEvaluation = StatusEvaluation.WANT_EAGER
                )
            )
        )
        val zipSlipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("yueji_backup.json"))
                zos.write(validJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("covers/../../escaped_cover.jpg"))
                zos.write(byteArrayOf(1, 2, 3, 4))
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val preview = backupEngine.inspectBackupBytes(zipSlipBytes, "crafted.zip")
        assertFalse(preview.hasCoverImages)
        assertNull(preview.extractedCoverDirPath)
        assertFalse(File(context.filesDir, "escaped_cover.jpg").exists())

        // 2. Archive with > MAX_ZIP_ENTRIES must be rejected
        val tooManyEntriesBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                repeat(BackupArchiveEngine.MAX_ZIP_ENTRIES + 5) { i ->
                    zos.putNextEntry(ZipEntry("books/book_$i.md"))
                    zos.write("x".toByteArray())
                    zos.closeEntry()
                }
            }
            baos.toByteArray()
        }
        try {
            backupEngine.inspectBackupBytes(tooManyEntriesBytes, "bomb.zip")
            fail("Expected ZIP with excessive entries to throw")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("安全上限"))
        }
    }

    @Test
    fun databaseSnapshot_rejectsTargetOutsideFilesDir() = runBlocking {
        val outsideTarget = File(context.cacheDir, "escaped_snapshot.db")
        val allowed = database.createConsistentSnapshot(context, outsideTarget)
        assertFalse(allowed)
        assertFalse(outsideTarget.exists())
    }

    @Test
    fun datePickerConversion_doesNotShiftDayInNegativeUtcOffset() {
        val laTimeZone = TimeZone.getTimeZone("America/Los_Angeles")
        // Simulate Material 3 DatePicker returning UTC midnight for 2025/02/04
        val utcMidnight20250204 = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2025, Calendar.FEBRUARY, 4, 0, 0, 0)
        }.timeInMillis

        val localMillis = utcPickerMillisToLocalMillis(utcMidnight20250204, laTimeZone)
        val formattedInLa = SimpleDateFormat("yyyy/MM/dd", Locale.CHINA).apply {
            timeZone = laTimeZone
        }.format(Date(localMillis))

        assertEquals("2025/02/04", formattedInLa)

        // Round-trip back to DatePicker UTC midnight must stay 2025/02/04 UTC
        val roundTrippedUtc = localMillisToUtcPickerMillis(localMillis, laTimeZone)
        assertEquals(utcMidnight20250204, roundTrippedUtc)
    }

    @Test
    fun markdownExport_containsDynamicEvaluationsAndTimeline() {
        val book = BookRecord(
            title = "长风渡",
            author = "墨书白",
            platform = "晋江",
            status = ReadingStatus.FINISHED,
            statusEvaluation = StatusEvaluation.FINISHED_AMAZING,
            review = "情感递进极其细腻",
            quotes = listOf(QuoteRecord(bookId = 1L, content = "愿我如星君如月")),
            timelineEvents = listOf(
                TimelineEventRecord(
                    bookId = 1L,
                    status = ReadingStatus.WANT,
                    evaluation = StatusEvaluation.WANT_EAGER,
                    note = "刷到推文立刻加入书单",
                    eventDate = 1738670400000L
                ),
                TimelineEventRecord(
                    bookId = 1L,
                    status = ReadingStatus.FINISHED,
                    evaluation = StatusEvaluation.FINISHED_AMAZING,
                    note = "一口气熬夜看完",
                    eventDate = 1772625600000L
                )
            )
        )
        val md = backupEngine.generateBookMarkdown(book)
        assertNotNull(md)
        assertTrue(md.contains("## 读后感"))
        assertTrue(md.contains("情感递进极其细腻"))
        assertTrue(md.contains("## 阅读时间线"))
        assertTrue(md.contains("发现想看（非常期待）"))
        assertTrue(md.contains("阅读完毕（非常好看）"))
        assertTrue(md.contains("## 金句摘录"))
        assertTrue(md.contains("愿我如星君如月"))
    }
}
