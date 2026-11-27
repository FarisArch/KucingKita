package com.kucingkita.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kucingkita.app.data.*

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

private val ownedTabs = listOf(
    NavTab("home", "Beranda", Icons.Filled.Home),
    NavTab("cats", "Kucing", Icons.Filled.Pets),
    NavTab("reminders", "Peringatan", Icons.Filled.Notifications),
    NavTab("profile", "Profil", Icons.Filled.Person),
)

private val strayTabs = listOf(
    NavTab("home", "Beranda", Icons.Filled.Home),
    NavTab("straycats", "Kucing", Icons.Filled.Pets),
    NavTab("spots", "Spot", Icons.Filled.Place),
    NavTab("strayreminders", "Peringatan", Icons.Filled.Notifications),
    NavTab("profile", "Profil", Icons.Filled.Person),
)

@Composable
fun KucingKitaApp() {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val mode by vm.mode.collectAsStateWithLifecycle()
    val navTabs = if (mode == Mode.STRAY) strayTabs else ownedTabs
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (navTabs.any { it.route == route }) NavigationBar(containerColor = Color.White) {
                navTabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.navigate(t.route) { popUpTo("home"); launchSingleTop = true } },
                        icon = { Icon(t.icon, t.label) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Orange, selectedTextColor = Orange, indicatorColor = Peach),
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") { HomeScreen(vm, nav::navigate) }
            composable("cats") { CatsScreen(vm) { id -> vm.select(id); nav.navigate("cat") } }
            composable("reminders") { VetScreen(vm, null) { nav.navigate("feeding") } }
            composable("profile") { ProfileScreen(vm) }
            composable("cat") { CatDetailScreen(vm, onBack = { nav.popBackStack() }, go = nav::navigate) }
            composable("feeding") { FeedingScreen(vm) { nav.popBackStack() } }
            composable("weight") { WeightScreen(vm) { nav.popBackStack() } }
            composable("vet") { VetScreen(vm, { nav.popBackStack() }) }
            composable("straycats") { StrayCatsScreen(vm, nav::navigate) }
            composable("stray") { StrayDetailScreen(vm, nav::navigate) { nav.popBackStack() } }
            composable("spots") { SpotListScreen(vm, nav::navigate) }
            composable("spot") { SpotDetailScreen(vm, onBack = { nav.popBackStack() }, go = nav::navigate) }
            composable("map") { MapScreen(vm, nav::navigate) { nav.popBackStack() } }
            composable("sightings") { SightingsScreen(vm, nav::navigate) { nav.popBackStack() } }
            composable("tnr") { TnrScreen(vm, nav::navigate) { nav.popBackStack() } }
            composable("strayreminders") { StrayRemindersScreen(vm, nav::navigate) }
        }
    }
}

// ---------- Beranda ----------

@Composable
fun OwnedHome(vm: AppViewModel, go: (String) -> Unit) {
    val cats by vm.cats.collectAsStateWithLifecycle(emptyList())
    val sel by vm.selected.collectAsStateWithLifecycle()
    val feeds by vm.selFeedings.collectAsStateWithLifecycle(emptyList())
    val weights by vm.selWeights.collectAsStateWithLifecycle(emptyList())
    val vets by vm.selVets.collectAsStateWithLifecycle(emptyList())
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Pets, null, tint = Orange, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(8.dp))
            Text("Kucing", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Orange)
            Text("Kita", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Teal)
        }
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(Peach, Color(0xFFF9C98E)))).padding(20.dp),
        ) {
            Text("Jaga kucing korang,\nmakin senang \uD83D\uDC3E", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp)
            Icon(Icons.Filled.Pets, null, tint = Orange.copy(alpha = 0.35f), modifier = Modifier.size(80.dp).align(Alignment.CenterEnd))
        }
        SectionTitle("Kucingku", "Semua") { go("cats") }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            cats.forEach { c ->
                val isSel = c.id == sel?.id
                Column(
                    Modifier.width(88.dp).clip(RoundedCornerShape(18.dp)).background(if (isSel) Peach else Color.White)
                        .border(if (isSel) 2.dp else 0.dp, if (isSel) Orange else Color.Transparent, RoundedCornerShape(18.dp))
                        .clickable { vm.select(c.id) }.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Avatar(c, 56)
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f, false))
                        GenderMark(c.gender)
                    }
                }
            }
            Column(
                Modifier.width(88.dp).clip(RoundedCornerShape(18.dp)).background(Peach).clickable { adding = true }.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(56.dp), Alignment.Center) { Icon(Icons.Default.Add, null, tint = Orange, modifier = Modifier.size(32.dp)) }
                Text("Tambah", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        val c = sel
        if (c == null) NoCat(vm) else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Filled.Restaurant, "Jadual Makan", "Masa & log", Modifier.weight(1f)) { go("feeding") }
                Tile(Icons.Filled.MonitorWeight, "Berat", "Timbang & graf", Modifier.weight(1f)) { go("weight") }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Filled.Vaccines, "Vet", "Peringatan", Modifier.weight(1f)) { go("vet") }
                Tile(Icons.Filled.Pets, "Profil", "Info ${c.name}", Modifier.weight(1f)) { go("cat") }
            }
            SectionTitle("Kalendar ${c.name}")
            CatCalendar(c, feeds, weights, vets)
        }
        Spacer(Modifier.height(24.dp))
    }
    if (adding) CatDialog(vm, null, { adding = false }) { vm.add(it); adding = false }
}

