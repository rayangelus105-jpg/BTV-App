package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = BtvSkyPrimaryDark,
    onPrimary = BtvOnPrimaryDark,
    primaryContainer = BtvPrimaryContainerDark,
    onPrimaryContainer = BtvOnPrimaryContainerDark,
    secondary = BtvCyanSecondaryDark,
    onSecondary = BtvOnSecondaryDark,
    secondaryContainer = BtvSecondaryContainerDark,
    onSecondaryContainer = BtvOnSecondaryContainerDark,
    tertiary = BtvPinkTertiaryDark,
    onTertiary = BtvOnTertiaryDark,
    tertiaryContainer = BtvTertiaryContainerDark,
    onTertiaryContainer = BtvOnTertiaryContainerDark,
    background = BtvBackgroundDark,
    onBackground = BtvOnSurfaceDark,
    surface = BtvSurfaceDark,
    onSurface = BtvOnSurfaceDark,
    surfaceVariant = BtvSurfaceContainerHighDark,
    onSurfaceVariant = BtvOnSurfaceVariantDark,
    surfaceContainerLowest = BtvSurfaceContainerLowestDark,
    surfaceContainerLow = BtvSurfaceContainerLowDark,
    surfaceContainer = BtvSurfaceContainerDark,
    surfaceContainerHigh = BtvSurfaceContainerHighDark,
    surfaceContainerHighest = BtvSurfaceContainerHighestDark,
    outline = BtvOutlineDark,
    outlineVariant = BtvOutlineVariantDark,
)

private val LightColorScheme = lightColorScheme(
    primary = BtvSkyPrimaryLight,
    onPrimary = BtvOnPrimaryLight,
    primaryContainer = BtvPrimaryContainerLight,
    onPrimaryContainer = BtvOnPrimaryContainerLight,
    secondary = BtvCyanSecondaryLight,
    onSecondary = BtvOnSecondaryLight,
    secondaryContainer = BtvSecondaryContainerLight,
    onSecondaryContainer = BtvOnSecondaryContainerLight,
    tertiary = BtvPinkTertiaryLight,
    onTertiary = BtvOnTertiaryLight,
    tertiaryContainer = BtvTertiaryContainerLight,
    onTertiaryContainer = BtvOnTertiaryContainerLight,
    background = BtvBackgroundLight,
    onBackground = BtvOnSurfaceLight,
    surface = BtvSurfaceLight,
    onSurface = BtvOnSurfaceLight,
    surfaceVariant = BtvSurfaceContainerHighLight,
    onSurfaceVariant = BtvOnSurfaceVariantLight,
    surfaceContainerLowest = BtvSurfaceContainerLowestLight,
    surfaceContainerLow = BtvSurfaceContainerLowLight,
    surfaceContainer = BtvSurfaceContainerLight,
    surfaceContainerHigh = BtvSurfaceContainerHighLight,
    surfaceContainerHighest = BtvSurfaceContainerHighestLight,
    outline = BtvOutlineLight,
    outlineVariant = BtvOutlineVariantLight,
)

@Composable
fun BtvTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BtvTypography,
        shapes = BtvShapes,
        content = content
    )
}
