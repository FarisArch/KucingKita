package com.kucingkita.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import java.io.File
import java.time.temporal.ChronoUnit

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
        listOf(Mode.OWNED to "\uD83C\uDFE1 Kucing Sendiri", Mode.STRAY to "\uD83D\uDC3E Stray").forEach { (m, label) ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                    .background(if (mode == m) Color.White else Color.Transparent)
                    .clickable { vm.setMode(m) }.padding(vertical = 9.dp),
                Alignment.Center,
            ) {
                Text(label, fontSize = 13.sp, fontWeight = if (mode == m) FontWeight.Bold else FontWeight.Normal,
                    color = if (mode == m) Orange else Brown)
            }
        }
    }
}

@Composable
private fun StrayAvatar(s: StrayCat, size: Int) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(TealLight), Alignment.Center) {
        val p = s.photoPath
        if (p != null) AsyncImage(File(p), s.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(s.name.take(1).uppercase(), fontSize = (size / 2.4).sp, fontWeight = FontWeight.Bold, color = Teal)
    }
}

@Composable
private fun StrayBadge(text: String, color: Color = Teal, bg: Color = TealLight) = Text(
    text, fontSize = 11.sp, color = color,
    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp),
)

private fun lastSeenText(ms: Long?): String {
    if (ms == null) return "Belum jumpa lagi"
    val d = ChronoUnit.DAYS.between(toLocalDate(ms), java.time.LocalDate.now())
    return when {
        d <= 0L -> "Hari ni"
        d == 1L -> "Semalam"
        d < 7 -> "$d hari lepas"
        else -> fmtDate(ms)
    }
}

// ---------- Beranda mod stray ----------

