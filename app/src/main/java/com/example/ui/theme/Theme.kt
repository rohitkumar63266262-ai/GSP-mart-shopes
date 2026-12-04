package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

private val GspShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun GspMartTheme(
    brandColor: Color = RoyalBlue,
    accentColor: Color = SunshineYellow,
    content: @Composable () -> Unit
) {
    val onBrand = if (brandColor.luminance() > 0.48f) Ink950 else Color.White
    val onAccent = if (accentColor.luminance() > 0.45f) Ink950 else Color.White

    val colorScheme = lightColorScheme(
        primary = brandColor,
        onPrimary = onBrand,
        primaryContainer = RoyalBlueTint,
        onPrimaryContainer = RoyalBlueDark,
        secondary = accentColor,
        onSecondary = onAccent,
        secondaryContainer = SunshineYellowTint,
        onSecondaryContainer = Ink950,
        tertiary = Emerald600,
        onTertiary = Color.White,
        tertiaryContainer = Emerald50,
        onTertiaryContainer = Emerald700,
        background = CanvasWhite,
        onBackground = Ink950,
        surface = Color.White,
        onSurface = Ink950,
        surfaceVariant = SurfaceMuted,
        onSurfaceVariant = Ink500,
        outline = BorderLight,
        outlineVariant = SurfaceMuted,
        error = Red600,
        onError = Color.White,
        errorContainer = Red50,
        onErrorContainer = Red700
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GspTypography,
        shapes = GspShapes,
        content = content
    )
}
