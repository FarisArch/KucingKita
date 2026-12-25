package com.kucingkita.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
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
        else Text(s.name.take(1).uppercase(), fontSize = (size / 2.4).sp, fontWeight = FontWeight.SemiBold, color = TextTeal)
    }
}

@Composable
fun StrayBadge(text: String, color: Color = TextTeal, bg: Color = TealLight) = Text(
    text, fontSize = 11.sp, color = color,
    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp),
)

@Composable
fun StatTile(value: String, label: String, tint: Color = ActionTeal) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(12.dp))
            .background(CardCream).border(1.dp, Hairline, RoundedCornerShape(12.dp))
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = tint, style = TabularNums)
        Text(label, fontSize = 11.sp, textAlign = TextAlign.Center, color = TextMuted, lineHeight = 14.sp)
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) ActionTeal else CardCream)
            .border(1.dp, if (selected) ActionTeal else Hairline, RoundedCornerShape(10.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, fontSize = 13.sp,
            color = if (selected) OnSecondary else Brown,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/**
 * Chip pilihan yang membesar bila teks sistem dibesarkan. M3 FilterChip
 * dikunci pada 32dp, jadi labelnya terpotong pada 2x; ini membalut label
 * dan mengekalkan sasaran sentuh 48dp.
 */
@Composable
fun WrapFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) Peach else Color.Transparent)
            .border(1.dp, if (selected) ActionOrange else Hairline, RoundedCornerShape(10.dp))
            .selectable(selected = selected, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, textAlign = TextAlign.Center,
            color = if (selected) TextOrange else Brown,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
fun ActionChip(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = Peach,
    content: Color = Brown,
) {
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(container).heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = content, maxLines = 2)
    }
}

@Composable
fun SimpleProgress(fraction: Float, tint: Color = ActionTeal) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Peach)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(tint))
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

/** Stray list row wording: today's last-seen is stated as "Dilihat hari ni", not bare "Hari ni". */
fun straySeenText(ms: Long?): String =
    if (ms != null && daysSince(ms) <= 0L) "Dilihat hari ni" else lastSeenText(ms)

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


fun coordsText(lat: Double?, lon: Double?): String =
    if (lat == null || lon == null) "Tiada koordinat" else "%.5f, %.5f".format(lat, lon)

/** Feed history amount: omit the unit when no amount was recorded, e.g. "Makanan kering". */
fun feedAmountText(foodType: String, quantity: String, unit: String): String {
    val food = foodType.trim()
    val q = quantity.trim()
    if (q.isEmpty()) return food
    return listOf(food, q, unit.trim()).filter { it.isNotEmpty() }.joinToString(" ")
}

/** Owned-cat feed log has an optional gram amount; same rule: no dangling unit without amount. */
fun ownedFeedAmountText(food: String, amountGrams: Int?): String =
    feedAmountText(food, amountGrams?.toString() ?: "", "g")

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

@Composable
fun tnrColors(status: Int): Pair<Color, Color> = when (status) {
    Tnr.DAH_NEUTER -> TextTeal to TealLight
    Tnr.PEMULIHAN -> RecoveryText to RecoveryBg
    Tnr.DAH_PLAN -> TextOrange to Peach
    Tnr.BELUM -> LateText to LateBg
    else -> TextMuted to NeutralBadgeBg
}

fun distText(meters: Double): String =
    if (meters < 1000) "±${meters.toInt()} m" else "±%.1f km".format(meters / 1000)

@Composable
fun RowItem(title: String, main: String, note: String, onDelete: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 11.sp, color = TextTeal)
            Text(main, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (note.isNotBlank()) Text(note, fontSize = 12.sp, color = TextMuted)
        }
        if (onDelete != null) IconButton(onDelete) { Icon(Icons.Default.Close, "Padam rekod ini", modifier = Modifier.size(16.dp)) }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp, color = TextMuted)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
