package com.kidsflix.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val KidsRed = Color(0xFFE50914)
val KidsYellow = Color(0xFFFFC107)
val KidsBlue = Color(0xFF00D2FF)
val KidsPurple = Color(0xFF8E24AA) // Roxo claro infantil elegante
val KidsBackground = Color(0xFF141414)
val KidsSurface = Color(0xFF1F1F1F)

private val DarkColorScheme = darkColorScheme(
    primary = KidsRed,
    secondary = KidsYellow,
    tertiary = KidsBlue,
    background = KidsBackground,
    surface = KidsSurface,
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun GameFlixTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