@Composable
private fun Tile(icon: ImageVector, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Card2(modifier, TealLight, onClick) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Teal, modifier = Modifier.size(30.dp))
            Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Text(sub, fontSize = 12.sp)
        }
    }
}

// ---------- Senarai & profil kucing ----------

@Composable
fun CatsScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val cats by vm.cats.collectAsStateWithLifecycle(emptyList())
    var adding by remember { mutableStateOf(false) }
    Column {
        TopBar("Kucing Aku", null)
        Box(Modifier.padding(horizontal = 16.dp)) { PrimaryButton("Tambah Kucing", { Icon(Icons.Default.Add, null) }) { adding = true } }
        if (cats.isEmpty()) Empty("Sunyi je kat sini. Tambah kucing pertama kau! \uD83D\uDC31") else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cats, key = { it.id }) { c ->
                Card2(Modifier.fillMaxWidth(), onClick = { onOpen(c.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(c, 52); Spacer(Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(c.name, fontWeight = FontWeight.Bold); Spacer(Modifier.width(6.dp)); GenderMark(c.gender) }
                            val info = listOfNotNull(c.birthDateMillis?.let(::ageText), c.breed.ifBlank { null }).joinToString(" · ")
                            if (info.isNotBlank()) Text(info, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
    if (adding) CatDialog(vm, null, { adding = false }) { vm.add(it); adding = false }
}

@Composable
fun CatDetailScreen(vm: AppViewModel, onBack: () -> Unit, go: (String) -> Unit) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val feed by vm.selFeedings.collectAsStateWithLifecycle(emptyList())
    val schedules by vm.selSchedules.collectAsStateWithLifecycle(emptyList())
    val weights by vm.selWeights.collectAsStateWithLifecycle(emptyList())
    val vets by vm.selVets.collectAsStateWithLifecycle(emptyList())
    var tab by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val c = cat
    Column {
        TopBar(c?.name ?: "", onBack) {
            IconButton({ editing = true }) { Icon(Icons.Default.Edit, "Edit") }
            IconButton({ confirm = true }) { Icon(Icons.Default.Delete, "Padam kucing") }
        }
        if (c == null) { NoCat(vm); return@Column }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(c, 84); Spacer(Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold); Spacer(Modifier.width(6.dp)); GenderMark(c.gender)
                    }
                    c.birthDateMillis?.let { Text(ageText(it)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        weights.lastOrNull()?.let { Chip("%.1f kg".format(it.kg)) }
                        if (c.breed.isNotBlank()) Chip(c.breed)
                    }
                }
            }
        }
        TabRow(tab, containerColor = Color.Transparent, contentColor = Orange, modifier = Modifier.padding(top = 12.dp)) {
            listOf("Ringkasan", "Rekod", "Peringatan").forEachIndexed { i, t ->
                Tab(tab == i, { tab = i }, text = { Text(t) })
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (tab) {
                0 -> {
                    val active = schedules.filter { it.enabled }
                    SummaryRow(Icons.Filled.Restaurant, "Jadual Makan",
                        if (active.isEmpty()) "Belum set lagi" else "${active.size} kali sehari · " + active.joinToString(", ") { "%02d:%02d".format(it.hour, it.minute) }) { go("feeding") }
                    SummaryRow(Icons.Filled.MonitorWeight, "Berat Terkini", weights.lastOrNull()?.let { "%.1f kg (${fmtDate(it.timeMillis)})".format(it.kg) } ?: "Belum ada") { go("weight") }
                    val next = vets.filter { !it.done && it.nextDueMillis != null }.minByOrNull { it.nextDueMillis!! }
                    SummaryRow(Icons.Filled.Vaccines, "Peringatan Vet", next?.let { "${it.title} · ${fmtDate(it.nextDueMillis!!)}" } ?: "Takde") { go("vet") }
                }
                1 -> {
                    if (feed.isEmpty() && weights.isEmpty()) Empty("Belum ada rekod lagi.")
                    weights.reversed().forEach { Card2(Modifier.fillMaxWidth()) { Text("⚖️ %.2f kg · ${fmtDate(it.timeMillis)}".format(it.kg)) } }
                    feed.forEach { Card2(Modifier.fillMaxWidth()) { Text("\uD83C\uDF7D️ ${it.food}${it.amountGrams?.let { g -> " · $g g" } ?: ""} · ${fmtDateTime(it.timeMillis)}") } }
                }
                else -> {
                    if (vets.isEmpty()) Empty("Takde peringatan lagi.")
                    vets.forEach { Card2(Modifier.fillMaxWidth()) { Text(it.title, fontWeight = FontWeight.SemiBold); it.nextDueMillis?.let { d -> Text(fmtDate(d), fontSize = 13.sp) } } }
                }
            }
        }
    }
    if (editing && c != null) CatDialog(vm, c, { editing = false }) { vm.update(it); editing = false }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Padam ${c?.name}?") },
        text = { Text("Semua rekod dia akan hilang terus, tak boleh undo tau.") },
        confirmButton = { TextButton({ c?.let { vm.remove(it) }; confirm = false; onBack() }) { Text("Padam") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Tak jadi") } },
    )
}

@Composable
private fun Chip(text: String) = Text(
    text, fontSize = 12.sp,
    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(TealLight).padding(horizontal = 8.dp, vertical = 3.dp),
)

@Composable
private fun SummaryRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) = Card2(Modifier.fillMaxWidth(), onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(icon, null, tint = Orange) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Bold); Text(sub, fontSize = 13.sp) }
        Icon(Icons.Default.ChevronRight, null)
    }
}

