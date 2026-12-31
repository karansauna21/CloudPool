package com.ksm.cloudpool.domain.model

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED,
}

enum class AppColorPalette(val displayName: String, val subtitle: String) {
    CLASSIC("CloudPool Classic", "Crisp ocean blue & cool neutrals"),
    ROYAL_AMBER("Royal Amber", "Warm antique gold & ivory parchment"),
    TERRACOTTA("Terracotta Clay", "Earthy red-ochre & soft cream"),
    TEMPLE_JADE("Temple Jade", "Carved ancient jade & stone mist"),
    LAPIS_PARCHMENT("Lapis & Parchment", "Royal lapis blue & manuscript ivory"),
    ROSEWOOD_SEPIA("Rosewood Sepia", "Warm eye-comfort sepia reading tones"),
}

enum class AppCardStyle(val displayName: String, val subtitle: String) {
    ELEVATED("Elevated Soft", "Clean rounded Material 3 cards"),
    OUTLINED("Outlined Minimal", "Flat bordered crisp layout"),
    GRADIENT_HERO("Gradient Hero", "Subtle tonal gradient on Home card"),
}

data class ThemePreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val colorPalette: AppColorPalette = AppColorPalette.CLASSIC,
    val cardStyle: AppCardStyle = AppCardStyle.GRADIENT_HERO,
    val languageTag: String = "",
    val hideInternalRecentFolders: Boolean = true,
)
