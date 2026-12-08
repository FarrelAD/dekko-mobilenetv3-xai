package com.dermascan.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dermascan.app.ui.theme.DermaBlue
import com.dermascan.app.ui.theme.DermaBlueDeep
import com.dermascan.app.ui.theme.DermaBlueLight
import com.dermascan.app.ui.theme.DermaGreen
import com.dermascan.app.ui.theme.DermaGreenSoft
import com.dermascan.app.ui.theme.DermaIndigo
import com.dermascan.app.ui.theme.DermaIndigoSoft
import com.dermascan.app.ui.theme.DermaMint
import com.dermascan.app.ui.theme.DermaTextPrimary
import com.dermascan.app.ui.theme.DermaTextSecondary
import kotlinx.coroutines.launch

private data class OnboardingSlide(
    val icon: ImageVector,
    val badgeText: String,
    val cardTitle: String,
    val cardMetric: String,
    val cardSubtext: String,
    val accentBg: Color,
    val accentFg: Color,
    val headline: String,
    val description: String,
)

private val ONBOARDING_SLIDES =
    listOf(
        OnboardingSlide(
            icon = Icons.Outlined.CenterFocusStrong,
            badgeText = "100% Offline AI",
            cardTitle = "Instant Skin Check",
            cardMetric = "MobileNetV3",
            cardSubtext = "Runs privately on your phone in milliseconds — no internet required.",
            accentBg = Color(0xFFD1FAE5),
            accentFg = DermaGreen,
            headline = "Screen skin spots\nin seconds",
            description = "Take a photo, pick from your gallery, or test bundled dermatology cases with a single tap.",
        ),
        OnboardingSlide(
            icon = Icons.Outlined.Visibility,
            badgeText = "Explainable AI",
            cardTitle = "Grad-CAM Focus Map",
            cardMetric = "See Why",
            cardSubtext = "Warm colors highlight the exact borders and patterns behind every AI result.",
            accentBg = DermaIndigoSoft,
            accentFg = DermaIndigo,
            headline = "Understand what\nthe AI sees",
            description = "No black-box guesses. Every result includes an interactive heatmap showing where the model focused.",
        ),
        OnboardingSlide(
            icon = Icons.Outlined.HealthAndSafety,
            badgeText = "Research Prototype",
            cardTitle = "Educational Aid",
            cardMetric = "HAM10000",
            cardSubtext = "Built for dermatology AI research & awareness. Not a substitute for clinical diagnosis.",
            accentBg = DermaGreenSoft,
            accentFg = DermaGreen,
            headline = "Designed for clarity\nand awareness",
            description = "Switch between MobileNet models, inspect speed benchmarks, and consult a dermatologist for medical care.",
        ),
    )

@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_SLIDES.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == ONBOARDING_SLIDES.lastIndex

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(DermaBlueLight, DermaBlue, DermaBlueDeep),
                    ),
                )
                .safeDrawingPadding(),
    ) {
        // Subtle decorative circles echoing design-example-1
        Box(
            modifier =
                Modifier
                    .size(160.dp)
                    .align(Alignment.TopEnd)
                    .padding(top = 24.dp, end = 12.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
        )
        Box(
            modifier =
                Modifier
                    .size(44.dp)
                    .align(Alignment.TopStart)
                    .padding(start = 18.dp, top = 56.dp)
                    .clip(CircleShape)
                    .background(DermaMint.copy(alpha = 0.45f)),
        )

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar with Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "DermaScan XAI",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                TextButton(onClick = onFinished) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }
            }

            // Pager slides
            HorizontalPager(
                state = pagerState,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
            ) { page ->
                val slide = ONBOARDING_SLIDES[page]
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    // Stacked floating visual card (inspired by design-example-1)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            color = slide.accentBg.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(26.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth(0.86f)
                                    .height(100.dp)
                                    .align(Alignment.TopEnd),
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = slide.badgeText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = slide.accentFg,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(28.dp),
                            shadowElevation = 10.dp,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 48.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        color = slide.accentBg,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = slide.icon,
                                                contentDescription = null,
                                                tint = slide.accentFg,
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = slide.cardTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DermaTextSecondary,
                                        )
                                        Text(
                                            text = slide.cardMetric,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = DermaTextPrimary,
                                        )
                                    }
                                }
                                Text(
                                    text = slide.cardSubtext,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DermaTextSecondary,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(40.dp))

                    Text(
                        text = slide.headline,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = slide.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }

            // Bottom indicator dots + white rounded Next/Start button (design-example-1 style)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(ONBOARDING_SLIDES.size) { index ->
                        val active = pagerState.currentPage == index
                        val width by animateDpAsState(
                            targetValue = if (active) 24.dp else 8.dp,
                            label = "dotWidth",
                        )
                        val color by animateColorAsState(
                            targetValue = if (active) Color.White else Color.White.copy(alpha = 0.4f),
                            label = "dotColor",
                        )
                        Box(
                            modifier =
                                Modifier
                                    .height(8.dp)
                                    .width(width)
                                    .clip(CircleShape)
                                    .background(color),
                        )
                    }
                }

                Surface(
                    onClick = {
                        if (isLastPage) {
                            onFinished()
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(width = if (isLastPage) 136.dp else 58.dp, height = 56.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        if (isLastPage) {
                            Text(
                                text = "Get Started",
                                style = MaterialTheme.typography.labelLarge,
                                color = DermaBlue,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Get Started",
                                tint = DermaBlue,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Next slide",
                                tint = DermaBlue,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
