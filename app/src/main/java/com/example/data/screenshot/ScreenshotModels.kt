package com.example.data.screenshot

import java.io.File

/**
 * Pure Kotlin OCR line representation decoupled from Android Rect for deterministic JVM testing.
 */
data class OcrLineBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
}

data class PixelRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val aspectRatio: Float get() = if (height > 0) width.toFloat() / height.toFloat() else 0f

    fun isValid(): Boolean = width > 0 && height > 0

    fun containsPoint(x: Int, y: Int, expandPx: Int = 0): Boolean {
        return x >= (left - expandPx) &&
            x <= (right + expandPx) &&
            y >= (top - expandPx) &&
            y <= (bottom + expandPx)
    }

    fun overlapRatioWith(other: OcrLineBox): Float {
        val lineArea = other.width.toLong() * other.height.toLong()
        if (lineArea <= 0L) return 0f
        val interLeft = maxOf(left, other.left)
        val interTop = maxOf(top, other.top)
        val interRight = minOf(right, other.right)
        val interBottom = minOf(bottom, other.bottom)
        val interW = (interRight - interLeft).coerceAtLeast(0).toLong()
        val interH = (interBottom - interTop).coerceAtLeast(0).toLong()
        return (interW * interH).toFloat() / lineArea.toFloat()
    }

    fun clampTo(maxWidth: Int, maxHeight: Int): PixelRect {
        val l = left.coerceIn(0, (maxWidth - 1).coerceAtLeast(0))
        val t = top.coerceIn(0, (maxHeight - 1).coerceAtLeast(0))
        val r = right.coerceIn(l, maxWidth)
        val b = bottom.coerceIn(t, maxHeight)
        return PixelRect(l, t, r, b)
    }

    fun inset(dx: Int, dy: Int): PixelRect {
        val newL = left + dx
        val newR = right - dx
        val newT = top + dy
        val newB = bottom - dy
        return if (newR > newL + 4 && newB > newT + 4) {
            PixelRect(newL, newT, newR, newB)
        } else {
            this
        }
    }
}

data class ParsedScreenshotMeta(
    val title: String = "",
    val author: String = ""
)

data class ScreenshotBookDraft(
    val title: String = "",
    val author: String = "",
    val croppedCoverFile: File? = null,
    val feedbackMessage: String = ""
) {
    val hasAnyContent: Boolean
        get() = title.isNotBlank() || author.isNotBlank() || croppedCoverFile != null
}
