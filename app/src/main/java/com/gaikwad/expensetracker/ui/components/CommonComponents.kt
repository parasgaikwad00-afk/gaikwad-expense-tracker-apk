package com.gaikwad.expensetracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gaikwad.expensetracker.data.model.Categories
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.ui.theme.ButtonVisualStyle
import com.gaikwad.expensetracker.ui.theme.CardVisualStyle
import com.gaikwad.expensetracker.ui.theme.ChartVisualStyle
import com.gaikwad.expensetracker.ui.theme.HeroVisualStyle
import com.gaikwad.expensetracker.ui.theme.RowVisualStyle

@Composable
fun FintechCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = AppTheme.tokens
    val resolvedBg = backgroundColor ?: tokens.cardBackground
    val resolvedBorder = borderColor ?: tokens.border
    val shape = tokens.cardShape

    val borderStroke = when (tokens.cardVisualStyle) {
        CardVisualStyle.MINIMAL_FLAT -> BorderStroke(1.dp, resolvedBorder)
        CardVisualStyle.OUTLINED_NEON -> BorderStroke(tokens.cardBorderWidth, resolvedBorder)
        CardVisualStyle.LUXURY_BORDERED -> BorderStroke(tokens.cardBorderWidth, resolvedBorder)
        CardVisualStyle.GLASS_TRANSLUCENT -> BorderStroke(tokens.cardBorderWidth, resolvedBorder)
        CardVisualStyle.ELEVATED_SOLID,
        CardVisualStyle.SOFT_GRADIENT -> BorderStroke(tokens.cardBorderWidth, resolvedBorder.copy(alpha = 0.65f))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape),
        colors = CardDefaults.cardColors(
            containerColor = if (tokens.cardVisualStyle == CardVisualStyle.SOFT_GRADIENT && backgroundColor == null) {
                Color.Transparent
            } else {
                resolvedBg
            }
        ),
        border = borderStroke,
        shape = shape,
        elevation = CardDefaults.cardElevation(defaultElevation = tokens.cardElevation)
    ) {
        val innerModifier = if (tokens.cardVisualStyle == CardVisualStyle.SOFT_GRADIENT && backgroundColor == null) {
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(tokens.cardBackground, tokens.cardSecondaryBackground)
                    )
                )
                .padding(18.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(18.dp)
        }
        Column(modifier = innerModifier) {
            content()
        }
    }
}

@Composable
fun EmeraldHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = AppTheme.tokens
    val heroCorner = (tokens.cardCornerRadius + 4.dp).coerceAtMost(30.dp)
    val heroShape = RoundedCornerShape(heroCorner)

    val heroBrush = when (tokens.heroVisualStyle) {
        HeroVisualStyle.RADIAL_LUXURY -> Brush.radialGradient(
            colors = tokens.heroGradientColors,
            center = Offset(180f, 80f),
            radius = 950f
        )
        HeroVisualStyle.CYBER_GRID_BORDER,
        HeroVisualStyle.FROSTED_GLASS,
        HeroVisualStyle.MINIMAL_EDITORIAL,
        HeroVisualStyle.LINEAR_GRADIENT -> Brush.linearGradient(colors = tokens.heroGradientColors)
    }

    val heroBorder = when (tokens.heroVisualStyle) {
        HeroVisualStyle.CYBER_GRID_BORDER -> BorderStroke(1.5.dp, tokens.heroAccent.copy(alpha = 0.7f))
        HeroVisualStyle.FROSTED_GLASS -> BorderStroke(1.2.dp, Color.White.copy(alpha = 0.35f))
        HeroVisualStyle.RADIAL_LUXURY -> BorderStroke(1.dp, tokens.heroAccent.copy(alpha = 0.45f))
        HeroVisualStyle.MINIMAL_EDITORIAL -> BorderStroke(1.dp, tokens.border)
        HeroVisualStyle.LINEAR_GRADIENT -> null
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(heroShape),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = heroBorder,
        shape = heroShape,
        elevation = CardDefaults.cardElevation(defaultElevation = tokens.heroElevation)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroBrush)
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
fun ThemedPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val tokens = AppTheme.tokens
    val border = when (tokens.buttonVisualStyle) {
        ButtonVisualStyle.NEON_GLOW -> BorderStroke(1.2.dp, tokens.accentGlowColor)
        ButtonVisualStyle.LUXURY_GOLD -> BorderStroke(1.dp, tokens.tertiary.copy(alpha = 0.65f))
        ButtonVisualStyle.OUTLINED_ACCENT -> BorderStroke(1.2.dp, tokens.primary)
        ButtonVisualStyle.FILLED_SOLID,
        ButtonVisualStyle.GRADIENT_PILL -> null
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        colors = themedPrimaryButtonColors(),
        shape = tokens.buttonShape,
        border = border,
        contentPadding = contentPadding,
        modifier = modifier,
        content = content
    )
}

