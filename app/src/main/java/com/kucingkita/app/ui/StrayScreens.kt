package com.kucingkita.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp)).background(Peach).padding(4.dp),
    ) {
        listOf(Mode.OWNED to "\uD83C\uDFE1 Kucing Sendiri", Mode.STRAY to "\uD83D\uDC3E Kucing Jalanan").forEach { (m, label) ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                    .background(if (mode == m) Color.White else Color.Transparent)
                    .clickable { vm.setMode(m) }.padding(vertical = 9.dp),
                Alignment.Center,
            ) {
                Text(
                    label, fontSize = 13.sp, fontWeight = if (mode == m) FontWeight.Bold else FontWeight.Normal,
                    color = if (mode == m) Orange else Brown,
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
    val eatingToday by vm.catsEatingToday.collectAsStateWithLifecycle(0)
    val notSeenDays by vm.notSeenDays.collectAsStateWithLifecycle(14)
    var addStray by remember { mutableStateOf(false) }
    var feed by remember { mutableStateOf(false) }
    var sighting by remember { mutableStateOf(false) }
    var addSpot by remember { mutableStateOf(false) }

    val neutered = strays.count { it.tnrStatus == Tnr.DAH_NEUTER }
    val known = strays.count { it.tnrStatus != Tnr.TAK_PASTI }
    val lastSeen = sightings.groupBy { it.strayId }.mapValues { it.value.maxOf { s -> s.timeMillis } }
    val missing = strays.filter { s -> lastSeen[s.id]?.let { daysSince(it) }?.let { it > notSeenDays } ?: true }
    val activeSpots = spots.filter { !it.archived }
    val spotsNeedAttention = activeSpots.filter { fedTodayAt(feeds, it.id) == null }
    val followUps = strays.filter { it.tnrFollowUpMillis != null && it.tnrFollowUpMillis!! >= todayStart() }
    val todayFeeds = feeds.filter { it.timeMillis >= todayStart() }
    val unknownToday = todayFeeds.sumOf { it.unknownCats }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Pets, null, tint = Teal, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text("Kucing", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Orange)
            Text("Jalanan", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Teal)
            Spacer(Modifier.weight(1f))
            IconButton({ addStray = true }) { Icon(Icons.Default.Add, "Tambah kucing", tint = Teal) }
        }
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(TealLight, Peach))).padding(18.dp),
        ) {
            Column(Modifier.padding(end = 70.dp)) {
                Text("Kucing jalanan pun\nderita nak dijaga \uD83D\uDC3E", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 24.sp)
                Text("Rekod makan, sighting dan TNR — semua dalam satu tempat.", fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Icon(Icons.Filled.Pets, null, tint = Teal.copy(alpha = 0.3f), modifier = Modifier.size(74.dp).align(Alignment.CenterEnd))
        }

        Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { StatTile("${strays.size}", "Kucing dijaga", Teal) }
            Box(Modifier.weight(1f)) { StatTile("$eatingToday", "Makan hari ini", Orange) }
            Box(Modifier.weight(1f)) { StatTile("$neutered", "Dimandulkan", Teal) }
        }
        val todaySightings = sightings.count { it.timeMillis >= todayStart() }
        if (unknownToday > 0 || todaySightings > 0) Text(
            listOfNotNull(
                unknownToday.takeIf { it > 0 }?.let { "+ $it kucing tak dikenali hari ini" },
                todaySightings.takeIf { it > 0 }?.let { "👀 $it sighting hari ini" },
            ).joinToString(" · "),
            fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp), color = Teal,
        )

        SectionTitle("Aksi pantas")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuTile("Log Sighting", "👀", Modifier.weight(1f), TealLight, Teal) { sighting = true }
            MenuTile("Peta Spot Makan", "🗺", Modifier.weight(1f), Peach, Orange) { go("map") }
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuTile("Sejarah Sighting", "🕓", Modifier.weight(1f), Peach, Brown) { go("sightings") }
            MenuTile("Log Bagi Makan", "🍚", Modifier.weight(1f), TealLight, Teal) { feed = true }
        }
        Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ActionChip("Spot Makan", "📍", { go("spots") })
            ActionChip("TNR", "🩺", { go("tnr") })
            ActionChip("Kucing", "🐾", { go("straycats") }, TealLight, Teal)
        }

        SectionTitle("Kemajuan neuter", "TNR") { go("tnr") }
        Card2(Modifier.fillMaxWidth()) {
            Text("$neutered / $known dimandulkan", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            SimpleProgress(if (known == 0) 0f else neutered.toFloat() / known)
            Text(
                "${strays.count { it.tnrStatus == Tnr.TAK_PASTI }} status belum pasti · " +
                    "${strays.count { it.tnrStatus == Tnr.BELUM || it.tnrStatus == Tnr.DAH_PLAN }} belum neuter",
                fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp),
            )
            followUps.take(3).forEach { s ->
                Text("• Follow-up ${s.name}: ${fmtDate(s.tnrFollowUpMillis!!)}", fontSize = 11.sp, color = Orange)
            }
        }

        SectionTitle("Spot perlu perhatian (${spotsNeedAttention.size})", "Semua") { go("spots") }
        Card2(Modifier.fillMaxWidth()) {
            if (activeSpots.isEmpty()) Text("Belum ada spot. Tambah spot makan dulu 🍽️", fontSize = 13.sp)
            else if (spotsNeedAttention.isEmpty()) Text("Semua spot dah diberi makan hari ni ✅", fontSize = 13.sp)
            spotsNeedAttention.take(4).forEach { p ->
                val cats = catsAtSpot(catSpots, strays, p.id)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { vm.selectSpot(p.id); go("spot") },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Place, null, tint = Orange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            listOfNotNull(
                                p.area.takeIf { it.isNotBlank() },
                                "${cats.size} kucing",
                                lastFeedForSpot(feeds, p.id)?.let { "terakhir ${fmtDateTime(it.timeMillis)}" } ?: "tiada rekod",
                            ).joinToString(" · "),
                            fontSize = 11.sp,
                        )
                    }
                    Text("›", fontSize = 18.sp, color = Teal)
                }
            }
            TextButton({ addSpot = true }) { Icon(Icons.Default.Add, null); Text("Tambah spot") }
        }

        SectionTitle("Dah lama tak nampak", "Tetapan") { go("profile") }
        Card2(Modifier.fillMaxWidth()) {
            if (strays.isEmpty()) Text("Belum ada kucing jalanan direkod.", fontSize = 13.sp)
            else if (missing.isEmpty()) Text("Semua pernah nampak dalam $notSeenDays hari ✅", fontSize = 13.sp)
            missing.take(5).forEach { s ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { vm.selectStray(s.id); go("stray") },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StrayAvatar(s, 34); Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Terakhir: ${lastSeenText(lastSeen[s.id])}", fontSize = 11.sp)
                    }
                    StrayBadge("> $notSeenDays hari", Orange, Peach)
                }
            }
            Text("Tetapan tempoh boleh ubah di Profil.", fontSize = 10.sp, color = Teal)
        }

        SectionTitle("Kucing jalanan", "Semua") { go("straycats") }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            strays.take(8).forEach { s ->
                Column(
                    Modifier.width(92.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)
                        .clickable { vm.selectStray(s.id); go("stray") }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StrayAvatar(s, 52)
                    Text(s.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    Text(lastSeenText(lastSeen[s.id]), fontSize = 9.sp, color = Teal)
                }
            }
            Column(
                Modifier.width(92.dp).clip(RoundedCornerShape(16.dp)).background(Peach).clickable { addStray = true }.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Default.Add, null, tint = Orange)
                Text("Tambah", fontSize = 11.sp, color = Orange)
            }
        }

        Card2(Modifier.fillMaxWidth().padding(top = 16.dp), TealLight) {
            Text("🔒 Privasi", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(
                "Lokasi kucing kau tak dikongsi ke mana-mana. Semua rekod duduk dalam telefon ni, " +
                    "dan GPS hanya dibaca bila kau tekan butang.",
                fontSize = 11.sp,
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
private fun MenuTile(text: String, icon: String, modifier: Modifier, bg: Color, fg: Color, onClick: () -> Unit) {
    Column(
        modifier.height(76.dp).clip(RoundedCornerShape(16.dp)).background(bg).clickable(onClick = onClick).padding(10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(icon, fontSize = 20.sp)
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg, lineHeight = 14.sp)
    }
}

// ---------- Senarai kucing jalanan ----------

@Composable
fun StrayCatsScreen(vm: AppViewModel, go: (String) -> Unit) {
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    val lastSeen = sightings.groupBy { it.strayId }.mapValues { it.value.maxOf { s -> s.timeMillis } }
    val filtered = strays.filter { query.isBlank() || it.name.contains(query, true) || it.markings.contains(query, true) }
    Column {
        TopBar("Kucing Jalanan", null) { IconButton({ adding = true }) { Icon(Icons.Default.Add, "Tambah") } }
        OutlinedTextField(
            query, { query = it }, placeholder = { Text("Cari nama / ciri", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(14.dp),
        )
        if (filtered.isEmpty()) Empty("Belum ada kucing jalanan. Jom mula jaga satu 🐾")
        else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { s ->
                val (fg, bg) = tnrColors(s.tnrStatus)
                Card2(Modifier.fillMaxWidth(), onClick = { vm.selectStray(s.id); go("stray") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StrayAvatar(s, 54); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(s.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(" ${sexSymbol(s.sex)}", fontSize = 13.sp, color = Teal)
                            }
                            Text(
                                spotsOfCat(catSpots, spots, s.id).joinToString(", ") { it.name }.ifBlank { s.markings.ifBlank { "Tiada spot" } },
                                fontSize = 12.sp,
                            )
                            Spacer(Modifier.height(4.dp))
                            StrayBadge(Tnr.label(s.tnrStatus), fg, bg)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(lastSeenText(lastSeen[s.id]), fontSize = 10.sp, color = Teal)
                            Text("›", fontSize = 20.sp, color = Orange)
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
    val members by vm.members.collectAsStateWithLifecycle(emptyList())
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var sighting by remember { mutableStateOf<Sighting?>(null) }
    var addSighting by remember { mutableStateOf(false) }
    var feed by remember { mutableStateOf(false) }
    var noteKind by remember { mutableStateOf<String?>(null) }
    var addMember by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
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
        if (s == null) { Empty("Pilih kucing jalanan dulu dari senarai."); return@Column }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(20.dp)).background(TealLight), Alignment.Center) {
                val p = s.photoPath
                if (p != null) AsyncImage(File(p), s.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(s.name.take(1).uppercase(), fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Teal)
            }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                if (s.sex != 0) Text(" ${sexSymbol(s.sex)}", fontSize = 18.sp, color = Teal, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                StrayBadge("Kucing Jalanan", Teal, TealLight)
            }
            if (s.markings.isNotBlank()) Text(s.markings, fontSize = 13.sp, color = Brown)
            if (s.description.isNotBlank()) Text(s.description, fontSize = 12.sp)

            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoBubble("Anggaran umur", s.estimatedAge.ifBlank { "Tak pasti" }, Modifier.weight(1f))
                InfoBubble("Jantina", sexText(s.sex), Modifier.weight(1f))
                val (fg, bg) = tnrColors(s.tnrStatus)
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(bg).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Status TNR", fontSize = 9.sp)
                    Text(Tnr.label(s.tnrStatus), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg, textAlign = TextAlign.Center)
                }
            }

            val lastSeen = sightings.firstOrNull()?.timeMillis
            val lastSighting = sightings.firstOrNull()
            Row(
                Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TealLight)
                    .clickable { tab = 1 }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Place, null, tint = Teal, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kali terakhir dilihat: ${if (lastSeen != null) fmtDateTime(lastSeen) else "belum ada rekod"}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Brown)
                    Text(
                        lastSighting?.let {
                            it.place.ifBlank {
                                if (it.lat != null) coordsText(it.lat, it.lon) else "Tiada lokasi"
                            }
                        } ?: "Log sighting untuk rekod lokasi",
                        fontSize = 11.sp,
                    )
                }
                Text("›", fontSize = 20.sp, color = Teal)
            }

            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActionChip("Log Sighting", "👀", { addSighting = true }, Teal, Color.White)
                ActionChip("Log Makan", "🍚", { feed = true }, Orange, Color.White)
                ActionChip("Nota", "📝", { noteKind = "Nota kesihatan" })
                ActionChip("Lokasi", "📍", { tab = 1 })
            }

            Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Ringkasan", "Lokasi", "Aktiviti", "Nota").forEachIndexed { i, l ->
                    Text(
                        l, fontSize = 12.sp,
                        color = if (tab == i) Color.White else Brown,
                        fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clip(RoundedCornerShape(20.dp))
                            .background(if (tab == i) Teal else Color.White)
                            .clickable { tab = i }.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }

            when (tab) {
                0 -> {
                    SectionTitle("Spot makan")
                    Card2(Modifier.fillMaxWidth()) {
                        val spots = spotsOfCat(catSpots, allSpots, s.id)
                        if (spots.isEmpty()) Text("Belum dikaitkan dengan spot.", fontSize = 13.sp)
                        spots.forEach { p ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { vm.selectSpot(p.id); go("spot") }, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Place, null, tint = Orange, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(p.name, Modifier.weight(1f), fontSize = 14.sp)
                                Text("›", color = Teal)
                            }
                        }
                    }
                    SectionTitle("Status TNR", "Urus") { go("tnr") }
                    Card2(Modifier.fillMaxWidth()) {
                        InfoRow("Status", Tnr.label(s.tnrStatus))
                        s.tnrDateMillis?.let { InfoRow("Tarikh prosedur", fmtDate(it)) }
                        s.clinic.takeIf { it.isNotBlank() }?.let { InfoRow("Klinik", it) }
                        s.tnrCostRm?.let { InfoRow("Kos", "RM %.2f".format(it)) }
                        s.tnrFollowUpMillis?.let { InfoRow("Follow-up", fmtDate(it)) }
                        if (s.tnrNotes.isNotBlank()) InfoRow("Nota", s.tnrNotes)
                    }
                    SectionTitle("Kesihatan")
                    Card2(Modifier.fillMaxWidth()) {
                        if (health.isEmpty()) Text("Belum ada nota sihat.", fontSize = 13.sp)
                        else {
                            val h = health.first()
                            Text(fmtDate(h.timeMillis), fontSize = 11.sp, color = Teal)
                            Text(h.note, fontSize = 13.sp)
                        }
                        TextButton({ noteKind = "Nota kesihatan" }) { Icon(Icons.Default.Add, null); Text("Tambah nota") }
                    }
                    SectionTitle("Care team", "Urus") { addMember = true }
                    Card2(Modifier.fillMaxWidth()) {
                        if (members.isEmpty()) Text("Belum ada ahli. Tambah kawan yang tolong jaga.", fontSize = 13.sp)
                        members.forEach { m ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Peach), Alignment.Center) {
                                    Text(m.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = Orange)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) { Text(m.name, fontWeight = FontWeight.SemiBold); Text(m.role, fontSize = 12.sp) }
                                IconButton({ vm.removeMember(m) }) { Icon(Icons.Default.Close, "Buang", modifier = Modifier.size(16.dp)) }
                            }
                        }
                        TextButton({ addMember = true }) { Icon(Icons.Default.Add, null); Text("Tambah ahli") }
                    }
                    Card2(Modifier.fillMaxWidth().padding(top = 12.dp), TealLight) {
                        Text("🔒 Lokasi dia tak dikongsi ke mana-mana. Semua dalam phone kau je.", fontSize = 11.sp)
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
                    Text("Peta tunjuk titik sighting sahaja — tiada jejak pergerakan atau tracking berterusan.", fontSize = 10.sp, color = Teal)
                    if (pts.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                            val first = pts.first()
                            ActionChip("Buka peta", "🧭", { openInMaps(ctx, first.lat, first.lon, s.name) })
                            ActionChip("Salin koordinat", "📋", {
                                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("koordinat", coordsText(first.lat, first.lon)))
                            })
                        }
                    }
                    SectionTitle("Timeline sighting")
                    Card2(Modifier.fillMaxWidth()) {
                        if (sightings.isEmpty()) Text("Belum ada sighting.", fontSize = 13.sp)
                        sightings.take(12).forEach { g ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(fmtDateTime(g.timeMillis), fontSize = 11.sp, color = Teal)
                                    Text(
                                        listOfNotNull(
                                            g.place.takeIf { it.isNotBlank() },
                                            g.lat?.let { coordsText(it, g.lon) },
                                        ).joinToString(" · ").ifBlank { "Tiada lokasi" },
                                        fontSize = 13.sp,
                                    )
                                    val extra = listOfNotNull(g.appetite.takeIf { it.isNotBlank() }, g.behaviour.takeIf { it.isNotBlank() }, g.note.takeIf { it.isNotBlank() })
                                    if (extra.isNotEmpty()) Text(extra.joinToString(" · "), fontSize = 11.sp)
                                }
                                IconButton({ sighting = g }) { Icon(Icons.Default.Edit, "Betulkan", modifier = Modifier.size(16.dp)) }
                                IconButton({ vm.removeSighting(g) }) { Icon(Icons.Default.Close, "Padam", modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                }
                2 -> {
                    SectionTitle("Aktiviti makan")
                    val eaten = parts.count { it.eating }
                    Card2(Modifier.fillMaxWidth()) {
                        InfoRow("Kali direkod makan", "$eaten")
                        InfoRow("Terakhir makan", feeds.firstOrNull()?.let { fmtDateTime(it.timeMillis) } ?: "Belum ada rekod")
                        InfoRow("Jumlah log terlibat", "${feeds.size}")
                    }
                    SectionTitle("Sejarah makan")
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
                                    e.note.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                            ) { vm.removeFeed(e) }
                        }
                    }
                    SectionTitle("Sighting")
                    Card2(Modifier.fillMaxWidth()) {
                        InfoRow("Jumlah sighting", "${sightings.size}")
                        InfoRow("Terakhir nampak", lastSeenText(sightings.firstOrNull()?.timeMillis))
                        sightings.take(3).forEach { g -> RowItem(fmtDateTime(g.timeMillis), g.place.ifBlank { "Tiada lokasi" }, g.note) }
                    }
                }
                else -> {
                    SectionTitle("Nota kesihatan & vet", "Tambah") { noteKind = "Nota kesihatan" }
                    Card2(Modifier.fillMaxWidth()) {
                        if (health.isEmpty()) Text("Belum ada nota.", fontSize = 13.sp)
                        health.take(20).forEach { h ->
                            RowItem(fmtDateTime(h.timeMillis), h.note, "") { vm.removeHealth(h) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ActionChip("Nota sihat", "📝", { noteKind = "Nota kesihatan" })
                            ActionChip("Rekod vet", "🩺", { noteKind = "Rekod vet" }, TealLight, Teal)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (editing && s != null) AddStrayDialog(
        vm, s, allSpots.filter { !it.archived },
        spotsOfCat(catSpots, allSpots, s.id).map { it.id },
        { editing = false },
    ) { updated, ids -> vm.updateStray(updated, ids); editing = false }
    if (addSighting && s != null) SightingDialog(vm, listOf(s), allSpots, presetStray = s, onDismiss = { addSighting = false })
    if (sighting != null && s != null) {
        SightingDialog(vm, listOf(s), allSpots, initial = sighting, onDismiss = { sighting = null })
    }
    if (feed && s != null) FeedDialog(vm, allSpots, listOf(s), catSpots, presetStray = s, onDismiss = { feed = false })
    noteKind?.let { k -> NoteDialog(k, { noteKind = null }) { txt ->
        s?.let { vm.addHealth(HealthNote(strayId = it.id, timeMillis = System.currentTimeMillis(), note = txt)) }
    } }
    if (addMember && s != null) MemberDialog({ addMember = false }) { name, role ->
        vm.addMember(CareMember(strayId = s.id, name = name, role = role)); addMember = false
    }
    if (confirm && s != null) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Padam ${s.name}?") },
        text = { Text("Semua rekod dia (sighting, makan, nota) akan hilang. Tak boleh undo tau.") },
        confirmButton = { TextButton({ vm.removeStray(s); confirm = false; onBack() }) { Text("Padam") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Tak jadi") } },
    )
}

@Composable
private fun InfoBubble(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 9.sp)
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

// ---------- Sighting: senarai + peta ----------

@Composable
fun SightingsScreen(vm: AppViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    var catFilter by remember { mutableStateOf<Long?>(null) }
    var adding by remember { mutableStateOf(false) }
    val filtered = sightings.filter { catFilter == null || it.strayId == catFilter }
    Column {
        TopBar("Sejarah Sighting", onBack) { IconButton({ adding = true }) { Icon(Icons.Default.Add, "Log") } }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            FilterPill("Semua", catFilter == null) { catFilter = null }
            strays.forEach { s -> FilterPill(s.name, catFilter == s.id) { catFilter = s.id } }
        }
        if (filtered.isEmpty()) Empty("Belum ada sighting. Log bila kau nampak diorang 👀")
        else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                val pts = filtered.filter { it.lat != null && it.lon != null }
                    .map { KkPoint(it.lat!!, it.lon!!, strays.firstOrNull { s -> s.id == it.strayId }?.name ?: "Kucing", KkPoint.Kind.SIGHTING, it.id) }
                Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp))) {
                    KkMap(Modifier.fillMaxSize(), pts, pts.firstOrNull()?.let { it.lat to it.lon }, zoom = 14.0)
                }
                Text("Titik sahaja, bukan jejak pergerakan.", fontSize = 10.sp, color = Teal)
            }
            items(filtered, key = { it.id }) { g ->
                val cat = strays.firstOrNull { it.id == g.strayId }
                Card2(Modifier.fillMaxWidth(), onClick = { if (cat != null) { vm.selectStray(cat.id); go("stray") } }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (cat != null) StrayAvatar(cat, 40)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cat?.name ?: "Kucing", fontWeight = FontWeight.Bold)
                            Text(fmtDateTime(g.timeMillis), fontSize = 11.sp, color = Teal)
                            Text(
                                g.place.ifBlank { if (g.lat != null) coordsText(g.lat, g.lon) else "Tiada lokasi" },
                                fontSize = 12.sp,
                            )
                            val extra = listOfNotNull(g.appetite.takeIf { it.isNotBlank() }, g.behaviour.takeIf { it.isNotBlank() }, g.note.takeIf { it.isNotBlank() })
                            if (extra.isNotEmpty()) Text(extra.joinToString(" · "), fontSize = 11.sp)
                        }
                        IconButton({ vm.removeSighting(g) }) { Icon(Icons.Default.Close, "Padam", modifier = Modifier.size(16.dp)) }
                    }
                }
            }
        }
    }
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
    val feeds by vm.feedEvents.collectAsStateWithLifecycle(emptyList())
    val notSeenDays by vm.notSeenDays.collectAsStateWithLifecycle(14)
    val lastSeen = sightings.groupBy { it.strayId }.mapValues { it.value.maxOf { s -> s.timeMillis } }
    val lastHealth = health.groupBy { it.strayId }.mapValues { it.value.maxOf { h -> h.timeMillis } }

    Column {
        TopBar("Peringatan", null)
        LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val followUps = strays.filter { it.tnrFollowUpMillis != null && it.tnrFollowUpMillis!! >= todayStart() - 86_400_000L }
            val belum = strays.filter { it.tnrStatus == Tnr.BELUM || it.tnrStatus == Tnr.DAH_PLAN }
            val pemulihan = strays.filter { it.tnrStatus == Tnr.PEMULIHAN }
            val missing = strays.filter { s -> lastSeen[s.id]?.let { daysSince(it) > notSeenDays } ?: true }
            val spotsHungry = spots.filter { !it.archived && fedTodayAt(feeds, it.id) == null }
            val staleHealth = strays.filter { s -> lastHealth[s.id]?.let { daysSince(it) > 60 } ?: false }

            item { ReminderHead("Follow-up TNR", followUps.size) }
            item { ReminderList(followUps, vm, go) { s -> "Follow-up: ${s.tnrFollowUpMillis?.let { fmtDate(it) } ?: "-"}" } }
            item { ReminderHead("Dalam pemulihan", pemulihan.size) }
            item { ReminderList(pemulihan, vm, go) { s -> Tnr.label(s.tnrStatus) } }
            item { ReminderHead("Belum neuter / dah plan", belum.size) }
            item { ReminderList(belum, vm, go) { s -> Tnr.label(s.tnrStatus) } }
            item { ReminderHead("Spot belum diberi makan hari ni", spotsHungry.size) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (spotsHungry.isEmpty()) Text("Semua spot dah settle ✅", fontSize = 13.sp)
                    spotsHungry.forEach { p ->
                        Card2(Modifier.fillMaxWidth(), onClick = { vm.selectSpot(p.id); go("spot") }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Place, null, tint = Orange, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = FontWeight.Bold)
                                    Text("${catsAtSpot(catSpots, strays, p.id).size} kucing · ${p.area.ifBlank { "tiada area" }}", fontSize = 12.sp)
                                }
                                StrayBadge("Belum makan", Orange, Peach)
                            }
                        }
                    }
                }
            }
            item { ReminderHead("Dah $notSeenDays hari tak nampak", missing.size) }
            item { ReminderList(missing, vm, go) { s -> "Terakhir: ${lastSeenText(lastSeen[s.id])}" } }
            item { ReminderHead("Nota sihat dah lama", staleHealth.size) }
            item { ReminderList(staleHealth, vm, go) { s -> "Nota terakhir: ${lastSeenText(lastHealth[s.id])}" } }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ReminderHead(title: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (count > 0) StrayBadge("$count", Orange, Peach)
    }
}

@Composable
private fun ReminderList(list: List<StrayCat>, vm: AppViewModel, go: (String) -> Unit, sub: (StrayCat) -> String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (list.isEmpty()) Text("Semua clear ✅", fontSize = 12.sp)
        list.take(6).forEach { s ->
            Card2(Modifier.fillMaxWidth(), onClick = { vm.selectStray(s.id); go("stray") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StrayAvatar(s, 36); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(sub(s), fontSize = 11.sp)
                    }
                    Text("›", fontSize = 18.sp, color = Teal)
                }
            }
        }
        if (list.size > 6) Text("+${list.size - 6} lagi · tapisan penuh di tab Kucing", fontSize = 11.sp, color = Teal)
    }
}
