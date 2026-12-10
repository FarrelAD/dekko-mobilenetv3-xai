package com.farrelad.dekko.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.runtime.collectAsState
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.components.AbcdeGuideSheet
import com.farrelad.dekko.ui.components.DermaNavigation
import com.farrelad.dekko.ui.components.ResearchDisclaimerSheet
import com.farrelad.dekko.ui.screens.HomeScreen
import com.farrelad.dekko.ui.screens.LearnScreen
import com.farrelad.dekko.ui.screens.ModelsScreen
import com.farrelad.dekko.ui.screens.OnboardingScreen
import com.farrelad.dekko.ui.screens.ResearchLabScreen
import com.farrelad.dekko.ui.screens.ResultScreen
import com.farrelad.dekko.ui.screens.SettingsScreen
import com.farrelad.dekko.ui.state.DermaScanViewModel
import com.farrelad.dekko.ui.state.DermaTab
import com.farrelad.dekko.ui.state.UiText
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DermaScanApp(viewModel: DermaScanViewModel = viewModel()) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingImageAction by rememberSaveable { mutableStateOf<String?>(null) }
    var showDisclaimerSheet by rememberSaveable { mutableStateOf(false) }
    var showAbcdeSheet by rememberSaveable { mutableStateOf(false) }
    var showAdvancedResearch by rememberSaveable { mutableStateOf(false) }
    var modelsOpenedFromResult by rememberSaveable { mutableStateOf(false) }
    var settingsOpenedFromResearch by rememberSaveable { mutableStateOf(false) }

    val errorText = state.errorMessage?.asString()
    LaunchedEffect(errorText) {
        if (errorText != null) {
            snackbarHostState.showSnackbar(errorText)
            viewModel.dismissError()
        }
    }

    val galleryLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent(),
        ) { uri: Uri? ->
            if (uri != null) {
                viewModel.analyzeUri(uri, UiText.Resource(R.string.source_gallery_photo))
            }
        }

    val cameraLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicture(),
        ) { success: Boolean ->
            val uri = pendingCameraUri
            if (success && uri != null) {
                viewModel.analyzeUri(uri, UiText.Resource(R.string.source_camera_capture))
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
        OnboardingScreen(onFinished = viewModel::completeOnboarding)
        return
    }

    BackHandler(enabled = state.activeTab != DermaTab.HOME) {
        if (state.activeTab == DermaTab.SETTINGS && settingsOpenedFromResearch) {
            settingsOpenedFromResearch = false
            showAdvancedResearch = true
            viewModel.selectTab(DermaTab.LAB)
        } else if (state.activeTab == DermaTab.LAB && showAdvancedResearch) {
            showAdvancedResearch = false
        } else if (state.activeTab == DermaTab.LAB && modelsOpenedFromResult) {
            modelsOpenedFromResult = false
            viewModel.selectTab(DermaTab.ANALYSIS)
        } else {
            viewModel.selectTab(DermaTab.HOME)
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
                        settingsOpenedFromResearch = false
                        viewModel.selectTab(it)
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
                            onSelectSample = viewModel::analyzeSample,
                            onOpenModels = {
                                showAdvancedResearch = false
                                modelsOpenedFromResult = false
                                viewModel.selectTab(DermaTab.LAB)
                            },
                            onOpenLearn = { viewModel.selectTab(DermaTab.LEARN) },
                            onOpenResult = { viewModel.selectTab(DermaTab.ANALYSIS) },
                            onOpenAbcdeGuide = { showAbcdeSheet = true },
                            onOpenOnboarding = viewModel::openOnboarding,
                            onOpenDisclaimer = { showDisclaimerSheet = true },
                        )
                    }

                    DermaTab.ANALYSIS -> {
                        ResultScreen(
                            state = state,
                            contentPadding = innerPadding,
                            onTakePhoto = { pendingImageAction = "camera" },
                            onPickGallery = { pendingImageAction = "gallery" },
                            onTryFirstSample = { viewModel.analyzeSample(0) },
                            onBack = { viewModel.selectTab(DermaTab.HOME) },
                            onOpenLab = {
                                showAdvancedResearch = false
                                modelsOpenedFromResult = true
                                viewModel.selectTab(DermaTab.LAB)
                            },
                            onOpenDisclaimer = { showDisclaimerSheet = true },
                            onViewModeChange = viewModel::setCamViewMode,
                            onAlphaChange = viewModel::setOverlayAlpha,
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

                    DermaTab.LAB ->
                        if (!showAdvancedResearch) {
                            ModelsScreen(
                                state = state,
                                contentPadding = innerPadding,
                                onSelectModel = viewModel::selectModel,
                                onDownloadModel = viewModel::downloadModel,
                                onCancelDownload = viewModel::cancelDownload,
                                onRemoveModel = viewModel::removeModel,
                                onImportModel = viewModel::importModel,
                                onOpenAdvanced = { showAdvancedResearch = true },
                            )
                        } else {
                            ResearchLabScreen(
                                state = state,
                                contentPadding = innerPadding,
                                onSelectModel = viewModel::selectModel,
                                onRunBenchmark = { viewModel.runBenchmark(runs = 20) },
                                onDownloadModel = viewModel::downloadModel,
                                onCancelDownload = viewModel::cancelDownload,
                                onRemoveModel = viewModel::removeModel,
                                onImportModel = viewModel::importModel,
                                onCopied = { scope.launch { snackbarHostState.showSnackbar(benchmarkCopiedMessage) } },
                                onBack = { showAdvancedResearch = false },
                                onOpenSettings = {
                                    settingsOpenedFromResearch = true
                                    viewModel.selectTab(DermaTab.SETTINGS)
                                },
                            )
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
                        if (action == "camera") launchCamera() else galleryLauncher.launch("image/*")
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
