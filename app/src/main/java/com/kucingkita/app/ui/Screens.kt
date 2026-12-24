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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kucingkita.app.BuildConfig
import com.kucingkita.app.data.*

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

/** Same five tabs in the same order for both modes; only the mode-owned destinations differ. */
private fun navTabsFor(mode: Mode): List<NavTab> = if (mode == Mode.STRAY) listOf(
    NavTab("home", "Beranda", Icons.Filled.Home),
    NavTab("straycats", "Kucing", Icons.Filled.Pets),
    NavTab("spots", "Spot", Icons.Filled.Place),
    NavTab("strayreminders", "Peringatan", Icons.Filled.Notifications),
    NavTab("profile", "Profil", Icons.Filled.Person),
) else listOf(
    NavTab("home", "Beranda", Icons.Filled.Home),
    NavTab("cats", "Kucing", Icons.Filled.Pets),
    NavTab("spots", "Spot", Icons.Filled.Place),
    NavTab("reminders", "Peringatan", Icons.Filled.Notifications),
    NavTab("profile", "Profil", Icons.Filled.Person),
)

/**
 * Bar bawah yang membesar bila teks sistem dibesarkan. Label boleh balut
 * dua baris; tinggi bar ikut kandungan supaya tiada label terpotong pada 2x.
 */
@Composable
private fun KucingKitaBottomBar(current: String?, tabs: List<NavTab>, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(CardCream).navigationBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        tabs.forEach { t ->
            val selected = current == t.route
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .selectable(selected = selected, role = Role.Tab) { onSelect(t.route) }
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .background(if (selected) Peach else Color.Transparent)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                ) {
                    Icon(t.icon, null, tint = if (selected) ActionOrange else Brown, modifier = Modifier.size(24.dp))
                }
                Text(
                    t.label, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 2,
                    textAlign = TextAlign.Center, softWrap = true,
                    color = if (selected) ActionOrange else Brown,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
fun KucingKitaApp(
    startRoute: String? = null,
    startCatId: Long? = null,
    startSpotId: Long? = null,
    onStartConsumed: () -> Unit = {},
    startupTitle: String? = null,
    startupMessage: String? = null,
    onStartupConsumed: () -> Unit = {},
) {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val mode by vm.mode.collectAsStateWithLifecycle()
    val navTabs = navTabsFor(mode)
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(startRoute, startCatId, startSpotId) {
        val target = startRoute ?: return@LaunchedEffect
        startCatId?.let { vm.select(it) }
        startSpotId?.let { vm.selectSpot(it) }
        val strayRoutes = setOf("straycats", "stray", "spots", "spot", "map", "sightings", "tnr", "strayreminders")
        vm.setMode(if (target in strayRoutes) Mode.STRAY else Mode.OWNED)
        nav.navigate(target) { launchSingleTop = true }
        onStartConsumed()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            if (navTabs.any { it.route == route }) {
                KucingKitaBottomBar(route, navTabs) { r ->
                    nav.navigate(r) { popUpTo("home"); launchSingleTop = true }
                }
            }
        },
    ) { pad ->
        CompositionLocalProvider(LocalSnackbarHostState provides snackbarHost) {
            NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
                composable("home") { HomeScreen(vm, nav::navigate) }
                composable("cats") { CatsScreen(vm) { id -> vm.select(id); nav.navigate("cat") } }
                composable("reminders") { VetScreen(vm, null) { nav.navigate("feeding") } }
                composable("profile") { ProfileScreen(vm) }
                composable("cat") { CatDetailScreen(vm, onBack = { nav.popBackStack() }, go = nav::navigate) }
                composable("feeding") { FeedingScreen(vm, onBack = { nav.popBackStack() }, onSeeAll = { nav.navigate("history/ownedfeed") }) }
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
                composable("history/{kind}") { entry ->
                    HistoryScreen(vm, entry.arguments?.getString("kind").orEmpty()) { nav.popBackStack() }
                }
            }
        }
    }
    if (startupTitle != null && startupMessage != null) {
        FormDialogFrame(
            title = startupTitle,
            onDismiss = onStartupConsumed,
            onConfirm = onStartupConsumed,
            confirmLabel = "OK",
            dismissLabel = null,
            content = { Text(startupMessage) },
        )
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
    var adding by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Peach).border(1.dp, Hairline, RoundedCornerShape(20.dp)).padding(20.dp),
        ) {
            Column {
                Text("Jaga kucing korang,\nmakin senang", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp)
                Text("Rekod makan, berat dan vet dalam satu tempat.", fontSize = 13.sp, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
            }
        }
        SectionTitle("Kucingku", "Semua") { go("cats") }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            cats.forEach { c ->
                val isSel = c.id == sel?.id
                Column(
                    Modifier.width(88.dp).clip(RoundedCornerShape(16.dp)).background(if (isSel) Peach else CardCream)
                        .border(1.dp, if (isSel) ActionOrange else Hairline, RoundedCornerShape(16.dp))
                        .clickable { vm.select(c.id) }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Avatar(c, 56)
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, modifier = Modifier.weight(1f, false))
                        GenderMark(c.gender)
                    }
                }
            }
            Column(
                Modifier.width(88.dp).clip(RoundedCornerShape(16.dp)).background(Peach).clickable { adding = true }.padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(56.dp), Alignment.Center) { Icon(Icons.Default.Add, null, tint = ActionOrange, modifier = Modifier.size(32.dp)) }
                Text("Tambah", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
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
            Icon(icon, null, tint = ActionTeal, modifier = Modifier.size(28.dp))
            Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            Text(sub, fontSize = 12.sp, color = TextMuted)
        }
    }
}

