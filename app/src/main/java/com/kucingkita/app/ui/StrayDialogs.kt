package com.kucingkita.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kucingkita.app.data.Spot
import com.kucingkita.app.data.StrayCat
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddStrayDialog(vm: AppViewModel, initial: StrayCat?, spots: List<Spot>, onDismiss: () -> Unit, onSave: (StrayCat) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var spotId by remember { mutableStateOf(initial?.spotId) }
    var neutered by remember { mutableStateOf(initial?.neutered ?: false) }
    var procedure by remember { mutableStateOf(initial?.procedure ?: "TNR (Trap–Neuter–Return)") }
    var clinic by remember { mutableStateOf(initial?.clinic ?: "") }
    var date by remember { mutableStateOf(initial?.neuterDateMillis) }
    var photo by remember { mutableStateOf(initial?.photoPath) }
    var spotMenu by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.storePhoto(uri)?.let { photo = it } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Kucing Stray" else "Edit Kucing Stray") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp).clickable {
                        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        if (photo != null) AsyncImage(File(photo!!), name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Box(Modifier.fillMaxSize(), Alignment.Center) { Icon(Icons.Default.Add, "Pilih gambar") }
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton({ launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (photo == null) "Pilih gambar" else "Tukar gambar")
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Nama") }, singleLine = true)
                OutlinedTextField(desc, { desc = it }, label = { Text("Cerita pasal dia (pilihan)") })
                Box {
                    OutlinedButton({ spotMenu = true }, Modifier.fillMaxWidth()) {
                        Text(spots.firstOrNull { it.id == spotId }?.name ?: "Pilih spot makan", Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Start)
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(spotMenu, { spotMenu = false }) {
                        DropdownMenuItem({ Text("Tiada spot") }, { spotId = null; spotMenu = false })
                        spots.forEach { p -> DropdownMenuItem({ Text(p.name) }, { spotId = p.id; spotMenu = false }) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dah neuter?", Modifier.weight(1f))
                    Switch(neutered, { neutered = it }, colors = SwitchDefaults.colors(checkedTrackColor = Orange))
                }
                if (neutered) {
                    OutlinedButton({ picking = true }) { Text(date?.let { "Tarikh: ${fmtDate(it)}" } ?: "Tarikh neuter") }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("TNR (Trap–Neuter–Return)", "Klinik swasta").forEach { p ->
                            FilterChip(procedure == p, { procedure = p }, label = { Text(p) })
                        }
                    }
                    OutlinedTextField(clinic, { clinic = it }, label = { Text("Klinik (pilihan)") }, singleLine = true)
                }
            }
        },
        confirmButton = {
            TextButton({
                if (name.isNotBlank()) onSave(
                    (initial ?: StrayCat(name = "")).copy(
                        name = name.trim(), description = desc.trim(), spotId = spotId,
                        neutered = neutered, neuterDateMillis = if (neutered) date else null,
                        procedure = if (neutered) procedure else "", clinic = if (neutered) clinic.trim() else "",
                        photoPath = photo,
                    )
                )
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton({ state.selectedDateMillis?.let { date = pickedToLocal(it) }; picking = false }) { Text("OK") } },
            dismissButton = { TextButton({ picking = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}

@Composable
fun SpotDialog(onDismiss: () -> Unit, onSave: (Pair<String, String>) -> Unit) {
    var name by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Spot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nama spot (cth. Blok A)") }, singleLine = true)
                OutlinedTextField(area, { area = it }, label = { Text("Kawasan (pilihan)") }, singleLine = true)
            }
        },
        confirmButton = { TextButton({ if (name.isNotBlank()) onSave(name.trim() to area.trim()) }) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@Composable
fun SightingDialog(defaultPlace: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var place by remember { mutableStateOf(defaultPlace) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Nampak") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(place, { place = it }, label = { Text("Kat mana?") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Macam mana dia? (pilihan)") })
            }
        },
        confirmButton = { TextButton({ onSave(place.trim().ifBlank { defaultPlace }, note.trim()) }) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StrayFeedDialog(vm: AppViewModel, strays: List<StrayCat>, preset: StrayCat?, onDismiss: () -> Unit, onDone: () -> Unit) {
    var catId by remember { mutableStateOf(preset?.id ?: strays.firstOrNull()?.id) }
    var food by remember { mutableStateOf("Makanan kering") }
    var amount by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Bagi Makan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (strays.isEmpty()) Text("Tambah kucing stray dulu ya.")
                else Box {
                    OutlinedButton({ menu = true }, Modifier.fillMaxWidth()) {
                        Text(strays.firstOrNull { it.id == catId }?.name ?: "Pilih kucing", Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(menu, { menu = false }) {
                        strays.forEach { s -> DropdownMenuItem({ Text(s.name) }, { catId = s.id; menu = false }) }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Makanan kering", "Makanan basah", "Sisa makanan").forEach { f ->
                        FilterChip(food == f, { food = f }, label = { Text(f) })
                    }
                }
                OutlinedTextField(amount, { amount = it }, label = { Text("Jumlah (cth. 80 g / 1 paket)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton({
                catId?.let { id ->
                    vm.addStrayFeeding(com.kucingkita.app.data.StrayFeeding(strayId = id, timeMillis = System.currentTimeMillis(), food = food, amount = amount.trim()))
                    onDone()
                }
            }, enabled = catId != null) { Text("Simpan") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@Composable
fun MemberDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Feeder") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Ahli Care Team") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nama") }, singleLine = true)
                OutlinedTextField(role, { role = it }, label = { Text("Peranan (cth. Feeder)") }, singleLine = true)
            }
        },
        confirmButton = { TextButton({ if (name.isNotBlank()) onSave(name.trim(), role.trim().ifBlank { "Feeder" }) }) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}
