package com.farrelad.dekko.ui.state

import android.graphics.Bitmap
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResearchLabViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createEnvironment(): DermaEnvironment =
        mockk {
            every { isOnboardingDone() } returns true
            every { markOnboardingDone() } just runs
            every { loadSampleBitmap(any()) } returns null
            every { schedulePendingUploads() } just runs
            every { isBenchmarkUploadEnabled() } returns false
            every { enqueueBenchmarkUpload(any()) } returns false
            every { trace<Any?>(any(), any()) } answers {
                @Suppress("UNCHECKED_CAST")
                (secondArg<() -> Any?>()).invoke()
            }
        }

    @Test
    fun `runBenchmark stores summary and enqueues upload when enabled`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val env = createEnvironment()
            val sampleBmp = mockk<Bitmap>(relaxed = true)
            val summary =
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
                )
            every { env.loadSampleBitmap(BUNDLED_SAMPLES[0].assetPath) } returns sampleBmp
            every { engine.runBenchmark(sampleBmp, DermaModel.MOBILENET_V3_SMALL, runs = 20) } returns summary
            every { env.isBenchmarkUploadEnabled() } returns true
            every { env.enqueueBenchmarkUpload(summary) } returns true

            val vm = ResearchLabViewModel(engine, env, testDispatcher, testDispatcher)
            advanceUntilIdle()
            verify { env.schedulePendingUploads() }

            vm.runBenchmark(
                model = DermaModel.MOBILENET_V3_SMALL,
                installedModels = setOf(DermaModel.MOBILENET_V3_SMALL),
                isAnalyzing = false,
                runs = 20,
            )
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isBenchmarking)
            assertNotNull(state.benchmark)
            assertEquals(summary, state.benchmark)
            assertNull(state.errorMessage)
            verify { env.enqueueBenchmarkUpload(summary) }
        }
}
