package com.farrelad.dekko.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DermaLightColorScheme =
    lightColorScheme(
        primary = DermaBlue,
        onPrimary = Color.White,
        primaryContainer = DermaBlueSoft,
        onPrimaryContainer = DermaBlueDeep,
        secondary = DermaIndigo,
        onSecondary = Color.White,
        secondaryContainer = DermaIndigoSoft,
        onSecondaryContainer = DermaIndigoDark,
        tertiary = DermaGreen,
        onTertiary = Color.White,
        tertiaryContainer = DermaGreenSoft,
        onTertiaryContainer = DermaGreenDark,
        background = DermaBackground,
        onBackground = DermaTextPrimary,
        surface = DermaSurface,
        onSurface = DermaTextPrimary,
        surfaceVariant = DermaSurfaceSoft,
        onSurfaceVariant = DermaTextSecondary,
        outline = DermaBorder,
        outlineVariant = DermaBorder,
        error = DermaCoral,
        onError = Color.White,
        errorContainer = DermaCoralSoft,
        onErrorContainer = DermaCoralDark,
    )

val DermaShapes =
    Shapes(
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

@Composable
fun DermaScanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DermaLightColorScheme,
        typography = DermaTypography,
        shapes = DermaShapes,
        content = content,
    )
}
