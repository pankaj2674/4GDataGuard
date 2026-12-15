package com.dataguard.app.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.TrafficStats
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.dataguard.app.MainActivity
import com.dataguard.app.data.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.net.InetSocketAddress
import java.net.Socket

data class LiveNetworkStats(
    val isVpnActive: Boolean = false,
    val downloadKbps: Long = 0L,
    val uploadKbps: Long = 0L,
    val pingMs: Int = -1
)

class BlackholeVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null
    private var blackholeJob: Job? = null
    private var monitorJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_RELOAD -> {
                startForegroundWithStats(LiveNetworkStats(isVpnActive = true))
                restartVpnInterface()
                return START_STICKY
            }
            else -> {
                startForegroundWithStats(LiveNetworkStats(isVpnActive = true))
                restartVpnInterface()
                startSpeedAndPingMonitor()
                return START_STICKY
            }
        }
    }

    private fun restartVpnInterface() {
        blackholeJob?.cancel()
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null

        val prefs = PreferencesManager(this)
        val blockedList = resolveBlockedPackages(prefs)

        val builder = Builder()
            .setSession("5G DataGuard")
            .addAddress("10.0.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .setMtu(1500)

        // Blackhole method: ONLY add blocked apps to the VPN.
        // Allowed apps bypass the VPN completely for 100% native 4G speed.
        var addedCount = 0
        for (pkg in blockedList) {
            if (pkg == packageName) continue
            try {
                builder.addAllowedApplication(pkg)
                addedCount++
            } catch (_: PackageManager.NameNotFoundException) {
                // App may have been uninstalled
            }
        }

        // If no apps are blocked, we still establish a dummy-filtered interface
        // by adding a non-routed placeholder or our own package? No: if 0 apps are added,
        // Android VpnService routes ALL apps by default!
        // To prevent routing allowed apps when blocklist is empty, we add a dummy/self
        // exclusion? Actually, addAllowedApplication(packageName) would block ourselves.
        // Instead, if addedCount == 0, we don't establish the tunneled interface yet,
        // keeping the foreground monitor alive with 0 overhead.
        if (addedCount == 0) {
            _liveStats.value = _liveStats.value.copy(isVpnActive = true)
            return
        }

        vpnInterface = builder.establish()
        _liveStats.value = _liveStats.value.copy(isVpnActive = true)

        val pfd = vpnInterface ?: return
        blackholeJob = serviceScope.launch {
            val input = FileInputStream(pfd.fileDescriptor)
            val buffer = ByteArray(32767)
            while (isActive) {
                try {
                    // Read and immediately drop/ignore packets (Blackhole)
                    val length = input.read(buffer)
                    if (length < 0) break
                } catch (_: Exception) {
                    if (!isActive) break
                    delay(100L)
                }
            }
        }
    }

    private fun resolveBlockedPackages(prefs: PreferencesManager): Set<String> {
        if (!prefs.focusModeEnabled) {
            return prefs.blockedPackages
        }
        // Focus Mode: block all user-installed apps EXCEPT the ones in focusAllowedPackages
        val allowed = prefs.focusAllowedPackages
        val pm = packageManager
        return pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .asSequence()
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { it.packageName }
            .filter { it != packageName && !allowed.contains(it) }
            .toSet()
    }

    private fun startSpeedAndPingMonitor() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            var lastRx = TrafficStats.getTotalRxBytes()
            var lastTx = TrafficStats.getTotalTxBytes()
            var lastTime = System.currentTimeMillis()

            while (isActive) {
                delay(1500L)
                val now = System.currentTimeMillis()
                val elapsedSec = ((now - lastTime).coerceAtLeast(1L)) / 1000.0

                val currentRx = TrafficStats.getTotalRxBytes()
                val currentTx = TrafficStats.getTotalTxBytes()

                val dlKbps = if (currentRx >= lastRx) {
                    ((currentRx - lastRx) / 1024.0 / elapsedSec).toLong()
                } else 0L

                val ulKbps = if (currentTx >= lastTx) {
                    ((currentTx - lastTx) / 1024.0 / elapsedSec).toLong()
                } else 0L

                lastRx = currentRx
                lastTx = currentTx
                lastTime = now

                val pingHost = PreferencesManager(this@BlackholeVpnService).selectedPingServer
                    .takeIf { it == "1.1.1.1" || it == "8.8.8.8" || it == "9.9.9.9" } ?: "1.1.1.1"
                val ping = measurePingMs(pingHost, 53, 1200)
                val snapshot = LiveNetworkStats(
                    isVpnActive = true,
                    downloadKbps = dlKbps,
                    uploadKbps = ulKbps,
                    pingMs = ping
                )
                _liveStats.value = snapshot
                updateNotification(snapshot)
            }
        }
    }

    private fun measurePingMs(host: String, port: Int, timeoutMs: Int): Int {
        return try {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            -1
        }
    }

    private fun startForegroundWithStats(stats: LiveNetworkStats) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "5G DataGuard Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows live 5G speed, ping, and DataGuard protection status"
        }
        nm.createNotificationChannel(channel)
        startForeground(NOTIFICATION_ID, buildNotification(stats))
    }

    private fun updateNotification(stats: LiveNetworkStats) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(stats))
    }

    private fun buildNotification(stats: LiveNetworkStats): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pingText = if (stats.pingMs >= 0) "${stats.pingMs} ms" else "--"
        val content = "↓ ${stats.downloadKbps} KB/s  •  ↑ ${stats.uploadKbps} KB/s  •  Ping: $pingText"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("5G DataGuard Active")
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun stopVpn() {
        monitorJob?.cancel()
        blackholeJob?.cancel()
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        _liveStats.value = LiveNetworkStats(isVpnActive = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopVpn()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.dataguard.app.START"
        const val ACTION_STOP = "com.dataguard.app.STOP"
        const val ACTION_RELOAD = "com.dataguard.app.RELOAD"

        private const val CHANNEL_ID = "dataguard_vpn_status"
        private const val NOTIFICATION_ID = 1001

        private val _liveStats = MutableStateFlow(LiveNetworkStats())
        val liveStats: StateFlow<LiveNetworkStats> = _liveStats.asStateFlow()

        fun pingServerOnce(host: String): Int {
            return try {
                val start = System.nanoTime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, 53), 1200)
                }
                ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
            } catch (_: Exception) {
                -1
            }
        }
    }
}
