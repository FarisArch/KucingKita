package com.kucingkita.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kucingkita.app.data.*
import java.util.concurrent.TimeUnit

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Beranda", Icons.Filled.Home),
    Tab("cats", "Kucing", Icons.Filled.Pets),
    Tab("reminders", "Peringatan", Icons.Filled.Notifications),
    Tab("profile", "Profil", Icons.Filled.Person),
)

@Composable
fun KucingKitaApp() {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (tabs.any { it.route == route }) NavigationBar(containerColor = Color.White) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.navigate(t.route) { popUpTo("home"); launchSingleTop = true } },
                        icon = { Icon(t.icon, t.label) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Orange, selectedTextColor = Orange, indicatorColor = Peach),
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") { HomeScreen(vm, nav::navigate) }
            composable("cats") { CatsScreen(vm) { id -> vm.select(id); nav.navigate("cat") } }
            composable("reminders") { VetScreen(vm, null) }
            composable("profile") { ProfileScreen() }
            composable("cat") { CatDetailScreen(vm, onBack = { nav.popBackStack() }, go = nav::navigate) }
            composable("feeding") { FeedingScreen(vm) { nav.popBackStack() } }
            composable("weight") { WeightScreen(vm) { nav.popBackStack() } }
            composable("vet") { VetScreen(vm) { nav.popBackStack() } }
        }
    }
}

// ---------- shared pieces ----------

@Composable
private fun TopBar(title: String, onBack: (() -> Unit)?, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
        else Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action()
    }
}

@Composable
private fun Card2(modifier: Modifier = Modifier, color: Color = Color.White, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val m = modifier.clip(RoundedCornerShape(18.dp)).background(color)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    Column(m.padding(14.dp), content = content)
}

@Composable
private fun Avatar(name: String, size: Int = 56, selected: Boolean = false) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Peach)
            .let { if (selected) it.then(Modifier.background(Peach)) else it },
        Alignment.Center,
    ) { Text(name.take(1).uppercase(), fontSize = (size / 2.2).sp, fontWeight = FontWeight.Bold, color = Orange) }
}

@Composable
private fun SectionTitle(text: String, trailing: String? = null, onTrailing: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = Teal, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onTrailing))
    }
}

@Composable
private fun Empty(msg: String) = Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { Text(msg, textAlign = TextAlign.Center) }

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit) = Button(
    onClick, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Orange),
) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text(text, fontWeight = FontWeight.SemiBold) }

@Composable
private fun NoCat(onAdd: (() -> Unit)? = null) = Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("Belum ada kucing. Tambah kucing dahulu di Beranda.", textAlign = TextAlign.Center)
}

@Composable
private fun CatHeader(cat: Cat) = Row(
    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Avatar(cat.name, 36); Spacer(Modifier.width(10.dp)); Text(cat.name, fontWeight = FontWeight.SemiBold)
}

private fun daysUntil(ms: Long): Long = TimeUnit.MILLISECONDS.toDays(ms - System.currentTimeMillis()) + if (ms > System.currentTimeMillis()) 1 else 0

private fun dueLabel(ms: Long): String {
    val d = daysUntil(ms)
    return when {
        d < 0 -> "Lewat ${-d} hari"
        d == 0L -> "Hari ini"
        d < 60 -> "Dalam $d hari"
        else -> "Dalam ${d / 30} bulan"
    }
}

// ---------- Home ----------