// ---------- Jadual & log makan ----------

@Composable
fun FeedingScreen(vm: AppViewModel, onBack: () -> Unit) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val schedules by vm.selSchedules.collectAsStateWithLifecycle(emptyList())
    val logs by vm.selFeedings.collectAsStateWithLifecycle(emptyList())
    var addSchedule by remember { mutableStateOf(false) }
    var addLog by remember { mutableStateOf(false) }
    val c = cat
    Column(Modifier.verticalScroll(rememberScrollState())) {
        TopBar("Jadual Makan", onBack)
        CatSwitcher(vm)
        if (c == null) { NoCat(vm); return@Column }
        Column(Modifier.padding(horizontal = 16.dp)) {
            SectionTitle("Waktu Makan")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (schedules.isEmpty()) Text("Belum ada jadual. Set masa makan, nanti kami ingatkan \uD83C\uDF7D️", fontSize = 13.sp)
                schedules.forEach { s ->
                    Card2(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(Icons.Filled.Restaurant, null, tint = Orange) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("%02d:%02d".format(s.hour, s.minute), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(s.label + (s.grams?.let { " · ±$it g" } ?: ""), fontSize = 13.sp)
                            }
                            IconButton({ vm.add(FeedingLog(catId = c.id, timeMillis = System.currentTimeMillis(), food = s.label, amountGrams = s.grams)) }) {
                                Icon(Icons.Default.CheckCircle, "Dah bagi makan", tint = Teal)
                            }
                            Switch(s.enabled, { vm.toggle(s, it) }, colors = SwitchDefaults.colors(checkedTrackColor = Orange))
                            IconButton({ vm.remove(s) }) { Icon(Icons.Default.Delete, "Padam") }
                        }
                    }
                }
                OutlinedButton({ addSchedule = true }, Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Tambah Jadual")
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Log Makan", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton({ addLog = true }) { Icon(Icons.Default.Add, null); Text("Catat") }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                if (logs.isEmpty()) Text("Belum ada log. Tekan ✔ atau Catat lepas bagi makan.", fontSize = 13.sp)
                logs.take(40).forEach { f ->
                    Card2(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = Teal); Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.food + (f.amountGrams?.let { " · $it g" } ?: ""), fontWeight = FontWeight.SemiBold)
                                Text(fmtDateTime(f.timeMillis), fontSize = 13.sp)
                            }
                            IconButton({ vm.remove(f) }) { Icon(Icons.Default.Delete, "Padam") }
                        }
                    }
                }
            }
        }
    }
    if (addSchedule && c != null) ScheduleDialog({ addSchedule = false }) { h, m, label, g ->
        vm.add(FeedingSchedule(catId = c.id, hour = h, minute = m, label = label, grams = g)); addSchedule = false
    }
    if (addLog && c != null) FormDialog("Catat makan", listOf("Makanan", "Jumlah gram (pilihan)"), listOf(KeyboardType.Text, KeyboardType.Number), { addLog = false }) { v ->
        if (v[0].isNotBlank()) vm.add(FeedingLog(catId = c.id, timeMillis = System.currentTimeMillis(), food = v[0].trim(), amountGrams = v[1].toIntOrNull()))
        addLog = false
    }
}

