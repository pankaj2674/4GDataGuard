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

    var isVpnEnabled: Boolean
        get() = prefs.getBoolean(KEY_VPN_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_VPN_ENABLED, value).apply()

    var selectedPingServer: String
        get() = prefs.getString(KEY_PING_SERVER, PING_AUTO) ?: PING_AUTO
        set(value) = prefs.edit().putString(KEY_PING_SERVER, value).apply()

    var turboModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_TURBO_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_TURBO_MODE, value).apply()

    var alert80SentDate: String
        get() = prefs.getString(KEY_ALERT_80_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ALERT_80_DATE, value).apply()

    companion object {
        const val DEFAULT_LIMIT_MB = 2048
        const val PING_AUTO = "AUTO"
        private const val KEY_BLOCKED_PACKAGES = "blocked_packages"
        private const val KEY_FOCUS_MODE = "focus_mode_enabled"
        private const val KEY_FOCUS_ALLOWED = "focus_allowed_packages"
        private const val KEY_DAILY_LIMIT_MB = "daily_limit_mb"
        private const val KEY_ALERT_80_DATE = "alert_80_sent_date"
        private const val KEY_VPN_ENABLED = "vpn_enabled"
        private const val KEY_PING_SERVER = "selected_ping_server"
        private const val KEY_TURBO_MODE = "turbo_mode_enabled"
    }
}
