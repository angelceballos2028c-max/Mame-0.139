package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AfbnDarkColorScheme = darkColorScheme(
    primary = ArcadeCyan,
    onPrimary = ArcadeVoid,
    primaryContainer = ArcadeCyanDark,
    onPrimaryContainer = ArcadeCyan,
    secondary = ArcadeAmber,
    onSecondary = ArcadeVoid,
    secondaryContainer = ArcadeAmberDark,
    onSecondaryContainer = ArcadeAmber,
    tertiary = ArcadeCoral,
    onTertiary = ArcadeVoid,
    tertiaryContainer = ArcadeCoralDark,
    onTertiaryContainer = ArcadeCoral,
    background = ArcadeVoid,
    onBackground = ArcadeTextPrimary,
    surface = ArcadeSurface,
    onSurface = ArcadeTextPrimary,
    surfaceVariant = ArcadeSurfaceVariant,
    onSurfaceVariant = ArcadeTextSecondary,
    surfaceContainerLowest = ArcadeVoid,
    surfaceContainerLow = ArcadeSurface,
    surfaceContainer = ArcadeSurfaceVariant,
    surfaceContainerHigh = ArcadeSurfaceHigh,
    outline = ArcadeOutline,
    outlineVariant = ArcadeSurfaceHigh,
    error = ArcadeCoral,
    onError = ArcadeVoid,
    errorContainer = ArcadeCoralDark,
    onErrorContainer = ArcadeCoral,
)

val AfbnShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AfbnMameTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AfbnDarkColorScheme,
        typography = Typography,
        shapes = AfbnShapes,
        content = content,
    )
}
