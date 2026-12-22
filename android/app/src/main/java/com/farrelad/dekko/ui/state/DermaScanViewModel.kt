package com.farrelad.dekko.ui.state

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.DermaScanEngine
import com.farrelad.dekko.ml.ImageDecoderUtil
import com.farrelad.dekko.ml.InferenceResult
import com.farrelad.dekko.ml.ModelIntegrityException
import com.farrelad.dekko.ml.ModelNotInstalledException
import com.farrelad.dekko.ml.ModelStore
import com.farrelad.dekko.ml.ModelValidationException
import com.farrelad.dekko.ml.StageTracer
import com.farrelad.dekko.telemetry.BenchmarkUpload
import com.google.firebase.perf.FirebasePerformance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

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

/** Platform services needed by [DermaScanViewModel], abstracted for JVM unit testing. */
interface DermaEnvironment {
    fun isOnboardingDone(): Boolean

    fun markOnboardingDone()

    fun loadSampleBitmap(assetPath: String): Bitmap?

    fun decodeUriBitmap(uri: Uri): Bitmap?

    fun schedulePendingUploads()

    fun isBenchmarkUploadEnabled(): Boolean

    fun enqueueBenchmarkUpload(summary: BenchmarkSummary): Boolean

    fun <T> trace(
        stageName: String,
        operation: () -> T,
    ): T
}

private class AndroidDermaEnvironment(
    context: Context,
) : DermaEnvironment {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val telemetryPrefs = appContext.getSharedPreferences(TELEMETRY_PREFS, Context.MODE_PRIVATE)

    override fun isOnboardingDone(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

    override fun markOnboardingDone() {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
    }

    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    override fun loadSampleBitmap(assetPath: String): Bitmap? =
        runCatching {
            appContext.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()

    override fun decodeUriBitmap(uri: Uri): Bitmap? = ImageDecoderUtil.decodeUriBitmap(appContext, uri)

    override fun schedulePendingUploads() {
        BenchmarkUpload.schedulePending(appContext)
    }

    override fun isBenchmarkUploadEnabled(): Boolean = BenchmarkUpload.enabled(appContext)

    override fun enqueueBenchmarkUpload(summary: BenchmarkSummary): Boolean =
        runCatching { BenchmarkUpload.enqueue(appContext, summary) }.getOrDefault(false)

    override fun <T> trace(
        stageName: String,
        operation: () -> T,
    ): T {
        val enabled = telemetryPrefs.getBoolean(KEY_HEALTH_ENABLED, false)
        val trace =
            if (enabled) {
                runCatching {
                    FirebasePerformance.getInstance().newTrace(stageName).apply { start() }
                }.getOrNull()
            } else {
                null
            }
        return try {
            operation()
        } finally {
            runCatching { trace?.stop() }
        }
    }

    private companion object {
        const val PREFS_NAME = "dermascan_prefs"
        const val KEY_ONBOARDING_DONE = "onboarding_done"
        const val TELEMETRY_PREFS = "telemetry"
        const val KEY_HEALTH_ENABLED = "health_enabled"
    }
}

@Suppress("TooManyFunctions")
class DermaScanViewModel(
    private val engine: DermaScanEngine,
    private val modelStore: ModelStore,
    private val environment: DermaEnvironment,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    inferenceDispatcher: CoroutineDispatcher? = null,
) : ViewModel() {
    private var analysisGeneration = 0
    private val downloadJobs = mutableMapOf<DermaModel, Job>()
    private val ownedExecutor =
        if (inferenceDispatcher == null) Executors.newSingleThreadExecutor() else null
    private val executionDispatcher: CoroutineDispatcher =
        inferenceDispatcher ?: ownedExecutor!!.asCoroutineDispatcher()

    private val _uiState =
        MutableStateFlow(
            DermaScanUiState(
                showOnboarding = !environment.isOnboardingDone(),
            ),
        )
    val uiState: StateFlow<DermaScanUiState> = _uiState.asStateFlow()

    init {
        environment.schedulePendingUploads()
        loadSampleThumbnails()
        refreshInstalledModels()
    }

    private fun refreshInstalledModels() {
        viewModelScope.launch {
            val installed = withContext(ioDispatcher) { modelStore.installedModels() }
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
                    val installed =
                        withContext(ioDispatcher) {
                            modelStore.download(model) { p ->
                                _uiState.update { it.copy(downloadProgress = it.downloadProgress + (model to p)) }
                            }
                            engine.release(model)
                            modelStore.installedModels()
                        }
                    _uiState.update {
                        val needsSelect = it.selectedModel !in it.installedModels
                        it.copy(
                            installedModels = installed,
                            selectedModel = if (needsSelect) model else it.selectedModel,
                        )
                    }
                } catch (e: CancellationException) {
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
                withContext(ioDispatcher) {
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
                    withContext(ioDispatcher) {
                        engine.release(DermaModel.CUSTOM)
                        modelStore.importFrom(uri)
                        modelStore.installedModels()
                    }
                _uiState.update { it.copy(installedModels = installed, selectedModel = DermaModel.CUSTOM, benchmark = null) }
            } catch (e: CancellationException) {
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
                    withContext(executionDispatcher) {
                        environment.trace("on_device_analysis") {
                            engine.analyze(bitmap, model, alpha)
                        }
                    }
                if (generation == analysisGeneration) _uiState.update { it.copy(result = res, isAnalyzing = false) }
            } catch (e: CancellationException) {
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
                withContext(ioDispatcher) {
                    environment.loadSampleBitmap(BUNDLED_SAMPLES[0].assetPath)
                }

            if (bmp == null) {
                _uiState.update { it.copy(errorMessage = UiText.Resource(R.string.error_benchmark_no_image)) }
                return@launch
            }

            _uiState.update { it.copy(isBenchmarking = true, errorMessage = null) }
            try {
                val model = _uiState.value.selectedModel
                val summary =
                    withContext(executionDispatcher) {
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

    override fun onCleared() {
        engine.close()
        ownedExecutor?.shutdown()
        super.onCleared()
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val env = AndroidDermaEnvironment(appContext)
                    val store = ModelStore(appContext)
                    val tracer =
                        object : StageTracer {
                            override fun <R> trace(
                                stageName: String,
                                operation: () -> R,
                            ): R = env.trace(stageName, operation)
                        }
                    val engine = DermaScanEngine(appContext, store, tracer)
                    return DermaScanViewModel(
                        engine = engine,
                        modelStore = store,
                        environment = env,
                    ) as T
                }
            }
    }
}
