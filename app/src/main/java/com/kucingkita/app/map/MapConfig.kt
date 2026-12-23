package com.kucingkita.app.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.maplibre.android.MapLibre

/** Default map centre when a caller has no saved coordinate to show. Used only for the camera, never saved as a location. */
const val DEFAULT_MAP_LAT = 3.1390
const val DEFAULT_MAP_LON = 101.6869

/** Tolerance used when deciding whether dragging/picking the map has moved past its previous centre. */
const val MAP_PICK_EPSILON = 0.00002

/** Cold style + sprite + glyph + first-tile budget before showing the retry/list fallback. */
const val MAP_LOAD_TIMEOUT_MS = 30_000L

/**
 * Penyedia peta diasingkan dari data lokasi.
 * Lalai: OpenFreeMap (gaya Liberty, data OpenStreetMap). Untuk tukar pelayan/pelayan sendiri,
 * tukar provider di sini sahaja; UI dan storan koordinat tidak perlu diubah.
 */
interface MapTileProvider {
    val name: String
    val attribution: String
    val styleUrl: String
}

object OpenFreeMapTiles : MapTileProvider {
    override val name = "OpenFreeMap"
    override val attribution = "OpenFreeMap © OpenMapTiles Data from OpenStreetMap"
    override val styleUrl = "https://tiles.openfreemap.org/styles/liberty"
}

object MapConfig {
    /** Tukar di sini sahaja untuk guna pelayan jubin/gaya sendiri atau penyedia lain. */
    var provider: MapTileProvider = OpenFreeMapTiles

    fun defaultCenter(): Pair<Double, Double> = DEFAULT_MAP_LAT to DEFAULT_MAP_LON

    /** MapLibre needs one process-wide initialisation before any MapView is created. */
    fun init(ctx: Context) {
        MapLibre.getInstance(ctx.applicationContext)
    }

    fun hasInternet(ctx: Context): Boolean = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (e: Exception) {
        false
    }
}

/** Android geo: navigation URI; the label is already URI-encoded at the Android call site. */
fun geoDirectionsUri(lat: Double, lon: Double, encodedLabel: String): String =
    "geo:$lat,$lon?q=$lat,$lon($encodedLabel)"

/** Web directions fallback when the generic geo: chooser cannot open. */
fun osmDirectionsUri(lat: Double, lon: Double): String =
    "https://www.openstreetmap.org/directions?to=$lat,$lon"

/** Stable marker tag used to map a tapped MapLibre marker back to its KkPoint. */
fun markerKey(kind: String, id: Long): String = "kucingkita:$kind:$id"

/**
 * True when a new map centre differs from the previous selection (or the initial camera anchor)
 * by more than [epsilon]. Keeping this pure makes the "don't pick from the default camera" rule testable.
 */
fun shouldSelectManualCenter(
    previousLat: Double?,
    previousLon: Double?,
    anchorLat: Double,
    anchorLon: Double,
    lat: Double,
    lon: Double,
    epsilon: Double = MAP_PICK_EPSILON,
): Boolean {
    val baseLat = previousLat ?: anchorLat
    val baseLon = previousLon ?: anchorLon
    return kotlin.math.abs(baseLat - lat) > epsilon || kotlin.math.abs(baseLon - lon) > epsilon
}
