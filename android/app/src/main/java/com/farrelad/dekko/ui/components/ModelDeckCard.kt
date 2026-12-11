package com.farrelad.dekko.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ui.theme.DermaAmberDark
import com.farrelad.dekko.ui.theme.DermaAmberSoft
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueDeep
import com.farrelad.dekko.ui.theme.DermaBlueLight
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaBorder
import com.farrelad.dekko.ui.theme.DermaGreenDark
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaSurface
import com.farrelad.dekko.ui.theme.DermaSurfaceSoft
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary
import java.util.Locale

private data class ModelCardPalette(
    val heroStart: Color,
    val heroEnd: Color,
    val heroInk: Color,
    val tagBg: Color,
    val tagFg: Color,
    val tagRes: Int,
)

private fun paletteFor(model: DermaModel): ModelCardPalette =
    when (model) {
        DermaModel.MOBILENET_V3_SMALL ->
            ModelCardPalette(
                heroStart = DermaBlueLight,
                heroEnd = DermaBlue,
                heroInk = DermaSurface,
                tagBg = DermaGreenSoft,
                tagFg = DermaGreenDark,
                tagRes = R.string.model_tag_fastest,
            )
        DermaModel.MOBILENET_V3_LARGE ->
            ModelCardPalette(
                heroStart = DermaBlue,
                heroEnd = DermaBlueDeep,
                heroInk = DermaSurface,
                tagBg = DermaBlueSoft,
                tagFg = DermaBlueDeep,
                tagRes = R.string.model_tag_higher_sensitivity,
            )
        DermaModel.MOBILENET_V2 ->
            ModelCardPalette(
                heroStart = DermaBlueSoft,
                heroEnd = DermaSurfaceSoft,
                heroInk = DermaBlueDeep,
                tagBg = DermaSurfaceSoft,
                tagFg = DermaTextPrimary,
                tagRes = R.string.model_tag_baseline,
            )
        DermaModel.CUSTOM ->
            ModelCardPalette(
                heroStart = DermaSurfaceSoft,
                heroEnd = DermaAmberSoft,
                heroInk = DermaAmberDark,
                tagBg = DermaAmberSoft,
                tagFg = DermaAmberDark,
                tagRes = R.string.model_tag_unverified,
            )
    }

@Composable
fun ModelDeckCard(
    model: DermaModel,
    isInstalled: Boolean,
    isSelected: Boolean,
    downloadProgress: Float?,
    canRemove: Boolean,
    isImporting: Boolean,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRemove: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = paletteFor(model)
    val border =
        BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) DermaBlue else DermaBorder,
        )

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .selectable(selected = isSelected, enabled = isInstalled, role = Role.RadioButton, onClick = onSelect),
        shape = RoundedCornerShape(28.dp),
        color = DermaSurface,
        border = border,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ModelCardHero(
                model = model,
                palette = palette,
                isInstalled = isInstalled,
                isSelected = isSelected,
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ModelCardHeaderText(model = model)
                if (!model.isCustom) {
                    ModelSpecGrid(model = model)
                }
                ModelCardActions(
                    model = model,
                    isInstalled = isInstalled,
                    isSelected = isSelected,
                    downloadProgress = downloadProgress,
                    canRemove = canRemove,
                    isImporting = isImporting,
                    onSelect = onSelect,
                    onDownload = onDownload,
                    onCancelDownload = onCancelDownload,
                    onRemove = onRemove,
                    onImport = onImport,
                )
            }
        }
    }
}

