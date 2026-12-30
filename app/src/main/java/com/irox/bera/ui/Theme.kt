package com.irox.bera.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val colors = lightColorScheme(
    primary = Color(0xFF0B3A5B),
    onPrimary = Color.White,
    secondary = Color(0xFF1F6F8B),
    background = Color(0xFFF4F7FA),
    surface = Color.White,
    onBackground = Color(0xFF12202B),
    onSurface = Color(0xFF12202B),
)

@Composable
fun BeraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}

fun riskColor(level: Int?): Color = when (level) {
    1 -> Color(0xFFCCFF66)
    2 -> Color(0xFFFFFF00)
    3 -> Color(0xFFFF9900)
    4 -> Color(0xFFFF0000)
    5 -> Color(0xFF111111)
    else -> Color(0xFFB0B7BE)
}

fun riskOnColor(level: Int?): Color = if (level == 5) Color.White else Color(0xFF12202B)
