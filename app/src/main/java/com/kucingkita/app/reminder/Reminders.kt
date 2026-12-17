package com.kucingkita.app.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kucingkita.app.MainActivity
import com.kucingkita.app.data.AppDb
import com.kucingkita.app.data.EXTRA_FEED_GRAMS
import com.kucingkita.app.data.EXTRA_FEED_HOUR
import com.kucingkita.app.data.EXTRA_FEED_LABEL
import com.kucingkita.app.data.EXTRA_FEED_MINUTE
import com.kucingkita.app.data.EXTRA_FEED_OCCURRENCE
import com.kucingkita.app.data.EXTRA_FEED_OWNER_ID
import com.kucingkita.app.data.EXTRA_FEED_SCHEDULE_ID
import com.kucingkita.app.data.EXTRA_FEED_TRIGGER_AT
import com.kucingkita.app.data.FeedAction
import com.kucingkita.app.data.FeedingSchedule
import com.kucingkita.app.data.NO_FEED_GRAMS
import com.kucingkita.app.data.OwnedFeedAction
import com.kucingkita.app.data.SpotFeedAction
import com.kucingkita.app.data.SpotSchedule
import com.kucingkita.app.data.feedActionIntentAction
import com.kucingkita.app.data.feedActionRequestCode
import com.kucingkita.app.data.feedActionTokenUri
import com.kucingkita.app.data.feedOccurrenceForNotification
import com.kucingkita.app.data.ownedFeedNotificationId
import com.kucingkita.app.data.spotFeedNotificationId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val CH_VET = "vet_due"
private const val CH_FEED = "feed_time"

/** Extras yang dibaca MainActivity untuk buka skrin yang betul bila notifikasi disentuh. */
const val EXTRA_ROUTE = "kucingkita.route"
const val EXTRA_CAT_ID = "kucingkita.catId"
const val EXTRA_SPOT_ID = "kucingkita.spotId"

private fun contentIntent(
    ctx: Context,
    requestCode: Int,
    route: String,
    catId: Long? = null,
    spotId: Long? = null,
): PendingIntent {
    val intent = Intent(ctx, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_ROUTE, route)
        catId?.let { putExtra(EXTRA_CAT_ID, it) }
        spotId?.let { putExtra(EXTRA_SPOT_ID, it) }
    }
    return PendingIntent.getActivity(
        ctx, requestCode, intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun feedDonePendingIntent(ctx: Context, action: FeedAction): PendingIntent {
    val intent = Intent(ctx, FeedActionReceiver::class.java).apply {
        this.action = feedActionIntentAction(action.kind)
        // URI ikut kejadian + FLAG_CANCEL_CURRENT: setiap kejadian ada token immutable sendiri,
        // jadi notifikasi baharu tidak menimpa extras token lama.
        data = Uri.parse(feedActionTokenUri(action.kind, action.scheduleId, action.occurrenceMillis))
        putExtra(EXTRA_FEED_SCHEDULE_ID, action.scheduleId)
        putExtra(EXTRA_FEED_OCCURRENCE, action.occurrenceMillis)
        when (action) {
            is OwnedFeedAction -> {
                putExtra(EXTRA_FEED_OWNER_ID, action.catId)
                putExtra(EXTRA_FEED_HOUR, action.hour)
                putExtra(EXTRA_FEED_MINUTE, action.minute)
                putExtra(EXTRA_FEED_LABEL, action.label)
                putExtra(EXTRA_FEED_GRAMS, action.grams ?: NO_FEED_GRAMS)
            }
            is SpotFeedAction -> {
                putExtra(EXTRA_FEED_OWNER_ID, action.spotId)
                putExtra(EXTRA_FEED_HOUR, action.hour)
                putExtra(EXTRA_FEED_MINUTE, action.minute)
                putExtra(EXTRA_FEED_LABEL, action.label)
            }
        }
    }
    return PendingIntent.getBroadcast(
        ctx,
        feedActionRequestCode(action.kind, action.scheduleId),
        intent,
        PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private fun canNotify(ctx: Context): Boolean =
    android.os.Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

fun ensureChannel(ctx: Context) {
    val nm = ctx.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(CH_VET, "Peringatan vet", NotificationManager.IMPORTANCE_DEFAULT))
    nm.createNotificationChannel(NotificationChannel(CH_FEED, "Masa makan", NotificationManager.IMPORTANCE_HIGH))
}

// ---------- Vet (semakan harian) ----------

class VetReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val dao = AppDb.get(applicationContext).dao()
        val due = dao.dueVets(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(2))
        if (due.isEmpty() || !canNotify(applicationContext)) return Result.success()
        ensureChannel(applicationContext)
        due.forEach { v ->
            val cat = dao.catOnce(v.catId)?.name ?: "Kucing kau"
            val n = NotificationCompat.Builder(applicationContext, CH_VET)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("$cat ada hal dengan vet \uD83E\uDE7A")
                .setContentText("${v.title} dah dekat, jangan lupa tau!")
                .setContentIntent(contentIntent(applicationContext, 10_000 + v.id.toInt(), "vet", catId = v.catId))
                .setAutoCancel(true).build()
            if (
                android.os.Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                NotificationManagerCompat.from(applicationContext).notify(v.id.toInt(), n)
            }
        }
        return Result.success()
    }
}

fun scheduleReminders(ctx: Context) {
    val req = PeriodicWorkRequestBuilder<VetReminderWorker>(1, TimeUnit.DAYS).build()
    WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("vet_reminders", ExistingPeriodicWorkPolicy.KEEP, req)
}

// ---------- Jadual makan (penggera harian) ----------

