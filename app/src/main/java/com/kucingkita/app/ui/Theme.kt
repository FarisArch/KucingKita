package com.kucingkita.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

// Tabular figures for weights, times and counters, so numbers line up in a column.
val TabularNums = TextStyle(fontFeatureSettings = "tnum")

// Brand palette shipped since v0.2. These are the surfaces and the accent.
val Orange = Color(0xFFE8761E)
val Cream = Color(0xFFFFF8EE)
val Peach = Color(0xFFFCE8D0)
val Teal = Color(0xFF2E9E8F)
val TealLight = Color(0xFFD6F0EA)
val Brown = Color(0xFF4A1F0A)
val ActionOrange = Color(0xFFB74B05)
val ActionTeal = Color(0xFF08796D)
val CardCream = Color(0xFFFFFCF7)

// Text versions of the brand accents. Both reach AA on Peach / TealLight / Cream,
// so small status text is readable instead of melting into its own badge.
val TextOrange = Color(0xFFA34300)
val TextTeal = Color(0xFF067064)
val TextMuted = Color(0xFF6B5A4C)
val LateText = Color(0xFFA32A1E)
val LateBg = Color(0xFFFBE0DC)
val RecoveryText = Color(0xFF7A5A00)
val RecoveryBg = Color(0xFFFDF3D5)
val Hairline = Color(0x144A1F0A)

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
            extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(20.dp),
        ),
        content = content,
    )
}
