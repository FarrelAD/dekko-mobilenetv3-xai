package com.farrelad.dekko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ui.components.DermaMascot
import com.farrelad.dekko.ui.components.DermaWordmark
import com.farrelad.dekko.ui.components.LanguageTogglePill
import com.farrelad.dekko.ui.components.ResearchDisclaimerPill
import com.farrelad.dekko.ui.components.SampleThumbnailCard
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.theme.DermaAmberDark
import com.farrelad.dekko.ui.theme.DermaAmberSoft
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaBlueSoft
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaSurface
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary

@Composable
fun HomeScreen(
    state: DermaScanUiState,
    contentPadding: PaddingValues,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onSelectSample: (Int) -> Unit,
    onOpenModels: () -> Unit,
    onOpenLearn: () -> Unit = {},
    onOpenResult: () -> Unit = {},
    onOpenAbcdeGuide: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenDisclaimer: () -> Unit,
) {
    val config = LocalConfiguration.current
    val gutter = maxOf(20, (config.screenWidthDp - 720) / 2).dp
    val sampleColumns = if (config.screenWidthDp < 360 || config.fontScale >= 1.3f) 1 else 2
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(DermaBackground),
        contentPadding =
            PaddingValues(
                start = gutter,
                end = gutter,
                top = contentPadding.calculateTopPadding() + 20.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                DermaWordmark()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LanguageTogglePill()
                    IconButton(onClick = onOpenDisclaimer) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.home_about),
                            tint = DermaBlue,
                        )
                    }
                }
            }
        }
        item {
            Surface(color = DermaBlueSoft, shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.home_hero_eyebrow),
                                style = MaterialTheme.typography.labelSmall,
                                color = DermaBlue,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.home_hero_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = DermaTextPrimary,
                            )
                        }
                        DermaMascot(Modifier.size(92.dp), pose = R.drawable.dermascan_presenting)
                    }
                    Text(
                        stringResource(R.string.home_hero_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = DermaTextSecondary,
                    )
                    Text(
                        stringResource(R.string.home_hero_dermoscopic_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = DermaTextSecondary,
                    )
                    Button(
                        onClick = onTakePhoto,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DermaBlue, contentColor = DermaSurface),
                    ) {
                        Text(stringResource(R.string.home_btn_take_photo))
                    }
                    OutlinedButton(
                        onClick = onPickGallery,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DermaBlue),
                    ) {
                        Text(stringResource(R.string.home_btn_choose_image))
                    }
                }
            }
        }
        item { ResearchDisclaimerPill(onClick = onOpenDisclaimer) }
        if (state.installedModels.isEmpty()) {
            item {
                Surface(onClick = onOpenModels, color = DermaAmberSoft, shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.home_no_model_title), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.home_no_model_body), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(R.string.home_no_model_cta),
                            style = MaterialTheme.typography.labelLarge,
                            color = DermaAmberDark,
                        )
                    }
                }
            }
        }
        if (state.result != null || state.isAnalyzing) {
            item {
                Surface(onClick = onOpenResult, color = DermaGreenSoft, shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(
                                if (state.isAnalyzing) R.string.home_banner_analyzing else R.string.home_banner_last_result,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            state.sourceTitle?.asString() ?: stringResource(R.string.home_banner_return),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        item {
            HomeShortcutCard(
                title = stringResource(R.string.home_learn_title),
                subtitle = stringResource(R.string.home_learn_body),
                color = DermaGreenSoft,
                onClick = onOpenLearn,
            )
        }
        item {
            HomeShortcutCard(
                title = stringResource(R.string.home_models_title),
                subtitle = stringResource(R.string.home_models_body),
                color = DermaSurface,
                onClick = onOpenModels,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.home_samples_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.home_samples_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = DermaTextSecondary,
                )
            }
        }
        items((BUNDLED_SAMPLES.size + sampleColumns - 1) / sampleColumns) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                for (index in row * sampleColumns until minOf(row * sampleColumns + sampleColumns, BUNDLED_SAMPLES.size)) {
                    val sample = BUNDLED_SAMPLES[index]
                    SampleThumbnailCard(
                        bitmap =
                            state.sampleThumbnails.getOrNull(
                                index,
                            ),
                        title = stringResource(sample.nameRes),
                        groundTruth = stringResource(sample.labelRes),
                        isMalignant = sample.label.equals("Malignant", ignoreCase = true),
                        isSelected = state.selectedSampleIdx == index,
                        onClick = {
                            onSelectSample(index)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        item {
            HomeShortcutCard(
                title = stringResource(R.string.home_abcde_title),
                subtitle = stringResource(R.string.home_abcde_subtitle),
                color = DermaGreenSoft,
                onClick = onOpenAbcdeGuide,
            )
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onOpenOnboarding) { Text(stringResource(R.string.home_link_how_it_works)) }
                TextButton(onClick = onOpenModels) { Text(stringResource(R.string.home_link_research_tools)) }
            }
        }
    }
}

@Composable
private fun HomeShortcutCard(
    title: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, color = color, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = DermaBlue)
        }
    }
}
