package com.kucingkita.app.map

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kucingkita.app.ui.Brown
import com.kucingkita.app.ui.Peach
import com.kucingkita.app.ui.Cream
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.ExpirableBitmapDrawable
import org.osmdroid.util.MapTileIndex
import org.osmdroid.util.TileSystem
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

private enum class Tiles { LOADING, READY, FAILED, OFFLINE }

@Composable
fun KkMap(
    modifier: Modifier = Modifier,
    points: List<KkPoint>,
    center: Pair<Double, Double>? = null,
    zoom: Double = 16.0,
    onPointTap: ((KkPoint) -> Unit)? = null,
    onCenterChanged: ((Double, Double) -> Unit)? = null,
    showZoom: Boolean = true,
    onTilesReady: (Boolean) -> Unit = {},
) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var attempt by remember { mutableIntStateOf(0) }
    var online by remember { mutableStateOf(MapConfig.hasInternet(ctx)) }
    val readyCallback by rememberUpdatedState(onTilesReady)
    val pointCallback by rememberUpdatedState(onPointTap)
    val centerCallback by rememberUpdatedState(onCenterChanged)

    LaunchedEffect(ctx, lifecycle, attempt) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                online = MapConfig.hasInternet(ctx)
                delay(1_000L)
            }
        }
    }

    Box(modifier.background(Cream)) {
        if (!online) {
            LaunchedEffect(Unit) { readyCallback(false) }
            MapFallback(points, Tiles.OFFLINE, onPointTap) { attempt++ }
        } else {
            key(attempt) {
                var tiles by remember { mutableStateOf(Tiles.LOADING) }
                var list by remember { mutableStateOf(false) }
                val mapView = remember {
                    MapConfig.init(ctx)
                    MapView(ctx).apply {
                        setDestroyMode(false)
                        setTileSource(MapConfig.provider.tileSource())
                        setMultiTouchControls(true)
                        setUseDataConnection(true)
                        zoomController.setVisibility(
                            if (showZoom) CustomZoomButtonsController.Visibility.ALWAYS
                            else CustomZoomButtonsController.Visibility.NEVER,
                        )
                        controller.setZoom(zoom)
                        if (center != null) controller.setCenter(GeoPoint(center.first, center.second))
                    }
                }

                DisposableEffect(mapView, lifecycle) {
                    var touched = false
                    mapView.setOnTouchListener { _, event ->
                        if (event.actionMasked == MotionEvent.ACTION_DOWN) touched = true
                        false
                    }
                    val listener = object : MapListener {
                        override fun onScroll(event: ScrollEvent?): Boolean {
                            if (touched) {
                                val point = mapView.mapCenter
                                centerCallback?.invoke(point.latitude, point.longitude)
                            }
                            return false
                        }

                        override fun onZoom(event: ZoomEvent?): Boolean = false
                    }
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> mapView.onResume()
                            Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                            else -> Unit
                        }
                    }
                    mapView.addMapListener(listener)
                    lifecycle.addObserver(observer)
                    onDispose {
                        lifecycle.removeObserver(observer)
                        mapView.removeMapListener(listener)
                        mapView.setOnTouchListener(null)
                        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
                        mapView.onDetach()
                    }
                }

                LaunchedEffect(mapView, lifecycle) {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                        var previousTile: Long? = null
                        var started = SystemClock.elapsedRealtime()
                        while (true) {
                            if (mapView.isLaidOut && mapView.width > 0 && mapView.height > 0) {
                                val point = mapView.mapCenter
                                val tileZoom = TileSystem.getInputTileZoomLevel(mapView.zoomLevelDouble)
                                val system = MapView.getTileSystem()
                                val tile = MapTileIndex.getTileIndex(
                                    tileZoom,
                                    system.getTileXFromLongitude(point.longitude, tileZoom),
                                    system.getTileYFromLatitude(point.latitude, tileZoom),
                                )
                                val now = SystemClock.elapsedRealtime()
                                if (tile != previousTile) {
                                    started = now
                                    previousTile = tile
                                }
                                val drawable = mapView.tileProvider.tileCache.getMapTile(tile)
                                tiles = when {
                                    drawable != null && ExpirableBitmapDrawable.getState(drawable) != ExpirableBitmapDrawable.NOT_FOUND ->
                                        Tiles.READY
                                    now - started >= 10_000L -> Tiles.FAILED
                                    else -> Tiles.LOADING
                                }
                            }
                            delay(250L)
                        }
                    }
                }

                LaunchedEffect(tiles, list) { readyCallback(tiles == Tiles.READY && !list) }

                AndroidView(modifier = Modifier.fillMaxSize(), factory = { mapView })
                LaunchedEffect(mapView, points) {
                    mapView.overlays.removeAll { it is Marker }
                    points.forEach { point ->
                        mapView.overlays.add(Marker(mapView).apply {
                            position = GeoPoint(point.lat, point.lon)
                            title = point.title
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            setOnMarkerClickListener { _, _ ->
                                val action = pointCallback
                                if (action != null) action(point)
                                action != null
                            }
                        })
                    }
                    mapView.invalidate()
                }

                when {
                    tiles == Tiles.FAILED || list -> MapFallback(
                        points, tiles, onPointTap,
                        onRetry = if (tiles == Tiles.FAILED) ({ attempt++ }) else ({ list = false }),
                    )
                    tiles == Tiles.LOADING -> Row(
                        Modifier.align(Alignment.TopCenter).padding(8.dp)
                            .clip(RoundedCornerShape(12.dp)).background(Cream).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Sedang muatkan peta…", fontSize = 12.sp)
                        if (points.isNotEmpty()) TextButton({ list = true }) { Text("Lihat senarai") }
                    }
                }
                if (!list && tiles != Tiles.FAILED) Text(
                    MapConfig.provider.attribution,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomStart).background(Cream).padding(4.dp),
                )
            }
        }
    }
}

@Composable
private fun MapFallback(
    points: List<KkPoint>,
    tiles: Tiles,
    onPointTap: ((KkPoint) -> Unit)?,
    onRetry: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().background(Peach),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(
                when (tiles) {
                    Tiles.OFFLINE -> "Peta tak tersedia tanpa internet"
                    Tiles.FAILED -> "Peta tak dapat dimuat"
                    else -> "Lokasi disimpan"
                },
                fontWeight = FontWeight.Bold, color = Brown,
            )
            Text(
                if (points.isEmpty()) "Tiada koordinat dalam senarai ni."
                else "Kau masih boleh buka rekod dari senarai ni.",
                fontSize = 12.sp,
            )
            TextButton(onRetry) {
                Text(if (tiles == Tiles.OFFLINE || tiles == Tiles.FAILED) "Cuba lagi" else "Kembali ke peta")
            }
        }
        items(points) { point ->
            val row = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            Column(
                (if (onPointTap == null) row else row.clickable { onPointTap(point) }).padding(8.dp),
            ) {
                Text(point.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("%.5f, %.5f".format(point.lat, point.lon), fontSize = 12.sp, color = Brown)
            }
        }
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
