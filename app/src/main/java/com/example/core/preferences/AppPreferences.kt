package com.example.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "molvi_cnc_prefs")

class AppPreferences(private val context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
        val ACTIVE_DRAFT_ID = stringPreferencesKey("active_draft_id")
    }

    val biometricLockEnabled: Flow<Boolean> = appContext.dataStore.data
        .map { prefs -> prefs[Keys.BIOMETRIC_LOCK] ?: false }

    val activeDraftId: Flow<String?> = appContext.dataStore.data
        .map { prefs -> prefs[Keys.ACTIVE_DRAFT_ID] }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK] = enabled
        }
    }

    suspend fun setActiveDraftId(draftId: String?) {
        appContext.dataStore.edit { prefs ->
            if (draftId == null) prefs.remove(Keys.ACTIVE_DRAFT_ID)
            else prefs[Keys.ACTIVE_DRAFT_ID] = draftId
        }
    }

    suspend fun clearUserLocalData() {
        appContext.dataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_DRAFT_ID)
        }
    }
}
