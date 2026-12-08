package com.dermascan.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.dermascan.app.ml.BUNDLED_SAMPLES
import com.dermascan.app.ml.BenchmarkSummary
import com.dermascan.app.ml.CamRenderer
import com.dermascan.app.ml.DermaModel
import com.dermascan.app.ml.InferenceResult
import com.dermascan.app.ui.screens.HomeScreen
import com.dermascan.app.ui.screens.OnboardingScreen
import com.dermascan.app.ui.screens.ResearchLabScreen
import com.dermascan.app.ui.screens.ResultScreen
import com.dermascan.app.ui.state.CamViewMode
import com.dermascan.app.ui.state.DermaScanUiState
import com.dermascan.app.ui.state.DermaTab
import com.dermascan.app.ui.theme.DermaBackground
import com.dermascan.app.ui.theme.DermaBlue
import com.dermascan.app.ui.theme.DermaBlueSoft
import com.dermascan.app.ui.theme.DermaScanTheme
import com.dermascan.app.ui.theme.DermaSurface
import com.dermascan.app.ui.theme.DermaTextSecondary
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Headless screenshot exporter for README documentation.
 * Run: `.\gradlew.bat testDebugUnitTest -Droborazzi.test.record=true` inside `android/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreenExportTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val recordOptions = RoborazziOptions(taskType = RoborazziTaskType.Record)

    private val outputDir: File by lazy {
        // Gradle runs unit tests with working directory at `android/app`
        val dir = File("../../docs/images").canonicalFile
        dir.mkdirs()
        dir
    }

    private fun loadSampleThumbnails(): List<Bitmap?> {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        return BUNDLED_SAMPLES.map { sample ->
            runCatching {
                context.assets.open(sample.assetPath).use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }

    private fun buildSampleInferenceResult(roiSource: Bitmap): InferenceResult {
        val roi = CamRenderer.resizeTo224(roiSource)
        // Realistic centered lesion activation on 7x7 Grad-CAM grid
        val cam7x7 =
            floatArrayOf(
                0.05f, 0.08f, 0.12f, 0.15f, 0.10f, 0.06f, 0.04f,
                0.08f, 0.18f, 0.35f, 0.42f, 0.30f, 0.14f, 0.06f,
                0.12f, 0.34f, 0.72f, 0.88f, 0.65f, 0.28f, 0.10f,
                0.14f, 0.45f, 0.86f, 1.00f, 0.78f, 0.35f, 0.12f,
                0.10f, 0.30f, 0.64f, 0.76f, 0.58f, 0.24f, 0.09f,
                0.06f, 0.15f, 0.30f, 0.36f, 0.25f, 0.12f, 0.05f,
                0.03f, 0.07f, 0.12f, 0.14f, 0.10f, 0.06f, 0.03f,
            )
        val overlay = CamRenderer.createOverlayBitmap(roi, cam7x7, 0.45f)
        return InferenceResult(
            model = DermaModel.MOBILENET_V3_LARGE,
            logit = 1.98f,
            pMalignant = 0.879f,
            predictedLabel = "Malignant",
            cam7x7 = cam7x7,
            roiBitmap = roi,
            camOverlayBitmap = overlay,
            modelLoadMs = 18.4,
            preprocessMs = 2.15,
            inferenceMs = 3.05,
            camRenderMs = 1.80,
            totalMs = 7.00,
        )
    }

    @Composable
    private fun PreviewShell(
        activeTab: DermaTab,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        DermaScanTheme {
            Scaffold(
                containerColor = DermaBackground,
                bottomBar = {
                    NavigationBar(
                        containerColor = DermaSurface,
                        tonalElevation = 2.dp,
                    ) {
                        DermaTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            val icon =
                                when (tab) {
                                    DermaTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                    DermaTab.ANALYSIS -> if (selected) Icons.Filled.Analytics else Icons.Outlined.Analytics
                                    DermaTab.LAB -> if (selected) Icons.Filled.Science else Icons.Outlined.Science
                                }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {},
                                icon = { Icon(imageVector = icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors =
                                    NavigationBarItemDefaults.colors(
                                        selectedIconColor = DermaBlue,
                                        selectedTextColor = DermaBlue,
                                        indicatorColor = DermaBlueSoft,
                                        unselectedIconColor = DermaTextSecondary,
                                        unselectedTextColor = DermaTextSecondary,
                                    ),
                            )
                        }
                    }
                },
                content = content,
            )
        }
    }

    @Test
    fun exportOnboardingScreen() {
        composeRule.setContent {
            DermaScanTheme {
                OnboardingScreen(onFinished = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            filePath = File(outputDir, "ui-onboarding.png").path,
            roborazziOptions = recordOptions,
        )
    }

    @Test
    fun exportHomeScreen() {
        val thumbs = loadSampleThumbnails()
        val state =
            DermaScanUiState(
                activeTab = DermaTab.HOME,
                showOnboarding = false,
                selectedModel = DermaModel.MOBILENET_V3_SMALL,
                sampleThumbnails = thumbs,
            )
        composeRule.setContent {
            PreviewShell(activeTab = DermaTab.HOME) { innerPadding ->
                HomeScreen(
                    state = state,
                    contentPadding = innerPadding,
                    onTakePhoto = {},
                    onPickGallery = {},
                    onSelectSample = {},
                    onOpenModels = {},
                    onOpenAbcdeGuide = {},
                    onOpenOnboarding = {},
                    onOpenDisclaimer = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            filePath = File(outputDir, "ui-home.png").path,
            roborazziOptions = recordOptions,
        )
    }

    @Test
    fun exportAnalysisScreen() {
        val thumbs = loadSampleThumbnails()
        val sampleBmp = thumbs.first() ?: Bitmap.createBitmap(224, 224, Bitmap.Config.ARGB_8888)
        val result = buildSampleInferenceResult(sampleBmp)
        val state =
            DermaScanUiState(
                activeTab = DermaTab.ANALYSIS,
                showOnboarding = false,
                selectedModel = DermaModel.MOBILENET_V3_LARGE,
                selectedSampleIdx = 0,
                sourceTitle = "HAM10000 · Malignant 1",
                sourceGroundTruth = "Malignant",
                currentBitmap = sampleBmp,
                sampleThumbnails = thumbs,
                camViewMode = CamViewMode.OVERLAY,
                overlayAlpha = 0.45f,
                result = result,
            )
        composeRule.setContent {
            PreviewShell(activeTab = DermaTab.ANALYSIS) { innerPadding ->
                ResultScreen(
                    state = state,
                    contentPadding = innerPadding,
                    onTakePhoto = {},
                    onPickGallery = {},
                    onTryFirstSample = {},
                    onOpenLab = {},
                    onOpenDisclaimer = {},
                    onViewModeChange = {},
                    onAlphaChange = {},
                )
            }
        }
        // Advance animation clock so ConfidenceRing reaches its full sweep
        composeRule.mainClock.advanceTimeBy(900)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            filePath = File(outputDir, "ui-analysis.png").path,
            roborazziOptions = recordOptions,
        )
    }

    @Test
    fun exportResearchLabScreen() {
        val state =
            DermaScanUiState(
                activeTab = DermaTab.LAB,
                showOnboarding = false,
                selectedModel = DermaModel.MOBILENET_V3_LARGE,
                benchmark =
                    BenchmarkSummary(
                        model = DermaModel.MOBILENET_V3_LARGE,
                        runs = 20,
                        meanMs = 14.82,
                        medianMs = 14.50,
                        minMs = 13.10,
                        p95Ms = 17.40,
                        fps = 67.5,
                        deviceName = "Pixel 7",
                        androidVersion = "Android 14 (API 34)",
                        abi = "arm64-v8a",
                        cpuCores = 8,
                    ),
            )
        composeRule.setContent {
            PreviewShell(activeTab = DermaTab.LAB) { innerPadding ->
                ResearchLabScreen(
                    state = state,
                    contentPadding = innerPadding,
                    onSelectModel = {},
                    onRunBenchmark = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(700)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            filePath = File(outputDir, "ui-lab.png").path,
            roborazziOptions = recordOptions,
        )
    }
}
