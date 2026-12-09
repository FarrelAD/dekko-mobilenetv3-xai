package com.dermascan.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dermascan.app.ui.components.AbcdeGuideSheet
import com.dermascan.app.ui.components.DermaNavigation
import com.dermascan.app.ui.components.ResearchDisclaimerSheet
import com.dermascan.app.ui.screens.HomeScreen
import com.dermascan.app.ui.screens.OnboardingScreen
import com.dermascan.app.ui.screens.ResearchLabScreen
import com.dermascan.app.ui.screens.ResultScreen
import com.dermascan.app.ui.state.DermaScanViewModel
import com.dermascan.app.ui.state.DermaTab
import com.dermascan.app.ui.theme.DermaBackground
import java.io.File

@Composable
fun DermaScanApp(viewModel: DermaScanViewModel = viewModel()) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingImageAction by rememberSaveable { mutableStateOf<String?>(null) }
    var showDisclaimerSheet by rememberSaveable { mutableStateOf(false) }
    var showAbcdeSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.errorMessage) {
        val msg = state.errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissError()
        }
    }

    val galleryLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent(),
        ) { uri: Uri? ->
            if (uri != null) {
                viewModel.analyzeUri(uri, "Gallery Photo")
            }
        }

    val cameraLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicture(),
        ) { success: Boolean ->
            val uri = pendingCameraUri
            if (success && uri != null) {
                viewModel.analyzeUri(uri, "Camera Capture")
            }
        }

    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted: Boolean ->
            if (granted) {
                val uri = createTempCameraUri(context)
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } else {
                Toast.makeText(
                    context,
                    "Camera permission is needed to capture skin photos.",
                    Toast.LENGTH_SHORT,
                ).show()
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

    BackHandler(enabled = state.activeTab != DermaTab.HOME) { viewModel.selectTab(DermaTab.HOME) }

    val tabStateHolder = rememberSaveableStateHolder()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DermaBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (state.activeTab != DermaTab.ANALYSIS) {
                DermaNavigation(active = state.activeTab, onSelect = viewModel::selectTab)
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
                            onOpenModels = { viewModel.selectTab(DermaTab.LAB) },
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
                            onOpenLab = { viewModel.selectTab(DermaTab.LAB) },
                            onOpenDisclaimer = { showDisclaimerSheet = true },
                            onViewModeChange = viewModel::setCamViewMode,
                            onAlphaChange = viewModel::setOverlayAlpha,
                        )
                    }

                    DermaTab.LAB -> {
                        ResearchLabScreen(
                            state = state,
                            contentPadding = innerPadding,
                            onSelectModel = viewModel::selectModel,
                            onRunBenchmark = { viewModel.runBenchmark(runs = 20) },
                        )
                    }
                }
            }
        }
    }

    if (pendingImageAction != null) {
        AlertDialog(
            onDismissRequest = { pendingImageAction = null },
            title = { Text("Before you choose an image") },
            text = {
                Text(
                    "This research model was trained on dermoscopic images. Ordinary photos may not be suitable, " +
                        "and results are not a diagnosis. Images are analyzed on this device.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val action = pendingImageAction
                    pendingImageAction = null
                    if (action == "camera") launchCamera() else galleryLauncher.launch("image/*")
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { pendingImageAction = null }) { Text("Cancel") } },
        )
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