@Composable
fun HomeScreen(vm: AppViewModel, go: (String) -> Unit) {
    val cats by vm.cats.collectAsStateWithLifecycle(emptyList())
    val sel by vm.selected.collectAsStateWithLifecycle()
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
            Column {
                Text("Jaga\nKucing Kita\nDengan\nLebih Mudah", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 26.sp)
            }
            Icon(Icons.Filled.Pets, null, tint = Orange.copy(alpha = 0.35f), modifier = Modifier.size(90.dp).align(Alignment.CenterEnd))
        }
        SectionTitle("Kucingku", "Lihat Semua") { go("cats") }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScrollCompat()) {
            cats.forEach { c ->
                val isSel = c.id == sel?.id
                Column(
                    Modifier.width(84.dp).clip(RoundedCornerShape(18.dp)).background(Color.White)
                        .let { if (isSel) it.then(Modifier.background(Peach)) else it }
                        .clickable { vm.select(c.id) }.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.clip(CircleShape).let { if (isSel) it.background(Orange).padding(3.dp) else it.padding(3.dp) }) { Avatar(c.name, 54) }
                    Text(c.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Column(
                Modifier.width(84.dp).clip(RoundedCornerShape(18.dp)).background(Peach).clickable { adding = true }.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(60.dp), Alignment.Center) { Icon(Icons.Default.Add, null, tint = Orange, modifier = Modifier.size(32.dp)) }
                Text("Tambah", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        if (sel == null) Empty("Tekan Tambah untuk mendaftar kucing pertama anda.") else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Filled.Restaurant, "Feeding", "Rekod makan", Modifier.weight(1f)) { go("feeding") }
                Tile(Icons.Filled.MonitorWeight, "Berat", "Rekod berat", Modifier.weight(1f)) { go("weight") }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Filled.Vaccines, "Vet", "Peringatan", Modifier.weight(1f)) { go("vet") }
                Tile(Icons.Filled.Pets, "Profil", "Maklumat kucing", Modifier.weight(1f)) { go("cat") }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    if (adding) FormDialog("Tambah kucing", listOf("Nama", "Baka (pilihan)"), onDismiss = { adding = false }) { v ->
        if (v[0].isNotBlank()) vm.add(Cat(name = v[0].trim(), breed = v[1].trim()))
        adding = false
    }
}

@Composable
private fun Modifier.horizontalScrollCompat() = this.then(Modifier.horizontalScroll(rememberScrollState()))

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

// ---------- Cats list & detail ----------

@Composable
fun CatsScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val cats by vm.cats.collectAsStateWithLifecycle(emptyList())
    var adding by remember { mutableStateOf(false) }
    Column {
        TopBar("Kucing Saya", null)
        Box(Modifier.padding(horizontal = 16.dp)) { PrimaryButton("Tambah Kucing") { adding = true } }
        if (cats.isEmpty()) Empty("Belum ada kucing.") else LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cats, key = { it.id }) { c ->
                Card2(Modifier.fillMaxWidth(), onClick = { onOpen(c.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(c.name, 48); Spacer(Modifier.width(12.dp))
                        Column { Text(c.name, fontWeight = FontWeight.Bold); if (c.breed.isNotBlank()) Text(c.breed, fontSize = 13.sp) }
                    }
                }
            }
        }
    }
    if (adding) FormDialog("Tambah kucing", listOf("Nama", "Baka (pilihan)"), onDismiss = { adding = false }) { v ->
        if (v[0].isNotBlank()) vm.add(Cat(name = v[0].trim(), breed = v[1].trim()))
        adding = false
    }
}

@Composable
fun CatDetailScreen(vm: AppViewModel, onBack: () -> Unit, go: (String) -> Unit) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val feed by vm.selFeedings.collectAsStateWithLifecycle(emptyList())
    val weights by vm.selWeights.collectAsStateWithLifecycle(emptyList())
    val vets by vm.selVets.collectAsStateWithLifecycle(emptyList())
    var tab by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val c = cat
    Column {
        TopBar(c?.name ?: "", onBack) { IconButton({ confirm = true }) { Icon(Icons.Default.Delete, "Padam kucing") } }
        if (c == null) { NoCat(); return@Column }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(c.name, 64); Spacer(Modifier.width(12.dp))
                Column {
                    Text(c.name, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    if (c.breed.isNotBlank()) Text(c.breed)
                }
            }
            weights.lastOrNull()?.let { Text("${"%.1f".format(it.kg)} kg", Modifier.padding(top = 8.dp), color = Teal, fontWeight = FontWeight.SemiBold) }
        }
        TabRow(tab, containerColor = Color.Transparent, contentColor = Orange, modifier = Modifier.padding(top = 8.dp)) {
            listOf("Ringkasan", "Rekod", "Peringatan").forEachIndexed { i, t ->
                androidx.compose.material3.Tab(tab == i, { tab = i }, text = { Text(t) })
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (tab) {
                0 -> {
                    SummaryRow(Icons.Filled.Restaurant, "Makan Terakhir", feed.firstOrNull()?.let { "${it.food} · ${fmtDateTime(it.timeMillis)}" } ?: "Belum ada") { go("feeding") }
                    SummaryRow(Icons.Filled.MonitorWeight, "Berat Terkini", weights.lastOrNull()?.let { "%.1f kg (${fmtDate(it.timeMillis)})".format(it.kg) } ?: "Belum ada") { go("weight") }
                    val next = vets.filter { !it.done && it.nextDueMillis != null }.minByOrNull { it.nextDueMillis!! }
                    SummaryRow(Icons.Filled.Vaccines, "Peringatan Vet", next?.let { "${it.title} · ${fmtDate(it.nextDueMillis!!)}" } ?: "Tiada") { go("vet") }
                }
                1 -> {
                    if (feed.isEmpty() && weights.isEmpty()) Empty("Tiada rekod lagi.")
                    weights.reversed().forEach { Card2(Modifier.fillMaxWidth()) { Text("%.2f kg · ${fmtDate(it.timeMillis)}".format(it.kg)) } }
                    feed.forEach { Card2(Modifier.fillMaxWidth()) { Text("${it.food}${it.amountGrams?.let { g -> " · $g g" } ?: ""} · ${fmtDateTime(it.timeMillis)}") } }
                }
                else -> {
                    if (vets.isEmpty()) Empty("Tiada peringatan.")
                    vets.forEach { Card2(Modifier.fillMaxWidth()) { Text(it.title, fontWeight = FontWeight.SemiBold); it.nextDueMillis?.let { d -> Text(fmtDate(d), fontSize = 13.sp) } } }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Padam ${c?.name}?") },
        text = { Text("Semua rekod kucing ini akan dipadam.") },
        confirmButton = { TextButton({ c?.let { vm.remove(it) }; confirm = false; onBack() }) { Text("Padam") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Batal") } },
    )
}

@Composable
private fun SummaryRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) = Card2(Modifier.fillMaxWidth(), onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(icon, null, tint = Orange) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Bold); Text(sub, fontSize = 13.sp) }
        Icon(Icons.Default.ChevronRight, null)
    }
}

