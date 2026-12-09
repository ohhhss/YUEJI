package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * Stores optional user-picked cover photos in persistent app-internal filesDir/covers/ (never cache),
 * compressing them cleanly to preserve minimal disk footprint and privacy.
 */
class CoverImageStore(private val context: Context) {

    private val coversDir: File
        get() = File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }

    fun getCoverFile(fileName: String?): File? {
        val file = resolveConfinedFile(fileName) ?: return null
        return if (file.exists() && file.isFile && file.length() > 0L) file else null
    }

    fun listAllCoverFiles(): List<File> {
        return coversDir.listFiles()?.filter { it.isFile && it.length() > 0L } ?: emptyList()
    }

    fun getStorageStats(): Pair<Int, Long> {
        val files = listAllCoverFiles()
        return files.size to files.sumOf { it.length() }
    }

    /**
     * Reads an image URI returned by the zero-permission Android Photo Picker, downscales to max 720px,
     * and writes a compact JPEG into persistent filesDir/covers/.
     */
    suspend fun importCoverFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) return@withContext null

            val maxDimension = 720
            var sampleSize = 1
            while (max(rawWidth / sampleSize, rawHeight / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val longestSide = max(decoded.width, decoded.height)
            val scaledBitmap = if (longestSide > maxDimension) {
                val scale = maxDimension.toFloat() / longestSide.toFloat()
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val fileName = "cover_${UUID.randomUUID().toString().take(12)}.jpg"
            val outputFile = resolveConfinedFile(fileName) ?: run {
                scaledBitmap.recycle()
                return@withContext null
            }
            FileOutputStream(outputFile).use { out ->
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 84, out)
            }
            scaledBitmap.recycle()
            fileName
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Decodes raw image bytes (capped at MAX_COVER_FILE_BYTES), downscales to max 720px,
     * and writes a compact JPEG into persistent filesDir/covers/.
     */
    suspend fun importCoverFromBytes(bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        try {
            if (bytes.isEmpty() || bytes.size > MAX_COVER_FILE_BYTES) return@withContext null
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)

            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) return@withContext null

            val maxDimension = 720
            var sampleSize = 1
            while (max(rawWidth / sampleSize, rawHeight / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                ?: return@withContext null

            val longestSide = max(decoded.width, decoded.height)
            val scaledBitmap = if (longestSide > maxDimension) {
                val scale = maxDimension.toFloat() / longestSide.toFloat()
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val fileName = "cover_${UUID.randomUUID().toString().take(12)}.jpg"
            val outputFile = resolveConfinedFile(fileName) ?: run {
                scaledBitmap.recycle()
                return@withContext null
            }
            FileOutputStream(outputFile).use { out ->
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 84, out)
            }
            scaledBitmap.recycle()
            fileName
        } catch (_: Exception) {
            null
        }
    }

    suspend fun importCoverFromFile(sourceFile: File): String? = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || !sourceFile.isFile) return@withContext null
            val len = sourceFile.length()
            if (len <= 0L || len > MAX_COVER_FILE_BYTES) return@withContext null
            importCoverFromBytes(sourceFile.readBytes())
        } catch (_: Exception) {
            null
        }
    }

    suspend fun copyRestoredCover(sourceFile: File, targetFileName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || !sourceFile.isFile) return@withContext false
            if (sourceFile.length() <= 0L || sourceFile.length() > MAX_COVER_FILE_BYTES) return@withContext false
            val target = resolveConfinedFile(targetFileName) ?: return@withContext false
            sourceFile.copyTo(target, overwrite = true)
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun deleteCover(fileName: String?) = withContext(Dispatchers.IO) {
        val file = resolveConfinedFile(fileName) ?: return@withContext
        if (file.exists() && file.isFile) {
            file.delete()
        }
    }

    suspend fun pruneOrphanCovers(referencedNames: Set<String>) = withContext(Dispatchers.IO) {
        val safeReferenced = referencedNames.mapNotNull { sanitizeSafeCoverFileName(it) }.toSet()
        listAllCoverFiles().forEach { file ->
            if (file.name !in safeReferenced) {
                file.delete()
            }
        }
    }

    private fun resolveConfinedFile(fileName: String?): File? {
        val safeName = sanitizeSafeCoverFileName(fileName) ?: return null
        val dirCanonical = runCatching { coversDir.canonicalPath }.getOrNull() ?: return null
        val candidate = File(coversDir, safeName)
        val candidateCanonical = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        if (!candidateCanonical.startsWith(dirCanonical + File.separator)) return null
        return candidate
    }

    companion object {
        const val MAX_COVER_FILE_BYTES = 5L * 1024L * 1024L
        private val SAFE_COVER_NAME_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,79}\\.(jpg|jpeg|png|webp)$", RegexOption.IGNORE_CASE)

        /**
         * Validates that a cover filename is a simple image filename without path traversal segments or separators.
         */
        fun sanitizeSafeCoverFileName(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains("..") || trimmed.contains('\u0000')) {
                return null
            }
            if (!SAFE_COVER_NAME_REGEX.matches(trimmed)) return null
            return trimmed
        }
    }
}
