package com.gaikwad.expensetracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

@Immutable
data class AppThemeTokens(
    val themeId: String,
    val themeName: String,
    val isDark: Boolean,
    val supportsLightDarkToggle: Boolean,
    // A. Colors
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val background: Color,
    val canvasGradientColors: List<Color>,
    val surface: Color,
    val surfaceVariant: Color,
    val cardBackground: Color,
    val cardSecondaryBackground: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val divider: Color,
    val income: Color,
    val onIncome: Color,
    val expense: Color,
    val onExpense: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val heroGradientColors: List<Color>,
    val heroTextPrimary: Color,
    val heroTextSecondary: Color,
    val heroAccent: Color,
    val heroTileBackground: Color,
    val navBackground: Color,
    val navIndicator: Color,
    val navSelectedIcon: Color,
    val navSelectedText: Color,
    val navUnselectedIcon: Color,
    val navUnselectedText: Color,
    val navBorder: Color,
    val dialogBackground: Color,
    val dialogBorder: Color,
    val accentGlowColor: Color,
    val chartTrackColor: Color,
    // B. Typography
    val headingFontLabel: String,
    val bodyFontLabel: String,
    val typography: Typography,
    // C. Shapes & Radii
    val cardCornerRadius: Dp,
    val buttonCornerRadius: Dp,
    val dialogCornerRadius: Dp,
    val textFieldCornerRadius: Dp,
    val navItemCornerRadius: Dp,
    val chipCornerRadius: Dp,
    val progressCornerRadius: Dp,
    // D & E. Component Styles & Visual Effects
    val cardBorderWidth: Dp,
    val cardElevation: Dp,
    val heroElevation: Dp,
    val cardAlpha: Float,
    val cardVisualStyle: CardVisualStyle,
    val buttonVisualStyle: ButtonVisualStyle,
    val navVisualStyle: NavVisualStyle,
    val heroVisualStyle: HeroVisualStyle,
    val rowVisualStyle: RowVisualStyle,
    val chartVisualStyle: ChartVisualStyle,
    val reducedMotion: Boolean = false,
    val glassEffectsEnabled: Boolean = true
) {
    val cardShape: Shape get() = RoundedCornerShape(cardCornerRadius)
    val buttonShape: Shape get() = RoundedCornerShape(buttonCornerRadius)
    val dialogShape: Shape get() = RoundedCornerShape(dialogCornerRadius)
    val textFieldShape: Shape get() = RoundedCornerShape(textFieldCornerRadius)
    val navItemShape: Shape get() = RoundedCornerShape(navItemCornerRadius)
    val chipShape: Shape get() = RoundedCornerShape(chipCornerRadius)
    val progressShape: Shape get() = RoundedCornerShape(progressCornerRadius)

    fun toMaterialShapes(): Shapes = Shapes(
        extraSmall = RoundedCornerShape((chipCornerRadius - 2.dp).coerceAtLeast(4.dp)),
        small = RoundedCornerShape(chipCornerRadius),
        medium = RoundedCornerShape(cardCornerRadius),
        large = RoundedCornerShape(dialogCornerRadius),
        extraLarge = RoundedCornerShape((dialogCornerRadius + 4.dp).coerceAtMost(32.dp))
    )

    fun toMaterialColorScheme(): ColorScheme {
        return if (isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                tertiary = tertiary,
                onTertiary = onTertiary,
                background = background,
                onBackground = textPrimary,
                surface = surface,
                onSurface = textPrimary,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = textSecondary,
                outline = border,
                outlineVariant = divider,
                error = error,
                onError = Color.White,
                surfaceContainerHigh = dialogBackground
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                tertiary = tertiary,
                onTertiary = onTertiary,
                background = background,
                onBackground = textPrimary,
                surface = surface,
                onSurface = textPrimary,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = textSecondary,
                outline = border,
                outlineVariant = divider,
                error = error,
                onError = Color.White,
                surfaceContainerHigh = dialogBackground
            )
        }
    }
}

object ThemeContrastUtils {
    fun relativeLuminance(color: Color): Double {
        fun channel(c: Float): Double {
            val d = c.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val bright = max(l1, l2)
        val dark = min(l1, l2)
        return (bright + 0.05) / (dark + 0.05)
    }

    fun bestOnColor(background: Color): Color {
        val white = Color.White
        val darkInk = Color(0xFF0A101D)
        return if (contrastRatio(white, background) >= contrastRatio(darkInk, background)) {
            white
        } else {
            darkInk
        }
    }

    fun ensureReadableForeground(
        foreground: Color,
        background: Color,
        minRatio: Double = 4.5
    ): Color {
        if (contrastRatio(foreground, background) >= minRatio) return foreground
        val bgIsDark = relativeLuminance(background) < 0.45
        val target = if (bgIsDark) Color.White else Color(0xFF090D16)
        var step = 0.1f
        while (step <= 1.0f) {
            val blended = lerpColor(foreground, target, step)
            if (contrastRatio(blended, background) >= minRatio) {
                return blended
            }
            step += 0.1f
        }
        return target
    }

    fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
        val f = fraction.coerceIn(0f, 1f)
        return Color(
            red = start.red + (stop.red - start.red) * f,
            green = start.green + (stop.green - start.green) * f,
            blue = start.blue + (stop.blue - start.blue) * f,
            alpha = start.alpha + (stop.alpha - start.alpha) * f
        )
    }

    fun parseHexColorOrNull(raw: String): Color? {
        val cleaned = raw.trim().removePrefix("#")
        if (cleaned.length != 6 && cleaned.length != 8) return null
        return try {
            val value = cleaned.toLong(16)
            if (cleaned.length == 6) {
                Color((0xFF000000L or value).toInt())
            } else {
                Color(value.toInt())
            }
        } catch (_: Exception) {
            null
        }
    }

    fun toHexString(color: Color): String {
        val rgb = color.toArgb() and 0x00FFFFFF
        return String.format("#%06X", rgb)
    }
}
