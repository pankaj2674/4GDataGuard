package com.dataguard.app.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("dataguard_prefs", Context.MODE_PRIVATE)

    var blockedPackages: Set<String>
        get() = prefs.getStringSet(KEY_BLOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_BLOCKED_PACKAGES, value).apply()

    var focusModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_FOCUS_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_FOCUS_MODE, value).apply()

    var focusAllowedPackages: Set<String>
        get() = prefs.getStringSet(KEY_FOCUS_ALLOWED, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_FOCUS_ALLOWED, value).apply()

    var dailyLimitMb: Int
        get() = prefs.getInt(KEY_DAILY_LIMIT_MB, DEFAULT_LIMIT_MB)
        set(value) = prefs.edit().putInt(KEY_DAILY_LIMIT_MB, value.coerceAtLeast(100)).apply()

    var alert80SentDate: String
        get() = prefs.getString(KEY_ALERT_80_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ALERT_80_DATE, value).apply()

    companion object {
        const val DEFAULT_LIMIT_MB = 2048
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_FOCUS_MODE = "focus_mode_enabled"
        private const val KEY_FOCUS_ALLOWED = "focus_allowed_packages"
        private const val KEY_DAILY_LIMIT_MB = "daily_limit_mb"
        private const val KEY_ALERT_80_DATE = "alert_80_sent_date"
    }
}
