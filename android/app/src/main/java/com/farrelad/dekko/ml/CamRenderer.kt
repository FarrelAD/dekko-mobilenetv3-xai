package com.farrelad.dekko.ml

import android.graphics.Bitmap
import java.nio.FloatBuffer
import kotlin.math.exp
import kotlin.math.min

/**
 * Pure preprocessing and Grad-CAM postprocessing utilities matching `exports/android/model_manifest.json`.
 */
object CamRenderer {
    const val INPUT_SIZE = 224
    const val CAM_SIZE = 7
    const val CHANNELS = 3
    private const val INV_255 = 1.0f / 255.0f

    val IMAGENET_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    val IMAGENET_STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    fun sigmoid(logit: Float): Float {
        return (1.0 / (1.0 + exp(-logit.toDouble()))).toFloat()
    }

    /**
     * Converts ARGB_8888 pixels (224x224) into NCHW float32 array [1, 3, 224, 224]
     * with ImageNet normalization.
     */
    fun argbPixelsToNchw(
        pixels: IntArray,
        width: Int = INPUT_SIZE,
        height: Int = INPUT_SIZE,
    ): FloatArray {
        val planeSize = width * height
        require(pixels.size == planeSize) {
            "Expected $planeSize pixels, got ${pixels.size}"
        }
        val output = FloatArray(CHANNELS * planeSize)
        val meanR = IMAGENET_MEAN[0]
        val meanG = IMAGENET_MEAN[1]
        val meanB = IMAGENET_MEAN[2]
        val stdR = IMAGENET_STD[0]
        val stdG = IMAGENET_STD[1]
        val stdB = IMAGENET_STD[2]

        for (i in 0 until planeSize) {
            val argb = pixels[i]
            val r = ((argb ushr 16) and 0xFF) * INV_255
            val g = ((argb ushr 8) and 0xFF) * INV_255
            val b = (argb and 0xFF) * INV_255

            output[i] = (r - meanR) / stdR
            output[planeSize + i] = (g - meanG) / stdG
            output[2 * planeSize + i] = (b - meanB) / stdB
        }
        return output
    }

    /**
     * Writes ImageNet-normalized NCHW float32 values directly into a pre-allocated [target] buffer
     * to avoid per-inference heap array allocations.
     */
    fun fillNchwBuffer(
        pixels: IntArray,
        target: FloatBuffer,
        width: Int = INPUT_SIZE,
        height: Int = INPUT_SIZE,
    ) {
        val planeSize = width * height
        require(pixels.size == planeSize) {
            "Expected $planeSize pixels, got ${pixels.size}"
        }
        require(target.capacity() >= CHANNELS * planeSize) {
            "Target buffer capacity ${target.capacity()} is smaller than ${CHANNELS * planeSize}"
        }
        val meanR = IMAGENET_MEAN[0]
        val meanG = IMAGENET_MEAN[1]
        val meanB = IMAGENET_MEAN[2]
        val stdR = IMAGENET_STD[0]
        val stdG = IMAGENET_STD[1]
        val stdB = IMAGENET_STD[2]

        target.clear()
        for (i in 0 until planeSize) {
            val argb = pixels[i]
            val r = ((argb ushr 16) and 0xFF) * INV_255
            target.put(i, (r - meanR) / stdR)
            val g = ((argb ushr 8) and 0xFF) * INV_255
            target.put(planeSize + i, (g - meanG) / stdG)
            val b = (argb and 0xFF) * INV_255
            target.put(2 * planeSize + i, (b - meanB) / stdB)
        }
        target.position(0)
        target.limit(CHANNELS * planeSize)
    }

