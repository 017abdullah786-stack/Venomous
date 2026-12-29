
package com.venomous.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val White = Color(0xFFFFFFFF)
private val Black = Color(0xFF000000)

private val VenomColors = lightColorScheme(
    primary = Black,
    onPrimary = White,
    background = White,
    onBackground = Black,
    surface = White,
    onSurface = Black,
    error = Color(0xFFCC0000),
    onError = White
)

@Composable
fun VenomousTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VenomColors,
        typography = Typography(),
        content = content
    )
}