@Composable
private fun StrayHome(vm: AppViewModel, go: (String) -> Unit) {
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val fedToday by vm.fedToday.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    var addStray by remember { mutableStateOf(false) }
    var addSpot by remember { mutableStateOf(false) }
    var logFeed by remember { mutableStateOf(false) }

    val fedTodayCount = fedToday.map { it.strayId }.distinct().size
    val neutered = strays.count { it.neutered }
    val lastSeen = remember(strays, sightings) { sightings.groupBy { it.strayId }.mapValues { it.value.maxOf { s -> s.timeMillis } } }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Box(
            Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(TealLight, Color(0xFFFBD9A5)))).padding(20.dp),
        ) {
            Column {
                Text("Langkah kecil,\nkasih besar \uD83D\uDC3E", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 27.sp)
                Text("Jaga kucing jalanan, satu tap satu hari.", fontSize = 12.sp)
            }
            Icon(Icons.Filled.Pets, null, tint = Teal.copy(alpha = 0.35f), modifier = Modifier.size(74.dp).align(Alignment.CenterEnd))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard(strays.size.toString(), "Kucing dijaga", Icons.Filled.Pets, Modifier.weight(1f))
            StatCard(fedTodayCount.toString(), "Dah makan hari ni", Icons.Filled.Restaurant, Modifier.weight(1f))
            StatCard(neutered.toString(), "Dah neuter", Icons.Filled.CheckCircle, Modifier.weight(1f))
        }
        SectionTitle("Spot makanan aku") { addSpot = true }
        if (spots.isEmpty()) Text("Belum ada spot. Tambah spot pertama, jom!", fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            spots.forEach { p ->
                val catsHere = strays.filter { it.spotId == p.id }
                val fedHere = fedToday.filter { fc -> catsHere.any { it.id == fc.strayId } }.maxByOrNull { it.timeMillis }
                Column(Modifier.width(168.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(12.dp)) {
                    Text(p.name, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${catsHere.size} kucing komuniti", fontSize = 12.sp)
                    Box(Modifier.padding(top = 6.dp)) {
                        if (fedHere != null) StrayBadge("✓ Dah bagi makan ${fmtTime(fedHere.timeMillis)}")
                        else StrayBadge("Belum bagi makan", Orange, Peach)
                    }
                }
            }
        }
        SectionTitle("Kucing yang aku jaga", "Semua") { go("straycats") }
        if (strays.isEmpty()) {
            Empty("Belum ada kucing jalanan dalam senarai. Tekan butang bawah untuk daftar \uD83D\uDC31")
            Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                PrimaryButton("Tambah Kucing Stray", { Icon(Icons.Default.Add, null) }) { addStray = true }
            }
        } else {
            strays.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    pair.forEach { s ->
                        Card2(Modifier.weight(1f), onClick = { vm.selectStray(s.id); go("stray") }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StrayAvatar(s, 44)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(s.name, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("Terakhir jumpa: ${lastSeenText(lastSeen[s.id])}", fontSize = 11.sp, maxLines = 2)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            if (s.neutered) StrayBadge("✓ Dah neuter") else StrayBadge("! Perlu neuter", Color(0xFFC0392B), Color(0xFFFBE0DC))
                            TextButton({ vm.selectStray(s.id); vm.addSighting(Sighting(strayId = s.id, timeMillis = System.currentTimeMillis(), place = spotName(spots, s))) },
                                contentPadding = PaddingValues(0.dp)) { Text("Log nampak", fontSize = 12.sp) }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                PrimaryButton("Log bagi makan", { Icon(Icons.Filled.Restaurant, null) }) { logFeed = true }
            }
        }
        if (strays.isNotEmpty()) {
            SectionTitle("Progress neuter")
            Card2(Modifier.fillMaxWidth()) {
                Text("$neutered dari ${strays.size} kucing dah neuter", fontWeight = FontWeight.SemiBold)
                val frac = if (strays.isEmpty()) 0f else neutered.toFloat() / strays.size
                LinearProgressIndicator(
                    progress = { frac }, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(10.dp).clip(RoundedCornerShape(6.dp)),
                    color = Orange, trackColor = Peach,
                )
                Text("%.1f%%".format(frac * 100), fontSize = 12.sp, color = Teal, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (addStray) AddStrayDialog(vm, null, spots, { addStray = false }) { vm.addStray(it); addStray = false }
    if (addSpot) SpotDialog({ addSpot = false }) { vm.addSpot(Spot(name = it.first, area = it.second)); addSpot = false }
    if (logFeed) StrayFeedDialog(vm, strays, null, { logFeed = false }) { logFeed = false }
}

private fun spotName(spots: List<Spot>, s: StrayCat): String =
    spots.firstOrNull { it.id == s.spotId }?.name ?: "Kawasan kejiranan"

@Composable
private fun StatCard(value: String, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Card2(modifier) {
        Icon(icon, null, tint = Orange, modifier = Modifier.size(20.dp))
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Orange)
        Text(label, fontSize = 11.sp, lineHeight = 13.sp)
    }
}

// ---------- Senarai kucing stray ----------

@Composable
fun StrayCatsScreen(vm: AppViewModel, onOpen: () -> Unit) {
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    var adding by remember { mutableStateOf(false) }
    Column {
        TopBar("Kucing Jalanan", null)
        Box(Modifier.padding(horizontal = 16.dp)) { PrimaryButton("Tambah Kucing Stray", { Icon(Icons.Default.Add, null) }) { adding = true } }
        if (strays.isEmpty()) Empty("Belum ada kucing stray. Jom mula jaga satu \uD83D\uDC3E") else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(strays, key = { it.id }) { s ->
                Card2(Modifier.fillMaxWidth(), onClick = { vm.selectStray(s.id); onOpen() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StrayAvatar(s, 52); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.name, fontWeight = FontWeight.Bold)
                            Text(spotName(spots, s), fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            if (s.neutered) StrayBadge("✓ Dah neuter") else StrayBadge("! Perlu neuter", Color(0xFFC0392B), Color(0xFFFBE0DC))
                        }
                    }
                }
            }
        }
    }
    if (adding) AddStrayDialog(vm, null, spots, { adding = false }) { vm.addStray(it); adding = false }
}

// ---------- Profil kucing stray ----------

@Composable
fun StrayDetailScreen(vm: AppViewModel, onBack: () -> Unit) {
    val stray by vm.stray.collectAsStateWithLifecycle()
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.selSightings.collectAsStateWithLifecycle(emptyList())
    val feeds by vm.selStrayFeedings.collectAsStateWithLifecycle(emptyList())
    val health by vm.selHealth.collectAsStateWithLifecycle(emptyList())
    val members by vm.members.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf(false) }
    var addMember by remember { mutableStateOf(false) }
    var sighting by remember { mutableStateOf(false) }
    var feed by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(false) }
    var allSight by remember { mutableStateOf(false) }
    var allFeed by remember { mutableStateOf(false) }
    var allHealth by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val s = stray
    Column {
        TopBar(s?.name ?: "Kucing Stray", onBack) {
            IconButton({ editing = true }) { Icon(Icons.Default.Edit, "Edit") }
            IconButton({ confirm = true }) { Icon(Icons.Default.Delete, "Padam") }
        }
        if (s == null) { Empty("Pilih kucing stray dulu dari senarai."); return@Column }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Card2(Modifier.fillMaxWidth()) {
                Row {
                    StrayAvatar(s, 78); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                            StrayBadge("Kucing komuniti", Brown, Peach)
                            if (s.neutered) StrayBadge("Dah neuter") else StrayBadge("Perlu neuter", Color(0xFFC0392B), Color(0xFFFBE0DC))
                        }
                        Text("Terakhir jumpa: ${lastSeenText(sightings.firstOrNull()?.timeMillis)}", fontSize = 12.sp)
                        Text(spotName(spots, s), fontSize = 12.sp, color = Teal)
                    }
                }
                if (s.description.isNotBlank()) Text(s.description, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                ActionBtn("Log nampak", Modifier.weight(1f)) { sighting = true }
                ActionBtn("Bagi makan", Modifier.weight(1f)) { feed = true }
                ActionBtn("Nota sihat", Modifier.weight(1f)) { note = true }
            }
            ListSection("Rekod nampak", allSight, { allSight = !allSight }) {
                val list = if (allSight) sightings else sightings.take(3)
                if (list.isEmpty()) Text("Belum ada rekod.", fontSize = 13.sp)
                list.forEach { g ->
                    RowItem(fmtDateTime(g.timeMillis), g.place, g.note) { vm.removeSighting(g) }
                }
            }
            ListSection("Sejarah makan", allFeed, { allFeed = !allFeed }) {
                val list = if (allFeed) feeds else feeds.take(3)
                if (list.isEmpty()) Text("Belum ada rekod.", fontSize = 13.sp)
                list.forEach { f ->
                    RowItem(fmtDateTime(f.timeMillis), f.food, f.amount) { vm.removeStrayFeeding(f) }
                }
            }
            ListSection("Pemerhatian sihat", allHealth, { allHealth = !allHealth }) {
                val list = if (allHealth) health else health.take(3)
                if (list.isEmpty()) Text("Belum ada nota.", fontSize = 13.sp)
                list.forEach { h -> RowItem(fmtDate(h.timeMillis), h.note, "") { vm.removeHealth(h) } }
            }
            SectionTitle("Status neuter")
            Card2(Modifier.fillMaxWidth()) {
                InfoRow("Status", if (s.neutered) "Dah neuter" else "Belum neuter")
                s.neuterDateMillis?.let { InfoRow("Siap pada", fmtDate(it)) }
                if (s.procedure.isNotBlank()) InfoRow("Prosedur", s.procedure)
                if (s.clinic.isNotBlank()) InfoRow("Klinik", s.clinic)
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
                        IconButton({ vm.removeMember(m) }) { Icon(Icons.Default.Close, "Buang") }
                    }
                }
                TextButton({ addMember = true }) { Icon(Icons.Default.Add, null); Text("Tambah ahli") }
            }
            SectionTitle("Tip jaga")
            Card2(Modifier.fillMaxWidth(), TealLight) {
                Text("Rekod je bila nampak ${s.name}, walaupun sekadar lalu. Senang nak pantau kesihatan dan rutin dia \uD83D\uDC3E", fontSize = 13.sp)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (editing && s != null) AddStrayDialog(vm, s, spots, { editing = false }) { vm.updateStray(it); editing = false }
    if (sighting && s != null) SightingDialog(spotName(spots, s), { sighting = false }) { place, n ->
        vm.addSighting(Sighting(strayId = s.id, timeMillis = System.currentTimeMillis(), place = place, note = n)); sighting = false
    }
    if (feed && s != null) StrayFeedDialog(vm, listOf(s), s, { feed = false }) { feed = false }
    if (note && s != null) FormDialog("Nota sihat", listOf("Apa yang kau nampak?"), onDismiss = { note = false }) { v ->
        if (v[0].isNotBlank()) vm.addHealth(HealthNote(strayId = s.id, timeMillis = System.currentTimeMillis(), note = v[0].trim()))
        note = false
    }
    if (addMember && s != null) MemberDialog({ addMember = false }) { name, role -> vm.addMember(CareMember(strayId = s.id, name = name, role = role)); addMember = false }
    if (confirm && s != null) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Padam ${s.name}?") },
        text = { Text("Semua rekod dia akan hilang. Tak boleh undo tau.") },
        confirmButton = { TextButton({ vm.removeStray(s); confirm = false; onBack() }) { Text("Padam") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Tak jadi") } },
    )
}

@Composable
private fun ActionBtn(text: String, modifier: Modifier, onClick: () -> Unit) = Button(
    onClick, modifier.height(42.dp), shape = RoundedCornerShape(12.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Peach, contentColor = Brown),
) { Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }

@Composable
private fun ListSection(title: String, expanded: Boolean, onToggle: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(if (expanded) "Sikit" else "Semua", color = Teal, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onToggle))
    }
    Card2(Modifier.fillMaxWidth()) { content() }
}

