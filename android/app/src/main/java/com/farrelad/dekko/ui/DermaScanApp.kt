package com.farrelad.dekko.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farrelad.dekko.DermaScanApplication
import com.farrelad.dekko.R
import com.farrelad.dekko.di.AppContainer
import com.farrelad.dekko.ui.components.AbcdeGuideSheet
import com.farrelad.dekko.ui.components.DermaNavigation
import com.farrelad.dekko.ui.components.ResearchDisclaimerSheet
import com.farrelad.dekko.ui.export.BenchmarkExporter
import com.farrelad.dekko.ui.screens.HomeScreen
import com.farrelad.dekko.ui.screens.LearnScreen
import com.farrelad.dekko.ui.screens.ModelsScreen
import com.farrelad.dekko.ui.screens.OnboardingScreen
import com.farrelad.dekko.ui.screens.ResearchLabScreen
import com.farrelad.dekko.ui.screens.ResultScreen
import com.farrelad.dekko.ui.screens.SettingsScreen
import com.farrelad.dekko.ui.state.AndroidDermaEnvironment
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.state.DermaTab
import com.farrelad.dekko.ui.state.ModelsViewModel
import com.farrelad.dekko.ui.state.ResearchLabViewModel
import com.farrelad.dekko.ui.state.ScanViewModel
import com.farrelad.dekko.ui.state.UiText
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DermaScanApp(
    appContainer: AppContainer =
        (LocalContext.current.applicationContext as DermaScanApplication).container,
) {
    val context = LocalContext.current
    val environment = remember(appContainer) { AndroidDermaEnvironment(context, appContainer.telemetry) }
    val modelsViewModel: ModelsViewModel =
        viewModel(
            factory =
                ModelsViewModel.factory(
                    modelRepository = appContainer.modelRepository,
                    engine = appContainer.engine,
                    ioDispatcher = appContainer.ioDispatcher,
                ),
        )
    val scanViewModel: ScanViewModel =
        viewModel(
            factory =
                ScanViewModel.factory(
                    engine = appContainer.engine,
                    modelRepository = appContainer.modelRepository,
                    environment = environment,
                    ioDispatcher = appContainer.ioDispatcher,
                    inferenceDispatcher = appContainer.inferenceDispatcher,
                ),
        )
    val labViewModel: ResearchLabViewModel =
        viewModel(
            factory =
                ResearchLabViewModel.factory(
                    engine = appContainer.engine,
                    environment = environment,
                    ioDispatcher = appContainer.ioDispatcher,
                    inferenceDispatcher = appContainer.inferenceDispatcher,
                ),
        )

    val modelsState by modelsViewModel.uiState.collectAsStateWithLifecycle()
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val labState by labViewModel.uiState.collectAsStateWithLifecycle()

    val state =
        remember(modelsState, scanState, labState) {
            DermaScanUiState(
                activeTab = scanState.activeTab,
                showOnboarding = scanState.showOnboarding,
                selectedModel = modelsState.selectedModel,
                installedModels = modelsState.installedModels,
                downloadProgress = modelsState.downloadProgress,
                isImportingModel = modelsState.isImportingModel,
                selectedSampleIdx = scanState.selectedSampleIdx,
                sourceTitle = scanState.sourceTitle,
                sourceGroundTruth = scanState.sourceGroundTruth,
                currentBitmap = scanState.currentBitmap,
                sampleThumbnails = scanState.sampleThumbnails,
                camViewMode = scanState.camViewMode,
                overlayAlpha = scanState.overlayAlpha,
                result = scanState.result,
                benchmark = labState.benchmark,
                isAnalyzing = scanState.isAnalyzing,
                isBenchmarking = labState.isBenchmarking,
                errorMessage = modelsState.errorMessage ?: scanState.errorMessage ?: labState.errorMessage,
            )
        }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingImageAction by rememberSaveable { mutableStateOf<String?>(null) }
    var showDisclaimerSheet by rememberSaveable { mutableStateOf(false) }
    var showAbcdeSheet by rememberSaveable { mutableStateOf(false) }
    var showAdvancedResearch by rememberSaveable { mutableStateOf(false) }
    var modelsOpenedFromResult by rememberSaveable { mutableStateOf(false) }

    val errorText = state.errorMessage?.asString()
    LaunchedEffect(errorText) {
        if (errorText != null) {
            snackbarHostState.showSnackbar(errorText)
            modelsViewModel.dismissError()
            scanViewModel.dismissError()
            labViewModel.dismissError()
        }
    }

    val galleryLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri: Uri? ->
            if (uri != null) {
                scanViewModel.analyzeUri(
                    uri = uri,
                    sourceTitle = UiText.Resource(R.string.source_gallery_photo),
                    model = modelsState.selectedModel,
                    installedModels = modelsState.installedModels,
                )
            }
        }

    val cameraLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicture(),
        ) { success: Boolean ->
            val uri = pendingCameraUri
            if (success && uri != null) {
                scanViewModel.analyzeUri(
                    uri = uri,
                    sourceTitle = UiText.Resource(R.string.source_camera_capture),
                    model = modelsState.selectedModel,
                    installedModels = modelsState.installedModels,
                )
            }
        }

    val exportedJsonMsg = stringResource(R.string.lab_benchmark_exported_json)
    val exportedPngMsg = stringResource(R.string.lab_benchmark_exported_png)
    val exportJsonLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri: Uri? ->
            val benchmark = labState.benchmark
            if (uri != null && benchmark != null) {
                scope.launch {
                    val result =
                        withContext(Dispatchers.IO) {
                            BenchmarkExporter.exportJson(context, uri, benchmark)
                        }
                    val message =
                        if (result.isSuccess) {
                            exportedJsonMsg
                        } else {
                            context.getString(
                                R.string.lab_benchmark_export_failed,
                                result.exceptionOrNull()?.message ?: "unknown",
                            )
                        }
                    snackbarHostState.showSnackbar(message)
                }
            }
        }

    val exportPngLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("image/png"),
        ) { uri: Uri? ->
            val benchmark = labState.benchmark
            if (uri != null && benchmark != null) {
                scope.launch {
                    val result =
                        withContext(Dispatchers.IO) {
                            BenchmarkExporter.exportPng(context, uri, benchmark)
                        }
                    val message =
                        if (result.isSuccess) {
                            exportedPngMsg
                        } else {
                            context.getString(
                                R.string.lab_benchmark_export_failed,
                                result.exceptionOrNull()?.message ?: "unknown",
                            )
                        }
                    snackbarHostState.showSnackbar(message)
                }
            }
        }

    val cameraPermissionDeniedMessage = stringResource(R.string.error_camera_permission_denied)
    val benchmarkCopiedMessage = stringResource(R.string.lab_benchmark_copied)
    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted: Boolean ->
            if (granted) {
                val uri = createTempCameraUri(context)
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar(cameraPermissionDeniedMessage)
                }
            }
        }

    fun launchCamera() {
        val granted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = createTempCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (state.showOnboarding) {
        OnboardingScreen(onFinished = scanViewModel::completeOnboarding)
        return
    }

    BackHandler(enabled = state.activeTab != DermaTab.HOME) {
        if (state.activeTab == DermaTab.LAB && showAdvancedResearch) {
            showAdvancedResearch = false
        } else if (state.activeTab == DermaTab.LAB && modelsOpenedFromResult) {
            modelsOpenedFromResult = false
            scanViewModel.selectTab(DermaTab.ANALYSIS)
        } else {
            scanViewModel.selectTab(DermaTab.HOME)
        }
    }

    val tabStateHolder = rememberSaveableStateHolder()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DermaBackground,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = DermaTextPrimary,
                    contentColor = DermaBackground,
                    shape = RoundedCornerShape(18.dp),
                )
            }
        },
        bottomBar = {
            if (state.activeTab != DermaTab.ANALYSIS) {
                DermaNavigation(
                    active = state.activeTab,
                    onSelect = {
                        showAdvancedResearch = false
                        modelsOpenedFromResult = false
                        scanViewModel.selectTab(it)
                    },
                    onTakePhoto = { pendingImageAction = "camera" },
                )
            }
        },
    ) { innerPadding ->
        Crossfade(
            targetState = state.activeTab,
            animationSpec = tween(180),
            label = "tabCrossfade",
        ) { tab ->
            tabStateHolder.SaveableStateProvider(tab) {
                when (tab) {
                    DermaTab.HOME -> {
                        HomeScreen(
                            state = state,
                            contentPadding = innerPadding,
                            onTakePhoto = { pendingImageAction = "camera" },
                            onPickGallery = { pendingImageAction = "gallery" },
                            onSelectSample = { idx ->
                                scanViewModel.analyzeSample(
                                    index = idx,
                                    model = modelsState.selectedModel,
                                    installedModels = modelsState.installedModels,
                                )
                            },
                            onOpenModels = {
                                showAdvancedResearch = false
                                modelsOpenedFromResult = false
                                scanViewModel.selectTab(DermaTab.LAB)
                            },
                            onOpenLearn = { scanViewModel.selectTab(DermaTab.LEARN) },
                            onOpenResult = { scanViewModel.selectTab(DermaTab.ANALYSIS) },
                            onOpenAbcdeGuide = { showAbcdeSheet = true },
                            onOpenOnboarding = scanViewModel::openOnboarding,
                            onOpenDisclaimer = { showDisclaimerSheet = true },
                        )
                    }

                    DermaTab.ANALYSIS -> {
                        ResultScreen(
                            state = state,
                            contentPadding = innerPadding,
                            onTakePhoto = { pendingImageAction = "camera" },
                            onPickGallery = { pendingImageAction = "gallery" },
                            onTryFirstSample = {
                                scanViewModel.analyzeSample(
                                    index = 0,
                                    model = modelsState.selectedModel,
                                    installedModels = modelsState.installedModels,
                                )
                            },
                            onBack = { scanViewModel.selectTab(DermaTab.HOME) },
                            onOpenLab = {
                                showAdvancedResearch = false
                                modelsOpenedFromResult = true
                                scanViewModel.selectTab(DermaTab.LAB)
                            },
                            onOpenDisclaimer = { showDisclaimerSheet = true },
                            onViewModeChange = scanViewModel::setCamViewMode,
                            onAlphaChange = scanViewModel::setOverlayAlpha,
                        )
                    }

                    DermaTab.LEARN -> {
                        LearnScreen(contentPadding = innerPadding)
                    }

                    DermaTab.SETTINGS -> {
                        SettingsScreen(
                            contentPadding = innerPadding,
                            onOpenDisclaimer = { showDisclaimerSheet = true },
                        )
                    }

                    DermaTab.LAB -> {
                        val onModelSelected: (com.farrelad.dekko.ml.DermaModel) -> Unit = { model ->
                            if (modelsViewModel.selectModel(model)) {
                                labViewModel.clearBenchmark()
                                scanViewModel.reAnalyzeCurrent(model)
                            }
                        }
                        val onModelRemoved: (com.farrelad.dekko.ml.DermaModel) -> Unit = { model ->
                            modelsViewModel.removeModel(model)
                            labViewModel.clearBenchmark()
                        }
                        val onModelImported: (Uri) -> Unit = { uri ->
                            modelsViewModel.importModel(uri)
                            labViewModel.clearBenchmark()
                        }
                        if (!showAdvancedResearch) {
                            ModelsScreen(
                                state = state,
                                contentPadding = innerPadding,
                                onSelectModel = onModelSelected,
                                onDownloadModel = modelsViewModel::downloadModel,
                                onCancelDownload = modelsViewModel::cancelDownload,
                                onRemoveModel = onModelRemoved,
                                onImportModel = onModelImported,
                                onOpenAdvanced = { showAdvancedResearch = true },
                            )
                        } else {
                            ResearchLabScreen(
                                state = state,
                                contentPadding = innerPadding,
                                onSelectModel = onModelSelected,
                                onRunBenchmark = {
                                    labViewModel.runBenchmark(
                                        model = modelsState.selectedModel,
                                        installedModels = modelsState.installedModels,
                                        isAnalyzing = scanState.isAnalyzing,
                                        runs = 20,
                                        onModelMissing = { scanViewModel.selectTab(DermaTab.LAB) },
                                    )
                                },
                                onDownloadModel = modelsViewModel::downloadModel,
                                onCancelDownload = modelsViewModel::cancelDownload,
                                onRemoveModel = onModelRemoved,
                                onImportModel = onModelImported,
                                onCopied = { scope.launch { snackbarHostState.showSnackbar(benchmarkCopiedMessage) } },
                                onExportJson = { bm ->
                                    exportJsonLauncher.launch(BenchmarkExporter.defaultJsonFilename(bm))
                                },
                                onExportPng = { bm ->
                                    exportPngLauncher.launch(BenchmarkExporter.defaultImageFilename(bm))
                                },
                                onBack = { showAdvancedResearch = false },
                            )
                        }
                    }
                }
            }
        }
    }

    if (pendingImageAction != null) {
        Dialog(onDismissRequest = { pendingImageAction = null }) {
            Surface(shape = RoundedCornerShape(28.dp), color = DermaBackground, tonalElevation = 0.dp) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        stringResource(R.string.dialog_before_choose_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = DermaTextPrimary,
                    )
                    Text(
                        stringResource(R.string.dialog_before_choose_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = {
                        val action = pendingImageAction
                        pendingImageAction = null
                        if (action == "camera") {
                            launchCamera()
                        } else {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_continue)) }
                    OutlinedButton(onClick = { pendingImageAction = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        }
    }

    if (showDisclaimerSheet) {
        ResearchDisclaimerSheet(onDismiss = { showDisclaimerSheet = false })
    }
    if (showAbcdeSheet) {
        AbcdeGuideSheet(onDismiss = { showAbcdeSheet = false })
    }
}

private fun createTempCameraUri(context: Context): Uri {
    val file = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
