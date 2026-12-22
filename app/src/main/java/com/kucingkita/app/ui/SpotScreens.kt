package com.kucingkita.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import com.kucingkita.app.map.openInMaps
import kotlinx.coroutines.launch
import java.io.File

// ---------- Senarai spot ----------

@Composable
fun SpotListScreen(vm: AppViewModel, go: (String) -> Unit) {
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val dailyFeeding by vm.feedingToday.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(0) } // 0 semua, 1 aktif, 2 tidak aktif
    var editing by remember { mutableStateOf<Spot?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }

    val filtered = spots.filter { p ->
        (filter == 0 || (filter == 1 && !p.archived) || (filter == 2 && p.archived)) &&
            (query.isBlank() || p.name.contains(query, true) || p.area.contains(query, true))
    }

    Column {
        TopBar("Spot Makan", null)
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ adding = true }, Modifier.weight(1f)) { Icon(Icons.Default.Add, null); Text(" Spot baru") }
            OutlinedButton({ go("map") }) { Text("Peta") }
        }
        OutlinedTextField(
            query, { query = it }, placeholder = { Text("Cari spot", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp),
            shape = RoundedCornerShape(12.dp),
        )
        Row(Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("Semua (${spots.size})", filter == 0) { filter = 0 }
            FilterPill("Aktif (${spots.count { !it.archived }})", filter == 1) { filter = 1 }
            FilterPill("Tidak aktif (${spots.count { it.archived }})", filter == 2) { filter = 2 }
        }
        if (filtered.isEmpty()) Empty("Belum ada spot ni. Spot = tempat kau selalu bagi makan.")
        else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(filtered, key = { it.id }) { p ->
                val cats = catsAtSpot(catSpots, strays, p.id)
                val fed = dailyFeeding.bySpot[p.id]
                Card2(Modifier.fillMaxWidth(), onClick = { vm.selectSpot(p.id); go("spot") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) {
                            val ph = p.photoPath
                            if (ph != null) AsyncImage(File(ph), p.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Icon(Icons.Filled.Place, null, tint = TextOrange)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(
                                    if (cats.isEmpty()) null else "${cats.size} kucing",
                                    p.area.takeIf { it.isNotBlank() },
                                ).joinToString(" · ").ifBlank { "Tiada koordinat" },
                                fontSize = 12.sp, color = TextMuted,
                            )
                        }
                        if (p.archived) StrayBadge("Arkib", TextMuted, Color(0xFFEFE6DC))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (fed != null) StrayBadge("Diberi makan hari ini, ${fmtTime(fed.timeMillis)}")
                        else StrayBadge("Belum bagi makan", TextOrange, Peach)
                        Spacer(Modifier.weight(1f))
                        cats.take(4).forEach { c -> StrayAvatar(c, 22) }
                    }
                }
            }
        }
    }
    if (adding) SpotEditDialog(vm, null, { adding = false }) { vm.addSpot(it); adding = false }
    editing?.let { e -> SpotEditDialog(vm, e, { editing = null }) { vm.updateSpot(it); editing = null } }
}

