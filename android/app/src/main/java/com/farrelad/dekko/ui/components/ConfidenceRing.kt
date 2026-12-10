package com.farrelad.dekko.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.theme.DermaCoral
import com.farrelad.dekko.ui.theme.DermaCoralDark
import com.farrelad.dekko.ui.theme.DermaCoralSoft
import com.farrelad.dekko.ui.theme.DermaGreen
import com.farrelad.dekko.ui.theme.DermaGreenDark
import com.farrelad.dekko.ui.theme.DermaGreenSoft
import com.farrelad.dekko.ui.theme.DermaSurfaceSoft
import com.farrelad.dekko.ui.theme.DermaTextPrimary
import com.farrelad.dekko.ui.theme.DermaTextSecondary
import java.util.Locale

@Composable
fun ConfidenceRing(
    pMalignant: Float,
    isMalignant: Boolean,
    modifier: Modifier = Modifier,
) {
    val pBenign = (1f - pMalignant).coerceIn(0f, 1f)
    val pMalClamped = pMalignant.coerceIn(0f, 1f)
    val confidence = if (isMalignant) pMalClamped else pBenign

    val animatedProgress by animateFloatAsState(
        targetValue = confidence,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "confidenceSweep",
    )

    val ringColor = if (isMalignant) DermaCoral else DermaGreen
    val secondaryArcColor = if (isMalignant) DermaGreen.copy(alpha = 0.25f) else DermaCoral.copy(alpha = 0.22f)
    val pctText = String.format(Locale.US, "%.0f%%", confidence * 100f)
    val classLabel =
        stringResource(if (isMalignant) R.string.label_malignant else R.string.label_benign).lowercase(Locale.getDefault())
    val ringDescription = stringResource(R.string.confidence_ring_cd, pctText, classLabel)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(188.dp)
                    .semantics {
                        contentDescription = ringDescription
                    },
        ) {
            Canvas(modifier = Modifier.size(172.dp)) {
                val strokeWidth = 18.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                // Soft track
                drawArc(
                    color = DermaSurfaceSoft,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                // Secondary remainder segment (subtle donut contrast like design-example-1)
                val primarySweep = (animatedProgress * 360f).coerceIn(10f, 350f)
                val gap = 14f
                if (360f - primarySweep > gap * 2f) {
                    drawArc(
                        color = secondaryArcColor,
                        startAngle = -90f + primarySweep + gap,
                        sweepAngle = (360f - primarySweep - gap * 2f).coerceAtLeast(0f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }

                // Primary confidence arc
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = primarySweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.confidence_ring_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = DermaTextSecondary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = pctText,
                    style = MaterialTheme.typography.displaySmall,
                    color = DermaTextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text =
                        stringResource(
                            if (isMalignant) R.string.confidence_ring_malignant_class else R.string.confidence_ring_benign_class,
                        ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isMalignant) DermaCoralDark else DermaGreenDark,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Clean pill breakdown (like design-example-1 category pills)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProbabilityPill(
                dotColor = DermaGreen,
                bgColor = DermaGreenSoft.copy(alpha = 0.7f),
                textColor = DermaGreenDark,
                label = stringResource(R.string.label_benign),
                value = String.format(Locale.US, "%.1f%%", pBenign * 100f),
            )
            ProbabilityPill(
                dotColor = DermaCoral,
                bgColor = DermaCoralSoft.copy(alpha = 0.7f),
                textColor = DermaCoralDark,
                label = stringResource(R.string.label_malignant),
                value = String.format(Locale.US, "%.1f%%", pMalClamped * 100f),
            )
        }
    }
}

@Composable
private fun ProbabilityPill(
    dotColor: Color,
    bgColor: Color,
    textColor: Color,
    label: String,
    value: String,
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$label · $value",
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
            )
        }
    }
}
