package com.kucingkita.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.ZoneId

private val appetites = listOf("Selera baik", "Sederhana", "Kurang makan", "Tak makan")
private val behaviours = listOf("Mesra", "Manja", "Curiga", "Takut", "Agresif")

/** Log nampak kucing: boleh GPS, spot, gambar, selera & tingkah laku. Tarikh lama boleh dibetulkan. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SightingDialog(
    vm: AppViewModel,
    strays: List<StrayCat>,
    spots: List<Spot>,
    presetStray: StrayCat? = null,
    presetSpot: Spot? = null,
    initial: Sighting? = null,
    onDismiss: () -> Unit,
) {
    var catId by remember { mutableStateOf(initial?.strayId ?: presetStray?.id ?: strays.firstOrNull()?.id) }
    var time by remember { mutableStateOf(initial?.timeMillis ?: System.currentTimeMillis()) }
    var lat by remember { mutableStateOf(initial?.lat) }
    var lon by remember { mutableStateOf(initial?.lon) }
    var acc by remember { mutableStateOf(initial?.accuracy) }
    var source by remember { mutableStateOf(initial?.locationSource) }
    var place by remember { mutableStateOf(initial?.place ?: presetSpot?.area ?: "") }
    var spotId by remember { mutableStateOf(initial?.spotId ?: presetSpot?.id) }
    var photo by remember { mutableStateOf(initial?.photoPath) }
    var appetite by remember { mutableStateOf(initial?.appetite ?: "") }
    var behaviour by remember { mutableStateOf(initial?.behaviour ?: "") }
    var health by remember { mutableStateOf(initial?.health ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var catMenu by remember { mutableStateOf(false) }
    var spotMenu by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.storePhoto(uri)?.let { photo = it } }
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.92f).windowInsetsPadding(WindowInsets.systemBars).imePadding().clip(RoundedCornerShape(20.dp)).background(Cream)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (initial == null) "Log Sighting" else "Betulkan Sighting", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                IconButton(onDismiss) { Icon(Icons.Default.Close, "Tutup") }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (strays.isEmpty()) Text("Tambah kucing jalanan dulu ya.", fontSize = 12.sp, color = TextOrange)
                else Box {
                    OutlinedButton({ catMenu = true }, Modifier.fillMaxWidth()) {
                        Text(strays.firstOrNull { it.id == catId }?.name ?: "Pilih kucing", Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null, tint = TextMuted)
                    }
                    DropdownMenu(catMenu, { catMenu = false }) {
                        strays.forEach { s -> DropdownMenuItem({ Text(s.name) }, { catId = s.id; catMenu = false }) }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ pickDate = true }, Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Filled.CalendarMonth, null, Modifier.size(16.dp), tint = TextMuted)
                        Spacer(Modifier.width(8.dp))
                        Text(fmtDate(time), fontSize = 13.sp)
                    }
                    OutlinedButton({ pickTime = true }, Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Filled.Schedule, null, Modifier.size(16.dp), tint = TextMuted)
                        Spacer(Modifier.width(8.dp))
                        Text(fmtTime(time), fontSize = 13.sp)
                    }
                }

                LocationField(
                    vm = vm, lat = lat, lon = lon, accuracy = acc, source = source, text = place,
                    onLoc = { a, b, c, method -> lat = a; lon = b; acc = c; source = method },
                    onText = { place = it },
                    label = "Kat mana? (pilihan)",
                )

                Box {
                    OutlinedButton({ spotMenu = true }, Modifier.fillMaxWidth()) {
                        Text(spots.firstOrNull { it.id == spotId }?.name ?: "Kait dengan spot (pilihan)", Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null, tint = TextMuted)
                    }
                    DropdownMenu(spotMenu, { spotMenu = false }) {
                        DropdownMenuItem({ Text("Tiada spot") }, { spotId = null; spotMenu = false })
                        spots.filter { !it.archived }.forEach { p ->
                            DropdownMenuItem({ Text(p.name) }, { spotId = p.id; spotMenu = false })
                        }
                    }
                }

                SectionTitle("Selera makan")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    appetites.forEach { a -> FilterChip(appetite == a, { appetite = if (appetite == a) "" else a }, label = { Text(a) }) }
                }
                SectionTitle("Tingkah laku")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    behaviours.forEach { b -> FilterChip(behaviour == b, { behaviour = if (behaviour == b) "" else b }, label = { Text(b) }) }
                }
                OutlinedTextField(health, { health = it }, label = { Text("Kebimbangan kesihatan (pilihan)") }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 3)
                OutlinedTextField(note, { note = it }, label = { Text("Nota (pilihan)") }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 3)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Peach).clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, Alignment.Center) {
                        if (photo != null) AsyncImage(File(photo!!), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Icon(Icons.Default.Add, "Gambar (pilihan)", tint = TextOrange)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(if (photo == null) "Tambah gambar (pilihan)" else "Gambar dah dipilih", fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onDismiss, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Batal") }
                Button(
                    {
                        catId?.let { id ->
                            val rec = (initial ?: Sighting(strayId = id, timeMillis = time, place = "")).copy(
                                strayId = id, timeMillis = time, place = place.trim(), note = note.trim(),
                                lat = lat, lon = lon, accuracy = acc, locationSource = source, spotId = spotId, photoPath = photo,
                                appetite = appetite, behaviour = behaviour, health = health.trim(),
                            )
                            if (initial == null) vm.addSighting(rec) else vm.updateSighting(rec)
                        }
                        onDismiss()
                    },
                    Modifier.weight(1.4f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionTeal),
                    enabled = catId != null,
                ) { Text("Simpan", fontWeight = FontWeight.SemiBold) }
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
                        val zone = ZoneId.systemDefault()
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
        val lt = java.time.Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalTime()
        val tp = rememberTimePickerState(initialHour = lt.hour, initialMinute = lt.minute, is24Hour = true)
        TimePickerDialogBox(
            state = tp,
            onDismiss = { pickTime = false },
            onConfirm = {
                val zone = ZoneId.systemDefault()
                val ld = java.time.Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
                time = java.time.LocalDateTime.of(ld, java.time.LocalTime.of(tp.hour, tp.minute)).atZone(zone).toInstant().toEpochMilli()
                pickTime = false
            },
        )
    }
}
