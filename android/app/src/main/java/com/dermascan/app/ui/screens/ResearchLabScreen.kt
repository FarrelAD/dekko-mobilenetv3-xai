package com.dermascan.app.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dermascan.app.ml.DermaModel
import com.dermascan.app.telemetry.BenchmarkUpload
import com.dermascan.app.ui.components.DermaCard
import com.dermascan.app.ui.components.PastelComparisonBar
import com.dermascan.app.ui.state.DermaScanUiState
import com.dermascan.app.ui.theme.DermaBackground
import com.dermascan.app.ui.theme.DermaBlue
import com.dermascan.app.ui.theme.DermaBlueSoft
import com.dermascan.app.ui.theme.DermaBorder
import com.dermascan.app.ui.theme.DermaGreenDark
import com.dermascan.app.ui.theme.DermaGreenSoft
import com.dermascan.app.ui.theme.DermaIndigoDark
import com.dermascan.app.ui.theme.DermaIndigoSoft
import com.dermascan.app.ui.theme.DermaSky
import com.dermascan.app.ui.theme.DermaSkySoft
import com.dermascan.app.ui.theme.DermaSurfaceSoft
import com.dermascan.app.ui.theme.DermaTextPrimary
import com.dermascan.app.ui.theme.DermaTextSecondary
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance
import kotlinx.coroutines.delay
import java.util.Locale

private enum class ComparisonMetric(val label: String) {
    SENSITIVITY("Sensitivity"),
    ROC_AUC("ROC-AUC"),
    SIZE("Size (MB)"),
}

