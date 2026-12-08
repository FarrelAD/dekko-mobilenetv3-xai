package com.dermascan.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dermascan.app.ui.components.AbcdeGuideSheet
import com.dermascan.app.ui.components.ResearchDisclaimerSheet
import com.dermascan.app.ui.screens.HomeScreen
import com.dermascan.app.ui.screens.OnboardingScreen
import com.dermascan.app.ui.screens.ResearchLabScreen
import com.dermascan.app.ui.screens.ResultScreen
import com.dermascan.app.ui.state.DermaScanViewModel
import com.dermascan.app.ui.state.DermaTab
import com.dermascan.app.ui.theme.DermaBackground
import com.dermascan.app.ui.theme.DermaBlue
import com.dermascan.app.ui.theme.DermaBlueSoft
import com.dermascan.app.ui.theme.DermaSurface
import com.dermascan.app.ui.theme.DermaTextSecondary
import java.io.File

@Composable
fun DermaScanApp(viewModel: DermaScanViewModel = viewModel()) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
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

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = DermaBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = DermaSurface,
                tonalElevation = 2.dp,
            ) {
                DermaTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    val icon =
                        when (tab) {
                            DermaTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                            DermaTab.ANALYSIS -> if (selected) Icons.Filled.Analytics else Icons.Outlined.Analytics
                            DermaTab.LAB -> if (selected) Icons.Filled.Science else Icons.Outlined.Science
                        }
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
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
    ) { innerPadding ->
        Crossfade(
            targetState = state.activeTab,
            animationSpec = tween(180),
            label = "tabCrossfade",
        ) { tab ->
            when (tab) {
                DermaTab.HOME -> {
                    HomeScreen(
                        state = state,
                        contentPadding = innerPadding,
                        onTakePhoto = ::launchCamera,
                        onPickGallery = { galleryLauncher.launch("image/*") },
                        onSelectSample = viewModel::analyzeSample,
                        onOpenModels = { viewModel.selectTab(DermaTab.LAB) },
                        onOpenAbcdeGuide = { showAbcdeSheet = true },
                        onOpenOnboarding = viewModel::openOnboarding,
                        onOpenDisclaimer = { showDisclaimerSheet = true },
                    )
                }

                DermaTab.ANALYSIS -> {
                    ResultScreen(
                        state = state,
                        contentPadding = innerPadding,
                        onTakePhoto = ::launchCamera,
                        onPickGallery = { galleryLauncher.launch("image/*") },
                        onTryFirstSample = { viewModel.analyzeSample(0) },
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
