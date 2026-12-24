package com.kucingkita.app.ui

import android.database.sqlite.SQLiteException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import kotlinx.coroutines.launch
import java.io.File

private const val NONE = 0
private const val PRESENT = 1
private const val EATING = 2

private val LongIntMapSaver = Saver<Map<Long, Int>, String>(
    save = { it.entries.joinToString(";") { e -> "${e.key}:${e.value}" } },
    restore = { s ->
        s.split(";").filter { it.isNotBlank() }.associate { part ->
            val kv = part.split(":")
            kv[0].toLong() to kv[1].toInt()
        }
    },
)

/** "Semua makan": sets only cats not yet marked (state 0) to Makan (state 2), leaving other marks intact. */
fun bulkAllEat(marks: Map<Long, Int>, catIds: List<Long>): Map<Long, Int> {
    val out = marks.toMutableMap()
    catIds.forEach { id -> if ((out[id] ?: 0) == 0) out[id] = 2 }
    return out
}

/** Tanda kehadiran untuk prefill "Sama seperti semalam", hanya untuk kucing yang masih dikaitkan dengan spot. */
private fun repeatMarks(session: FeedSession, linkedIds: Set<Long>): Map<Long, Int> {
    val out = mutableMapOf<Long, Int>()
    session.participants.forEach { p ->
        if (p.strayId in linkedIds) {
            val state = if (p.eating) EATING else PRESENT
            if (out[p.strayId] != EATING) out[p.strayId] = state
        }
    }
    return out
}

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
    var mode by rememberSaveable { mutableIntStateOf(if (presetStray != null) 1 else 0) }
    var spotId by rememberSaveable { mutableStateOf(presetSpot?.id ?: spots.firstOrNull { !it.archived }?.id) }
    var catId by rememberSaveable { mutableStateOf(presetStray?.id ?: strays.firstOrNull()?.id) }
    var time by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var foodType by rememberSaveable { mutableStateOf("Makanan kering") }
    var quantity by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("g") }
    var unknown by rememberSaveable { mutableStateOf("0") }
    var water by rememberSaveable { mutableStateOf(false) }
    var cleaned by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var marks by rememberSaveable(stateSaver = LongIntMapSaver) { mutableStateOf(emptyMap<Long, Int>()) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    var spotMenu by rememberSaveable { mutableStateOf(false) }
    var catMenu by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessions by vm.feedSessions.collectAsStateWithLifecycle(emptyList())
    val day by vm.localDay.collectAsStateWithLifecycle(localDayAt(System.currentTimeMillis()))
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = vm.storePhoto(uri)
            if (path != null) photo = path
            else Toast.makeText(ctx, "Gambar tak dapat disimpan. Cuba lagi.", Toast.LENGTH_SHORT).show()
        }
    }
    val here = if (spotId != null) catsAtSpot(catSpots, strays, spotId!!) else emptyList()
    val activeSpots = spots.filter { !it.archived }
    val yesterdaySession = remember(mode, spotId, sessions, day) {
        val selected = spotId
        if (mode == 0 && selected != null) yesterdaySpotSession(sessions, selected, day) else null
    }
    val repeatSession = yesterdaySession?.takeIf { mode == 0 && activeSpots.any { p -> p.id == spotId } }
    val nothingLogged = mode == 0 && marks.values.all { it == NONE } && (unknown.toIntOrNull() ?: 0) == 0
    val presentCount = marks.count { it.value == PRESENT }
    val eatingCount = marks.count { it.value == EATING }

    Dialog({ if (!saving) onDismiss() }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.92f).windowInsetsPadding(WindowInsets.systemBars).imePadding().clip(RoundedCornerShape(20.dp)).background(Cream),
        ) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Log Bagi Makan", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                IconButton(onDismiss, enabled = !saving) { Icon(Icons.Default.Close, "Tutup") }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WrapFilterChip(mode == 0, { mode = 0 }, "Spot Makan")
                    WrapFilterChip(mode == 1, { mode = 1 }, "Kucing Individu")
                }

                if (mode == 0) {
                    if (activeSpots.isEmpty()) Text("Belum ada spot makan. Tambah spot dulu.", fontSize = 12.sp, color = TextOrange)
                    else Box {
                        OutlinedButton({ spotMenu = true }, Modifier.fillMaxWidth()) {
                            Text(activeSpots.firstOrNull { it.id == spotId }?.name ?: "Pilih spot", Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, null, tint = TextMuted)
                        }
                        DropdownMenu(spotMenu, { spotMenu = false }) {
                            activeSpots.forEach { p ->
                                DropdownMenuItem({ Text(p.name) }, { spotId = p.id; marks = emptyMap(); spotMenu = false })
                            }
                        }
                    }
                    if (repeatSession != null) {
                        OutlinedButton(
                            onClick = {
                                marks = repeatMarks(repeatSession, here.map { it.id }.toSet())
                                unknown = repeatSession.event.unknownCats.toString()
                                foodType = repeatSession.event.foodType
                                quantity = repeatSession.event.quantity
                                unit = repeatSession.event.unit
                                water = repeatSession.event.water
                                cleaned = repeatSession.event.cleaned
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Replay, null, Modifier.size(16.dp), tint = TextMuted)
                            Spacer(Modifier.width(8.dp))
                            Text("Sama seperti semalam", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Box {
                        OutlinedButton({ catMenu = true }, Modifier.fillMaxWidth()) {
                            Text(strays.firstOrNull { it.id == catId }?.name ?: "Pilih kucing", Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, null, tint = TextMuted)
                        }
                        DropdownMenu(catMenu, { catMenu = false }) {
                            strays.forEach { s -> DropdownMenuItem({ Text(s.name) }, { catId = s.id; catMenu = false }) }
                        }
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

                if (mode == 0 && here.isNotEmpty()) {
                    SectionTitle("Siapa ada?")
                    Text("Hadir tak dikira sebagai makan.", fontSize = 12.sp, color = TextMuted, modifier = Modifier.padding(bottom = 4.dp))
                    if (here.size > 3) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(
                            { marks = bulkAllEat(marks, here.map { it.id }) },
                            Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp),
                        ) { Text("Semua makan", fontSize = 13.sp) }
                    }
                    here.forEach { c ->
                        val st = marks[c.id] ?: NONE
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardCream)
                                .border(1.dp, Hairline, RoundedCornerShape(12.dp)).padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StrayAvatar(c, 32); Spacer(Modifier.width(8.dp))
                                Text(c.name, Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                                listOf(NONE to "Tak hadir", PRESENT to "Hadir", EATING to "Makan").forEach { (value, label) ->
                                    val selected = st == value
                                    Box(
                                        Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) ActionTeal else CardCream)
                                            .border(1.dp, if (selected) ActionTeal else Hairline, RoundedCornerShape(10.dp))
                                            .selectable(selected = selected, role = Role.RadioButton) { marks = marks + (c.id to value) },
                                        Alignment.Center,
                                    ) {
                                        Text(
                                            label, fontSize = 12.sp, lineHeight = 16.sp,
                                            color = if (selected) Color.White else Brown,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 2, textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (mode == 0) {
                    Text("Tiada kucing dikaitkan dengan spot ni. Kau masih boleh log dengan bilangan kucing tak dikenali.", fontSize = 11.sp, color = TextMuted)
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Bilangan kucing tak dikenali",
                        fontSize = 13.sp, lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium, color = Brown,
                    )
                    OutlinedTextField(
                        unknown, { unknown = it.filter(Char::isDigit).take(2) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Makanan kering", "Makanan basah", "Campur").forEach { f ->
                        WrapFilterChip(foodType == f, { foodType = f }, f)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Jumlah (pilihan)",
                        fontSize = 13.sp, lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium, color = Brown,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(quantity, { quantity = it }, singleLine = true, modifier = Modifier.weight(1f))
                        Box {
                            OutlinedButton({ unit = when (unit) { "g" -> "paket"; "paket" -> "bekas"; "bekas" -> "can"; else -> "g" } }) { Text(unit) }
                        }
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
                        else Icon(Icons.Default.Add, "Gambar (pilihan)", tint = TextOrange)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(if (photo == null) "Tambah gambar (pilihan)" else "Gambar dah dipilih", fontSize = 12.sp)
                }

                OutlinedTextField(note, { note = it }, label = { Text("Nota (pilihan)") }, minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            if (saveFailed) Text("Rekod tak dapat disimpan. Semak pilihan kau dan cuba lagi.", modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
            if (nothingLogged) Text("Tandakan sekurang-kurangnya seekor kucing, atau isi bilangan kucing tak dikenali.", modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            if (mode == 0 && presentCount + eatingCount > 0) Text(
                "$presentCount hadir · $eatingCount makan",
                fontSize = 12.sp, color = TextMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ActionOrange),
                    enabled = !saving && !nothingLogged && if (mode == 0) activeSpots.any { it.id == spotId } else strays.any { it.id == catId },
                ) { Text(if (saving) "Sedang simpan…" else "Simpan rekod", fontWeight = FontWeight.SemiBold) }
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
        TimePickerDialogBox(
            state = tp,
            onDismiss = { pickTime = false },
            onConfirm = {
                val d = toLocalDate(time)
                time = java.time.LocalDateTime.of(d, java.time.LocalTime.of(tp.hour, tp.minute))
                    .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                pickTime = false
            },
        )
    }
}

@Composable
fun SpotLogDialog(type: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var note by rememberSaveable { mutableStateOf("") }
    val title = if (type == "water") "Isi air bersih" else "Bersihkan kawasan"
    FormDialogFrame(
        title = title,
        onDismiss = onDismiss,
        onConfirm = { onSave(note.trim()); onDismiss() },
    ) {
        Text("Masa sekarang: ${fmtDateTime(System.currentTimeMillis())}", fontSize = 12.sp, color = TextMuted)
        OutlinedTextField(note, { note = it }, label = { Text("Nota (pilihan)") })
    }
}