@Composable
fun themedPrimaryButtonColors(): ButtonColors {
    val tokens = AppTheme.tokens
    return ButtonDefaults.buttonColors(
        containerColor = tokens.primary,
        contentColor = tokens.onPrimary
    )
}

@Composable
fun themedDangerButtonColors(): ButtonColors {
    val tokens = AppTheme.tokens
    return ButtonDefaults.buttonColors(
        containerColor = tokens.error,
        contentColor = tokens.onExpense
    )
}

@Composable
fun themedSwitchColors(): SwitchColors {
    val tokens = AppTheme.tokens
    return SwitchDefaults.colors(
        checkedThumbColor = tokens.onPrimary,
        checkedTrackColor = tokens.primary,
        uncheckedThumbColor = tokens.textSecondary,
        uncheckedTrackColor = tokens.surfaceVariant,
        uncheckedBorderColor = tokens.border
    )
}

@Composable
fun themedOutlinedTextFieldColors(): TextFieldColors {
    val tokens = AppTheme.tokens
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.primary,
        unfocusedBorderColor = tokens.border,
        focusedLabelColor = tokens.primary,
        unfocusedLabelColor = tokens.textSecondary,
        cursorColor = tokens.primary,
        focusedTextColor = tokens.textPrimary,
        unfocusedTextColor = tokens.textPrimary
    )
}

@Composable
fun ThemedProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = AppTheme.tokens.primary,
    height: Dp? = null
) {
    val tokens = AppTheme.tokens
    val resolvedHeight = height ?: when (tokens.chartVisualStyle) {
        ChartVisualStyle.LUXURY_THIN -> 5.dp
        ChartVisualStyle.GLOW_PROGRESS -> 9.dp
        ChartVisualStyle.FLAT_SEGMENTED -> 6.dp
        ChartVisualStyle.ROUNDED_BAR -> 8.dp
    }
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier
            .fillMaxWidth()
            .height(resolvedHeight)
            .clip(tokens.progressShape),
        color = color,
        trackColor = tokens.chartTrackColor,
        strokeCap = if (tokens.chartVisualStyle == ChartVisualStyle.FLAT_SEGMENTED ||
            tokens.chartVisualStyle == ChartVisualStyle.LUXURY_THIN
        ) {
            StrokeCap.Butt
        } else {
            StrokeCap.Round
        }
    )
}

@Composable
fun ThemedRowSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val tokens = AppTheme.tokens
    val rowRadius = (tokens.cardCornerRadius - 4.dp).coerceAtLeast(8.dp)
    val shape = RoundedCornerShape(rowRadius)
    val bgColor = when (tokens.rowVisualStyle) {
        RowVisualStyle.GLASS_TILE -> tokens.cardBackground
        RowVisualStyle.HAIRLINE_DIVIDED -> tokens.surface
        RowVisualStyle.NEON_ACCENTED -> tokens.cardBackground
        RowVisualStyle.ROUNDED_CARD -> tokens.cardBackground
    }
    val borderColor = when (tokens.rowVisualStyle) {
        RowVisualStyle.NEON_ACCENTED -> tokens.border.copy(alpha = 0.7f)
        RowVisualStyle.GLASS_TILE -> tokens.border
        RowVisualStyle.HAIRLINE_DIVIDED -> tokens.divider
        RowVisualStyle.ROUNDED_CARD -> tokens.border.copy(alpha = 0.45f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        color = bgColor,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (tokens.cardElevation > 0.dp) 1.dp else 0.dp
    ) {
        content()
    }
}

@Composable
fun CategoryBadge(
    category: String,
    modifier: Modifier = Modifier
) {
    val tokens = AppTheme.tokens
    val color = Categories.getColor(category)
    Surface(
        modifier = modifier,
        shape = tokens.chipShape,
        color = color.copy(alpha = if (tokens.isDark) 0.22f else 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = category,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = color,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                )
            )
        }
    }
}

@Composable
fun TagChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "tag_chip"
) {
    val tokens = AppTheme.tokens
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(tokens.chipShape)
            .clickable(onClick = onClick),
        shape = tokens.chipShape,
        color = if (isSelected) tokens.primary else tokens.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (isSelected) tokens.accentGlowColor else tokens.border.copy(alpha = 0.5f)
        )
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (isSelected) tokens.onPrimary else tokens.textSecondary,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}
