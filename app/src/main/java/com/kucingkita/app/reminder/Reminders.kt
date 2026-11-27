package com.kucingkita.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kucingkita.app.data.AppDb
import java.util.concurrent.TimeUnit

private const val CHANNEL = "vet_due"

class VetReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val dao = AppDb.get(applicationContext).dao()
        val until = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(2)
        val due = dao.dueVets(until)
        if (due.isEmpty()) return Result.success()
        ensureChannel(applicationContext)
        val granted = Build_SDK_ok(applicationContext)
        if (!granted) return Result.success()
        due.forEach { v ->
            val cat = dao.catOnce(v.catId)?.name ?: "your cat"
            val n = NotificationCompat.Builder(applicationContext, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Vet reminder: $cat")
                .setContentText("${v.title} is due soon")
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(applicationContext).notify(v.id.toInt(), n)
        }
        return Result.success()
    }
}

@Suppress("FunctionName")
private fun Build_SDK_ok(ctx: Context): Boolean =
    android.os.Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

fun ensureChannel(ctx: Context) {
    val nm = ctx.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(
        NotificationChannel(CHANNEL, "Vet reminders", NotificationManager.IMPORTANCE_DEFAULT)
    )
}

fun scheduleReminders(ctx: Context) {
    val req = PeriodicWorkRequestBuilder<VetReminderWorker>(1, TimeUnit.DAYS).build()
    WorkManager.getInstance(ctx)
        .enqueueUniquePeriodicWork("vet_reminders", ExistingPeriodicWorkPolicy.KEEP, req)
}
