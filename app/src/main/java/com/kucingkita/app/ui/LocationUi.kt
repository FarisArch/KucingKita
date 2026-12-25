package com.kucingkita.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kucingkita.app.location.Fix
import com.kucingkita.app.location.Loc
import com.kucingkita.app.map.KkMap
import com.kucingkita.app.map.MapConfig
import com.kucingkita.app.map.shouldSelectManualCenter
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal const val SOURCE_GPS = "gps"
internal const val SOURCE_MANUAL = "manual"

internal fun locationDescription(source: String?, accuracy: Float?): String? {
    val method = when (source) {
        SOURCE_GPS -> "Lokasi GPS"
        SOURCE_MANUAL -> "Titik dipilih atas peta"
        else -> null
    }
    val precision = accuracy?.takeIf { it.isFinite() && it > 0 }?.let {
        "Ketepatan ± " + it.roundToInt().coerceAtLeast(1) + " m"
    }
    return listOfNotNull(method, precision).joinToString(" · ").ifBlank { null }
}

@Composable
private fun GpsAction(onGetGps: suspend () -> Fix?, onFix: (Fix) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnFix by rememberUpdatedState(onFix)
    var busy by remember { mutableStateOf(false) }
    var requesting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun grab() {
        if (!Loc.enabled(ctx)) {
            message = "Lokasi tak tersedia. Hidupkan lokasi atau tukar izin lokasi dalam tetapan telefon."
            return
        }
        busy = true
        message = null
        scope.launch {
            try {
                val fix = onGetGps()
                message = when {
                    fix == null -> "Tak dapat lokasi. Cuba lagi atau isi lokasi secara manual."
                    fix.cached -> "Guna bacaan lokasi terakhir."
                    else -> null
                }
                if (fix != null) latestOnFix(fix)
            } finally {
                busy = false
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        requesting = false
        if (Loc.hasPermission(ctx)) grab()
        else message = "Izin lokasi tak diberi. Kau masih boleh isi lokasi secara manual."
    }

    FilledTonalButton(
        onClick = {
            if (Loc.hasPermission(ctx)) grab()
            else {
                requesting = true
                permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        },
        enabled = !busy && !requesting,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = TealLight, contentColor = TextTeal),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(if (busy) "Sedang cari lokasi…" else "Guna lokasi GPS")
    }
    message?.let { Text(it, fontSize = 12.sp, color = Brown) }
}

@Composable
fun LocationField(
    vm: AppViewModel,
    lat: Double?,
    lon: Double?,
    accuracy: Float?,
    source: String?,
    text: String,
    onLoc: (Double?, Double?, Float?, String?) -> Unit,
    onText: (String) -> Unit,
    label: String = "Lokasi (pilihan)",
    hint: String = "Cth. belakang Blok A, dekat tong sampah",
) {
    var picking by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GpsAction({ vm.currentFix() }) { onLoc(it.lat, it.lon, it.accuracy.takeIf { a -> a > 0 }, SOURCE_GPS) }
        OutlinedButton(
            { picking = true },
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Text("Pilih atas peta") }

        if (lat != null && lon != null) {
            Card2(Modifier.fillMaxWidth(), TealLight) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(coordsText(lat, lon), fontWeight = FontWeight.SemiBold)
                        locationDescription(source, accuracy)?.let { Text(it, fontSize = 12.sp) }
                    }
                    TextButton({ onLoc(null, null, null, null) }) { Text("Buang") }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                label,
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(
                text, onText, modifier = Modifier.fillMaxWidth(),
                minLines = 1, maxLines = 3,
            )
            Text(hint, fontSize = 11.sp, lineHeight = 15.sp, color = TextMuted)
        }
    }
    if (picking) MapPickerDialog(
        initial = remember { if (lat != null && lon != null) MapSelection(lat, lon, accuracy, source) else null },
        onDismiss = { picking = false },
        onGetGps = { vm.currentFix() },
        onPicked = { onLoc(it.lat, it.lon, it.accuracy, it.source); picking = false },
    )
}

private data class MapSelection(val lat: Double, val lon: Double, val accuracy: Float?, val source: String?)

@Composable
private fun MapPickerDialog(
    initial: MapSelection?,
    onDismiss: () -> Unit,
    onGetGps: suspend () -> Fix?,
    onPicked: (MapSelection) -> Unit,
) {
    var selection by remember { mutableStateOf(initial) }
    var start by remember { mutableStateOf(initial?.let { it.lat to it.lon } ?: MapConfig.defaultCenter()) }
    var mapKey by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    val chosen = selection
    val isDark = LocalKkPalette.current.isDark
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Cream)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Pilih titik", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                TextButton(onDismiss) { Text("Tutup") }
            }
            Box(Modifier.weight(1f)) {
                key(mapKey) {
                    KkMap(
                        modifier = Modifier.fillMaxSize(),
                        points = emptyList(),
                        center = start,
                        zoom = 17.0,
                        showZoom = false,
                        onCenterChanged = { lat, lon ->
                            val previous = selection
                            if (shouldSelectManualCenter(
                                    previous?.lat, previous?.lon,
                                    start.first, start.second,
                                    lat, lon,
                                )
                            ) {
                                selection = MapSelection(lat, lon, null, SOURCE_MANUAL)
                            }
                        },
                        onTilesReady = { ready = it },
                    )
                }
                if (ready) {
                    if (isDark) {
                        // The map canvas stays light in dark mode, so the crosshair sits on an
                        // espresso disc to keep the apricot icon legible over light tiles.
                        Box(
                            Modifier.align(Alignment.Center).size(40.dp).clip(CircleShape).background(Cream),
                            Alignment.Center,
                        ) { Icon(Icons.Default.Add, "Titik dipilih", tint = ActionOrange, modifier = Modifier.size(32.dp)) }
                    } else {
                        Icon(Icons.Default.Add, "Titik dipilih", tint = ActionOrange, modifier = Modifier.align(Alignment.Center).size(32.dp))
                    }
                }
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (chosen == null) Text(
                    if (initial == null) "Peta mula di Kuala Lumpur. Gerakkan ke lokasi kucing, atau guna GPS."
                    else "Gerakkan peta untuk pilih titik, atau guna GPS.",
                    fontSize = 12.sp, color = TextMuted,
                )
                else {
                    Text(coordsText(chosen.lat, chosen.lon), fontSize = 13.sp)
                    locationDescription(chosen.source, chosen.accuracy)?.let { Text(it, fontSize = 12.sp, color = TextMuted) }
                }
                GpsAction(onGetGps) {
                    selection = MapSelection(it.lat, it.lon, it.accuracy.takeIf { a -> a > 0 }, SOURCE_GPS)
                    start = it.lat to it.lon
                    ready = false
                    mapKey++
                }
                Button(
                    onClick = { chosen?.let(onPicked) },
                    enabled = chosen != null && (chosen === initial || chosen.source != SOURCE_MANUAL || ready),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Guna titik ni") }
            }
        }
    }
}