// ---------- Berat ----------

@Composable
fun WeightScreen(vm: AppViewModel, onBack: () -> Unit) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val items by vm.selWeights.collectAsStateWithLifecycle(emptyList())
    var dialog by remember { mutableStateOf(false) }
    val c = cat
    Column(Modifier.verticalScroll(rememberScrollState())) {
        TopBar("Berat", onBack)
        CatSwitcher(vm)
        if (c == null) { NoCat(vm); return@Column }
        Card2(Modifier.padding(16.dp).fillMaxWidth()) {
            Text("Berat Terkini", fontSize = 13.sp)
            Text(items.lastOrNull()?.let { "%.1f kg".format(it.kg) } ?: "-", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            if (items.size >= 2) {
                val d = items.last().kg - items[items.size - 2].kg
                Text("${if (d >= 0) "↑ +" else "↓ "}${"%.1f".format(d)} kg dari timbangan lepas", color = if (d >= 0) Teal else Color(0xFFC0392B), fontSize = 13.sp)
                WeightChart(items.map { it.kg }, Modifier.fillMaxWidth().height(150.dp).padding(top = 12.dp))
            }
        }
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Sejarah Berat", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton({ dialog = true }) { Icon(Icons.Default.Add, null); Text("Tambah") }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (items.isEmpty()) Text("Belum timbang lagi. Jom catat yang pertama!", fontSize = 13.sp)
            items.reversed().forEach { w ->
                Card2(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtDate(w.timeMillis), Modifier.weight(1f))
                        Text("%.2f kg".format(w.kg), fontWeight = FontWeight.SemiBold)
                        IconButton({ vm.remove(w) }) { Icon(Icons.Default.Delete, "Padam") }
                    }
                }
            }
        }
    }
    if (dialog && c != null) FormDialog("Catat berat", listOf("Berat (kg)"), listOf(KeyboardType.Decimal), { dialog = false }) { v ->
        v[0].replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { vm.add(WeightLog(catId = c.id, timeMillis = System.currentTimeMillis(), kg = it)) }
        dialog = false
    }
}

@Composable
fun WeightChart(values: List<Double>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val lo = values.min(); val hi = values.max()
        val span = (hi - lo).takeIf { it > 0.0 } ?: 1.0
        val pts = values.mapIndexed { i, v -> Offset(size.width * i / (values.size - 1), (size.height * (1 - (v - lo) / span)).toFloat()) }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, Orange, style = Stroke(width = 5f))
        pts.forEach { drawCircle(Orange, 8f, it) }
    }
}

