package com.rokid.teslahud.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val TeslaRed   = Color(0xFFCC0000)
private val TeslaDark  = Color(0xFF1A1A1A)
private val TeslaGray  = Color(0xFF2D2D2D)

private val DarkColorScheme = darkColorScheme(
    primary      = TeslaRed,
    onPrimary    = Color.White,
    surface      = TeslaDark,
    onSurface    = Color.White,
    background   = Color(0xFF121212),
    onBackground = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary      = TeslaRed,
    onPrimary    = Color.White
)

@Composable
fun RokidTeslaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(colorScheme = colors, content = content)
}
