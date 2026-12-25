package com.rns.balancemaintainer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PureWhite = Color(0xFFFFFFFF)
val OffWhiteSurface = Color(0xFFF8FAFC)
val BorderSlate = Color(0xFFE2E8F0)
val RoyalBlue = Color(0xFF1D4ED8)
val AccentBlue = Color(0xFF2563EB)
val LightBlueTint = Color(0xFFEFF6FF)
val DeepNavy = Color(0xFF0F172A)
val MutedSlate = Color(0xFF64748B)
val SuccessGreen = Color(0xFF15803D)
val ErrorRed = Color(0xFFB91C1C)

private val RnsLightColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = PureWhite,
    primaryContainer = LightBlueTint,
    onPrimaryContainer = RoyalBlue,
    secondary = AccentBlue,
    onSecondary = PureWhite,
    background = PureWhite,
    onBackground = DeepNavy,
    surface = PureWhite,
    onSurface = DeepNavy,
    surfaceVariant = OffWhiteSurface,
    onSurfaceVariant = MutedSlate,
    outline = BorderSlate,
    error = ErrorRed,
    onError = PureWhite
)

@Composable
fun RnsBalanceMaintainerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RnsLightColorScheme,
        content = content
    )
}
