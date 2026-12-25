package com.farrelad.dekko.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ResearchLabUiState(
    val benchmark: BenchmarkSummary? = null,
    val isBenchmarking: Boolean = false,
    val errorMessage: UiText? = null,
)

class ResearchLabViewModel(
    private val engine: DermaScanEngine,
    private val environment: DermaEnvironment,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val inferenceDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ResearchLabUiState())
    val uiState: StateFlow<ResearchLabUiState> = _uiState.asStateFlow()

    init {
        environment.schedulePendingUploads()
    }

    fun clearBenchmark() {
        _uiState.update { it.copy(benchmark = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun runBenchmark(
        model: DermaModel,
        installedModels: Set<DermaModel>,
        isAnalyzing: Boolean,
        runs: Int = 20,
        onModelMissing: () -> Unit = {},
    ) {
        if (_uiState.value.isBenchmarking || isAnalyzing) return
        if (model !in installedModels) {
            _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_not_installed)) }
            onModelMissing()
            return
        }
        viewModelScope.launch {
            // A fixed bundled input makes runs comparable across devices and avoids using patient images.
            val bmp =
                withContext(ioDispatcher) {
                    environment.loadSampleBitmap(BUNDLED_SAMPLES[0].assetPath)
                }

            if (bmp == null) {
                _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_benchmark_no_image)) }
                return@launch
            }

            _uiState.update { it.copy(isBenchmarking = true, errorMessage = null) }
            try {
                val summary =
                    withContext(inferenceDispatcher) {
                        engine.runBenchmark(bmp, model, runs = runs)
                    }
                val queueFailed =
                    environment.isBenchmarkUploadEnabled() &&
                        !withContext(ioDispatcher) { environment.enqueueBenchmarkUpload(summary) }
                _uiState.update {
                    it.copy(
                        benchmark = summary,
                        isBenchmarking = false,
                        errorMessage =
                            if (queueFailed) {
                                UiText.Resource(R.string.error_benchmark_queue_failed)
                            } else {
                                null
                            },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                _uiState.update {
                    it.copy(
                        isBenchmarking = false,
                        errorMessage = e.message?.let(UiText::Dynamic) ?: UiText.Resource(R.string.error_benchmark_failed),
                    )
                }
            }
        }
    }

    companion object {
        fun factory(
            engine: DermaScanEngine,
            environment: DermaEnvironment,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
            inferenceDispatcher: CoroutineDispatcher = Dispatchers.Default,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ResearchLabViewModel(
                        engine = engine,
                        environment = environment,
                        ioDispatcher = ioDispatcher,
                        inferenceDispatcher = inferenceDispatcher,
                    ) as T
            }
    }
}
