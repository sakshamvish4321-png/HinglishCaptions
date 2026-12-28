package com.saksham.hinglishcaptions.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object CaptionColors {
    val Bg = Color(0xFF090B10)
    val Card = Color(0xFF121722)
    val CardBorder = Color(0xFF232C3F)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF94A3B8)
    val AccentYellow = Color(0xFFFFE600)
    val AccentPink = Color(0xFFFF4D6D)
    val AccentCyan = Color(0xFF38BDF8)
    val ErrorRed = Color(0xFFEF4444)
    val SuccessGreen = Color(0xFF22C55E)
}

private val DarkPalette = darkColorScheme(
    primary = CaptionColors.AccentYellow,
    onPrimary = Color.Black,
    secondary = CaptionColors.AccentCyan,
    background = CaptionColors.Bg,
    surface = CaptionColors.Card,
    onBackground = CaptionColors.TextPrimary,
    onSurface = CaptionColors.TextPrimary,
    error = CaptionColors.ErrorRed
)

@Composable
fun HinglishCaptionsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content
    )
}
