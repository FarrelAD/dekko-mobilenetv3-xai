package com.farrelad.dekko.ui.export

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.DermaModel
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class BenchmarkExporterTest {
    private val sampleSummary =
        BenchmarkSummary(
            model = DermaModel.MOBILENET_V3_SMALL,
            runs = 20,
            meanMs = 4.2,
            medianMs = 4.1,
            minMs = 3.8,
            p95Ms = 5.0,
            fps = 238.0,
            deviceName = "Pixel 8",
            androidVersion = "Android 15",
            abi = "arm64-v8a",
            cpuCores = 8,
            socModel = "Tensor G3",
            totalRamMb = 8192L,
            isEmulator = false,
        )

    @Test
    fun `exportJson writes valid JSON to destination uri`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val outFile = File(context.cacheDir, "test_benchmark.json")
        outFile.delete()

        val result = BenchmarkExporter.exportJson(context, Uri.fromFile(outFile), sampleSummary)
        assertTrue(result.isSuccess)
        val written = outFile.readText(Charsets.UTF_8)
        assertTrue(written.contains("mobilenet_v3_small"))
        assertTrue(written.contains("Tensor G3"))
    }

    @Test
    fun `exportPng writes non-empty PNG card to destination uri`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val outFile = File(context.cacheDir, "test_benchmark.png")
        outFile.delete()

        val result = BenchmarkExporter.exportPng(context, Uri.fromFile(outFile), sampleSummary)
        assertTrue(result.isSuccess)
        assertTrue(outFile.isFile && outFile.length() > 0L)
    }
}
