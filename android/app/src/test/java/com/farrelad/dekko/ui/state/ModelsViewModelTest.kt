package com.farrelad.dekko.ui.state

import app.cash.turbine.test
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import com.farrelad.dekko.ml.ModelIntegrityException
import com.farrelad.dekko.ml.ModelRepository
import com.farrelad.dekko.ml.ModelStore
import io.mockk.every
import io.mockk.mockk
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ModelsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `init loads installed models and selects first installed when default is missing`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>()
            every { store.installedModels() } returns setOf(DermaModel.MOBILENET_V3_LARGE)
            val repo = ModelRepository(store, testDispatcher)

            val vm = ModelsViewModel(repo, engine, testDispatcher)
            advanceUntilIdle()

            vm.uiState.test {
                val state = awaitItem()
                assertEquals(setOf(DermaModel.MOBILENET_V3_LARGE), state.installedModels)
                assertEquals(DermaModel.MOBILENET_V3_LARGE, state.selectedModel)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `downloadModel updates installedModels on success`() =
        runTest(testDispatcher) {
            val engine = mockk<DermaScanEngine>(relaxed = true)
            val store = mockk<ModelStore>()
            every { store.installedModels() } returnsMany
                listOf(
                    emptySet(),
                    setOf(DermaModel.MOBILENET_V3_SMALL),
                )
            every { store.download(DermaModel.MOBILENET_V3_SMALL, any()) } answers {
                secondArg<(Float) -> Unit>().invoke(0.5f)
            }
            val repo = ModelRepository(store, testDispatcher)

            val vm = ModelsViewModel(repo, engine, testDispatcher)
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
            every { store.installedModels() } returns emptySet()
            every { store.download(DermaModel.MOBILENET_V3_SMALL, any()) } throws ModelIntegrityException("bad sha")
            val repo = ModelRepository(store, testDispatcher)

            val vm = ModelsViewModel(repo, engine, testDispatcher)
            advanceUntilIdle()

            vm.downloadModel(DermaModel.MOBILENET_V3_SMALL)
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(UiText.Resource(R.string.error_model_integrity), state.errorMessage)
            assertTrue(state.downloadProgress.isEmpty())
        }
}
