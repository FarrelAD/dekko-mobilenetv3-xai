package com.farrelad.dekko.ui.state

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.StringRes
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ml.ImageDecoderUtil
import com.farrelad.dekko.ml.InferenceResult
import com.farrelad.dekko.telemetry.BenchmarkUpload
import com.farrelad.dekko.telemetry.TelemetryTracker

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

/** Platform services needed by ViewModels, abstracted for JVM unit testing. */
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

class AndroidDermaEnvironment(
    context: Context,
    private val telemetry: TelemetryTracker,
) : DermaEnvironment {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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
    ): T = telemetry.trace(appContext, stageName, operation)

    private companion object {
        const val PREFS_NAME = "dermascan_prefs"
        const val KEY_ONBOARDING_DONE = "onboarding_done"
    }
}
