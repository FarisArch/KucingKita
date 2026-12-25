package com.kucingkita.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kucingkita.app.data.*
import com.kucingkita.app.map.KkMap
import com.kucingkita.app.map.KkPoint
import com.kucingkita.app.map.openInMaps

/**
 * Peta spot makan & sejarah sighting. Peta hanya paparan — semua data kekal dalam DB walaupun
 * jubin peta gagal dimuat (ada senarai sandaran).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapScreen(vm: AppViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    val feeds by vm.feedEvents.collectAsStateWithLifecycle(emptyList())
    var showSightings by rememberSaveable { mutableStateOf(false) }
    var selectedPoint by remember { mutableStateOf<KkPoint?>(null) }
    val selectedSpot = spots.firstOrNull { selectedPoint?.kind == KkPoint.Kind.SPOT && it.id == selectedPoint?.id }
    val selectedSighting = sightings.firstOrNull { selectedPoint?.kind == KkPoint.Kind.SIGHTING && it.id == selectedPoint?.id }
    var feed by rememberSaveable { mutableStateOf(false) }
    var sighting by rememberSaveable { mutableStateOf(false) }

    val spotPoints = spots.filter { it.lat != null && it.lon != null }
        .map { KkPoint(it.lat!!, it.lon!!, it.name + if (it.archived) " (arkib)" else "", KkPoint.Kind.SPOT, it.id) }
    val sightPoints = sightings.filter { it.lat != null && it.lon != null }
        .map { g ->
            KkPoint(
                g.lat!!, g.lon!!,
                "${strays.firstOrNull { it.id == g.strayId }?.name ?: "Kucing"} · ${fmtDateTime(g.timeMillis)}",
                KkPoint.Kind.SIGHTING, g.id,
            )
        }
    val points = if (showSightings) sightPoints else spotPoints
    val centre = points.firstOrNull()?.let { it.lat to it.lon }

    Column {
        TopBar(if (showSightings) "Peta Sighting" else "Peta Spot Makan", onBack) {
            val addLabel = if (showSightings) "Tambah sighting" else "Tambah spot makan"
            TextButton(
                { if (showSightings) sighting = true else feed = true },
                Modifier.heightIn(min = 48.dp).semantics { contentDescription = addLabel },
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                Text(if (showSightings) "Sighting" else "Makan", fontSize = 12.sp)
            }
        }
        FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Spot Makan (${spotPoints.size})", !showSightings) { showSightings = false; selectedPoint = null }
            FilterPill("Sighting (${sightPoints.size})", showSightings) { showSightings = true; selectedPoint = null }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(16.dp))) {
            if (points.isEmpty()) {
                Box(Modifier.fillMaxSize().background(Peach), Alignment.Center) {
                    Text(
                        if (showSightings) "Belum ada sighting dengan koordinat.\nLog sighting dengan GPS untuk lihat di sini."
                        else "Belum ada spot dengan koordinat.\nTambah spot dan pilih lokasi atas peta.",
                        fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            } else {
                key(showSightings) {
                    KkMap(
                        modifier = Modifier.fillMaxSize(),
                        points = points,
                        center = centre,
                        zoom = 15.0,
                        onPointTap = { selectedPoint = it },
                    )
                }
            }
        }
        if (selectedPoint != null && selectedSpot == null && selectedSighting == null) {
            Empty("Rekod lokasi tak dijumpai.")
        }
        selectedSpot?.let { p ->
            val cats = catsAtSpot(catSpots, strays, p.id)
            val lastFed = lastFeedForSpot(feeds, p.id)
            Card2(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(
                            if (cats.isEmpty()) "Tiada kucing dikaitkan" else cats.joinToString(", ") { it.name },
                            fontSize = 12.sp,
                        )
                        Text(
                            lastFed?.let { "Terakhir bagi makan: ${fmtDateTime(it.timeMillis)}" } ?: "Belum ada rekod makan",
                            fontSize = 11.sp, color = if (lastFed != null) TextTeal else TextOrange,
                        )
                    }
                    IconButton({ selectedPoint = null }) { Icon(Icons.Default.Close, "Tutup") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    if (!p.archived) ActionChip("Log Makan", Icons.Filled.Restaurant, { feed = true }, container = ActionOrange, content = Color.White)
                    ActionChip("Sighting", Icons.Filled.Visibility, { sighting = true }, container = TealLight, content = TextTeal)
                    if (p.lat != null && p.lon != null) ActionChip("Navigasi", Icons.Filled.Navigation, { openInMaps(ctx, p.lat!!, p.lon!!, p.name) })
                    ActionChip("Butiran", Icons.Filled.ChevronRight, { vm.selectSpot(p.id); go("spot") })
                }
            }
        }
        selectedSighting?.let { g ->
            val cat = strays.firstOrNull { it.id == g.strayId }
            Card2(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(cat?.name ?: "Kucing", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(fmtDateTime(g.timeMillis), fontSize = 12.sp, color = TextMuted)
                        locationDescription(g.locationSource, g.accuracy)?.let { Text(it, fontSize = 12.sp, color = TextMuted) }
                        Text(listOfNotNull(g.appetite.takeIf { it.isNotBlank() }, g.behaviour.takeIf { it.isNotBlank() }).joinToString(" · "), fontSize = 11.sp, color = TextTeal)
                    }
                    IconButton({ selectedPoint = null }) { Icon(Icons.Default.Close, "Tutup") }
                }
                if (cat != null) TextButton({ vm.selectStray(cat.id); go("stray") }) { Text("Tengok profil", fontSize = 12.sp) }
            }
        }
    }
    if (feed) FeedDialog(vm, spots, strays, catSpots, presetSpot = selectedSpot?.takeUnless { it.archived }, onDismiss = { feed = false })
    if (sighting) SightingDialog(vm, strays, spots, presetSpot = selectedSpot, onDismiss = { sighting = false })
}
