package com.farrelad.dekko.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.telemetry.BenchmarkUpload
import com.farrelad.dekko.ui.components.DermaCard
import com.farrelad.dekko.ui.components.PastelComparisonBar
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.theme.DermaAmberDark
import com.farrelad.dekko.ui.theme.DermaAmberSoft
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaBorder
import com.farrelad.dekko.ui.theme.DermaGreenDark
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaIndigoDark
import com.farrelad.dekko.ui.theme.DermaIndigoSoft
import com.farrelad.dekko.ui.theme.DermaSky
import com.farrelad.dekko.ui.theme.DermaSkySoft
import com.farrelad.dekko.ui.theme.DermaSurfaceSoft
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance
import kotlinx.coroutines.delay
import java.util.Locale

private enum class ComparisonMetric(
    @StringRes val labelRes: Int,
) {
    SENSITIVITY(R.string.metric_sensitivity),
    ROC_AUC(R.string.metric_roc_auc),
    SIZE(R.string.metric_size),
}

@Composable
fun ResearchLabScreen(
    state: DermaScanUiState,
    contentPadding: PaddingValues,
    onSelectModel: (DermaModel) -> Unit,
    onRunBenchmark: () -> Unit,
    onCopied: () -> Unit = {},
    onDownloadModel: (DermaModel) -> Unit = {},
    onCancelDownload: (DermaModel) -> Unit = {},
    onRemoveModel: (DermaModel) -> Unit = {},
    onImportModel: (Uri) -> Unit = {},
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
                    text = stringResource(R.string.lab_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = DermaTextPrimary,
                )
                Text(
                    text = stringResource(R.string.lab_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = DermaTextSecondary,
                )
            }
        }

        // 1. Active Model Selector Cards
        item { ModelSelector(state, onSelectModel, onDownloadModel, onCancelDownload, onRemoveModel, onImportModel) }

        // 2. Visual Model Comparison Card (inspired by design-example-2's pastel bars)
        item {
            DermaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = stringResource(R.string.lab_comparison_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = DermaTextPrimary,
                    )

                    Text(
                        stringResource(R.string.lab_comparison_note),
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
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                ) {
                                    Text(
                                        text = stringResource(metric.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) Color.White else DermaTextSecondary,
                                        maxLines = 1,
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

                    DermaModel.official.forEach { model ->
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
                                text = stringResource(R.string.lab_benchmark_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = DermaTextPrimary,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.lab_benchmark_device_format,
                                        Build.MANUFACTURER,
                                        Build.MODEL,
                                        Runtime.getRuntime().availableProcessors(),
                                    ),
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
                                    stringResource(R.string.lab_benchmark_running)
                                } else {
                                    stringResource(R.string.lab_benchmark_run, state.selectedModel.shortName)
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
                                    label = stringResource(R.string.lab_stat_mean_latency),
                                    value = String.format(Locale.US, "%.2f ms", bm.meanMs),
                                    accentBg = DermaBlueSoft.copy(alpha = 0.6f),
                                    accentFg = DermaBlue,
                                    modifier = Modifier.weight(1f),
                                )
                                BenchmarkStatTile(
                                    label = stringResource(R.string.lab_stat_est_fps),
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
                                    label = stringResource(R.string.lab_stat_p95_latency),
                                    value = String.format(Locale.US, "%.2f ms", bm.p95Ms),
                                    accentBg = DermaIndigoSoft.copy(alpha = 0.7f),
                                    accentFg = DermaIndigoDark,
                                    modifier = Modifier.weight(1f),
                                )
                                BenchmarkStatTile(
                                    label = stringResource(R.string.lab_stat_pc_baseline),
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
                            Text(stringResource(R.string.lab_copy_benchmark_json))
                        }
                    }
                }
            }
        }
        // Optional data sharing settings
        item {
            DermaCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.lab_health_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.lab_health_desc_1),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        stringResource(R.string.lab_health_desc_2),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.lab_upload_benchmarks_toggle), modifier = Modifier.weight(1f))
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
                    Text(
                        stringResource(R.string.lab_pending_uploads_format, pendingBenchmarks),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.lab_allow_health_toggle), modifier = Modifier.weight(1f))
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

@Composable
private fun ModelSelector(
    state: DermaScanUiState,
    onSelectModel: (DermaModel) -> Unit,
    onDownloadModel: (DermaModel) -> Unit,
    onCancelDownload: (DermaModel) -> Unit,
    onRemoveModel: (DermaModel) -> Unit,
    onImportModel: (Uri) -> Unit,
) {
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) onImportModel(uri)
        }
    DermaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.lab_model_selector_title),
                style = MaterialTheme.typography.titleMedium,
                color = DermaTextPrimary,
            )
            Text(
                text = stringResource(R.string.lab_model_selector_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = DermaTextSecondary,
            )

            DermaModel.entries.forEach { model ->
                val isInstalled = model in state.installedModels
                val isSelected = isInstalled && model == state.selectedModel
                val progress = state.downloadProgress[model]
                val (tagRes, tagBg, tagFg) =
                    when (model) {
                        DermaModel.MOBILENET_V3_SMALL -> Triple(R.string.model_tag_fastest, DermaGreenSoft, DermaGreenDark)
                        DermaModel.MOBILENET_V3_LARGE -> Triple(R.string.model_tag_higher_sensitivity, DermaIndigoSoft, DermaIndigoDark)
                        DermaModel.MOBILENET_V2 -> Triple(R.string.model_tag_baseline, DermaSkySoft, DermaSky)
                        DermaModel.CUSTOM -> Triple(R.string.model_tag_unverified, DermaAmberSoft, DermaAmberDark)
                    }

                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(enabled = isInstalled, role = Role.RadioButton) { onSelectModel(model) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) DermaBlueSoft.copy(alpha = 0.55f) else DermaSurfaceSoft,
                    border =
                        BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) DermaBlue else DermaBorder,
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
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
                                        text = if (model.isCustom) stringResource(R.string.model_custom_title) else model.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DermaTextPrimary,
                                    )
                                    Surface(color = tagBg, shape = RoundedCornerShape(50)) {
                                        Text(
                                            text = stringResource(tagRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tagFg,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text =
                                        if (model.isCustom) {
                                            stringResource(R.string.model_custom_subtitle)
                                        } else {
                                            stringResource(
                                                R.string.model_stats_format,
                                                model.sizeMb,
                                                model.testSensitivityPct,
                                                model.testRocAuc,
                                            )
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DermaTextSecondary,
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = stringResource(R.string.model_selected_cd),
                                    tint = DermaBlue,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                                color = DermaBlue,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.model_downloading_format, (progress * 100).toInt()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DermaTextSecondary,
                                )
                                TextButton(onClick = { onCancelDownload(model) }) {
                                    Text(stringResource(R.string.model_action_cancel))
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (model.isCustom) {
                                    OutlinedButton(
                                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                                        enabled = !state.isImportingModel,
                                    ) {
                                        Text(
                                            stringResource(
                                                if (isInstalled) R.string.model_action_replace else R.string.model_action_import,
                                            ),
                                        )
                                    }
                                } else if (!isInstalled) {
                                    Button(onClick = { onDownloadModel(model) }) {
                                        Text(stringResource(R.string.model_action_download, model.sizeMb))
                                    }
                                }
                                if (isInstalled) {
                                    TextButton(onClick = { onRemoveModel(model) }) {
                                        Text(stringResource(R.string.model_action_remove))
                                    }
                                } else if (!model.isCustom) {
                                    Text(
                                        text = stringResource(R.string.model_not_installed),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DermaTextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
