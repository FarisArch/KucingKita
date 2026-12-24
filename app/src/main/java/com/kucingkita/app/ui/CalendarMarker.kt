package com.kucingkita.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class MarkerShape { FILLED_DOT, FILLED_SQUARE, HOLLOW_RING, DIAMOND }

data class MarkerSpec(val shape: MarkerShape, val color: Color)

/** One shape per calendar meaning; colour is kept from the existing EvType tokens. */
fun markerFor(type: EvType): MarkerSpec = when (type) {
    EvType.VET -> MarkerSpec(MarkerShape.FILLED_DOT, type.color)
    EvType.MAKAN -> MarkerSpec(MarkerShape.FILLED_SQUARE, type.color)
    EvType.BERAT -> MarkerSpec(MarkerShape.HOLLOW_RING, type.color)
    EvType.BDAY -> MarkerSpec(MarkerShape.DIAMOND, type.color)
}

/** Spoken marker label: names the type and its shape, never colour alone. */
fun markerA11yLabel(type: EvType): String = when (markerFor(type).shape) {
    MarkerShape.FILLED_DOT -> "${type.label} bulatan"
    MarkerShape.FILLED_SQUARE -> "${type.label} petak"
    MarkerShape.HOLLOW_RING -> "${type.label} bulatan berongga"
    MarkerShape.DIAMOND -> "${type.label} berlian"
}

/**
 * On an orange selected day cell a filled orange Vet dot would otherwise merge into the
 * cell fill. Outline filled shapes (Vet circle, Makan square) in existing Brown there as
 * a legibility aid only: it does not add a meaning, and non-selected days/legend keep
 * the plain fill.
 */
fun markerOutline(type: EvType, selected: Boolean): Color? =
    if (selected && markerFor(type).shape in setOf(MarkerShape.FILLED_DOT, MarkerShape.FILLED_SQUARE)) Brown else null

/**
 * Calendar marker shared by day cells and legend. On the selected day a white halo
 * sits behind the marker so its own shape and colour stay legible on the orange fill.
 */
@Composable
fun EventMarker(
    type: EvType,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
    selected: Boolean = false,
    accessibleLabel: Boolean = true,
) {
    val semanticsModifier = if (accessibleLabel) Modifier.semantics { contentDescription = markerA11yLabel(type) } else Modifier
    Canvas(modifier.size(size).then(semanticsModifier)) {
        val spec = markerFor(type)
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outer = this.size.minDimension / 2f
        val radius = outer * 0.75f
        val stroke = outer * 0.28f
        if (selected) {
            when (spec.shape) {
                MarkerShape.FILLED_DOT, MarkerShape.HOLLOW_RING -> drawCircle(Color.White, outer, center)
                MarkerShape.FILLED_SQUARE -> drawPath(square(center, outer), Color.White)
                MarkerShape.DIAMOND -> drawPath(diamond(center, outer), Color.White)
            }
        }
        when (spec.shape) {
            MarkerShape.FILLED_DOT -> {
                drawCircle(spec.color, radius, center)
                markerOutline(type, selected)?.let { outline ->
                    drawCircle(outline, radius, center, style = Stroke(stroke * 0.72f))
                }
            }
            MarkerShape.FILLED_SQUARE -> {
                drawPath(square(center, radius), spec.color)
                markerOutline(type, selected)?.let { outline ->
                    drawPath(square(center, radius), outline, style = Stroke(stroke * 0.72f))
                }
            }
            MarkerShape.HOLLOW_RING -> drawCircle(spec.color, radius - stroke / 2f, center, style = Stroke(stroke))
            MarkerShape.DIAMOND -> drawPath(diamond(center, radius), spec.color)
        }
    }
}

private fun square(center: Offset, half: Float): Path = Path().apply {
    moveTo(center.x - half, center.y - half)
    lineTo(center.x + half, center.y - half)
    lineTo(center.x + half, center.y + half)
    lineTo(center.x - half, center.y + half)
    close()
}

private fun diamond(center: Offset, radius: Float): Path = Path().apply {
    moveTo(center.x, center.y - radius)
    lineTo(center.x + radius, center.y)
    lineTo(center.x, center.y + radius)
    lineTo(center.x - radius, center.y)
    close()
}
