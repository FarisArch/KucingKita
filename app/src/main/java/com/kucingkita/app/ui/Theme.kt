package com.kucingkita.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Orange = Color(0xFFE8761E)
val Cream = Color(0xFFFFF8EE)
val Peach = Color(0xFFFCE8D0)
val Teal = Color(0xFF2E9E8F)
val TealLight = Color(0xFFD6F0EA)
val Brown = Color(0xFF4A1F0A)

@Composable
fun KucingKitaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Orange, onPrimary = Color.White,
            primaryContainer = Peach, onPrimaryContainer = Brown,
            secondary = Teal, onSecondary = Color.White,
            secondaryContainer = TealLight, onSecondaryContainer = Brown,
            background = Cream, onBackground = Brown,
            surface = Cream, onSurface = Brown,
            surfaceVariant = Peach, onSurfaceVariant = Brown,
            outline = Color(0xFFD9B99B),
        ),
        content = content,
    )
}
