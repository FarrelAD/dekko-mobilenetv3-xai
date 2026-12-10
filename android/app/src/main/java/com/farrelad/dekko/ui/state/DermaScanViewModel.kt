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
import com.farrelad.dekko.ml.ModelIntegrityException
import com.farrelad.dekko.ml.ModelNotInstalledException
import com.farrelad.dekko.ml.ModelStore
import com.farrelad.dekko.ml.ModelValidationException
import com.farrelad.dekko.telemetry.BenchmarkUpload
import com.google.firebase.perf.FirebasePerformance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    LEARN(R.string.nav_learn),
    SETTINGS(R.string.nav_settings),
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
    val installedModels: Set<DermaModel> = emptySet(),
    val downloadProgress: Map<DermaModel, Float> = emptyMap(),
    val isImportingModel: Boolean = false,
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

@Suppress("TooManyFunctions")
class DermaScanViewModel(application: Application) : AndroidViewModel(application) {
    private var analysisGeneration = 0
    private val engine = DermaScanEngine(application.applicationContext)
    private val modelStore = ModelStore(application.applicationContext)
    private val downloadJobs = mutableMapOf<DermaModel, Job>()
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
        refreshInstalledModels()
    }

    private fun refreshInstalledModels() {
        viewModelScope.launch {
            val installed = withContext(Dispatchers.IO) { modelStore.installedModels() }
            _uiState.update { state ->
                val selected =
                    if (state.selectedModel in installed) {
                        state.selectedModel
                    } else {
                        installed.firstOrNull() ?: state.selectedModel
                    }
                state.copy(installedModels = installed, selectedModel = selected)
            }
        }
    }

    /** Returns true if the active model is installed; otherwise sends the user to the model manager. */
    private fun requireInstalledModel(): Boolean {
        val state = _uiState.value
        if (state.selectedModel in state.installedModels) return true
        _uiState.update {
            it.copy(
                errorMessage = UiText.Resource(R.string.error_model_not_installed),
                activeTab = DermaTab.LAB,
            )
        }
        return false
    }

    fun downloadModel(model: DermaModel) {
        if (model.isCustom || downloadJobs[model]?.isActive == true) return
        _uiState.update { it.copy(downloadProgress = it.downloadProgress + (model to 0f)) }
        downloadJobs[model] =
            viewModelScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        modelStore.download(model) { p ->
                            _uiState.update { it.copy(downloadProgress = it.downloadProgress + (model to p)) }
                        }
                    }
                    engine.release(model)
                    val installed = modelStore.installedModels()
                    _uiState.update {
                        val needsSelect = it.selectedModel !in it.installedModels
                        it.copy(
                            installedModels = installed,
                            selectedModel = if (needsSelect) model else it.selectedModel,
                        )
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: ModelIntegrityException) {
                    _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_integrity)) }
                } catch (
                    @Suppress("TooGenericExceptionCaught") _: Exception,
                ) {
                    _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_download_failed)) }
                } finally {
                    downloadJobs.remove(model)
                    _uiState.update { it.copy(downloadProgress = it.downloadProgress - model) }
                }
            }
    }

    fun cancelDownload(model: DermaModel) {
        downloadJobs[model]?.cancel()
    }

    fun removeModel(model: DermaModel) {
        viewModelScope.launch {
            val installed =
                withContext(Dispatchers.IO) {
                    engine.release(model)
                    modelStore.remove(model)
                    modelStore.installedModels()
                }
            _uiState.update {
                val selected =
                    if (it.selectedModel == model) installed.firstOrNull() ?: it.selectedModel else it.selectedModel
                it.copy(installedModels = installed, selectedModel = selected, benchmark = null)
            }
        }
    }

    fun importModel(uri: Uri) {
        if (_uiState.value.isImportingModel) return
        _uiState.update { it.copy(isImportingModel = true) }
        viewModelScope.launch {
            try {
                val installed =
                    withContext(Dispatchers.IO) {
                        engine.release(DermaModel.CUSTOM)
                        modelStore.importFrom(uri)
                        modelStore.installedModels()
                    }
                _uiState.update { it.copy(installedModels = installed, selectedModel = DermaModel.CUSTOM, benchmark = null) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ModelValidationException) {
                _uiState.update { it.copy(errorMessage = UiText.Dynamic(e.message.orEmpty())) }
            } catch (
                @Suppress("TooGenericExceptionCaught") _: Exception,
            ) {
                _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_import_failed)) }
            } finally {
                _uiState.update { it.copy(isImportingModel = false) }
            }
        }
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
        if (model !in _uiState.value.installedModels) {
            _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_model_not_installed)) }
            return
        }
        _uiState.update { it.copy(selectedModel = model, benchmark = null) }
        _uiState.value.currentBitmap?.let { bmp ->
            runAnalysis(bmp, model, switchToAnalysis = false)
        }
    }

    fun analyzeSample(index: Int) {
        val sample = BUNDLED_SAMPLES.getOrNull(index) ?: return
        if (!requireInstalledModel()) return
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
        if (!requireInstalledModel()) return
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
            } catch (_: ModelNotInstalledException) {
                refreshInstalledModels()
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

    fun runBenchmark(runs: Int = 20) {
        if (_uiState.value.isBenchmarking || _uiState.value.isAnalyzing) return
        if (!requireInstalledModel()) return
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

    @Suppress("SwallowedException")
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
