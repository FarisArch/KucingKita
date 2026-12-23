package com.kucingkita.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import kotlinx.coroutines.launch
import java.io.File

/** Dropdown umur kecil: satu baris butang + menu, digunakan untuk Tahun dan Bulan. */
@Composable
private fun AgeDropdown(
    label: String,
    value: Int,
    range: IntRange,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    display: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(display ?: "$value $label", fontSize = 13.sp, maxLines = 2)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, null, tint = TextMuted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            range.forEach { n ->
                DropdownMenuItem(text = { Text("$n $label") }, onClick = { onPick(n); open = false })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddStrayDialog(
    vm: AppViewModel,
    initial: StrayCat?,
    spots: List<Spot>,
    linkedSpotIds: List<Long>,
    onDismiss: () -> Unit,
    onSave: (StrayCat, List<Long>) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var desc by rememberSaveable { mutableStateOf(initial?.description ?: "") }
    var markings by rememberSaveable { mutableStateOf(initial?.markings ?: "") }
    val knownAge = remember(initial?.estimatedAge) { parseEstimatedAge(initial?.estimatedAge ?: "") }
    var ageYears by rememberSaveable { mutableIntStateOf(knownAge.years) }
    var ageMonths by rememberSaveable { mutableIntStateOf(knownAge.months) }
    var sex by rememberSaveable { mutableIntStateOf(initial?.sex ?: 0) }
    var photo by rememberSaveable { mutableStateOf(initial?.photoPath) }
    var chosen by rememberSaveable { mutableStateOf(linkedSpotIds) }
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
        title = if (initial == null) "Tambah Kucing Jalanan" else "Edit Profil",
        onDismiss = onDismiss,
        onConfirm = {
            nameError = name.isBlank()
            if (!nameError) onSave(
                (initial ?: StrayCat(name = "")).copy(
                    name = name.trim(), description = desc.trim(), markings = markings.trim(),
                    estimatedAge = estimatedAgeText(ageYears, ageMonths), sex = sex, photoPath = photo,
                    spotId = chosen.firstOrNull(),
                ),
                chosen.toList(),
            )
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(TealLight).clickable {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, Alignment.Center) {
                val p = photo
                if (p != null) AsyncImage(File(p), name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Default.Add, "Pilih gambar", tint = TextTeal)
            }
            Spacer(Modifier.width(12.dp))
            OutlinedButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Text(if (photo == null) "Pilih gambar" else "Tukar gambar", fontSize = 12.sp)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Nama (atau gelaran)",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(
                name, { name = it; nameError = false }, singleLine = true,
                isError = nameError,
                supportingText = if (nameError) ({ Text("Nama tak boleh kosong") }) else null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Ciri-ciri (warna, tanda)",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(markings, { markings = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        Text("Anggaran umur", fontSize = 13.sp, color = TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AgeDropdown("tahun", ageYears, 0..20, { ageYears = it }, Modifier.weight(1f),
                display = if (ageYears == 0 && ageMonths == 0) "Tak pasti" else null)
            AgeDropdown("bulan", ageMonths, 0..11, { ageMonths = it }, Modifier.weight(1f),
                display = if (ageYears == 0 && ageMonths == 0) "Tak pasti" else null)
        }
        Text(
            if (ageYears == 0 && ageMonths == 0) "Umur belum diketahui"
            else "Umur anggaran: ${estimatedAgeText(ageYears, ageMonths)}",
            fontSize = 11.sp, color = TextMuted,
        )
        Text("Jantina", fontSize = 13.sp, color = TextMuted)
        SexSelector(sex) { sex = it }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Cerita pasal dia (pilihan)",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(desc, { desc = it }, minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth())
        }
        if (spots.isNotEmpty()) {
            Text("Spot makan", fontSize = 13.sp, color = TextMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                spots.forEach { p ->
                    WrapFilterChip(chosen.contains(p.id), {
                        chosen = if (chosen.contains(p.id)) chosen - p.id else chosen + p.id
                    }, p.name)
                }
            }
        }
        Text(
            "Umur, jantina dan sejarah boleh dibiar kosong — banyak info memang tak diketahui.",
            fontSize = 11.sp, color = TextMuted,
        )
    }
}

@Composable
fun MemberDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf("Feeder") }
    var nameError by rememberSaveable { mutableStateOf(false) }
    FormDialogFrame(
        title = "Tambah Ahli Care Team",
        onDismiss = onDismiss,
        onConfirm = {
            nameError = name.isBlank()
            if (!nameError) onSave(name.trim(), role.trim().ifBlank { "Feeder" })
        },
    ) {
        OutlinedTextField(
            name, { name = it; nameError = false }, label = { Text("Nama") }, singleLine = true,
            isError = nameError,
            supportingText = if (nameError) ({ Text("Nama tak boleh kosong") }) else null,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Peranan (cth. Feeder)",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(role, { role = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Nota kesihatan untuk kucing jalanan (disimpan dalam health_notes). */
@Composable
fun NoteDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var textError by rememberSaveable { mutableStateOf(false) }
    FormDialogFrame(
        title = "Tambah Nota Kesihatan",
        onDismiss = onDismiss,
        onConfirm = {
            textError = text.isBlank()
            if (!textError) onSave(text.trim())
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Apa yang kau perasan?",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(
                text, { text = it; textError = false },
                minLines = 2, isError = textError,
                supportingText = if (textError) ({ Text("Catatan tak boleh kosong") }) else null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text("Disimpan dalam app ni. Kalau backup Android hidup, Android boleh salin ke Google Drive kau sendiri.", fontSize = 11.sp, color = TextMuted)
    }
}

/** Rekod vet khusus untuk kucing jalanan (disimpan dalam stray_vet_records). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StrayVetDialog(onDismiss: () -> Unit, onSave: (String, Long, String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var titleError by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    FormDialogFrame(
        title = "Tambah Rekod Vet",
        onDismiss = onDismiss,
        onConfirm = {
            titleError = title.isBlank()
            if (!titleError) onSave(title.trim(), date, notes.trim())
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Tajuk (cth. Vaksin FVRCP di Klinik X)",
                fontSize = 13.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.Medium, color = Brown,
            )
            OutlinedTextField(
                title, { title = it; titleError = false },
                singleLine = true, isError = titleError,
                supportingText = if (titleError) ({ Text("Tajuk tak boleh kosong") }) else null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedButton({ picking = true }, Modifier.heightIn(min = 48.dp)) {
            Text("Tarikh: ${fmtDate(date)}")
        }
        OutlinedTextField(
            notes, { notes = it },
            label = { Text("Nota (pilihan)") },
            minLines = 1, maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Disimpan dalam app ni. Kalau backup Android hidup, Android boleh salin ke Google Drive kau sendiri.", fontSize = 11.sp, color = TextMuted)
    }
    if (picking) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { date = pickedToLocal(it) }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}
