package com.gaikwad.expensetracker.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.biometricPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "biometric_security_prefs"
)

/**
 * Stores ONLY the user's boolean preference for biometric quick-unlock in Jetpack DataStore.
 * Never stores fingerprints, facial data, biometric templates, or PIN credentials.
 */
class BiometricPreferenceStore(context: Context) {

    private val dataStore = context.applicationContext.biometricPreferencesDataStore

    val biometricEnabledFlow: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            prefs[KEY_BIOMETRIC_ENABLED] ?: false
        }

    suspend fun isBiometricEnabled(): Boolean {
        return biometricEnabledFlow.first()
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_BIOMETRIC_ENABLED] = enabled
        }
    }

    companion object {
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_unlock_enabled")
    }
}
