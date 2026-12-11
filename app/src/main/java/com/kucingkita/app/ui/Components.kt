package com.kucingkita.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kucingkita.app.data.Cat
import java.io.File
import java.util.concurrent.TimeUnit

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Balik") }
        else Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action()
    }
}

@Composable
fun Card2(modifier: Modifier = Modifier, color: Color = CardCream, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val m = modifier.clip(RoundedCornerShape(18.dp)).background(color)
        .let { if (onClick != null) it.heightIn(min = 48.dp).clickable(onClick = onClick) else it }
    Column(m.padding(14.dp), content = content)
}

@Composable
fun Avatar(cat: Cat, size: Int = 56) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Peach), Alignment.Center) {
        val path = cat.photoPath
        if (path != null) AsyncImage(File(path), cat.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(cat.name.take(1).uppercase(), fontSize = (size / 2.2).sp, fontWeight = FontWeight.Bold, color = Orange)
    }
}

@Composable
fun GenderMark(gender: Int) {
    when (gender) {
        1 -> Text("♂", color = Color(0xFF3B82C4), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        2 -> Text("♀", color = Color(0xFFE05A8A), fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

/**
 * Pemilih jantina yang sama untuk kedua-dua dialog kucing.
 * Tiga segmen sama lebar dan sama tinggi, satu baris tengah, tiada chip yang membalut.
 */
@Composable
fun SexSelector(sex: Int, modifier: Modifier = Modifier, onSex: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to "Tak pasti", 1 to "♂ Jantan", 2 to "♀ Betina").forEach { (value, label) ->
            val selected = sex == value
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (selected) ActionTeal else CardCream)
                    .border(1.dp, if (selected) ActionTeal else Peach, RoundedCornerShape(10.dp))
                    .clickable { onSex(value) },
                Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) Color.White else Brown,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null, onTrailing: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (trailing != null) TextButton(onTrailing) { Text(trailing, color = ActionTeal, fontSize = 13.sp) }
    }
}

@Composable
fun Empty(msg: String) = Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { Text(msg, textAlign = TextAlign.Center) }

@Composable
fun NoCat(vm: AppViewModel) {
    val id by vm.selectedId.collectAsStateWithLifecycle()
    Empty(if (id == null) "Belum ada kucing lagi. Jom tambah seekor! 🐱"
          else "Rekod kucing tak dijumpai. Pilih kucing lain dari senarai.")
}

@Composable
fun PrimaryButton(text: String, icon: @Composable () -> Unit = {}, onClick: () -> Unit) = Button(
    onClick, Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp),
    colors = ButtonDefaults.buttonColors(containerColor = ActionOrange),
) { icon(); Spacer(Modifier.width(6.dp)); Text(text, fontWeight = FontWeight.SemiBold) }

/** Pemilih kucing (dropdown) macam dalam mockup. */
@Composable
fun CatSwitcher(vm: AppViewModel) {
    val cats by vm.cats.collectAsStateWithLifecycle(emptyList())
    val sel by vm.selected.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    if (cats.isEmpty()) return
    val c = sel
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable { open = true }.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (c != null) {
                Avatar(c, 36)
                Spacer(Modifier.width(10.dp))
            }
            Text(c?.name ?: "Pilih kucing", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (c != null) GenderMark(c.gender)
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(open, { open = false }) {
            cats.forEach { DropdownMenuItem({ Text(it.name) }, { vm.select(it.id); open = false }) }
        }
    }
}

fun daysUntil(ms: Long): Long {
    val today = java.time.LocalDate.now()
    return java.time.temporal.ChronoUnit.DAYS.between(today, toLocalDate(ms))
}

fun dueLabel(ms: Long): String {
    val d = daysUntil(ms)
    return when {
        d < 0 -> "Dah lewat ${-d} hari"
        d == 0L -> "Hari ni!"
        d < 60 -> "Lagi $d hari"
        else -> "Lagi ${d / 30} bulan"
    }
}