private fun feedIntent(ctx: Context, id: Long, triggerAtMillis: Long = -1L) = PendingIntent.getBroadcast(
    ctx, id.toInt(),
    Intent(ctx, FeedReceiver::class.java).putExtra("id", id).putExtra(EXTRA_FEED_TRIGGER_AT, triggerAtMillis),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

private fun nextTrigger(h: Int, m: Int): Long {
    val c = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    if (c.timeInMillis <= System.currentTimeMillis() + 1000) c.add(Calendar.DAY_OF_YEAR, 1)
    return c.timeInMillis
}

fun scheduleFeed(ctx: Context, s: FeedingSchedule) {
    val am = ctx.getSystemService(AlarmManager::class.java)
    val trigger = nextTrigger(s.hour, s.minute)
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, feedIntent(ctx, s.id, trigger))
}

fun cancelFeed(ctx: Context, id: Long) {
    ctx.getSystemService(AlarmManager::class.java).cancel(feedIntent(ctx, id))
}

private fun spotFeedIntent(ctx: Context, id: Long, triggerAtMillis: Long = -1L) = PendingIntent.getBroadcast(
    ctx, (500_000 + id).toInt(),
    Intent(ctx, FeedReceiver::class.java).putExtra("id", id).putExtra("type", "spot")
        .putExtra(EXTRA_FEED_TRIGGER_AT, triggerAtMillis),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

fun scheduleSpotFeed(ctx: Context, s: SpotSchedule) {
    val trigger = nextTrigger(s.hour, s.minute)
    ctx.getSystemService(AlarmManager::class.java)
        .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, spotFeedIntent(ctx, s.id, trigger))
}

fun cancelSpotFeed(ctx: Context, id: Long) {
    ctx.getSystemService(AlarmManager::class.java).cancel(spotFeedIntent(ctx, id))
}

suspend fun rescheduleAll(ctx: Context) {
    val dao = AppDb.get(ctx).dao()
    dao.enabledSchedules().forEach { scheduleFeed(ctx, it) }
    dao.enabledSpotSchedules().forEach { schedule ->
        if (dao.spotOnce(schedule.spotId)?.archived == false) scheduleSpotFeed(ctx, schedule)
        else cancelSpotFeed(ctx, schedule.id)
    }
}

class FeedReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getLongExtra("id", -1)
        val isSpot = intent.getStringExtra("type") == "spot"
        val scheduledAt = intent.getLongExtra(EXTRA_FEED_TRIGGER_AT, -1L).takeIf { it > 0 }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDb.get(ctx).dao()
                if (isSpot) {
                    val s = dao.spotScheduleOnce(id)
                    val spot = s?.let { dao.spotOnce(it.spotId) }
                    if (s != null && s.enabled && spot != null && !spot.archived) {
                        if (canNotify(ctx)) {
                            ensureChannel(ctx)
                            val now = System.currentTimeMillis()
                            val occurrence = feedOccurrenceForNotification(s.hour, s.minute, scheduledAt, now) ?: now
                            val doneAction = SpotFeedAction(s.id, spot.id, s.hour, s.minute, s.label, occurrence)
                            val n = NotificationCompat.Builder(ctx, CH_FEED)
                                .setSmallIcon(android.R.drawable.ic_dialog_info)
                                .setContentTitle("Masa bagi makan di ${spot.name} \uD83C\uDF7D\uFE0F")
                                .setContentText("${s.label}. Kucing kat situ tunggu kot \uD83D\uDE3A")
                                .setContentIntent(contentIntent(ctx, 30_000 + s.id.toInt(), "spot", spotId = s.spotId))
                                .addAction(
                                    android.R.drawable.checkbox_on_background,
                                    "Dah bagi makan",
                                    feedDonePendingIntent(ctx, doneAction),
                                )
                                .setAutoCancel(true).build()
                            NotificationManagerCompat.from(ctx).notify(spotFeedNotificationId(s.id), n)
                        }
                        scheduleSpotFeed(ctx, s)
                    }
                } else {
                    val s = dao.scheduleOnce(id)
                    val cat = s?.let { dao.catOnce(it.catId) }
                    if (s != null && s.enabled && cat != null) {
                        if (
                            android.os.Build.VERSION.SDK_INT < 33 ||
                            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                        ) {
                            ensureChannel(ctx)
                            val extra = s.grams?.let { " (±$it g)" } ?: ""
                            val now = System.currentTimeMillis()
                            val occurrence = feedOccurrenceForNotification(s.hour, s.minute, scheduledAt, now) ?: now
                            val doneAction = OwnedFeedAction(
                                s.id, s.catId, s.hour, s.minute, s.label, s.grams, occurrence,
                            )
                            val n = NotificationCompat.Builder(ctx, CH_FEED)
                                .setSmallIcon(android.R.drawable.ic_dialog_info)
                                .setContentTitle("Masa makan untuk ${cat.name} \uD83C\uDF7D\uFE0F")
                                .setContentText("${s.label}$extra. Jangan lupa bagi dia makan tau!")
                                .setContentIntent(contentIntent(ctx, 20_000 + s.id.toInt(), "feeding", catId = cat.id))
                                .addAction(
                                    android.R.drawable.checkbox_on_background,
                                    "Dah bagi makan",
                                    feedDonePendingIntent(ctx, doneAction),
                                )
                                .setAutoCancel(true).build()
                            NotificationManagerCompat.from(ctx).notify(ownedFeedNotificationId(s.id), n)
                        }
                        scheduleFeed(ctx, s)
                    }
                }
            } finally { pending.finish() }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { rescheduleAll(ctx) } finally { pending.finish() }
        }
    }
}
