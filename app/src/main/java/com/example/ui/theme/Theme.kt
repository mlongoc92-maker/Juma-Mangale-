package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioGold,
    onPrimary = OnStudioGold,
    primaryContainer = StudioGoldContainer,
    onPrimaryContainer = OnStudioGoldContainer,
    secondary = StudioCyan,
    onSecondary = OnStudioCyan,
    secondaryContainer = StudioCyanContainer,
    onSecondaryContainer = OnStudioCyanContainer,
    tertiary = StudioCoral,
    onTertiary = OnStudioCoral,
    tertiaryContainer = StudioCoralContainer,
    onTertiaryContainer = OnStudioCoralContainer,
    background = StudioObsidian,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceContainer,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurfaceLow,
    surfaceContainer = StudioSurfaceContainer,
    surfaceContainerHigh = StudioSurfaceHigh,
    outline = StudioOutline,
    outlineVariant = StudioOutlineVariant,
    error = StudioError,
    onError = OnStudioError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = OnStudioErrorContainer
)

private val StudioLightColorScheme = lightColorScheme(
    primary = LightStudioGold,
    onPrimary = OnLightStudioGold,
    primaryContainer = LightStudioGoldContainer,
    onPrimaryContainer = OnLightStudioGoldContainer,
    secondary = LightStudioCyan,
    onSecondary = OnLightStudioCyan,
    secondaryContainer = LightStudioCyanContainer,
    onSecondaryContainer = OnLightStudioCyanContainer,
    tertiary = LightStudioCoral,
    onTertiary = OnLightStudioCoral,
    tertiaryContainer = LightStudioCoralContainer,
    onTertiaryContainer = OnLightStudioCoralContainer,
    background = LightStudioBackground,
    onBackground = LightStudioTextPrimary,
    surface = LightStudioSurface,
    onSurface = LightStudioTextPrimary,
    surfaceVariant = LightStudioContainer,
    onSurfaceVariant = LightStudioTextSecondary,
    surfaceContainerLowest = LightStudioSurface,
    surfaceContainerLow = LightStudioBackground,
    surfaceContainer = LightStudioContainer,
    surfaceContainerHigh = LightStudioContainerHigh,
    outline = LightStudioOutline
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MtalibaniStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
