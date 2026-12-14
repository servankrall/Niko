package com.niko.ai.intelligence.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.niko.ai.domain.vision.VisionImage
import java.io.ByteArrayOutputStream

/**
 * Decodes a picked/captured image into a downscaled JPEG [VisionImage]. Downscaling keeps the
 * base64 payload small for the online call and OCR fast, without needing extra permissions
 * (the system photo picker and camera preview return content the app may already read).
 */
object VisionImageLoader {

    private const val MAX_DIM = 1024
    private const val JPEG_QUALITY = 85

    fun fromUri(context: Context, uri: Uri, maxDim: Int = MAX_DIM, quality: Int = JPEG_QUALITY): VisionImage? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null
        return fromBitmap(decoded, maxDim, quality)
    }

    fun fromBitmap(bitmap: Bitmap, maxDim: Int = MAX_DIM, quality: Int = JPEG_QUALITY): VisionImage {
        val scaled = scaleDown(bitmap, maxDim)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return VisionImage(out.toByteArray(), "image/jpeg")
    }

    private fun sampleSize(w: Int, h: Int, maxDim: Int): Int {
        var sample = 1
        var halfW = w / 2
        var halfH = h / 2
        while (halfW >= maxDim && halfH >= maxDim) {
            sample *= 2
            halfW /= 2
            halfH /= 2
        }
        return sample
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}
