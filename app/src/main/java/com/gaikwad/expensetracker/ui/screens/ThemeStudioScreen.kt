package com.gaikwad.expensetracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaikwad.expensetracker.ui.components.EmeraldHeroCard
import com.gaikwad.expensetracker.ui.components.FintechCard
import com.gaikwad.expensetracker.ui.components.ThemedPrimaryButton
import com.gaikwad.expensetracker.ui.components.ThemedProgressBar
import com.gaikwad.expensetracker.ui.components.ThemedRowSurface
import com.gaikwad.expensetracker.ui.components.themedOutlinedTextFieldColors
import com.gaikwad.expensetracker.ui.components.themedSwitchColors
import com.gaikwad.expensetracker.ui.theme.AppTheme
import com.gaikwad.expensetracker.ui.theme.AppThemeTokens
import com.gaikwad.expensetracker.ui.theme.AppearanceMode
import com.gaikwad.expensetracker.ui.theme.BuiltInThemeId
import com.gaikwad.expensetracker.ui.theme.BuiltInThemes
import com.gaikwad.expensetracker.ui.theme.CustomThemeDefinition
import com.gaikwad.expensetracker.ui.theme.GaikwadExpenseTrackerTheme
import com.gaikwad.expensetracker.ui.theme.ThemeContrastUtils
import com.gaikwad.expensetracker.ui.theme.ThemeCustomizationState

