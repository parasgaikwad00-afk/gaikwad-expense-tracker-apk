package com.gaikwad.expensetracker.ui.theme

import com.squareup.moshi.JsonClass

enum class AppearanceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromStored(value: String?): AppearanceMode {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
        }
    }
}

enum class CardVisualStyle {
    ELEVATED_SOLID,
    SOFT_GRADIENT,
    GLASS_TRANSLUCENT,
    OUTLINED_NEON,
    MINIMAL_FLAT,
    LUXURY_BORDERED
}

enum class NavVisualStyle {
    BOTTOM_DOCKED,
    FLOATING_PILL,
    GLASS_BAR,
    MINIMAL_HAIRLINE
}

enum class ButtonVisualStyle {
    FILLED_SOLID,
    GRADIENT_PILL,
    OUTLINED_ACCENT,
    NEON_GLOW,
    LUXURY_GOLD
}

enum class HeroVisualStyle {
    LINEAR_GRADIENT,
    RADIAL_LUXURY,
    CYBER_GRID_BORDER,
    FROSTED_GLASS,
    MINIMAL_EDITORIAL
}

enum class RowVisualStyle {
    ROUNDED_CARD,
    GLASS_TILE,
    HAIRLINE_DIVIDED,
    NEON_ACCENTED
}

enum class ChartVisualStyle {
    ROUNDED_BAR,
    GLOW_PROGRESS,
    FLAT_SEGMENTED,
    LUXURY_THIN
}

enum class BuiltInThemeId(val id: String) {
    MIDNIGHT_PRO("midnight_pro"),
    ROYAL_PURPLE("royal_purple"),
    EMERALD("emerald"),
    AMOLED_LUXURY("amoled_luxury"),
    GLASSMORPHISM("glassmorphism"),
    CYBER_NEON("cyber_neon"),
    MINIMALIST("minimalist"),
    SUNSET("sunset"),
    OCEAN_GLASS("ocean_glass"),
    ROYAL_BURGUNDY("royal_burgundy");

    companion object {
        val DEFAULT = EMERALD

        fun fromId(id: String?): BuiltInThemeId? {
            if (id.isNullOrBlank()) return null
            // Backwards compatibility with legacy default room string
            if (id == "emerald-finance") return EMERALD
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
        }
    }
}

@JsonClass(generateAdapter = true)
data class CustomThemeDefinition(
    val id: String,
    val name: String,
    val baseThemeId: String = BuiltInThemeId.EMERALD.id,
    val accentHex: String = "#075B46",
    val preferDark: Boolean = false,
    val cardRadiusDp: Int = 20,
    val createdAt: Long = System.currentTimeMillis()
)

data class ThemeCustomizationState(
    val selectedThemeId: String = BuiltInThemeId.DEFAULT.id,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val reducedMotion: Boolean = false,
    val glassEffectsEnabled: Boolean = true,
    val customThemes: List<CustomThemeDefinition> = emptyList()
)

data class ThemeDescriptor(
    val id: String,
    val name: String,
    val tagline: String,
    val supportsLightAndDark: Boolean,
    val defaultDark: Boolean,
    val isCustom: Boolean = false,
    val customDefinition: CustomThemeDefinition? = null
)
