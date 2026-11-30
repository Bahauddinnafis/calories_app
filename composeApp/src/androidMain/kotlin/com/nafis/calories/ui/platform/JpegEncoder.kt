package com.nafis.calories.ui.platform

import android.graphics.Bitmap
import co.touchlab.kermit.Logger
import java.io.ByteArrayOutputStream

internal object JpegEncoder {

    private val log = Logger.withTag("ScanBenchmark")
    private const val MAX_DIMENSION = 1024
    private const val QUALITY = 85

    fun encode(bitmap: Bitmap): ByteArray {
        val start = System.currentTimeMillis()
        val origW = bitmap.width
        val origH = bitmap.height
        val scaled = scaleDown(bitmap)
        val bytes = ByteArrayOutputStream().use { output ->
            scaled.compress(Bitmap.CompressFormat.JPEG, QUALITY, output)
            output.toByteArray()
        }
        val elapsed = System.currentTimeMillis() - start
        log.i {
            "[PHOTO_PREPARATION] Dimension: ${origW}x${origH} -> ${scaled.width}x${scaled.height} px | JPEG Quality: $QUALITY% | Size: ${bytes.size / 1024} KB (${bytes.size} bytes) | Duration: ${elapsed}ms"
        }
        return bytes
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= MAX_DIMENSION && height <= MAX_DIMENSION) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val (targetWidth, targetHeight) = if (width > height) {
            MAX_DIMENSION to (MAX_DIMENSION / ratio).toInt()
        } else {
            (MAX_DIMENSION * ratio).toInt() to MAX_DIMENSION
        }
        return Bitmap.createScaledBitmap(bitmap, targetWidth.coerceAtLeast(1), targetHeight.coerceAtLeast(1), true)
    }
}