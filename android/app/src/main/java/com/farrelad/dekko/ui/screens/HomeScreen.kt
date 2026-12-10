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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ml.BUNDLED_SAMPLES
import com.farrelad.dekko.ui.components.DermaMascot
import com.farrelad.dekko.ui.components.DermaWordmark
import com.farrelad.dekko.ui.components.ResearchDisclaimerPill
import com.farrelad.dekko.ui.components.SampleThumbnailCard
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.theme.DermaBackground
import com.farrelad.dekko.ui.theme.DermaBlue
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaMintSoft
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
                TextButton(onClick = onOpenDisclaimer) { Text("About") }
            }
        }
        item {
            Surface(color = DermaBlue, shape = RoundedCornerShape(30.dp)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("PRIVATE, ON-DEVICE SKIN CHECK", style = MaterialTheme.typography.labelSmall, color = DermaMintSoft)
                            Spacer(Modifier.height(10.dp))
                            Text("Explore a skin image", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        }
                        DermaMascot(Modifier.size(92.dp), pose = R.drawable.dermascan_presenting)
                    }
                    Text(
                        "See how a research model looks at an image. Your result is not a diagnosis.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                    Text(
                        "The model was trained on dermoscopic images; ordinary photos may not be suitable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                    )
                    Button(
                        onClick = onTakePhoto,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DermaMintSoft, contentColor = DermaTextPrimary),
                    ) {
                        Text("Take a photo")
                    }
                    OutlinedButton(
                        onClick = onPickGallery,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) {
                        Text("Choose an image")
                    }
                }
            }
        }
        item { ResearchDisclaimerPill(onClick = onOpenDisclaimer) }
        if (state.result != null || state.isAnalyzing) {
            item {
                Surface(onClick = onOpenResult, color = DermaGreenSoft, shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (state.isAnalyzing) "Analysis in progress" else "View last result",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            if (state.sourceTitle.isNotEmpty()) state.sourceTitle else "Return to your analysis",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Try an example", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Explore dermoscopic images from the research dataset.",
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
                        title = sample.name,
                        groundTruth = sample.label,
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
            Surface(
                onClick = onOpenAbcdeGuide,
                color = DermaGreenSoft,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("Get to know your skin", style = MaterialTheme.typography.titleLarge)
                    Text("Explore the ABCDE guide  →", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onOpenOnboarding) { Text("How it works") }
                TextButton(onClick = onOpenModels) { Text("Research tools") }
            }
        }
    }
}
