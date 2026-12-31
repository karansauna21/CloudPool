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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.ksm.cloudpool.domain.model.AppColorPalette
import com.ksm.cloudpool.domain.model.AppThemeMode

private val ClassicLight = lightColorScheme(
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

private val ClassicDark = darkColorScheme(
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

private fun ancientLightScheme(
    primary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    secondaryContainer: Color,
    background: Color,
    surface: Color,
    surfaceHigh: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    outlineVariant: Color,
) = lightColorScheme(
    primary = primary,
    onPrimary = Color.White,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onPrimaryContainer,
    background = background,
    onBackground = onSurface,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceHigh,
    onSurfaceVariant = onSurfaceVariant,
    surfaceContainerLowest = surface,
    surfaceContainerLow = background,
    surfaceContainer = surfaceHigh,
    surfaceContainerHigh = surfaceHigh,
    surfaceContainerHighest = outlineVariant.copy(alpha = 0.65f),
    outline = onSurfaceVariant,
    outlineVariant = outlineVariant,
)

private fun ancientDarkScheme(
    primary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    background: Color,
    surface: Color,
    surfaceHigh: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    outlineVariant: Color,
) = darkColorScheme(
    primary = primary,
    onPrimary = Color(0xFF1A140C),
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = Color(0xFF161616),
    secondaryContainer = primaryContainer,
    onSecondaryContainer = onPrimaryContainer,
    background = background,
    onBackground = onSurface,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceHigh,
    onSurfaceVariant = onSurfaceVariant,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surfaceHigh,
    surfaceContainerHigh = surfaceHigh,
    surfaceContainerHighest = outlineVariant,
    outline = onSurfaceVariant,
    outlineVariant = outlineVariant,
)

private fun paletteScheme(palette: AppColorPalette, dark: Boolean): ColorScheme = when (palette) {
    AppColorPalette.CLASSIC -> if (dark) ClassicDark else ClassicLight

    AppColorPalette.ROYAL_AMBER -> if (dark) {
        ancientDarkScheme(
            primary = Color(0xFFE7B84A),
            primaryContainer = Color(0xFF56400C),
            onPrimaryContainer = Color(0xFFFFE6A8),
            secondary = Color(0xFFD0A970),
            background = Color(0xFF14110C),
            surface = Color(0xFF1B160F),
            surfaceHigh = Color(0xFF261F15),
            onSurface = Color(0xFFF2EAD9),
            onSurfaceVariant = Color(0xFFCBBFA5),
            outlineVariant = Color(0xFF423626),
        )
    } else {
        ancientLightScheme(
            primary = Color(0xFF9A6B0A),
            primaryContainer = Color(0xFFF6E3B4),
            onPrimaryContainer = Color(0xFF332100),
            secondary = Color(0xFF7D5D38),
            secondaryContainer = Color(0xFFEDE0C8),
            background = Color(0xFFFAF5EA),
            surface = Color(0xFFFFFBF2),
            surfaceHigh = Color(0xFFF1E8D6),
            onSurface = Color(0xFF261F15),
            onSurfaceVariant = Color(0xFF5F5340),
            outlineVariant = Color(0xFFD7C9B0),
        )
    }

    AppColorPalette.TERRACOTTA -> if (dark) {
        ancientDarkScheme(
            primary = Color(0xFFEB987E),
            primaryContainer = Color(0xFF5E2B1C),
            onPrimaryContainer = Color(0xFFFFDCD0),
            secondary = Color(0xFFD6B098),
            background = Color(0xFF17110F),
            surface = Color(0xFF1F1613),
            surfaceHigh = Color(0xFF2B1F1A),
            onSurface = Color(0xFFF4E6DF),
            onSurfaceVariant = Color(0xFFCDB8AE),
            outlineVariant = Color(0xFF47352E),
        )
    } else {
        ancientLightScheme(
            primary = Color(0xFFB55239),
            primaryContainer = Color(0xFFF8D8CE),
            onPrimaryContainer = Color(0xFF3B1308),
            secondary = Color(0xFF845B47),
            secondaryContainer = Color(0xFFEFDDD3),
            background = Color(0xFFFBF3EE),
            surface = Color(0xFFFFF9F5),
            surfaceHigh = Color(0xFFF2E3DA),
            onSurface = Color(0xFF2A1C16),
            onSurfaceVariant = Color(0xFF664F45),
            outlineVariant = Color(0xFFDCC6BA),
        )
    }

    AppColorPalette.TEMPLE_JADE -> if (dark) {
        ancientDarkScheme(
            primary = Color(0xFF7FD1BA),
            primaryContainer = Color(0xFF144B3D),
            onPrimaryContainer = Color(0xFFC5F2E4),
            secondary = Color(0xFF9AC0B1),
            background = Color(0xFF0E1412),
            surface = Color(0xFF141C19),
            surfaceHigh = Color(0xFF1D2723),
            onSurface = Color(0xFFE3F0EB),
            onSurfaceVariant = Color(0xFFB0C5BC),
            outlineVariant = Color(0xFF32433C),
        )
    } else {
        ancientLightScheme(
            primary = Color(0xFF1F6E5C),
            primaryContainer = Color(0xFFC8EADF),
            onPrimaryContainer = Color(0xFF062920),
            secondary = Color(0xFF4B6D62),
            secondaryContainer = Color(0xFFDCEAE4),
            background = Color(0xFFF2F7F5),
            surface = Color(0xFFFBFDFC),
            surfaceHigh = Color(0xFFE3EEE9),
            onSurface = Color(0xFF162420),
            onSurfaceVariant = Color(0xFF455E56),
            outlineVariant = Color(0xFFBFD4CC),
        )
    }

    AppColorPalette.LAPIS_PARCHMENT -> if (dark) {
        ancientDarkScheme(
            primary = Color(0xFF9BB6F0),
            primaryContainer = Color(0xFF203663),
            onPrimaryContainer = Color(0xFFD9E3FF),
            secondary = Color(0xFFC9B382),
            background = Color(0xFF0F1219),
            surface = Color(0xFF151923),
            surfaceHigh = Color(0xFF1E2432),
            onSurface = Color(0xFFE6EAF2),
            onSurfaceVariant = Color(0xFFB5BDD0),
            outlineVariant = Color(0xFF343E52),
        )
    } else {
        ancientLightScheme(
            primary = Color(0xFF274C8C),
            primaryContainer = Color(0xFFD9E3FA),
            onPrimaryContainer = Color(0xFF0C1E42),
            secondary = Color(0xFF8C6D2F),
            secondaryContainer = Color(0xFFEEE5CF),
            background = Color(0xFFF7F2E7),
            surface = Color(0xFFFDFBF4),
            surfaceHigh = Color(0xFFECE4D2),
            onSurface = Color(0xFF1B202C),
            onSurfaceVariant = Color(0xFF515562),
            outlineVariant = Color(0xFFD2C9B6),
        )
    }

    AppColorPalette.ROSEWOOD_SEPIA -> if (dark) {
        ancientDarkScheme(
            primary = Color(0xFFD8A59C),
            primaryContainer = Color(0xFF4E2E29),
            onPrimaryContainer = Color(0xFFF6DDD8),
            secondary = Color(0xFFC6B196),
            background = Color(0xFF161110),
            surface = Color(0xFF1D1715),
            surfaceHigh = Color(0xFF28201E),
            onSurface = Color(0xFFF0E6E0),
            onSurfaceVariant = Color(0xFFC5B4AC),
            outlineVariant = Color(0xFF433632),
        )
    } else {
        ancientLightScheme(
            primary = Color(0xFF7A4E48),
            primaryContainer = Color(0xFFEBD9D5),
            onPrimaryContainer = Color(0xFF2E1714),
            secondary = Color(0xFF75604A),
            secondaryContainer = Color(0xFFEAE1D3),
            background = Color(0xFFF5EFE4),
            surface = Color(0xFFFCF8F0),
            surfaceHigh = Color(0xFFEAE1D2),
            onSurface = Color(0xFF281F1C),
            onSurfaceVariant = Color(0xFF5E504B),
            outlineVariant = Color(0xFFD2C4B4),
        )
    }
}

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
    useDynamicColor: Boolean = false,
    colorPalette: AppColorPalette = AppColorPalette.CLASSIC,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
    }
    val supportsDynamic = useDynamicColor &&
        colorPalette == AppColorPalette.CLASSIC &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseScheme = when {
        supportsDynamic && useDark -> dynamicDarkColorScheme(context)
        supportsDynamic && !useDark -> dynamicLightColorScheme(context)
        else -> paletteScheme(colorPalette, useDark)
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

fun previewAccentColor(palette: AppColorPalette): Color = when (palette) {
    AppColorPalette.CLASSIC -> PoolBlue40
    AppColorPalette.ROYAL_AMBER -> Color(0xFFB8860B)
    AppColorPalette.TERRACOTTA -> Color(0xFFB55239)
    AppColorPalette.TEMPLE_JADE -> Color(0xFF1F6E5C)
    AppColorPalette.LAPIS_PARCHMENT -> Color(0xFF274C8C)
    AppColorPalette.ROSEWOOD_SEPIA -> Color(0xFF7A4E48)
}

fun previewBackgroundColor(palette: AppColorPalette): Color = when (palette) {
    AppColorPalette.CLASSIC -> LightBackground
    AppColorPalette.ROYAL_AMBER -> Color(0xFFFAF5EA)
    AppColorPalette.TERRACOTTA -> Color(0xFFFBF3EE)
    AppColorPalette.TEMPLE_JADE -> Color(0xFFF2F7F5)
    AppColorPalette.LAPIS_PARCHMENT -> Color(0xFFF7F2E7)
    AppColorPalette.ROSEWOOD_SEPIA -> Color(0xFFF5EFE4)
}
