package com.kucingkita.app.ui

import android.database.sqlite.SQLiteException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import kotlinx.coroutines.launch
import java.io.File

private const val NONE = 0
private const val PRESENT = 1
private const val EATING = 2

/**
 * Log bagi makan: satu rekod sahaja (tiada pendua), boleh untuk spot (kumpulan) atau kucing individu.
 * Kucing yang "hadir" tak dikira sebagai makan dalam statistik.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FeedDialog(
    vm: AppViewModel,
    spots: List<Spot>,
    strays: List<StrayCat>,
    catSpots: List<CatSpot>,
    presetSpot: Spot? = null,
    presetStray: StrayCat? = null,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf(if (presetSpot != null) 0 else if (presetStray != null) 1 else 0) }
    var spotId by remember { mutableStateOf(presetSpot?.id ?: spots.firstOrNull { !it.archived }?.id) }
    var catId by remember { mutableStateOf(presetStray?.id ?: strays.firstOrNull()?.id) }
    var time by remember { mutableStateOf(System.currentTimeMillis()) }
    var foodType by remember { mutableStateOf("Makanan kering") }
    var quantity by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("g") }
    var unknown by remember { mutableStateOf("0") }
    var water by remember { mutableStateOf(false) }
    var cleaned by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    val marks = remember { mutableStateMapOf<Long, Int>() }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var spotMenu by remember { mutableStateOf(false) }
    var catMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.storePhoto(uri)?.let { photo = it } }
    }
    val here = if (spotId != null) catsAtSpot(catSpots, strays, spotId!!) else emptyList()
    val activeSpots = spots.filter { !it.archived }

    Dialog({ if (!saving) onDismiss() }, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.92f).clip(RoundedCornerShape(20.dp)).background(Cream),
        ) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Log Bagi Makan", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                IconButton(onDismiss, enabled = !saving) { Icon(Icons.Default.Close, "Tutup") }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(mode == 0, { mode = 0 }, label = { Text("Spot Makan") })
                    FilterChip(mode == 1, { mode = 1 }, label = { Text("Kucing Individu") })
                }

                if (mode == 0) {
                    if (activeSpots.isEmpty()) Text("Belum ada spot makan. Tambah spot dulu.", fontSize = 12.sp, color = Orange)
                    else Box {
                        OutlinedButton({ spotMenu = true }, Modifier.fillMaxWidth()) {
                            Text(activeSpots.firstOrNull { it.id == spotId }?.name ?: "Pilih spot", Modifier.weight(1f))
                            Text("▾")
                        }
                        DropdownMenu(spotMenu, { spotMenu = false }) {
                            activeSpots.forEach { p ->
                                DropdownMenuItem({ Text(p.name) }, { spotId = p.id; marks.clear(); spotMenu = false })
                            }
                        }
                    }
                } else {
                    Box {
                        OutlinedButton({ catMenu = true }, Modifier.fillMaxWidth()) {
                            Text(strays.firstOrNull { it.id == catId }?.name ?: "Pilih kucing", Modifier.weight(1f))
                            Text("▾")
                        }
                        DropdownMenu(catMenu, { catMenu = false }) {
                            strays.forEach { s -> DropdownMenuItem({ Text(s.name) }, { catId = s.id; catMenu = false }) }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ pickDate = true }, shape = RoundedCornerShape(12.dp)) { Text("📅 " + fmtDate(time), fontSize = 12.sp) }
                    OutlinedButton({ pickTime = true }, shape = RoundedCornerShape(12.dp)) { Text("🕒 " + fmtTime(time), fontSize = 12.sp) }
                }

                if (mode == 0 && here.isNotEmpty()) {
                    SectionTitle("Siapa ada? (tekan sekali = hadir, dua kali = makan)")
                    here.forEach { c ->
                        val st = marks[c.id] ?: NONE
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StrayAvatar(c, 32); Spacer(Modifier.width(8.dp))
                            Text(c.name, Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            FilterPill("Tak hadir", st == NONE, { marks[c.id] = NONE })
                            Spacer(Modifier.width(4.dp))
                            FilterPill("Hadir", st == PRESENT, { marks[c.id] = if (st == PRESENT) NONE else PRESENT })
                            Spacer(Modifier.width(4.dp))
                            FilterPill("Makan", st == EATING, { marks[c.id] = if (st == EATING) NONE else EATING })
                        }
                    }
                } else if (mode == 0) {
                    Text("Tiada kucing dikaitkan dengan spot ni. Kau masih boleh log dengan bilangan kucing tak dikenali.", fontSize = 11.sp)
                }

                OutlinedTextField(
                    unknown, { unknown = it.filter(Char::isDigit).take(2) },
                    label = { Text("Bilangan kucing tak dikenali") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Makanan kering", "Makanan basah", "Campur").forEach { f ->
                        FilterChip(foodType == f, { foodType = f }, label = { Text(f) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(quantity, { quantity = it }, label = { Text("Jumlah (pilihan)") }, singleLine = true, modifier = Modifier.weight(1f))
                    Box {
                        OutlinedButton({ unit = when (unit) { "g" -> "paket"; "paket" -> "bekas"; "bekas" -> "can"; else -> "g" } }) { Text(unit) }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Isi air bersih", Modifier.weight(1f), fontSize = 13.sp)
                    Switch(water, { water = it }, colors = SwitchDefaults.colors(checkedTrackColor = Teal))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bersihkan kawasan", Modifier.weight(1f), fontSize = 13.sp)
                    Switch(cleaned, { cleaned = it }, colors = SwitchDefaults.colors(checkedTrackColor = Teal))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Peach).clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, Alignment.Center) {
                        if (photo != null) AsyncImage(File(photo!!), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Icon(Icons.Default.Add, "Gambar (pilihan)", tint = Orange)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(if (photo == null) "Tambah gambar (pilihan)" else "Gambar dah dipilih", fontSize = 12.sp)
                }

                OutlinedTextField(note, { note = it }, label = { Text("Nota (pilihan)") }, minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
            }
            if (saveFailed) Text("Rekod tak dapat disimpan. Semak pilihan kau dan cuba lagi.", modifier = Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.error)
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onDismiss, Modifier.weight(1f).heightIn(min = 48.dp), enabled = !saving) { Text("Batal") }
                Button(
                    {
                        val parts = mutableListOf<FeedParticipant>()
                        if (mode == 1) catId?.let { parts.add(FeedParticipant(feedId = 0, strayId = it, eating = true)) }
                        if (mode == 0) marks.filter { it.value > 0 }.forEach { (id, st) ->
                            parts.add(FeedParticipant(feedId = 0, strayId = id, eating = st == EATING))
                        }
                        val event = FeedEvent(
                            timeMillis = time,
                            spotId = if (mode == 0) spotId else null,
                            foodType = foodType,
                            quantity = quantity.trim(),
                            unit = unit,
                            unknownCats = unknown.toIntOrNull() ?: 0,
                            water = water,
                            cleaned = cleaned,
                            photoPath = photo,
                            note = note.trim(),
                        )
                        saving = true
                        saveFailed = false
                        scope.launch {
                            try {
                                vm.addFeed(event, parts)
                                onDismiss()
                            } catch (_: SQLiteException) {
                                saveFailed = true
                            } finally {
                                saving = false
                            }
                        }
                    },
                    Modifier.weight(1.4f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionOrange),
                    enabled = !saving && if (mode == 0) activeSpots.any { it.id == spotId } else strays.any { it.id == catId },
                ) { Text(if (saving) "Sedang simpan…" else "Simpan rekod", fontWeight = FontWeight.Bold) }
            }
        }
    }

    if (pickDate) {
        val st = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton({
                    st.selectedDateMillis?.let { d ->
                        val zone = java.time.ZoneId.systemDefault()
                        val lt = java.time.Instant.ofEpochMilli(time).atZone(zone).toLocalTime()
                        val ld = java.time.Instant.ofEpochMilli(pickedToLocal(d)).atZone(zone).toLocalDate()
                        time = java.time.LocalDateTime.of(ld, lt).atZone(zone).toInstant().toEpochMilli()
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text("Batal") } },
        ) { DatePicker(st) }
    }
    if (pickTime) {
        val lt = java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
        val tp = rememberTimePickerState(initialHour = lt.hour, initialMinute = lt.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton({
                    val d = toLocalDate(time)
                    time = java.time.LocalDateTime.of(d, java.time.LocalTime.of(tp.hour, tp.minute))
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    pickTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ pickTime = false }) { Text("Batal") } },
            text = { TimePicker(tp) },
        )
    }
}

@Composable
fun SpotLogDialog(type: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var note by remember { mutableStateOf("") }
    val title = if (type == "water") "Isi air bersih" else "Bersihkan kawasan"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Rekod masa sekarang: ${fmtDateTime(System.currentTimeMillis())}", fontSize = 12.sp)
                OutlinedTextField(note, { note = it }, label = { Text("Nota (pilihan)") })
            }
        },
        confirmButton = { TextButton({ onSave(note.trim()); onDismiss() }) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}
