package com.ojousama.ittgtb.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Night-First Obsidian Palette (matches ojousama_night_first_ui_redesign_prototype.html)
val ObsidianBg = Color(0xFF04060B)
val Obsidian950 = Color(0xFF06080E)
val Obsidian900 = Color(0xFF0B0E17)
val Obsidian850 = Color(0xFF101522)
val Obsidian800 = Color(0xFF161C2D)
val Obsidian700 = Color(0xFF212A42)

val Moon300 = Color(0xFFC7D2FE)
val Moon400 = Color(0xFF98A8FF)
val Moon500 = Color(0xFF7C8CFF)
val Moon600 = Color(0xFF5B6AE6)

val Champagne300 = Color(0xFFF5E1A4)
val Champagne400 = Color(0xFFE8C872)

val Coral300 = Color(0xFFFDA4AF)
val Coral400 = Color(0xFFFB7185)
val Coral500 = Color(0xFFF43F5E)

val Mint300 = Color(0xFF6EE7B7)
val Mint400 = Color(0xFF34D399)
val Mint500 = Color(0xFF10B981)

val Amber300 = Color(0xFFFCD34D)
val Amber400 = Color(0xFFFBBF24)

val TextPrimary = Color(0xFFE8ECF5)
val Slate200 = Color(0xFFE2E8F0)
val Slate300 = Color(0xFFCBD5E1)
val Slate400 = Color(0xFF94A3B8)
val Slate500 = Color(0xFF64748B)
val Slate600 = Color(0xFF475569)

// Legacy aliases kept for compatibility
val MidnightBg = Obsidian950
val MidnightSurface = Obsidian850
val MidnightSurfaceVariant = Obsidian800
val LavenderAccent = Moon400
val MintOk = Mint400
val AmberWarn = Amber400
val RoseAlert = Coral400
val TextSecondary = Slate400

private val OjousamaColorScheme = darkColorScheme(
    primary = Moon500,
    onPrimary = Color.White,
    primaryContainer = Obsidian800,
    onPrimaryContainer = Moon300,
    secondary = Mint400,
    onSecondary = Obsidian950,
    tertiary = Champagne400,
    onTertiary = Obsidian950,
    background = Obsidian950,
    onBackground = TextPrimary,
    surface = Obsidian850,
    onSurface = TextPrimary,
    surfaceVariant = Obsidian800,
    onSurfaceVariant = Slate400,
    outline = Color.White.copy(alpha = 0.10f),
    outlineVariant = Color.White.copy(alpha = 0.06f),
    error = Coral400,
    onError = Obsidian950,
)

@Composable
fun OjousamaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OjousamaColorScheme,
        content = content,
    )
}
