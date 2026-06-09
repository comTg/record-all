package com.vetoer.recordall.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = RecordAllColors.AccentPrimary,
    secondary = RecordAllColors.AccentBlue,
    tertiary = RecordAllColors.AccentViolet,
    background = RecordAllColors.SurfaceCanvas,
    surface = RecordAllColors.SurfaceBase,
    onPrimary = RecordAllColors.SurfaceBase,
    onSecondary = RecordAllColors.SurfaceBase,
    onTertiary = RecordAllColors.SurfaceBase,
    onBackground = RecordAllColors.InkPrimary,
    onSurface = RecordAllColors.InkPrimary,
    outline = RecordAllColors.LineSubtle
)

@Composable
fun RecordAllTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = MaterialTheme.typography,
        content = content
    )
}
