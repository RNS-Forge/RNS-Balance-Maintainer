package com.rns.balancemaintainer.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rns.balancemaintainer.data.model.AppAccount
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rns_session_prefs")

data class DashboardPreferences(
    val showKpiGrid: Boolean = true,
    val showQuickActions: Boolean = true,
    val showPersonBalances: Boolean = true,
    val showRecentTransactions: Boolean = true,
    val hiddenPersonIds: Set<Long> = emptySet(),
    val voiceCompanionEnabled: Boolean = false,
    val voiceStyle: String = "NATURAL",
    val voiceName: String = ""
)

@Singleton
class SessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val keyEmail = stringPreferencesKey("session_email")
    private val keyDisplayName = stringPreferencesKey("session_display_name")
    private val keyCreatedAt = longPreferencesKey("session_created_at")

    private val keyShowKpi = booleanPreferencesKey("dash_show_kpi")
    private val keyShowActions = booleanPreferencesKey("dash_show_actions")
    private val keyShowBalances = booleanPreferencesKey("dash_show_balances")
    private val keyShowTx = booleanPreferencesKey("dash_show_tx")
    private val keyHiddenPersons = stringSetPreferencesKey("dash_hidden_persons")
    private val keyVoiceCompanion = booleanPreferencesKey("voice_companion_enabled")
    private val keyVoiceStyle = stringPreferencesKey("voice_style")
    private val keyVoiceName = stringPreferencesKey("voice_name")

    suspend fun saveSession(account: AppAccount) {
        context.dataStore.edit { prefs ->
            prefs[keyEmail] = account.email
            prefs[keyDisplayName] = account.displayName
            prefs[keyCreatedAt] = account.createdAt
        }
    }

    suspend fun getSavedSession(): AppAccount? {
        val prefs = context.dataStore.data.first()
        val email = prefs[keyEmail] ?: return null
        val displayName = prefs[keyDisplayName] ?: email.substringBefore("@")
        val createdAt = prefs[keyCreatedAt] ?: System.currentTimeMillis()
        return AppAccount(
            email = email,
            displayName = displayName,
            passwordHash = "",
            isVerified = true,
            createdAt = createdAt
        )
    }

    suspend fun saveDashboardPreferences(dash: DashboardPreferences) {
        context.dataStore.edit { prefs ->
            prefs[keyShowKpi] = dash.showKpiGrid
            prefs[keyShowActions] = dash.showQuickActions
            prefs[keyShowBalances] = dash.showPersonBalances
            prefs[keyShowTx] = dash.showRecentTransactions
            prefs[keyHiddenPersons] = dash.hiddenPersonIds.map { it.toString() }.toSet()
            prefs[keyVoiceCompanion] = dash.voiceCompanionEnabled
            prefs[keyVoiceStyle] = dash.voiceStyle
            prefs[keyVoiceName] = dash.voiceName
        }
    }

    suspend fun getDashboardPreferences(): DashboardPreferences {
        val prefs = context.dataStore.data.first()
        val hidden = prefs[keyHiddenPersons]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        return DashboardPreferences(
            showKpiGrid = prefs[keyShowKpi] ?: true,
            showQuickActions = prefs[keyShowActions] ?: true,
            showPersonBalances = prefs[keyShowBalances] ?: true,
            showRecentTransactions = prefs[keyShowTx] ?: true,
            hiddenPersonIds = hidden,
            voiceCompanionEnabled = prefs[keyVoiceCompanion] ?: false,
            voiceStyle = prefs[keyVoiceStyle] ?: "NATURAL",
            voiceName = prefs[keyVoiceName] ?: ""
        )
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(keyEmail)
            prefs.remove(keyDisplayName)
            prefs.remove(keyCreatedAt)
        }
    }
}
