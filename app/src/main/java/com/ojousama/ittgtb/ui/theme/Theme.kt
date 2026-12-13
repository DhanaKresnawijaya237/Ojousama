package com.ojousama.ittgtb.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MidnightBg = Color(0xFF0E0F1A)
val MidnightSurface = Color(0xFF171929)
val MidnightSurfaceVariant = Color(0xFF21243A)
val LavenderAccent = Color(0xFFA78BFA)
val MintOk = Color(0xFF4ADE80)
val AmberWarn = Color(0xFFFBBF24)
val RoseAlert = Color(0xFFF87171)
val TextPrimary = Color(0xFFF3F4F6)
val TextSecondary = Color(0xFF9CA3AF)

private val OjousamaColorScheme = darkColorScheme(
    primary = LavenderAccent,
    onPrimary = Color(0xFF1A1033),
    secondary = MintOk,
    onSecondary = Color(0xFF052E16),
    tertiary = AmberWarn,
    background = MidnightBg,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    error = RoseAlert,
    onError = Color(0xFF450A0A),
)

@Composable
fun OjousamaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OjousamaColorScheme,
        content = content,
    )
}
