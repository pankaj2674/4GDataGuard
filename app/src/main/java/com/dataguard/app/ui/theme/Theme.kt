package com.dataguard.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0B0F14)
val SurfaceDark = Color(0xFF141A22)
val SurfaceVariantDark = Color(0xFF1C2430)
val AccentGreen = Color(0xFF00E5A3)
val AlertRed = Color(0xFFFF5252)
val WarningAmber = Color(0xFFFFB300)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val DataGuardColorScheme = darkColorScheme(
    primary = AccentGreen,
    onPrimary = Color(0xFF002116),
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondary,
    error = AlertRed
)

@Composable
fun DataGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DataGuardColorScheme,
        content = content
    )
}
