package com.vetoer.recordall.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val LightColorScheme = lightColorScheme(
    primary = LightRecordColors.AccentPrimary,
    secondary = LightRecordColors.AccentBlue,
    tertiary = LightRecordColors.AccentViolet,
    background = LightRecordColors.SurfaceCanvas,
    surface = LightRecordColors.SurfaceBase,
    onPrimary = LightRecordColors.SurfaceBase,
    onSecondary = LightRecordColors.SurfaceBase,
    onTertiary = LightRecordColors.SurfaceBase,
    onBackground = LightRecordColors.InkPrimary,
    onSurface = LightRecordColors.InkPrimary,
    outline = LightRecordColors.LineSubtle
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkRecordColors.AccentPrimary,
    secondary = DarkRecordColors.AccentBlue,
    tertiary = DarkRecordColors.AccentViolet,
    background = DarkRecordColors.SurfaceCanvas,
    surface = DarkRecordColors.SurfaceBase,
    onPrimary = DarkRecordColors.SurfaceCanvas,
    onSecondary = DarkRecordColors.SurfaceCanvas,
    onTertiary = DarkRecordColors.SurfaceCanvas,
    onBackground = DarkRecordColors.InkPrimary,
    onSurface = DarkRecordColors.InkPrimary,
    outline = DarkRecordColors.LineSubtle
)

@Composable
fun RecordAllTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val recordColors = if (darkTheme) DarkRecordColors else LightRecordColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(LocalRecordColors provides recordColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MaterialTheme.typography,
            content = content
        )
    }
}
