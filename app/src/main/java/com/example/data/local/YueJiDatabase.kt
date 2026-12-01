package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Database(
    entities = [BookEntity::class, QuoteEntity::class, TimelineEventEntity::class],
    version = 2,
    exportSchema = false
)
abstract class YueJiDatabase : RoomDatabase() {

    abstract fun bookDao(): BookDao

    /**
     * Performs a lightweight SQLite integrity check (PRAGMA quick_check) and verifies WAL + synchronous mode.
     */
    suspend fun runIntegrityCheck(context: Context): IntegrityResult = withContext(Dispatchers.IO) {
        try {
            val db = openHelper.readableDatabase
            val quickCheck = db.query("PRAGMA quick_check").use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else "unknown"
            }
            val journalMode = db.query("PRAGMA journal_mode").use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else "unknown"
            }
            val syncMode = db.query("PRAGMA synchronous").use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else -1
            }
            val dbFile = context.getDatabasePath(DATABASE_NAME)
            val walFile = File("${dbFile.absolutePath}-wal")
            val shmFile = File("${dbFile.absolutePath}-shm")
            val totalSize = (if (dbFile.exists()) dbFile.length() else 0L) +
                (if (walFile.exists()) walFile.length() else 0L) +
                (if (shmFile.exists()) shmFile.length() else 0L)

            IntegrityResult(
                isHealthy = quickCheck.equals("ok", ignoreCase = true),
                walEnabled = journalMode.equals("wal", ignoreCase = true),
                syncFullEnabled = syncMode == 2,
                message = if (quickCheck.equals("ok", ignoreCase = true)) {
                    "校验通过 · WAL 保护运行中"
                } else {
                    "检测到异常：$quickCheck"
                },
                databaseSizeBytes = totalSize
            )
        } catch (e: Exception) {
            IntegrityResult(
                isHealthy = false,
                walEnabled = false,
                syncFullEnabled = false,
                message = "校验异常：${e.localizedMessage ?: "未知错误"}",
                databaseSizeBytes = 0L
            )
        }
    }

    /**
     * Generates a consistent, atomic SQLite snapshot using VACUUM INTO instead of hot-copying the live DB file.
     * Target path is strictly confined within app-private filesDir.
     */
    suspend fun createConsistentSnapshot(context: Context, targetFile: File): Boolean = withContext(Dispatchers.IO) {
        try {
            val allowedRoot = context.filesDir.canonicalPath
            val canonicalTarget = targetFile.canonicalPath
            if (!canonicalTarget.startsWith(allowedRoot + File.separator)) {
                return@withContext false
            }
            targetFile.parentFile?.mkdirs()
            if (targetFile.exists()) {
                targetFile.delete()
            }
            val escapedPath = canonicalTarget.replace("'", "''")
            val db = openHelper.writableDatabase
            db.execSQL("PRAGMA wal_checkpoint(PASSIVE)")
            db.execSQL("VACUUM INTO '$escapedPath'")
            targetFile.exists() && targetFile.length() > 0L
        } catch (_: Exception) {
            false
        }
    }

    data class IntegrityResult(
        val isHealthy: Boolean,
        val walEnabled: Boolean,
        val syncFullEnabled: Boolean,
        val message: String,
        val databaseSizeBytes: Long
    )

    companion object {
        const val DATABASE_NAME = "yueji_library.db"

        /**
         * Lossless schema migration from v1 to v2:
         * Adds state-driven evaluation & note columns and creates timeline_events table,
         * backfilling initial timeline milestones for any pre-existing books.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE books ADD COLUMN statusEvaluation TEXT NOT NULL DEFAULT 'FINISHED_GOOD'")
                db.execSQL("ALTER TABLE books ADD COLUMN wantReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE books ADD COLUMN readingNote TEXT NOT NULL DEFAULT ''")

                // Backfill statusEvaluation from existing status + mood
                db.execSQL(
                    """
                    UPDATE books SET statusEvaluation = CASE
                        WHEN status = 'WANT' AND mood = 'LOVED' THEN 'WANT_EAGER'
                        WHEN status = 'WANT' AND mood = 'LIKED' THEN 'WANT_CURIOUS'
                        WHEN status = 'WANT' THEN 'WANT_MEH'
                        WHEN status = 'READING' AND mood = 'LOVED' THEN 'READING_HOOKED'
                        WHEN status = 'READING' AND mood = 'LIKED' THEN 'READING_SMOOTH'
                        WHEN status = 'READING' THEN 'READING_SLOW'
                        WHEN status = 'DROPPED' AND mood = 'DISLIKED' THEN 'DROPPED_BIG_MINE'
                        WHEN status = 'DROPPED' THEN 'DROPPED_BORING'
                        WHEN mood = 'LOVED' THEN 'FINISHED_AMAZING'
                        WHEN mood = 'LIKED' THEN 'FINISHED_GOOD'
                        ELSE 'FINISHED_MEH'
                    END
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS timeline_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        uuid TEXT NOT NULL,
                        bookId INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        evaluation TEXT NOT NULL,
                        note TEXT NOT NULL DEFAULT '',
                        eventDate INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(bookId) REFERENCES books(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_timeline_events_bookId ON timeline_events(bookId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_timeline_events_eventDate ON timeline_events(eventDate)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_timeline_events_uuid ON timeline_events(uuid)")

                // Backfill initial timeline milestone for existing books
                db.execSQL(
                    """
                    INSERT INTO timeline_events (uuid, bookId, status, evaluation, note, eventDate, createdAt)
                    SELECT uuid || '_init', id, status, statusEvaluation,
                        CASE
                            WHEN status = 'DROPPED' AND dropReason != '' THEN dropReason
                            WHEN review != '' THEN review
                            ELSE oneLineNote
                        END,
                        createdAt, createdAt
                    FROM books
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: YueJiDatabase? = null

        fun getInstance(context: Context): YueJiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): YueJiDatabase {
            return Room.databaseBuilder(
                appContext,
                YueJiDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA synchronous = FULL")
                        db.execSQL("PRAGMA foreign_keys = ON")
                    }
                })
                .build()
        }
    }
}
