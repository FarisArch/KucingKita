package com.kucingkita.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.Surface
import androidx.lifecycle.lifecycleScope
import com.kucingkita.app.reminder.EXTRA_CAT_ID
import com.kucingkita.app.reminder.EXTRA_ROUTE
import com.kucingkita.app.reminder.EXTRA_SPOT_ID
import com.kucingkita.app.reminder.ensureChannel
import com.kucingkita.app.reminder.rescheduleAll
import com.kucingkita.app.reminder.scheduleReminders
import com.kucingkita.app.ui.KucingKitaApp
import com.kucingkita.app.ui.KucingKitaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_BACKUP_TITLE = "kucingkita.backupTitle"
        const val EXTRA_BACKUP_MESSAGE = "kucingkita.backupMessage"
    }

    /** Skrin yang diminta oleh notifikasi. Compose membacanya dan terus navigasi. */
    private var startRoute by mutableStateOf<String?>(null)
    private var startCatId by mutableStateOf<Long?>(null)
    private var startSpotId by mutableStateOf<Long?>(null)
    private var backupTitle by mutableStateOf<String?>(null)
    private var backupMessage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureChannel(this)
        scheduleReminders(this)
        lifecycleScope.launch(Dispatchers.IO) { rescheduleAll(this@MainActivity) }
        readTarget(intent)
        readBackupResult(intent)
        setContent {
            KucingKitaTheme {
                Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    KucingKitaApp(
                        startRoute = startRoute,
                        startCatId = startCatId,
                        startSpotId = startSpotId,
                        onStartConsumed = {
                            startRoute = null
                            startCatId = null
                            startSpotId = null
                            // Buang extras supaya onCreate selepas putar semula tidak navigasi lagi.
                            intent?.removeExtra(EXTRA_ROUTE)
                            intent?.removeExtra(EXTRA_CAT_ID)
                            intent?.removeExtra(EXTRA_SPOT_ID)
                        },
                        startupTitle = backupTitle,
                        startupMessage = backupMessage,
                        onStartupConsumed = {
                            backupTitle = null
                            backupMessage = null
                            intent?.removeExtra(EXTRA_BACKUP_TITLE)
                            intent?.removeExtra(EXTRA_BACKUP_MESSAGE)
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readTarget(intent)
        readBackupResult(intent)
    }

    private fun readTarget(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_ROUTE) ?: return
        startRoute = route
        startCatId = intent.getLongExtra(EXTRA_CAT_ID, -1L).takeIf { it >= 0 }
        startSpotId = intent.getLongExtra(EXTRA_SPOT_ID, -1L).takeIf { it >= 0 }
    }

    private fun readBackupResult(intent: Intent?) {
        val title = intent?.getStringExtra(EXTRA_BACKUP_TITLE) ?: return
        backupTitle = title
        backupMessage = intent.getStringExtra(EXTRA_BACKUP_MESSAGE)
    }
}