// ---------- Senarai & profil kucing ----------

@Composable
fun CatsScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val cats by vm.cats.collectAsStateWithLifecycle(emptyList())
    var adding by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = cats.filter { c ->
        query.isBlank() || c.name.contains(query, true) || c.breed.contains(query, true)
    }
    Column {
        TopBar("Kucing Aku", null) {
            IconButton({ adding = true }) { Icon(Icons.Default.Add, "Tambah kucing") }
        }
        OutlinedTextField(
            query, { query = it }, placeholder = { Text("Cari nama / ciri", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
        )
        if (cats.isEmpty()) Empty("Sunyi je kat sini. Tambah kucing pertama kau.")
        else if (filtered.isEmpty()) Empty("Takde kucing yang sepadan dengan carian ni.")
        else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(filtered, key = { it.id }) { c ->
                Card2(Modifier.fillMaxWidth(), onClick = { onOpen(c.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(c, 56); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(c.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Spacer(Modifier.width(8.dp)); GenderMark(c.gender)
                            }
                            Text(
                                "${c.breed.ifBlank { "Baka belum direkod" }} · ${c.birthDateMillis?.let(::ageText) ?: "Umur belum direkod"}",
                                fontSize = 13.sp, color = TextMuted,
                            )
                            Spacer(Modifier.height(4.dp))
                            StrayBadge(Neuter.label(c.neuterStatus), neuterTextColor(c.neuterStatus), neuterBgColor(c.neuterStatus))
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = TextMuted)
                    }
                }
            }
        }
    }
    if (adding) CatDialog(vm, null, { adding = false }) { vm.add(it); adding = false }
}

private fun neuterTextColor(status: Int): Color = when (status) {
    Neuter.DAH_NEUTER -> TextTeal
    Neuter.BELUM -> TextOrange
    else -> TextMuted
}

private fun neuterBgColor(status: Int): Color = when (status) {
    Neuter.DAH_NEUTER -> TealLight
    Neuter.BELUM -> Peach
    else -> Color(0xFFEFE6DC)
}