@Composable
fun ThemeStudioScreen(
    customization: ThemeCustomizationState,
    previewThemeId: String?,
    previewAppearanceMode: AppearanceMode?,
    onBack: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onPreviewTheme: (String, AppearanceMode?) -> Unit,
    onClearPreview: () -> Unit,
    onApplyPreview: () -> Unit,
    onSetAppearanceMode: (AppearanceMode) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetGlassEffects: (Boolean) -> Unit,
    onSaveCustomTheme: (name: String, baseThemeId: String, accentHex: String, preferDark: Boolean, cardRadiusDp: Int, editingId: String?) -> Boolean,
    onRenameCustomTheme: (String, String) -> Unit,
    onDuplicateTheme: (String) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onResetToDefault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = AppTheme.tokens
    val systemDark = isSystemInDarkTheme()

    var isCustomBuilderOpen by remember { mutableStateOf(false) }
    var editingCustomTheme by remember { mutableStateOf<CustomThemeDefinition?>(null) }
    var renamingCustomTheme by remember { mutableStateOf<CustomThemeDefinition?>(null) }

    if (previewThemeId != null) {
        val effectivePreviewState = customization.copy(
            selectedThemeId = previewThemeId,
            appearanceMode = previewAppearanceMode ?: customization.appearanceMode
        )
        FullScreenThemePreviewOverlay(
            previewState = effectivePreviewState,
            themeName = BuiltInThemes.DESCRIPTORS.firstOrNull { it.id == previewThemeId }?.name
                ?: customization.customThemes.firstOrNull { it.id == previewThemeId }?.name
                ?: "Theme Preview",
            onTogglePreviewMode = { mode ->
                onPreviewTheme(previewThemeId, mode)
            },
            onBack = onClearPreview,
            onApply = onApplyPreview,
            onCustomize = {
                onDuplicateTheme(previewThemeId)
            }
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("theme_studio_list"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("theme_studio_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings",
                            tint = tokens.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Theme Studio",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Complete app-wide visual design engine",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                }

                TextButton(
                    onClick = onResetToDefault,
                    modifier = Modifier.testTag("reset_default_theme_btn")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Theme Summary Card
        item {
            EmeraldHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CURRENTLY ACTIVE THEME",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = tokens.heroTextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tokens.themeName,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = tokens.heroAccent,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            modifier = Modifier.testTag("theme_studio_active_name")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${tokens.headingFontLabel} / ${tokens.bodyFontLabel} • ${if (tokens.isDark) "Dark" else "Light"} • ${tokens.cardVisualStyle.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.heroTextSecondary)
                        )
                    }

                    ThemedPrimaryButton(
                        onClick = {
                            editingCustomTheme = null
                            isCustomBuilderOpen = true
                        },
                        modifier = Modifier.testTag("open_create_custom_theme_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Custom", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Appearance Variant & Accessibility Preferences
        item {
            FintechCard {
                Text(
                    text = "Appearance & Accessibility",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (mode in AppearanceMode.entries) {
                        val selected = customization.appearanceMode == mode
                        Button(
                            onClick = { onSetAppearanceMode(mode) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) tokens.primary else tokens.surfaceVariant,
                                contentColor = if (selected) tokens.onPrimary else tokens.textSecondary
                            ),
                            shape = tokens.buttonShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("appearance_mode_${mode.name}")
                        ) {
                            Text(mode.label, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reduced Motion",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Instant transitions without color animations",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                    Switch(
                        checked = customization.reducedMotion,
                        onCheckedChange = onSetReducedMotion,
                        colors = themedSwitchColors(),
                        modifier = Modifier.testTag("reduced_motion_switch")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Translucent Glass Layers",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Disable for crisp opaque surfaces on older devices",
                            style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                        )
                    }
                    Switch(
                        checked = customization.glassEffectsEnabled,
                        onCheckedChange = onSetGlassEffects,
                        colors = themedSwitchColors(),
                        modifier = Modifier.testTag("glass_effects_switch")
                    )
                }
            }
        }

        // Custom Themes Section (if user created or duplicated any)
        if (customization.customThemes.isNotEmpty()) {
            item {
                Text(
                    text = "Your Custom Themes (${customization.customThemes.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            items(customization.customThemes, key = { it.id }) { customDef ->
                val previewTokens = remember(customDef, customization.appearanceMode, systemDark, customization.glassEffectsEnabled) {
                    BuiltInThemes.buildCustomTokens(
                        customDef = customDef,
                        appearanceMode = customization.appearanceMode,
                        systemDark = systemDark,
                        reducedMotion = true,
                        glassEffectsEnabled = customization.glassEffectsEnabled
                    )
                }
                val isActive = customization.selectedThemeId == customDef.id

                ThemeGalleryCard(
                    themeId = customDef.id,
                    title = customDef.name,
                    subtitle = "Custom (${BuiltInThemes.DESCRIPTORS.firstOrNull { it.id == customDef.baseThemeId }?.name ?: "Base"}) • ${customDef.accentHex}",
                    previewTokens = previewTokens,
                    isActive = isActive,
                    isCustom = true,
                    onPreview = { onPreviewTheme(customDef.id, null) },
                    onApply = { onSelectTheme(customDef.id) },
                    onDuplicate = { onDuplicateTheme(customDef.id) },
                    onRename = { renamingCustomTheme = customDef },
                    onEditCustom = {
                        editingCustomTheme = customDef
                        isCustomBuilderOpen = true
                    },
                    onDelete = { onDeleteCustomTheme(customDef.id) }
                )
            }
        }

        // Built-In 10 Themes Gallery
        item {
            Text(
                text = "Design Systems Gallery (10 Themes)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        items(BuiltInThemes.DESCRIPTORS, key = { it.id }) { desc ->
            val previewTokens = remember(desc.id, customization.appearanceMode, systemDark, customization.glassEffectsEnabled) {
                BuiltInThemes.resolveTokens(
                    customization.copy(selectedThemeId = desc.id),
                    systemDark = systemDark
                )
            }
            val isActive = customization.selectedThemeId == desc.id

            ThemeGalleryCard(
                themeId = desc.id,
                title = desc.name,
                subtitle = desc.tagline,
                previewTokens = previewTokens,
                isActive = isActive,
                isCustom = false,
                onPreview = { onPreviewTheme(desc.id, null) },
                onApply = { onSelectTheme(desc.id) },
                onDuplicate = { onDuplicateTheme(desc.id) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    if (isCustomBuilderOpen) {
        CustomThemeBuilderDialog(
            initialCustom = editingCustomTheme,
            currentThemeId = customization.selectedThemeId,
            onDismiss = {
                isCustomBuilderOpen = false
                editingCustomTheme = null
            },
            onSave = { name, baseId, hex, preferDark, radius ->
                val ok = onSaveCustomTheme(name, baseId, hex, preferDark, radius, editingCustomTheme?.id)
                if (ok) {
                    isCustomBuilderOpen = false
                    editingCustomTheme = null
                }
                ok
            }
        )
    }

    val renameTarget = renamingCustomTheme
    if (renameTarget != null) {
        RenameCustomThemeDialog(
            currentName = renameTarget.name,
            onDismiss = { renamingCustomTheme = null },
            onRename = { newName ->
                onRenameCustomTheme(renameTarget.id, newName)
                renamingCustomTheme = null
            }
        )
    }
}

@Composable
private fun ThemeGalleryCard(
    themeId: String,
    title: String,
    subtitle: String,
    previewTokens: AppThemeTokens,
    isActive: Boolean,
    isCustom: Boolean,
    onPreview: () -> Unit,
    onApply: () -> Unit,
    onDuplicate: () -> Unit,
    onRename: (() -> Unit)? = null,
    onEditCustom: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val activeTokens = AppTheme.tokens
    val cardBorder = if (isActive) activeTokens.primary else previewTokens.border

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(previewTokens.cardShape)
            .clickable { onPreview() }
            .testTag("theme_card_$themeId"),
        shape = previewTokens.cardShape,
        colors = CardDefaults.cardColors(containerColor = previewTokens.background),
        border = BorderStroke(if (isActive) 2.2.dp else 1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActive) 4.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = previewTokens.typography.titleLarge.copy(
                                color = previewTokens.textPrimary,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isActive) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = previewTokens.chipShape,
                                color = previewTokens.primary,
                                modifier = Modifier.testTag("active_theme_badge_$themeId")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Active",
                                        tint = previewTokens.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Active",
                                        style = previewTokens.typography.labelSmall.copy(
                                            color = previewTokens.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = previewTokens.typography.bodySmall.copy(color = previewTokens.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        previewTokens.primary,
                        previewTokens.secondary,
                        previewTokens.income,
                        previewTokens.expense
                    ).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(swatch)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mini Visual Mockup Strip reflecting actual theme hero + card + typography
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .clip(previewTokens.cardShape)
                        .background(Brush.linearGradient(previewTokens.heroGradientColors))
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            text = "Balance",
                            style = previewTokens.typography.labelSmall.copy(color = previewTokens.heroTextSecondary)
                        )
                        Text(
                            text = "₹48,250",
                            style = previewTokens.typography.titleMedium.copy(
                                color = previewTokens.heroAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = previewTokens.cardShape,
                    color = previewTokens.cardBackground,
                    border = BorderStroke(1.dp, previewTokens.border)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "+₹12,000",
                            style = previewTokens.typography.labelMedium.copy(
                                color = previewTokens.income,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "-₹1,450",
                            style = previewTokens.typography.labelMedium.copy(
                                color = previewTokens.expense,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPreview,
                    shape = previewTokens.buttonShape,
                    border = BorderStroke(1.dp, previewTokens.border),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preview_theme_$themeId")
                ) {
                    Icon(
                        Icons.Default.Visibility,
                        contentDescription = null,
                        tint = previewTokens.textPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", color = previewTokens.textPrimary, maxLines = 1)
                }

                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = previewTokens.primary,
                        contentColor = previewTokens.onPrimary
                    ),
                    shape = previewTokens.buttonShape,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apply_theme_$themeId")
                ) {
                    Text(if (isActive) "Applied" else "Apply", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                IconButton(
                    onClick = onDuplicate,
                    modifier = Modifier.testTag("duplicate_theme_$themeId")
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Duplicate $title",
                        tint = previewTokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (isCustom && onRename != null && onEditCustom != null && onDelete != null) {
                    IconButton(
                        onClick = onEditCustom,
                        modifier = Modifier.testTag("edit_custom_theme_$themeId")
                    ) {
                        Icon(
                            Icons.Default.Palette,
                            contentDescription = "Edit $title colors",
                            tint = previewTokens.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRename,
                        modifier = Modifier.testTag("rename_theme_$themeId")
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Rename $title",
                            tint = previewTokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_theme_$themeId")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete $title",
                            tint = previewTokens.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenThemePreviewOverlay(
    previewState: ThemeCustomizationState,
    themeName: String,
    onTogglePreviewMode: (AppearanceMode) -> Unit,
    onBack: () -> Unit,
    onApply: () -> Unit,
    onCustomize: () -> Unit
) {
    GaikwadExpenseTrackerTheme(customization = previewState) {
        val tokens = AppTheme.tokens
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(tokens.canvasGradientColors))
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .testTag("fullscreen_theme_preview")
        ) {
            // Preview Control Header
            FintechCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("preview_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close preview", tint = tokens.primary)
                        }
                        Column {
                            Text(
                                text = "Previewing: $themeName",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${tokens.headingFontLabel} • ${if (tokens.isDark) "Dark" else "Light"} variant",
                                style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(AppearanceMode.LIGHT, AppearanceMode.DARK).forEach { mode ->
                            val selected = (mode == AppearanceMode.DARK) == tokens.isDark
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(tokens.chipShape)
                                    .clickable { onTogglePreviewMode(mode) }
                                    .testTag("preview_toggle_${mode.name}"),
                                shape = tokens.chipShape,
                                color = if (selected) tokens.primary else tokens.surfaceVariant
                            ) {
                                Text(
                                    text = mode.label,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (selected) tokens.onPrimary else tokens.textSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Sample Hero Card
            EmeraldHeroCard {
                Text(
                    text = "Sample Net Cashflow",
                    style = MaterialTheme.typography.labelMedium.copy(color = tokens.heroTextSecondary)
                )
                Text(
                    text = "₹64,820.00",
                    style = MaterialTheme.typography.displayLarge.copy(
                        color = tokens.heroAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = tokens.cardShape,
                        color = tokens.heroTileBackground
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Income", style = MaterialTheme.typography.labelSmall.copy(color = tokens.heroTextSecondary))
                            Text("+₹95,000", style = MaterialTheme.typography.titleMedium.copy(color = tokens.heroTextPrimary, fontWeight = FontWeight.Bold))
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = tokens.cardShape,
                        color = tokens.heroTileBackground
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Expense", style = MaterialTheme.typography.labelSmall.copy(color = tokens.heroTextSecondary))
                            Text("-₹30,180", style = MaterialTheme.typography.titleMedium.copy(color = tokens.heroTextPrimary, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Sample Budget Bar Card
            FintechCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Monthly Budget Pacing", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text("62%", style = MaterialTheme.typography.titleMedium.copy(color = tokens.primary, fontWeight = FontWeight.Bold))
                }
                Spacer(modifier = Modifier.height(8.dp))
                ThemedProgressBar(progress = 0.62f, color = tokens.primary)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Sample Transaction Rows
            ThemedRowSurface(onClick = {}) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Salary Deposit", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("Bank Transfer • Income", style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary))
                    }
                    Text("+₹95,000", style = MaterialTheme.typography.titleMedium.copy(color = tokens.income, fontWeight = FontWeight.Bold))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ThemedRowSurface(onClick = {}) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Whole Foods Market", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("UPI • Food & Dining", style = MaterialTheme.typography.bodySmall.copy(color = tokens.textSecondary))
                    }
                    Text("-₹1,450", style = MaterialTheme.typography.titleMedium.copy(color = tokens.expense, fontWeight = FontWeight.Bold))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Sample Navigation Strip
            Surface(
                shape = tokens.cardShape,
                color = tokens.navBackground,
                border = BorderStroke(1.dp, tokens.navBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = tokens.navItemShape,
                        color = tokens.navIndicator
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Home, contentDescription = null, tint = tokens.navSelectedIcon, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Home", style = MaterialTheme.typography.labelMedium.copy(color = tokens.navSelectedIcon, fontWeight = FontWeight.Bold))
                        }
                    }
                    Icon(Icons.Default.Savings, contentDescription = null, tint = tokens.navUnselectedIcon, modifier = Modifier.size(20.dp))
                    Icon(Icons.Default.Palette, contentDescription = null, tint = tokens.navUnselectedIcon, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCustomize,
                    shape = tokens.buttonShape,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preview_customize_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Remix Copy")
                }

                ThemedPrimaryButton(
                    onClick = onApply,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("preview_apply_btn")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Theme", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
private fun CustomThemeBuilderDialog(
    initialCustom: CustomThemeDefinition?,
    currentThemeId: String,
    onDismiss: () -> Unit,
    onSave: (name: String, baseThemeId: String, accentHex: String, preferDark: Boolean, cardRadiusDp: Int) -> Boolean
) {
    val tokens = AppTheme.tokens
    var name by remember { mutableStateOf(initialCustom?.name ?: "My Signature Theme") }
    var baseThemeId by remember {
        mutableStateOf(
            initialCustom?.baseThemeId
                ?: BuiltInThemeId.fromId(currentThemeId)?.id
                ?: BuiltInThemeId.DEFAULT.id
        )
    }
    var accentHex by remember { mutableStateOf(initialCustom?.accentHex ?: "#0D9488") }
    var preferDark by remember { mutableStateOf(initialCustom?.preferDark ?: tokens.isDark) }
    var cardRadiusDp by remember { mutableIntStateOf(initialCustom?.cardRadiusDp ?: 20) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val presetHexes = listOf(
        "#075B46",
        "#2563EB",
        "#7C3AED",
        "#D4AF37",
        "#00F5D4",
        "#EA580C",
        "#0284C7",
        "#881337",
        "#E11D48"
    )
    val parsedColor = ThemeContrastUtils.parseHexColorOrNull(accentHex)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.dialogBackground,
        shape = tokens.dialogShape,
        title = {
            Text(
                text = if (initialCustom == null) "Create Custom Theme" else "Edit Custom Theme",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    label = { Text("Theme Name") },
                    colors = themedOutlinedTextFieldColors(),
                    shape = tokens.textFieldShape,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_theme_name_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Base Visual Layout",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (desc in BuiltInThemes.DESCRIPTORS) {
                        val selected = baseThemeId == desc.id
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(tokens.chipShape)
                                .clickable { baseThemeId = desc.id }
                                .testTag("custom_base_${desc.id}"),
                            shape = tokens.chipShape,
                            color = if (selected) tokens.primary else tokens.surfaceVariant
                        ) {
                            Text(
                                text = desc.name,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (selected) tokens.onPrimary else tokens.textSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Accent Color Swatches",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (hex in presetHexes) {
                        val col = ThemeContrastUtils.parseHexColorOrNull(hex) ?: Color.Gray
                        val isSel = accentHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(col)
                                .clickable {
                                    accentHex = hex
                                    errorText = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSel) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Selected $hex",
                                    tint = ThemeContrastUtils.bestOnColor(col),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = accentHex,
                    onValueChange = {
                        accentHex = it
                        errorText = null
                    },
                    label = { Text("Custom Accent HEX (#RRGGBB)") },
                    placeholder = { Text("#2563EB") },
                    trailingIcon = {
                        if (parsedColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(parsedColor)
                            )
                        }
                    },
                    colors = themedOutlinedTextFieldColors(),
                    shape = tokens.textFieldShape,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_theme_hex_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Prefer Dark Surface",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Switch(
                        checked = preferDark,
                        onCheckedChange = { preferDark = it },
                        colors = themedSwitchColors(),
                        modifier = Modifier.testTag("custom_theme_dark_switch")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Corner Radius",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(10, 16, 22, 26).forEach { r ->
                        val selected = cardRadiusDp == r
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { cardRadiusDp = r },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) tokens.primary else tokens.surfaceVariant
                        ) {
                            Text(
                                text = "${r}dp",
                                modifier = Modifier.padding(vertical = 8.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (selected) tokens.onPrimary else tokens.textSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = tokens.error,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("custom_theme_error_text")
                    )
                }
            }
        },
        confirmButton = {
            ThemedPrimaryButton(
                onClick = {
                    if (name.trim().isBlank()) {
                        errorText = "Please enter a theme name."
                    } else if (ThemeContrastUtils.parseHexColorOrNull(accentHex) == null) {
                        errorText = "Please enter a valid 6-digit HEX color like #2563EB."
                    } else {
                        val saved = onSave(name.trim(), baseThemeId, accentHex.trim(), preferDark, cardRadiusDp)
                        if (!saved) {
                            errorText = "Unable to parse HEX color."
                        }
                    }
                },
                modifier = Modifier.testTag("save_custom_theme_btn")
            ) {
                Text("Save & Apply", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun RenameCustomThemeDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    val tokens = AppTheme.tokens
    var name by remember { mutableStateOf(currentName) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.dialogBackground,
        shape = tokens.dialogShape,
        title = { Text("Rename Custom Theme", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Theme Name") },
                    colors = themedOutlinedTextFieldColors(),
                    shape = tokens.textFieldShape,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_theme_input")
                )
                if (error != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(color = tokens.error)
                    )
                }
            }
        },
        confirmButton = {
            ThemedPrimaryButton(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isBlank()) {
                        error = "Please enter a theme name."
                    } else {
                        onRename(trimmed)
                    }
                },
                modifier = Modifier.testTag("confirm_rename_theme_btn")
            ) {
                Text("Rename", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
