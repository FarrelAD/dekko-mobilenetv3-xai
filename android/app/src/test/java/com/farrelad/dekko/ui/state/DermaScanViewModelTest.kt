package com.farrelad.dekko.ui.state

import android.graphics.Bitmap
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.CamRenderer
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import com.farrelad.dekko.ml.InferenceResult
import com.farrelad.dekko.ml.ModelIntegrityException
import com.farrelad.dekko.ml.ModelStore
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DermaScanViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createEnvironment(onboardingDone: Boolean = true): DermaEnvironment =
        mockk {
            every { isOnboardingDone() } returns onboardingDone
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

    private fun sampleInferenceResult(model: DermaModel): InferenceResult {
        val dummyBmp = mockk<Bitmap>(relaxed = true)
        return InferenceResult(
            model = model,
            logit = 1.2f,
            pMalignant = 0.77f,
            predictedLabel = "Malignant",
            cam7x7 = FloatArray(CamRenderer.CAM_SIZE * CamRenderer.CAM_SIZE),
            roiBitmap = dummyBmp,
            camOverlayBitmap = dummyBmp,
            modelLoadMs = 10.0,
            preprocessMs = 2.0,
            inferenceMs = 5.0,
            camRenderMs = 3.0,
            totalMs = 20.0,
        )
    }

    @Test
    fun `init loads installed models and selects first installed when default is missing`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>()
            val env = createEnvironment(onboardingDone = false)
            every { store.installedModels() } returns setOf(DermaModel.MOBILENET_V3_LARGE)

            val vm = DermaScanViewModel(engine, store, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            val state = vm.uiState.value
            assertTrue(state.showOnboarding)
            assertEquals(setOf(DermaModel.MOBILENET_V3_LARGE), state.installedModels)
            assertEquals(DermaModel.MOBILENET_V3_LARGE, state.selectedModel)
            verify { env.schedulePendingUploads() }
        }

    @Test
    fun `downloadModel updates installedModels on success`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>()
            val env = createEnvironment()
            every { store.installedModels() } returnsMany
                listOf(
                    emptySet(),
                    setOf(DermaModel.MOBILENET_V3_SMALL),
                )
            every { store.download(DermaModel.MOBILENET_V3_SMALL, any()) } answers {
                secondArg<(Float) -> Unit>().invoke(0.5f)
            }

            val vm = DermaScanViewModel(engine, store, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            vm.downloadModel(DermaModel.MOBILENET_V3_SMALL)
            advanceUntilIdle()

            val state = vm.uiState.value
            assertTrue(DermaModel.MOBILENET_V3_SMALL in state.installedModels)
            assertTrue(state.downloadProgress.isEmpty())
            assertNull(state.errorMessage)
            verify { engine.release(DermaModel.MOBILENET_V3_SMALL) }
        }

    @Test
    fun `downloadModel maps ModelIntegrityException to integrity error`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>()
            val env = createEnvironment()
            every { store.installedModels() } returns emptySet()
            every { store.download(DermaModel.MOBILENET_V3_SMALL, any()) } throws ModelIntegrityException("bad sha")

            val vm = DermaScanViewModel(engine, store, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            vm.downloadModel(DermaModel.MOBILENET_V3_SMALL)
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(UiText.Resource(R.string.error_model_integrity), state.errorMessage)
            assertTrue(state.downloadProgress.isEmpty())
        }

    @Test
    fun `analyzeSample redirects to LAB tab when no model is installed`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>()
            val env = createEnvironment()
            every { store.installedModels() } returns emptySet()

            val vm = DermaScanViewModel(engine, store, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            vm.analyzeSample(0)

            val state = vm.uiState.value
            assertEquals(DermaTab.LAB, state.activeTab)
            assertEquals(UiText.Resource(R.string.error_model_not_installed), state.errorMessage)
        }

    @Test
    fun `analyzeSample runs engine and stores inference result`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>()
            val env = createEnvironment()
            val sampleBmp = mockk<Bitmap>(relaxed = true)
            val expected = sampleInferenceResult(DermaModel.MOBILENET_V3_SMALL)
            every { store.installedModels() } returns setOf(DermaModel.MOBILENET_V3_SMALL)
            every { env.loadSampleBitmap(BUNDLED_SAMPLES[0].assetPath) } returns sampleBmp
            every { engine.analyze(sampleBmp, DermaModel.MOBILENET_V3_SMALL, any()) } returns expected

            val vm = DermaScanViewModel(engine, store, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            vm.analyzeSample(0)
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isAnalyzing)
            assertEquals(expected, state.result)
            assertEquals(DermaTab.ANALYSIS, state.activeTab)
            assertNull(state.errorMessage)
        }

    @Test
    fun `runBenchmark stores summary and enqueues upload when enabled`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>()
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
            every { store.installedModels() } returns setOf(DermaModel.MOBILENET_V3_SMALL)
            every { env.loadSampleBitmap(BUNDLED_SAMPLES[0].assetPath) } returns sampleBmp
            every { engine.runBenchmark(sampleBmp, DermaModel.MOBILENET_V3_SMALL, runs = 20) } returns summary
            every { env.isBenchmarkUploadEnabled() } returns true
            every { env.enqueueBenchmarkUpload(summary) } returns true

            val vm = DermaScanViewModel(engine, store, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            vm.runBenchmark(runs = 20)
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isBenchmarking)
            assertNotNull(state.benchmark)
            assertEquals(summary, state.benchmark)
            assertNull(state.errorMessage)
            verify { env.enqueueBenchmarkUpload(summary) }
        }
}