@Composable
fun CatDetailScreen(vm: AppViewModel, onBack: () -> Unit, go: (String) -> Unit) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val feed by vm.selFeedings.collectAsStateWithLifecycle(emptyList())
    val schedules by vm.selSchedules.collectAsStateWithLifecycle(emptyList())
    val weights by vm.selWeights.collectAsStateWithLifecycle(emptyList())
    val vets by vm.selVets.collectAsStateWithLifecycle(emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var menu by rememberSaveable { mutableStateOf(false) }
    val c = cat
    Column {
        TopBar(c?.name ?: "", onBack) {
            IconButton({ editing = true }) { Icon(Icons.Default.Edit, "Edit") }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Lain-lain") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Padam kucing") }, { confirm = true; menu = false })
                }
            }
        }
        if (c == null) { NoCat(vm); return@Column }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(c, 84); Spacer(Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, fontSize = 22.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.width(8.dp)); GenderMark(c.gender)
                    }
                    c.birthDateMillis?.let { Text(ageText(it)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        weights.lastOrNull()?.let { Chip("%.1f kg".format(it.kg)) }
                        if (c.breed.isNotBlank()) Chip(c.breed)
                    }
                }
            }
        }
        TabRow(tab, containerColor = Color.Transparent, contentColor = ActionOrange, modifier = Modifier.padding(top = 12.dp)) {
            listOf("Ringkasan", "Rekod", "Peringatan").forEachIndexed { i, t ->
                Tab(tab == i, { tab = i }, text = { Text(t) })
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                0 -> {
                    Card2(Modifier.fillMaxWidth()) { InfoRow("Status neuter", Neuter.label(c.neuterStatus)) }
                    val active = schedules.filter { it.enabled }
                    SummaryRow(Icons.Filled.Restaurant, "Jadual Makan",
                        if (active.isEmpty()) "Belum set lagi" else "${active.size} kali sehari · " + active.joinToString(", ") { "%02d:%02d".format(it.hour, it.minute) }) { go("feeding") }
                    SummaryRow(Icons.Filled.MonitorWeight, "Berat Terkini", weights.lastOrNull()?.let { "%.1f kg (${fmtDate(it.timeMillis)})".format(it.kg) } ?: "Belum ada") { go("weight") }
                    val next = vets.filter { !it.done && it.nextDueMillis != null }.minByOrNull { it.nextDueMillis!! }
                    SummaryRow(Icons.Filled.Vaccines, "Peringatan Vet", next?.let { v ->
                        val due = v.nextDueMillis!!
                        val d = daysUntil(due)
                        "${v.title} · ${fmtDate(due)}" + if (d in 0..30) " · lagi $d hari" else ""
                    } ?: "Takde") { go("vet") }
                }
                1 -> {
                    if (feed.isEmpty() && weights.isEmpty()) Empty("Belum ada rekod lagi.")
                    weights.reversed().forEach { Card2(Modifier.fillMaxWidth()) { Text("Berat %.1f kg · ${fmtDate(it.timeMillis)}".format(it.kg)) } }
                    feed.forEach { Card2(Modifier.fillMaxWidth()) { Text("Makan: ${it.food}${it.amountGrams?.let { g -> " · $g g" } ?: ""} · ${fmtDateTime(it.timeMillis)}") } }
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
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(icon, null, tint = TextOrange) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Text(sub, fontSize = 13.sp, color = TextMuted) }
        Icon(Icons.Default.ChevronRight, null, tint = TextMuted)
    }
}

// ---------- Jadual & log makan ----------

