package com.kucingkita.app.map

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kucingkita.app.ui.Brown
import com.kucingkita.app.ui.Peach
import com.kucingkita.app.ui.Teal
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

data class KkPoint(
    val lat: Double,
    val lon: Double,
    val title: String,
    val kind: Kind = Kind.SPOT,
    val id: Long = 0,
) {
    enum class Kind { SPOT, LAST_SIGHTING, SIGHTING, PICK }
}

/**
 * Peta ringkas: jubin dari MapConfig.provider, marker, dan sandaran senarai bila tiada internet.
 * MapView diurus hayatnya (onResume/onPause/onDetach) supaya tak bocor.
 */
@Composable
fun KkMap(
    modifier: Modifier = Modifier,
    points: List<KkPoint>,
    center: Pair<Double, Double>? = null,
    zoom: Double = 16.0,
    onPointTap: (KkPoint) -> Unit = {},
    onCenterChanged: ((Double, Double) -> Unit)? = null,
    showZoom: Boolean = true,
) {
    val ctx = LocalContext.current
    val online = remember { MapConfig.hasInternet(ctx) }
    var mapFailed by remember { mutableStateOf(false) }

    if (!online) {
        OfflineMapFallback(points, modifier)
        return
    }

    val mapView = remember {
        MapView(ctx).apply {
            MapConfig.init(ctx)
            setTileSource(MapConfig.provider.tileSource())
            setMultiTouchControls(true)
            setUseDataConnection(true)
            zoomController.setVisibility(
                if (showZoom) CustomZoomButtonsController.Visibility.ALWAYS
                else CustomZoomButtonsController.Visibility.NEVER
            )
            controller.setZoom(zoom)
            if (center != null) controller.setCenter(GeoPoint(center.first, center.second))
        }
    }

    DisposableEffect(mapView) {
        try { mapView.onResume() } catch (e: Exception) { }
        onDispose {
            try { mapView.onPause(); mapView.onDetach() } catch (e: Exception) { }
        }
    }

    Box(modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { mapView },
            update = { map ->
                try {
                    map.overlays.removeAll { it is Marker }
                    points.forEach { p ->
                        val m = Marker(map).apply {
                            position = GeoPoint(p.lat, p.lon)
                            title = p.title
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            setOnMarkerClickListener { _, _ -> onPointTap(p); true }
                        }
                        map.overlays.add(m)
                    }
                    if (onCenterChanged != null) {
                        map.addMapListener(object : org.osmdroid.events.MapListener {
                            override fun onScroll(event: org.osmdroid.events.ScrollEvent?): Boolean {
                                onCenterChanged(map.mapCenter.latitude, map.mapCenter.longitude)
                                return false
                            }
                            override fun onZoom(event: org.osmdroid.events.ZoomEvent?): Boolean = false
                        })
                    }
                    map.invalidate()
                } catch (e: Exception) {
                    mapFailed = true
                }
            },
        )
        if (mapFailed) OfflineMapFallback(points, Modifier.fillMaxSize())
        Text(
            MapConfig.provider.attribution,
            fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                .background(Color.White.copy(alpha = 0.75f)).padding(horizontal = 4.dp),
        )
    }
}

@Composable
fun OfflineMapFallback(points: List<KkPoint>, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Peach).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Peta tak dapat dimuat (tiada internet?)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Brown)
        Text("Semua rekod masih selamat. Ini koordinat yang disimpan:", fontSize = 11.sp)
        if (points.isEmpty()) Text("Tiada lokasi disimpan.", fontSize = 12.sp, color = Teal)
        points.take(8).forEach { p ->
            Row {
                Text("📍", fontSize = 12.sp)
                Spacer(Modifier.width(4.dp))
                Text("${p.title} · ${"%.5f, %.5f".format(p.lat, p.lon)}", fontSize = 11.sp)
            }
        }
        if (points.size > 8) Text("+${points.size - 8} lagi", fontSize = 11.sp, color = Teal)
    }
}

/** Buka lokasi dalam Waze atau Google Maps (jika app ada). */
fun openInMaps(ctx: Context, lat: Double, lon: Double, label: String) {
    val apps = listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse("waze://?ll=$lat,$lon&navigate=yes")) to "com.waze",
        Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")) to "com.google.android.apps.maps",
    )
    for ((intent, pkg) in apps) {
        try {
            intent.setPackage(pkg)
            ctx.startActivity(intent)
            return
        } catch (e: Exception) {
            // cuba yang seterusnya
        }
    }
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")))
    } catch (e: Exception) {
        android.widget.Toast.makeText(ctx, "Tiada app peta dijumpai", android.widget.Toast.LENGTH_SHORT).show()
    }
}

fun copyCoords(ctx: Context, lat: Double, lon: Double) {
    val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
    cm.setPrimaryClip(android.content.ClipData.newPlainText("koordinat", "%.5f, %.5f".format(lat, lon)))
    android.widget.Toast.makeText(ctx, "Koordinat disalin", android.widget.Toast.LENGTH_SHORT).show()
}
