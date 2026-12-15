package com.dataguard.app.monitor

import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.Build
import android.os.Process
import androidx.core.app.NotificationCompat
import com.dataguard.app.data.PreferencesManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyUsageResult(
    val usedMb: Long,
    val limitMb: Int,
    val isFromNetworkStats: Boolean
)

object DataUsageTracker {

    private const val ALERT_CHANNEL_ID = "dataguard_alerts"
    private const val ALERT_NOTIFICATION_ID = 2001

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getTodayMobileUsage(context: Context, prefs: PreferencesManager): DailyUsageResult {
        val limitMb = prefs.dailyLimitMb
        var usedBytes = 0L
        var fromNetworkStats = false

        if (hasUsageStatsPermission(context)) {
            try {
                val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val startTime = cal.timeInMillis
                val endTime = System.currentTimeMillis()

                @Suppress("DEPRECATION")
                val bucket = nsm.querySummaryForDevice(
                    ConnectivityManager.TYPE_MOBILE,
                    null,
                    startTime,
                    endTime
                )
                if (bucket != null) {
                    usedBytes = bucket.rxBytes + bucket.txBytes
                    fromNetworkStats = true
                }
            } catch (_: Exception) {
                // Fall back to TrafficStats below
            }
        }

        if (!fromNetworkStats) {
            val rx = TrafficStats.getMobileRxBytes()
            val tx = TrafficStats.getMobileTxBytes()
            if (rx != TrafficStats.UNSUPPORTED.toLong() && tx != TrafficStats.UNSUPPORTED.toLong()) {
                usedBytes = rx + tx
            }
        }

        val usedMb = usedBytes / (1024L * 1024L)
        checkAndSend80PercentWarning(context, prefs, usedMb, limitMb)

        return DailyUsageResult(
            usedMb = usedMb,
            limitMb = limitMb,
            isFromNetworkStats = fromNetworkStats
        )
    }

    private fun checkAndSend80PercentWarning(
        context: Context,
        prefs: PreferencesManager,
        usedMb: Long,
        limitMb: Int
    ) {
        if (limitMb <= 0) return
        val thresholdMb = (limitMb * 0.8f).toLong()
        if (usedMb < thresholdMb) return

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (prefs.alert80SentDate == today) return

        prefs.alert80SentDate = today
        sendWarningNotification(context, usedMb, limitMb)
    }

    private fun sendWarningNotification(context: Context, usedMb: Long, limitMb: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Data Limit Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when daily mobile data usage reaches 80%"
        }
        nm.createNotificationChannel(channel)

        val percent = ((usedMb.toFloat() / limitMb) * 100).toInt().coerceAtMost(100)
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("4G DataGuard: $percent% Daily Data Used")
            .setContentText("Used $usedMb MB of your $limitMb MB daily limit. Consider enabling Focus Mode.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        nm.notify(ALERT_NOTIFICATION_ID, notification)
    }
}
