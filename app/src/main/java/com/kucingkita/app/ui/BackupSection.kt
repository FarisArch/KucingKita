package com.kucingkita.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kucingkita.app.backup.suggestedBackupFileName

@Composable
fun BackupSection(vm: AppViewModel) {
    val state by vm.backupState.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.stageImport(uri)
    }

    Card2(Modifier.fillMaxWidth()) {
        Text("Backup & pulih", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(
            "Simpan semua rekod dan gambar dalam satu fail .zip. Boleh pulih balik bila tukar phone atau data hilang.",
            fontSize = 12.sp, color = TextMuted, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(10.dp))
        PrimaryButton("Simpan Backup") {
            exportLauncher.launch(suggestedBackupFileName(System.currentTimeMillis()))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            { importLauncher.launch(arrayOf("*/*")) },
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Pulih dari Backup", fontWeight = FontWeight.SemiBold)
        }
        Text(
            "Fail backup pergi kat lokasi yang kau pilih je. Untuk fail manual ni, takde apa dihantar ke server. Ni lain dengan backup automatik Android, yang boleh salin data app ke Google Drive kau sendiri kalau backup tu hidup dalam tetapan phone.",
            fontSize = 11.sp, color = TextMuted, modifier = Modifier.padding(top = 8.dp),
        )
    }

    when (val s = state) {
        BackupState.Idle -> Unit
        is BackupState.Working -> BackupWorkingDialog(s.work)
        is BackupState.ConfirmRestore -> FormDialogFrame(
            title = "Pulihkan backup?",
            onDismiss = { vm.cancelImport() },
            onConfirm = { vm.confirmRestore() },
            confirmLabel = "Ya, pulihkan",
        ) {
            Text("Semua data sekarang (kucing, spot, log, dan gambar) akan diganti dengan backup ni. Data sekarang takkan disimpan.")
            Text("Backup dibuat: ${fmtDateTime(s.createdAtMillis)}", fontSize = 12.sp, color = TextMuted)
        }
        is BackupState.Message -> FormDialogFrame(
            title = s.title,
            onDismiss = { vm.clearBackupMessage() },
            onConfirm = { vm.clearBackupMessage() },
            confirmLabel = "OK",
            dismissLabel = null,
        ) {
            Text(s.body)
        }
    }
}

@Composable
private fun BackupWorkingDialog(work: BackupWork) {
    val text = when (work) {
        BackupWork.EXPORT -> "Tengah siapkan backup... Jangan tutup app."
        BackupWork.CHECK -> "Tengah periksa fail backup..."
        BackupWork.RESTORE -> "Tengah pulihkan data... Jangan tutup app."
    }
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp).semantics { paneTitle = text },
                shape = RoundedCornerShape(20.dp),
                color = CardCream,
                border = BorderStroke(1.dp, Hairline),
            ) {
                Column(
                    Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = ActionOrange)
                    Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