    /**
     * Normalizes a 7x7 CAM map by its maximum, bilinearly upsamples to 224x224,
     * applies a JET colormap, and alpha-blends onto the base ARGB_8888 pixels.
     */
    fun renderCamOverlayPixels(
        basePixels: IntArray,
        cam7x7: FloatArray,
        width: Int = INPUT_SIZE,
        height: Int = INPUT_SIZE,
        alpha: Float = 0.45f,
    ): IntArray {
        require(basePixels.size == width * height) {
            "Expected ${width * height} base pixels"
        }
        require(cam7x7.size == CAM_SIZE * CAM_SIZE) {
            "Expected ${CAM_SIZE * CAM_SIZE} CAM values, got ${cam7x7.size}"
        }

        var maxVal = 0f
        for (v in cam7x7) {
            if (v > maxVal) maxVal = v
        }
        val normCam = FloatArray(cam7x7.size)
        if (maxVal > 1e-8f) {
            for (i in cam7x7.indices) {
                normCam[i] = (cam7x7[i] / maxVal).coerceIn(0f, 1f)
            }
        }

        val outPixels = IntArray(basePixels.size)
        val clampedAlpha = alpha.coerceIn(0f, 1f)
        val invAlpha = 1f - clampedAlpha

        for (y in 0 until height) {
            // Align centers for bilinear interpolation from 7x7 -> 224x224
            val srcY = (y + 0.5f) * CAM_SIZE / height - 0.5f
            val y0 = srcY.toInt().coerceIn(0, CAM_SIZE - 1)
            val y1 = min(y0 + 1, CAM_SIZE - 1)
            val wy = (srcY - y0).coerceIn(0f, 1f)

            for (x in 0 until width) {
                val srcX = (x + 0.5f) * CAM_SIZE / width - 0.5f
                val x0 = srcX.toInt().coerceIn(0, CAM_SIZE - 1)
                val x1 = min(x0 + 1, CAM_SIZE - 1)
                val wx = (srcX - x0).coerceIn(0f, 1f)

                val v00 = normCam[y0 * CAM_SIZE + x0]
                val v10 = normCam[y0 * CAM_SIZE + x1]
                val v01 = normCam[y1 * CAM_SIZE + x0]
                val v11 = normCam[y1 * CAM_SIZE + x1]

                val top = v00 + (v10 - v00) * wx
                val bottom = v01 + (v11 - v01) * wx
                val heat = (top + (bottom - top) * wy).coerceIn(0f, 1f)

                val (hr, hg, hb) = jetColor(heat)
                val idx = y * width + x
                val base = basePixels[idx]
                val br = (base shr 16) and 0xFF
                val bg = (base shr 8) and 0xFF
                val bb = base and 0xFF

                val r = (br * invAlpha + hr * clampedAlpha).toInt().coerceIn(0, 255)
                val g = (bg * invAlpha + hg * clampedAlpha).toInt().coerceIn(0, 255)
                val b = (bb * invAlpha + hb * clampedAlpha).toInt().coerceIn(0, 255)

                outPixels[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return outPixels
    }

    fun jetColor(v: Float): Triple<Int, Int, Int> {
        val x = v.coerceIn(0f, 1f)
        val r = (1.5f - kotlin.math.abs(4f * x - 3f)).coerceIn(0f, 1f)
        val g = (1.5f - kotlin.math.abs(4f * x - 2f)).coerceIn(0f, 1f)
        val b = (1.5f - kotlin.math.abs(4f * x - 1f)).coerceIn(0f, 1f)
        return Triple((r * 255f).toInt(), (g * 255f).toInt(), (b * 255f).toInt())
    }

    /**
     * Center-crops [source] to a square, scales to 224x224, and returns a software ARGB_8888 [Bitmap]
     * without recycling the caller's [source].
     */
    fun resizeTo224(source: Bitmap): Bitmap {
        val softBitmap =
            if (source.config == Bitmap.Config.ARGB_8888) {
                source
            } else {
                source.copy(Bitmap.Config.ARGB_8888, false)
            }
        val size = min(softBitmap.width, softBitmap.height)
        val xOffset = (softBitmap.width - size) / 2
        val yOffset = (softBitmap.height - size) / 2
        val cropped =
            if (softBitmap.width == size && softBitmap.height == size) {
                softBitmap
            } else {
                Bitmap.createBitmap(softBitmap, xOffset, yOffset, size, size)
            }
        val scaled =
            if (cropped.width == INPUT_SIZE && cropped.height == INPUT_SIZE) {
                if (cropped === source) cropped.copy(Bitmap.Config.ARGB_8888, false) else cropped
            } else {
                Bitmap.createScaledBitmap(cropped, INPUT_SIZE, INPUT_SIZE, true)
            }

        if (cropped !== softBitmap && cropped !== scaled) cropped.recycle()
        if (softBitmap !== source && softBitmap !== scaled) softBitmap.recycle()
        return scaled
    }

    fun createOverlayBitmap(
        resized224: Bitmap,
        cam7x7: FloatArray,
        alpha: Float = 0.45f,
    ): Bitmap {
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        resized224.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        val blended = renderCamOverlayPixels(pixels, cam7x7, INPUT_SIZE, INPUT_SIZE, alpha)
        return Bitmap.createBitmap(blended, INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
    }
}
