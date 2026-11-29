package com.grupo.trilhos.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Cores da app (verde natureza). Mudem à vontade — está tudo aqui.
private val Forest = Color(0xFF2E7D32)
private val Earth = Color(0xFF6D4C41)
private val Sky = Color(0xFF0277BD)

private val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    secondary = Earth,
    tertiary = Sky,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF81C784),
    secondary = Color(0xFFBCAAA4),
    tertiary = Color(0xFF81D4FA),
)

@Composable
fun TrilhosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
