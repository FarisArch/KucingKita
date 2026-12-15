package com.kucingkita.app.ui

import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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
    var values by rememberSaveable(labels.size) { mutableStateOf(List(labels.size) { "" }) }
    var errors by rememberSaveable(labels.size) { mutableStateOf(List(labels.size) { false }) }
    val required = labels.map { !it.contains("(pilihan)", ignoreCase = true) }

    fun isValid(i: Int): Boolean {
        val v = values[i].trim()
        if (v.isEmpty()) return !required[i]
        return when (keyboards[i]) {
            KeyboardType.Number -> v.toIntOrNull()?.let { if (labels[i].contains("gram")) it >= 0 else it > 0 } ?: false
            KeyboardType.Decimal -> v.replace(',', '.').toDoubleOrNull()?.let { it > 0 } ?: false
            else -> true
        }
    }

    FormDialogFrame(
        title = title,
        onDismiss = onDismiss,
        onConfirm = {
            errors = List(labels.size) { !isValid(it) }
            if (errors.none { it }) onSave(values.toList())
        },
    ) {
        labels.forEachIndexed { i, l ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    l,
                    fontSize = 13.sp, lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium, color = Brown,
                )
                OutlinedTextField(
                    values[i],
                    { typed -> values = values.toMutableList().also { it[i] = typed } },
                    singleLine = true,
                    isError = errors[i],
                    supportingText = if (errors[i]) ({ Text(if (values[i].isBlank()) "Wajib diisi" else "Masukkan nombor yang sah") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboards[i]),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatDialog(vm: AppViewModel, initial: Cat?, onDismiss: () -> Unit, onSave: (Cat) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var breed by rememberSaveable { mutableStateOf(initial?.breed ?: "") }
    var gender by rememberSaveable { mutableIntStateOf(initial?.gender ?: 0) }
    var neuter by rememberSaveable { mutableIntStateOf(initial?.neuterStatus ?: Neuter.TAK_PASTI) }
    var birth by rememberSaveable { mutableStateOf(initial?.birthDateMillis) }
    var photo by rememberSaveable { mutableStateOf(initial?.photoPath) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var nameError by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = vm.storePhoto(uri)
            if (path != null) photo = path
            else Toast.makeText(ctx, "Gambar tak dapat disimpan. Cuba lagi.", Toast.LENGTH_SHORT).show()
        }
    }
    FormDialogFrame(
        title = if (initial == null) "Tambah Kucing" else "Edit Profil",
        onDismiss = onDismiss,
        onConfirm = {
            nameError = name.isBlank()
            if (!nameError) onSave(
                (initial ?: Cat(name = "")).copy(name = name.trim(), breed = breed.trim(), gender = gender, birthDateMillis = birth, photoPath = photo, neuterStatus = neuter)
            )
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Avatar(Cat(name = name.ifBlank { "?" }, photoPath = photo), 72)
            }
            Spacer(Modifier.width(12.dp))
            OutlinedButton({ launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(if (photo == null) "Pilih gambar" else "Tukar gambar")
            }
        }
        OutlinedTextField(
            name, { name = it; nameError = false }, label = { Text("Nama") }, singleLine = true,
            isError = nameError,
            supportingText = if (nameError) ({ Text("Nama tak boleh kosong") }) else null,
        )
        OutlinedTextField(breed, { breed = it }, label = { Text("Baka (pilihan)") }, singleLine = true)
        Text("Jantina", fontSize = 13.sp, color = TextMuted)
        SexSelector(gender) { gender = it }
        Text("Status neuter", fontSize = 13.sp, color = TextMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Neuter.labels.forEachIndexed { i, l ->
                WrapFilterChip(neuter == i, { neuter = i }, l)
            }
        }
        OutlinedButton({ picking = true }) {
            Text(birth?.let { "Lahir: ${fmtDate(it)} (${ageText(it)})" } ?: "Tarikh lahir (pilihan)")
        }
    }
    if (picking) {
        val state = rememberDatePickerState(selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = isTodayOrPastUtcDate(utcTimeMillis)
        })
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.takeIf(::isTodayOrPastUtcDate)?.let { birth = pickedToLocal(it) }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleDialog(onDismiss: () -> Unit, onSave: (hour: Int, minute: Int, label: String, grams: Int?) -> Unit) {
    var label by rememberSaveable { mutableStateOf("") }
    var grams by rememberSaveable { mutableStateOf("") }
    var hour by rememberSaveable { mutableIntStateOf(8) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    val tp = rememberTimePickerState(hour, minute, true)
    var picking by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("kucingkita", 0) }
    var askPermission by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // String literal supaya lint tidak anggap ia dirujuk pada API < 33.
    val notifPermission = "android.permission.POST_NOTIFICATIONS"
    fun needsNotifPermission() = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(ctx, notifPermission) != PackageManager.PERMISSION_GRANTED

    fun save() = onSave(tp.hour, tp.minute, label.trim().ifBlank { "Makan" }, grams.toIntOrNull())

    FormDialogFrame(
        title = "Tambah Jadual Makan",
        onDismiss = onDismiss,
        onConfirm = {
            if (needsNotifPermission() && !prefs.getBoolean("notif_prompted", false)) askPermission = true
            else save()
        },
    ) {
        OutlinedButton({ picking = true }) { Text("Jam %02d:%02d".format(tp.hour, tp.minute)) }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Nama (cth. Sarapan)",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(label, { label = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Jumlah gram (pilihan)",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(grams, { grams = it.filter(Char::isDigit) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth())
        }
    }
    if (picking) TimePickerDialogBox(
        state = tp,
        onDismiss = { picking = false },
        onConfirm = { hour = tp.hour; minute = tp.minute; picking = false },
    )
    if (askPermission) AlertDialog(
        onDismissRequest = {
            prefs.edit().putBoolean("notif_prompted", true).apply()
            askPermission = false
            save()
        },
        title = { Text("Benarkan notifikasi?") },
        text = { Text("KucingKita guna notifikasi untuk ingatkan masa makan. Tanpa kebenaran ni, peringatan takkan muncul.") },
        confirmButton = {
            TextButton({
                prefs.edit().putBoolean("notif_prompted", true).apply()
                askPermission = false
                permission.launch(notifPermission)
                save()
            }) { Text("Benarkan") }
        },
        dismissButton = {
            TextButton({
                prefs.edit().putBoolean("notif_prompted", true).apply()
                askPermission = false
                save()
            }) { Text("Bukan sekarang") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VetDialog(onDismiss: () -> Unit, onSave: (String, String, Long?) -> Unit) {
    val types = listOf("Vaksin", "Rawatan Kutu", "Ubat Cacing", "Jumpa Vet", "Lain-lain")
    var type by rememberSaveable { mutableStateOf(types[0]) }
    var name by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableStateOf<Long?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    FormDialogFrame(
        title = "Tambah Peringatan",
        onDismiss = onDismiss,
        onConfirm = { onSave(name.trim().ifBlank { type }, notes.trim(), due) },
        confirmEnabled = due != null,
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            types.forEach { t -> WrapFilterChip(type == t, { type = t }, t) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Nama (cth. Vaksin FVRCP)",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        OutlinedButton({ picking = true }) { Text(due?.let { "Tarikh: ${fmtDate(it)}" } ?: "Pilih tarikh") }
        OutlinedTextField(notes, { notes = it }, label = { Text("Nota (pilihan)") })
    }
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton({ state.selectedDateMillis?.let { due = pickedToLocal(it) }; picking = false }) { Text("OK") } },
            dismissButton = { TextButton({ picking = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}
