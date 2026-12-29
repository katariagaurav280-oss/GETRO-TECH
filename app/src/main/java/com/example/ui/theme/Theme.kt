package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GetroDarkColorScheme = darkColorScheme(
    primary = GetroCyan,
    onPrimary = GetroPureBlack,
    primaryContainer = GetroCobalt,
    onPrimaryContainer = GetroCyanBright,
    secondary = GetroCobaltBright,
    onSecondary = GetroTextPrimary,
    secondaryContainer = GetroCyanDim,
    onSecondaryContainer = GetroTextPrimary,
    tertiary = GetroEmerald,
    onTertiary = GetroPureBlack,
    tertiaryContainer = GetroEmeraldDim,
    onTertiaryContainer = GetroEmerald,
    background = GetroObsidian,
    onBackground = GetroTextPrimary,
    surface = GetroSurface,
    onSurface = GetroTextPrimary,
    surfaceVariant = GetroSurfaceElevated,
    onSurfaceVariant = GetroTextSecondary,
    surfaceContainerLowest = GetroPureBlack,
    surfaceContainerLow = GetroSurface,
    surfaceContainer = GetroSurfaceElevated,
    surfaceContainerHigh = GetroSurfaceHigh,
    outline = GetroBorder,
    outlineVariant = GetroDivider,
    error = GetroCrimson,
    onError = GetroPureBlack,
    errorContainer = GetroCrimsonDim,
    onErrorContainer = GetroCrimson
)

private val GetroShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun GetroTechTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GetroDarkColorScheme,
        typography = GetroTypography,
        shapes = GetroShapes,
        content = content
    )
}
