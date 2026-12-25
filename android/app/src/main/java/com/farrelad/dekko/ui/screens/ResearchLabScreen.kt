package com.farrelad.dekko.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BenchmarkSummary
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ui.components.DermaCard
import com.farrelad.dekko.ui.components.PastelComparisonBar
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.theme.DermaAmberDark
import com.farrelad.dekko.ui.theme.DermaAmberSoft
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueDeep
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaBorder
import com.farrelad.dekko.ui.theme.DermaGreenDark
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaSurfaceSoft
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary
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
    onExportJson: (BenchmarkSummary) -> Unit = {},
    onExportPng: (BenchmarkSummary) -> Unit = {},
    onDownloadModel: (DermaModel) -> Unit = {},
    onCancelDownload: (DermaModel) -> Unit = {},
    onRemoveModel: (DermaModel) -> Unit = {},
    onImportModel: (Uri) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current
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
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.models_back), tint = DermaBlue)
            }
        }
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
        item { ModelSelector(state, onSelectModel, onDownloadModel, onCancelDownload, onRemoveModel, onImportModel, customOnly = true) }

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
                                    imageVector = Icons.Rounded.Speed,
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
                        Icon(Icons.Rounded.Memory, contentDescription = null, modifier = Modifier.size(18.dp))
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
                                    accentBg = DermaBlueSoft,
                                    accentFg = DermaBlueDeep,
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
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.lab_copy_benchmark_json))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onExportJson(bm) },
                                shape = RoundedCornerShape(14.dp),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.lab_export_benchmark_json))
                            }
                            OutlinedButton(
                                onClick = { onExportPng(bm) },
                                shape = RoundedCornerShape(14.dp),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.lab_export_benchmark_png))
                            }
                        }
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
internal fun ModelSelector(
    state: DermaScanUiState,
    onSelectModel: (DermaModel) -> Unit,
    onDownloadModel: (DermaModel) -> Unit,
    onCancelDownload: (DermaModel) -> Unit,
    onRemoveModel: (DermaModel) -> Unit,
    onImportModel: (Uri) -> Unit,
    customOnly: Boolean = false,
) {
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) onImportModel(uri)
        }
    DermaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(if (customOnly) R.string.model_custom_title else R.string.models_gallery_title),
                style = MaterialTheme.typography.titleMedium,
                color = DermaTextPrimary,
            )
            Text(
                text = stringResource(if (customOnly) R.string.models_custom_intro else R.string.models_gallery_intro),
                style = MaterialTheme.typography.bodySmall,
                color = DermaTextSecondary,
            )

            (if (customOnly) listOf(DermaModel.CUSTOM) else DermaModel.official).forEach { model ->
                val isInstalled = model in state.installedModels
                val isSelected = isInstalled && model == state.selectedModel
                val progress = state.downloadProgress[model]
                val (tagRes, tagBg, tagFg) =
                    when (model) {
                        DermaModel.MOBILENET_V3_SMALL -> Triple(R.string.model_tag_fastest, DermaGreenSoft, DermaGreenDark)
                        DermaModel.MOBILENET_V3_LARGE -> Triple(R.string.model_tag_higher_sensitivity, DermaBlueSoft, DermaBlueDeep)
                        DermaModel.MOBILENET_V2 -> Triple(R.string.model_tag_baseline, DermaSurfaceSoft, DermaTextPrimary)
                        DermaModel.CUSTOM -> Triple(R.string.model_tag_unverified, DermaAmberSoft, DermaAmberDark)
                    }

                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .selectable(selected = isSelected, enabled = isInstalled, role = Role.RadioButton) { onSelectModel(model) },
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
                            if (!model.isCustom) {
                                Surface(
                                    color = tagBg,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.padding(end = 12.dp).size(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector =
                                                when (model) {
                                                    DermaModel.MOBILENET_V3_SMALL -> Icons.Rounded.Eco
                                                    DermaModel.MOBILENET_V3_LARGE -> Icons.Rounded.LocalFlorist
                                                    else -> Icons.Rounded.Spa
                                                },
                                            contentDescription = null,
                                            tint = tagFg,
                                        )
                                    }
                                }
                            }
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
                                    if (model.isCustom) {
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
                                }
                                Text(
                                    text =
                                        if (model.isCustom) {
                                            stringResource(R.string.model_custom_subtitle)
                                        } else {
                                            stringResource(
                                                when (model) {
                                                    DermaModel.MOBILENET_V3_SMALL -> R.string.models_small_description
                                                    DermaModel.MOBILENET_V3_LARGE -> R.string.models_large_description
                                                    else -> R.string.models_v2_description
                                                },
                                                model.sizeMb,
                                            )
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DermaTextSecondary,
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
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
                            if (isInstalled) {
                                Text(
                                    stringResource(if (isSelected) R.string.models_selected else R.string.models_installed),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DermaBlue,
                                )
                            }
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
