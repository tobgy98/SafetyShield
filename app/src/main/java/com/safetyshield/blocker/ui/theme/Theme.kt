package com.safetyshield.blocker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ShieldColors {
    val Background = Color(0xFF0B1220)
    val Surface = Color(0xFF131D31)
    val SurfaceElevated = Color(0xFF1A2740)
    val Border = Color(0xFF243451)

    val Emerald = Color(0xFF10B981)
    val EmeraldLight = Color(0xFF34D399)
    val EmeraldContainer = Color(0xFF0C2E26)

    val Rose = Color(0xFFF43F5E)
    val RoseContainer = Color(0xFF381620)

    val Amber = Color(0xFFF59E0B)
    val AmberContainer = Color(0xFF352710)

    val Sky = Color(0xFF38BDF8)
    val SkyContainer = Color(0xFF0E293B)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val SafetyShieldDarkScheme = darkColorScheme(
    primary = ShieldColors.Emerald,
    onPrimary = Color(0xFF032319),
    primaryContainer = ShieldColors.EmeraldContainer,
    onPrimaryContainer = ShieldColors.EmeraldLight,
    secondary = ShieldColors.Sky,
    onSecondary = Color(0xFF05202E),
    background = ShieldColors.Background,
    onBackground = ShieldColors.TextPrimary,
    surface = ShieldColors.Surface,
    onSurface = ShieldColors.TextPrimary,
    surfaceVariant = ShieldColors.SurfaceElevated,
    onSurfaceVariant = ShieldColors.TextSecondary,
    error = ShieldColors.Rose,
    errorContainer = ShieldColors.RoseContainer,
    outline = ShieldColors.Border
)

@Composable
fun SafetyShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SafetyShieldDarkScheme,
        content = content
    )
}
