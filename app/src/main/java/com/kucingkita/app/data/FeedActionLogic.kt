package com.kucingkita.app.data

import java.time.Instant
import java.time.ZoneId

const val ACTION_OWNED_FEED_DONE = "com.kucingkita.app.action.OWNED_FEED_DONE"
const val ACTION_SPOT_FEED_DONE = "com.kucingkita.app.action.SPOT_FEED_DONE"

const val EXTRA_FEED_SCHEDULE_ID = "kucingkita.feedAction.scheduleId"
const val EXTRA_FEED_OWNER_ID = "kucingkita.feedAction.ownerId"
const val EXTRA_FEED_OCCURRENCE = "kucingkita.feedAction.occurrenceMillis"
const val EXTRA_FEED_HOUR = "kucingkita.feedAction.hour"
const val EXTRA_FEED_MINUTE = "kucingkita.feedAction.minute"
const val EXTRA_FEED_LABEL = "kucingkita.feedAction.label"
const val EXTRA_FEED_GRAMS = "kucingkita.feedAction.grams"
const val EXTRA_FEED_TRIGGER_AT = "kucingkita.feedAction.scheduledAtMillis"
const val NO_FEED_GRAMS = Int.MIN_VALUE

const val SPOT_REMINDER_NO_FOOD_LABEL = "Jenis makanan tak dicatat"

const val OWNED_FEED_NOTIFICATION_BASE = 1_000_000
const val SPOT_FEED_NOTIFICATION_BASE = 2_000_000
const val OWNED_FEED_ACTION_REQUEST_BASE = 600_000
const val SPOT_FEED_ACTION_REQUEST_BASE = 700_000

enum class FeedActionKind { OWNED, SPOT }

sealed interface FeedAction {
    val kind: FeedActionKind
    val scheduleId: Long
    val occurrenceMillis: Long
}

data class OwnedFeedAction(
    override val scheduleId: Long,
    val catId: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    val grams: Int?,
    override val occurrenceMillis: Long,
) : FeedAction {
    override val kind: FeedActionKind = FeedActionKind.OWNED
}

data class SpotFeedAction(
    override val scheduleId: Long,
    val spotId: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    override val occurrenceMillis: Long,
) : FeedAction {
    override val kind: FeedActionKind = FeedActionKind.SPOT
}

enum class FeedActionRejection {
    INVALID,
    NOT_FOUND,
    DISABLED,
    CHANGED,
    ARCHIVED,
    STALE,
    REPLAYED,
    WRITE_FAILED,
}

sealed interface FeedActionOutcome {
    data class Saved(
        val kind: FeedActionKind,
        val scheduleId: Long,
        val notificationId: Int,
    ) : FeedActionOutcome

    data class Rejected(val reason: FeedActionRejection) : FeedActionOutcome
}

fun feedActionIntentAction(kind: FeedActionKind): String = when (kind) {
    FeedActionKind.OWNED -> ACTION_OWNED_FEED_DONE
    FeedActionKind.SPOT -> ACTION_SPOT_FEED_DONE
}

fun feedActionRequestCode(kind: FeedActionKind, scheduleId: Long): Int = when (kind) {
    FeedActionKind.OWNED -> OWNED_FEED_ACTION_REQUEST_BASE + scheduleId.toInt()
    FeedActionKind.SPOT -> SPOT_FEED_ACTION_REQUEST_BASE + scheduleId.toInt()
}

/** Token data URI ikut jenis, jadual dan kejadian; PendingIntent setiap kejadian tidak berkongsi identity. */
fun feedActionTokenUri(kind: FeedActionKind, scheduleId: Long, occurrenceMillis: Long): String {
    val kindPath = when (kind) {
        FeedActionKind.OWNED -> "owned"
        FeedActionKind.SPOT -> "spot"
    }
    return "kucingkita://feed-action/$kindPath/$scheduleId/$occurrenceMillis"
}

fun ownedFeedNotificationId(scheduleId: Long): Int = OWNED_FEED_NOTIFICATION_BASE + scheduleId.toInt()

fun spotFeedNotificationId(scheduleId: Long): Int = SPOT_FEED_NOTIFICATION_BASE + scheduleId.toInt()

fun feedActionLedgerKey(action: FeedAction): String = when (action.kind) {
    FeedActionKind.OWNED -> "owned:${action.scheduleId}"
    FeedActionKind.SPOT -> "spot:${action.scheduleId}"
}

