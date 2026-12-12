package com.kucingkita.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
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
            Text(display ?: "$value $label", fontSize = 13.sp, maxLines = 1)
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
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var markings by remember { mutableStateOf(initial?.markings ?: "") }
    val knownAge = remember(initial?.estimatedAge) { parseEstimatedAge(initial?.estimatedAge ?: "") }
    var ageYears by remember { mutableIntStateOf(knownAge.years) }
    var ageMonths by remember { mutableIntStateOf(knownAge.months) }
    var sex by remember { mutableIntStateOf(initial?.sex ?: 0) }
    var photo by remember { mutableStateOf(initial?.photoPath) }
    val chosen = remember { mutableStateListOf<Long>().apply { addAll(linkedSpotIds) } }
    var editingNotes by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.storePhoto(uri)?.let { photo = it } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Kucing Jalanan" else "Edit Profil") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                OutlinedTextField(name, { name = it }, label = { Text("Nama (atau gelaran)") }, singleLine = true)
                OutlinedTextField(markings, { markings = it }, label = { Text("Ciri-ciri (warna, tanda)") }, singleLine = true)
                Text("Anggaran umur", fontSize = 13.sp, color = TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AgeDropdown("tahun", ageYears, 0..20, { ageYears = it }, Modifier.weight(1f),
                        display = if (ageYears == 0 && ageMonths == 0) "Tak pasti" else null)
                    AgeDropdown("bulan", ageMonths, 0..11, { ageMonths = it }, Modifier.weight(1f))
                }
                Text(
                    if (ageYears == 0 && ageMonths == 0) "Umur belum diketahui"
                    else "Umur anggaran: ${estimatedAgeText(ageYears, ageMonths)}",
                    fontSize = 11.sp, color = TextMuted,
                )
                Text("Jantina", fontSize = 13.sp, color = TextMuted)
                SexSelector(sex) { sex = it }
                OutlinedTextField(desc, { desc = it }, label = { Text("Cerita pasal dia (pilihan)") }, minLines = 1, maxLines = 3)
                if (spots.isNotEmpty()) {
                    Text("Spot makan", fontSize = 13.sp, color = TextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        spots.forEach { p ->
                            FilterChip(chosen.contains(p.id), {
                                if (chosen.contains(p.id)) chosen.remove(p.id) else chosen.add(p.id)
                            }, label = { Text(p.name) })
                        }
                    }
                }
                Text(
                    "Umur, jantina dan sejarah boleh dibiar kosong — banyak info memang tak diketahui.",
                    fontSize = 11.sp, color = TextMuted,
                )
            }
        },
        confirmButton = {
            TextButton({
                if (name.isNotBlank()) onSave(
                    (initial ?: StrayCat(name = "")).copy(
                        name = name.trim(), description = desc.trim(), markings = markings.trim(),
                        estimatedAge = estimatedAgeText(ageYears, ageMonths), sex = sex, photoPath = photo,
                        spotId = chosen.firstOrNull(),
                    ),
                    chosen.toList(),
                )
            }) { Text("Simpan") }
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

/** Nota sihat atau rekod vet untuk kucing jalanan (disimpan dalam health_notes). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteDialog(kind: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var type by remember { mutableStateOf(kind) }
    var text by remember { mutableStateOf("") }
    val types = listOf("Nota kesihatan", "Rekod vet")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Catatan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    types.forEach { t -> FilterChip(type == t, { type = t }, label = { Text(t) }) }
                }
                OutlinedTextField(text, { text = it }, label = { Text(if (type == "Rekod vet") "cth. Vaksin FVRCP di Klinik X, RM60" else "Apa yang kau perasan?") }, minLines = 2)
                Text("Disimpan dalam phone kau je.", fontSize = 11.sp, color = TextMuted)
            }
        },
        confirmButton = {
            TextButton({
                if (text.isNotBlank()) onSave(if (type == "Rekod vet") "[Vet] " + text.trim() else text.trim())
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}
