package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CreatorDarkColorScheme = darkColorScheme(
    primary = NeonViolet,
    onPrimary = VoidBg,
    primaryContainer = NeonVioletDim,
    onPrimaryContainer = TextPrimary,
    secondary = NeonCyan,
    onSecondary = VoidBg,
    secondaryContainer = NeonCyanDim,
    onSecondaryContainer = TextPrimary,
    tertiary = CyberMagenta,
    onTertiary = VoidBg,
    tertiaryContainer = CyberMagentaDim,
    onTertiaryContainer = TextPrimary,
    background = VoidBg,
    onBackground = TextPrimary,
    surface = VoidSurface,
    onSurface = TextPrimary,
    surfaceVariant = VoidSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBg,
    surfaceContainerLow = VoidSurface,
    surfaceContainer = VoidSurfaceHigh,
    surfaceContainerHigh = VoidSurfaceHighest,
    surfaceContainerHighest = VoidSurfaceHighest,
    outline = VoidBorder,
    outlineVariant = VoidBorder.copy(alpha = 0.6f),
    error = CoralError,
    onError = VoidBg,
    errorContainer = CoralErrorDim,
    onErrorContainer = TextPrimary
)

val CreatorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AISocialCreatorTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CreatorDarkColorScheme,
        typography = CreatorTypography,
        shapes = CreatorShapes,
        content = content
    )
}
