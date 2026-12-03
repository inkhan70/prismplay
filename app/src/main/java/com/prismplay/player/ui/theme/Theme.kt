package com.prismplay.player.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val PrismDarkColorScheme = darkColorScheme(
    primary = PrismCyan,
    onPrimary = PrismOnCyan,
    primaryContainer = PrismCyanContainer,
    onPrimaryContainer = PrismOnCyanContainer,
    secondary = PrismAmber,
    onSecondary = PrismOnAmber,
    secondaryContainer = PrismAmberContainer,
    onSecondaryContainer = PrismOnAmberContainer,
    tertiary = PrismViolet,
    onTertiary = PrismOnViolet,
    tertiaryContainer = PrismVioletContainer,
    onTertiaryContainer = PrismOnVioletContainer,
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = StudioError,
    onError = StudioOnError,
    errorContainer = StudioErrorContainer,
    onErrorContainer = StudioOnErrorContainer
)

private val PrismLightColorScheme = lightColorScheme(
    primary = StudioLightPrimary,
    onPrimary = StudioLightSurface,
    primaryContainer = StudioLightPrimaryContainer,
    onPrimaryContainer = StudioLightOnPrimaryContainer,
    secondary = StudioLightSecondary,
    onSecondary = StudioLightSurface,
    secondaryContainer = StudioLightSecondaryContainer,
    onSecondaryContainer = StudioLightOnSecondaryContainer,
    tertiary = StudioLightTertiary,
    onTertiary = StudioLightSurface,
    background = StudioLightBackground,
    onBackground = StudioLightTextPrimary,
    surface = StudioLightSurface,
    onSurface = StudioLightTextPrimary,
    surfaceVariant = StudioLightSurfaceVariant,
    onSurfaceVariant = StudioLightTextSecondary,
    outline = StudioLightOutline
)

val PrismShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun PrismPlayTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> PrismDarkColorScheme
        else -> PrismLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PrismTypography,
        shapes = PrismShapes,
        content = content
    )
}