@Composable
fun FeedingScreen(vm: AppViewModel, onBack: () -> Unit, onSeeAll: () -> Unit = {}) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val schedules by vm.selSchedules.collectAsStateWithLifecycle(emptyList())
    val logs by vm.selFeedings.collectAsStateWithLifecycle(emptyList())
    var addSchedule by rememberSaveable { mutableStateOf(false) }
    var addLog by rememberSaveable { mutableStateOf(false) }
    val guard = rememberDeleteGuard()
    val c = cat
    Column(Modifier.verticalScroll(rememberScrollState())) {
        TopBar("Jadual Makan", onBack)
        CatSwitcher(vm)
        if (c == null) { NoCat(vm); return@Column }
        Column(Modifier.padding(horizontal = 16.dp)) {
            SectionTitle("Waktu Makan")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (schedules.isEmpty()) Text("Belum ada jadual. Set masa makan, nanti kami ingatkan.", fontSize = 13.sp, color = TextMuted)
                schedules.forEach { s ->
                    Card2(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(Icons.Filled.Restaurant, null, tint = TextOrange) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("%02d:%02d".format(s.hour, s.minute), fontWeight = FontWeight.SemiBold, fontSize = 18.sp, style = TabularNums)
                                Text(s.label + (s.grams?.let { " · ±$it g" } ?: ""), fontSize = 13.sp, color = TextMuted)
                            }
                            IconButton({ vm.add(FeedingLog(catId = c.id, timeMillis = System.currentTimeMillis(), food = s.label, amountGrams = s.grams)) }) {
                                Icon(Icons.Default.CheckCircle, "Dah bagi makan", tint = ActionTeal)
                            }
                            Switch(s.enabled, { vm.toggle(s, it) }, colors = SwitchDefaults.colors(checkedTrackColor = ActionTeal))
                            IconButton({
                                guard.ask(DeletePrompt(
                                    title = "Padam jadual?",
                                    message = "Jadual ${"%02d:%02d".format(s.hour, s.minute)} akan dibuang dan peringatannya berhenti.",
                                    label = "Jadual",
                                    onDelete = { vm.remove(s) },
                                    undo = { vm.add(s) },
                                ))
                            }) { Icon(Icons.Default.Delete, "Padam") }
                        }
                    }
                }
                OutlinedButton({ addSchedule = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Tambah Jadual")
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Log Makan", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onSeeAll) { Text("Lihat semua", color = ActionTeal, fontSize = 13.sp) }
                TextButton({ addLog = true }) { Icon(Icons.Default.Add, null); Text("Catat") }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                if (logs.isEmpty()) Text("Belum ada log. Tekan butang tanda atau Catat lepas bagi makan.", fontSize = 13.sp, color = TextMuted)
                logs.take(40).forEach { f ->
                    Card2(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = ActionTeal); Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.food + (f.amountGrams?.let { " · $it g" } ?: ""), fontWeight = FontWeight.SemiBold)
                                Text(fmtDateTime(f.timeMillis), fontSize = 13.sp, color = TextMuted)
                                scheduleSourceText(f.timeMillis, schedules.map { it.hour to it.minute })?.let {
                                    Text(it, fontSize = 11.sp, color = TextTeal)
                                }
                            }
                            IconButton({
                                guard.ask(DeletePrompt(
                                    title = "Padam log makan?",
                                    message = "Log ini akan hilang. Kau boleh undo sejurus selepas ini.",
                                    label = "Log makan",
                                    onDelete = { vm.remove(f) },
                                    undo = { vm.add(f) },
                                ))
                            }) { Icon(Icons.Default.Delete, "Padam") }
                        }
                    }
                }
            }
        }
    }
    DeleteGuard(guard)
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
    var dialog by rememberSaveable { mutableStateOf(false) }
    val guard = rememberDeleteGuard()
    val c = cat
    Column(Modifier.verticalScroll(rememberScrollState())) {
        TopBar("Berat", onBack)
        CatSwitcher(vm)
        if (c == null) { NoCat(vm); return@Column }
        Card2(Modifier.padding(16.dp).fillMaxWidth()) {
            Text("Berat Terkini", fontSize = 13.sp, color = TextMuted)
            Text(items.lastOrNull()?.let { "%.1f kg".format(it.kg) } ?: "-", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, style = TabularNums)
            if (items.size >= 2) {
                val d = items.last().kg - items[items.size - 2].kg
                Text("${if (d >= 0) "↑ +" else "↓ "}${"%.1f".format(d)} kg dari timbangan lepas", color = if (d >= 0) TextTeal else LateText, fontSize = 13.sp)
                WeightChart(items.map { it.kg }, Modifier.fillMaxWidth().height(152.dp).padding(top = 12.dp))
            }
        }
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Sejarah Berat", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton({ dialog = true }) { Icon(Icons.Default.Add, null); Text("Tambah") }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (items.isEmpty()) Text("Belum timbang lagi. Jom catat yang pertama.", fontSize = 13.sp, color = TextMuted)
            items.reversed().forEach { w ->
                Card2(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtDate(w.timeMillis), Modifier.weight(1f))
                        Text("%.1f kg".format(w.kg), fontWeight = FontWeight.SemiBold, style = TabularNums)
                        IconButton({
                            guard.ask(DeletePrompt(
                                title = "Padam rekod berat?",
                                message = "Rekod ${"%.1f kg".format(w.kg)} pada ${fmtDate(w.timeMillis)} akan dibuang.",
                                label = "Rekod berat",
                                onDelete = { vm.remove(w) },
                                undo = { vm.add(w) },
                            ))
                        }) { Icon(Icons.Default.Delete, "Padam") }
                    }
                }
            }
        }
    }
    DeleteGuard(guard)
    if (dialog && c != null) FormDialog("Catat berat", listOf("Berat (kg)"), listOf(KeyboardType.Decimal), { dialog = false }) { v ->
        v[0].replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { vm.add(WeightLog(catId = c.id, timeMillis = System.currentTimeMillis(), kg = it)) }
        dialog = false
    }
}