// ---------- Butiran spot ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpotDetailScreen(vm: AppViewModel, onBack: () -> Unit, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val spot by vm.spot.collectAsStateWithLifecycle()
    val schedules by vm.selSpotSchedules.collectAsStateWithLifecycle(emptyList())
    val logs by vm.selSpotLogs.collectAsStateWithLifecycle(emptyList())
    val feeds by vm.selSpotFeeds.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.selSpotSightings.collectAsStateWithLifecycle(emptyList())
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val participants by vm.allParticipants.collectAsStateWithLifecycle(emptyList())
    val allSpots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val feedingToday by vm.feedingToday.collectAsStateWithLifecycle()
    val day by vm.localDay.collectAsStateWithLifecycle(localDayAt(System.currentTimeMillis()))
    val waterStaleDays by vm.waterStaleDays.collectAsStateWithLifecycle(DEFAULT_WATER_STALE_DAYS)
    var menu by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var feed by rememberSaveable { mutableStateOf(false) }
    var sighting by rememberSaveable { mutableStateOf(false) }
    var logType by rememberSaveable { mutableStateOf<String?>(null) }
    var addSchedule by rememberSaveable { mutableStateOf(false) }
    var linkCats by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val guard = rememberDeleteGuard()
    val p = spot

    Column {
        TopBar(p?.name ?: "Spot", onBack) {
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Lagi") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Edit spot") }, { editing = true; menu = false })
                if (p != null) DropdownMenuItem({ Text(if (p.archived) "Aktifkan semula" else "Arkibkan") }, {
                    vm.archiveSpot(p, !p.archived); menu = false
                })
                DropdownMenuItem({ Text("Padam spot") }, { confirmDelete = true; menu = false })
            }
        }
        if (p == null) Empty("Rekod spot makan tak dijumpai.") else Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(152.dp).clip(RoundedCornerShape(16.dp)).background(Peach), Alignment.Center) {
                val ph = p.photoPath
                if (ph != null) AsyncImage(File(ph), p.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Filled.Place, null, tint = TextOrange, modifier = Modifier.size(56.dp))
                if (p.archived) Text(
                    "Arkib", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Brown).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (p.area.isNotBlank() || p.lat == null) Text(
                p.area.ifBlank { "Tiada keterangan lokasi" }, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp),
            )
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(coordsText(p.lat, p.lon), fontSize = 12.sp, color = TextTeal, modifier = Modifier.weight(1f))
                if (p.lat != null && p.lon != null) {
                    TextButton({ openInMaps(ctx, p.lat!!, p.lon!!, p.name) }) { Text("Buka peta", fontSize = 12.sp) }
                    TextButton({
                        val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("koordinat", coordsText(p.lat, p.lon)))
                        android.widget.Toast.makeText(ctx, "Koordinat disalin", android.widget.Toast.LENGTH_SHORT).show()
                    }) { Text("Salin", fontSize = 12.sp) }
                }
            }
            locationDescription(p.locationSource, p.accuracy)?.let { Text(it, fontSize = 12.sp, color = TextMuted) }
            if (p.notes.isNotBlank()) Card2(Modifier.fillMaxWidth().padding(top = 8.dp), TealLight) {
                Text(p.notes, fontSize = 13.sp)
            }

            FlowRow(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip("Log Makan", Icons.Filled.Restaurant, { feed = true }, ActionOrange, Color.White)
                ActionChip("Isi Air", Icons.Filled.WaterDrop, { logType = "water" })
                ActionChip("Bersih", Icons.Filled.CleaningServices, { logType = "clean" })
                ActionChip("Sighting", Icons.Filled.Visibility, { sighting = true }, TealLight, TextTeal)
            }

            val attentionReasons = spotAttentionReasons(
                spot = p,
                day = day,
                dailyFeeding = feedingToday,
                logs = logs,
                schedules = schedules,
                waterStaleDays = waterStaleDays,
            )
            if (attentionReasons.isNotEmpty()) {
                Card2(Modifier.fillMaxWidth().padding(top = 12.dp), Peach) {
                    Text("Perlu perhatian", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextOrange)
                    attentionReasons.forEach { reason ->
                        Text(
                            "• $reason",
                            fontSize = 12.sp, lineHeight = 16.sp, color = Brown,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            val cats = catsAtSpot(catSpots, strays, p.id)
            val fedCats = feedingToday.fedBySpot[p.id].orEmpty()
            SectionTitle("Makan hari ni")
            Card2(Modifier.fillMaxWidth()) {
                if (cats.isEmpty()) Text("Belum ada kucing dikaitkan.", fontSize = 13.sp)
                else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${cats.count { it.id in fedCats }}/${cats.size} dah makan",
                            fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f),
                        )
                        if (p.archived) StrayBadge("Arkib", TextMuted, Color(0xFFEFE6DC))
                    }
                    Text(
                        if (p.archived) "Spot arkib: paparan sahaja."
                        else "Tekan nama kucing untuk tandakan dah makan atau belum.",
                        fontSize = 11.sp, lineHeight = 15.sp, color = TextMuted, modifier = Modifier.padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    cats.forEach { c ->
                        SpotFedTodayRow(
                            cat = c,
                            fed = c.id in fedCats,
                            enabled = !p.archived,
                            onToggle = { wanted -> vm.setSpotCatFedToday(p.id, c.id, wanted) },
                        )
                    }
                }
            }

            SectionTitle("Ringkasan")
            val lastFed = lastFeedForSpot(feeds, p.id)
            Card2(Modifier.fillMaxWidth()) {
                InfoRow("Kucing dikaitkan", "${cats.size}")
                InfoRow("Terakhir bagi makan", lastFed?.let { fmtDateTime(it.timeMillis) } ?: "Belum ada rekod")
                InfoRow("Air diisi terakhir", logs.firstOrNull { it.type == "water" }?.let { fmtDateTime(it.timeMillis) } ?: "Belum ada rekod")
                InfoRow("Kawasan dibersihkan", logs.firstOrNull { it.type == "clean" }?.let { fmtDateTime(it.timeMillis) } ?: "Belum ada rekod")
                InfoRow("Sighting di spot ni", "${sightings.size}")
            }

            SectionTitle("Kucing di sini", "Urus") { linkCats = true }
            Card2(Modifier.fillMaxWidth()) {
                if (cats.isEmpty()) Text("Belum ada kucing dikaitkan.", fontSize = 13.sp)
                cats.forEach { c ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        StrayAvatar(c, 34); Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(sexText(c.sex), fontSize = 11.sp)
                        }
                        TextButton({ vm.selectStray(c.id); go("stray") }) { Text("Profil", fontSize = 12.sp) }
                    }
                }
                TextButton({ linkCats = true }) { Icon(Icons.Default.Add, null); Text("Kait kucing") }
            }

            SectionTitle("Jadual bagi makan", "Tambah") { addSchedule = true }
            Card2(Modifier.fillMaxWidth()) {
                if (schedules.isEmpty()) Text("Belum ada jadual.", fontSize = 13.sp)
                schedules.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(String.format("%02d:%02d", s.hour, s.minute), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(s.label, Modifier.weight(1f), fontSize = 13.sp)
                        Switch(s.enabled, { vm.toggleSpotSchedule(s, it) }, colors = SwitchDefaults.colors(checkedTrackColor = ActionTeal))
                        IconButton({
                            guard.ask(DeletePrompt(
                                title = "Padam jadual?",
                                message = "Jadual ${"%02d:%02d".format(s.hour, s.minute)} akan dibuang dan peringatannya berhenti.",
                                label = "Jadual spot",
                                onDelete = { vm.removeSpotSchedule(s) },
                                undo = { vm.addSpotSchedule(s) },
                            ))
                        }) { Icon(Icons.Default.Close, "Buang", modifier = Modifier.size(16.dp)) }
                    }
                }
            }

            SectionTitle("Sejarah bagi makan", "Lihat semua") { go("history/spotfeed") }
            Card2(Modifier.fillMaxWidth()) {
                if (feeds.isEmpty()) Text("Belum ada log.", fontSize = 13.sp)
                feeds.take(12).forEach { e ->
                    val who = participants.filter { it.feedId == e.id }
                    val eaten = who.filter { it.eating }.mapNotNull { fp -> strays.firstOrNull { it.id == fp.strayId }?.name }
                    RowItem(
                        fmtDateTime(e.timeMillis),
                        "${e.foodType} ${e.quantity}${if (e.quantity.isNotBlank()) " ${e.unit}" else ""}".trim(),
                        buildString {
                            if (eaten.isNotEmpty()) append(eaten.joinToString(", "))
                            if (e.unknownCats > 0) append(if (isEmpty()) "" else " + ").append("${e.unknownCats} tak dikenali")
                            scheduleSourceText(e.timeMillis, schedules.map { it.hour to it.minute })?.let {
                                if (isNotEmpty()) append(" · ")
                                append(it)
                            }
                            if (e.note.isNotBlank()) append(" · ${e.note}")
                        }.ifBlank { "—" },
                    ) {
                        guard.ask(DeletePrompt(
                            title = "Padam log makan?",
                            message = "Log ini dan senarai kehadirannya akan hilang. Rekod air/bersih yang dijana kekal.",
                            label = "Log makan",
                            onDelete = { vm.removeFeed(e) },
                        ))
                    }
                }
            }

            SectionTitle("Rekod air & kebersihan", "Lihat semua") { go("history/spotlogs") }
            Card2(Modifier.fillMaxWidth()) {
                if (logs.isEmpty()) Text("Belum ada rekod.", fontSize = 13.sp)
                logs.take(8).forEach { l ->
                    RowItem(
                        fmtDateTime(l.timeMillis),
                        if (l.type == "water") "Isi air" else "Bersih kawasan",
                        listOfNotNull(spotLogSourceText(l, feeds), l.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                    ) {
                        guard.ask(DeletePrompt(
                            title = if (l.type == "water") "Padam rekod air?" else "Padam rekod bersih?",
                            message = "Rekod ini akan dibuang dari sejarah spot.",
                            label = "Rekod",
                            onDelete = { vm.removeSpotLog(l) },
                            undo = { vm.addSpotLog(l) },
                        ))
                    }
                }
            }

            SectionTitle("Sighting di sini", "Lihat semua") { go("history/spotsightings") }
            Card2(Modifier.fillMaxWidth()) {
                if (sightings.isEmpty()) Text("Belum ada sighting.", fontSize = 13.sp)
                sightings.take(6).forEach { g ->
                    RowItem(
                        fmtDateTime(g.timeMillis),
                        strays.firstOrNull { it.id == g.strayId }?.name ?: "Kucing",
                        listOfNotNull(g.appetite.takeIf { it.isNotBlank() }, g.behaviour.takeIf { it.isNotBlank() }, g.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                    ) {
                        guard.ask(DeletePrompt(
                            title = "Padam sighting?",
                            message = "Sighting ini akan dibuang dari sejarah.",
                            label = "Sighting",
                            onDelete = { vm.removeSighting(g) },
                            undo = { vm.addSighting(g) },
                        ))
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    DeleteGuard(guard)
    if (editing && p != null) SpotEditDialog(vm, p, { editing = false }) { vm.updateSpot(it); editing = false }
    if (feed && p != null) FeedDialog(vm, allSpots, strays, catSpots, presetSpot = p, onDismiss = { feed = false })
    if (sighting && p != null) SightingDialog(vm, strays, allSpots, presetSpot = p, onDismiss = { sighting = false })
    logType?.let { t -> SpotLogDialog(t, { logType = null }) { note ->
        p?.let { vm.addSpotLog(SpotLog(spotId = it.id, timeMillis = System.currentTimeMillis(), type = t, note = note)) }
    } }
    if (addSchedule && p != null) ScheduleDialog({ addSchedule = false }) { h, m, label, _ ->
        vm.addSpotSchedule(SpotSchedule(spotId = p.id, hour = h, minute = m, label = label)); addSchedule = false
    }
    if (linkCats && p != null) LinkCatsDialog(
        strays = strays,
        linked = catsAtSpot(catSpots, strays, p.id).map { it.id }.toSet(),
        onDismiss = { linkCats = false },
        onSave = { ids ->
            val before = catSpots.filter { it.spotId == p.id }.map { it.strayId }.toSet()
            (ids - before).forEach { vm.linkCatToSpot(it, p.id) }
            (before - ids).forEach { vm.unlinkCatFromSpot(it, p.id) }
            linkCats = false
        },
    )
    if (confirmDelete && p != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Padam ${p.name}?") },
        text = { Text("Spot ni akan dipadam. Rekod makan dan sighting lama masih disimpan, tapi tak lagi dikaitkan dengan spot ni. Kalau nak simpan spot, guna Arkibkan.") },
        confirmButton = { TextButton({ vm.removeSpot(p); confirmDelete = false; onBack() }) { Text("Padam") } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Tak jadi") } },
    )
}

@Composable
private fun SpotFedTodayRow(
    cat: StrayCat,
    fed: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val status = if (fed) "dah makan" else "belum makan"
    val base = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
    val rowModifier = if (enabled) {
        base.toggleable(value = fed, role = Role.Checkbox, onValueChange = onToggle)
            .semantics(mergeDescendants = true) { contentDescription = "${cat.name}, $status" }
    } else {
        base.semantics(mergeDescendants = true) { contentDescription = "${cat.name}, $status, spot arkib" }
    }
    Row(rowModifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        StrayAvatar(cat, 34)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(cat.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp)
            Text(
                if (fed) "Dah makan" else "Belum makan",
                fontSize = 12.sp, lineHeight = 16.sp,
                color = if (fed) TextTeal else TextOrange,
                fontWeight = if (fed) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(28.dp).clip(CircleShape)
                .background(if (fed) ActionTeal else CardCream)
                .border(1.dp, if (fed) ActionTeal else Hairline, CircleShape),
            Alignment.Center,
        ) {
            if (fed) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun LinkCatsDialog(strays: List<StrayCat>, linked: Set<Long>, onDismiss: () -> Unit, onSave: (Set<Long>) -> Unit) {
    var sel by rememberSaveable { mutableStateOf(linked.toList()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kucing di spot ni") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (strays.isEmpty()) Text("Belum ada kucing jalanan.")
                strays.forEach { s ->
                    Row(Modifier.fillMaxWidth().clickable {
                        sel = if (sel.contains(s.id)) sel - s.id else sel + s.id
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(sel.contains(s.id), { c -> sel = if (c) sel + s.id else sel - s.id })
                        StrayAvatar(s, 28); Spacer(Modifier.width(8.dp)); Text(s.name, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton({ onSave(sel.toSet()) }) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

// ---------- Borang spot ----------

@Composable
fun SpotEditDialog(vm: AppViewModel, initial: Spot?, onDismiss: () -> Unit, onSave: (Spot) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var area by rememberSaveable { mutableStateOf(initial?.area ?: "") }
    var notes by rememberSaveable { mutableStateOf(initial?.notes ?: "") }
    var lat by rememberSaveable { mutableStateOf(initial?.lat) }
    var lon by rememberSaveable { mutableStateOf(initial?.lon) }
    var accuracy by rememberSaveable { mutableStateOf(initial?.accuracy) }
    var source by rememberSaveable { mutableStateOf(initial?.locationSource) }
    var photo by rememberSaveable { mutableStateOf(initial?.photoPath) }
    var nameError by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = vm.storePhoto(uri)
            if (path != null) photo = path
            else Toast.makeText(ctx, "Gambar tak dapat disimpan. Cuba lagi.", Toast.LENGTH_SHORT).show()
        }
    }
    FormDialogFrame(
        title = if (initial == null) "Spot Makan Baru" else "Edit Spot",
        onDismiss = onDismiss,
        onConfirm = {
            nameError = name.isBlank()
            if (!nameError) onSave(
                (initial ?: Spot(name = "")).copy(
                    name = name.trim(), area = area.trim(), notes = notes.trim(), lat = lat, lon = lon, photoPath = photo,
                    accuracy = accuracy, locationSource = source,
                )
            )
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Peach).clickable {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, Alignment.Center) {
                if (photo != null) AsyncImage(File(photo!!), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Default.Add, "Gambar (pilihan)", tint = TextOrange)
            }
            Spacer(Modifier.width(12.dp))
            Text(if (photo == null) "Gambar spot (pilihan)" else "Tukar gambar", fontSize = 12.sp)
        }
        OutlinedTextField(
            name, { name = it; nameError = false }, label = { Text("Nama spot") }, singleLine = true,
            isError = nameError,
            supportingText = if (nameError) ({ Text("Nama spot tak boleh kosong") }) else null,
        )
        LocationField(
            vm = vm, lat = lat, lon = lon, accuracy = accuracy, source = source, text = area,
            onLoc = { a, b, acc, method -> lat = a; lon = b; accuracy = acc; source = method }, onText = { area = it },
            label = "Keterangan lokasi (pilihan)", hint = "Boleh simpan spot tanpa koordinat pun",
        )
        OutlinedTextField(notes, { notes = it }, label = { Text("Nota (pilihan)") }, minLines = 1, maxLines = 3)
    }
}
