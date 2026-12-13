package com.example.costflow.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    secondary = BrandBlue,
    background = ScreenBackground,
    onBackground = Color(0xFF1B1F24),
    surface = CardBackground,
    onSurface = Color(0xFF1B1F24),
    surfaceVariant = Color(0xFFEDF0F4),
    onSurfaceVariant = Color(0xFF8A9099),
    outline = Color(0xFFE3E7ED),
    outlineVariant = Color(0xFFEDF0F4)
)

@Composable
fun CostFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = Typography(),
        content = content
    )
}
