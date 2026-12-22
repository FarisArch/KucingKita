package com.kucingkita.app.map

import org.maplibre.geojson.FeatureCollection

const val MARKER_SOURCE_ID = "kucingkita-markers"
const val MARKER_LAYER_ID = "kucingkita-markers-symbol"
const val MARKER_IMAGE_ID = "kucingkita-pin"
const val MARKER_PROP_KEY = "markerKey"

/** Pure GeoJSON FeatureCollection builder for the SymbolLayer markers. Coordinates are [lon, lat] per GeoJSON. */
fun markerFeatureCollectionJson(points: List<KkPoint>): String {
    val features = points.joinToString(separator = ",") { point ->
        val key = escapeJson(point.markerKey())
        """{"type":"Feature","id":"$key","properties":{"$MARKER_PROP_KEY":"$key"},"geometry":{"type":"Point","coordinates":[${point.lon},${point.lat}]}}"""
    }
    return """{"type":"FeatureCollection","features":[$features]}"""
}

/**
 * Typed MapLibre FeatureCollection with an explicit unique top-level id per feature.
 * Sent through GeoJsonSource.setGeoJson(FeatureCollection) instead of the raw string overload.
 */
fun markerFeatureCollection(points: List<KkPoint>): FeatureCollection =
    requireNotNull(FeatureCollection.fromJson(markerFeatureCollectionJson(points))) {
        "Invalid marker FeatureCollection JSON"
    }

/** Maps a tapped SymbolLayer feature's markerKey property back to the matching KkPoint (first match wins). */
fun markerPointForTap(points: List<KkPoint>, markerKey: String?): KkPoint? {
    if (markerKey.isNullOrBlank()) return null
    return points.firstOrNull { it.markerKey() == markerKey }
}

private fun escapeJson(value: String): String {
    val out = StringBuilder(value.length + 8)
    for (ch in value) {
        when (ch) {
            '\\' -> out.append("\\\\")
            '"' -> out.append("\\\"")
            '\n' -> out.append("\\n")
            '\r' -> out.append("\\r")
            '\t' -> out.append("\\t")
            else -> if (ch < ' ') {
                out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
            } else {
                out.append(ch)
            }
        }
    }
    return out.toString()
}
