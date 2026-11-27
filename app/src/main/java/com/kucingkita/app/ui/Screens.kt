package com.kucingkita.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.text.KeyboardOptions
import com.kucingkita.app.data.*

@Composable
fun KucingKitaApp() {
    val nav = rememberNavController()
    val vm: AppViewModel = viewModel()
    NavHost(nav, startDestination = "cats") {
        composable("cats") { CatListScreen(vm) { nav.navigate("cat/$it") } }
        composable("cat/{id}") { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull() ?: return@composable
            CatDetailScreen(vm, id, onBack = { nav.popBackStack() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatListScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val cats by vm.cats.collectAsStateWithLifecycle(emptyList())
    var adding by remember { mutableStateOf(false) }
    Scaffold(
        topBar = { TopAppBar(title = { Text("KucingKita") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) { Icon(Icons.Default.Add, "Add cat") }
        },
    ) { pad ->
        if (cats.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize(), Alignment.Center) { Text("No cats yet. Tap + to add one.") }
        } else LazyColumn(Modifier.padding(pad)) {
            items(cats, key = { it.id }) { c ->
                ListItem(
                    headlineContent = { Text(c.name) },
                    supportingContent = { if (c.breed.isNotBlank()) Text(c.breed) },
                    modifier = Modifier.clickable { onOpen(c.id) },
                )
                HorizontalDivider()
            }
        }
    }
    if (adding) FormDialog("Add cat", listOf("Name", "Breed (optional)"), onDismiss = { adding = false }) { v ->
        if (v[0].isNotBlank()) vm.add(Cat(name = v[0].trim(), breed = v[1].trim()))
        adding = false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatDetailScreen(vm: AppViewModel, id: Long, onBack: () -> Unit) {
    val cat by vm.cat(id).collectAsStateWithLifecycle(null)
    var tab by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val titles = listOf("Feeding", "Weight", "Vet")
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(cat?.name ?: "") },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { IconButton({ confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete cat") } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { dialog = true }) { Icon(Icons.Default.Add, "Add") }
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            TabRow(tab) { titles.forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) } }
            when (tab) {
                0 -> FeedingTab(vm, id)
                1 -> WeightTab(vm, id)
                else -> VetTab(vm, id)
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete ${cat?.name}?") },
        text = { Text("All records for this cat will be removed.") },
        confirmButton = { TextButton({ cat?.let { vm.remove(it) }; confirmDelete = false; onBack() }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } },
    )
    if (dialog) when (tab) {
        0 -> FormDialog("Log feeding", listOf("Food", "Amount in grams (optional)"), listOf(KeyboardType.Text, KeyboardType.Number),
            onDismiss = { dialog = false }) { v ->
            if (v[0].isNotBlank()) vm.add(FeedingLog(catId = id, timeMillis = System.currentTimeMillis(), food = v[0].trim(), amountGrams = v[1].toIntOrNull()))
            dialog = false
        }
        1 -> FormDialog("Log weight", listOf("Weight in kg"), listOf(KeyboardType.Decimal), onDismiss = { dialog = false }) { v ->
            v[0].replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let {
                vm.add(WeightLog(catId = id, timeMillis = System.currentTimeMillis(), kg = it))
            }
            dialog = false
        }
        else -> VetDialog(onDismiss = { dialog = false }) { title, notes, due ->
            vm.add(VetRecord(catId = id, title = title, dateMillis = System.currentTimeMillis(), nextDueMillis = due, notes = notes))
            dialog = false
        }
    }
}

@Composable
private fun FeedingTab(vm: AppViewModel, id: Long) {
    val items by vm.feedings(id).collectAsStateWithLifecycle(emptyList())
    if (items.isEmpty()) Empty("No feedings logged.") else LazyColumn {
        items(items, key = { it.id }) { f ->
            ListItem(
                headlineContent = { Text(f.food + (f.amountGrams?.let { " · ${it} g" } ?: "")) },
                supportingContent = { Text(fmtDateTime(f.timeMillis)) },
                trailingContent = { IconButton({ vm.remove(f) }) { Icon(Icons.Default.Delete, "Delete") } },
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun WeightTab(vm: AppViewModel, id: Long) {
    val items by vm.weights(id).collectAsStateWithLifecycle(emptyList())
    if (items.isEmpty()) { Empty("No weights logged."); return }
    Column {
        if (items.size >= 2) WeightChart(items.map { it.kg }, Modifier.fillMaxWidth().height(160.dp).padding(16.dp))
        LazyColumn {
            items(items.reversed(), key = { it.id }) { w ->
                ListItem(
                    headlineContent = { Text("%.2f kg".format(w.kg)) },
                    supportingContent = { Text(fmtDate(w.timeMillis)) },
                    trailingContent = { IconButton({ vm.remove(w) }) { Icon(Icons.Default.Delete, "Delete") } },
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun WeightChart(values: List<Double>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val lo = values.min(); val hi = values.max()
        val span = (hi - lo).takeIf { it > 0.0 } ?: 1.0
        val pts = values.mapIndexed { i, v ->
            Offset(size.width * i / (values.size - 1), (size.height * (1 - (v - lo) / span)).toFloat())
        }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, color, style = Stroke(width = 4f))
        pts.forEach { drawCircle(color, 7f, it) }
    }
}

@Composable
private fun VetTab(vm: AppViewModel, id: Long) {
    val items by vm.vets(id).collectAsStateWithLifecycle(emptyList())
    if (items.isEmpty()) Empty("No vet records.") else LazyColumn {
        items(items, key = { it.id }) { v ->
            ListItem(
                headlineContent = { Text(v.title) },
                supportingContent = {
                    Column {
                        Text(fmtDate(v.dateMillis))
                        v.nextDueMillis?.let { Text("Next due: ${fmtDate(it)}") }
                        if (v.notes.isNotBlank()) Text(v.notes)
                    }
                },
                trailingContent = { IconButton({ vm.remove(v) }) { Icon(Icons.Default.Delete, "Delete") } },
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun Empty(msg: String) = Box(Modifier.fillMaxSize(), Alignment.Center) { Text(msg) }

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
        confirmButton = { TextButton({ onSave(values.toList()) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VetDialog(onDismiss: () -> Unit, onSave: (String, String, Long?) -> Unit) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var due by remember { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vet record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("What (e.g. Vaccination)") }, singleLine = true)
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") })
                OutlinedButton({ picking = true }) { Text(due?.let { "Next due: ${fmtDate(it)}" } ?: "Set next due date") }
            }
        },
        confirmButton = { TextButton({ if (title.isNotBlank()) onSave(title.trim(), notes.trim(), due) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton({ due = state.selectedDateMillis; picking = false }) { Text("OK") } },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}
