package com.lockitall.app.data

import android.graphics.Bitmap

/**
 * Quick photo check on the phone, before any AI call.
 * Flags a very dark or very blurry photo so the user can retake it first.
 */
object PhotoQuality {

    const val DARK_AVERAGE = 40.0
    const val SHARP_EDGE = 5.0

    data class Result(val tooDark: Boolean, val tooBlurry: Boolean) {
        val ok: Boolean get() = !tooDark && !tooBlurry
        val retakeHint: String
            get() = when {
                tooDark -> "Photo is too dark. Take a new photo in better light."
                tooBlurry -> "Photo looks blurry. Hold the phone steady and try again."
                else -> ""
            }
    }

    /**
     * [luma] holds 0..255 brightness values, row by row, with [width] * [height] entries.
     * Dark: average brightness under [DARK_AVERAGE].
     * Blurry: average difference between neighbour pixels under [SHARP_EDGE].
     */
    fun assess(luma: IntArray, width: Int, height: Int): Result {
        if (width < 2 || height < 2 || luma.size < width * height) return Result(false, false)
        var sum = 0L
        for (i in 0 until width * height) sum += luma[i].coerceIn(0, 255)
        val average = sum.toDouble() / (width * height)

        var edge = 0L
        var count = 0
        for (y in 0 until height) {
            for (x in 0 until width - 1) {
                edge += kotlin.math.abs(luma[y * width + x] - luma[y * width + x + 1])
                count++
            }
        }
        for (y in 0 until height - 1) {
            for (x in 0 until width) {
                edge += kotlin.math.abs(luma[y * width + x] - luma[(y + 1) * width + x])
                count++
            }
        }
        val sharpness = if (count == 0) 0.0 else edge.toDouble() / count
        return Result(tooDark = average < DARK_AVERAGE, tooBlurry = sharpness < SHARP_EDGE)
    }

    /** Reads the bitmap (scaled down to at most [maxSide]) and runs [assess]. */
    fun fromBitmap(bitmap: Bitmap, maxSide: Int = 96): Result {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return Result(false, false)
        val scale = maxSide.toFloat() / maxOf(w, h)
        val sw = if (scale < 1f) (w * scale).toInt().coerceAtLeast(2) else w
        val sh = if (scale < 1f) (h * scale).toInt().coerceAtLeast(2) else h
        val small = if (sw == w && sh == h) bitmap else Bitmap.createScaledBitmap(bitmap, sw, sh, true)
        val pixels = IntArray(sw * sh)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        val luma = IntArray(pixels.size) { i ->
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            (r * 299 + g * 587 + b * 114) / 1000
        }
        return assess(luma, sw, sh)
    }
}
