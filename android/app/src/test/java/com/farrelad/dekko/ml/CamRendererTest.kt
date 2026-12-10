package com.farrelad.dekko.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CamRendererTest {
    @Test
    fun sigmoid_midpointAndBounds() {
        assertEquals(0.5f, CamRenderer.sigmoid(0f), 1e-5f)
        assertTrue(CamRenderer.sigmoid(5f) > 0.99f)
        assertTrue(CamRenderer.sigmoid(-5f) < 0.01f)
    }

    @Test
    fun argbPixelsToNchw_matchesImagenetNormalization() {
        val size = CamRenderer.INPUT_SIZE
        val pixels = IntArray(size * size) { 0xFFFFFFFF.toInt() } // Pure white (1.0, 1.0, 1.0)
        val nchw = CamRenderer.argbPixelsToNchw(pixels, size, size)

        assertEquals(3 * size * size, nchw.size)
        val expectedR = (1.0f - CamRenderer.IMAGENET_MEAN[0]) / CamRenderer.IMAGENET_STD[0]
        val expectedG = (1.0f - CamRenderer.IMAGENET_MEAN[1]) / CamRenderer.IMAGENET_STD[1]
        val expectedB = (1.0f - CamRenderer.IMAGENET_MEAN[2]) / CamRenderer.IMAGENET_STD[2]

        assertEquals(expectedR, nchw[0], 1e-4f)
        assertEquals(expectedG, nchw[size * size], 1e-4f)
        assertEquals(expectedB, nchw[2 * size * size], 1e-4f)
    }

    @Test
    fun renderCamOverlayPixels_producesValidArgbPixels() {
        val size = CamRenderer.INPUT_SIZE
        val base = IntArray(size * size) { 0xFF808080.toInt() }
        val cam =
            FloatArray(CamRenderer.CAM_SIZE * CamRenderer.CAM_SIZE) { idx ->
                if (idx == 24) 10.0f else 0.0f // Center peak
            }

        val out = CamRenderer.renderCamOverlayPixels(base, cam, size, size, alpha = 0.5f)
        assertEquals(size * size, out.size)
        // All pixels should remain opaque (alpha = 0xFF)
        assertEquals(0xFF, (out[0] ushr 24) and 0xFF)
        assertEquals(0xFF, (out[out.size / 2] ushr 24) and 0xFF)
    }
}
