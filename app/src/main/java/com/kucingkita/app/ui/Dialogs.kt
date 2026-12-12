package com.kucingkita.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kucingkita.app.data.Cat
import com.kucingkita.app.data.Neuter
import kotlinx.coroutines.launch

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
fun CatDialog(vm: AppViewModel, initial: Cat?, onDismiss: () -> Unit, onSave: (Cat) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var breed by remember { mutableStateOf(initial?.breed ?: "") }
    var gender by remember { mutableIntStateOf(initial?.gender ?: 0) }
    var neuter by remember { mutableIntStateOf(initial?.neuterStatus ?: Neuter.TAK_PASTI) }
    var birth by remember { mutableStateOf(initial?.birthDateMillis) }
    var photo by remember { mutableStateOf(initial?.photoPath) }
    var picking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.storePhoto(uri)?.let { photo = it } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Kucing" else "Edit Profil") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clickable { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Avatar(Cat(name = name.ifBlank { "?" }, photoPath = photo), 72)
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton({ launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (photo == null) "Pilih gambar" else "Tukar gambar")
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Nama") }, singleLine = true)
                OutlinedTextField(breed, { breed = it }, label = { Text("Baka (pilihan)") }, singleLine = true)
                Text("Jantina", fontSize = 13.sp, color = TextMuted)
                SexSelector(gender) { gender = it }
                Text("Status neuter", fontSize = 13.sp, color = TextMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Neuter.labels.forEachIndexed { i, l ->
                        FilterChip(neuter == i, { neuter = i }, label = { Text(l) })
                    }
                }
                OutlinedButton({ picking = true }) {
                    Text(birth?.let { "Lahir: ${fmtDate(it)} (${ageText(it)})" } ?: "Tarikh lahir (pilihan)")
                }
            }
        },
        confirmButton = {
            TextButton({
                if (name.isNotBlank()) onSave(
                    (initial ?: Cat(name = "")).copy(name = name.trim(), breed = breed.trim(), gender = gender, birthDateMillis = birth, photoPath = photo, neuterStatus = neuter)
                )
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton({ state.selectedDateMillis?.let { birth = pickedToLocal(it) }; picking = false }) { Text("OK") } },
            dismissButton = { TextButton({ picking = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleDialog(onDismiss: () -> Unit, onSave: (hour: Int, minute: Int, label: String, grams: Int?) -> Unit) {
    var label by remember { mutableStateOf("") }
    var grams by remember { mutableStateOf("") }
    val tp = rememberTimePickerState(8, 0, true)
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Jadual Makan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ picking = true }) { Text("Jam %02d:%02d".format(tp.hour, tp.minute)) }
                OutlinedTextField(label, { label = it }, label = { Text("Nama (cth. Sarapan)") }, singleLine = true)
                OutlinedTextField(grams, { grams = it.filter(Char::isDigit) }, label = { Text("Jumlah gram (pilihan)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        },
        confirmButton = { TextButton({ onSave(tp.hour, tp.minute, label.trim().ifBlank { "Makan" }, grams.toIntOrNull()) }) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
    if (picking) TimePickerDialogBox(
        state = tp,
        onDismiss = { picking = false },
        onConfirm = { picking = false },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VetDialog(onDismiss: () -> Unit, onSave: (String, String, Long?) -> Unit) {
    val types = listOf("Vaksin", "Rawatan Kutu", "Ubat Cacing", "Jumpa Vet", "Lain-lain")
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.forEach { t -> FilterChip(type == t, { type = t }, label = { Text(t) }) }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Nama (cth. Vaksin FVRCP)") }, singleLine = true)
                OutlinedButton({ picking = true }) { Text(due?.let { "Tarikh: ${fmtDate(it)}" } ?: "Pilih tarikh") }
                OutlinedTextField(notes, { notes = it }, label = { Text("Nota (pilihan)") })
            }
        },
        confirmButton = { TextButton({ onSave(name.trim().ifBlank { type }, notes.trim(), due) }, enabled = due != null) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton({ state.selectedDateMillis?.let { due = pickedToLocal(it) }; picking = false }) { Text("OK") } },
            dismissButton = { TextButton({ picking = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}
