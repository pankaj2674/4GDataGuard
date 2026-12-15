package com.dataguard.app.monitor

import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.Build
import android.os.Process
import java.util.Calendar

data class DailyUsageResult(
    val usedMb: Long,
    val isFromNetworkStats: Boolean
)

object DataUsageTracker {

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

    fun getTodayMobileUsage(context: Context): DailyUsageResult {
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
        return DailyUsageResult(
            usedMb = usedMb,
            isFromNetworkStats = fromNetworkStats
        )
    }
}
