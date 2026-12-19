package com.gaikwad.expensetracker.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalAppThemeTokens = staticCompositionLocalOf<AppThemeTokens> {
    BuiltInThemes.builtInTokens(BuiltInThemeId.DEFAULT, isDark = false)
}

object AppTheme {
    val tokens: AppThemeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalAppThemeTokens.current
}

@Composable
private fun animatedThemeColor(target: Color, reducedMotion: Boolean): Color {
    return if (reducedMotion) {
        target
    } else {
        animateColorAsState(
            targetValue = target,
            animationSpec = tween(durationMillis = 280),
            label = "theme_color_transition"
        ).value
    }
}

@Composable
fun GaikwadExpenseTrackerTheme(
    customization: ThemeCustomizationState = ThemeCustomizationState(),
    darkThemeOverride: Boolean? = null,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val rawTokens = remember(customization, systemDark, darkThemeOverride) {
        if (darkThemeOverride != null) {
            val overriddenMode = if (darkThemeOverride) AppearanceMode.DARK else AppearanceMode.LIGHT
            BuiltInThemes.resolveTokens(customization.copy(appearanceMode = overriddenMode), systemDark)
        } else {
            BuiltInThemes.resolveTokens(customization, systemDark)
        }
    }

    val reducedMotion = rawTokens.reducedMotion
    val animatedTokens = rawTokens.copy(
        primary = animatedThemeColor(rawTokens.primary, reducedMotion),
        onPrimary = animatedThemeColor(rawTokens.onPrimary, reducedMotion),
        primaryContainer = animatedThemeColor(rawTokens.primaryContainer, reducedMotion),
        onPrimaryContainer = animatedThemeColor(rawTokens.onPrimaryContainer, reducedMotion),
        secondary = animatedThemeColor(rawTokens.secondary, reducedMotion),
        onSecondary = animatedThemeColor(rawTokens.onSecondary, reducedMotion),
        background = animatedThemeColor(rawTokens.background, reducedMotion),
        surface = animatedThemeColor(rawTokens.surface, reducedMotion),
        surfaceVariant = animatedThemeColor(rawTokens.surfaceVariant, reducedMotion),
        cardBackground = animatedThemeColor(rawTokens.cardBackground, reducedMotion),
        textPrimary = animatedThemeColor(rawTokens.textPrimary, reducedMotion),
        textSecondary = animatedThemeColor(rawTokens.textSecondary, reducedMotion),
        border = animatedThemeColor(rawTokens.border, reducedMotion),
        navBackground = animatedThemeColor(rawTokens.navBackground, reducedMotion),
        navIndicator = animatedThemeColor(rawTokens.navIndicator, reducedMotion),
        dialogBackground = animatedThemeColor(rawTokens.dialogBackground, reducedMotion)
    )

    val colorScheme = animatedTokens.toMaterialColorScheme()
    val shapes = remember(animatedTokens.cardCornerRadius, animatedTokens.dialogCornerRadius, animatedTokens.chipCornerRadius) {
        animatedTokens.toMaterialShapes()
    }

    CompositionLocalProvider(LocalAppThemeTokens provides animatedTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = animatedTokens.typography,
            shapes = shapes,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    GaikwadExpenseTrackerTheme(
        customization = ThemeCustomizationState(
            selectedThemeId = BuiltInThemeId.EMERALD.id,
            appearanceMode = if (darkTheme) AppearanceMode.DARK else AppearanceMode.LIGHT
        ),
        content = content
    )
}