@Composable
fun ResearchLabScreen(
    state: DermaScanUiState,
    contentPadding: PaddingValues,
    onSelectModel: (DermaModel) -> Unit,
    onRunBenchmark: () -> Unit,
    onCopied: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val telemetryPrefs = remember { context.getSharedPreferences("telemetry", android.content.Context.MODE_PRIVATE) }
    var benchmarkUploadEnabled by remember { mutableStateOf(BenchmarkUpload.enabled(context)) }
    var healthEnabled by remember { mutableStateOf(telemetryPrefs.getBoolean("health_enabled", false)) }
    var pendingBenchmarks by remember { mutableStateOf(BenchmarkUpload.pendingCount(context)) }
    LaunchedEffect(benchmarkUploadEnabled, state.benchmark) {
        while (true) {
            pendingBenchmarks = BenchmarkUpload.pendingCount(context)
            delay(5000)
        }
    }
    var selectedMetric by rememberSaveable { mutableStateOf(ComparisonMetric.SENSITIVITY) }

    val gutter = maxOf(18, (LocalConfiguration.current.screenWidthDp - 720) / 2).dp
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DermaBackground),
        contentPadding =
            PaddingValues(
                start = gutter,
                end = gutter,
                top = contentPadding.calculateTopPadding() + 14.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Research tools",
                    style = MaterialTheme.typography.headlineMedium,
                    color = DermaTextPrimary,
                )
                Text(
                    text = "Choose a model, compare research metrics, and measure performance on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DermaTextSecondary,
                )
            }
        }

        // 1. Active Model Selector Cards
        item {
            DermaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Choose On-Device Model",
                        style = MaterialTheme.typography.titleMedium,
                        color = DermaTextPrimary,
                    )
                    Text(
                        text = "Switching models immediately updates the active analysis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DermaTextSecondary,
                    )

                    DermaModel.entries.forEach { model ->
                        val isSelected = model == state.selectedModel
                        val (tag, tagBg, tagFg) =
                            when (model) {
                                DermaModel.MOBILENET_V3_SMALL -> Triple("Fastest", DermaGreenSoft, DermaGreenDark)
                                DermaModel.MOBILENET_V3_LARGE -> Triple("Higher sensitivity", DermaIndigoSoft, DermaIndigoDark)
                                DermaModel.MOBILENET_V2 -> Triple("Baseline", DermaSkySoft, DermaSky)
                            }

                        Surface(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(role = Role.RadioButton) { onSelectModel(model) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) DermaBlueSoft.copy(alpha = 0.55f) else DermaSurfaceSoft,
                            border =
                                BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) DermaBlue else DermaBorder,
                                ),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = model.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = DermaTextPrimary,
                                        )
                                        Surface(color = tagBg, shape = RoundedCornerShape(50)) {
                                            Text(
                                                text = tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tagFg,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text =
                                            String.format(
                                                Locale.US,
                                                "%.2f MB · Sensitivity %.1f%% · AUC %.3f",
                                                model.sizeMb,
                                                model.testSensitivityPct,
                                                model.testRocAuc,
                                            ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DermaTextSecondary,
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Selected model",
                                        tint = DermaBlue,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Visual Model Comparison Card (inspired by design-example-2's pastel bars)
        item {
            DermaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Model comparison",
                        style = MaterialTheme.typography.titleMedium,
                        color = DermaTextPrimary,
                    )

                    Text(
                        "Sensitivity and AUC are measured on the held-out research dataset; " +
                            "they do not describe performance on every image.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DermaTextSecondary,
                    )

                    // Metric filter pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ComparisonMetric.entries.forEach { metric ->
                            val selected = metric == selectedMetric
                            Surface(
                                onClick = { selectedMetric = metric },
                                shape = RoundedCornerShape(50),
                                color = if (selected) DermaTextPrimary else DermaSurfaceSoft,
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                ) {
                                    Text(
                                        text = metric.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else DermaTextSecondary,
                                    )
                                }
                            }
                        }
                    }

                    val barColors =
                        mapOf(
                            DermaModel.MOBILENET_V3_SMALL to Color(0xFFA7F3D0),
                            DermaModel.MOBILENET_V3_LARGE to Color(0xFFDDD6FE),
                            DermaModel.MOBILENET_V2 to Color(0xFFBAE6FD),
                        )

                    DermaModel.entries.forEach { model ->
                        val (fraction, valueText) =
                            when (selectedMetric) {
                                ComparisonMetric.SENSITIVITY -> {
                                    (model.testSensitivityPct / 100.0).toFloat() to
                                        String.format(Locale.US, "%.1f%%", model.testSensitivityPct)
                                }

                                ComparisonMetric.ROC_AUC -> {
                                    model.testRocAuc.toFloat() to
                                        String.format(Locale.US, "%.3f", model.testRocAuc)
                                }

                                ComparisonMetric.SIZE -> {
                                    (model.sizeMb / 12.0).toFloat() to
                                        String.format(Locale.US, "%.1f MB", model.sizeMb)
                                }
                            }

                        PastelComparisonBar(
                            label = model.shortName,
                            valueText = valueText,
                            fraction = fraction,
                            barColor = barColors[model] ?: DermaBlueSoft,
                            isHighlighted = model == state.selectedModel,
                        )
                    }
                }
            }
        }

        // 3. On-Device Speed Benchmark Card
        item {
            DermaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            color = DermaBlueSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Speed,
                                    contentDescription = null,
                                    tint = DermaBlue,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "On-Device Speed Benchmark",
                                style = MaterialTheme.typography.titleMedium,
                                color = DermaTextPrimary,
                            )
                            Text(
                                text = "${Build.MANUFACTURER} ${Build.MODEL} · ${Runtime.getRuntime().availableProcessors()} cores",
                                style = MaterialTheme.typography.labelSmall,
                                color = DermaTextSecondary,
                            )
                        }
                    }

                    Button(
                        onClick = onRunBenchmark,
                        enabled = !state.isBenchmarking && !state.isAnalyzing,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DermaBlue),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                    ) {
                        Icon(Icons.Outlined.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text =
                                if (state.isBenchmarking) {
                                    "Running 20× Speed Test..."
                                } else {
                                    "Run 20× Speed Test (${state.selectedModel.shortName})"
                                },
                        )
                    }

                    if (state.isBenchmarking) {
                        LinearProgressIndicator(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                            color = DermaBlue,
                            trackColor = DermaSurfaceSoft,
                        )
                    }

                    state.benchmark?.let { bm ->
                        // Clean 2x2 metric grid
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BenchmarkStatTile(
                                    label = "Mean Latency",
                                    value = String.format(Locale.US, "%.2f ms", bm.meanMs),
                                    accentBg = DermaBlueSoft.copy(alpha = 0.6f),
                                    accentFg = DermaBlue,
                                    modifier = Modifier.weight(1f),
                                )
                                BenchmarkStatTile(
                                    label = "Estimated runs/s",
                                    value = String.format(Locale.US, "%.1f /s", bm.fps),
                                    accentBg = DermaGreenSoft.copy(alpha = 0.7f),
                                    accentFg = DermaGreenDark,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BenchmarkStatTile(
                                    label = "P95 Latency",
                                    value = String.format(Locale.US, "%.2f ms", bm.p95Ms),
                                    accentBg = DermaIndigoSoft.copy(alpha = 0.7f),
                                    accentFg = DermaIndigoDark,
                                    modifier = Modifier.weight(1f),
                                )
                                BenchmarkStatTile(
                                    label = "PC CPU Baseline",
                                    value = String.format(Locale.US, "%.2f ms", bm.model.pcCpuMs),
                                    accentBg = DermaSurfaceSoft,
                                    accentFg = DermaTextPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(bm.toJson()))
                                onCopied()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Copy Benchmark JSON")
                        }
                    }
                }
            }
        }
        // Optional data sharing settings
        item {
            DermaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App health reporting", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Share performance timings and crash reports to help improve the app. " +
                            "Images, predictions and heatmaps are not included. Crash reports may contain device and diagnostic data. " +
                            "After turning this off, restart the app to stop crash reporting.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Benchmark uploads include timing samples, device and app details. No images or predictions are sent. " +
                            "Disabling pauses pending uploads; an upload already in progress may complete.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Upload benchmark results", modifier = Modifier.weight(1f))
                        Switch(
                            colors =
                                SwitchDefaults.colors(
                                    checkedThumbColor = DermaGreenDark,
                                    checkedTrackColor = DermaGreenSoft,
                                ),
                            checked = benchmarkUploadEnabled,
                            onCheckedChange = {
                                    enabled ->
                                benchmarkUploadEnabled = enabled
                                BenchmarkUpload.setEnabled(context, enabled)
                            },
                        )
                    }
                    Text("Pending benchmark uploads: $pendingBenchmarks", style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow app health reporting", modifier = Modifier.weight(1f))
                        Switch(
                            colors =
                                SwitchDefaults.colors(
                                    checkedThumbColor = DermaGreenDark,
                                    checkedTrackColor = DermaGreenSoft,
                                ),
                            checked = healthEnabled,
                            onCheckedChange = {
                                    enabled ->
                                healthEnabled = enabled
                                telemetryPrefs.edit().putBoolean("health_enabled", enabled).apply()
                                FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(enabled)
                                FirebasePerformance.getInstance().isPerformanceCollectionEnabled = enabled
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BenchmarkStatTile(
    label: String,
    value: String,
    accentBg: Color,
    accentFg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = accentBg,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = DermaTextSecondary,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accentFg,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
