package com.pulsefit.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Paleta oficial inspirada en Lyfta: estética oscura moderna de gimnasio,
 * alto contraste legible bajo luces de gimnasio, acentos azul eléctrico (#2F80ED)
 * y verde esmeralda (#10B981) para series completadas, más colores dedicados
 * por letra de superserie/circuito (A, B, C, D).
 */
object LyftaColors {
    val BgDark = Color(0xFF0F1115)
    val CardDark = Color(0xFF171A21)
    val CardElevated = Color(0xFF1F242E)
    val InputDark = Color(0xFF252B37)
    val BorderSubtle = Color(0xFF2B3240)
    val BorderBright = Color(0xFF3E4759)

    val Blue = Color(0xFF2F80ED)
    val BlueSoft = Color(0xFF17253D)
    val Green = Color(0xFF10B981)
    val GreenSoft = Color(0xFF0E2A22)
    val Amber = Color(0xFFF59E0B)
    val AmberSoft = Color(0xFF2E220D)
    val Purple = Color(0xFFA855F7)
    val PurpleSoft = Color(0xFF27173B)
    val Pink = Color(0xFFEC4899)
    val Red = Color(0xFFEF4444)
    val RedSoft = Color(0xFF311518)
    val Gold = Color(0xFFFBBF24)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val SpotifyGreen = Color(0xFF1DB954)
    val IvooxOrange = Color(0xFFFF6600)
    val YouTubeRed = Color(0xFFE53935)

    fun supersetColor(groupTag: String): Color {
        return when (groupTag.firstOrNull()?.uppercaseChar()) {
            'A' -> Blue
            'B' -> Purple
            'C' -> Amber
            'D' -> Pink
            'E' -> Green
            else -> Blue
        }
    }

    fun supersetBgColor(groupTag: String): Color {
        return when (groupTag.firstOrNull()?.uppercaseChar()) {
            'A' -> BlueSoft
            'B' -> PurpleSoft
            'C' -> AmberSoft
            'D' -> Color(0xFF331526)
            'E' -> GreenSoft
            else -> BlueSoft
        }
    }
}

private val LyftaDarkColorScheme = darkColorScheme(
    primary = LyftaColors.Blue,
    onPrimary = Color.White,
    primaryContainer = LyftaColors.BlueSoft,
    onPrimaryContainer = Color.White,
    secondary = LyftaColors.Green,
    onSecondary = Color.White,
    secondaryContainer = LyftaColors.GreenSoft,
    onSecondaryContainer = LyftaColors.Green,
    tertiary = LyftaColors.Amber,
    onTertiary = Color.Black,
    background = LyftaColors.BgDark,
    onBackground = LyftaColors.TextPrimary,
    surface = LyftaColors.CardDark,
    onSurface = LyftaColors.TextPrimary,
    surfaceVariant = LyftaColors.CardElevated,
    onSurfaceVariant = LyftaColors.TextSecondary,
    outline = LyftaColors.BorderSubtle,
    outlineVariant = LyftaColors.BorderSubtle,
    error = LyftaColors.Red,
    onError = Color.White
)

@Composable
fun PulseFitTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LyftaDarkColorScheme,
        content = content
    )
}
