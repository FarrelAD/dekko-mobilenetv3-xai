package com.farrelad.dekko.ui.state

import android.graphics.Bitmap
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ml.CamRenderer
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import com.farrelad.dekko.ml.InferenceResult
import com.farrelad.dekko.ml.ModelRepository
import com.farrelad.dekko.ml.ModelStore
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {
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
    fun `onboarding state reflects environment preference`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>(relaxed = true)
            val repo = ModelRepository(store, testDispatcher)
            val env = createEnvironment(onboardingDone = false)

            val vm = ScanViewModel(engine, repo, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.showOnboarding)
            vm.completeOnboarding()
            assertFalse(vm.uiState.value.showOnboarding)
        }

    @Test
    fun `analyzeSample redirects to LAB tab when no model is installed`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>(relaxed = true)
            val repo = ModelRepository(store, testDispatcher)
            val env = createEnvironment()

            val vm = ScanViewModel(engine, repo, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            vm.analyzeSample(0, DermaModel.MOBILENET_V3_SMALL, emptySet())

            val state = vm.uiState.value
            assertEquals(DermaTab.LAB, state.activeTab)
            assertEquals(UiText.Resource(R.string.error_model_not_installed), state.errorMessage)
        }

    @Test
    fun `analyzeSample runs engine and stores inference result`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>(relaxed = true)
            val repo = ModelRepository(store, testDispatcher)
            val env = createEnvironment()
            val sampleBmp = mockk<Bitmap>(relaxed = true)
            val expected = sampleInferenceResult(DermaModel.MOBILENET_V3_SMALL)
            every { env.loadSampleBitmap(BUNDLED_SAMPLES[0].assetPath) } returns sampleBmp
            every { engine.analyze(sampleBmp, DermaModel.MOBILENET_V3_SMALL, any()) } returns expected

            val vm = ScanViewModel(engine, repo, env, testDispatcher, testDispatcher)
            advanceUntilIdle()

            vm.analyzeSample(0, DermaModel.MOBILENET_V3_SMALL, setOf(DermaModel.MOBILENET_V3_SMALL))
            advanceUntilIdle()

            val state = vm.uiState.value
            assertFalse(state.isAnalyzing)
            assertEquals(expected, state.result)
            assertEquals(DermaTab.ANALYSIS, state.activeTab)
            assertNull(state.errorMessage)
        }
}
