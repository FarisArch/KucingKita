package com.kucingkita.app.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kucingkita.app.data.Cat
import java.io.File

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Balik") }
        else Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).semantics { heading() }, maxLines = 2)
        action()
    }
}

@Composable
fun Card2(modifier: Modifier = Modifier, color: Color = CardCream, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val m = modifier.clip(shape).background(color).border(1.dp, Hairline, shape)
        .let { if (onClick != null) it.heightIn(min = 48.dp).clickable(onClick = onClick) else it }
    Column(m.padding(16.dp), content = content)
}

@Composable
fun Avatar(cat: Cat, size: Int = 56) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Peach), Alignment.Center) {
        val path = cat.photoPath
        if (path != null) AsyncImage(File(path), cat.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(cat.name.take(1).uppercase(), fontSize = (size / 2.2).sp, fontWeight = FontWeight.SemiBold, color = TextOrange)
    }
}

@Composable
fun GenderMark(gender: Int) {
    when (gender) {
        1 -> Text("♂", color = TextMuted, fontSize = 13.sp)
        2 -> Text("♀", color = TextMuted, fontSize = 13.sp)
    }
}

/**
 * Pemilih jantina yang sama untuk kedua-dua dialog kucing.
 * Tiga segmen sama lebar, 48dp tinggi, satu baris tengah, tiada chip yang membalut.
 */
@Composable
fun SexSelector(sex: Int, modifier: Modifier = Modifier, onSex: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0 to "Tak pasti", 1 to "Jantan", 2 to "Betina").forEach { (value, label) ->
            val selected = sex == value
            Box(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (selected) ActionTeal else CardCream)
                    .border(1.dp, if (selected) ActionTeal else Hairline, RoundedCornerShape(10.dp))
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSex(value) }),
                Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 13.sp, lineHeight = 16.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) OnSecondary else Brown,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null, onTrailing: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (trailing != null) TextButton(onTrailing) { Text(trailing, color = ActionTeal, fontSize = 13.sp) }
    }
}

@Composable
fun Empty(msg: String) = Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { Text(msg, textAlign = TextAlign.Center) }

@Composable
fun NoCat(vm: AppViewModel) {
    val id by vm.selectedId.collectAsStateWithLifecycle()
    Empty(if (id == null) "Belum ada kucing lagi. Jom tambah seekor."
          else "Rekod kucing tak dijumpai. Pilih kucing lain dari senarai.")
}

@Composable
fun PrimaryButton(text: String, icon: @Composable () -> Unit = {}, onClick: () -> Unit) = Button(
    onClick, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp),
    colors = ButtonDefaults.buttonColors(containerColor = ActionOrange, contentColor = OnPrimary),
) { icon(); Spacer(Modifier.width(8.dp)); Text(text, fontWeight = FontWeight.SemiBold) }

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
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardCream)
                .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                .clickable { open = true }.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (c != null) {
                Avatar(c, 36)
                Spacer(Modifier.width(8.dp))
            }
            Text(c?.name ?: "Pilih kucing", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (c != null) GenderMark(c.gender)
            Icon(Icons.Default.ArrowDropDown, null, tint = TextMuted)
        }
        DropdownMenu(open, { open = false }) {
            cats.forEach { DropdownMenuItem({ Text(it.name) }, { vm.select(it.id); open = false }) }
        }
    }
}

/**
 * Kad dialog untuk borang. Dialog ini mengikut saiz papan kekunci (IME): kandungan
 * boleh diskrol, jadi medan yang difokus kekal kelihatan dan baris Batal/Simpan
 * sentiasa berada di atas papan kekunci tanpa perlu tutup papan kekunci dulu.
 */
@Composable
fun FormDialogFrame(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmLabel: String = "Simpan",
    confirmEnabled: Boolean = true,
    dismissLabel: String? = "Batal",
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                shape = RoundedCornerShape(20.dp),
                color = CardCream,
                border = BorderStroke(1.dp, Hairline),
            ) {
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp)
                            .semantics { heading(); paneTitle = title },
                    )
                    Column(
                        Modifier.weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = content,
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissLabel != null) TextButton(onDismiss) { Text(dismissLabel) }
                        TextButton(onConfirm, enabled = confirmEnabled) { Text(confirmLabel) }
                    }
                }
            }
        }
    }
}

/** TimePicker in its own dialog, wide enough for the clock face on a 360dp screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialogBox(state: TimePickerState, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = CardCream,
            border = androidx.compose.foundation.BorderStroke(1.dp, Hairline),
        ) {
            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onDismiss) { Text("Batal") }
                    TextButton(onConfirm) { Text("OK") }
                }
            }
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
        d == 0L -> "Hari ni"
        d < 60 -> "Lagi $d hari"
        else -> "Lagi ${d / 30} bulan"
    }
}

/** Snackbar dikongsi seluruh app (Scaffold utama), supaya skrin boleh tawar Undo. */
val LocalSnackbarHostState = androidx.compose.runtime.compositionLocalOf<SnackbarHostState> {
    error("SnackbarHostState belum disediakan")
}

fun notificationsEnabled(ctx: Context): Boolean =
    NotificationManagerCompat.from(ctx).areNotificationsEnabled()

fun openNotificationSettings(ctx: Context) {
    val app = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(app)
    } catch (_: Exception) {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/**
 * Peringatan bila notifikasi dimatikan tetapi jadual masih aktif.
 * Butang membuka tetapan notifikasi app; status disemak semula bila app kembali.
 */
@Composable
fun NotificationsOffBanner(hasSchedule: Boolean, modifier: Modifier = Modifier) {
    if (!hasSchedule) return
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(notificationsEnabled(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { enabled = notificationsEnabled(ctx) }
    if (enabled) return
    Card2(modifier.fillMaxWidth(), LateBg) {
        Text("Notifikasi dimatikan", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = LateText)
        Text("Jadual makan masih aktif, tapi peringatan takkan muncul. Benarkan notifikasi untuk KucingKita.", fontSize = 12.sp, color = Brown)
        TextButton({ openNotificationSettings(ctx) }) { Text("Buka tetapan notifikasi", color = LateText) }
    }
}
