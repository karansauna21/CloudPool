package com.ksm.cloudpool.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.ksm.cloudpool.domain.model.AppThemeMode

private val LightColorScheme = lightColorScheme(
    primary = PoolBlue40,
    onPrimary = PoolBlueOn40,
    primaryContainer = PoolBlueContainer90,
    onPrimaryContainer = PoolOnBlueContainer10,
    secondary = PoolTeal40,
    onSecondary = PoolTealOn40,
    secondaryContainer = PoolTealContainer90,
    onSecondaryContainer = PoolOnTealContainer10,
    tertiary = PoolSlate40,
    onTertiary = PoolSlateOn40,
    tertiaryContainer = PoolSlateContainer90,
    onTertiaryContainer = PoolOnSlateContainer10,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

private val DarkColorScheme = darkColorScheme(
    primary = PoolBlue80,
    onPrimary = PoolBlueOn20,
    primaryContainer = PoolBlueContainer30,
    onPrimaryContainer = PoolOnBlueContainer90,
    secondary = PoolTeal80,
    onSecondary = PoolTealOn20,
    secondaryContainer = PoolTealContainer30,
    onSecondaryContainer = PoolOnTealContainer90,
    tertiary = PoolSlate80,
    onTertiary = PoolSlateOn20,
    tertiaryContainer = PoolSlateContainer30,
    onTertiaryContainer = PoolOnSlateContainer90,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = AmoledBlack,
    surface = AmoledBlack,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = AmoledSurfaceContainerLow,
    surfaceContainer = AmoledSurfaceContainer,
    surfaceContainerHigh = AmoledSurfaceContainerHigh,
    surfaceContainerHighest = AmoledSurfaceContainerHighest,
)

@Composable
fun CloudPoolTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
    }
    val supportsDynamic = useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseScheme = when {
        supportsDynamic && useDark -> dynamicDarkColorScheme(context)
        supportsDynamic && !useDark -> dynamicLightColorScheme(context)
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val colorScheme = if (themeMode == AppThemeMode.AMOLED) {
        baseScheme.toAmoled()
    } else {
        baseScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CloudPoolTypography,
        content = content,
    )
}
