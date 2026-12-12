package com.kucingkita.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import kotlinx.coroutines.launch
import java.io.File

/** TNR: status dari rekod sebenar. "Tak pasti" diasingkan dari "belum neuter". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TnrScreen(vm: AppViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())
    val spots by vm.spots.collectAsStateWithLifecycle(emptyList())
    val catSpots by vm.catSpots.collectAsStateWithLifecycle(emptyList())
    val day by vm.localDay.collectAsStateWithLifecycle(localDayAt(System.currentTimeMillis()))
    var statusFilter by rememberSaveable { mutableStateOf(-1) }
    var spotFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editing = strays.firstOrNull { it.id == editingId }

    val known = strays.filter { it.tnrStatus != Tnr.TAK_PASTI }
    val neutered = strays.count { it.tnrStatus == Tnr.DAH_NEUTER }
    val filtered = strays.filter { s ->
        (statusFilter < 0 || s.tnrStatus == statusFilter) &&
            (spotFilter == null || spotsOfCat(catSpots, spots, s.id).any { it.id == spotFilter })
    }

    Column {
        TopBar("TNR (Pemandulan)", onBack)
        LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card2(Modifier.fillMaxWidth()) {
                    Text("Kemajuan pemandulan", fontSize = 13.sp, color = TextMuted)
                    Text(
                        "$neutered / ${known.size} dah neuter",
                        fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TextTeal, style = TabularNums,
                    )
                    Spacer(Modifier.height(8.dp))
                    SimpleProgress(if (known.isEmpty()) 0f else neutered.toFloat() / known.size)
                    Text(
                        if (known.isEmpty()) "Belum ada rekod status. Tekan kucing untuk kemas kini status TNR."
                        else "${known.size - neutered} lagi belum selesai · ${strays.count { it.tnrStatus == Tnr.TAK_PASTI }} status tak pasti",
                        fontSize = 11.sp, color = TextMuted,
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterPill("Semua (${strays.size})", statusFilter < 0) { statusFilter = -1 }
                    Tnr.labels.forEachIndexed { i, l ->
                        FilterPill("$l (${strays.count { it.tnrStatus == i }})", statusFilter == i) { statusFilter = i }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterPill("Semua spot", spotFilter == null) { spotFilter = null }
                    spots.forEach { p -> FilterPill(p.name, spotFilter == p.id) { spotFilter = p.id } }
                }
            }
            if (filtered.isEmpty()) item { Empty("Tiada kucing untuk tapisan ni.") }
            items(filtered, key = { it.id }) { s ->
                val (fg, bg) = tnrColors(s.tnrStatus)
                Card2(Modifier.fillMaxWidth(), onClick = { editingId = s.id }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StrayAvatar(s, 44); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                spotsOfCat(catSpots, spots, s.id).joinToString(", ") { it.name }.ifBlank { "Tiada spot" },
                                fontSize = 12.sp, color = TextMuted,
                            )
                            s.tnrFollowUpMillis?.let {
                                val late = tnrFollowUpOverdue(s, day)
                                Text(
                                    tnrFollowUpText(s, day),
                                    fontSize = 11.sp,
                                    color = if (late) LateText else TextOrange,
                                )
                            }
                        }
                        StrayBadge(Tnr.label(s.tnrStatus), fg, bg)
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
    editing?.let { s ->
        TnrDialog(vm, s, { editingId = null }) { updated -> vm.updateStray(updated, spotsOfCat(catSpots, spots, s.id).map { it.id }); editingId = null }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TnrDialog(vm: AppViewModel, stray: StrayCat, onDismiss: () -> Unit, onSave: (StrayCat) -> Unit) {
    var status by rememberSaveable { mutableIntStateOf(stray.tnrStatus) }
    var date by rememberSaveable { mutableStateOf(stray.tnrDateMillis) }
    var clinic by rememberSaveable { mutableStateOf(stray.clinic) }
    var cost by rememberSaveable { mutableStateOf(stray.tnrCostRm?.toString() ?: "") }
    var notes by rememberSaveable { mutableStateOf(stray.tnrNotes) }
    var photo by rememberSaveable { mutableStateOf(stray.tnrPhotoPath) }
    var followUp by rememberSaveable { mutableStateOf(stray.tnrFollowUpMillis) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickFollow by rememberSaveable { mutableStateOf(false) }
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
        title = "TNR · ${stray.name}",
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                stray.copy(
                    tnrStatus = status,
                    neutered = status == Tnr.DAH_NEUTER,
                    tnrDateMillis = date,
                    neuterDateMillis = date,
                    clinic = clinic.trim(),
                    tnrCostRm = cost.toDoubleOrNull(),
                    tnrPhotoPath = photo,
                    tnrNotes = notes.trim(),
                    tnrFollowUpMillis = followUp,
                    procedure = if (status == Tnr.DAH_NEUTER) "TNR (Trap–Neuter–Return)" else stray.procedure,
                )
            )
        },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tnr.labels.forEachIndexed { i, l -> FilterChip(status == i, { status = i }, label = { Text(l) }) }
        }
        if (status == Tnr.DAH_NEUTER || status == Tnr.PEMULIHAN) {
            OutlinedButton({ pickDate = true }) { Text(date?.let { "Tarikh prosedur: ${fmtDate(it)}" } ?: "Tarikh prosedur") }
            OutlinedTextField(clinic, { clinic = it }, label = { Text("Klinik") }, singleLine = true)
            OutlinedTextField(
                cost, { cost = it.filter { c -> c.isDigit() || c == '.' } },
                label = { Text("Kos (RM)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Peach).clickable {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, Alignment.Center) {
                    if (photo != null) AsyncImage(File(photo!!), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(Icons.Default.Add, "Gambar rekod", tint = TextOrange)
                }
                Spacer(Modifier.width(12.dp))
                Text(if (photo == null) "Gambar rekod (pilihan)" else "Tukar gambar", fontSize = 12.sp)
            }
        }
        OutlinedButton({ pickFollow = true }, Modifier.heightIn(min = 48.dp)) { Text(followUp?.let { "Susulan: ${fmtDate(it)}" } ?: "Peringatan susulan (pilihan)") }
        if (followUp != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Susulan masih terbuka", fontSize = 12.sp, color = TextMuted, modifier = Modifier.weight(1f))
                TextButton({ followUp = null }) { Text("Tandakan selesai", color = ActionTeal, fontSize = 13.sp) }
            }
        }
        OutlinedTextField(notes, { notes = it }, label = { Text("Nota (pilihan)") }, minLines = 1, maxLines = 3)
    }
    if (pickDate) {
        val st = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = { TextButton({ st.selectedDateMillis?.let { date = pickedToLocal(it) }; pickDate = false }) { Text("OK") } },
            dismissButton = { TextButton({ pickDate = false }) { Text("Batal") } },
        ) { DatePicker(st) }
    }
    if (pickFollow) {
        val st = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickFollow = false },
            confirmButton = { TextButton({ st.selectedDateMillis?.let { followUp = pickedToLocal(it) }; pickFollow = false }) { Text("OK") } },
            dismissButton = { TextButton({ pickFollow = false }) { Text("Batal") } },
        ) { DatePicker(st) }
    }
}
