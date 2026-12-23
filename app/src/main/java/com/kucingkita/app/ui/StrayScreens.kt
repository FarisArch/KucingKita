package com.kucingkita.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import com.kucingkita.app.map.KkMap
import com.kucingkita.app.map.KkPoint
import com.kucingkita.app.map.openInMaps
import java.io.File

@Composable
fun HomeScreen(vm: AppViewModel, go: (String) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Pets, null, tint = ActionOrange, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(8.dp))
            Text("Kucing", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = ActionOrange)
            Text("Kita", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = ActionTeal, modifier = Modifier.weight(1f))
        }
        ModeSwitch(vm)
        when (vm.mode.collectAsStateWithLifecycle().value) {
            Mode.OWNED -> OwnedHome(vm, go)
            Mode.STRAY -> StrayHome(vm, go)
        }
    }
}

@Composable
private fun ModeSwitch(vm: AppViewModel) {
    val mode by vm.mode.collectAsStateWithLifecycle()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp)).background(Peach).padding(4.dp),
    ) {
        listOf(Mode.OWNED to "Kucing Sendiri", Mode.STRAY to "Kucing Jalanan").forEach { (m, label) ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .background(if (mode == m) ActionOrange else Color.Transparent)
                    .heightIn(min = 48.dp).clickable { vm.setMode(m) }.padding(8.dp),
                Alignment.Center,
            ) {
                Text(
                    label, fontSize = 13.sp, fontWeight = if (mode == m) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (mode == m) Color.White else Brown, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ---------- Beranda mod stray ----------

@Composable
private fun StrayHome(vm: AppViewModel, go: (String) -> Unit) {
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val feeds by vm.feedEvents.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    val dailyFeeding by vm.feedingToday.collectAsStateWithLifecycle()
    val day by vm.localDay.collectAsStateWithLifecycle(localDayAt(System.currentTimeMillis()))
    val notSeenDays by vm.notSeenDays.collectAsStateWithLifecycle(14)
    val waterStaleDays by vm.waterStaleDays.collectAsStateWithLifecycle(DEFAULT_WATER_STALE_DAYS)
    val spotLogs by vm.allSpotLogs.collectAsStateWithLifecycle(emptyList())
    val spotSchedules by vm.allSpotSchedules.collectAsStateWithLifecycle(emptyList())
    var addStray by rememberSaveable { mutableStateOf(false) }
    var feed by rememberSaveable { mutableStateOf(false) }
    var sighting by rememberSaveable { mutableStateOf(false) }
    var addSpot by rememberSaveable { mutableStateOf(false) }

    val neutered = strays.count { it.tnrStatus == Tnr.DAH_NEUTER }
    val known = strays.count { it.tnrStatus != Tnr.TAK_PASTI }
    val lastSeen = sightings.filter { it.timeMillis <= day.now }.groupBy { it.strayId }.mapValues { it.value.maxOf { s -> s.timeMillis } }
    val missing = strays.filter { s -> lastSeen[s.id]?.let { daysSince(it) >= notSeenDays } ?: true }
    val activeSpots = spots.filter { !it.archived }
    val spotsNeedAttention = spotsWithAttention(
        spots = activeSpots,
        day = day,
        dailyFeeding = dailyFeeding,
        logs = spotLogs,
        schedules = spotSchedules,
        waterStaleDays = waterStaleDays,
    )
    val followUps = tnrFollowUps(strays, day)
    val unknownToday = dailyFeeding.unknownCount

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(TealLight).border(1.dp, Hairline, RoundedCornerShape(20.dp)).padding(20.dp),
        ) {
            Column {
                Text("Kucing jalanan pun\nnak dijaga", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp)
                Text("Langkah kecil, kasih besar.", fontSize = 12.sp, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
            }
        }

        Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { StatTile("${strays.size}", "Kucing dijaga", ActionTeal) }
            Box(Modifier.weight(1f)) { StatTile("${dailyFeeding.eatingCount}", "Makan hari ini", ActionOrange) }
            Box(Modifier.weight(1f)) { StatTile("$neutered", "Dah neuter", TextTeal) }
        }
        val todaySightings = sightings.count { it.timeMillis in day }
        if (unknownToday > 0 || todaySightings > 0) Text(
            listOfNotNull(
                unknownToday.takeIf { it > 0 }?.let { "+ $it kucing tak dikenali hari ini" },
                todaySightings.takeIf { it > 0 }?.let { "$it nampak hari ini" },
            ).joinToString(" · "),
            fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp), color = TextTeal,
        )

        SectionTitle("Aksi pantas")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuTile("Log Bagi Makan", Icons.Filled.Restaurant, Modifier.weight(1f), ActionOrange, Color.White) { feed = true }
            MenuTile("Log Sighting", Icons.Filled.Visibility, Modifier.weight(1f), ActionTeal, Color.White) { sighting = true }
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuTile("Peta", Icons.Filled.Map, Modifier.weight(1f), Peach, Brown) { go("map") }
            MenuTile("Sejarah Sighting", Icons.Filled.History, Modifier.weight(1f), TealLight, Brown) { go("sightings") }
        }

        SectionTitle("Kemajuan pemandulan", "TNR") { go("tnr") }
        Card2(Modifier.fillMaxWidth()) {
            Text("$neutered / $known dah neuter", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            SimpleProgress(if (known == 0) 0f else neutered.toFloat() / known)
            Text(
                "${strays.count { it.tnrStatus == Tnr.TAK_PASTI }} status belum pasti · " +
                    "${strays.count { it.tnrStatus == Tnr.BELUM || it.tnrStatus == Tnr.DAH_PLAN }} belum neuter",
                fontSize = 11.sp, color = TextMuted, modifier = Modifier.padding(top = 4.dp),
            )
            followUps.take(3).forEach { s ->
                Text(
                    "${s.name}: ${tnrFollowUpText(s, day)}",
                    fontSize = 11.sp,
                    color = if (tnrFollowUpOverdue(s, day)) LateText else TextOrange,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        SectionTitle("Spot perlu perhatian (${spotsNeedAttention.size})", "Semua") { go("spots") }
        Card2(Modifier.fillMaxWidth()) {
            if (activeSpots.isEmpty()) Text("Belum ada spot. Tambah spot makan dulu.", fontSize = 13.sp, color = TextMuted)
            else if (spotsNeedAttention.isEmpty()) Text("Semua spot OK hari ni.", fontSize = 13.sp, color = TextMuted)
            spotsNeedAttention.take(4).forEach { (p, reasons) ->
                val cats = catsAtSpot(catSpots, strays, p.id)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.selectSpot(p.id); go("spot") },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Place, null, tint = TextOrange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        reasons.forEach { reason ->
                            Text(
                                "• $reason",
                                fontSize = 12.sp, lineHeight = 16.sp, color = TextOrange,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Text(
                            listOfNotNull(
                                p.area.takeIf { it.isNotBlank() },
                                "${cats.size} kucing",
                                lastFeedForSpot(feeds, p.id)?.let { "terakhir ${fmtDateTime(it.timeMillis)}" } ?: "tiada rekod",
                            ).joinToString(" · "),
                            fontSize = 11.sp, color = TextMuted,
                        )
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = TextMuted)
                }
            }
            TextButton({ addSpot = true }) { Icon(Icons.Default.Add, null); Text("Tambah spot") }
        }

        SectionTitle("Dah lama tak nampak", "Tetapan") { go("profile") }
        Card2(Modifier.fillMaxWidth()) {
            if (strays.isEmpty()) Text("Belum ada kucing jalanan direkod.", fontSize = 13.sp, color = TextMuted)
            else if (missing.isEmpty()) Text("Semua pernah nampak dalam $notSeenDays hari.", fontSize = 13.sp, color = TextMuted)
            missing.take(5).forEach { s ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.selectStray(s.id); go("stray") },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StrayAvatar(s, 34); Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Terakhir: ${lastSeenText(lastSeen[s.id])}", fontSize = 11.sp, color = TextMuted)
                    }
                    StrayBadge("$notSeenDays+ hari", TextOrange, Peach)
                }
            }
            Text("Tetapan tempoh boleh ubah di Profil.", fontSize = 11.sp, color = TextMuted)
        }

        SectionTitle("Kucing terkini", "Lihat semua") { go("straycats") }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            strays.sortedByDescending { lastSeen[it.id] ?: Long.MIN_VALUE }.take(8).forEach { s ->
                Column(
                    Modifier.width(92.dp).clip(RoundedCornerShape(16.dp)).background(CardCream)
                        .border(1.dp, Hairline, RoundedCornerShape(16.dp))
                        .clickable { vm.selectStray(s.id); go("stray") }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StrayAvatar(s, 52)
                    Text(s.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    Text(lastSeenText(lastSeen[s.id]), fontSize = 11.sp, color = TextTeal)
                }
            }
            Column(
                Modifier.width(92.dp).clip(RoundedCornerShape(16.dp)).background(Peach).clickable { addStray = true }.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Default.Add, null, tint = ActionOrange)
                Text("Tambah", fontSize = 12.sp, color = Brown)
            }
        }

        Card2(Modifier.fillMaxWidth().padding(top = 16.dp), TealLight) {
            Text("Privasi", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(
                "App ni tak hantar data ke server. Kalau backup Android hidup, Android boleh salin data app (rekod, lokasi, gambar) ke Google Drive kau sendiri. " +
                    "GPS hanya dibaca bila kau tekan butang.",
                fontSize = 11.sp, color = TextMuted,
            )
        }
        Spacer(Modifier.height(20.dp))
    }

    if (addStray) AddStrayDialog(vm, null, spots, emptyList(), { addStray = false }) { s, ids ->
        vm.addStray(s, ids); addStray = false
    }
    if (feed) FeedDialog(vm, spots, strays, catSpots, onDismiss = { feed = false })
    if (sighting) SightingDialog(vm, strays, spots, onDismiss = { sighting = false })
    if (addSpot) SpotEditDialog(vm, null, { addSpot = false }) { vm.addSpot(it); addSpot = false }
}

