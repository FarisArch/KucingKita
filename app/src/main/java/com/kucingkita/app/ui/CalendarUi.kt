package com.kucingkita.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kucingkita.app.data.*
import java.time.LocalDate
import java.time.YearMonth

private val bulan = listOf("Januari", "Februari", "Mac", "April", "Mei", "Jun", "Julai", "Ogos", "September", "Oktober", "November", "Disember")
private val hari = listOf("Isn", "Sel", "Rab", "Kha", "Jum", "Sab", "Aha")
private val hariPenuh = listOf("Isnin", "Selasa", "Rabu", "Khamis", "Jumaat", "Sabtu", "Ahad")

// Sel kepala kalendar hanya selebar 1/7 kad. Hadkan pembesaran teks (12sp -> 15sp
// berkesan) supaya singkatan tiga huruf muat dalam lajur pada 320-360dp; nama penuh
// kekal untuk pembaca skrin.
private const val HEADER_MAX_SCALE = 1.25f

enum class EvType(val label: String) {
    VET("Vet"), MAKAN("Makan"), BERAT("Berat"), BDAY("Hari jadi")
}

data class CalEvent(val date: LocalDate, val type: EvType, val title: String, val sub: String)

fun buildEvents(cat: Cat, feeds: List<FeedingLog>, weights: List<WeightLog>, vets: List<VetRecord>, month: YearMonth): List<CalEvent> {
    val out = mutableListOf<CalEvent>()
    feeds.forEach {
        val d = toLocalDate(it.timeMillis)
        if (YearMonth.from(d) == month) out += CalEvent(d, EvType.MAKAN, "Makan: ${it.food}", fmtTime(it.timeMillis) + (it.amountGrams?.let { g -> " · $g g" } ?: ""))
    }
    weights.forEach {
        val d = toLocalDate(it.timeMillis)
        if (YearMonth.from(d) == month) out += CalEvent(d, EvType.BERAT, "Timbang: %.2f kg".format(it.kg), "")
    }
    vets.forEach {
        val due = it.nextDueMillis ?: return@forEach
        val d = toLocalDate(due)
        if (YearMonth.from(d) == month) out += CalEvent(d, EvType.VET, it.title, if (it.done) "Dah siap" else it.notes.ifBlank { "Belum siap" })
    }
    cat.birthDateMillis?.let {
        val b = toLocalDate(it)
        val age = month.year - b.year
        if (b.monthValue == month.monthValue && b.dayOfMonth <= month.lengthOfMonth() && age >= 0)
            out += CalEvent(month.atDay(b.dayOfMonth), EvType.BDAY, if (age == 0) "${cat.name} lahir" else "Hari jadi ${cat.name} ke-$age", "")
    }
    return out
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatCalendar(cat: Cat, feeds: List<FeedingLog>, weights: List<WeightLog>, vets: List<VetRecord>) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selDay by remember { mutableStateOf(LocalDate.now()) }
    val events = remember(cat, feeds, weights, vets, month) { buildEvents(cat, feeds, weights, vets, month) }
    val palette = LocalKkPalette.current
    val today = LocalDate.now()

    fun go(m: YearMonth) { month = m; selDay = if (m == YearMonth.now()) today else m.atDay(1) }

    Card2(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ go(month.minusMonths(1)) }) { Icon(Icons.Default.ChevronLeft, "Bulan sebelumnya") }
            Text("${bulan[month.monthValue - 1]} ${month.year}", Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
            IconButton({ go(month.plusMonths(1)) }) { Icon(Icons.Default.ChevronRight, "Bulan seterusnya") }
        }
        val fontScale = LocalDensity.current.fontScale
        val headerScale = minOf(fontScale, HEADER_MAX_SCALE) / fontScale
        Row(Modifier.fillMaxWidth()) {
            hari.forEachIndexed { i, short ->
                Text(
                    short,
                    Modifier.weight(1f).semantics { contentDescription = hariPenuh[i] },
                    textAlign = TextAlign.Center,
                    fontSize = (12f * headerScale).sp,
                    lineHeight = (16f * headerScale).sp,
                    letterSpacing = 0.sp,
                    color = TextTeal,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        val offset = month.atDay(1).dayOfWeek.value - 1
        val rows = (offset + month.lengthOfMonth() + 6) / 7
        for (r in 0 until rows) Row(Modifier.fillMaxWidth().height(48.dp)) {
            for (c in 0 until 7) {
                val dayNum = r * 7 + c - offset + 1
                if (dayNum < 1 || dayNum > month.lengthOfMonth()) { Spacer(Modifier.weight(1f)); continue }
                val date = month.atDay(dayNum)
                val dayEvents = events.filter { it.date == date }
                val dots = dayEvents.map { it.type }.distinct().take(3)
                val isSel = date == selDay
                val dayLabel = "${date.dayOfMonth} ${bulan[date.monthValue - 1]}"
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .selectable(selected = isSel, role = Role.Button) { selDay = date }
                        .semantics {
                            contentDescription = if (dayEvents.isEmpty()) dayLabel
                            else "$dayLabel, ${dayEvents.size} rekod: ${dots.joinToString(", ") { markerA11yLabel(it) }}"
                        }
                        .padding(2.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) CalendarSelectedCell else Color.Transparent)
                        .let { if (date == today && !isSel) it.border(1.dp, ActionOrange, RoundedCornerShape(10.dp)) else it },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Text("$dayNum", fontSize = 14.sp, lineHeight = 16.sp, color = if (isSel) CalendarSelectedText else Brown, fontWeight = if (date == today) FontWeight.SemiBold else FontWeight.Normal)
                    Row(
                        Modifier.height(10.dp).padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        dots.forEach { type -> EventMarker(type, selected = isSel, accessibleLabel = false) }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EvType.values().forEach {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EventMarker(it); Spacer(Modifier.width(4.dp)); Text(it.label, fontSize = 11.sp, color = TextMuted)
                }
            }
        }
    }
    val dayEvents = events.filter { it.date == selDay }
    Text(
        if (selDay == today) "Hari ni" else "${selDay.dayOfMonth} ${bulan[selDay.monthValue - 1]}",
        Modifier.padding(top = 12.dp, bottom = 8.dp), fontWeight = FontWeight.SemiBold,
    )
    if (dayEvents.isEmpty()) Text("Takde apa-apa untuk ${cat.name} hari ni.", fontSize = 13.sp, color = TextMuted)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        dayEvents.forEach { e ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardCream)
                    .border(1.dp, Hairline, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(4.dp).height(32.dp).clip(RoundedCornerShape(2.dp)).background(markerColor(e.type, palette)))
                Spacer(Modifier.width(12.dp))
                Column { Text(e.title, fontWeight = FontWeight.SemiBold); if (e.sub.isNotBlank()) Text(e.sub, fontSize = 12.sp, color = TextMuted) }
            }
        }
    }
}
