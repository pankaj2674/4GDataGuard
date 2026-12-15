package com.dataguard.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dataguard.app.data.PreferencesManager
import com.dataguard.app.monitor.DailyUsageResult
import com.dataguard.app.monitor.DataUsageTracker
import com.dataguard.app.vpn.BlackholeVpnService
import com.dataguard.app.vpn.LiveNetworkStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val icon: Drawable?
)

data class DataGuardUiState(
    val apps: List<InstalledAppItem> = emptyList(),
    val blockedPackages: Set<String> = emptySet(),
    val focusModeEnabled: Boolean = false,
    val focusAllowedPackages: Set<String> = emptySet(),
    val searchQuery: String = "",
    val dailyUsage: DailyUsageResult = DailyUsageResult(0L, false),
    val hasUsagePermission: Boolean = false,
    val isBatteryOptimizationIgnored: Boolean = true,
    val selectedPingServer: String = "1.1.1.1",
    val manualPingMs: Int? = null,
    val isTestingPing: Boolean = false,
    val isLoadingApps: Boolean = true
)

class DataGuardViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesManager(application)

    private val _uiState = MutableStateFlow(
        DataGuardUiState(
            blockedPackages = prefs.blockedPackages,
            focusModeEnabled = prefs.focusModeEnabled,
            focusAllowedPackages = prefs.focusAllowedPackages,
            selectedPingServer = prefs.selectedPingServer.takeIf {
                it == "1.1.1.1" || it == "8.8.8.8" || it == "9.9.9.9"
            } ?: "1.1.1.1",
            hasUsagePermission = DataUsageTracker.hasUsageStatsPermission(application)
        )
    )
    val uiState: StateFlow<DataGuardUiState> = _uiState.asStateFlow()

    val liveStats: StateFlow<LiveNetworkStats> = BlackholeVpnService.liveStats

    init {
        loadInstalledApps()
        refreshDataUsage()
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val pm = ctx.packageManager
            val selfPkg = ctx.packageName

            val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .asSequence()
                .filter { it.packageName != selfPkg }
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .map { appInfo ->
                    InstalledAppItem(
                        packageName = appInfo.packageName,
                        appName = pm.getApplicationLabel(appInfo).toString(),
                        icon = try {
                            pm.getApplicationIcon(appInfo.packageName)
                        } catch (_: Exception) {
                            null
                        }
                    )
                }
                .sortedBy { it.appName.lowercase() }
                .toList()

            _uiState.value = _uiState.value.copy(
                apps = installed,
                isLoadingApps = false
            )
        }
    }

    fun refreshDataUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val hasPerm = DataUsageTracker.hasUsageStatsPermission(ctx)
            val usage = DataUsageTracker.getTodayMobileUsage(ctx)
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            val batteryIgnored = pm.isIgnoringBatteryOptimizations(ctx.packageName)
            _uiState.value = _uiState.value.copy(
                dailyUsage = usage,
                hasUsagePermission = hasPerm,
                isBatteryOptimizationIgnored = batteryIgnored
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun selectPingServer(server: String) {
        prefs.selectedPingServer = server
        _uiState.value = _uiState.value.copy(selectedPingServer = server)
        testPingNow()
    }

    fun testPingNow() {
        val server = _uiState.value.selectedPingServer
        _uiState.value = _uiState.value.copy(isTestingPing = true)
        viewModelScope.launch(Dispatchers.IO) {
            val ms = BlackholeVpnService.pingServerOnce(server)
            _uiState.value = _uiState.value.copy(
                manualPingMs = ms,
                isTestingPing = false
            )
        }
    }

    fun toggleFocusMode(enabled: Boolean) {
        prefs.focusModeEnabled = enabled
        _uiState.value = _uiState.value.copy(focusModeEnabled = enabled)
        reloadVpnIfActive()
    }

    fun toggleAppRule(packageName: String) {
        if (_uiState.value.focusModeEnabled) {
            val current = _uiState.value.focusAllowedPackages.toMutableSet()
            if (current.contains(packageName)) current.remove(packageName) else current.add(packageName)
            prefs.focusAllowedPackages = current
            _uiState.value = _uiState.value.copy(focusAllowedPackages = current)
        } else {
            val current = _uiState.value.blockedPackages.toMutableSet()
            if (current.contains(packageName)) current.remove(packageName) else current.add(packageName)
            prefs.blockedPackages = current
            _uiState.value = _uiState.value.copy(blockedPackages = current)
        }
        reloadVpnIfActive()
    }

    private fun reloadVpnIfActive() {
        if (liveStats.value.isVpnActive) {
            val ctx = getApplication<Application>()
            val intent = Intent(ctx, BlackholeVpnService::class.java).apply {
                action = BlackholeVpnService.ACTION_RELOAD
            }
            ctx.startForegroundService(intent)
        }
    }
}
