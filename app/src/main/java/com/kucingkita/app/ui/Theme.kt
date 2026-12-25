package com.kucingkita.app.ui

import android.app.Activity
import android.os.Build
import android.view.WindowInsetsController
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

// Tabular figures for weights, times and counters, so numbers line up in a column.
val TabularNums = TextStyle(fontFeatureSettings = "tnum")

/**
 * Semantic colour roles for every KucingKita surface, action, status and marker.
 * The light instance is the shipped brand palette; the dark instance is the designed
 * espresso/cream palette approved from DARK-SCOPE.md (warm espresso surfaces, cream
 * text, apricot-orange actions and mint-teal selection — not an inversion).
 */
data class KkPalette(
    val isDark: Boolean,
    val orange: Color,
    val cream: Color,
    val peach: Color,
    val teal: Color,
    val tealLight: Color,
    val brown: Color,
    val actionOrange: Color,
    val actionTeal: Color,
    val cardCream: Color,
    val textOrange: Color,
    val textTeal: Color,
    val textMuted: Color,
    val lateText: Color,
    val lateBg: Color,
    val recoveryText: Color,
    val recoveryBg: Color,
    val hairline: Color,
    val onPrimary: Color,
    val onSecondary: Color,
    val neutralBadgeText: Color,
    val neutralBadgeBg: Color,
    val onSurfaceVariant: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val outline: Color,
    val outlineVariant: Color,
    val surfaceDim: Color,
    val surfaceBright: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val inversePrimary: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val pawFedFill: Color,
    val pawFedGlyph: Color,
    val pawUnfedBg: Color,
    val pawUnfedGlyph: Color,
    val pawUnfedOutline: Color,
    val calendarSelectedCell: Color,
    val calendarSelectedText: Color,
    val calendarHalo: Color,
    val calendarOutline: Color,
    val markerVet: Color,
    val markerMakan: Color,
    val markerBerat: Color,
    val markerBday: Color,
    val mapPinFill: Color,
    val mapPinGlyph: Color,
    val mapPinOutline: Color,
    val mapControlBorder: Color,
) {
    companion object {
        /** Shipped light palette. Values must stay identical to the pre-dark tokens. */
        val Light = KkPalette(
            isDark = false,
            orange = Color(0xFFE8761E),
            cream = Color(0xFFFFF8EE),
            peach = Color(0xFFFCE8D0),
            teal = Color(0xFF2E9E8F),
            tealLight = Color(0xFFD6F0EA),
            brown = Color(0xFF4A1F0A),
            actionOrange = Color(0xFFB74B05),
            actionTeal = Color(0xFF08796D),
            cardCream = Color(0xFFFFFCF7),
            textOrange = Color(0xFFA34300),
            textTeal = Color(0xFF067064),
            textMuted = Color(0xFF6B5A4C),
            lateText = Color(0xFFA32A1E),
            lateBg = Color(0xFFFBE0DC),
            recoveryText = Color(0xFF7A5A00),
            recoveryBg = Color(0xFFFDF3D5),
            hairline = Color(0x144A1F0A),
            onPrimary = Color.White,
            onSecondary = Color.White,
            neutralBadgeText = Color(0xFF6B5A4C),
            neutralBadgeBg = Color(0xFFEFE6DC),
            onSurfaceVariant = Color(0xFF4A1F0A),
            tertiary = Color(0xFF4A1F0A),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFCE8D0),
            onTertiaryContainer = Color(0xFF4A1F0A),
            outline = Color(0xFF97735A),
            outlineVariant = Color(0xFFE7CDB1),
            surfaceDim = Color(0xFFEFDCC9),
            surfaceBright = Color(0xFFFFFCF7),
            surfaceContainerLowest = Color(0xFFFFFCF7),
            surfaceContainerLow = Color(0xFFFFF8EE),
            surfaceContainer = Color(0xFFFFF2E2),
            surfaceContainerHigh = Color(0xFFFCEEDC),
            surfaceContainerHighest = Color(0xFFFCE8D0),
            inverseSurface = Color(0xFF4A1F0A),
            inverseOnSurface = Color(0xFFFFF8EE),
            inversePrimary = Color(0xFFFCE8D0),
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
            pawFedFill = Color(0xFF08796D),
            pawFedGlyph = Color.White,
            pawUnfedBg = Color(0xFFFFFCF7),
            pawUnfedGlyph = Color(0xFF6B5A4C),
            pawUnfedOutline = Color(0x144A1F0A),
            calendarSelectedCell = Color(0xFFB74B05),
            calendarSelectedText = Color.White,
            calendarHalo = Color.White,
            calendarOutline = Color(0xFF4A1F0A),
            markerVet = Color(0xFFB74B05),
            markerMakan = Color(0xFF08796D),
            markerBerat = Color(0xFF4A1F0A),
            markerBday = Color(0xFF8C4A1E),
            mapPinFill = Color(0xFFE8761E),
            mapPinGlyph = Color.White,
            mapPinOutline = Color.White,
            mapControlBorder = Color(0xFFE6D8C4),
        )

        /** Designed dark palette from DARK-SCOPE.md §2–§4 (all pairs pass WCAG AA/3:1). */
        val Dark = KkPalette(
            isDark = true,
            orange = Color(0xFFFF9A4F),
            cream = Color(0xFF171210),
            peach = Color(0xFF3A2618),
            teal = Color(0xFF58D8C7),
            tealLight = Color(0xFF12332F),
            brown = Color(0xFFF6EDE4),
            actionOrange = Color(0xFFFFAE63),
            actionTeal = Color(0xFF55D6C5),
            cardCream = Color(0xFF211A16),
            textOrange = Color(0xFFFFB06D),
            textTeal = Color(0xFF7CE7D6),
            textMuted = Color(0xFFC9B6A4),
            lateText = Color(0xFFFF9D91),
            lateBg = Color(0xFF3B1715),
            recoveryText = Color(0xFFF2C56B),
            recoveryBg = Color(0xFF33290F),
            hairline = Color(0x2EF4E3D0),
            onPrimary = Color(0xFF2B1608),
            onSecondary = Color(0xFF06302A),
            neutralBadgeText = Color(0xFFE9D9C8),
            neutralBadgeBg = Color(0xFF3A2D25),
            onSurfaceVariant = Color(0xFFE9D9C8),
            tertiary = Color(0xFFE4CDB8),
            onTertiary = Color(0xFF2B1608),
            tertiaryContainer = Color(0xFF3A2D25),
            onTertiaryContainer = Color(0xFFF6EDE4),
            outline = Color(0xFFB59C88),
            outlineVariant = Color(0xFF4D3B30),
            surfaceDim = Color(0xFF100C0A),
            surfaceBright = Color(0xFF3B2E26),
            surfaceContainerLowest = Color(0xFF1B1512),
            surfaceContainerLow = Color(0xFF1F1814),
            surfaceContainer = Color(0xFF261E19),
            surfaceContainerHigh = Color(0xFF2E241E),
            surfaceContainerHighest = Color(0xFF382C25),
            inverseSurface = Color(0xFFF6EDE4),
            inverseOnSurface = Color(0xFF2A1B12),
            inversePrimary = Color(0xFF85400B),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            pawFedFill = Color(0xFF55D6C5),
            pawFedGlyph = Color(0xFF06302A),
            pawUnfedBg = Color(0xFF2E241E),
            pawUnfedGlyph = Color(0xFFC9B6A4),
            pawUnfedOutline = Color(0xFFB59C88),
            calendarSelectedCell = Color(0xFFA84D0E),
            calendarSelectedText = Color(0xFFFFF8EE),
            calendarHalo = Color(0xFF1A0F0A),
            calendarOutline = Color(0xFF1A0F0A),
            markerVet = Color(0xFFFFB067),
            markerMakan = Color(0xFF7CE7D6),
            markerBerat = Color(0xFFF4D8BC),
            markerBday = Color(0xFFFFC58E),
            mapPinFill = Color(0xFFFF9A4F),
            mapPinGlyph = Color(0xFF1A0F0A),
            mapPinOutline = Color(0xFF1A0F0A),
            mapControlBorder = Color(0xFF4D3B30),
        )
    }
}