@Composable
private fun MenuTile(text: String, icon: ImageVector, modifier: Modifier, bg: Color, fg: Color, onClick: () -> Unit) {
    Column(
        modifier.heightIn(min = 72.dp).clip(RoundedCornerShape(16.dp)).background(bg).clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg, lineHeight = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

// ---------- Senarai kucing jalanan ----------

@Composable
fun StrayCatsScreen(vm: AppViewModel, go: (String) -> Unit) {
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    val lastSeen = sightings.groupBy { it.strayId }.mapValues { it.value.maxOf { s -> s.timeMillis } }
    val filtered = strays.filter { query.isBlank() || it.name.contains(query, true) || it.markings.contains(query, true) }
    Column {
        TopBar("Kucing Jalanan", null) { IconButton({ adding = true }) { Icon(Icons.Default.Add, "Tambah") } }
        OutlinedTextField(
            query, { query = it }, placeholder = { Text("Cari nama / ciri", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
        )
        if (filtered.isEmpty()) Empty("Belum ada kucing jalanan. Jom mula jaga satu.")
        else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(filtered, key = { it.id }) { s ->
                val (fg, bg) = tnrColors(s.tnrStatus)
                Card2(Modifier.fillMaxWidth(), onClick = { vm.selectStray(s.id); go("stray") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StrayAvatar(s, 56); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(s.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Text(" ${sexSymbol(s.sex)}", fontSize = 12.sp, color = TextMuted)
                            }
                            Text(
                                spotsOfCat(catSpots, spots, s.id).joinToString(", ") { it.name }.ifBlank { s.markings.ifBlank { "Tiada spot" } },
                                fontSize = 12.sp, color = TextMuted,
                            )
                            Spacer(Modifier.height(4.dp))
                            StrayBadge(Tnr.label(s.tnrStatus), fg, bg)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(lastSeenText(lastSeen[s.id]), fontSize = 11.sp, color = TextTeal)
                            Icon(Icons.Default.ChevronRight, null, tint = TextMuted)
                        }
                    }
                }
            }
        }
    }
    if (adding) AddStrayDialog(vm, null, spots.filter { !it.archived }, emptyList(), { adding = false }) { s, ids ->
        vm.addStray(s, ids); adding = false
    }
}

// ---------- Profil kucing jalanan ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StrayDetailScreen(vm: AppViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val stray by vm.stray.collectAsStateWithLifecycle()
    val allSpots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.selSightings.collectAsStateWithLifecycle(emptyList())
    val feeds by vm.selCatFeeds.collectAsStateWithLifecycle(emptyList())
    val parts by vm.selCatParticipants.collectAsStateWithLifecycle(emptyList())
    val health by vm.selHealth.collectAsStateWithLifecycle(emptyList())
    val vets by vm.selStrayVets.collectAsStateWithLifecycle(emptyList())
    val members by vm.members.collectAsStateWithLifecycle(emptyList())
    val spotSchedules by vm.allSpotSchedules.collectAsStateWithLifecycle(emptyList())
    var tab by rememberSaveable { mutableStateOf(0) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var sightingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val sighting = sightings.firstOrNull { it.id == sightingId }
    var addSighting by rememberSaveable { mutableStateOf(false) }
    var feed by rememberSaveable { mutableStateOf(false) }
    var noting by rememberSaveable { mutableStateOf(false) }
    var addingVet by rememberSaveable { mutableStateOf(false) }
    var addMember by rememberSaveable { mutableStateOf(false) }
    var menu by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val guard = rememberDeleteGuard()
    val s = stray

    Column {
        TopBar(s?.name ?: "Kucing Jalanan", onBack) {
            IconButton({ editing = true }) { Icon(Icons.Default.Edit, "Edit") }
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Lagi") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Tambah ahli care team") }, { addMember = true; menu = false })
                DropdownMenuItem({ Text("Padam profil") }, { confirm = true; menu = false })
            }
        }
        if (s == null) { Empty("Rekod kucing jalanan tak dijumpai."); return@Column }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(192.dp).clip(RoundedCornerShape(16.dp)).background(TealLight), Alignment.Center) {
                val p = s.photoPath
                if (p != null) AsyncImage(File(p), s.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(s.name.take(1).uppercase(), fontSize = 64.sp, fontWeight = FontWeight.SemiBold, color = TextTeal)
            }
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                if (s.sex != 0) Text(" ${sexSymbol(s.sex)}", fontSize = 16.sp, color = TextMuted, fontWeight = FontWeight.Normal)
                Spacer(Modifier.width(8.dp))
                StrayBadge("Kucing Jalanan", TextTeal, TealLight)
            }
            if (s.markings.isNotBlank()) Text(s.markings, fontSize = 13.sp, color = Brown)
            if (s.description.isNotBlank()) Text(s.description, fontSize = 12.sp, color = TextMuted)

            Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoBubble("Anggaran umur", s.estimatedAge.ifBlank { "Tak pasti" }, Modifier.weight(1f))
                InfoBubble("Jantina", sexText(s.sex), Modifier.weight(1f))
                val (fg, bg) = tnrColors(s.tnrStatus)
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Status TNR", fontSize = 11.sp, color = TextMuted)
                    Text(Tnr.label(s.tnrStatus), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg, textAlign = TextAlign.Center)
                }
            }

            val lastSeen = sightings.firstOrNull()?.timeMillis
            val lastSighting = sightings.firstOrNull()
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TealLight)
                    .clickable { tab = 1 }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Place, null, tint = TextTeal, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kali terakhir dilihat: ${if (lastSeen != null) fmtDateTime(lastSeen) else "belum ada rekod"}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Brown)
                    Text(
                        lastSighting?.let {
                            it.place.ifBlank {
                                if (it.lat != null) coordsText(it.lat, it.lon) else "Tiada lokasi"
                            }
                        } ?: "Log sighting untuk rekod lokasi",
                        fontSize = 11.sp, color = TextMuted,
                    )
                }
                Icon(Icons.Default.ChevronRight, null, tint = TextMuted)
            }

            FlowRow(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip("Log Sighting", Icons.Filled.Visibility, { addSighting = true }, ActionTeal, Color.White)
                ActionChip("Log Makan", Icons.Filled.Restaurant, { feed = true }, ActionOrange, Color.White)
                ActionChip("Nota", Icons.Filled.EditNote, { noting = true })
            }

            Row(Modifier.padding(top = 12.dp).fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Ringkasan", "Lokasi", "Aktiviti", "Nota").forEachIndexed { i, l ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (tab == i) ActionTeal else CardCream)
                            .border(1.dp, if (tab == i) ActionTeal else Hairline, RoundedCornerShape(10.dp))
                            .selectable(selected = tab == i, role = Role.Tab) { tab = i },
                        Alignment.Center,
                    ) {
                        Text(
                            l, fontSize = 12.sp, lineHeight = 16.sp,
                            color = if (tab == i) Color.White else Brown,
                            fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            when (tab) {
                0 -> {
                    SectionTitle("Spot makan")
                    Card2(Modifier.fillMaxWidth()) {
                        val spots = spotsOfCat(catSpots, allSpots, s.id)
                        if (spots.isEmpty()) Text("Belum dikaitkan dengan spot.", fontSize = 13.sp)
                        spots.forEach { p ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { vm.selectSpot(p.id); go("spot") }, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Place, null, tint = TextOrange, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(p.name, Modifier.weight(1f), fontSize = 14.sp)
                                Icon(Icons.Default.ChevronRight, null, tint = TextMuted)
                            }
                        }
                    }
                    SectionTitle("Status TNR", "Urus") { go("tnr") }
                    Card2(Modifier.fillMaxWidth()) {
                        InfoRow("Status", Tnr.label(s.tnrStatus))
                        s.tnrDateMillis?.let { InfoRow("Tarikh prosedur", fmtDate(it)) }
                        s.clinic.takeIf { it.isNotBlank() }?.let { InfoRow("Klinik", it) }
                        s.tnrCostRm?.let { InfoRow("Kos", "RM %.2f".format(it)) }
                        s.tnrFollowUpMillis?.let { InfoRow("Susulan", fmtDate(it)) }
                        if (s.tnrNotes.isNotBlank()) InfoRow("Nota", s.tnrNotes)
                    }
                    SectionTitle("Kesihatan")
                    Card2(Modifier.fillMaxWidth()) {
                        if (health.isEmpty()) Text("Belum ada nota kesihatan.", fontSize = 13.sp, color = TextMuted)
                        else {
                            val h = health.first()
                            Text(fmtDate(h.timeMillis), fontSize = 11.sp, color = TextTeal)
                            Text(h.note, fontSize = 13.sp)
                        }
                        TextButton({ noting = true }) { Icon(Icons.Default.Add, null); Text("Tambah nota") }
                    }
                    SectionTitle("Pasukan penjaga", "Urus") { addMember = true }
                    Card2(Modifier.fillMaxWidth()) {
                        if (members.isEmpty()) Text("Belum ada ahli. Tambah kawan yang tolong jaga.", fontSize = 13.sp, color = TextMuted)
                        members.forEach { m ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Peach), Alignment.Center) {
                                    Text(m.name.take(1).uppercase(), fontWeight = FontWeight.SemiBold, color = TextOrange)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) { Text(m.name, fontWeight = FontWeight.SemiBold); Text(m.role, fontSize = 12.sp, color = TextMuted) }
                                IconButton({
                                    guard.ask(DeletePrompt(
                                        title = "Buang ahli?",
                                        message = "${m.name} akan dibuang dari pasukan penjaga.",
                                        label = "Ahli",
                                        onDelete = { vm.removeMember(m) },
                                        undo = { vm.addMember(m) },
                                    ))
                                }) { Icon(Icons.Default.Close, "Buang", modifier = Modifier.size(16.dp)) }
                            }
                        }
                        TextButton({ addMember = true }) { Icon(Icons.Default.Add, null); Text("Tambah ahli") }
                    }
                    Card2(Modifier.fillMaxWidth().padding(top = 12.dp), TealLight) {
                        Text("App ni tak hantar lokasi ke server. Kalau backup Android hidup, Android boleh salin data app (termasuk lokasi) ke Google Drive kau sendiri.", fontSize = 11.sp, color = TextMuted)
                    }
                }
                1 -> {
                    SectionTitle("Lokasi & sejarah sighting")
                    val pts = sightings.filter { it.lat != null && it.lon != null }
                        .map { KkPoint(it.lat!!, it.lon!!, fmtDateTime(it.timeMillis), KkPoint.Kind.SIGHTING, it.id) }
                    Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp))) {
                        KkMap(
                            modifier = Modifier.fillMaxSize(),
                            points = pts,
                            center = pts.firstOrNull()?.let { it.lat to it.lon },
                            zoom = 16.0,
                        )
                    }
                        if (pts.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            val first = pts.first()
                            ActionChip("Buka peta", Icons.Filled.Navigation, { openInMaps(ctx, first.lat, first.lon, s.name) })
                            ActionChip("Salin koordinat", Icons.Filled.ContentCopy, {
                                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("koordinat", coordsText(first.lat, first.lon)))
                            })
                        }
                    }
                    SectionTitle("Sejarah sighting")
                    Card2(Modifier.fillMaxWidth()) {
                        if (sightings.isEmpty()) Text("Belum ada sighting.", fontSize = 13.sp)
                        sightings.take(12).forEach { g ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(fmtDateTime(g.timeMillis), fontSize = 11.sp, color = TextTeal)
                                    Text(
                                        listOfNotNull(
                                            g.place.takeIf { it.isNotBlank() },
                                            g.lat?.let { coordsText(it, g.lon) },
                                        ).joinToString(" · ").ifBlank { "Tiada lokasi" },
                                        fontSize = 13.sp,
                                    )
                                    locationDescription(g.locationSource, g.accuracy)?.let { Text(it, fontSize = 12.sp, color = TextMuted) }
                            val extra = listOfNotNull(g.appetite.takeIf { it.isNotBlank() }, g.behaviour.takeIf { it.isNotBlank() }, g.note.takeIf { it.isNotBlank() })
                                    if (extra.isNotEmpty()) Text(extra.joinToString(" · "), fontSize = 11.sp, color = TextMuted)
                                }
                                IconButton({ sightingId = g.id }) { Icon(Icons.Default.Edit, "Betulkan", modifier = Modifier.size(16.dp)) }
                                IconButton({
                                    guard.ask(DeletePrompt(
                                        title = "Padam sighting?",
                                        message = "Sighting ini akan dibuang dari sejarah.",
                                        label = "Sighting",
                                        onDelete = { vm.removeSighting(g) },
                                        undo = { vm.addSighting(g) },
                                    ))
                                }) { Icon(Icons.Default.Close, "Padam", modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                }
                2 -> {
                    SectionTitle("Aktiviti makan")
                    val eaten = parts.count { it.eating }
                    Card2(Modifier.fillMaxWidth()) {
                        InfoRow("Kali direkod makan", "$eaten")
                        val eatenIds = parts.filter { it.eating }.map { it.feedId }.toSet()
                        InfoRow("Terakhir makan", feeds.firstOrNull { it.id in eatenIds }?.let { fmtDateTime(it.timeMillis) } ?: "Belum ada rekod")
                        InfoRow("Jumlah log", "${feeds.size}")
                    }
                    SectionTitle("Sejarah makan", "Lihat semua") { go("history/strayfeed") }
                    Card2(Modifier.fillMaxWidth()) {
                        if (feeds.isEmpty()) Text("Belum ada rekod makan.", fontSize = 13.sp)
                        feeds.take(12).forEach { e ->
                            val st = parts.firstOrNull { it.feedId == e.id }
                            RowItem(
                                fmtDateTime(e.timeMillis),
                                "${e.foodType} ${e.quantity} ${e.unit}".trim(),
                                listOfNotNull(
                                    if (st?.eating == false) "hadir je, tak makan" else "makan",
                                    allSpots.firstOrNull { it.id == e.spotId }?.name,
                                    scheduleSourceText(e.timeMillis, spotSchedules.map { it.hour to it.minute }),
                                    e.note.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                            ) {
                                guard.ask(DeletePrompt(
                                    title = "Padam log makan?",
                                    message = "Log ini dan senarai kehadirannya akan hilang.",
                                    label = "Log makan",
                                    onDelete = { vm.removeFeed(e) },
                                ))
                            }
                        }
                    }
                    SectionTitle("Sighting", "Lihat semua") { go("history/straysightings") }
                    Card2(Modifier.fillMaxWidth()) {
                        InfoRow("Jumlah sighting", "${sightings.size}")
                        InfoRow("Terakhir nampak", lastSeenText(sightings.firstOrNull()?.timeMillis))
                        sightings.take(3).forEach { g -> RowItem(fmtDateTime(g.timeMillis), g.place.ifBlank { "Tiada lokasi" }, g.note) }
                    }
                }
                else -> {
                    SectionTitle("Nota kesihatan", "Lihat semua") { go("history/strayhealth") }
                    Card2(Modifier.fillMaxWidth()) {
                        if (health.isEmpty()) Text("Belum ada nota kesihatan.", fontSize = 13.sp, color = TextMuted)
                        health.take(20).forEach { h ->
                            RowItem(fmtDateTime(h.timeMillis), h.note, "") {
                                guard.ask(DeletePrompt(
                                    title = "Padam nota?",
                                    message = "Nota kesihatan ini akan dibuang.",
                                    label = "Nota",
                                    onDelete = { vm.removeHealth(h) },
                                    undo = { vm.addHealth(h) },
                                ))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionChip("Nota kesihatan", Icons.Filled.EditNote, { noting = true })
                        }
                    }
                    SectionTitle("Rekod vet")
                    Card2(Modifier.fillMaxWidth()) {
                        if (vets.isEmpty()) Text("Belum ada rekod vet.", fontSize = 13.sp, color = TextMuted)
                        vets.take(20).forEach { v ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(fmtDate(v.dateMillis), fontSize = 11.sp, color = TextTeal)
                                    Text(v.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    if (v.notes.isNotBlank()) Text(v.notes, fontSize = 12.sp, color = TextMuted)
                                    if (v.done) Text("Dah siap", fontSize = 11.sp, color = TextTeal)
                                }
                                IconButton({ vm.setStrayVetDone(v, !v.done) }) {
                                    Icon(
                                        if (v.done) Icons.AutoMirrored.Filled.Undo else Icons.Default.CheckCircle,
                                        if (v.done) "Buka balik" else "Tandakan siap",
                                        tint = ActionTeal,
                                    )
                                }
                                IconButton({
                                    guard.ask(DeletePrompt(
                                        title = "Padam rekod vet?",
                                        message = "${v.title} akan dibuang dari senarai.",
                                        label = "Rekod vet",
                                        onDelete = { vm.removeStrayVet(v) },
                                        undo = { vm.addStrayVet(v) },
                                    ))
                                }) { Icon(Icons.Default.Close, "Padam", modifier = Modifier.size(16.dp)) }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionChip("Rekod vet", Icons.Filled.MedicalServices, { addingVet = true }, TealLight, TextTeal)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    DeleteGuard(guard)
    if (editing && s != null) AddStrayDialog(
        vm, s, allSpots.filter { !it.archived },
        spotsOfCat(catSpots, allSpots, s.id).map { it.id },
        { editing = false },
    ) { updated, ids -> vm.updateStray(updated, ids); editing = false }
    if (addSighting && s != null) SightingDialog(vm, listOf(s), allSpots, presetStray = s, onDismiss = { addSighting = false })
    if (sighting != null && s != null) {
        SightingDialog(vm, listOf(s), allSpots, initial = sighting, onDismiss = { sightingId = null })
    }
    if (feed && s != null) FeedDialog(vm, allSpots, listOf(s), catSpots, presetStray = s, onDismiss = { feed = false })
    if (noting) NoteDialog({ noting = false }) { txt ->
        s?.let { vm.addHealth(HealthNote(strayId = it.id, timeMillis = System.currentTimeMillis(), note = txt)) }
        noting = false
    }
    if (addingVet && s != null) StrayVetDialog({ addingVet = false }) { title, dateMillis, notes ->
        vm.addStrayVet(StrayVetRecord(strayId = s.id, title = title, dateMillis = dateMillis, notes = notes))
        addingVet = false
    }
    if (addMember && s != null) MemberDialog({ addMember = false }) { name, role ->
        vm.addMember(CareMember(strayId = s.id, name = name, role = role)); addMember = false
    }
    if (confirm && s != null) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Padam ${s.name}?") },
        text = { Text("Semua rekod dia (sighting, makan, nota, rekod vet) akan hilang. Tak boleh undo tau.") },
        confirmButton = { TextButton({ vm.removeStray(s); confirm = false; onBack() }) { Text("Padam") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Tak jadi") } },
    )
}

@Composable
private fun InfoBubble(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(CardCream).border(1.dp, Hairline, RoundedCornerShape(12.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 11.sp, color = TextMuted, textAlign = TextAlign.Center)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 15.sp)
    }
}

// ---------- Sighting: senarai + peta ----------

@Composable
fun SightingsScreen(vm: AppViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    var catFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val guard = rememberDeleteGuard()
    val filtered = sightings.filter { catFilter == null || it.strayId == catFilter }
    Column {
        TopBar("Sejarah Sighting", onBack) { IconButton({ adding = true }) { Icon(Icons.Default.Add, "Log") } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            FilterPill("Semua", catFilter == null) { catFilter = null }
            strays.forEach { s -> FilterPill(s.name, catFilter == s.id) { catFilter = s.id } }
        }
        if (filtered.isEmpty()) Empty("Belum ada sighting. Log bila kau nampak diorang.")
        else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                val pts = filtered.filter { it.lat != null && it.lon != null }
                    .map { KkPoint(it.lat!!, it.lon!!, strays.firstOrNull { s -> s.id == it.strayId }?.name ?: "Kucing", KkPoint.Kind.SIGHTING, it.id) }
                Box(Modifier.fillMaxWidth().height(192.dp).clip(RoundedCornerShape(16.dp))) {
                    KkMap(Modifier.fillMaxSize(), pts, pts.firstOrNull()?.let { it.lat to it.lon }, zoom = 14.0)
                }
            }
            items(filtered, key = { it.id }) { g ->
                val cat = strays.firstOrNull { it.id == g.strayId }
                Card2(Modifier.fillMaxWidth(), onClick = { if (cat != null) { vm.selectStray(cat.id); go("stray") } }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (cat != null) StrayAvatar(cat, 40)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cat?.name ?: "Kucing", fontWeight = FontWeight.SemiBold)
                            Text(fmtDateTime(g.timeMillis), fontSize = 11.sp, color = TextTeal)
                            Text(
                                g.place.ifBlank { if (g.lat != null) coordsText(g.lat, g.lon) else "Tiada lokasi" },
                                fontSize = 12.sp,
                            )
                            locationDescription(g.locationSource, g.accuracy)?.let { Text(it, fontSize = 12.sp, color = TextMuted) }
                            val extra = listOfNotNull(g.appetite.takeIf { it.isNotBlank() }, g.behaviour.takeIf { it.isNotBlank() }, g.note.takeIf { it.isNotBlank() })
                            if (extra.isNotEmpty()) Text(extra.joinToString(" · "), fontSize = 11.sp, color = TextMuted)
                        }
                        IconButton({
                            guard.ask(DeletePrompt(
                                title = "Padam sighting?",
                                message = "Sighting ini akan dibuang dari sejarah.",
                                label = "Sighting",
                                onDelete = { vm.removeSighting(g) },
                                undo = { vm.addSighting(g) },
                            ))
                        }) { Icon(Icons.Default.Close, "Padam", modifier = Modifier.size(16.dp)) }
                    }
                }
            }
        }
    }
    DeleteGuard(guard)
    if (adding) SightingDialog(vm, strays, spots, onDismiss = { adding = false })
}

// ---------- Peringatan mod stray ----------

@Composable
fun StrayRemindersScreen(vm: AppViewModel, go: (String) -> Unit) {
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val health by vm.allHealth.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    val dailyFeeding by vm.feedingToday.collectAsStateWithLifecycle()
    val day by vm.localDay.collectAsStateWithLifecycle(localDayAt(System.currentTimeMillis()))
    val notSeenDays by vm.notSeenDays.collectAsStateWithLifecycle(14)
    val anySchedule by vm.anySchedule.collectAsStateWithLifecycle()
    val lastSeen = sightings.filter { it.timeMillis <= day.now }.groupBy { it.strayId }.mapValues { it.value.maxOf { s -> s.timeMillis } }
    val lastHealth = health.groupBy { it.strayId }.mapValues { it.value.maxOf { h -> h.timeMillis } }

    Column {
        TopBar("Peringatan", null)
        NotificationsOffBanner(anySchedule, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val followUps = tnrFollowUps(strays, day)
            val belum = strays.filter { it.tnrStatus == Tnr.BELUM || it.tnrStatus == Tnr.DAH_PLAN }
            val pemulihan = strays.filter { it.tnrStatus == Tnr.PEMULIHAN }
            val missing = strays.filter { s -> lastSeen[s.id]?.let { daysSince(it) >= notSeenDays } ?: true }
            val spotsHungry = spots.filter { !it.archived && it.id !in dailyFeeding.bySpot }
            val staleHealth = strays.filter { s -> lastHealth[s.id]?.let { daysSince(it) > 60 } ?: false }

            item { ReminderHead("Susulan TNR", followUps.size) }
            item { ReminderList(followUps, vm, go) { s -> tnrFollowUpText(s, day) } }
            item { ReminderHead("Dalam pemulihan", pemulihan.size) }
            item { ReminderList(pemulihan, vm, go) { s -> Tnr.label(s.tnrStatus) } }
            item { ReminderHead("Belum neuter / dah plan", belum.size) }
            item { ReminderList(belum, vm, go) { s -> Tnr.label(s.tnrStatus) } }
            item { ReminderHead("Spot belum diberi makan hari ni", spotsHungry.size) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (spotsHungry.isEmpty()) Text("Semua spot dah settle.", fontSize = 13.sp, color = TextMuted)
                    spotsHungry.forEach { p ->
                        Card2(Modifier.fillMaxWidth(), onClick = { vm.selectSpot(p.id); go("spot") }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Place, null, tint = TextOrange, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = FontWeight.SemiBold)
                                    Text("${catsAtSpot(catSpots, strays, p.id).size} kucing · ${p.area.ifBlank { "tiada area" }}", fontSize = 12.sp, color = TextMuted)
                                }
                                StrayBadge("Belum makan", TextOrange, Peach)
                            }
                        }
                    }
                }
            }
            item { ReminderHead("Dah $notSeenDays hari tak nampak", missing.size) }
            item { ReminderList(missing, vm, go) { s -> "Terakhir: ${lastSeenText(lastSeen[s.id])}" } }
            item { ReminderHead("Nota kesihatan dah lama", staleHealth.size) }
            item { ReminderList(staleHealth, vm, go) { s -> "Nota terakhir: ${lastSeenText(lastHealth[s.id])}" } }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ReminderHead(title: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (count > 0) StrayBadge("$count", TextOrange, Peach)
    }
}

@Composable
private fun ReminderList(list: List<StrayCat>, vm: AppViewModel, go: (String) -> Unit, sub: (StrayCat) -> String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (list.isEmpty()) Text("Semua clear.", fontSize = 12.sp, color = TextMuted)
        list.take(6).forEach { s ->
            Card2(Modifier.fillMaxWidth(), onClick = { vm.selectStray(s.id); go("stray") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StrayAvatar(s, 36); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(sub(s), fontSize = 11.sp, color = TextMuted)
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = TextMuted)
                }
            }
        }
        if (list.size > 6) Text("+${list.size - 6} lagi tak dipaparkan", fontSize = 11.sp, color = TextMuted)
    }
}
