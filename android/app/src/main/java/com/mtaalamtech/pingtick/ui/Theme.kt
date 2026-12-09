package com.mtaalamtech.pingtick.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Status colours shared with the PC app and the website. */
@Immutable
data class StatusColors(
    val online: Color,
    val offline: Color,
    val unknown: Color,
    val expiring: Color,
    val offlineRow: Color,
    val expiringRow: Color,
)

private val Blue = Color(0xFF3B82F6)
private val Green = Color(0xFF10B981)
private val Red = Color(0xFFEF4444)
private val Amber = Color(0xFFF59E0B)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF475569),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF1F5F9),
    surfaceContainerLow = Color.White,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
)

private val DarkColors = darkColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF94A3B8),
    background = Color(0xFF0B0F19),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0B0F19),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainer = Color(0xFF121829),
    surfaceContainerHigh = Color(0xFF1A2236),
    surfaceContainerLow = Color(0xFF121829),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    error = Red,
)

val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(Green, Red, Color(0xFF94A3B8), Amber, Color(0x1AEF4444), Color(0x1AF59E0B))
}

@Composable
fun PingTickTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val status = if (dark) {
        StatusColors(Green, Red, Color(0xFF94A3B8), Amber, Color(0x29EF4444), Color(0x29F59E0B))
    } else {
        StatusColors(Color(0xFF059669), Color(0xFFDC2626), Color(0xFF64748B), Color(0xFFD97706), Color(0xFFFEE2E2), Color(0xFFFEF3C7))
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors) {
        androidx.compose.runtime.CompositionLocalProvider(LocalStatusColors provides status, content = content)
    }
}