@Composable
private fun RowItem(title: String, main: String, note: String, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 12.sp, color = Teal)
            Text(main, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (note.isNotBlank()) Text(note, fontSize = 12.sp)
        }
        IconButton({ onDelete() }) { Icon(Icons.Default.Close, "Padam", modifier = Modifier.size(16.dp)) }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------- Spot ----------

@Composable
fun SpotsScreen(vm: AppViewModel) {
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val fedToday by vm.fedToday.collectAsStateWithLifecycle(emptyList())
    var adding by remember { mutableStateOf(false) }
    Column {
        TopBar("Spot Makanan", null)
        Box(Modifier.padding(horizontal = 16.dp)) { PrimaryButton("Tambah Spot", { Icon(Icons.Default.Add, null) }) { adding = true } }
        if (spots.isEmpty()) Empty("Belum ada spot. Spot ni tempat kau selalu bagi makan \uD83C\uDF7D️") else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(spots, key = { it.id }) { p ->
                val catsHere = strays.filter { it.spotId == p.id }
                val fed = fedToday.filter { f -> catsHere.any { it.id == f.strayId } }.maxByOrNull { it.timeMillis }
                Card2(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(Icons.Filled.Place, null, tint = Orange) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.Bold)
                            Text("${catsHere.size} kucing komuniti" + (p.area.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), fontSize = 12.sp)
                        }
                        IconButton({ vm.removeSpot(p) }) { Icon(Icons.Default.Delete, "Padam") }
                    }
                    Spacer(Modifier.height(6.dp))
                    if (fed != null) StrayBadge("✓ Dah bagi makan ${fmtTime(fed.timeMillis)}") else StrayBadge("Belum bagi makan", Orange, Peach)
                    catsHere.forEach { c ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StrayAvatar(c, 28); Spacer(Modifier.width(8.dp)); Text(c.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    if (adding) SpotDialog({ adding = false }) { vm.addSpot(Spot(name = it.first, area = it.second)); adding = false }
}

// ---------- Peringatan mod stray ----------

@Composable
fun StrayRemindersScreen(vm: AppViewModel, onOpen: () -> Unit) {
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val health by vm.allHealth.collectAsStateWithLifecycle(emptyList())
    val sightings by vm.allSightings.collectAsStateWithLifecycle(emptyList())
    val lastHealth = health.groupBy { it.strayId }.mapValues { it.value.maxOf { h -> h.timeMillis } }
    val lastSeen = sightings.groupBy { it.strayId }.mapValues { it.value.maxOf { s -> s.timeMillis } }
    Column {
        TopBar("Peringatan", null)
        LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val needsNeuter = strays.filter { !it.neutered }
            val stale = strays.filter { s -> (lastHealth[s.id] ?: 0L).let { it == 0L || ChronoUnit.DAYS.between(toLocalDate(it), java.time.LocalDate.now()) > 60 } }
            val missing = strays.filter { s -> (lastSeen[s.id] ?: 0L).let { it == 0L || ChronoUnit.DAYS.between(toLocalDate(it), java.time.LocalDate.now()) > 14 } }
            item { ReminderGroup("Perlu neuter", needsNeuter, "Belum neuter", Color(0xFFC0392B), vm, onOpen) { lastSeenText(null) } }
            item { ReminderGroup("Dah lama tak nampak", missing, "Lebih 14 hari", Orange, vm, onOpen) { s -> lastSeenText(lastSeen[s.id]) } }
            item { ReminderGroup("Elok check-up", stale, "Nota sihat terakhir lama", Teal, vm, onOpen) { s -> lastSeenText(lastHealth[s.id]) } }
        }
    }
}

@Composable
private fun ReminderGroup(
    title: String, list: List<StrayCat>, tag: String, color: Color,
    vm: AppViewModel, onOpen: () -> Unit, sub: (StrayCat) -> String,
) {
    SectionTitle(title)
    if (list.isEmpty()) Text("Semua clear \u2705", fontSize = 13.sp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { s ->
            Card2(Modifier.fillMaxWidth(), onClick = { vm.selectStray(s.id); onOpen() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StrayAvatar(s, 40); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontWeight = FontWeight.Bold)
                        Text(sub(s), fontSize = 12.sp)
                    }
                    StrayBadge(tag, color, if (color == Teal) TealLight else Color(0xFFFBE0DC))
                }
            }
        }
    }
}
