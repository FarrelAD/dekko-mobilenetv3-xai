package com.dermascan.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dermascan.app.ui.theme.DermaAmberDark
import com.dermascan.app.ui.theme.DermaAmberSoft
import com.dermascan.app.ui.theme.DermaBackground
import com.dermascan.app.ui.theme.DermaBlue
import com.dermascan.app.ui.theme.DermaBorder
import com.dermascan.app.ui.theme.DermaCoralDark
import com.dermascan.app.ui.theme.DermaCoralSoft
import com.dermascan.app.ui.theme.DermaGreenDark
import com.dermascan.app.ui.theme.DermaGreenSoft
import com.dermascan.app.ui.theme.DermaSurface
import com.dermascan.app.ui.theme.DermaSurfaceSoft
import com.dermascan.app.ui.theme.DermaTextPrimary
import com.dermascan.app.ui.theme.DermaTextSecondary

@Composable
fun DermaCard(
    modifier: Modifier = Modifier,
    containerColor: Color = DermaSurface,
    borderColor: Color = DermaBorder,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content,
        )
    }
}

@Composable
fun HeroQuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = DermaBlue,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.95f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PastelComparisonBar(
    label: String,
    valueText: String,
    fraction: Float,
    barColor: Color,
    isHighlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0.08f, 1f),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "pastelBar",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DermaSurfaceSoft),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFraction)
                        .clip(RoundedCornerShape(12.dp))
                        .background(barColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = DermaTextPrimary,
                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                modifier =
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 12.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge,
            color = if (isHighlighted) DermaBlue else DermaTextPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(66.dp),
        )
    }
}

@Composable
fun SampleThumbnailCard(
    title: String,
    groundTruth: String,
    bitmap: Bitmap?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMalignant = groundTruth.equals("Malignant", ignoreCase = true)
    val badgeBg = if (isMalignant) DermaCoralSoft else DermaGreenSoft
    val badgeFg = if (isMalignant) DermaCoralDark else DermaGreenDark

    Surface(
        modifier =
            modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = DermaSurface,
        border =
            BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) DermaBlue else DermaBorder,
            ),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.15f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(DermaSurfaceSoft),
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "$title sample ($groundTruth)",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = "Loading...",
                        style = MaterialTheme.typography.labelSmall,
                        color = DermaTextSecondary,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = DermaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "Ref: $groundTruth",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun ResearchDisclaimerPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = DermaAmberSoft,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = DermaAmberDark,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Research & educational screening aid only — not a medical diagnosis. Tap for details.",
                style = MaterialTheme.typography.bodySmall,
                color = DermaAmberDark,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResearchDisclaimerSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DermaBackground,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        scrimColor = DermaTextPrimary.copy(alpha = 0.55f),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    color = DermaAmberSoft,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.MedicalServices,
                            contentDescription = null,
                            tint = DermaAmberDark,
                        )
                    }
                }
                Text(
                    text = "Important Research Notice",
                    style = MaterialTheme.typography.titleLarge,
                    color = DermaTextPrimary,
                )
            }

            Text(
                text =
                    "DermaScan is an on-device Explainable AI (MobileNetV3 + Grad-CAM) research prototype " +
                        "trained on the HAM10000 dermatology dataset.",
                style = MaterialTheme.typography.bodyMedium,
                color = DermaTextPrimary,
            )
            Text(
                text =
                    "• It is designed for educational demonstrations and computer-vision research.\n" +
                        "• It is NOT a certified medical device and cannot replace a licensed dermatologist.\n" +
                        "• Image analysis runs on your phone. Optional benchmark and app health reporting can send diagnostic data.",
                style = MaterialTheme.typography.bodyMedium,
                color = DermaTextSecondary,
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DermaBlue),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp),
            ) {
                Text("Got It")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbcdeGuideSheet(onDismiss: () -> Unit) {
    val items =
        listOf(
            Triple("A", "Asymmetry", "One half of the spot does not match the other half."),
            Triple("B", "Border", "Edges are irregular, ragged, notched, or blurred."),
            Triple("C", "Color", "Uneven shades of brown, black, tan, red, white, or blue."),
            Triple("D", "Diameter", "Spot is larger than 6 mm across (about the size of a pencil eraser)."),
            Triple("E", "Evolving", "The spot is changing in size, shape, color, or begins to itch or bleed."),
        )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DermaBackground,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        scrimColor = DermaTextPrimary.copy(alpha = 0.55f),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "ABCDE Skin Check Guide",
                style = MaterialTheme.typography.titleLarge,
                color = DermaTextPrimary,
            )
            Text(
                text = "Dermatologists commonly look for these five visual signs when evaluating a mole or skin lesion:",
                style = MaterialTheme.typography.bodySmall,
                color = DermaTextSecondary,
            )

            items.forEach { (letter, title, desc) ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        color = DermaSurfaceSoft,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.titleMedium,
                                color = DermaBlue,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = DermaTextPrimary,
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = DermaTextSecondary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DermaBlue),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp),
            ) {
                Text("Close Guide")
            }
        }
    }
}
