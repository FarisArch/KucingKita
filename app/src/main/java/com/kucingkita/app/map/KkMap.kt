package com.kucingkita.app.map

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kucingkita.app.ui.Brown
import com.kucingkita.app.ui.Cream
import com.kucingkita.app.ui.Peach
import kotlinx.coroutines.delay
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

data class KkPoint(
    val lat: Double,
    val lon: Double,
    val title: String,
    val kind: Kind = Kind.SPOT,
    val id: Long = 0,
) {
    enum class Kind { SPOT, LAST_SIGHTING, SIGHTING, PICK }

    /** Stable tag for binding a rendered MapLibre marker back to this point when tapped. */
    fun markerKey(): String = markerKey(kind.name, id)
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
                MapLibreMapBox(
                    points = points,
                    center = center,
                    zoom = zoom,
                    showZoom = showZoom,
                    onPointTap = onPointTap,
                    onCenterChanged = onCenterChanged,
                    onTilesReady = onTilesReady,
                    onRetry = { attempt++ },
                )
            }
        }
    }
}

@Composable
private fun MapLibreMapBox(
    points: List<KkPoint>,
    center: Pair<Double, Double>?,
    zoom: Double,
    showZoom: Boolean,
    onPointTap: ((KkPoint) -> Unit)?,
    onCenterChanged: ((Double, Double) -> Unit)?,
    onTilesReady: (Boolean) -> Unit,
    onRetry: () -> Unit,
) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var tiles by remember { mutableStateOf(Tiles.LOADING) }
    var list by remember { mutableStateOf(false) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleRef by remember { mutableStateOf<Style?>(null) }

    val currentPoints by rememberUpdatedState(points)
    val currentTap by rememberUpdatedState(onPointTap)
    val currentCenterChanged by rememberUpdatedState(onCenterChanged)
    val currentReady by rememberUpdatedState(onTilesReady)

    val initialCenter = center ?: MapConfig.defaultCenter()
    val mapView = remember {
        MapConfig.init(ctx)
        // TextureView mode keeps the map inside Compose's view tree so crosshair/zoom/attribution/fallback overlays draw above it.
        MapView(ctx, MapLibreMapOptions().textureMode(true)).apply { onCreate(null) }
    }

    DisposableEffect(mapView, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> if (!mapView.isDestroyed) mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) mapView.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            if (!mapView.isDestroyed) {
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    DisposableEffect(mapView) {
        val onLoaded = MapView.OnDidFinishLoadingMapListener {
            if (tiles != Tiles.READY) {
                tiles = Tiles.READY
                currentReady(true)
            }
        }
        val onFailed = MapView.OnDidFailLoadingMapListener {
            if (tiles != Tiles.READY) {
                tiles = Tiles.FAILED
                currentReady(false)
            }
        }
        mapView.addOnDidFinishLoadingMapListener(onLoaded)
        mapView.addOnDidFailLoadingMapListener(onFailed)
        onDispose {
            mapView.removeOnDidFinishLoadingMapListener(onLoaded)
            mapView.removeOnDidFailLoadingMapListener(onFailed)
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            mapRef = map
            map.uiSettings.isAttributionEnabled = false
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isCompassEnabled = false
            map.moveCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(initialCenter.first, initialCenter.second), zoom),
            )

            var gestureMoving = false
            map.addOnCameraMoveStartedListener { reason ->
                gestureMoving = reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE
            }
            map.addOnCameraMoveListener {
                if (gestureMoving) {
                    val target = map.cameraPosition.target
                    if (target != null) currentCenterChanged?.invoke(target.latitude, target.longitude)
                }
            }
            map.addOnCameraIdleListener { gestureMoving = false }

            map.setOnMarkerClickListener { marker ->
                val key = marker.title ?: return@setOnMarkerClickListener false
                val point = currentPoints.firstOrNull { it.markerKey() == key }
                if (point != null) {
                    currentTap?.invoke(point)
                    true
                } else {
                    false
                }
            }

            map.setStyle(Style.Builder().fromUri(MapConfig.provider.styleUrl)) { loaded ->
                styleRef = loaded
            }
        }
    }

    // Give the remote style/tiles the same 10 s budget as the old map; a failure or timeout shows the list.
    LaunchedEffect(Unit) {
        delay(10_000L)
        if (tiles == Tiles.LOADING) {
            tiles = Tiles.FAILED
            currentReady(false)
        }
    }

    LaunchedEffect(points, styleRef, mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        if (styleRef == null) return@LaunchedEffect
        map.removeAnnotations()
        val icon = IconFactory.getInstance(ctx).defaultMarker()
        points.forEach { point ->
            map.addMarker(
                MarkerOptions()
                    .position(LatLng(point.lat, point.lon))
                    .title(point.markerKey())
                    .icon(icon),
            )
        }
    }

    LaunchedEffect(center, zoom, mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        if (center != null) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(center.first, center.second), zoom))
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        if (showZoom) {
            Column(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapZoomButton(Icons.Default.Add, "Zum masuk") {
                    mapRef?.animateCamera(CameraUpdateFactory.zoomIn(), 150)
                }
                MapZoomButton(Icons.Default.Remove, "Zum keluar") {
                    mapRef?.animateCamera(CameraUpdateFactory.zoomOut(), 150)
                }
            }
        }

        when {
            tiles == Tiles.FAILED || list -> MapFallback(
                points,
                if (tiles == Tiles.FAILED) Tiles.FAILED else Tiles.LOADING,
                onPointTap,
                onRetry = if (tiles == Tiles.FAILED) onRetry else ({ list = false }),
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

@Composable
private fun MapZoomButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Cream)
            .border(1.dp, Color(0xFFE6D8C4), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        Alignment.Center,
    ) {
        Icon(icon, description, tint = Brown, modifier = Modifier.size(22.dp))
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
