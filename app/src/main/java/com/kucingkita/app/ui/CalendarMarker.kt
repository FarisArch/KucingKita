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

/** One shape per calendar meaning; colour comes from the active light/dark palette. */
fun markerShape(type: EvType): MarkerShape = when (type) {
    EvType.VET -> MarkerShape.FILLED_DOT
    EvType.MAKAN -> MarkerShape.FILLED_SQUARE
    EvType.BERAT -> MarkerShape.HOLLOW_RING
    EvType.BDAY -> MarkerShape.DIAMOND
}

fun markerColor(type: EvType, palette: KkPalette): Color = when (type) {
    EvType.VET -> palette.markerVet
    EvType.MAKAN -> palette.markerMakan
    EvType.BERAT -> palette.markerBerat
    EvType.BDAY -> palette.markerBday
}

fun markerFor(type: EvType, palette: KkPalette = KkPalette.Light): MarkerSpec =
    MarkerSpec(markerShape(type), markerColor(type, palette))

/** Spoken marker label: names the type and its shape, never colour alone. */
fun markerA11yLabel(type: EvType): String = when (markerShape(type)) {
    MarkerShape.FILLED_DOT -> "${type.label} bulatan"
    MarkerShape.FILLED_SQUARE -> "${type.label} petak"
    MarkerShape.HOLLOW_RING -> "${type.label} bulatan berongga"
    MarkerShape.DIAMOND -> "${type.label} berlian"
}

/**
 * On a selected day cell a filled marker would otherwise merge into the cell fill.
 * Outline filled shapes (Vet circle, Makan square) in the palette's calendar outline
 * there as a legibility aid only: it does not add a meaning, and non-selected
 * days/legend keep the plain fill. Light keeps Brown; dark uses the espresso outline.
 */
fun markerOutline(type: EvType, selected: Boolean, palette: KkPalette = KkPalette.Light): Color? =
    if (selected && markerShape(type) in setOf(MarkerShape.FILLED_DOT, MarkerShape.FILLED_SQUARE)) palette.calendarOutline else null

/**
 * Calendar marker shared by day cells and legend. On the selected day a palette halo
 * sits behind the marker so its own shape and colour stay legible on the cell fill
 * (white on the light orange cell, near-black espresso halo on the dark burnt-orange cell).
 */
@Composable
fun EventMarker(
    type: EvType,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
    selected: Boolean = false,
    accessibleLabel: Boolean = true,
) {
    val palette = LocalKkPalette.current
    val spec = markerFor(type, palette)
    val halo = palette.calendarHalo
    val outline = markerOutline(type, selected, palette)
    val semanticsModifier = if (accessibleLabel) Modifier.semantics { contentDescription = markerA11yLabel(type) } else Modifier
    Canvas(modifier.size(size).then(semanticsModifier)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outer = this.size.minDimension / 2f
        val radius = outer * 0.75f
        val stroke = outer * 0.28f
        if (selected) {
            when (spec.shape) {
                MarkerShape.FILLED_DOT, MarkerShape.HOLLOW_RING -> drawCircle(halo, outer, center)
                MarkerShape.FILLED_SQUARE -> drawPath(square(center, outer), halo)
                MarkerShape.DIAMOND -> drawPath(diamond(center, outer), halo)
            }
        }
        when (spec.shape) {
            MarkerShape.FILLED_DOT -> {
                drawCircle(spec.color, radius, center)
                outline?.let { drawCircle(it, radius, center, style = Stroke(stroke * 0.72f)) }
            }
            MarkerShape.FILLED_SQUARE -> {
                drawPath(square(center, radius), spec.color)
                outline?.let { drawPath(square(center, radius), it, style = Stroke(stroke * 0.72f)) }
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