@Composable
private fun ModelCardHero(
    model: DermaModel,
    palette: ModelCardPalette,
    isInstalled: Boolean,
    isSelected: Boolean,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(164.dp)
                .background(Brush.linearGradient(listOf(palette.heroStart, palette.heroEnd)))
                .padding(16.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (model) {
                DermaModel.MOBILENET_V3_SMALL -> drawSpeedRings(palette.heroInk)
                DermaModel.MOBILENET_V3_LARGE -> drawNeuralRadar(palette.heroInk)
                DermaModel.MOBILENET_V2 -> drawBaselineGrid(palette.heroInk)
                DermaModel.CUSTOM -> drawCustomBlueprint(palette.heroInk)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(color = palette.tagBg, shape = RoundedCornerShape(50)) {
                Text(
                    text = stringResource(palette.tagRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.tagFg,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            if (isSelected) {
                Surface(color = DermaSurface, shape = RoundedCornerShape(50)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.model_selected_cd),
                            tint = DermaBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.models_selected),
                            style = MaterialTheme.typography.labelSmall,
                            color = DermaBlue,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else if (isInstalled) {
                Surface(color = DermaSurface.copy(alpha = 0.9f), shape = RoundedCornerShape(50)) {
                    Text(
                        text = stringResource(R.string.models_installed),
                        style = MaterialTheme.typography.labelSmall,
                        color = DermaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelCardHeaderText(model: DermaModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = if (model.isCustom) stringResource(R.string.model_custom_title) else model.displayName,
            style = MaterialTheme.typography.titleLarge,
            color = DermaTextPrimary,
        )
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
}

@Composable
private fun ModelSpecGrid(model: DermaModel) {
    // Normalize speed inversely (1.0 ms -> ~1.0, 4.0 ms -> ~0.25) so faster models fill more of the power bar.
    val speedScore = (1f - ((model.pcCpuMs.toFloat() - 1.0f) / 3.0f)).coerceIn(0.25f, 1f)
    val sensitivityScore = (model.testSensitivityPct.toFloat() / 100f).coerceIn(0f, 1f)
    val aucScore = model.testRocAuc.toFloat().coerceIn(0f, 1f)
    val sizeScore = (1f - (model.sizeMb.toFloat() / 14f)).coerceIn(0.2f, 1f)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(DermaSurfaceSoft)
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ModelSpecBar(
            label = stringResource(R.string.model_spec_sensitivity),
            valueText = String.format(Locale.US, "%.1f%%", model.testSensitivityPct),
            fraction = sensitivityScore,
        )
        ModelSpecBar(
            label = stringResource(R.string.model_spec_roc_auc),
            valueText = String.format(Locale.US, "%.3f", model.testRocAuc),
            fraction = aucScore,
        )
        ModelSpecBar(
            label = stringResource(R.string.model_spec_speed),
            valueText = String.format(Locale.US, "%.2f ms", model.pcCpuMs),
            fraction = speedScore,
        )
        ModelSpecBar(
            label = stringResource(R.string.model_spec_size),
            valueText = String.format(Locale.US, "%.2f MB", model.sizeMb),
            fraction = sizeScore,
        )
    }
}

@Composable
private fun ModelSpecBar(
    label: String,
    valueText: String,
    fraction: Float,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = DermaTextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = DermaTextPrimary, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(DermaBorder),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(DermaBlue),
            )
        }
    }
}

@Composable
private fun ModelCardActions(
    model: DermaModel,
    isInstalled: Boolean,
    isSelected: Boolean,
    downloadProgress: Float?,
    canRemove: Boolean,
    isImporting: Boolean,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRemove: () -> Unit,
    onImport: () -> Unit,
) {
    if (downloadProgress != null) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LinearProgressIndicator(
                progress = { downloadProgress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                color = DermaBlue,
                trackColor = DermaBlueSoft,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.model_downloading_format, (downloadProgress * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = DermaTextSecondary,
                )
                TextButton(onClick = onCancelDownload) {
                    Text(stringResource(R.string.model_action_cancel))
                }
            }
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            model.isCustom -> {
                OutlinedButton(
                    onClick = onImport,
                    enabled = !isImporting,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (isInstalled) R.string.model_action_replace else R.string.model_action_import))
                }
            }
            !isInstalled -> {
                Button(
                    onClick = onDownload,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DermaBlue, contentColor = DermaSurface),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.model_action_download, model.sizeMb))
                }
            }
            !isSelected -> {
                Button(
                    onClick = onSelect,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DermaBlue, contentColor = DermaSurface),
                ) {
                    Text(stringResource(R.string.model_action_use))
                }
            }
            else -> {
                Surface(
                    color = DermaBlueSoft,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.models_selected),
                            style = MaterialTheme.typography.labelLarge,
                            color = DermaBlueDeep,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (isInstalled && canRemove) {
            TextButton(onClick = onRemove) {
                Text(stringResource(R.string.model_action_remove))
            }
        }
    }
}

private fun DrawScope.drawSpeedRings(ink: Color) {
    val center = Offset(size.width * 0.62f, size.height * 0.58f)
    listOf(0.18f, 0.30f, 0.44f, 0.58f).forEachIndexed { idx, factor ->
        drawArc(
            color = ink.copy(alpha = 0.22f - idx * 0.03f),
            startAngle = -35f + idx * 14f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(center.x - size.minDimension * factor, center.y - size.minDimension * factor),
            size = Size(size.minDimension * factor * 2f, size.minDimension * factor * 2f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
        )
    }
    drawCircle(color = ink.copy(alpha = 0.3f), radius = 14.dp.toPx(), center = center)
}

private fun DrawScope.drawNeuralRadar(ink: Color) {
    val center = Offset(size.width * 0.58f, size.height * 0.56f)
    listOf(0.20f, 0.36f, 0.52f).forEach { factor ->
        drawCircle(
            color = ink.copy(alpha = 0.16f),
            radius = size.minDimension * factor,
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
    val nodes =
        listOf(
            Offset(center.x - 42.dp.toPx(), center.y - 26.dp.toPx()),
            Offset(center.x + 48.dp.toPx(), center.y - 18.dp.toPx()),
            Offset(center.x - 16.dp.toPx(), center.y + 38.dp.toPx()),
            Offset(center.x + 34.dp.toPx(), center.y + 32.dp.toPx()),
        )
    nodes.forEach { node ->
        drawLine(ink.copy(alpha = 0.24f), center, node, strokeWidth = 2.dp.toPx())
        drawCircle(ink.copy(alpha = 0.36f), radius = 7.dp.toPx(), center = node)
    }
    drawCircle(ink.copy(alpha = 0.4f), radius = 12.dp.toPx(), center = center)
}

private fun DrawScope.drawBaselineGrid(ink: Color) {
    val startX = size.width * 0.35f
    val startY = size.height * 0.25f
    val cell = 24.dp.toPx()
    val gap = 8.dp.toPx()
    for (row in 0..2) {
        for (col in 0..3) {
            val alpha = if ((row + col) % 2 == 0) 0.18f else 0.09f
            drawRoundRect(
                color = ink.copy(alpha = alpha),
                topLeft = Offset(startX + col * (cell + gap), startY + row * (cell + gap)),
                size = Size(cell, cell),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )
        }
    }
}

private fun DrawScope.drawCustomBlueprint(ink: Color) {
    val center = Offset(size.width * 0.55f, size.height * 0.56f)
    val r = size.minDimension * 0.34f
    val diamond =
        Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x + r, center.y)
            lineTo(center.x, center.y + r)
            lineTo(center.x - r, center.y)
            close()
        }
    drawPath(
        path = diamond,
        color = ink.copy(alpha = 0.28f),
        style =
            Stroke(
                width = 2.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
            ),
    )
    drawCircle(color = ink.copy(alpha = 0.24f), radius = 10.dp.toPx(), center = center)
}