/** Waktu jadual hari ini dalam zon tempatan; null kalau jam/minit tak sah. */
fun scheduledOccurrenceForToday(
    hour: Int,
    minute: Int,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Long? {
    if (hour !in 0..23 || minute !in 0..59 || nowMillis <= 0) return null
    val date = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
}

/** Slot jadual terakhir pada atau sebelum now; untuk alarm lama tanpa masa trigger tersimpan. */
fun scheduledOccurrenceAtOrBefore(
    hour: Int,
    minute: Int,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Long? {
    if (hour !in 0..23 || minute !in 0..59 || nowMillis <= 0) return null
    val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
    val today = now.toLocalDate().atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    if (today <= nowMillis) return today
    return now.toLocalDate().minusDays(1).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
}

/** Utamakan masa trigger sebenar alarm; fallback lama tidak pernah menaikkan tarikh ke slot akan datang. */
fun feedOccurrenceForNotification(
    hour: Int,
    minute: Int,
    scheduledAtMillis: Long?,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Long? = scheduledAtMillis?.takeIf { it > 0 }
    ?: scheduledOccurrenceAtOrBefore(hour, minute, nowMillis, zone)

/** Tindakan hanya sah untuk kejadian jadual hari ini yang sudah tiba, bukan semalam atau akan datang. */
fun isCurrentFeedOccurrence(
    hour: Int,
    minute: Int,
    occurrenceMillis: Long,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Boolean {
    if (occurrenceMillis <= 0) return false
    val today = scheduledOccurrenceForToday(hour, minute, nowMillis, zone) ?: return false
    return occurrenceMillis == today && nowMillis >= today
}

fun isFeedActionReplay(occurrenceMillis: Long, lastConsumedOccurrence: Long?): Boolean =
    lastConsumedOccurrence != null && lastConsumedOccurrence >= occurrenceMillis

fun validateOwnedFeedAction(
    action: OwnedFeedAction,
    schedule: FeedingSchedule?,
    cat: Cat?,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    lastConsumedOccurrence: Long? = null,
): FeedActionRejection? {
    if (
        action.scheduleId <= 0 || action.catId <= 0 || action.hour !in 0..23 || action.minute !in 0..59 ||
        action.label.isBlank() || (action.grams != null && action.grams < 0) ||
        action.occurrenceMillis <= 0 || nowMillis <= 0
    ) return FeedActionRejection.INVALID
    if (schedule == null || cat == null || schedule.id != action.scheduleId || cat.id != schedule.catId) {
        return FeedActionRejection.NOT_FOUND
    }
    if (!schedule.enabled) return FeedActionRejection.DISABLED
    if (
        schedule.catId != action.catId || schedule.hour != action.hour || schedule.minute != action.minute ||
        schedule.label != action.label || schedule.grams != action.grams
    ) return FeedActionRejection.CHANGED
    if (!isCurrentFeedOccurrence(action.hour, action.minute, action.occurrenceMillis, nowMillis, zone)) {
        return FeedActionRejection.STALE
    }
    if (isFeedActionReplay(action.occurrenceMillis, lastConsumedOccurrence)) return FeedActionRejection.REPLAYED
    return null
}

fun validateSpotFeedAction(
    action: SpotFeedAction,
    schedule: SpotSchedule?,
    spot: Spot?,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    lastConsumedOccurrence: Long? = null,
): FeedActionRejection? {
    if (
        action.scheduleId <= 0 || action.spotId <= 0 || action.hour !in 0..23 || action.minute !in 0..59 ||
        action.label.isBlank() || action.occurrenceMillis <= 0 || nowMillis <= 0
    ) return FeedActionRejection.INVALID
    if (schedule == null || spot == null || schedule.id != action.scheduleId || spot.id != schedule.spotId) {
        return FeedActionRejection.NOT_FOUND
    }
    if (!schedule.enabled) return FeedActionRejection.DISABLED
    if (
        schedule.spotId != action.spotId || schedule.hour != action.hour ||
        schedule.minute != action.minute || schedule.label != action.label
    ) return FeedActionRejection.CHANGED
    if (spot.archived) return FeedActionRejection.ARCHIVED
    if (!isCurrentFeedOccurrence(action.hour, action.minute, action.occurrenceMillis, nowMillis, zone)) {
        return FeedActionRejection.STALE
    }
    if (isFeedActionReplay(action.occurrenceMillis, lastConsumedOccurrence)) return FeedActionRejection.REPLAYED
    return null
}

fun ownedFeedingLogForReminder(schedule: FeedingSchedule, nowMillis: Long): FeedingLog =
    FeedingLog(catId = schedule.catId, timeMillis = nowMillis, food = schedule.label, amountGrams = schedule.grams)

/** Sesi spot tanpa peserta/angka direka; label neutral ini tidak dianggap makanan atau jumlah sebenar. */
fun spotFeedEventForReminder(spotId: Long, nowMillis: Long): FeedEvent = FeedEvent(
    timeMillis = nowMillis,
    spotId = spotId,
    foodType = SPOT_REMINDER_NO_FOOD_LABEL,
    quantity = "",
    unit = "",
    unknownCats = 0,
    water = false,
    cleaned = false,
    photoPath = null,
    note = "",
)

fun isSpotReminderPlaceholder(event: FeedEvent): Boolean =
    event.foodType == SPOT_REMINDER_NO_FOOD_LABEL &&
        event.quantity.isEmpty() &&
        event.unit.isEmpty() &&
        event.unknownCats == 0 &&
        !event.water &&
        !event.cleaned &&
        event.photoPath == null &&
        event.note.isEmpty()
