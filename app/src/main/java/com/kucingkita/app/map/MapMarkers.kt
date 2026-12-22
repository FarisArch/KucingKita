package com.kucingkita.app.map

const val MARKER_SOURCE_ID = "kucingkita-markers"
const val MARKER_LAYER_ID = "kucingkita-markers-symbol"
const val MARKER_IMAGE_ID = "kucingkita-pin"
const val MARKER_PROP_KEY = "markerKey"

/** Pure GeoJSON FeatureCollection builder for the SymbolLayer markers. Coordinates are [lon, lat] per GeoJSON. */
fun markerFeatureCollectionJson(points: List<KkPoint>): String {
    val features = points.joinToString(separator = ",") { point ->
        """{"type":"Feature","properties":{"$MARKER_PROP_KEY":"${escapeJson(point.markerKey())}"},"geometry":{"type":"Point","coordinates":[${point.lon},${point.lat}]}}"""
    }
    return """{"type":"FeatureCollection","features":[$features]}"""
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
