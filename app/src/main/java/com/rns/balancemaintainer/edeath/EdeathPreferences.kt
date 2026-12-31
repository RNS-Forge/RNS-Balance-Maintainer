package com.rns.balancemaintainer.edeath

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * Standalone preferences for Edeath background assistant.
 * Intentionally isolated from app DataStore, Supabase, and all ledger data.
 */
object EdeathPreferences {
    private const val PREFS_NAME = "edeath_standalone_prefs"
    private const val KEY_ENABLED = "edeath_enabled"

    fun isEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun startService(context: Context) {
        setEnabled(context, true)
        val intent = Intent(context, EdeathForegroundService::class.java)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopService(context: Context) {
        setEnabled(context, false)
        val intent = Intent(context, EdeathForegroundService::class.java).apply {
            action = EdeathForegroundService.ACTION_STOP_SERVICE
        }
        context.startService(intent)
    }
}
