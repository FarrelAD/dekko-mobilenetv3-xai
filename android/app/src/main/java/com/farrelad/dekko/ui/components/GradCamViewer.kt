package com.farrelad.dekko.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.CamRenderer
import com.farrelad.dekko.ml.InferenceResult
import com.farrelad.dekko.ui.state.CamViewMode
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaIndigo
import com.farrelad.dekko.ui.theme.DermaIndigoDark
import com.farrelad.dekko.ui.theme.DermaIndigoSoft
import com.farrelad.dekko.ui.theme.DermaSurfaceSoft
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary
import kotlin.math.roundToInt

@Composable
fun GradCamViewer(
    result: InferenceResult,
    viewMode: CamViewMode,
    overlayAlpha: Float,
    onViewModeChange: (CamViewMode) -> Unit,
    onAlphaChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dynamicOverlay =
        remember(result, overlayAlpha) {
            CamRenderer.createOverlayBitmap(result.roiBitmap, result.cam7x7, overlayAlpha)
        }

    DermaCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = DermaIndigoSoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = DermaIndigo,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.cam_viewer_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = DermaTextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.cam_viewer_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = DermaTextSecondary,
                    )
                }
            }

            // Pastel pill tabs (inspired by design-example-2)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DermaSurfaceSoft)
                        .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CamViewMode.entries.forEach { mode ->
                    val isSelected = mode == viewMode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) DermaIndigoSoft else Color.Transparent)
                                .clickable(role = Role.Tab) { onViewModeChange(mode) }
                                .semantics { selected = isSelected }
                                .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(mode.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) DermaIndigoDark else DermaTextSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Image Display Area
            Crossfade(
                targetState = viewMode,
                animationSpec = tween(220),
                label = "camViewCrossfade",
            ) { mode ->
                when (mode) {
                    CamViewMode.OVERLAY -> {
                        Image(
                            bitmap = dynamicOverlay.asImageBitmap(),
                            contentDescription = stringResource(R.string.cam_overlay_cd),
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.08f)
                                    .clip(RoundedCornerShape(20.dp)),
                        )
                    }

                    CamViewMode.ORIGINAL -> {
                        Image(
                            bitmap = result.roiBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.cam_original_cd),
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.08f)
                                    .clip(RoundedCornerShape(20.dp)),
                        )
                    }

                    CamViewMode.SIDE_BY_SIDE -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Image(
                                    bitmap = result.roiBitmap.asImageBitmap(),
                                    contentDescription = stringResource(R.string.cam_side_original_cd),
                                    contentScale = ContentScale.Crop,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(16.dp)),
                                )
                                Text(
                                    text = stringResource(R.string.cam_side_original_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DermaTextSecondary,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Image(
                                    bitmap = dynamicOverlay.asImageBitmap(),
                                    contentDescription = stringResource(R.string.cam_side_focus_cd),
                                    contentScale = ContentScale.Crop,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(16.dp)),
                                )
                                Text(
                                    text = stringResource(R.string.cam_side_focus_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DermaIndigoDark,
                                )
                            }
                        }
                    }
                }
            }

            // Plain-language Heat Scale Legend
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors =
                                        listOf(
                                            Color(0xFF1D4ED8),
                                            Color(0xFF06B6D4),
                                            Color(0xFF84CC16),
                                            Color(0xFFFACC15),
                                            Color(0xFFEF4444),
                                        ),
                                ),
                            ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.cam_legend_low),
                        style = MaterialTheme.typography.labelSmall,
                        color = DermaTextSecondary,
                    )
                    Text(
                        text = stringResource(R.string.cam_legend_high),
                        style = MaterialTheme.typography.labelSmall,
                        color = DermaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = stringResource(R.string.cam_legend_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = DermaTextSecondary,
                )
            }

            // Heatmap Opacity Control (only when heatmap is visible)
            if (viewMode != CamViewMode.ORIGINAL) {
                val opacityDescription = stringResource(R.string.cam_opacity_cd)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.cam_opacity_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = DermaTextSecondary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Slider(
                        value = overlayAlpha,
                        onValueChange = onAlphaChange,
                        valueRange = 0f..0.9f,
                        colors =
                            SliderDefaults.colors(
                                thumbColor = DermaBlue,
                                activeTrackColor = DermaBlue,
                                inactiveTrackColor = DermaSurfaceSoft,
                            ),
                        modifier = Modifier.weight(1f).semantics { contentDescription = opacityDescription },
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${(overlayAlpha * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = DermaTextPrimary,
                    )
                }
            }
        }
    }
}