// ---------- Peringatan vet ----------

@Composable
fun VetScreen(vm: AppViewModel, onBack: (() -> Unit)?, onFeeding: (() -> Unit)? = null) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val items by vm.selVets.collectAsStateWithLifecycle(emptyList())
    var tab by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf(false) }
    val c = cat
    Column {
        TopBar("Peringatan Vet", onBack) {
            onFeeding?.let { TextButton(it) { Text("Jadual Makan") } }
        }
        CatSwitcher(vm)
        if (c == null) { NoCat(vm); return@Column }
        Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Peach).padding(4.dp)) {
            listOf("Akan Datang", "Dah Siap").forEachIndexed { i, t ->
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (tab == i) Color.White else Color.Transparent)
                        .clickable { tab = i }.padding(10.dp),
                    Alignment.Center,
                ) { Text(t, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, color = if (tab == i) Orange else Brown) }
            }
        }
        val list = if (tab == 0) items.filter { !it.done && it.nextDueMillis != null }.sortedBy { it.nextDueMillis }
        else items.filter { it.done || it.nextDueMillis == null }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (list.isEmpty()) item { Empty(if (tab == 0) "Takde peringatan lagi. Rilek je \uD83D\uDE0C" else "Belum ada yang siap lagi.") }
            items(list, key = { it.id }) { v ->
                Card2(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(Icons.Filled.Vaccines, null, tint = Orange) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.title, fontWeight = FontWeight.Bold)
                            Text(fmtDate(v.nextDueMillis ?: v.dateMillis), fontSize = 13.sp)
                            if (v.notes.isNotBlank()) Text(v.notes, fontSize = 12.sp)
                            val due = v.nextDueMillis
                            if (!v.done && due != null) {
                                val late = daysUntil(due) < 0
                                Text(dueLabel(due), fontSize = 12.sp, color = if (late) Color(0xFFC0392B) else Teal,
                                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(if (late) Color(0xFFFBE0DC) else TealLight).padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                        if (v.nextDueMillis != null) IconButton({ vm.setDone(v, !v.done) }) {
                            Icon(if (v.done) Icons.Default.Undo else Icons.Default.CheckCircle, if (v.done) "Buka balik" else "Tandakan siap", tint = Teal)
                        }
                        IconButton({ vm.remove(v) }) { Icon(Icons.Default.Delete, "Padam") }
                    }
                }
            }
        }
        Box(Modifier.padding(16.dp)) { PrimaryButton("Tambah Peringatan", { Icon(Icons.Default.Add, null) }) { dialog = true } }
    }
    if (dialog && c != null) VetDialog({ dialog = false }) { title, notes, due ->
        vm.add(VetRecord(catId = c.id, title = title, dateMillis = System.currentTimeMillis(), nextDueMillis = due, notes = notes))
        dialog = false
    }
}

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val mode by vm.mode.collectAsStateWithLifecycle()
    val notSeenDays by vm.notSeenDays.collectAsStateWithLifecycle(14)
    Column {
        TopBar("Profil", null)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Card2(Modifier.fillMaxWidth()) {
                Text("KucingKita v0.5.0", fontWeight = FontWeight.Bold)
                Text("Semua data duduk dalam phone kau je. Takde server, takde stalking \uD83D\uDE0E", fontSize = 13.sp)
            }
            if (mode == Mode.STRAY) {
                Card2(Modifier.fillMaxWidth()) {
                    Text("Tetapan kucing jalanan", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Anggap \"dah lama tak nampak\" selepas:", fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                        listOf(7, 14, 30).forEach { d ->
                            FilterPill("$d hari", notSeenDays == d) { vm.setNotSeenDays(d) }
                        }
                    }
                }
                Card2(Modifier.fillMaxWidth(), TealLight) {
                    Text("Privasi & peta", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "• GPS dibaca sekali je bila kau tekan butang — tiada tracking di belakang.\n" +
                            "• Lokasi kucing disimpan dalam phone, tak dihantar ke server mana-mana.\n" +
                            "• Peta guna jubin OpenStreetMap, jadi bila peta dibuka, telefon akan minta gambar peta dari internet.\n" +
                            "• Navigasi ke spot guna app Waze / Google Maps kalau ada.",
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
