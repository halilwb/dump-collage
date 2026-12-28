package com.dumpcollage.app

import android.graphics.Bitmap
import kotlin.math.roundToInt

/** Blur radius in source-bitmap pixels so the result matches [percent] at canvas size. */
internal fun blurRadius(percent: Int, canvasWidth: Int, canvasHeight: Int, bitmapWidth: Int, bitmapHeight: Int): Int {
    if (percent <= 0) return 0
    val canvasRadius = percent / 100f * minOf(canvasWidth, canvasHeight) * .05f
    val coverScale = maxOf(canvasWidth.toFloat() / bitmapWidth, canvasHeight.toFloat() / bitmapHeight)
    return (canvasRadius / coverScale).roundToInt().coerceAtLeast(1)
}

/** Downscale before blurring: a blurred background never needs full print resolution. */
internal fun blurredBackground(source: Bitmap, percent: Int, canvasWidth: Int, canvasHeight: Int): Bitmap {
    val scaled = downscaleForBlur(source)
    return blurBitmap(scaled, blurRadius(percent, canvasWidth, canvasHeight, scaled.width, scaled.height))
}

private fun downscaleForBlur(source: Bitmap): Bitmap {
    val maxSide = 900
    val longest = maxOf(source.width, source.height)
    if (longest <= maxSide) return source
    val factor = maxSide.toFloat() / longest
    return Bitmap.createScaledBitmap(source,
        (source.width * factor).roundToInt().coerceAtLeast(1),
        (source.height * factor).roundToInt().coerceAtLeast(1), true)
}

/** Three box-blur passes approximate a Gaussian blur without RenderScript or API 31 filters. */
internal fun blurBitmap(source: Bitmap, radius: Int): Bitmap {
    if (radius <= 0) return source
    val width = source.width
    val height = source.height
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)
    val scratch = IntArray(pixels.size)
    repeat(3) {
        boxBlurHorizontal(pixels, scratch, width, height, radius)
        boxBlurVertical(scratch, pixels, width, height, radius)
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }
}

private fun boxBlurHorizontal(source: IntArray, target: IntArray, width: Int, height: Int, radius: Int) {
    val window = radius * 2 + 1
    for (y in 0 until height) {
        val row = y * width
        var a = 0; var r = 0; var g = 0; var b = 0
        for (i in -radius..radius) {
            val p = source[row + i.coerceIn(0, width - 1)]
            a += p ushr 24 and 0xFF; r += p ushr 16 and 0xFF
            g += p ushr 8 and 0xFF; b += p and 0xFF
        }
        for (x in 0 until width) {
            target[row + x] = (a / window shl 24) or (r / window shl 16) or (g / window shl 8) or (b / window)
            val out = source[row + (x - radius).coerceIn(0, width - 1)]
            val input = source[row + (x + radius + 1).coerceIn(0, width - 1)]
            a += (input ushr 24 and 0xFF) - (out ushr 24 and 0xFF)
            r += (input ushr 16 and 0xFF) - (out ushr 16 and 0xFF)
            g += (input ushr 8 and 0xFF) - (out ushr 8 and 0xFF)
            b += (input and 0xFF) - (out and 0xFF)
        }
    }
}

private fun boxBlurVertical(source: IntArray, target: IntArray, width: Int, height: Int, radius: Int) {
    val window = radius * 2 + 1
    for (x in 0 until width) {
        var a = 0; var r = 0; var g = 0; var b = 0
        for (i in -radius..radius) {
            val p = source[i.coerceIn(0, height - 1) * width + x]
            a += p ushr 24 and 0xFF; r += p ushr 16 and 0xFF
            g += p ushr 8 and 0xFF; b += p and 0xFF
        }
        for (y in 0 until height) {
            target[y * width + x] = (a / window shl 24) or (r / window shl 16) or (g / window shl 8) or (b / window)
            val out = source[(y - radius).coerceIn(0, height - 1) * width + x]
            val input = source[(y + radius + 1).coerceIn(0, height - 1) * width + x]
            a += (input ushr 24 and 0xFF) - (out ushr 24 and 0xFF)
            r += (input ushr 16 and 0xFF) - (out ushr 16 and 0xFF)
            g += (input ushr 8 and 0xFF) - (out ushr 8 and 0xFF)
            b += (input and 0xFF) - (out and 0xFF)
        }
    }
}
