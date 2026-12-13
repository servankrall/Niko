package com.niko.ai.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NikoDarkColors = darkColorScheme(
    primary = NikoViolet,
    onPrimary = Color.White,
    primaryContainer = NikoVioletDeep,
    onPrimaryContainer = OrbCore,
    secondary = NikoPurple,
    onSecondary = Color.White,
    tertiary = NikoAccentPink,
    background = NikoBackground,
    onBackground = NikoOnSurface,
    surface = NikoSurface,
    onSurface = NikoOnSurface,
    surfaceVariant = NikoSurfaceVariant,
    onSurfaceVariant = NikoOnSurfaceMuted,
    error = NikoError,
    outline = NikoOnSurfaceMuted,
)

// Niko is a dark-first experience; a muted light scheme exists only for accessibility/forced-light.
private val NikoLightColors = lightColorScheme(
    primary = NikoVioletDeep,
    secondary = NikoPurple,
    tertiary = NikoAccentPink,
    error = NikoError,
)

@Composable
fun NikoTheme(
    forceDark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = forceDark || isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) NikoDarkColors else NikoLightColors,
        typography = NikoTypography,
        content = content,
    )
}
