package com.dataguard.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dataguard.app.ui.theme.AccentGreen
import com.dataguard.app.ui.theme.AlertRed
import com.dataguard.app.ui.theme.BgDark
import com.dataguard.app.ui.theme.SurfaceDark
import com.dataguard.app.ui.theme.SurfaceVariantDark
import com.dataguard.app.ui.theme.TextPrimary
import com.dataguard.app.ui.theme.TextSecondary
import com.dataguard.app.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataGuardScreen(
    viewModel: DataGuardViewModel,
    onToggleVpn: (Boolean) -> Unit,
    onOpenLteOnly: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onRequestKeepAlive: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val liveStats by viewModel.liveStats.collectAsState()
    var showLimitDialog by remember { mutableStateOf(false) }

    val filteredApps = remember(uiState.apps, uiState.searchQuery) {
        if (uiState.searchQuery.isBlank()) {
            uiState.apps
        } else {
            val q = uiState.searchQuery.trim().lowercase()
            uiState.apps.filter {
                it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BgDark,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (liveStats.isVpnActive) AccentGreen else TextSecondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "5G DataGuard",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { onToggleVpn(!liveStats.isVpnActive) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (liveStats.isVpnActive) AccentGreen else SurfaceVariantDark,
                            contentColor = if (liveStats.isVpnActive) Color(0xFF002116) else TextPrimary
                        ),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = if (liveStats.isVpnActive) "ACTIVE" else "START",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // 1. Live 5G Speed & Ping + 1-Tap 5G Only
            if (!uiState.isBatteryOptimizationIgnored) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SurfaceVariantDark),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Allow background activity so VPN stays alive",
                                color = WarningAmber,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onRequestKeepAlive,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Keep Alive",
                                    color = AccentGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Live 5G Monitor",
                                color = TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            OutlinedButton(
                                onClick = onOpenLteOnly,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CellTower,
                                    contentDescription = null,
                                    tint = AccentGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "5G Only",
                                    color = AccentGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val displayPing = uiState.manualPingMs ?: liveStats.pingMs
                            val pingColor = when {
                                displayPing < 0 -> TextSecondary
                                displayPing < 50 -> AccentGreen
                                displayPing <= 120 -> WarningAmber
                                else -> AlertRed
                            }
                            SpeedStatItem(
                                icon = Icons.Default.ArrowDownward,
                                label = "Download",
                                value = "${liveStats.downloadKbps} KB/s",
                                tint = AccentGreen
                            )
                            SpeedStatItem(
                                icon = Icons.Default.ArrowUpward,
                                label = "Upload",
                                value = "${liveStats.uploadKbps} KB/s",
                                tint = TextPrimary
                            )
                            SpeedStatItem(
                                icon = Icons.Default.NetworkCheck,
                                label = "Ping (${uiState.selectedPingServer})",
                                value = if (displayPing >= 0) "$displayPing ms" else "--",
                                tint = pingColor
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val servers = listOf(
                                "1.1.1.1" to "Cloudflare",
                                "8.8.8.8" to "Google",
                                "9.9.9.9" to "Quad9"
                            )
                            servers.forEach { (ip, label) ->
                                val selected = uiState.selectedPingServer == ip
                                OutlinedButton(
                                    onClick = { viewModel.selectPingServer(ip) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) AccentGreen.copy(alpha = 0.15f) else Color.Transparent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) AccentGreen else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { viewModel.testPingNow() },
                                enabled = !uiState.isTestingPing,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Test Now",
                                    tint = AccentGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Today's 5G Usage (Unlimited 5G)
            item {
                val usage = uiState.dailyUsage
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Today's 5G Usage",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "${usage.usedMb} MB used today • Unlimited 5G",
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (!uiState.hasUsagePermission) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = onRequestUsagePermission,
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    text = "Grant Usage Access for exact daily stats →",
                                    color = WarningAmber,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // 3. Focus Mode Preset
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Focus Mode",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (uiState.focusModeEnabled)
                                    "Blocks all apps except checked ones"
                                else
                                    "Block selected apps individually",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = uiState.focusModeEnabled,
                            onCheckedChange = { viewModel.toggleFocusMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF002116),
                                checkedTrackColor = AccentGreen
                            )
                        )
                    }
                }
            }

            // 4. Search Bar
            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    placeholder = { Text("Search apps...", color = TextSecondary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 5. App List (Allowed on Top, Blocked at Bottom)
            if (uiState.isLoadingApps) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AccentGreen)
                    }
                }
            } else {
                val isFocus = uiState.focusModeEnabled
                val (allowedApps, blockedApps) = filteredApps.partition { app ->
                    if (isFocus) {
                        uiState.focusAllowedPackages.contains(app.packageName)
                    } else {
                        !uiState.blockedPackages.contains(app.packageName)
                    }
                }

                if (allowedApps.isNotEmpty()) {
                    item(key = "header_allowed") {
                        Text(
                            text = "Allowed Apps (${allowedApps.size})",
                            color = AccentGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(allowedApps, key = { "allowed_${it.packageName}" }) { app ->
                        val isChecked = isFocus
                        AppToggleRow(
                            app = app,
                            checked = isChecked,
                            statusLabel = if (isFocus) "Allowed" else "Allow Internet",
                            isBlockSwitch = !isFocus,
                            onToggle = { viewModel.toggleAppRule(app.packageName) }
                        )
                    }
                }

                if (blockedApps.isNotEmpty()) {
                    item(key = "header_blocked") {
                        Text(
                            text = "Blocked Apps (${blockedApps.size})",
                            color = AlertRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(blockedApps, key = { "blocked_${it.packageName}" }) { app ->
                        val isChecked = !isFocus
                        AppToggleRow(
                            app = app,
                            checked = isChecked,
                            statusLabel = "Blocked",
                            isBlockSwitch = !isFocus,
                            onToggle = { viewModel.toggleAppRule(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedStatItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    tint: Color
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = label, color = TextSecondary, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AppToggleRow(
    app: InstalledAppItem,
    checked: Boolean,
    statusLabel: String,
    isBlockSwitch: Boolean,
    onToggle: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(drawable = app.icon)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusLabel,
                    color = if ((isBlockSwitch && checked) || (!isBlockSwitch && !checked)) AlertRed else AccentGreen,
                    fontSize = 12.sp
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = if (isBlockSwitch) AlertRed else AccentGreen,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SurfaceVariantDark
                )
            )
        }
    }
}

@Composable
private fun AppIconImage(drawable: Drawable?) {
    val bitmap = remember(drawable) { drawable?.toBitmapOrNull() }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(SurfaceVariantDark)
        )
    }
}

private fun Drawable.toBitmapOrNull(): Bitmap? {
    return try {
        if (this is BitmapDrawable && bitmap != null) return bitmap
        val w = intrinsicWidth.takeIf { it > 0 } ?: 96
        val h = intrinsicHeight.takeIf { it > 0 } ?: 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun DailyLimitDialog(
    currentLimitMb: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var text by remember { mutableStateOf(currentLimitMb.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Daily Data Limit (MB)", color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter { ch -> ch.isDigit() } },
                label = { Text("Limit in MB (e.g. 2048)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = text.toIntOrNull() ?: currentLimitMb
                    onSave(parsed.coerceAtLeast(100))
                }
            ) {
                Text("Save", color = AccentGreen)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