// ---------- Feeding ----------

@Composable
fun FeedingScreen(vm: AppViewModel, onBack: () -> Unit) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val items by vm.selFeedings.collectAsStateWithLifecycle(emptyList())
    var dialog by remember { mutableStateOf(false) }
    val c = cat
    Column {
        TopBar("Log Makan", onBack)
        if (c == null) { NoCat(); return@Column }
        CatHeader(c)
        Column(Modifier.padding(16.dp)) { PrimaryButton("Catat Makan") { dialog = true } }
        if (items.isEmpty()) Empty("Belum ada rekod makan.") else LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(items, key = { it.id }) { f ->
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
    if (dialog && c != null) FormDialog("Catat makan", listOf("Makanan", "Jumlah gram (pilihan)"), listOf(KeyboardType.Text, KeyboardType.Number), onDismiss = { dialog = false }) { v ->
        if (v[0].isNotBlank()) vm.add(FeedingLog(catId = c.id, timeMillis = System.currentTimeMillis(), food = v[0].trim(), amountGrams = v[1].toIntOrNull()))
        dialog = false
    }
}

// ---------- Weight ----------

@Composable
fun WeightScreen(vm: AppViewModel, onBack: () -> Unit) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val items by vm.selWeights.collectAsStateWithLifecycle(emptyList())
    var dialog by remember { mutableStateOf(false) }
    val c = cat
    Column(Modifier.verticalScroll(rememberScrollState())) {
        TopBar("Berat", onBack)
        if (c == null) { NoCat(); return@Column }
        CatHeader(c)
        Card2(Modifier.padding(16.dp).fillMaxWidth()) {
            val last = items.lastOrNull()
            Text("Berat Terkini", fontSize = 13.sp)
            Text(last?.let { "%.1f kg".format(it.kg) } ?: "-", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            if (items.size >= 2) {
                val d = items.last().kg - items[items.size - 2].kg
                Text("${if (d >= 0) "↑ +" else "↓ "}${"%.1f".format(d)} kg sejak rekod lepas", color = if (d >= 0) Teal else Color(0xFFC0392B), fontSize = 13.sp)
                WeightChart(items.map { it.kg }, Modifier.fillMaxWidth().height(150.dp).padding(top = 12.dp))
            }
        }
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Rekod Berat", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton({ dialog = true }) { Icon(Icons.Default.Add, null); Text("Tambah") }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (items.isEmpty()) Empty("Belum ada rekod berat.")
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
    if (dialog && c != null) FormDialog("Catat berat", listOf("Berat (kg)"), listOf(KeyboardType.Decimal), onDismiss = { dialog = false }) { v ->
        v[0].replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { vm.add(WeightLog(catId = c.id, timeMillis = System.currentTimeMillis(), kg = it)) }
        dialog = false
    }
}

@Composable
fun WeightChart(values: List<Double>, modifier: Modifier = Modifier) {
    val color = Orange
    Canvas(modifier) {
        val lo = values.min(); val hi = values.max()
        val span = (hi - lo).takeIf { it > 0.0 } ?: 1.0
        val pts = values.mapIndexed { i, v ->
            Offset(size.width * i / (values.size - 1), (size.height * (1 - (v - lo) / span)).toFloat())
        }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, color, style = Stroke(width = 5f))
        pts.forEach { drawCircle(color, 8f, it) }
    }
}

// ---------- Vet reminders ----------

@Composable
fun VetScreen(vm: AppViewModel, onBack: (() -> Unit)?) {
    val cat by vm.selected.collectAsStateWithLifecycle()
    val items by vm.selVets.collectAsStateWithLifecycle(emptyList())
    var tab by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf(false) }
    val c = cat
    Column {
        TopBar("Peringatan Vet", onBack)
        if (c == null) { NoCat(); return@Column }
        CatHeader(c)
        Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Peach).padding(4.dp)) {
            listOf("Akan Datang", "Selesai").forEachIndexed { i, t ->
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (tab == i) Color.White else Color.Transparent)
                        .clickable { tab = i }.padding(10.dp),
                    Alignment.Center,
                ) { Text(t, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal, color = if (tab == i) Orange else Brown) }
            }
        }
        val list = if (tab == 0) items.filter { !it.done && it.nextDueMillis != null }.sortedBy { it.nextDueMillis }
        else items.filter { it.done || it.nextDueMillis == null }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (list.isEmpty()) item { Empty(if (tab == 0) "Tiada peringatan akan datang." else "Tiada yang selesai.") }
            items(list, key = { it.id }) { v ->
                Card2(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Peach), Alignment.Center) { Icon(Icons.Filled.Vaccines, null, tint = Orange) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.title, fontWeight = FontWeight.Bold)
                            Text(fmtDate(v.nextDueMillis ?: v.dateMillis), fontSize = 13.sp)
                            if (v.notes.isNotBlank()) Text(v.notes, fontSize = 12.sp)
                            if (!v.done && v.nextDueMillis != null) {
                                val late = daysUntil(v.nextDueMillis) < 0
                                Text(dueLabel(v.nextDueMillis), fontSize = 12.sp, color = if (late) Color(0xFFC0392B) else Teal,
                                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(if (late) Color(0xFFFBE0DC) else TealLight).padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                        if (v.nextDueMillis != null) IconButton({ vm.setDone(v, !v.done) }) {
                            Icon(if (v.done) Icons.Default.Undo else Icons.Default.CheckCircle, if (v.done) "Buka semula" else "Tandakan selesai", tint = Teal)
                        }
                        IconButton({ vm.remove(v) }) { Icon(Icons.Default.Delete, "Padam") }
                    }
                }
            }
        }
        Box(Modifier.padding(16.dp)) { PrimaryButton("Tambah Peringatan") { dialog = true } }
    }
    if (dialog && c != null) VetDialog(onDismiss = { dialog = false }) { title, notes, due ->
        vm.add(VetRecord(catId = c.id, title = title, dateMillis = System.currentTimeMillis(), nextDueMillis = due, notes = notes))
        dialog = false
    }
}

