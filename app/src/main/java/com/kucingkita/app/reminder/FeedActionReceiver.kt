package com.kucingkita.app.reminder

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.app.NotificationManagerCompat
import com.kucingkita.app.data.ACTION_OWNED_FEED_DONE
import com.kucingkita.app.data.ACTION_SPOT_FEED_DONE
import com.kucingkita.app.data.AppDb
import com.kucingkita.app.data.CatRepository
import com.kucingkita.app.data.EXTRA_FEED_GRAMS
import com.kucingkita.app.data.EXTRA_FEED_HOUR
import com.kucingkita.app.data.EXTRA_FEED_LABEL
import com.kucingkita.app.data.EXTRA_FEED_MINUTE
import com.kucingkita.app.data.EXTRA_FEED_OCCURRENCE
import com.kucingkita.app.data.EXTRA_FEED_OWNER_ID
import com.kucingkita.app.data.EXTRA_FEED_SCHEDULE_ID
import com.kucingkita.app.data.FeedAction
import com.kucingkita.app.data.FeedActionOutcome
import com.kucingkita.app.data.NO_FEED_GRAMS
import com.kucingkita.app.data.OwnedFeedAction
import com.kucingkita.app.data.SpotFeedAction
import com.kucingkita.app.data.feedActionLedgerKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val PREF_FEED_ACTIONS = "feed_action_ledger"

/** Satu tindakan notifikasi diproses pada satu masa; penanda replay disimpan ikut jadual, bukan global. */
object FeedActionProcessor {
    private val mutex = Mutex()

    suspend fun handle(
        ctx: Context,
        action: FeedAction,
        nowMillis: Long = System.currentTimeMillis(),
    ): FeedActionOutcome = mutex.withLock {
        val appCtx = ctx.applicationContext
        val prefs = appCtx.getSharedPreferences(PREF_FEED_ACTIONS, Context.MODE_PRIVATE)
        val key = feedActionLedgerKey(action)
        val lastConsumed = if (prefs.contains(key)) prefs.getLong(key, 0L) else null
        val repo = CatRepository(AppDb.get(appCtx))
        val outcome = when (action) {
            is OwnedFeedAction -> repo.logOwnedFeedFromReminder(action, nowMillis, lastConsumed)
            is SpotFeedAction -> repo.logSpotFeedFromReminder(action, nowMillis, lastConsumed)
        }
        if (outcome is FeedActionOutcome.Saved) {
            markFeedActionConsumed(prefs, key, action.occurrenceMillis)
        }
        outcome
    }
}

/**
 * Dipanggil pada Dispatchers.IO; commit() memastikan penanda replay kekal sebelum receiver selesai.
 * Had: simpanan Room dan penanda SharedPreferences bukan satu transaksi. Kalau Room sudah commit
 * tetapi commit() penanda gagal atau proses mati di antara keduanya, rekod sudah wujud tetapi
 * penanda tidak kekal; tap sama kemudiannya boleh menulis rekod lagi. Kegagalan penanda tidak
 * membatalkan simpanan Room yang sudah berjaya.
 */
@SuppressLint("ApplySharedPref")
private fun markFeedActionConsumed(prefs: SharedPreferences, key: String, occurrenceMillis: Long) {
    prefs.edit().putLong(key, occurrenceMillis).commit()
}

/**
 * Penerima peribadi untuk butang "Dah bagi makan". Tiada UI dibuka; tindakan sah ditulis melalui
 * CatRepository dan hanya notifikasi yang sepadan dibatalkan selepas simpan berjaya.
 */
class FeedActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val action = parseFeedAction(intent) ?: return
        val pending = goAsync()
        val appCtx = ctx.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val outcome = FeedActionProcessor.handle(appCtx, action)
                if (outcome is FeedActionOutcome.Saved) {
                    NotificationManagerCompat.from(appCtx).cancel(outcome.notificationId)
                }
            } catch (_: Exception) {
                // Gagal: jangan dismiss notifikasi dan jangan tandakan kejadian sebagai selesai.
            } finally {
                pending.finish()
            }
        }
    }
}

private fun parseFeedAction(intent: Intent): FeedAction? {
    val action = intent.action ?: return null
    if (action != ACTION_OWNED_FEED_DONE && action != ACTION_SPOT_FEED_DONE) return null
    if (
        !intent.hasExtra(EXTRA_FEED_SCHEDULE_ID) || !intent.hasExtra(EXTRA_FEED_OWNER_ID) ||
        !intent.hasExtra(EXTRA_FEED_OCCURRENCE) || !intent.hasExtra(EXTRA_FEED_HOUR) ||
        !intent.hasExtra(EXTRA_FEED_MINUTE) || !intent.hasExtra(EXTRA_FEED_LABEL)
    ) return null
    val scheduleId = intent.getLongExtra(EXTRA_FEED_SCHEDULE_ID, -1L)
    val ownerId = intent.getLongExtra(EXTRA_FEED_OWNER_ID, -1L)
    val occurrenceMillis = intent.getLongExtra(EXTRA_FEED_OCCURRENCE, -1L)
    val hour = intent.getIntExtra(EXTRA_FEED_HOUR, -1)
    val minute = intent.getIntExtra(EXTRA_FEED_MINUTE, -1)
    val label = intent.getStringExtra(EXTRA_FEED_LABEL) ?: return null
    return when (action) {
        ACTION_OWNED_FEED_DONE -> {
            if (!intent.hasExtra(EXTRA_FEED_GRAMS)) return null
            val rawGrams = intent.getIntExtra(EXTRA_FEED_GRAMS, NO_FEED_GRAMS)
            val grams = rawGrams.takeUnless { it == NO_FEED_GRAMS }
            OwnedFeedAction(scheduleId, ownerId, hour, minute, label, grams, occurrenceMillis)
        }
        ACTION_SPOT_FEED_DONE -> SpotFeedAction(scheduleId, ownerId, hour, minute, label, occurrenceMillis)
        else -> null
    }
}