/** The active palette; composables read it so light/dark switch with the system theme. */
val LocalKkPalette = staticCompositionLocalOf { KkPalette.Light }

// Semantic token accessors used by the existing composables. Light values are the
// shipped brand colours; dark values come from the active palette with no call-site change.
val Orange: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.orange
val Cream: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.cream
val Peach: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.peach
val Teal: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.teal
val TealLight: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.tealLight
val Brown: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.brown
val ActionOrange: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.actionOrange
val ActionTeal: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.actionTeal
val CardCream: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.cardCream
val TextOrange: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.textOrange
val TextTeal: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.textTeal
val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.textMuted
val LateText: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.lateText
val LateBg: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.lateBg
val RecoveryText: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.recoveryText
val RecoveryBg: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.recoveryBg
val Hairline: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.hairline

val OnPrimary: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.onPrimary
val OnSecondary: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.onSecondary
val NeutralBadgeText: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.neutralBadgeText
val NeutralBadgeBg: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.neutralBadgeBg
val CalendarSelectedCell: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.calendarSelectedCell
val CalendarSelectedText: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.calendarSelectedText
val PawUnfedBg: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.pawUnfedBg
val PawUnfedGlyph: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.pawUnfedGlyph
val PawUnfedOutline: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.pawUnfedOutline
val MapControlBorder: Color @Composable @ReadOnlyComposable get() = LocalKkPalette.current.mapControlBorder

