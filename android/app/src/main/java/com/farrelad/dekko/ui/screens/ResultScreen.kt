package com.farrelad.dekko.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.groundTruthLabelRes
import com.farrelad.dekko.ui.components.DermaCard
import com.farrelad.dekko.ui.components.DermaMascot
import com.farrelad.dekko.ui.components.GradCamViewer
import com.farrelad.dekko.ui.components.ResearchDisclaimerPill
import com.farrelad.dekko.ui.state.CamViewMode
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaBorder
import com.farrelad.dekko.ui.theme.DermaCoralDark
import com.farrelad.dekko.ui.theme.DermaCoralSoft
import com.farrelad.dekko.ui.theme.DermaGreenDark
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaSurfaceSoft
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary
import java.util.Locale

@Composable
fun ResultScreen(
    state: DermaScanUiState,
    contentPadding: PaddingValues,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onTryFirstSample: () -> Unit,
    onBack: () -> Unit = {},
    onOpenLab: () -> Unit,
    onOpenDisclaimer: () -> Unit,
    onViewModeChange: (CamViewMode) -> Unit,
    onAlphaChange: (Float) -> Unit,
) {
    var showTechDetails by rememberSaveable { mutableStateOf(false) }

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
        item {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.result_back_to_home),
                    tint = DermaBlue,
                )
            }
        }

        // Screen Title
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.result_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = DermaTextPrimary,
                    )
                    Text(
                        text = state.sourceTitle?.asString() ?: stringResource(R.string.result_no_image_yet),
                        style = MaterialTheme.typography.bodySmall,
                        color = DermaTextSecondary,
                    )
                }

                Surface(
                    onClick = onOpenLab,
                    color = DermaBlueSoft,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = state.selectedModel.shortName,
                        style = MaterialTheme.typography.labelMedium,
                        color = DermaBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        if (state.isAnalyzing) {
            item {
                DermaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        state.currentBitmap?.let { bitmap ->
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.result_selected_image_cd),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)),
                            )
                        }
                        Text(
                            text = stringResource(R.string.result_analyzing_msg),
                            style = MaterialTheme.typography.titleSmall,
                            color = DermaTextPrimary,
                        )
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
                }
            }
        }

        val res = state.result
        if (res == null && !state.isAnalyzing) {
            // Friendly Empty State
            item {
                DermaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        DermaMascot(modifier = Modifier.size(100.dp), pose = R.drawable.dermascan_curious)
                        Text(
                            text = stringResource(R.string.result_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = DermaTextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.result_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = DermaTextSecondary,
                            textAlign = TextAlign.Center,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = onTakePhoto,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = DermaBlue),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(48.dp),
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.result_btn_camera))
                            }
                            OutlinedButton(
                                onClick = onPickGallery,
                                shape = RoundedCornerShape(16.dp),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(48.dp),
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.result_btn_gallery))
                            }
                        }

                        OutlinedButton(
                            onClick = onTryFirstSample,
                            shape = RoundedCornerShape(16.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                        ) {
                            Text(stringResource(R.string.result_btn_try_demo))
                        }
                    }
                }
            }
        } else if (res != null && !state.isAnalyzing) {
            val isMalignant = res.predictedLabel.equals("Malignant", ignoreCase = true)
            val statusBg = if (isMalignant) DermaCoralSoft else DermaGreenSoft
            val statusFg = if (isMalignant) DermaCoralDark else DermaGreenDark
            val statusIcon = Icons.Outlined.WarningAmber
            val statusHeadlineRes =
                if (isMalignant) R.string.result_headline_malignant else R.string.result_headline_benign
            val guidanceTextRes =
                if (isMalignant) R.string.result_guidance_malignant else R.string.result_guidance_benign

            item { AnalyzedImageCard(res) }

            // 1. Screening Summary Card with Confidence Ring
            item {
                DermaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Surface(
                            color = statusBg,
                            shape = RoundedCornerShape(50),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = null,
                                    tint = statusFg,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(statusHeadlineRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = statusFg,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Surface(
                            color = DermaSurfaceSoft,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(guidanceTextRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = DermaTextSecondary,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                        Text(
                            text =
                                stringResource(
                                    R.string.result_malignant_score_format,
                                    String.format(Locale.US, "%.1f%%", res.pMalignant * 100f),
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = DermaTextSecondary,
                        )
                    }
                }
            }

            // 2. Interactive Grad-CAM XAI Viewer
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.result_where_focused_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.result_where_focused_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = DermaTextSecondary,
                    )
                    GradCamViewer(
                        result = res,
                        viewMode = state.camViewMode,
                        overlayAlpha = state.overlayAlpha,
                        onViewModeChange = onViewModeChange,
                        onAlphaChange = onAlphaChange,
                    )
                }
            }

            // 3. Quick Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onTakePhoto,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DermaBlue),
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(50.dp),
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.result_btn_new_scan))
                    }
                    OutlinedButton(
                        onClick = onOpenLab,
                        shape = RoundedCornerShape(16.dp),
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(50.dp),
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.result_btn_switch_model))
                    }
                }
            }

            // 4. Progressive Disclosure: Collapsible Technical Details (for thesis / Q&A)
            item {
                DermaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { showTechDetails = !showTechDetails },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                color = DermaSurfaceSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Science,
                                        contentDescription = null,
                                        tint = DermaBlue,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.result_tech_details_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DermaTextPrimary,
                                )
                                Text(
                                    text =
                                        stringResource(
                                            if (showTechDetails) {
                                                R.string.result_tech_details_hide
                                            } else {
                                                R.string.result_tech_details_show
                                            },
                                        ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DermaTextSecondary,
                                )
                            }
                        }

                        Icon(
                            imageVector = if (showTechDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription =
                                stringResource(
                                    if (showTechDetails) {
                                        R.string.result_tech_details_collapse_cd
                                    } else {
                                        R.string.result_tech_details_expand_cd
                                    },
                                ),
                            tint = DermaTextSecondary,
                        )
                    }

                    AnimatedVisibility(visible = showTechDetails) {
                        Column(
                            modifier = Modifier.padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HorizontalDivider(color = DermaBorder)
                            TechMetricRow(
                                stringResource(R.string.result_tech_model),
                                if (res.model.isCustom) {
                                    "${res.model.displayName} (${stringResource(R.string.model_tag_unverified)})"
                                } else {
                                    "${res.model.displayName} (${res.model.sizeMb} MB)"
                                },
                            )
                            if (res.model.isCustom) {
                                Text(
                                    stringResource(R.string.model_unverified_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DermaCoralDark,
                                )
                            }
                            TechMetricRow(
                                stringResource(R.string.result_tech_p_malignant),
                                String.format(Locale.US, "%.2f%%", res.pMalignant * 100f),
                            )
                            TechMetricRow(stringResource(R.string.result_tech_raw_logit), String.format(Locale.US, "%.4f", res.logit))
                            state.sourceGroundTruth?.let { gt ->
                                TechMetricRow(
                                    stringResource(R.string.result_tech_ground_truth),
                                    stringResource(groundTruthLabelRes(gt)),
                                )
                            }
                            TechMetricRow(
                                stringResource(R.string.result_tech_onnx_inference),
                                String.format(Locale.US, "%.2f ms", res.inferenceMs),
                            )
                            TechMetricRow(
                                stringResource(R.string.result_tech_gradcam_render),
                                String.format(Locale.US, "%.2f ms", res.camRenderMs),
                            )
                            TechMetricRow(
                                stringResource(R.string.result_tech_preprocess_total),
                                String.format(Locale.US, "%.2f ms / %.2f ms", res.preprocessMs, res.totalMs),
                            )
                        }
                    }
                }
            }

            // 5. Disclaimer
            item {
                ResearchDisclaimerPill(onClick = onOpenDisclaimer)
            }
        }
    }
}

@Composable
private fun TechMetricRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DermaTextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = DermaTextPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AnalyzedImageCard(res: com.farrelad.dekko.ml.InferenceResult) {
    DermaCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.result_image_analyzed_title),
                style = MaterialTheme.typography.titleMedium,
                color = DermaTextPrimary,
            )
            Image(
                bitmap = res.roiBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.result_image_analyzed_cd),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)).background(DermaSurfaceSoft),
            )
            Text(
                stringResource(R.string.result_image_analyzed_note),
                style = MaterialTheme.typography.bodySmall,
                color = DermaTextSecondary,
            )
        }
    }
}
