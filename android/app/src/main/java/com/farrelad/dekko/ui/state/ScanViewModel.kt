package com.farrelad.dekko.ui.state

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import com.farrelad.dekko.ml.InferenceResult
import com.farrelad.dekko.ml.ModelNotInstalledException
import com.farrelad.dekko.ml.ModelRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ScanUiState(
    val activeTab: DermaTab = DermaTab.HOME,
    val showOnboarding: Boolean = true,
    val selectedSampleIdx: Int = -1,
    val sourceTitle: UiText? = null,
    val sourceGroundTruth: String? = null,
    val currentBitmap: Bitmap? = null,
    val sampleThumbnails: List<Bitmap?> = List(BUNDLED_SAMPLES.size) { null },
    val camViewMode: CamViewMode = CamViewMode.OVERLAY,
    val overlayAlpha: Float = 0.45f,
    val result: InferenceResult? = null,
    val isAnalyzing: Boolean = false,
    val errorMessage: UiText? = null,
)

class ScanViewModel(
    private val engine: DermaScanEngine,
    private val modelRepository: ModelRepository,
    private val environment: DermaEnvironment,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val inferenceDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private var analysisGeneration = 0

    private val _uiState =
        MutableStateFlow(
            ScanUiState(
                showOnboarding = !environment.isOnboardingDone(),
            ),
        )
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    init {
        loadSampleThumbnails()
    }

    private fun loadSampleThumbnails() {
        viewModelScope.launch {
            val thumbs =
                withContext(ioDispatcher) {
                    BUNDLED_SAMPLES.map { sample ->
                        environment.loadSampleBitmap(sample.assetPath)
                    }
                }
            _uiState.update { it.copy(sampleThumbnails = thumbs) }
        }
    }

    fun completeOnboarding() {
        environment.markOnboardingDone()
        _uiState.update { it.copy(showOnboarding = false) }
    }

    fun openOnboarding() {
        _uiState.update { it.copy(showOnboarding = true) }
    }

    fun selectTab(tab: DermaTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setCamViewMode(mode: CamViewMode) {
        _uiState.update { it.copy(camViewMode = mode) }
    }

    fun setOverlayAlpha(alpha: Float) {
        _uiState.update { it.copy(overlayAlpha = alpha.coerceIn(0f, 0.9f)) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun requireInstalledModel(
        model: DermaModel,
        installedModels: Set<DermaModel>,
    ): Boolean {
        if (model in installedModels) return true
        _uiState.update {
            it.copy(
                errorMessage = UiText.Resource(R.string.error_model_not_installed),
                activeTab = DermaTab.LAB,
            )
        }
        return false
    }

    fun analyzeSample(
        index: Int,
        model: DermaModel,
        installedModels: Set<DermaModel>,
    ) {
        val sample = BUNDLED_SAMPLES.getOrNull(index) ?: return
        if (!requireInstalledModel(model, installedModels)) return
        val generation = ++analysisGeneration
        val cachedBmp = _uiState.value.sampleThumbnails.getOrNull(index)
        _uiState.update {
            it.copy(
                result = null,
                currentBitmap = null,
                sourceTitle = null,
                sourceGroundTruth = null,
                errorMessage = null,
                isAnalyzing = true,
                activeTab = DermaTab.ANALYSIS,
            )
        }
        viewModelScope.launch {
            val bmp = cachedBmp ?: withContext(ioDispatcher) { environment.loadSampleBitmap(sample.assetPath) }
            if (generation != analysisGeneration) return@launch
            if (bmp == null) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = UiText.Resource(R.string.error_load_sample),
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    selectedSampleIdx = index,
                    sourceTitle = UiText.Resource(R.string.source_sample_format, listOf(UiText.Resource(sample.nameRes))),
                    sourceGroundTruth = sample.label,
                    currentBitmap = bmp,
                    activeTab = DermaTab.ANALYSIS,
                )
            }
            runAnalysis(bmp, model, switchToAnalysis = true)
        }
    }

    fun analyzeUri(
        uri: Uri,
        sourceTitle: UiText,
        model: DermaModel,
        installedModels: Set<DermaModel>,
    ) {
        if (!requireInstalledModel(model, installedModels)) return
        val generation = ++analysisGeneration
        _uiState.update {
            it.copy(
                result = null,
                currentBitmap = null,
                sourceTitle = null,
                sourceGroundTruth = null,
                errorMessage = null,
                isAnalyzing = true,
                activeTab = DermaTab.ANALYSIS,
            )
        }
        viewModelScope.launch {
            val bmp = withContext(ioDispatcher) { environment.decodeUriBitmap(uri) }
            if (generation != analysisGeneration) return@launch
            if (bmp == null) {
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = UiText.Resource(R.string.error_decode_image),
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    selectedSampleIdx = -1,
                    sourceTitle = sourceTitle,
                    sourceGroundTruth = null,
                    currentBitmap = bmp,
                    activeTab = DermaTab.ANALYSIS,
                )
            }
            runAnalysis(bmp, model, switchToAnalysis = true)
        }
    }

    fun reAnalyzeCurrent(model: DermaModel) {
        _uiState.value.currentBitmap?.let { bmp ->
            runAnalysis(bmp, model, switchToAnalysis = false)
        }
    }

    private fun runAnalysis(
        bitmap: Bitmap,
        model: DermaModel,
        switchToAnalysis: Boolean,
    ) {
        val generation = ++analysisGeneration
        _uiState.update {
            it.copy(
                isAnalyzing = true,
                result = null,
                errorMessage = null,
                activeTab = if (switchToAnalysis) DermaTab.ANALYSIS else it.activeTab,
            )
        }
        viewModelScope.launch {
            try {
                val alpha = _uiState.value.overlayAlpha
                val res =
                    withContext(inferenceDispatcher) {
                        environment.trace("on_device_analysis") {
                            engine.analyze(bitmap, model, alpha)
                        }
                    }
                if (generation == analysisGeneration) {
                    _uiState.update { it.copy(result = res, isAnalyzing = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: ModelNotInstalledException) {
                modelRepository.refreshInstalled()
                if (generation == analysisGeneration) {
                    _uiState.update {
                        it.copy(isAnalyzing = false, errorMessage = UiText.Resource(R.string.error_model_not_installed))
                    }
                }
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                if (generation == analysisGeneration) {
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            errorMessage = e.message?.let(UiText::Dynamic) ?: UiText.Resource(R.string.error_analysis_failed),
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun factory(
            engine: DermaScanEngine,
            modelRepository: ModelRepository,
            environment: DermaEnvironment,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
            inferenceDispatcher: CoroutineDispatcher = Dispatchers.Default,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ScanViewModel(
                        engine = engine,
                        modelRepository = modelRepository,
                        environment = environment,
                        ioDispatcher = ioDispatcher,
                        inferenceDispatcher = inferenceDispatcher,
                    ) as T
            }
    }
}
