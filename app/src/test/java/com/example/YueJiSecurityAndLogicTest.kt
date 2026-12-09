package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupArchiveEngine
import com.example.data.local.BookEntity
import com.example.data.local.CoverImageStore
import com.example.data.local.SecureSecretBox
import com.example.data.local.YueJiDatabase
import com.example.data.local.decodeTags
import com.example.data.model.BookRecord
import com.example.data.model.CoverType
import com.example.data.model.QuoteRecord
import com.example.data.model.ReadingStatus
import com.example.data.model.StatusEvaluation
import com.example.data.model.TimelineEventRecord
import com.example.data.screenshot.OcrLineBox
import com.example.data.screenshot.PixelRect
import com.example.data.screenshot.ScreenshotCoverDetector
import com.example.data.screenshot.ScreenshotLayoutParser
import com.example.data.weread.WeReadBookmark
import com.example.data.weread.WeReadBookmarkListResponse
import com.example.data.weread.WeReadChapter
import com.example.data.weread.WeReadGatewayClient
import com.example.data.weread.WeReadMineReviewBody
import com.example.data.weread.WeReadNotebookBookInfo
import com.example.data.weread.WeReadNotebookItem
import com.example.data.weread.WeReadShelfBook
import com.example.data.weread.WeReadSyncEngine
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

    @Test
    fun weReadGatewayClient_enforcesStrictCdnCoverAllowlist() {
        assertEquals(
            "https://wfqqreader-1252317822.image.myqcloud.com/cover.jpg",
            WeReadGatewayClient.validateAllowedCoverUrl("https://wfqqreader-1252317822.image.myqcloud.com/cover.jpg")
        )
        assertEquals(
            "https://res.weread.qq.com/cover/123.jpg",
            WeReadGatewayClient.validateAllowedCoverUrl("http://res.weread.qq.com/cover/123.jpg")
        )
        assertEquals(
            "https://cdn.qpic.cn/b/book.jpg",
            WeReadGatewayClient.validateAllowedCoverUrl("http://cdn.qpic.cn/b/book.jpg")
        )

        assertNull(WeReadGatewayClient.validateAllowedCoverUrl("http://127.0.0.1/cover.jpg"))
        assertNull(WeReadGatewayClient.validateAllowedCoverUrl("http://169.254.169.254/latest/meta-data"))
        assertNull(WeReadGatewayClient.validateAllowedCoverUrl("https://evil.example.com/qq.com.jpg"))
        assertNull(WeReadGatewayClient.validateAllowedCoverUrl("https://fakeqq.com/cover.jpg"))
        assertNull(WeReadGatewayClient.validateAllowedCoverUrl("javascript:alert(1)"))
        assertNull(WeReadGatewayClient.validateAllowedCoverUrl(""))
    }

    @Test
    fun weReadSyncEngine_mapsTimestampsStatusesNotesAndTagsAccurately() {
        val shelfBooks = mapOf(
            "b1" to WeReadShelfBook(
                bookId = "b1",
                title = "三体",
                author = "刘慈欣",
                category = "科幻-硬科幻",
                readUpdateTime = 1710000000L,
                finishReading = 1
            ),
            "b2" to WeReadShelfBook(
                bookId = "b2",
                title = "明朝那些事儿",
                author = "当年明月",
                category = "历史",
                readUpdateTime = 1715000000L,
                finishReading = 0
            ),
            "b3" to WeReadShelfBook(
                bookId = "b3",
                title = "红楼梦",
                author = "曹雪芹",
                readUpdateTime = 0L,
                finishReading = 0
            )
        )
        val notebooks = mapOf(
            "b1" to WeReadNotebookItem(
                bookId = "b1",
                book = WeReadNotebookBookInfo(bookId = "b1", title = "三体", author = "刘慈欣"),
                noteCount = 1,
                reviewCount = 2,
                readingProgress = 100,
                markedStatus = 1,
                sort = 1710000100L
            ),
            "b2" to WeReadNotebookItem(
                bookId = "b2",
                readingProgress = 42,
                sort = 1715000000L
            )
        )
        val bookmarks = mapOf(
            "b1" to WeReadBookmarkListResponse(
                updated = listOf(
                    WeReadBookmark(
                        bookmarkId = "bm_001",
                        bookId = "b1",
                        chapterUid = 7,
                        markText = "给岁月以文明，而不是给文明以岁月。",
                        createTime = 1710000050L,
                        range = "100-120"
                    )
                ),
                chapters = listOf(WeReadChapter(chapterUid = 7, title = "第七章 黑暗森林"))
            )
        )
        val reviews = mapOf(
            "b1" to listOf(
                WeReadMineReviewBody(
                    reviewId = "rv_thought",
                    content = "宇宙尺度的浪漫与残酷",
                    abstractText = "给岁月以文明，而不是给文明以岁月。",
                    range = "100-120",
                    createTime = 1710000060L
                ),
                WeReadMineReviewBody(
                    reviewId = "rv_book",
                    content = "国产科幻巅峰之作",
                    abstractText = null,
                    createTime = 1710000090L
                )
            )
        )

        val bundles = WeReadSyncEngine.buildBundles(
            bookIds = listOf("b1", "b2", "b3"),
            shelfBooksById = shelfBooks,
            notebookById = notebooks,
            archiveTagsByBookId = mapOf("b1" to listOf("年度神作")),
            bookmarksByBook = bookmarks,
            reviewsByBook = reviews,
            coverFilesByBook = emptyMap(),
            nowMillis = 1720000000000L
        )

        assertEquals(3, bundles.size)

        val b1 = bundles.first { it.book.uuid == "weread_book_b1" }
        assertEquals(ReadingStatus.FINISHED.name, b1.book.status)
        assertEquals("微信读书", b1.book.platform)
        assertEquals(1710000100000L, b1.book.updatedAt)
        assertEquals("国产科幻巅峰之作", b1.book.review)
        assertEquals(1, b1.quotes.size)
        assertEquals("weread_bm_bm_001", b1.quotes.first().uuid)
        assertEquals("第七章 黑暗森林", b1.quotes.first().chapterRef)
        assertEquals("宇宙尺度的浪漫与残酷", b1.quotes.first().thought)
        assertEquals(1710000050000L, b1.quotes.first().createdAt)
        val b1Tags = decodeTags(b1.book.tagsSerialized)
        assertTrue("科幻" in b1Tags && "年度神作" in b1Tags)

        val b2 = bundles.first { it.book.uuid == "weread_book_b2" }
        assertEquals(ReadingStatus.READING.name, b2.book.status)
        assertTrue(b2.book.readingNote.contains("42%"))

        val b3 = bundles.first { it.book.uuid == "weread_book_b3" }
        assertEquals(ReadingStatus.WANT.name, b3.book.status)
    }

    @Test
    fun bookDao_mergeWeReadSyncBundles_isNonDestructiveForManualEdits() = runBlocking {
        val dao = database.bookDao()
        // Pre-populate book manually edited by the user
        val existingId = dao.insertBook(
            BookEntity(
                uuid = "weread_book_b9",
                title = "诡秘之主",
                author = "爱潜水的乌贼",
                platform = "微信读书",
                status = ReadingStatus.WANT.name,
                statusEvaluation = StatusEvaluation.WANT_EAGER.name,
                mood = StatusEvaluation.WANT_EAGER.toLegacyMood().name,
                rating = 9.5f,
                review = "我手写的长评绝对不能被覆盖",
                tagsSerialized = "克苏鲁\u001F值得二刷",
                coverType = CoverType.SOLID.name,
                coverColorKey = "terracotta",
                coverOrientation = "VERTICAL",
                createdAt = 1700000000000L,
                updatedAt = 1700000000000L
            )
        )
        assertTrue(existingId > 0L)

        val syncedBundles = WeReadSyncEngine.buildBundles(
            bookIds = listOf("b9"),
            shelfBooksById = mapOf(
                "b9" to WeReadShelfBook(
                    bookId = "b9",
                    title = "诡秘之主",
                    author = "爱潜水的乌贼",
                    category = "奇幻",
                    readUpdateTime = 1715000000L,
                    finishReading = 1
                )
            ),
            notebookById = emptyMap(),
            archiveTagsByBookId = mapOf("b9" to listOf("完本")),
            bookmarksByBook = mapOf(
                "b9" to WeReadBookmarkListResponse(
                    updated = listOf(
                        WeReadBookmark(
                            bookmarkId = "bm_99",
                            bookId = "b9",
                            markText = "我们是守护者，也是一群时刻对抗着危险和疯狂的可怜虫。",
                            createTime = 1715000010L
                        )
                    )
                )
            ),
            reviewsByBook = mapOf(
                "b9" to listOf(
                    WeReadMineReviewBody(
                        reviewId = "rv_99",
                        content = "来自微信读书的新点评",
                        createTime = 1715000020L
                    )
                )
            ),
            coverFilesByBook = mapOf("b9" to "cover_weread_b9.jpg")
        )

        val (booksMerged, quotesAdded) = dao.mergeWeReadSyncBundles(syncedBundles)
        assertEquals(1, booksMerged)
        assertEquals(1, quotesAdded)

        val merged = dao.getAllBooksWithQuotesOnce().single()
        // Status advances WANT -> FINISHED, while manual rating & review stay intact
        assertEquals(ReadingStatus.FINISHED.name, merged.book.status)
        assertEquals(9.5f, merged.book.rating)
        assertEquals("我手写的长评绝对不能被覆盖", merged.book.review)
        // Cover upgraded from SOLID to downloaded IMAGE
        assertEquals(CoverType.IMAGE.name, merged.book.coverType)
        assertEquals("cover_weread_b9.jpg", merged.book.coverImageFileName)
        // Tags merged cleanly without losing manual tags
        val tags = decodeTags(merged.book.tagsSerialized)
        assertTrue("值得二刷" in tags && "奇幻" in tags && "完本" in tags)
        assertEquals(1, merged.quotes.size)

        // Running sync a second time must not duplicate quotes
        val (_, quotesAddedSecondRun) = dao.mergeWeReadSyncBundles(syncedBundles)
        assertEquals(0, quotesAddedSecondRun)
        assertEquals(1, dao.getAllBooksWithQuotesOnce().single().quotes.size)
    }

    @Test
    fun secureSecretBox_maskKeyPreview_hidesMiddleCharacters() {
        assertEquals("wrk-••••9f2a", SecureSecretBox.maskKeyPreview("wrk-1234567890abcdef9f2a"))
        assertEquals("••••", SecureSecretBox.maskKeyPreview("short"))
    }

    @Test
    fun screenshotLayoutParser_extractsJinjiangTitleAndAuthorIgnoringCoverArtText() {
        val w = 1080
        val h = 2400
        val coverRect = PixelRect(left = 28, top = 232, right = 276, bottom = 586)
        val lines = listOf(
            // Status bar noise
            OcrLineBox("2:19", 60, 28, 140, 68),
            OcrLineBox("7.25 MB/s", 680, 28, 760, 68),
            // Centered Jinjiang top teal bar title
            OcrLineBox("哑巴美人", 435, 112, 645, 168),
            // Cover art text (must be excluded!)
            OcrLineBox("完结", 218, 240, 270, 285),
            OcrLineBox("啞巴美人", 48, 260, 118, 510),
            OcrLineBox("茶倪 作品", 170, 540, 262, 576),
            // Right of cover metadata
            OcrLineBox("作者·茶倪", 306, 248, 495, 294),
            OcrLineBox("作者专栏", 890, 238, 1055, 288),
            OcrLineBox("类型: 原创-百合-近代现代-爱情-主攻", 306, 332, 835, 370),
            OcrLineBox("字数: 421,208 (完结)", 306, 382, 635, 418),
            OcrLineBox("点击: 81,308(非v章均)", 306, 430, 630, 466),
            OcrLineBox("状态: 已签约", 306, 526, 480, 562),
            OcrLineBox("开始阅读", 55, 636, 220, 680),
            OcrLineBox("已收藏", 370, 636, 470, 672)
        )

        val parsed = ScreenshotLayoutParser.parse(lines, w, h, coverRect)
        assertEquals("哑巴美人", parsed.title)
        assertEquals("茶倪", parsed.author)
    }

    @Test
    fun screenshotLayoutParser_extractsQidianFanqieWeReadAndDoubanLayouts() {
        val w = 1080
        val h = 2400
        val leftCover = PixelRect(left = 44, top = 210, right = 296, bottom = 560)

        // 1. Qidian (wrapped 2-line title + "author · genre")
        val qidianLines = listOf(
            OcrLineBox("诡秘之主：", 330, 220, 620, 276),
            OcrLineBox("宿命之环", 330, 286, 560, 342),
            OcrLineBox("爱潜水的乌贼 · 奇幻", 330, 368, 690, 408),
            OcrLineBox("完本 · 446万字", 330, 426, 610, 460)
        )
        val qidian = ScreenshotLayoutParser.parse(qidianLines, w, h, leftCover)
        assertEquals("诡秘之主：宿命之环", qidian.title)
        assertEquals("爱潜水的乌贼", qidian.author)

        // 2. Fanqie / Qimao ("author 著")
        val fanqieLines = listOf(
            OcrLineBox("详情", 495, 115, 585, 160),
            OcrLineBox("十日终焉", 330, 224, 590, 286),
            OcrLineBox("杀虫队队员 著", 330, 316, 610, 356),
            OcrLineBox("已完结 · 300万字 · 9.8分", 330, 382, 740, 420)
        )
        val fanqie = ScreenshotLayoutParser.parse(fanqieLines, w, h, leftCover)
        assertEquals("十日终焉", fanqie.title)
        assertEquals("杀虫队队员", fanqie.author)

        // 3. WeRead / Douban Reading (left cover + chevron author)
        val weReadLeftLines = listOf(
            OcrLineBox("太白金星有点烦", 340, 232, 780, 294),
            OcrLineBox("马伯庸 >", 340, 326, 510, 368),
            OcrLineBox("24.6万字 · 推荐值 95.3%", 340, 396, 750, 434)
        )
        val weReadLeft = ScreenshotLayoutParser.parse(weReadLeftLines, w, h, leftCover)
        assertEquals("太白金星有点烦", weReadLeft.title)
        assertEquals("马伯庸", weReadLeft.author)

        // 4. Centered-cover WeRead / Douban Reading layout
        val centerCover = PixelRect(left = 390, top = 210, right = 690, bottom = 620)
        val centerLines = listOf(
            OcrLineBox("活着", 480, 660, 600, 722),
            OcrLineBox("余华 著", 470, 748, 610, 788),
            OcrLineBox("豆瓣评分 9.4分", 410, 818, 670, 854)
        )
        val weReadCenter = ScreenshotLayoutParser.parse(centerLines, w, h, centerCover)
        assertEquals("活着", weReadCenter.title)
        assertEquals("余华", weReadCenter.author)
    }

    @Test
    fun screenshotCoverDetector_locatesJinjiangLeftCoverAccuratelyBelowTealAppBar() {
        val w = 360
        val fullH = 800
        val topH = 384
        val pixels = IntArray(w * topH)
        val teal = android.graphics.Color.rgb(44, 155, 133)
        val white = android.graphics.Color.rgb(255, 255, 255)

        // Fill top teal nav bar (y = 0..67) and white card body (y = 68..383)
        for (y in 0 until topH) {
            val rowColor = if (y < 68) teal else white
            val rowOff = y * w
            for (x in 0 until w) {
                pixels[rowOff + x] = rowColor
            }
        }

        // Paint a rich textured portrait cover at x=9..92 (w=83), y=78..195 (h=117, ratio=0.71)
        for (y in 78 until 195) {
            val rowOff = y * w
            for (x in 9 until 92) {
                val r = ((x * 7 + y * 3) % 160) + 30
                val g = ((x * 5 + y * 11) % 150) + 40
                val b = ((x * 13 + y * 5) % 170) + 50
                pixels[rowOff + x] = android.graphics.Color.rgb(r, g, b)
            }
        }

        val ocrLines = listOf(
            OcrLineBox("哑巴美人", 145, 36, 215, 56),
            OcrLineBox("作者·茶倪", 102, 82, 168, 98),
            OcrLineBox("类型: 原创-百合", 102, 110, 260, 124),
            OcrLineBox("字数: 421,208", 102, 128, 220, 142),
            OcrLineBox("状态: 已签约", 102, 174, 190, 188)
        )

        val detected = ScreenshotCoverDetector.detectCoverInPixelGrid(
            pixels = pixels,
            width = w,
            height = topH,
            fullHeight = fullH,
            ocrLines = ocrLines
        )
        assertNotNull(detected)
        val rect = detected!!
        assertTrue("Expected left near 9, got ${rect.left}", rect.left in 7..13)
        assertTrue("Expected right near 92, got ${rect.right}", rect.right in 88..95)
        assertTrue("Expected top near 78 (below teal bar), got ${rect.top}", rect.top in 75..82)
        assertTrue("Expected bottom near 195, got ${rect.bottom}", rect.bottom in 191..198)
        assertTrue("Cover must not bleed into right metadata column", rect.right < 102)
    }
}
