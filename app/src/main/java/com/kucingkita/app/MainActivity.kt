package com.kucingkita.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.kucingkita.app.ui.KucingKitaTheme
import androidx.compose.material3.Surface
import com.kucingkita.app.reminder.ensureChannel
import com.kucingkita.app.reminder.scheduleReminders
import com.kucingkita.app.reminder.rescheduleAll
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.kucingkita.app.ui.KucingKitaApp

class MainActivity : ComponentActivity() {
    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureChannel(this)
        scheduleReminders(this)
        lifecycleScope.launch(Dispatchers.IO) { rescheduleAll(this@MainActivity) }
        if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent {
            KucingKitaTheme {
                Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) { KucingKitaApp() }
            }
        }
    }
}