@Composable
fun KucingKitaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val palette = if (darkTheme) KkPalette.Dark else KkPalette.Light
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            // Bar colours/appearance come from themes.xml; only the icon polarity follows
            // the system theme here. Use the native controller on API 30+ instead of the
            // legacy WindowCompat path, which still writes SYSTEM_UI_FLAG_* on Android 15
            // and changed the window insets used by the full-screen sheets.
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                window.insetsController?.setSystemBarsAppearance(if (darkTheme) 0 else mask, mask)
            } else {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }
    CompositionLocalProvider(LocalKkPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) darkColorScheme(
                primary = palette.actionOrange, onPrimary = palette.onPrimary,
                primaryContainer = palette.peach, onPrimaryContainer = palette.brown,
                secondary = palette.actionTeal, onSecondary = palette.onSecondary,
                secondaryContainer = palette.tealLight, onSecondaryContainer = palette.brown,
                tertiary = palette.tertiary, onTertiary = palette.onTertiary,
                tertiaryContainer = palette.tertiaryContainer, onTertiaryContainer = palette.onTertiaryContainer,
                background = palette.cream, onBackground = palette.brown,
                surface = palette.cream, onSurface = palette.brown,
                surfaceVariant = palette.peach, onSurfaceVariant = palette.onSurfaceVariant,
                surfaceTint = palette.orange,
                surfaceDim = palette.surfaceDim, surfaceBright = palette.surfaceBright,
                surfaceContainerLowest = palette.surfaceContainerLowest,
                surfaceContainerLow = palette.surfaceContainerLow,
                surfaceContainer = palette.surfaceContainer,
                surfaceContainerHigh = palette.surfaceContainerHigh,
                surfaceContainerHighest = palette.surfaceContainerHighest,
                inverseSurface = palette.inverseSurface, inverseOnSurface = palette.inverseOnSurface,
                inversePrimary = palette.inversePrimary,
                outline = palette.outline, outlineVariant = palette.outlineVariant,
                error = palette.error, onError = palette.onError,
                errorContainer = palette.errorContainer, onErrorContainer = palette.onErrorContainer,
            ) else lightColorScheme(
                primary = palette.actionOrange, onPrimary = palette.onPrimary,
                primaryContainer = palette.peach, onPrimaryContainer = palette.brown,
                secondary = palette.actionTeal, onSecondary = palette.onSecondary,
                secondaryContainer = palette.tealLight, onSecondaryContainer = palette.brown,
                tertiary = palette.tertiary, onTertiary = palette.onTertiary,
                tertiaryContainer = palette.tertiaryContainer, onTertiaryContainer = palette.onTertiaryContainer,
                background = palette.cream, onBackground = palette.brown,
                surface = palette.cream, onSurface = palette.brown,
                surfaceVariant = palette.peach, onSurfaceVariant = palette.onSurfaceVariant,
                surfaceTint = palette.orange,
                surfaceDim = palette.surfaceDim, surfaceBright = palette.surfaceBright,
                surfaceContainerLowest = palette.surfaceContainerLowest,
                surfaceContainerLow = palette.surfaceContainerLow,
                surfaceContainer = palette.surfaceContainer,
                surfaceContainerHigh = palette.surfaceContainerHigh,
                surfaceContainerHighest = palette.surfaceContainerHighest,
                inverseSurface = palette.inverseSurface, inverseOnSurface = palette.inverseOnSurface,
                inversePrimary = palette.inversePrimary,
                outline = palette.outline, outlineVariant = palette.outlineVariant,
                error = palette.error, onError = palette.onError,
                errorContainer = palette.errorContainer, onErrorContainer = palette.onErrorContainer,
            ),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp),
                extraLarge = RoundedCornerShape(20.dp),
            ),
            content = content,
        )
    }
}