@Composable
fun ProfileScreen() {
    Column {
        TopBar("Profil", null)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Card2(Modifier.fillMaxWidth()) {
                Text("KucingKita v0.2.0", fontWeight = FontWeight.Bold)
                Text("Semua data disimpan di telefon anda sahaja.", fontSize = 13.sp)
            }
        }
    }
}

// ---------- dialogs ----------

@Composable
fun FormDialog(
    title: String,
    labels: List<String>,
    keyboards: List<KeyboardType> = labels.map { KeyboardType.Text },
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val values = remember { mutableStateListOf(*Array(labels.size) { "" }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, l ->
                    OutlinedTextField(values[i], { values[i] = it }, label = { Text(l) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboards[i]))
                }
            }
        },
        confirmButton = { TextButton({ onSave(values.toList()) }) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VetDialog(onDismiss: () -> Unit, onSave: (String, String, Long?) -> Unit) {
    val types = listOf("Vaksin", "Rawatan Kutu", "Ubat Cacing", "Lawatan Vet", "Lain-lain")
    var type by remember { mutableStateOf(types[0]) }
    var name by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var due by remember { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Peringatan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { t -> FilterChip(type == t, { type = t }, label = { Text(t) }) }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Nama (cth. Vaksin FVRCP)") }, singleLine = true)
                OutlinedButton({ picking = true }) { Text(due?.let { "Tarikh: ${fmtDate(it)}" } ?: "Pilih tarikh") }
                OutlinedTextField(notes, { notes = it }, label = { Text("Nota (pilihan)") })
            }
        },
        confirmButton = { TextButton({ if (due != null) onSave(name.trim().ifBlank { type }, notes.trim(), due) }) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton({ due = state.selectedDateMillis; picking = false }) { Text("OK") } },
            dismissButton = { TextButton({ picking = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}
