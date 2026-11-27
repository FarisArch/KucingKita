package com.kucingkita.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kucingkita.app.data.*
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun StrayAvatar(s: StrayCat, size: Int) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(TealLight), Alignment.Center) {
        val p = s.photoPath
        if (p != null) AsyncImage(File(p), s.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(s.name.take(1).uppercase(), fontSize = (size / 2.4).sp, fontWeight = FontWeight.Bold, color = Teal)
    }
}

@Composable
fun StrayBadge(text: String, color: Color = Teal, bg: Color = TealLight) = Text(
    text, fontSize = 11.sp, color = color,
    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp),
)

@Composable
fun StatTile(value: String, label: String, tint: Color = Teal) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = tint)
        Text(label, fontSize = 10.sp, textAlign = TextAlign.Center, color = Brown, lineHeight = 12.sp)
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text, fontSize = 12.sp,
        color = if (selected) Color.White else Brown,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (selected) Teal else Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
fun ActionChip(text: String, icon: String, onClick: () -> Unit, container: Color = Peach, content: Color = Brown) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).background(container).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 14.sp)
        Spacer(Modifier.width(5.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = content, maxLines = 1)
    }
}

@Composable
fun SimpleProgress(fraction: Float, tint: Color = Teal) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(6.dp)).background(Peach)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(6.dp)).background(tint))
    }
}

fun lastSeenText(ms: Long?): String {
    if (ms == null) return "Belum jumpa lagi"
    val d = ChronoUnit.DAYS.between(toLocalDate(ms), LocalDate.now())
    return when {
        d <= 0L -> "Hari ni"
        d == 1L -> "Semalam"
        d < 7 -> "$d hari lepas"
        else -> fmtDate(ms)
    }
}

fun daysSince(ms: Long): Long = ChronoUnit.DAYS.between(toLocalDate(ms), LocalDate.now())

fun spotName(spots: List<Spot>, id: Long?): String = spots.firstOrNull { it.id == id }?.name ?: "Tiada spot"

fun catsAtSpot(catSpots: List<CatSpot>, strays: List<StrayCat>, spotId: Long): List<StrayCat> {
    val ids = catSpots.filter { it.spotId == spotId }.map { it.strayId }.toSet()
    return strays.filter { it.id in ids }
}

fun spotsOfCat(catSpots: List<CatSpot>, spots: List<Spot>, strayId: Long): List<Spot> {
    val ids = catSpots.filter { it.strayId == strayId }.map { it.spotId }.toSet()
    return spots.filter { it.id in ids }
}

fun lastFeedForSpot(events: List<FeedEvent>, spotId: Long): FeedEvent? =
    events.filter { it.spotId == spotId }.maxByOrNull { it.timeMillis }

fun fedTodayAt(events: List<FeedEvent>, spotId: Long): FeedEvent? =
    events.filter { it.spotId == spotId && it.timeMillis >= todayStart() }.maxByOrNull { it.timeMillis }

fun coordsText(lat: Double?, lon: Double?): String =
    if (lat == null || lon == null) "Tiada koordinat" else "%.5f, %.5f".format(lat, lon)

fun sexText(sex: Int): String = when (sex) {
    1 -> "Jantan"
    2 -> "Betina"
    else -> "Tak pasti"
}

fun sexSymbol(sex: Int): String = when (sex) {
    1 -> "♂"
    2 -> "♀"
    else -> "?"
}

fun tnrColors(status: Int): Pair<Color, Color> = when (status) {
    Tnr.DAH_NEUTER -> Teal to TealLight
    Tnr.PEMULIHAN -> Color(0xFFB8860B) to Color(0xFFFDF3D5)
    Tnr.DAH_PLAN -> Orange to Peach
    Tnr.BELUM -> Color(0xFFC0392B) to Color(0xFFFBE0DC)
    else -> Brown to Color(0xFFEFE6DC)
}

fun distText(meters: Double): String =
    if (meters < 1000) "±${meters.toInt()} m" else "±%.1f km".format(meters / 1000)

@Composable
fun RowItem(title: String, main: String, note: String, onDelete: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 11.sp, color = Teal)
            Text(main, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (note.isNotBlank()) Text(note, fontSize = 12.sp)
        }
        if (onDelete != null) IconButton(onDelete) { Icon(Icons.Default.Close, "Padam", modifier = Modifier.size(16.dp)) }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

