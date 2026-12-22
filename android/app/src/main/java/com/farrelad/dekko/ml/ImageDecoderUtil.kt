package com.farrelad.dekko.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build

/**
 * Safely decodes user-selected or captured [Uri] images into software ARGB_8888 [Bitmap]s,
 * downsampling high-resolution photos so neither decoding nor Compose rendering risks OOM.
 */
object ImageDecoderUtil {
    private const val DEFAULT_MAX_DIMENSION = 1024

    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    fun decodeUriBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = DEFAULT_MAX_DIMENSION,
    ): Bitmap? =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val maxEdge = maxOf(info.size.width, info.size.height)
                    if (maxEdge > maxDimension) {
                        val scale = maxDimension.toFloat() / maxEdge.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sampleSize = 1
                var maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxEdge / 2 >= maxDimension) {
                    sampleSize *= 2
                    maxEdge /= 2
                }
                val opts =
                    BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        } catch (_: Exception) {
            null
        }
}
