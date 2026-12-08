package com.dermascan.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.dermascan.app.ml.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DermaScanScreen(engine: DermaScanEngine) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedModel by remember { mutableStateOf(DermaModel.MOBILENET_V3_SMALL) }
    var selectedSampleIdx by remember { mutableIntStateOf(0) }
    var sourceLabel by remember { mutableStateOf("Sample: ${BUNDLED_SAMPLES[0].name} (${BUNDLED_SAMPLES[0].label})") }
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var overlayAlpha by remember { mutableFloatStateOf(0.45f) }

    var result by remember { mutableStateOf<InferenceResult?>(null) }
    var benchmark by remember { mutableStateOf<BenchmarkSummary?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun runAnalysis(bitmap: Bitmap, model: DermaModel) {
        scope.launch {
            isRunning = true
            errorMsg = null
            try {
                val res = withContext(Dispatchers.Default) {
                    engine.analyze(bitmap, model, overlayAlpha)
                }
                result = res
            } catch (e: Exception) {
                errorMsg = e.message ?: "Inference failed"
            } finally {
                isRunning = false
            }
        }
    }

    fun loadSample(index: Int) {
        val sample = BUNDLED_SAMPLES[index]
        selectedSampleIdx = index
        sourceLabel = "Sample: ${sample.name} (Ground Truth: ${sample.label})"
        benchmark = null
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                context.assets.open(sample.assetPath).use { BitmapFactory.decodeStream(it) }
            }
            if (bmp != null) {
                currentBitmap = bmp
                runAnalysis(bmp, selectedModel)
            }
        }
    }

    // Load initial sample on first composition
    LaunchedEffect(Unit) {
        loadSample(0)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { decodeUriBitmap(context, uri) }
                if (bmp != null) {
                    sourceLabel = "Gallery Image"
                    selectedSampleIdx = -1
                    benchmark = null
                    currentBitmap = bmp
                    runAnalysis(bmp, selectedModel)
                } else {
                    errorMsg = "Could not decode selected image."
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { decodeUriBitmap(context, uri) }
                if (bmp != null) {
                    sourceLabel = "Camera Capture"
                    selectedSampleIdx = -1
                    benchmark = null
                    currentBitmap = bmp
                    runAnalysis(bmp, selectedModel)
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            val uri = createTempCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            Toast.makeText(context, "Camera permission is required to capture photos", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("DermaScan XAI", fontWeight = FontWeight.Bold)
                        Text(
                            "Offline MobileNetV3 + Grad-CAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Disclaimer banner
            Surface(
                color = Color(0xFFFEF3C7),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Research & educational proof-of-concept only. Not a medical device or substitute for clinical diagnosis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF92400E),
                    modifier = Modifier.padding(10.dp),
                )
            }

            // Model selector
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ONNX Model (Offline CPU)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DermaModel.entries.forEach { model ->
                            FilterChip(
                                selected = selectedModel == model,
                                onClick = {
                                    selectedModel = model
                                    benchmark = null
                                    currentBitmap?.let { runAnalysis(it, model) }
                                },
                                label = {
                                    Text("${model.shortName}\n${model.sizeMb} MB", style = MaterialTheme.typography.labelSmall)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Input source controls
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Test Input", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery")
                        }
                        OutlinedButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                    PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    val uri = createTempCameraUri(context)
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera")
                        }
                    }
                    Text("Bundled HAM10000 Samples:", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        BUNDLED_SAMPLES.forEachIndexed { idx, sample ->
                            FilterChip(
                                selected = selectedSampleIdx == idx,
                                onClick = { loadSample(idx) },
                                label = { Text(sample.name, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            if (isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            errorMsg?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            // Prediction & Grad-CAM XAI Card
            result?.let { res ->
                val isMalignant = res.predictedLabel == "Malignant"
                val badgeBg = if (isMalignant) Color(0xFFFEE2E2) else Color(0xFFDCFCE7)
                val badgeFg = if (isMalignant) Color(0xFF991B1B) else Color(0xFF166534)

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Prediction & Grad-CAM XAI", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(sourceLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = res.predictedLabel.uppercase(Locale.US),
                                    color = badgeFg,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        val probPct = res.pMalignant * 100f
                        Text(
                            text = String.format(Locale.US, "P(Malignant): %.2f%%   |   Logit: %.3f", probPct, res.logit),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        LinearProgressIndicator(
                            progress = { res.pMalignant.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = if (isMalignant) Color(0xFFDC2626) else Color(0xFF16A34A),
                        )

                        // Side-by-side ROI and Grad-CAM overlay
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    bitmap = res.roiBitmap.asImageBitmap(),
                                    contentDescription = "ROI 224x224",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Text("Input ROI (224x224)", style = MaterialTheme.typography.labelSmall)
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                val dynamicOverlay = remember(res, overlayAlpha) {
                                    CamRenderer.createOverlayBitmap(res.roiBitmap, res.cam7x7, overlayAlpha)
                                }
                                Image(
                                    bitmap = dynamicOverlay.asImageBitmap(),
                                    contentDescription = "Grad-CAM Overlay",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Text("On-Device Grad-CAM", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("CAM Opacity", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = overlayAlpha,
                                onValueChange = { overlayAlpha = it },
                                valueRange = 0f..0.9f,
                                modifier = Modifier.weight(1f).padding(start = 8.dp),
                            )
                        }
                    }
                }

                // On-Device Latency & Benchmark Card
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("On-Device Performance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = String.format(
                                Locale.US,
                                "Load: %.1f ms  •  Preprocess: %.2f ms  •  ONNX: %.2f ms  •  CAM: %.2f ms  •  Total: %.2f ms",
                                res.modelLoadMs,
                                res.preprocessMs,
                                res.inferenceMs,
                                res.camRenderMs,
                                res.totalMs,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            text = "Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, ${Runtime.getRuntime().availableProcessors()} cores)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Button(
                            onClick = {
                                val bmp = currentBitmap ?: return@Button
                                scope.launch {
                                    isRunning = true
                                    try {
                                        benchmark = withContext(Dispatchers.Default) {
                                            engine.runBenchmark(bmp, selectedModel, runs = 20)
                                        }
                                    } finally {
                                        isRunning = false
                                    }
                                }
                            },
                            enabled = !isRunning,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Run 20x Phone Benchmark (${selectedModel.shortName})")
                        }

                        benchmark?.let { bm ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "Mean: %.2f ms (%.1f FPS)  |  Median: %.2f ms\nMin: %.2f ms  |  P95: %.2f ms\nPC Baseline (README): %.2f ms",
                                            bm.meanMs,
                                            bm.fps,
                                            bm.medianMs,
                                            bm.minMs,
                                            bm.p95Ms,
                                            bm.model.pcCpuMs,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(bm.toJson()))
                                            Toast.makeText(context, "Benchmark JSON copied!", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.align(Alignment.End),
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copy JSON")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun decodeUriBitmap(context: Context, uri: Uri): Bitmap? {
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

private fun createTempCameraUri(context: Context): Uri {
    val file = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
