package com.example.data.screenshot

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Automatically detects the portrait book cover rectangle in mobile book-detail screenshots
 * (Jinjiang, Qidian, Fanqie, Qimao, WeRead, Douban Reading) using multi-signal analysis:
 * 1. Top navigation-bar color transition detection (isolates teal/colored top bars).
 * 2. Local background-contrast & edge-gradient foreground projection inside OCR-anchored search zones.
 * 3. Supports both left-aligned covers and top-centered covers, with inward trim for clean corners.
 */
object ScreenshotCoverDetector {

    private const val ANALYSIS_TARGET_WIDTH = 360

    fun detectCoverRect(
        topBitmap: Bitmap,
        fullScreenHeight: Int,
        ocrLines: List<OcrLineBox>
    ): PixelRect? {
        val origW = topBitmap.width
        val origH = topBitmap.height
        if (origW < 100 || origH < 100 || fullScreenHeight < 200) return null

        val scale = if (origW > ANALYSIS_TARGET_WIDTH) {
            ANALYSIS_TARGET_WIDTH.toFloat() / origW.toFloat()
        } else {
            1f
        }
        val workW = (origW * scale).roundToInt().coerceAtLeast(80)
        val workH = (origH * scale).roundToInt().coerceAtLeast(80)
        val workFullH = (fullScreenHeight * scale).roundToInt().coerceAtLeast(workH)

        val workBitmap = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(topBitmap, workW, workH, true)
        } else {
            topBitmap
        }

