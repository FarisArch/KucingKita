package com.kucingkita.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kucingkita.app.location.Fix
import com.kucingkita.app.location.Loc
import com.kucingkita.app.map.KkMap
import com.kucingkita.app.map.KkPoint
import kotlinx.coroutines.launch

/**
 * Medan lokasi boleh guna: GPS semasa, pilih atas peta, atau taip keterangan manual.
 * Izin diminta hanya bila pengguna tekan butang — tiada tracking belakang.
 */
@Composable
fun LocationField(
    vm: AppViewModel,
    lat: Double?,
    lon: Double?,
    accuracy: Float?,
    text: String,
    onLoc: (lat: Double?, lon: Double?, accuracy: Float?) -> Unit,
    onText: (String) -> Unit,
    label: String = "Lokasi (pilihan)",
    hint: String = "cth. Belakang Blok A, dekat tong sampah",
) {
    val ctx = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun grab() {
        busy = true
        msg = null
        val fix: Fix? = vm.currentFix()
        busy = false
        if (fix == null) msg = "Tak dapat lokasi. Cuba lagi, pilih atas peta, atau taip manual."
        else onLoc(fix.lat, fix.lon, fix.accuracy)
    }

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) scope.launch { grab() }
        else msg = "Izin lokasi tak diberi. Tak apa — taip lokasi manual atau pilih atas peta."
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    when {
                        Loc.hasPermission(ctx) -> scope.launch { grab() }
                        else -> perm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                },
                enabled = !busy,
                shape = RoundedCornerShape(12.dp),
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                else Text("📍", fontSize = 13.sp)
                Spacer(Modifier.width(4.dp))
                Text(if (busy) "Cari..." else "Guna GPS", fontSize = 12.sp)
            }
            OutlinedButton({ picking = true }, shape = RoundedCornerShape(12.dp)) {
                Text("🗺 Pilih atas peta", fontSize = 12.sp)
            }
        }
        if (lat != null && lon != null) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TealLight).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(coordsText(lat, lon), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            accuracy == null || accuracy <= 0f -> "Ketepatan tak diketahui"
                            else -> "Ketepatan ± ${accuracy.toInt()} m" + if (accuracy > 100f) " · anggaran" else ""
                        },
                        fontSize = 10.sp,
                    )
                }
                TextButton({ onLoc(null, null, null) }) { Text("Buang", fontSize = 11.sp, color = Color(0xFFC0392B)) }
            }
        }
        msg?.let { Text(it, fontSize = 11.sp, color = Orange) }
        OutlinedTextField(text, onText, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 2)
        Text(hint, fontSize = 10.sp, color = Color.Gray)
    }

    if (picking) MapPickerDialog(
        initialLat = lat,
        initialLon = lon,
        onDismiss = { picking = false },
        onGetGps = { vm.currentFix() },
        onPicked = { la, lo, acc -> onLoc(la, lo, acc); picking = false },
    )
}

/** Pilih titik atas peta (pin manual) atau guna GPS. */
@Composable
fun MapPickerDialog(
    initialLat: Double?,
    initialLon: Double?,
    onDismiss: () -> Unit,
    onGetGps: suspend () -> Fix?,
    onPicked: (Double, Double, Float?) -> Unit,
) {
    val ctx = LocalContext.current
    var center by remember { mutableStateOf(initialLat to initialLon) }
    var key by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val start = center.let { (a, b) ->
        if (a != null && b != null) GeoPointPair(a, b) else GeoPointPair(3.1390, 101.6869)
    }
    Dialog({ if (!busy) onDismiss() }, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Cream)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Pilih titik", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                TextButton(onDismiss) { Text("Tutup") }
            }
            Box(Modifier.weight(1f)) {
                key(key) {
                    KkMap(
                        modifier = Modifier.fillMaxSize(),
                        points = emptyList(),
                        center = start.lat to start.lon,
                        zoom = 17.0,
                        showZoom = false,
                        onCenterChanged = { a, b -> center = a to b },
                    )
                }
                Text(
                    "＋", fontSize = 34.sp, color = Orange,
                    modifier = Modifier.align(Alignment.Center).offset(y = (-12).dp),
                )
                Text(
                    "Gerakkan peta, titik tengah tu lokasi kau",
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.9f)).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(coordsText(center.first, center.second), fontSize = 12.sp)
                OutlinedButton(
                    {
                        scope.launch {
                            busy = true
                            val fix = onGetGps()
                            busy = false
                            if (fix != null) {
                                center = fix.lat to fix.lon
                                key++
                            }
                        }
                    },
                    Modifier.fillMaxWidth(),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp) else Text("📍")
                    Spacer(Modifier.width(6.dp))
                    Text("Guna lokasi semasa", fontSize = 12.sp)
                }
                PrimaryButton("Guna titik ni") {
                    val (a, b) = center
                    if (a != null && b != null) onPicked(a, b, null) else onDismiss()
                }
            }
        }
    }
}

data class GeoPointPair(val lat: Double, val lon: Double)
