package com.kucingkita.app.map

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kucingkita.app.R
import com.kucingkita.app.ui.Brown
import com.kucingkita.app.ui.Cream
import com.kucingkita.app.ui.LocalKkPalette
import com.kucingkita.app.ui.MapControlBorder
import com.kucingkita.app.ui.Peach
import kotlinx.coroutines.delay
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point
import kotlin.math.roundToInt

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
    val pinDrawable = if (LocalKkPalette.current.isDark) R.drawable.ic_map_pin_dark else R.drawable.ic_map_pin
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var tiles by remember { mutableStateOf(Tiles.LOADING) }
    var list by remember { mutableStateOf(false) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleRef by remember { mutableStateOf<Style?>(null) }
    var appliedMarkerJson by remember { mutableStateOf<String?>(null) }

    val currentPoints by rememberUpdatedState(points)
    val currentTap by rememberUpdatedState(onPointTap)
    val currentCenterChanged by rememberUpdatedState(onCenterChanged)
    val currentReady by rememberUpdatedState(onTilesReady)

    val initialCenter = center ?: MapConfig.defaultCenter()
    val mapView: MapView = remember {
        MapConfig.init(ctx)
        // TextureView mode keeps the map inside Compose's view tree so crosshair/zoom/attribution/fallback overlays draw above it.
        val view = MapView(ctx, MapLibreMapOptions.createFromAttributes(ctx, null).textureMode(true))
        view.onCreate(null)
        view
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
            // Fail fast only when the style itself did not load; a late tile failure is covered by the timeout.
            if (tiles != Tiles.READY && styleRef == null) {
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

            map.addOnMapClickListener { latLng ->
                val density = ctx.resources.displayMetrics.density
                val slop = 24f * density
                val screen = runCatching { map.projection.toScreenLocation(latLng) }.getOrNull()
                    ?: return@addOnMapClickListener false
                val hitArea = RectF(screen.x - slop, screen.y - slop, screen.x + slop, screen.y + slop)
                val features = map.queryRenderedFeatures(hitArea, MARKER_LAYER_ID)
                val candidates = features.mapNotNull { feature ->
                    val key = feature.getStringProperty(MARKER_PROP_KEY)?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val point = feature.geometry() as? Point ?: return@mapNotNull null
                    val lat = point.latitude()
                    val lon = point.longitude()
                    if (!lat.isFinite() || !lon.isFinite()) return@mapNotNull null
                    val anchor = runCatching { map.projection.toScreenLocation(LatLng(lat, lon)) }.getOrNull()
                        ?: return@mapNotNull null
                    if (!anchor.x.isFinite() || !anchor.y.isFinite()) return@mapNotNull null
                    MarkerCandidate(anchor.x, anchor.y, key)
                }
                // Query rect can contain several nearby pins; always pick the nearest anchor, never list order.
                val key = nearestMarkerKey(screen.x, screen.y, candidates)
                val target = markerPointForTap(currentPoints, key)
                if (target != null) {
                    currentTap?.invoke(target)
                    true
                } else {
                    false
                }
            }

            map.setStyle(
                Style.Builder().fromUri(MapConfig.provider.styleUrl)
                    .withImage(MARKER_IMAGE_ID, createPinBitmap(ctx, pinDrawable)),
            ) { loaded ->
                loaded.addSource(GeoJsonSource(MARKER_SOURCE_ID, markerFeatureCollection(currentPoints)))
                loaded.addLayer(markerSymbolLayer())
                appliedMarkerJson = markerFeatureCollectionJson(currentPoints)
                styleRef = loaded
            }
        }
    }

    // Cold style + sprite + glyph + first-tile budget. The loading overlay offers "Lihat senarai" immediately.
    LaunchedEffect(Unit) {
        delay(MAP_LOAD_TIMEOUT_MS)
        if (tiles == Tiles.LOADING) {
            tiles = Tiles.FAILED
            currentReady(false)
        }
    }

    LaunchedEffect(points, styleRef, mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        if (styleRef == null) return@LaunchedEffect
        val json = markerFeatureCollectionJson(points)
        if (json == appliedMarkerJson) return@LaunchedEffect
        val source = map.getStyle()?.getSourceAs<GeoJsonSource>(MARKER_SOURCE_ID) ?: return@LaunchedEffect
        source.setGeoJson(markerFeatureCollection(points))
        appliedMarkerJson = json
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
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                .clip(RoundedCornerShape(6.dp)).background(Cream)
                .padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

private fun markerSymbolLayer(): SymbolLayer =
    SymbolLayer(MARKER_LAYER_ID, MARKER_SOURCE_ID).withProperties(
        PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_POINT),
        PropertyFactory.iconImage(MARKER_IMAGE_ID),
        PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
        PropertyFactory.iconSize(1.0f),
        PropertyFactory.iconAllowOverlap(true),
        PropertyFactory.iconIgnorePlacement(true),
        PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_VIEWPORT),
        PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT),
    )

private fun createPinBitmap(ctx: Context, drawableRes: Int): Bitmap {
    val drawable = ContextCompat.getDrawable(ctx, drawableRes)
        ?: error("Missing map pin drawable")
    val dm = ctx.resources.displayMetrics
    val width = (36f * dm.density).roundToInt().coerceAtLeast(1)
    val height = (48f * dm.density).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(canvas)
    bitmap.density = dm.densityDpi
    return bitmap
}

@Composable
private fun MapZoomButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Cream)
            .border(1.dp, MapControlBorder, RoundedCornerShape(10.dp))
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

/** Buka lokasi dalam pemilih app peta Android; kalau tak dapat dibuka, cuba arah OpenStreetMap dalam pelayar. */
fun openInMaps(ctx: Context, lat: Double, lon: Double, label: String) {
    val geo = Intent(Intent.ACTION_VIEW, Uri.parse(geoDirectionsUri(lat, lon, Uri.encode(label))))
    val hasGeoHandler = try {
        ctx.packageManager.queryIntentActivities(geo, PackageManager.MATCH_DEFAULT_ONLY).isNotEmpty()
    } catch (e: Exception) {
        false
    }
    if (hasGeoHandler) {
        try {
            ctx.startActivity(Intent.createChooser(geo, "Navigasi dengan"))
            return
        } catch (e: Exception) {
            // cuba fallback web
        }
    }
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(osmDirectionsUri(lat, lon))))
    } catch (e: Exception) {
        android.widget.Toast.makeText(ctx, "Tiada app peta dijumpai", android.widget.Toast.LENGTH_SHORT).show()
    }
}

fun copyCoords(ctx: Context, lat: Double, lon: Double) {
    val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
    cm.setPrimaryClip(android.content.ClipData.newPlainText("koordinat", "%.5f, %.5f".format(lat, lon)))
    android.widget.Toast.makeText(ctx, "Koordinat disalin", android.widget.Toast.LENGTH_SHORT).show()
}
