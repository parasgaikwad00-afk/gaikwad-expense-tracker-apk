package com.gaikwad.expensetracker.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.themePreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_theme_prefs"
)

class ThemePreferenceStore(private val context: Context) {

    private object Keys {
        val SELECTED_THEME_ID = stringPreferencesKey("selected_theme_id")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val GLASS_EFFECTS_ENABLED = booleanPreferencesKey("glass_effects_enabled")
        val CUSTOM_THEMES_JSON = stringPreferencesKey("custom_themes_json")
    }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val customListType = Types.newParameterizedType(
        List::class.java,
        CustomThemeDefinition::class.java
    )
    private val customListAdapter = moshi.adapter<List<CustomThemeDefinition>>(customListType)

    val themeStateFlow: Flow<ThemeCustomizationState> = context.themePreferencesDataStore.data
        .map { prefs -> mapPrefsToState(prefs) }

    suspend fun getThemeState(): ThemeCustomizationState {
        return mapPrefsToState(context.themePreferencesDataStore.data.first())
    }

    suspend fun setSelectedThemeId(themeId: String) {
        context.themePreferencesDataStore.edit { prefs ->
            prefs[Keys.SELECTED_THEME_ID] = themeId
        }
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        context.themePreferencesDataStore.edit { prefs ->
            prefs[Keys.APPEARANCE_MODE] = mode.name
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.themePreferencesDataStore.edit { prefs ->
            prefs[Keys.REDUCED_MOTION] = enabled
        }
    }

    suspend fun setGlassEffectsEnabled(enabled: Boolean) {
        context.themePreferencesDataStore.edit { prefs ->
            prefs[Keys.GLASS_EFFECTS_ENABLED] = enabled
        }
    }

    suspend fun upsertCustomTheme(definition: CustomThemeDefinition, selectImmediately: Boolean = true) {
        context.themePreferencesDataStore.edit { prefs ->
            val current = parseCustomThemes(prefs[Keys.CUSTOM_THEMES_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == definition.id }
            if (idx >= 0) {
                current[idx] = definition
            } else {
                current.add(0, definition)
            }
            prefs[Keys.CUSTOM_THEMES_JSON] = customListAdapter.toJson(current)
            if (selectImmediately) {
                prefs[Keys.SELECTED_THEME_ID] = definition.id
            }
        }
    }

    suspend fun renameCustomTheme(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        context.themePreferencesDataStore.edit { prefs ->
            val updated = parseCustomThemes(prefs[Keys.CUSTOM_THEMES_JSON]).map {
                if (it.id == id) it.copy(name = trimmed) else it
            }
            prefs[Keys.CUSTOM_THEMES_JSON] = customListAdapter.toJson(updated)
        }
    }

    suspend fun deleteCustomTheme(id: String) {
        context.themePreferencesDataStore.edit { prefs ->
            val updated = parseCustomThemes(prefs[Keys.CUSTOM_THEMES_JSON])
                .filterNot { it.id == id }
            prefs[Keys.CUSTOM_THEMES_JSON] = customListAdapter.toJson(updated)
            if (prefs[Keys.SELECTED_THEME_ID] == id) {
                prefs[Keys.SELECTED_THEME_ID] = BuiltInThemeId.DEFAULT.id
            }
        }
    }

    suspend fun resetToDefault() {
        context.themePreferencesDataStore.edit { prefs ->
            prefs[Keys.SELECTED_THEME_ID] = BuiltInThemeId.DEFAULT.id
            prefs[Keys.APPEARANCE_MODE] = AppearanceMode.SYSTEM.name
            prefs[Keys.REDUCED_MOTION] = false
            prefs[Keys.GLASS_EFFECTS_ENABLED] = true
        }
    }

    private fun mapPrefsToState(prefs: Preferences): ThemeCustomizationState {
        return ThemeCustomizationState(
            selectedThemeId = prefs[Keys.SELECTED_THEME_ID] ?: BuiltInThemeId.DEFAULT.id,
            appearanceMode = AppearanceMode.fromStored(prefs[Keys.APPEARANCE_MODE]),
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            glassEffectsEnabled = prefs[Keys.GLASS_EFFECTS_ENABLED] ?: true,
            customThemes = parseCustomThemes(prefs[Keys.CUSTOM_THEMES_JSON])
        )
    }

    private fun parseCustomThemes(raw: String?): List<CustomThemeDefinition> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            customListAdapter.fromJson(raw).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
