package com.kucingkita.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Orange = Color(0xFFE8761E)
val Cream = Color(0xFFFFF8EE)
val Peach = Color(0xFFFCE8D0)
val Teal = Color(0xFF2E9E8F)
val TealLight = Color(0xFFD6F0EA)
val Brown = Color(0xFF4A1F0A)
val ActionOrange = Color(0xFFB74B05)
val ActionTeal = Color(0xFF08796D)
val CardCream = Color(0xFFFFFCF7)

@Composable
fun KucingKitaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = ActionOrange, onPrimary = Color.White,
            primaryContainer = Peach, onPrimaryContainer = Brown,
            secondary = ActionTeal, onSecondary = Color.White,
            secondaryContainer = TealLight, onSecondaryContainer = Brown,
            tertiary = Brown, onTertiary = Color.White,
            tertiaryContainer = Peach, onTertiaryContainer = Brown,
            background = Cream, onBackground = Brown,
            surface = Cream, onSurface = Brown,
            surfaceVariant = Peach, onSurfaceVariant = Brown,
            surfaceTint = Orange,
            surfaceDim = Color(0xFFEFDCC9), surfaceBright = CardCream,
            surfaceContainerLowest = CardCream, surfaceContainerLow = Cream,
            surfaceContainer = Color(0xFFFFF2E2), surfaceContainerHigh = Color(0xFFFCEEDC),
            surfaceContainerHighest = Peach,
            inverseSurface = Brown, inverseOnSurface = Cream, inversePrimary = Peach,
            outline = Color(0xFF97735A), outlineVariant = Color(0xFFE7CDB1),
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp),
            extraLarge = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
