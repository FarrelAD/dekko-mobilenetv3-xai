package com.farrelad.dekko.ui.state

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import com.farrelad.dekko.ml.InferenceResult
import com.farrelad.dekko.telemetry.BenchmarkUpload
import com.google.firebase.perf.FirebasePerformance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DermaTab(
    @StringRes val labelRes: Int,
) {
    HOME(R.string.nav_home),
    ANALYSIS(R.string.nav_result),
    LAB(R.string.nav_research),
}

enum class CamViewMode(
    @StringRes val labelRes: Int,
) {
    OVERLAY(R.string.cam_mode_overlay),
    ORIGINAL(R.string.cam_mode_original),
    SIDE_BY_SIDE(R.string.cam_mode_compare),
}

data class DermaScanUiState(
    val activeTab: DermaTab = DermaTab.HOME,
    val showOnboarding: Boolean = true,
    val selectedModel: DermaModel = DermaModel.MOBILENET_V3_SMALL,
    val selectedSampleIdx: Int = -1,
    val sourceTitle: UiText? = null,
    val sourceGroundTruth: String? = null,
    val currentBitmap: Bitmap? = null,
    val sampleThumbnails: List<Bitmap?> = List(BUNDLED_SAMPLES.size) { null },
    val camViewMode: CamViewMode = CamViewMode.OVERLAY,
    val overlayAlpha: Float = 0.45f,
    val result: InferenceResult? = null,
    val benchmark: BenchmarkSummary? = null,
    val isAnalyzing: Boolean = false,
    val isBenchmarking: Boolean = false,
    val errorMessage: UiText? = null,
)

class DermaScanViewModel(application: Application) : AndroidViewModel(application) {
    private var analysisGeneration = 0
    private val engine = DermaScanEngine(application.applicationContext)
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState =
        MutableStateFlow(
            DermaScanUiState(
                showOnboarding = !prefs.getBoolean(KEY_ONBOARDING_DONE, false),
            ),
        )
    val uiState: StateFlow<DermaScanUiState> = _uiState.asStateFlow()

    init {
        BenchmarkUpload.schedulePending(application.applicationContext)
        loadSampleThumbnails()
    }

    private fun loadSampleThumbnails() {
        viewModelScope.launch {
            val appContext = getApplication<Application>().applicationContext
            val thumbs =
                withContext(Dispatchers.IO) {
                    BUNDLED_SAMPLES.map { sample ->
                        runCatching {
                            appContext.assets.open(sample.assetPath).use { BitmapFactory.decodeStream(it) }
                        }.getOrNull()
                    }
                }
            _uiState.update { it.copy(sampleThumbnails = thumbs) }
        }
    }

    fun completeOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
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

    fun selectModel(model: DermaModel) {
        if (_uiState.value.selectedModel == model) return
        _uiState.update { it.copy(selectedModel = model, benchmark = null) }
        _uiState.value.currentBitmap?.let { bmp ->
            runAnalysis(bmp, model, switchToAnalysis = false)
        }
    }

    fun analyzeSample(index: Int) {
        val sample = BUNDLED_SAMPLES.getOrNull(index) ?: return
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
            val bmp =
                cachedBmp ?: withContext(Dispatchers.IO) {
                    runCatching {
                        getApplication<Application>().assets.open(sample.assetPath).use {
                            BitmapFactory.decodeStream(it)
                        }
                    }.getOrNull()
                }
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
                    benchmark = null,
                    activeTab = DermaTab.ANALYSIS,
                )
            }
            runAnalysis(bmp, _uiState.value.selectedModel, switchToAnalysis = true)
        }
    }

    fun analyzeUri(
        uri: Uri,
        sourceTitle: UiText,
    ) {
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
            val context = getApplication<Application>().applicationContext
            val bmp = withContext(Dispatchers.IO) { decodeUriBitmap(context, uri) }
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
                    benchmark = null,
                    activeTab = DermaTab.ANALYSIS,
                )
            }
            runAnalysis(bmp, _uiState.value.selectedModel, switchToAnalysis = true)
        }
    }

    private fun runAnalysis(
        bitmap: Bitmap,
        model: DermaModel,
        switchToAnalysis: Boolean,
    ) {
        val generation = ++analysisGeneration
        _uiState.update { it.copy(isAnalyzing = true, result = null, errorMessage = null) }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAnalyzing = true,
                    result = null,
                    errorMessage = null,
                    activeTab = if (switchToAnalysis) DermaTab.ANALYSIS else it.activeTab,
                )
            }
            try {
                val alpha = _uiState.value.overlayAlpha
                val res =
                    withContext(Dispatchers.Default) {
                        val trace =
                            if (getApplication<Application>().getSharedPreferences("telemetry", Context.MODE_PRIVATE)
                                    .getBoolean("health_enabled", false)
                            ) {
                                runCatching {
                                    FirebasePerformance.getInstance().newTrace("on_device_analysis").apply { start() }
                                }.getOrNull()
                            } else {
                                null
                            }
                        try {
                            engine.analyze(bitmap, model, alpha)
                        } finally {
                            runCatching { trace?.stop() }
                        }
                    }
                if (generation == analysisGeneration) _uiState.update { it.copy(result = res, isAnalyzing = false) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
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

    fun runBenchmark(runs: Int = 20) {
        if (_uiState.value.isBenchmarking || _uiState.value.isAnalyzing) return
        viewModelScope.launch {
            // A fixed bundled input makes runs comparable across devices and avoids using patient images.
            val bmp =
                withContext(Dispatchers.IO) {
                    runCatching {
                        getApplication<Application>().assets.open(BUNDLED_SAMPLES[0].assetPath).use {
                            BitmapFactory.decodeStream(it)
                        }
                    }.getOrNull()
                }

            if (bmp == null) {
                _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_benchmark_no_image)) }
                return@launch
            }

            _uiState.update { it.copy(isBenchmarking = true, errorMessage = null) }
            try {
                val model = _uiState.value.selectedModel
                val summary =
                    withContext(Dispatchers.Default) {
                        engine.runBenchmark(bmp, model, runs = runs)
                    }
                val context = getApplication<Application>().applicationContext
                val queueFailed =
                    BenchmarkUpload.enabled(context) &&
                        !withContext(Dispatchers.IO) { runCatching { BenchmarkUpload.enqueue(context, summary) }.getOrDefault(false) }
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
            } catch (e: kotlinx.coroutines.CancellationException) {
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

    override fun onCleared() {
        engine.close()
        super.onCleared()
    }

    private fun decodeUriBitmap(
        context: Context,
        uri: Uri,
    ): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "dermascan_prefs"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
    }
}
