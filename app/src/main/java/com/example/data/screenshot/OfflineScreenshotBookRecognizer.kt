package com.example.data.screenshot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure on-device offline screenshot book recognizer:
 * - Safely decodes only the upper half of a screenshot to prevent OOM on long screenshots.
 * - Runs bundled ML Kit Chinese OCR completely offline (zero network required).
 * - Automatically detects & crops the portrait book cover, excludes cover art text, and parses Title & Author.
 */
class OfflineScreenshotBookRecognizer(private val context: Context) {

    private val recognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    private val tempCropsDir: File
        get() = File(context.cacheDir, "screenshot_crops").apply { if (!exists()) mkdirs() }

    suspend fun recognizeFromUri(uri: Uri): ScreenshotBookDraft = withContext(Dispatchers.IO) {
        val (fullBitmap, fullHeight) = decodeSafeScreenshot(uri)
            ?: return@withContext ScreenshotBookDraft(
                feedbackMessage = "无法读取该图片，请重新选择网文详情页截图"
            )

        val upperHeight = min(
            fullBitmap.height,
            max((fullHeight * 0.50f).roundToInt(), min(fullBitmap.height, 960))
        )
        val topBitmap = if (upperHeight < fullBitmap.height) {
            Bitmap.createBitmap(fullBitmap, 0, 0, fullBitmap.width, upperHeight).also {
                fullBitmap.recycle()
            }
        } else {
            fullBitmap
        }

        try {
            val ocrText = runOfflineOcr(topBitmap)
            val ocrLines = extractOcrLines(ocrText)

            val coverRect = ScreenshotCoverDetector.detectCoverRect(
                topBitmap = topBitmap,
                fullScreenHeight = fullHeight,
                ocrLines = ocrLines
            )

            val parsed = ScreenshotLayoutParser.parse(
                lines = ocrLines,
                imageWidth = topBitmap.width,
                fullImageHeight = fullHeight,
                coverRect = coverRect
            )

            val croppedFile = coverRect?.let { rect ->
                saveCroppedCoverToTemp(topBitmap, rect)
            }

            val message = buildFeedbackMessage(
                title = parsed.title,
                author = parsed.author,
                hasCover = croppedFile != null
            )

            ScreenshotBookDraft(
                title = parsed.title,
                author = parsed.author,
                croppedCoverFile = croppedFile,
                feedbackMessage = message
            )
        } finally {
            if (!topBitmap.isRecycled) {
                topBitmap.recycle()
            }
        }
    }

    suspend fun cleanupTempCrop(file: File?) = withContext(Dispatchers.IO) {
        if (file == null) return@withContext
        val dirCanonical = runCatching { tempCropsDir.canonicalPath }.getOrNull() ?: return@withContext
        val fileCanonical = runCatching { file.canonicalPath }.getOrNull() ?: return@withContext
        if (fileCanonical.startsWith(dirCanonical + File.separator) && file.exists()) {
            file.delete()
        }
    }

    private fun decodeSafeScreenshot(uri: Uri): Pair<Bitmap, Int>? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            // Target width <= 1440px (plenty sharp for Chinese OCR & crisp cover crops, safe memory footprint)
            var sampleSize = 1
            while (rawW / sampleSize > 1440) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            decoded to decoded.height
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun runOfflineOcr(bitmap: Bitmap): Text = suspendCancellableCoroutine { cont ->
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(inputImage)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            .addOnFailureListener { error ->
                if (cont.isActive) cont.resumeWithException(error)
            }
    }

    private fun extractOcrLines(text: Text): List<OcrLineBox> {
        val result = ArrayList<OcrLineBox>()
        for (block in text.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                val content = line.text.trim()
                if (content.isNotEmpty()) {
                    result.add(
                        OcrLineBox(
                            text = content,
                            left = box.left,
                            top = box.top,
                            right = box.right,
                            bottom = box.bottom
                        )
                    )
                }
            }
        }
        return result
    }

    private fun saveCroppedCoverToTemp(source: Bitmap, rect: PixelRect): File? {
        val safe = rect.clampTo(source.width, source.height)
        if (!safe.isValid() || safe.width < 36 || safe.height < 48) return null

        val cropped = Bitmap.createBitmap(source, safe.left, safe.top, safe.width, safe.height)
        val maxSide = 720
        val longest = max(cropped.width, cropped.height)
        val finalBitmap = if (longest > maxSide) {
            val scale = maxSide.toFloat() / longest.toFloat()
            val tw = (cropped.width * scale).roundToInt().coerceAtLeast(1)
            val th = (cropped.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(cropped, tw, th, true).also {
                if (it !== cropped) cropped.recycle()
            }
        } else {
            cropped
        }

        return try {
            pruneOldTempCrops()
            val outFile = File(tempCropsDir, "crop_${UUID.randomUUID().toString().take(12)}.jpg")
            FileOutputStream(outFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            outFile
        } catch (_: Exception) {
            null
        } finally {
            if (!finalBitmap.isRecycled) finalBitmap.recycle()
        }
    }

    private fun pruneOldTempCrops() {
        val existing = tempCropsDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }
            ?: return
        if (existing.size >= 8) {
            existing.drop(7).forEach { it.delete() }
        }
    }

    private fun buildFeedbackMessage(title: String, author: String, hasCover: Boolean): String {
        val parts = buildList {
            if (title.isNotBlank()) add("书名")
            if (author.isNotBlank()) add("作者")
            if (hasCover) add("封面")
        }
        return when {
            parts.size == 3 -> "已离线识别书名、作者并自动裁切封面"
            parts.isNotEmpty() -> "已自动提取${parts.joinToString("与")}，其余可手动微调"
            else -> "未在截图中识别到书名或封面，请更换详情页截图或手动填写"
        }
    }
}
