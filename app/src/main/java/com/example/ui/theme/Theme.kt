package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VistaDarkColorScheme = darkColorScheme(
    primary = SkyCyan,
    onPrimary = ObsidianBg,
    primaryContainer = SkyCyanContainer,
    onPrimaryContainer = TextPrimary,
    secondary = EmeraldActive,
    onSecondary = ObsidianBg,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldText,
    tertiary = AmberListening,
    onTertiary = ObsidianBg,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = TextPrimary,
    error = CrimsonAlert,
    onError = TextPrimary,
    errorContainer = CrimsonContainer,
    onErrorContainer = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SlateOutline,
    outlineVariant = SlateOutlineBright
)

private val VistaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VistaIATheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VistaDarkColorScheme,
        typography = VistaTypography,
        shapes = VistaShapes,
        content = content
    )
}