@Composable
fun WeightChart(values: List<Double>, modifier: Modifier = Modifier) {
    if (values.size < 2) return
    Canvas(modifier) {
        repeat(3) { i ->
            val y = size.height * i / 2f
            drawLine(Hairline, Offset(0f, y), Offset(size.width, y), 1f)
        }
        val lo = values.min(); val hi = values.max()
        val span = (hi - lo).takeIf { it > 0.0 } ?: 1.0
        val pts = values.mapIndexed { i, v -> Offset(size.width * i / (values.size - 1), (size.height * (1 - (v - lo) / span)).toFloat()) }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, ActionTeal, style = Stroke(width = 4f))
        pts.forEach { drawCircle(ActionTeal, 5f, it) }
    }
}

// ---------- Peringatan vet ----------

@Composable
fun VetScreen(vm: AppViewModel, onBack: (() -> Unit)?, onFeeding: (() -> Unit)? = null) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val items by vm.selVets.collectAsStateWithLifecycle(emptyList())
    val anySchedule by vm.anySchedule.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var dialog by rememberSaveable { mutableStateOf(false) }
    val guard = rememberDeleteGuard()
    val c = cat
    Column {
        TopBar("Peringatan Vet", onBack) {
            onFeeding?.let { TextButton(it) { Text("Jadual Makan") } }
        }
        CatSwitcher(vm)
        NotificationsOffBanner(anySchedule, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        if (c == null) { NoCat(vm); return@Column }
        Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Peach).padding(4.dp).height(IntrinsicSize.Min)) {
            listOf("Akan Datang", "Dah Siap").forEachIndexed { i, t ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (tab == i) CardCream else Color.Transparent)
                        .selectable(selected = tab == i, role = Role.Tab) { tab = i },
                    Alignment.Center,
                ) {
                    Text(
                        t, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (tab == i) ActionOrange else Brown,
                    )
                }
            }
        }
        val list = if (tab == 0) items.filter { !it.done && it.nextDueMillis != null }.sortedBy { it.nextDueMillis }
        else items.filter { it.done || it.nextDueMillis == null }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (list.isEmpty()) item { Empty(if (tab == 0) "Takde peringatan lagi. Rilek je." else "Belum ada yang siap lagi.") }
            items(list, key = { it.id }) { v ->
                Card2(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(Icons.Filled.Vaccines, null, tint = TextOrange) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.title, fontWeight = FontWeight.SemiBold)
                            Text(fmtDate(v.nextDueMillis ?: v.dateMillis), fontSize = 13.sp, color = TextMuted)
                            if (v.notes.isNotBlank()) Text(v.notes, fontSize = 12.sp, color = TextMuted)
                            val due = v.nextDueMillis
                            if (!v.done && due != null) {
                                val late = daysUntil(due) < 0
                                Text(dueLabel(due), fontSize = 12.sp, color = if (late) LateText else TextTeal,
                                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(6.dp)).background(if (late) LateBg else TealLight).padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        if (v.nextDueMillis != null) IconButton({ vm.setDone(v, !v.done) }) {
                            Icon(if (v.done) Icons.AutoMirrored.Filled.Undo else Icons.Default.CheckCircle, if (v.done) "Buka balik" else "Tandakan siap", tint = ActionTeal)
                        }
                        IconButton({
                            guard.ask(DeletePrompt(
                                title = "Padam peringatan?",
                                message = "${v.title} akan dibuang dari senarai. Rekod vet lain tak terjejas.",
                                label = "Peringatan",
                                onDelete = { vm.remove(v) },
                                undo = { vm.add(v) },
                            ))
                        }) { Icon(Icons.Default.Delete, "Padam") }
                    }
                }
            }
        }
        Box(Modifier.padding(16.dp)) { PrimaryButton("Tambah Peringatan", { Icon(Icons.Default.Add, null) }) { dialog = true } }
    }
    DeleteGuard(guard)
    if (dialog && c != null) VetDialog({ dialog = false }) { title, notes, due ->
        vm.add(VetRecord(catId = c.id, title = title, dateMillis = System.currentTimeMillis(), nextDueMillis = due, notes = notes))
        dialog = false
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(vm: AppViewModel) {
    val mode by vm.mode.collectAsStateWithLifecycle()
    val notSeenDays by vm.notSeenDays.collectAsStateWithLifecycle(14)
    val waterStaleDays by vm.waterStaleDays.collectAsStateWithLifecycle(DEFAULT_WATER_STALE_DAYS)
    val anySchedule by vm.anySchedule.collectAsStateWithLifecycle()
    Column(Modifier.verticalScroll(rememberScrollState())) {
        TopBar("Profil", null)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card2(Modifier.fillMaxWidth()) {
                Text("KucingKita v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.SemiBold)
                Text("Semua data duduk dalam app ni. Takde server KucingKita, takde stalking. Kalau backup Android hidup, Android boleh salin data app ke Google Drive kau sendiri.", fontSize = 13.sp, color = TextMuted)
            }
            BackupSection(vm)
            NotificationsOffBanner(anySchedule, Modifier.fillMaxWidth())
            if (mode == Mode.STRAY) {
                Card2(Modifier.fillMaxWidth()) {
                    Text("Tetapan kucing jalanan", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Anggap \"dah lama tak nampak\" selepas:", fontSize = 12.sp, color = TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        listOf(7, 14, 30).forEach { d ->
                            FilterPill("$d hari", notSeenDays == d) { vm.setNotSeenDays(d) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Peringatan air selepas berapa hari?", fontSize = 12.sp, color = TextMuted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        WATER_STALE_DAY_OPTIONS.forEach { d ->
                            FilterPill("$d hari", waterStaleDays == d) { vm.setWaterStaleDays(d) }
                        }
                    }
                }
                Card2(Modifier.fillMaxWidth(), TealLight) {
                    Text("Privasi & peta", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        "• GPS dibaca sekali je bila kau tekan butang — tiada tracking di belakang.\n" +
                            "• App ni tak hantar data ke server. Kalau backup Android hidup, Android boleh salin data app (rekod, lokasi, gambar) ke Google Drive kau sendiri.\n" +
                            "• Peta guna data OpenStreetMap melalui OpenFreeMap; bila peta dibuka, telefon minta data peta dari internet.\n" +
                            "• Navigasi ke spot guna app peta dalam telefon kau.",
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
