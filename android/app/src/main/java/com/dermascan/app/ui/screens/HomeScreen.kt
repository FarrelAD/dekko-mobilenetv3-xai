package com.dermascan.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dermascan.app.ml.BUNDLED_SAMPLES
import com.dermascan.app.ui.components.HeroQuickAction
import com.dermascan.app.ui.components.ResearchDisclaimerPill
import com.dermascan.app.ui.components.SampleThumbnailCard
import com.dermascan.app.ui.state.DermaScanUiState
import com.dermascan.app.ui.theme.DermaBackground
import com.dermascan.app.ui.theme.DermaBlue
import com.dermascan.app.ui.theme.DermaBlueLight
import com.dermascan.app.ui.theme.DermaGreen
import com.dermascan.app.ui.theme.DermaGreenDark
import com.dermascan.app.ui.theme.DermaGreenSoft
import com.dermascan.app.ui.theme.DermaIndigo
import com.dermascan.app.ui.theme.DermaIndigoDark
import com.dermascan.app.ui.theme.DermaIndigoSoft
import com.dermascan.app.ui.theme.DermaMintSoft
import com.dermascan.app.ui.theme.DermaSurface
import com.dermascan.app.ui.theme.DermaTextPrimary
import com.dermascan.app.ui.theme.DermaTextSecondary

@Composable
fun HomeScreen(
    state: DermaScanUiState,
    contentPadding: PaddingValues,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    onSelectSample: (Int) -> Unit,
    onOpenModels: () -> Unit,
    onOpenAbcdeGuide: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenDisclaimer: () -> Unit,
) {
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DermaBackground),
        contentPadding =
            PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = contentPadding.calculateTopPadding() + 14.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Friendly Greeting Header (inspired by design-example-2)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "DermaScan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = DermaTextPrimary,
                    )
                    Text(
                        text = "On-Device Skin Screening AI",
                        style = MaterialTheme.typography.bodySmall,
                        color = DermaTextSecondary,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = DermaGreenSoft,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(DermaGreen),
                            )
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = DermaGreenDark,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenDisclaimer,
                        shape = CircleShape,
                        color = DermaSurface,
                        shadowElevation = 1.dp,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Research disclaimer and app info",
                                tint = DermaTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Signature Vibrant Blue Hero Card (directly inspired by design-example-1)
        item {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(DermaBlueLight, DermaBlue),
                            ),
                        )
                        .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Ready to Screen",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                            Text(
                                text = "Check a Skin Spot",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                            )
                            Text(
                                text = "Instant result + visual AI explanation",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }

                        Surface(
                            onClick = onOpenModels,
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = state.selectedModel.shortName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    // 4 crisp white squircle quick actions (design-example-1 signature row)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        HeroQuickAction(
                            icon = Icons.Outlined.CameraAlt,
                            label = "Camera",
                            onClick = onTakePhoto,
                            modifier = Modifier.weight(1f),
                        )
                        HeroQuickAction(
                            icon = Icons.Outlined.PhotoLibrary,
                            label = "Gallery",
                            onClick = onPickGallery,
                            modifier = Modifier.weight(1f),
                        )
                        HeroQuickAction(
                            icon = Icons.Outlined.Tune,
                            label = "Models",
                            onClick = onOpenModels,
                            modifier = Modifier.weight(1f),
                        )
                        HeroQuickAction(
                            icon = Icons.AutoMirrored.Outlined.MenuBook,
                            label = "ABCDE",
                            onClick = onOpenAbcdeGuide,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Quick Demo Samples Section (4 HAM10000 thumbnails for instant 1-tap demo)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Quick Demo Cases",
                            style = MaterialTheme.typography.titleLarge,
                            color = DermaTextPrimary,
                        )
                        Text(
                            text = "Tap any HAM10000 sample to run instant AI + Grad-CAM",
                            style = MaterialTheme.typography.bodySmall,
                            color = DermaTextSecondary,
                        )
                    }
                }

                // 2x2 Thumbnail Grid
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (rowStart in 0 until BUNDLED_SAMPLES.size step 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            for (offset in 0..1) {
                                val idx = rowStart + offset
                                if (idx < BUNDLED_SAMPLES.size) {
                                    val sample = BUNDLED_SAMPLES[idx]
                                    SampleThumbnailCard(
                                        title = sample.name,
                                        groundTruth = sample.label,
                                        bitmap = state.sampleThumbnails.getOrNull(idx),
                                        isSelected = state.selectedSampleIdx == idx,
                                        onClick = { onSelectSample(idx) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Educational Bento Row (inspired by design-example-1's two bottom pastel cards)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = DermaIndigoSoft,
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(role = Role.Button, onClick = onOpenAbcdeGuide),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                    contentDescription = null,
                                    tint = DermaIndigo,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = "ABCDE Guide",
                            style = MaterialTheme.typography.titleSmall,
                            color = DermaIndigoDark,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "5 visual signs dermatologists check",
                            style = MaterialTheme.typography.bodySmall,
                            color = DermaIndigoDark.copy(alpha = 0.8f),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = DermaMintSoft,
                    modifier =
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(role = Role.Button, onClick = onOpenOnboarding),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayCircleOutline,
                                    contentDescription = null,
                                    tint = DermaGreen,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = "How to Use?",
                            style = MaterialTheme.typography.titleSmall,
                            color = DermaGreenDark,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Replay the quick 3-step walkthrough",
                            style = MaterialTheme.typography.bodySmall,
                            color = DermaGreenDark.copy(alpha = 0.82f),
                        )
                    }
                }
            }
        }

        // Subtle Research Notice Pill
        item {
            ResearchDisclaimerPill(onClick = onOpenDisclaimer)
        }
    }
}
