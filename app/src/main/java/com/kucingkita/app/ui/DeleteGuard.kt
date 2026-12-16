package com.kucingkita.app.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

/**
 * Satu permintaan padam: mesej pengesahan, tindakan padam, dan pilihan Undo.
 * Undo hanya diisi bila data boleh dimasukkan semula tanpa skema baru.
 */
data class DeletePrompt(
    val title: String,
    val message: String,
    val label: String,
    val onDelete: () -> Unit,
    val undo: (() -> Unit)? = null,
)

@Stable
class DeleteGuardState {
    var prompt by mutableStateOf<DeletePrompt?>(null)
    fun ask(p: DeletePrompt) { prompt = p }
}

@Composable
fun rememberDeleteGuard(): DeleteGuardState = remember { DeleteGuardState() }

/** Dialog pengesahan + Snackbar Undo. Letak sekali di hujung setiap skrin. */
@Composable
fun DeleteGuard(state: DeleteGuardState) {
    // Skop mesti kekal hidup selepas dialog ditutup supaya Snackbar Undo tak dibatalkan.
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val prompt = state.prompt ?: return
    AlertDialog(
        onDismissRequest = { state.prompt = null },
        title = { Text(prompt.title) },
        text = { Text(prompt.message) },
        confirmButton = {
            TextButton({
                state.prompt = null
                prompt.onDelete()
                scope.launch {
                    val result = snackbar.showSnackbar(
                        message = "${prompt.label} dipadam.",
                        actionLabel = if (prompt.undo != null) "Undo" else null,
                        withDismissAction = prompt.undo == null,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) prompt.undo?.invoke()
                }
            }) { Text("Padam", color = LateText) }
        },
        dismissButton = { TextButton({ state.prompt = null }) { Text("Tak jadi") } },
    )
}
