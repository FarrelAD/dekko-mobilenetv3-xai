package com.farrelad.dekko.telemetry

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.DermaModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class BenchmarkUploadTest {
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        context.getSharedPreferences("telemetry", Context.MODE_PRIVATE).edit().clear().commit()
        BenchmarkUpload.queueDir(context).listFiles()?.forEach { it.delete() }
    }

    private fun summary() =
        BenchmarkSummary(
            model = DermaModel.MOBILENET_V3_SMALL, runs = 20, meanMs = 2.0, medianMs = 2.0,
            minMs = 2.0, p95Ms = 2.0, fps = 500.0, deviceName = "test", androidVersion = "test",
            abi = "test", cpuCores = 4, samplesMs = List(20) { 2.0 },
        )

    @Test
    fun `no consent means no record is queued`() {
        assertFalse(BenchmarkUpload.enqueue(context, summary()))
        assertEquals(0, BenchmarkUpload.queueDir(context).listFiles()?.size)
    }

    @Test
    fun `consent queues a uniquely named record with samples`() {
        BenchmarkUpload.setEnabled(context, true)
        assertTrue(BenchmarkUpload.enqueue(context, summary()))
        assertTrue(BenchmarkUpload.enqueue(context, summary()))
        val files = BenchmarkUpload.queueDir(context).listFiles()!!.filter { it.extension == "json" }
        assertEquals(2, files.size)
        assertTrue(files.all { org.json.JSONObject(it.readText()).getJSONArray("samples_ms").length() == 20 })
    }

    @Test
    fun `disabled worker does not touch existing queued record`() {
        val file = java.io.File(BenchmarkUpload.queueDir(context), "12345678-1234-1234-1234-123456789abc.json")
        file.writeText(summary().toJson())
        val worker =
            TestListenableWorkerBuilder<BenchmarkUploadWorker>(context)
                .setInputData(workDataOf("record_id" to file.nameWithoutExtension)).build()
        assertEquals(androidx.work.ListenableWorker.Result.success(), worker.doWork())
        assertTrue(file.exists())
    }

    @Test
    fun `opting out retains queued data and blocks new records`() {
        BenchmarkUpload.setEnabled(context, true)
        assertTrue(BenchmarkUpload.enqueue(context, summary()))
        BenchmarkUpload.setEnabled(context, false)
        assertFalse(BenchmarkUpload.enqueue(context, summary()))
        assertEquals(1, BenchmarkUpload.pendingCount(context))
    }

    @Test
    fun `queue refuses new records when capacity is reached`() {
        BenchmarkUpload.setEnabled(context, true)
        repeat(100) { index ->
            java.io.File(BenchmarkUpload.queueDir(context), "$index.json").writeText("{}")
        }
        assertFalse(BenchmarkUpload.enqueue(context, summary()))
        assertEquals(100, BenchmarkUpload.pendingCount(context))
    }
}