        try {
            val pixels = IntArray(workW * workH)
            workBitmap.getPixels(pixels, 0, workW, 0, 0, workW, workH)

            val scaledLines = ocrLines.map { line ->
                OcrLineBox(
                    text = line.text,
                    left = (line.left * scale).roundToInt(),
                    top = (line.top * scale).roundToInt(),
                    right = (line.right * scale).roundToInt(),
                    bottom = (line.bottom * scale).roundToInt()
                )
            }

            val detectedInWork = detectCoverInPixelGrid(
                pixels = pixels,
                width = workW,
                height = workH,
                fullHeight = workFullH,
                ocrLines = scaledLines
            ) ?: return null

            // Map back to original topBitmap coordinates and trim 1.5% to remove rounded corners/shadows
            val invScale = 1f / scale
            val mapped = PixelRect(
                left = (detectedInWork.left * invScale).roundToInt(),
                top = (detectedInWork.top * invScale).roundToInt(),
                right = (detectedInWork.right * invScale).roundToInt(),
                bottom = (detectedInWork.bottom * invScale).roundToInt()
            ).clampTo(origW, origH)

            val trimX = (mapped.width * 0.015f).roundToInt().coerceIn(1, 8)
            val trimY = (mapped.height * 0.015f).roundToInt().coerceIn(1, 10)
            return mapped.inset(trimX, trimY).clampTo(origW, origH)
        } finally {
            if (workBitmap !== topBitmap && !workBitmap.isRecycled) {
                workBitmap.recycle()
            }
        }
    }

    /**
     * Pure pixel-grid implementation so unit tests can verify cover detection deterministically.
     */
    internal fun detectCoverInPixelGrid(
        pixels: IntArray,
        width: Int,
        height: Int,
        fullHeight: Int,
        ocrLines: List<OcrLineBox>
    ): PixelRect? {
        if (pixels.size < width * height || width < 60 || height < 60) return null

        val navBarBottom = detectTopNavBarBottom(pixels, width, height, fullHeight)
        val headerMinY = max(navBarBottom + 2, (fullHeight * 0.055f).roundToInt())

        // Identify right-side metadata text lines (typical left-cover layout: Jinjiang, Qidian, Fanqie, Qimao, WeRead, Douban)
        val rightMetaLines = ocrLines.filter { line ->
            line.top >= headerMinY - (fullHeight * 0.015f).roundToInt() &&
                line.bottom <= min(height, (fullHeight * 0.34f).roundToInt()) &&
                line.left >= (width * 0.24f).roundToInt() &&
                line.left <= (width * 0.48f).roundToInt() &&
                line.text.trim().length >= 2 &&
                !isStatusBarNoise(line, fullHeight)
        }.sortedBy { it.top }

        if (rightMetaLines.size >= 2) {
            // Use the lower quartile / minimum left coordinate of right-side lines as a hard right ceiling for the cover
            val sortedLefts = rightMetaLines.map { it.left }.sorted()
            val metaLeft = sortedLefts[min(1, sortedLefts.lastIndex)]
            val metaTop = rightMetaLines.first().top
            val searchLeft = (width * 0.01f).roundToInt()
            val searchRight = (metaLeft - max(2, (width * 0.008f).roundToInt())).coerceAtMost((width * 0.42f).roundToInt())
            val searchTop = max(headerMinY, metaTop - (fullHeight * 0.035f).roundToInt())
            val searchBottom = min(height - 2, metaTop + (fullHeight * 0.24f).roundToInt())

            if (searchRight - searchLeft >= (width * 0.14f).roundToInt() && searchBottom - searchTop >= (fullHeight * 0.08f).roundToInt()) {
                val bgColor = sampleBackgroundForLeftCover(
                    pixels = pixels,
                    width = width,
                    height = height,
                    metaLeft = metaLeft,
                    yStart = searchTop,
                    yEnd = min(searchBottom, metaTop + (fullHeight * 0.16f).roundToInt())
                )
                val found = findForegroundPortraitRect(
                    pixels = pixels,
                    width = width,
                    height = height,
                    fullHeight = fullHeight,
                    searchLeft = searchLeft,
                    searchTop = searchTop,
                    searchRight = searchRight,
                    searchBottom = searchBottom,
                    bgRgb = bgColor,
                    minWidthFrac = 0.14f,
                    maxWidthFrac = 0.38f
                )
                if (found != null) return found

                // Fallback for blurred dark/tinted headers where local background varies:
                // anchor tightly to the metadata column using standard 0.72 portrait cover proportions.
                val estLeft = (width * 0.03f).roundToInt()
                val estRight = (metaLeft - (width * 0.025f).roundToInt()).coerceAtLeast(estLeft + (width * 0.18f).roundToInt())
                val estW = estRight - estLeft
                val estH = (estW / 0.72f).roundToInt()
                val estTop = max(headerMinY, metaTop - (fullHeight * 0.005f).roundToInt())
                val estBottom = min(height - 2, estTop + estH)
                val fallback = PixelRect(estLeft, estTop, estRight, estBottom)
                if (fallback.width >= (width * 0.15f).roundToInt() &&
                    fallback.aspectRatio in 0.55f..0.88f &&
                    hasVisualVariance(pixels, width, fallback)
                ) {
                    return fallback
                }
            }
        }

        // Strategy B: Top-Center Cover layout (some Qidian / Fanqie / WeRead / Douban Reading pages)
        val centeredLines = ocrLines.filter { line ->
            line.top >= (fullHeight * 0.16f).roundToInt() &&
                line.bottom <= min(height, (fullHeight * 0.44f).roundToInt()) &&
                abs(line.centerX - width / 2) <= (width * 0.16f).roundToInt() &&
                !isStatusBarNoise(line, fullHeight)
        }.sortedBy { it.top }

        if (centeredLines.isNotEmpty()) {
            val firstCenterTop = centeredLines.first().top
            val searchTop = max(headerMinY, (fullHeight * 0.06f).roundToInt())
            val searchBottom = min(height - 2, firstCenterTop - 2)
            if (searchBottom - searchTop >= (fullHeight * 0.10f).roundToInt()) {
                val bgColor = sampleBackgroundForCenterCover(
                    pixels = pixels,
                    width = width,
                    height = height,
                    yStart = searchTop,
                    yEnd = searchBottom
                )
                val foundCenter = findForegroundPortraitRect(
                    pixels = pixels,
                    width = width,
                    height = height,
                    fullHeight = fullHeight,
                    searchLeft = (width * 0.22f).roundToInt(),
                    searchTop = searchTop,
                    searchRight = (width * 0.78f).roundToInt(),
                    searchBottom = searchBottom,
                    bgRgb = bgColor,
                    minWidthFrac = 0.18f,
                    maxWidthFrac = 0.44f
                )
                if (foundCenter != null) return foundCenter
            }
        }

        // Strategy C: OCR-free blind left-zone scan (handles screenshots with minimal OCR hits)
        val blindTop = max(headerMinY, (fullHeight * 0.065f).roundToInt())
        val blindBottom = min(height - 2, (fullHeight * 0.34f).roundToInt())
        val blindRight = (width * 0.38f).roundToInt()
        val blindBg = sampleBackgroundForLeftCover(
            pixels = pixels,
            width = width,
            height = height,
            metaLeft = blindRight,
            yStart = blindTop,
            yEnd = blindBottom
        )
        return findForegroundPortraitRect(
            pixels = pixels,
            width = width,
            height = height,
            fullHeight = fullHeight,
            searchLeft = (width * 0.01f).roundToInt(),
            searchTop = blindTop,
            searchRight = blindRight,
            searchBottom = blindBottom,
            bgRgb = blindBg,
            minWidthFrac = 0.16f,
            maxWidthFrac = 0.36f
        )
    }

    /**
     * Detects a solid colored top app bar (such as Jinjiang's teal bar) transitioning sharply into the page card.
     */
    private fun detectTopNavBarBottom(
        pixels: IntArray,
        width: Int,
        height: Int,
        fullHeight: Int
    ): Int {
        val yMin = (fullHeight * 0.045f).roundToInt().coerceIn(4, height - 10)
        val yMax = (fullHeight * 0.125f).roundToInt().coerceIn(yMin + 1, height - 6)
        var bestY = 0
        var bestJump = 0

        for (y in yMin until yMax) {
            val above = sampleRowMedianRgb(pixels, width, y - 2)
            val below = sampleRowMedianRgb(pixels, width, y + 2)
            val jump = abs(above[0] - below[0]) + abs(above[1] - below[1]) + abs(above[2] - below[2])
            if (jump > bestJump) {
                bestJump = jump
                bestY = y
            }
        }
        // Require a strong full-width color jump (e.g. teal -> white is ~350)
        return if (bestJump >= 75) bestY + 2 else (fullHeight * 0.045f).roundToInt()
    }

    private fun sampleRowMedianRgb(pixels: IntArray, width: Int, y: Int): IntArray {
        val step = max(1, width / 24)
        val rs = ArrayList<Int>(24)
        val gs = ArrayList<Int>(24)
        val bs = ArrayList<Int>(24)
        val rowOffset = y * width
        var x = step
        while (x < width - step) {
            val c = pixels[rowOffset + x]
            rs.add(Color.red(c))
            gs.add(Color.green(c))
            bs.add(Color.blue(c))
            x += step
        }
        if (rs.isEmpty()) return intArrayOf(255, 255, 255)
        rs.sort(); gs.sort(); bs.sort()
        val mid = rs.size / 2
        return intArrayOf(rs[mid], gs[mid], bs[mid])
    }

    private fun sampleBackgroundForLeftCover(
        pixels: IntArray,
        width: Int,
        height: Int,
        metaLeft: Int,
        yStart: Int,
        yEnd: Int
    ): IntArray {
        val rs = ArrayList<Int>()
        val gs = ArrayList<Int>()
        val bs = ArrayList<Int>()
        val leftMarginMax = max(2, (width * 0.015f).roundToInt())
        val gutterLeft = (metaLeft - max(3, (width * 0.015f).roundToInt())).coerceAtLeast(leftMarginMax + 1)
        val gutterRight = (metaLeft - 1).coerceAtLeast(gutterLeft)

        val safeTop = yStart.coerceIn(0, height - 1)
        val safeBottom = yEnd.coerceIn(safeTop, height - 1)
        val yStep = max(1, (safeBottom - safeTop) / 28)

        var y = safeTop
        while (y <= safeBottom) {
            val rowOffset = y * width
            for (x in 1..leftMarginMax) {
                if (x < width) {
                    val c = pixels[rowOffset + x]
                    rs.add(Color.red(c)); gs.add(Color.green(c)); bs.add(Color.blue(c))
                }
            }
            for (x in gutterLeft..gutterRight) {
                if (x in 0 until width) {
                    val c = pixels[rowOffset + x]
                    rs.add(Color.red(c)); gs.add(Color.green(c)); bs.add(Color.blue(c))
                }
            }
            y += yStep
        }
        if (rs.isEmpty()) return intArrayOf(255, 255, 255)
        rs.sort(); gs.sort(); bs.sort()
        val mid = rs.size / 2
        return intArrayOf(rs[mid], gs[mid], bs[mid])
    }

    private fun sampleBackgroundForCenterCover(
        pixels: IntArray,
        width: Int,
        height: Int,
        yStart: Int,
        yEnd: Int
    ): IntArray {
        val rs = ArrayList<Int>()
        val gs = ArrayList<Int>()
        val bs = ArrayList<Int>()
        val safeTop = yStart.coerceIn(0, height - 1)
        val safeBottom = yEnd.coerceIn(safeTop, height - 1)
        val yStep = max(1, (safeBottom - safeTop) / 24)
        val xSamples = listOf(
            (width * 0.04f).roundToInt(),
            (width * 0.08f).roundToInt(),
            (width * 0.92f).roundToInt(),
            (width * 0.96f).roundToInt()
        )
        var y = safeTop
        while (y <= safeBottom) {
            val rowOffset = y * width
            for (x in xSamples) {
                if (x in 0 until width) {
                    val c = pixels[rowOffset + x]
                    rs.add(Color.red(c)); gs.add(Color.green(c)); bs.add(Color.blue(c))
                }
            }
            y += yStep
        }
        if (rs.isEmpty()) return intArrayOf(255, 255, 255)
        rs.sort(); gs.sort(); bs.sort()
        val mid = rs.size / 2
        return intArrayOf(rs[mid], gs[mid], bs[mid])
    }

    private fun findForegroundPortraitRect(
        pixels: IntArray,
        width: Int,
        height: Int,
        fullHeight: Int,
        searchLeft: Int,
        searchTop: Int,
        searchRight: Int,
        searchBottom: Int,
        bgRgb: IntArray,
        minWidthFrac: Float,
        maxWidthFrac: Float
    ): PixelRect? {
        val sL = searchLeft.coerceIn(1, width - 2)
        val sR = searchRight.coerceIn(sL + 1, width - 1)
        val sT = searchTop.coerceIn(1, height - 2)
        val sB = searchBottom.coerceIn(sT + 1, height - 1)

        val winW = sR - sL
        val winH = sB - sT
        if (winW < 20 || winH < 20) return null

        val fg = BooleanArray(winW * winH)
        val bgR = bgRgb[0]; val bgG = bgRgb[1]; val bgB = bgRgb[2]

        for (dy in 0 until winH) {
            val y = sT + dy
            val rowOffset = y * width
            val fgRow = dy * winW
            for (dx in 0 until winW) {
                val x = sL + dx
                val c = pixels[rowOffset + x]
                val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
                val bgDiff = abs(r - bgR) + abs(g - bgG) + abs(b - bgB)
                val isFg = if (bgDiff >= 32) {
                    true
                } else {
                    val leftC = pixels[rowOffset + x - 1]
                    val grad = abs(r - Color.red(leftC)) + abs(g - Color.green(leftC)) + abs(b - Color.blue(leftC))
                    grad >= 36
                }
                fg[fgRow + dx] = isFg
            }
        }

        // Pass 1: find tallest contiguous y-band with meaningful foreground density
        val rowDense = BooleanArray(winH) { dy ->
            var count = 0
            val base = dy * winW
            for (dx in 0 until winW) {
                if (fg[base + dx]) count++
            }
            count.toFloat() / winW.toFloat() >= 0.24f
        }
        val yBand1 = findLongestRunWithSmallGaps(rowDense, maxGap = 3) ?: return null

        // Pass 1b: find widest contiguous x-band within yBand1
        val bandH1 = (yBand1.second - yBand1.first + 1).coerceAtLeast(1)
        val colDense1 = BooleanArray(winW) { dx ->
            var count = 0
            for (dy in yBand1.first..yBand1.second) {
                if (fg[dy * winW + dx]) count++
            }
            count.toFloat() / bandH1.toFloat() >= 0.35f
        }
        val xBand1 = findLongestRunWithSmallGaps(colDense1, maxGap = 2) ?: return null

        // Pass 2: refine y-band tightly within xBand1
        val bandW1 = (xBand1.second - xBand1.first + 1).coerceAtLeast(1)
        val rowDense2 = BooleanArray(winH) { dy ->
            var count = 0
            val base = dy * winW
            for (dx in xBand1.first..xBand1.second) {
                if (fg[base + dx]) count++
            }
            count.toFloat() / bandW1.toFloat() >= 0.42f
        }
        val yBand2 = findLongestRunWithSmallGaps(rowDense2, maxGap = 2) ?: yBand1

        // Pass 2b: refine x-band tightly within yBand2
        val bandH2 = (yBand2.second - yBand2.first + 1).coerceAtLeast(1)
        val colDense2 = BooleanArray(winW) { dx ->
            var count = 0
            for (dy in yBand2.first..yBand2.second) {
                if (fg[dy * winW + dx]) count++
            }
            count.toFloat() / bandH2.toFloat() >= 0.42f
        }
        val xBand2 = findLongestRunWithSmallGaps(colDense2, maxGap = 2) ?: xBand1

        val rect = PixelRect(
            left = sL + xBand2.first,
            top = sT + yBand2.first,
            right = sL + xBand2.second + 1,
            bottom = sT + yBand2.second + 1
        )

        val minW = (width * minWidthFrac).roundToInt()
        val maxW = (width * maxWidthFrac).roundToInt()
        val minH = (fullHeight * 0.075f).roundToInt()
        if (rect.width !in minW..maxW || rect.height < minH) return null

        // Portrait book covers typically sit in 0.54..0.88 width/height ratio
        if (rect.aspectRatio !in 0.54f..0.88f) return null
        if (!hasVisualVariance(pixels, width, rect)) return null

        return rect
    }

    private fun findLongestRunWithSmallGaps(flags: BooleanArray, maxGap: Int): Pair<Int, Int>? {
        var bestStart = -1
        var bestEnd = -1
        var bestLen = 0

        var curStart = -1
        var lastTrue = -1
        var gap = 0

        for (i in flags.indices) {
            if (flags[i]) {
                if (curStart == -1) curStart = i
                lastTrue = i
                gap = 0
            } else if (curStart != -1) {
                gap++
                if (gap > maxGap) {
                    val len = lastTrue - curStart + 1
                    if (len > bestLen) {
                        bestLen = len
                        bestStart = curStart
                        bestEnd = lastTrue
                    }
                    curStart = -1
                    lastTrue = -1
                    gap = 0
                }
            }
        }
        if (curStart != -1 && lastTrue >= curStart) {
            val len = lastTrue - curStart + 1
            if (len > bestLen) {
                bestLen = len
                bestStart = curStart
                bestEnd = lastTrue
            }
        }
        return if (bestStart >= 0 && bestLen >= 10) bestStart to bestEnd else null
    }

    private fun hasVisualVariance(pixels: IntArray, width: Int, rect: PixelRect): Boolean {
        val xStep = max(1, rect.width / 12)
        val yStep = max(1, rect.height / 16)
        var sumLuma = 0L
        var sumSqLuma = 0L
        var count = 0
        var y = rect.top + 2
        while (y < rect.bottom - 2) {
            val rowOffset = y * width
            var x = rect.left + 2
            while (x < rect.right - 2) {
                val c = pixels[rowOffset + x]
                val luma = (Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100
                sumLuma += luma
                sumSqLuma += luma.toLong() * luma.toLong()
                count++
                x += xStep
            }
            y += yStep
        }
        if (count < 16) return false
        val mean = sumLuma.toDouble() / count
        val variance = (sumSqLuma.toDouble() / count) - (mean * mean)
        return variance >= 60.0
    }

    private fun isStatusBarNoise(line: OcrLineBox, fullHeight: Int): Boolean {
        return line.centerY < (fullHeight * 0.042f).roundToInt()
    }
}
