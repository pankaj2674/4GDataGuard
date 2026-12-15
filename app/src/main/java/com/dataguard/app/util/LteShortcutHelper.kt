package com.dataguard.app.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast

object LteShortcutHelper {

    /**
     * Opens Android's hidden RadioInfo menu so the user can lock "LTE Only",
     * falling back to Mobile Network Settings if the OEM blocks RadioInfo.
     */
    fun openLteOnlyMenu(context: Context) {
        val candidates = listOf(
            ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo"),
            ComponentName("com.android.settings", "com.android.settings.RadioInfo")
        )

        for (component in candidates) {
            try {
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    setComponent(component)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Try next candidate
            }
        }

        // Fallback to Mobile Network Settings
        val fallbacks = listOf(
            Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )

        for (fallback in fallbacks) {
            try {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
                Toast.makeText(
                    context,
                    "Opened Network Settings (RadioInfo restricted on this device)",
                    Toast.LENGTH_SHORT
                ).show()
                return
            } catch (_: Exception) {
                // Try next fallback
            }
        }

        Toast.makeText(context, "Unable to open network settings", Toast.LENGTH_SHORT).show()
    }
}
