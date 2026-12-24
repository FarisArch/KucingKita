package com.kucingkita.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

@Database(
    entities = [
        Cat::class, FeedingLog::class, FeedingSchedule::class, WeightLog::class, VetRecord::class,
        StrayCat::class, Spot::class, CatSpot::class, Sighting::class,
        FeedEvent::class, FeedParticipant::class, SpotLog::class, SpotSchedule::class,
        HealthNote::class, StrayVetRecord::class, CareMember::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        const val DB_NAME = "kucingkita.db"
        const val DB_VERSION = 8
        @Volatile private var inst: AppDb? = null
        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .build().also { inst = it }
        }

        /** Tutup instance Room semasa (dipanggil lapisan data sebelum fail DB ditukar semasa pulih backup). */
        @Synchronized fun close() {
            inst?.close()
            inst = null
        }
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE vet_records ADD COLUMN done INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE cats ADD COLUMN gender INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE cats ADD COLUMN photoPath TEXT")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS feeding_schedules (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "catId INTEGER NOT NULL, hour INTEGER NOT NULL, minute INTEGER NOT NULL, label TEXT NOT NULL, " +
                "grams INTEGER, enabled INTEGER NOT NULL, " +
                "FOREIGN KEY(catId) REFERENCES cats(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_feeding_schedules_catId ON feeding_schedules (catId)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS strays (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, " +
                "photoPath TEXT, description TEXT NOT NULL, spotId INTEGER, neutered INTEGER NOT NULL, " +
                "neuterDateMillis INTEGER, procedure TEXT NOT NULL, clinic TEXT NOT NULL)"
        )
        db.execSQL("CREATE TABLE IF NOT EXISTS spots (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, area TEXT NOT NULL)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS sightings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, strayId INTEGER NOT NULL, " +
                "timeMillis INTEGER NOT NULL, place TEXT NOT NULL, note TEXT NOT NULL, " +
                "FOREIGN KEY(strayId) REFERENCES strays(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_sightings_strayId ON sightings (strayId)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS stray_feedings (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, strayId INTEGER NOT NULL, " +
                "timeMillis INTEGER NOT NULL, food TEXT NOT NULL, amount TEXT NOT NULL, " +
                "FOREIGN KEY(strayId) REFERENCES strays(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_stray_feedings_strayId ON stray_feedings (strayId)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS health_notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, strayId INTEGER NOT NULL, " +
                "timeMillis INTEGER NOT NULL, note TEXT NOT NULL, " +
                "FOREIGN KEY(strayId) REFERENCES strays(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_health_notes_strayId ON health_notes (strayId)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS care_members (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, strayId INTEGER NOT NULL, " +
                "name TEXT NOT NULL, role TEXT NOT NULL, " +
                "FOREIGN KEY(strayId) REFERENCES strays(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_care_members_strayId ON care_members (strayId)")
    }
}

/**
 * v5: lokasi (GPS), spot makan lebih lengkap, log makan berkumpulan, sighting geotag, TNR 5 status.
 * stray_feedings dipindahkan ke feed_events + feed_participants (satu sumber, tiada statistik berganda).
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // --- spot makan ---
        db.execSQL("ALTER TABLE spots ADD COLUMN photoPath TEXT")
        db.execSQL("ALTER TABLE spots ADD COLUMN lat REAL")
        db.execSQL("ALTER TABLE spots ADD COLUMN lon REAL")
        db.execSQL("ALTER TABLE spots ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE spots ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")

        // --- kucing jalanan: tanda, umur anggaran, jantina, TNR ---
        db.execSQL("ALTER TABLE strays ADD COLUMN markings TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE strays ADD COLUMN estimatedAge TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE strays ADD COLUMN sex INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE strays ADD COLUMN tnrStatus INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE strays ADD COLUMN tnrDateMillis INTEGER")
        db.execSQL("ALTER TABLE strays ADD COLUMN tnrCostRm REAL")
        db.execSQL("ALTER TABLE strays ADD COLUMN tnrPhotoPath TEXT")
        db.execSQL("ALTER TABLE strays ADD COLUMN tnrNotes TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE strays ADD COLUMN tnrFollowUpMillis INTEGER")
        // data lama: toggle neuter = 1 -> 'dah neuter', toggle = 0 -> 'belum neuter'
        db.execSQL("UPDATE strays SET tnrStatus = CASE WHEN neutered = 1 THEN 4 ELSE 1 END, tnrDateMillis = neuterDateMillis")

        // --- sighting geotag ---
        // SQLite tak boleh tambah FOREIGN KEY pada jadual sedia ada, jadi bina semula `sightings`.
        db.execSQL("DROP INDEX IF EXISTS index_sightings_strayId")
        db.execSQL("ALTER TABLE sightings RENAME TO sightings_old")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sightings` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`strayId` INTEGER NOT NULL, `timeMillis` INTEGER NOT NULL, `place` TEXT NOT NULL, `note` TEXT NOT NULL, " +
                "`lat` REAL, `lon` REAL, `accuracy` REAL, `spotId` INTEGER, `photoPath` TEXT, " +
                "`appetite` TEXT NOT NULL DEFAULT '', `behaviour` TEXT NOT NULL DEFAULT '', `health` TEXT NOT NULL DEFAULT '', " +
                "FOREIGN KEY(`strayId`) REFERENCES `strays`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`spotId`) REFERENCES `spots`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )"
        )
        db.execSQL(
            "INSERT INTO sightings (id, strayId, timeMillis, place, note) " +
                "SELECT id, strayId, timeMillis, place, note FROM sightings_old"
        )
        db.execSQL("DROP TABLE sightings_old")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sightings_strayId` ON `sightings` (`strayId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sightings_spotId` ON `sightings` (`spotId`)")

        // --- jadual baru ---
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS cat_spots (strayId INTEGER NOT NULL, spotId INTEGER NOT NULL, " +
                "PRIMARY KEY(strayId, spotId), " +
                "FOREIGN KEY(strayId) REFERENCES strays(id) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(spotId) REFERENCES spots(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_cat_spots_spotId ON cat_spots (spotId)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS feed_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "timeMillis INTEGER NOT NULL, spotId INTEGER, foodType TEXT NOT NULL, quantity TEXT NOT NULL, " +
                "unit TEXT NOT NULL, unknownCats INTEGER NOT NULL DEFAULT 0, water INTEGER NOT NULL DEFAULT 0, " +
                "cleaned INTEGER NOT NULL DEFAULT 0, photoPath TEXT, note TEXT NOT NULL, " +
                "FOREIGN KEY(spotId) REFERENCES spots(id) ON UPDATE NO ACTION ON DELETE SET NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_feed_events_spotId ON feed_events (spotId)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS feed_participants (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "feedId INTEGER NOT NULL, strayId INTEGER NOT NULL, eating INTEGER NOT NULL DEFAULT 1, " +
                "FOREIGN KEY(feedId) REFERENCES feed_events(id) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(strayId) REFERENCES strays(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_feed_participants_feedId ON feed_participants (feedId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_feed_participants_strayId ON feed_participants (strayId)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS spot_logs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "spotId INTEGER NOT NULL, timeMillis INTEGER NOT NULL, type TEXT NOT NULL, note TEXT NOT NULL, " +
                "FOREIGN KEY(spotId) REFERENCES spots(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_spot_logs_spotId ON spot_logs (spotId)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS spot_schedules (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "spotId INTEGER NOT NULL, hour INTEGER NOT NULL, minute INTEGER NOT NULL, label TEXT NOT NULL, " +
                "enabled INTEGER NOT NULL DEFAULT 1, " +
                "FOREIGN KEY(spotId) REFERENCES spots(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_spot_schedules_spotId ON spot_schedules (spotId)")

        // --- pindahkan data lama ---
        db.execSQL("INSERT INTO cat_spots (strayId, spotId) SELECT s.id, p.id FROM strays s JOIN spots p ON p.id = s.spotId")
        db.execSQL(
            "INSERT INTO feed_events (id, timeMillis, spotId, foodType, quantity, unit, unknownCats, water, cleaned, photoPath, note) " +
                "SELECT f.id, f.timeMillis, p.id, f.food, f.amount, '', 0, 0, 0, NULL, '' FROM stray_feedings f " +
                "LEFT JOIN strays s ON s.id = f.strayId LEFT JOIN spots p ON p.id = s.spotId"
        )
        db.execSQL("INSERT INTO feed_participants (feedId, strayId, eating) SELECT id, strayId, 1 FROM stray_feedings")
        db.execSQL("DROP TABLE stray_feedings")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE spots ADD COLUMN accuracy REAL")
        db.execSQL("ALTER TABLE spots ADD COLUMN locationSource TEXT")
        db.execSQL("ALTER TABLE sightings ADD COLUMN locationSource TEXT")
        db.execSQL("UPDATE strays SET spotId = NULL WHERE spotId IS NOT NULL AND NOT EXISTS (SELECT 1 FROM spots WHERE spots.id = strays.spotId)")
    }
}

/** v7: status neuter untuk kucing sendiri sahaja (0 tak pasti, 1 belum, 2 dah). */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE cats ADD COLUMN neuterStatus INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * v8: rekod vet khusus untuk kucing jalanan. Nota kesihatan lama berawalan "[Vet] "
 * (atau "[Vet]" kosong) dipindahkan ke stray_vet_records, bukan disalin.
 * SQL dikongsi dengan pemulihan backup v7 -> v8 di BackupManager.
 */
val MIGRATION_7_8_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `stray_vet_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `strayId` INTEGER NOT NULL, `title` TEXT NOT NULL, `dateMillis` INTEGER NOT NULL, `notes` TEXT NOT NULL, `done` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`strayId`) REFERENCES `strays`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE INDEX IF NOT EXISTS `index_stray_vet_records_strayId` ON `stray_vet_records` (`strayId`)",
    "INSERT INTO stray_vet_records (strayId, title, dateMillis, notes, done) SELECT strayId, CASE WHEN TRIM(SUBSTR(note, 7)) = '' THEN 'Rekod vet' ELSE TRIM(SUBSTR(note, 7)) END, timeMillis, '', 0 FROM health_notes WHERE note = '[Vet]' OR SUBSTR(note, 1, 6) = '[Vet] ' ORDER BY id",
    "DELETE FROM health_notes WHERE note = '[Vet]' OR SUBSTR(note, 1, 6) = '[Vet] '",
)

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_7_8_SQL.forEach { db.execSQL(it) }
    }
}

/** Satu titik masuk data. Tukar/tambah di sini untuk sync awan nanti. */
class CatRepository(private val db: AppDb) {
    private val dao = db.dao()

    /* kucing sendiri */
    val cats = dao.cats()
    fun cat(id: Long) = dao.cat(id)
    fun feedings(id: Long) = dao.feedings(id)
    fun schedules(id: Long) = dao.schedules(id)
    fun allSchedules() = dao.allSchedules()
    fun weights(id: Long) = dao.weights(id)
    fun vets(id: Long) = dao.vets(id)
    suspend fun add(c: Cat) = dao.insert(c)
    suspend fun update(c: Cat) = dao.update(c)
    suspend fun remove(c: Cat) = dao.delete(c)
    suspend fun add(f: FeedingLog) = dao.insert(f)
    suspend fun remove(f: FeedingLog) = dao.delete(f)
    suspend fun add(s: FeedingSchedule) = dao.insert(s)
    suspend fun update(s: FeedingSchedule) = dao.update(s)
    suspend fun remove(s: FeedingSchedule) = dao.delete(s)
    suspend fun add(w: WeightLog) = dao.insert(w)
    suspend fun remove(w: WeightLog) = dao.delete(w)
    suspend fun add(v: VetRecord) = dao.insert(v)
    suspend fun remove(v: VetRecord) = dao.delete(v)
    suspend fun setDone(v: VetRecord, done: Boolean) = dao.setDone(v.id, done)

    /* kucing jalanan */
    val strays = dao.strays()
    fun stray(id: Long) = dao.stray(id)
    suspend fun strayOnce(id: Long) = dao.strayOnce(id)
    val spots = dao.spots()
    fun spot(id: Long) = dao.spot(id)
    suspend fun spotOnce(id: Long) = dao.spotOnce(id)
    val catSpots = dao.catSpots()
    fun sightings(id: Long) = dao.sightings(id)
    fun sightingsForSpot(spotId: Long) = dao.sightingsForSpot(spotId)
    fun allSightings() = dao.allSightings()
    fun healthNotes(id: Long) = dao.healthNotes(id)
    fun careMembers(id: Long) = dao.careMembers(id)
    fun allHealthNotes() = dao.allHealthNotes()
    fun strayVets(id: Long) = dao.strayVets(id)
    fun allStrayVets() = dao.allStrayVets()
    fun spotLogs(spotId: Long) = dao.spotLogs(spotId)
    fun allSpotLogs() = dao.allSpotLogs()
    fun spotSchedules(spotId: Long) = dao.spotSchedules(spotId)
    fun allSpotSchedules() = dao.allSpotSchedules()
    suspend fun enabledSpotSchedules() = dao.enabledSpotSchedules()
    suspend fun spotScheduleOnce(id: Long) = dao.spotScheduleOnce(id)

    /* log makan */
    fun feedEvents() = dao.feedEvents()
    fun feedEventsForSpot(spotId: Long) = dao.feedEventsForSpot(spotId)
    fun feedEventsForCat(strayId: Long) = dao.feedEventsForCat(strayId)
    fun feedEventsSince(since: Long) = dao.feedEventsSince(since)
    fun allParticipants() = dao.allParticipants()
    fun participantsForCat(strayId: Long) = dao.participantsForCat(strayId)
    fun feedSessions() = dao.feedSessions()

    suspend fun add(s: StrayCat) = dao.insert(s)
    suspend fun update(s: StrayCat) = dao.update(s)
    suspend fun remove(s: StrayCat) = dao.delete(s)
    suspend fun add(p: Spot) = dao.insert(p)
    suspend fun update(p: Spot) = dao.update(p)
    suspend fun remove(p: Spot) = dao.delete(p)
    suspend fun add(cs: CatSpot) = dao.insert(cs)
    suspend fun clearSpotsForCat(strayId: Long) = dao.clearSpotsForCat(strayId)
    suspend fun removeCatSpot(strayId: Long, spotId: Long) = dao.removeCatSpot(strayId, spotId)
    suspend fun add(s: Sighting) = dao.insert(s)
    suspend fun update(s: Sighting) = dao.update(s)
    suspend fun remove(s: Sighting) = dao.delete(s)
    suspend fun add(h: HealthNote) = dao.insert(h)
    suspend fun remove(h: HealthNote) = dao.delete(h)
    suspend fun addStrayVet(v: StrayVetRecord) = dao.insert(v)
    suspend fun removeStrayVet(v: StrayVetRecord) = dao.delete(v)
    suspend fun setStrayVetDone(v: StrayVetRecord, done: Boolean) = dao.setStrayVetDone(v.id, done)
    suspend fun add(m: CareMember) = dao.insert(m)
    suspend fun remove(m: CareMember) = dao.delete(m)
    suspend fun add(l: SpotLog) = dao.insert(l)
    suspend fun remove(l: SpotLog) = dao.delete(l)
    suspend fun add(s: SpotSchedule) = dao.insert(s)
    suspend fun update(s: SpotSchedule) = dao.update(s)
    suspend fun remove(s: SpotSchedule) = dao.delete(s)
    suspend fun remove(e: FeedEvent) = dao.delete(e)

    /** Satu log + peserta + satu sighting setiap peserta, dalam satu transaksi. Tiada rekod berganda. */
    suspend fun addFeed(event: FeedEvent, participants: List<FeedParticipant>): Long = db.withTransaction {
        val id = dao.insert(event)
        participants.forEach { dao.insert(it.copy(feedId = id)) }
        val spotName = event.spotId?.let { dao.spotOnce(it)?.name }
        sightingsForFeed(event, participants, spotName).forEach { dao.insert(it) }
        event.spotId?.let { spotId ->
            if (event.water) dao.insert(SpotLog(spotId = spotId, timeMillis = event.timeMillis, type = "water"))
            if (event.cleaned) dao.insert(SpotLog(spotId = spotId, timeMillis = event.timeMillis, type = "clean"))
        }
        id
    }

    suspend fun deleteFeed(event: FeedEvent) = db.withTransaction { dao.delete(event) }

    /**
     * Log "Dah bagi makan" daripada notifikasi kucing sendiri. Semua semakan jadual/tuan/pemilik,
     * enabled, snapshot tak berubah, kejadian hari ini dan replay berlaku dalam satu transaksi.
     */
    suspend fun logOwnedFeedFromReminder(
        action: OwnedFeedAction,
        nowMillis: Long,
        lastConsumedOccurrence: Long?,
    ): FeedActionOutcome = try {
        db.withTransaction {
            val schedule = dao.scheduleOnce(action.scheduleId)
            val cat = schedule?.let { dao.catOnce(it.catId) }
            val rejection = validateOwnedFeedAction(
                action, schedule, cat, nowMillis,
                lastConsumedOccurrence = lastConsumedOccurrence,
            )
            if (rejection != null) return@withTransaction FeedActionOutcome.Rejected(rejection)
            val current = schedule ?: return@withTransaction FeedActionOutcome.Rejected(FeedActionRejection.NOT_FOUND)
            dao.insert(ownedFeedingLogForReminder(current, nowMillis))
            FeedActionOutcome.Saved(FeedActionKind.OWNED, current.id, ownedFeedNotificationId(current.id))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        FeedActionOutcome.Rejected(FeedActionRejection.WRITE_FAILED)
    }

    /**
     * Log sesi makan spot daripada notifikasi tanpa peserta atau butiran yang direka.
     * Spot mesti masih aktif, jadual enabled dan snapshot tidak berubah; tiada SpotLog air/bersih ditulis.
     */
    suspend fun logSpotFeedFromReminder(
        action: SpotFeedAction,
        nowMillis: Long,
        lastConsumedOccurrence: Long?,
    ): FeedActionOutcome = try {
        db.withTransaction {
            val schedule = dao.spotScheduleOnce(action.scheduleId)
            val spot = schedule?.let { dao.spotOnce(it.spotId) }
            val rejection = validateSpotFeedAction(
                action, schedule, spot, nowMillis,
                lastConsumedOccurrence = lastConsumedOccurrence,
            )
            if (rejection != null) return@withTransaction FeedActionOutcome.Rejected(rejection)
            val current = schedule ?: return@withTransaction FeedActionOutcome.Rejected(FeedActionRejection.NOT_FOUND)
            dao.insert(spotFeedEventForReminder(current.spotId, nowMillis))
            FeedActionOutcome.Saved(FeedActionKind.SPOT, current.id, spotFeedNotificationId(current.id))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        FeedActionOutcome.Rejected(FeedActionRejection.WRITE_FAILED)
    }

    /**
     * Tukar status makan seekor kucing di satu spot untuk hari ini (checklist "Makan hari ni").
     * Semua tulisan berlaku dalam satu transaksi; ui state datang daripada dailyFeeding() yang
     * mengira kesatuan eating=true merentas semua log spot hari ini.
     *
     * - ON: baris peserta terkini kucing itu hari ini ditukar eating=true; kalau tiada baris,
     *   peserta baharu ditambah pada log terkini hari ini; kalau tiada log langsung, satu log
     *   baharu dicipta (default Makanan kering, tiada air/bersih/gambar/nota).
     * - OFF: semua baris peserta kucing itu dalam log spot hari ini ditukar eating=false
     *   (baris kehadiran dikekalkan), supaya kesatuan eating=true jadi kosong.
     *
     * Pulangkan false tanpa menulis apa-apa untuk spot arkib, kucing hilang atau bukan ahli spot.
     */
    suspend fun setSpotCatFedToday(
        spotId: Long,
        strayId: Long,
        fed: Boolean,
        dayStart: Long,
        dayEndExclusive: Long,
        now: Long,
    ): Boolean = db.withTransaction {
        val spot = dao.spotOnce(spotId) ?: return@withTransaction false
        if (spot.archived) return@withTransaction false
        if (dao.strayOnce(strayId) == null) return@withTransaction false
        if (!dao.isCatAtSpot(strayId, spotId)) return@withTransaction false

        val today = dao.spotFeedEventsOnDayOnce(spotId, dayStart, dayEndExclusive, now)
        if (fed) {
            var latestRow: FeedParticipant? = null
            for (event in today) {
                val row = dao.participantsOnce(event.id).lastOrNull { it.strayId == strayId }
                if (row != null) {
                    latestRow = row
                    break
                }
            }
            when {
                latestRow != null -> if (!latestRow.eating) dao.setParticipantEating(latestRow.id, true)
                today.isNotEmpty() -> dao.insert(FeedParticipant(feedId = today.first().id, strayId = strayId, eating = true))
                else -> {
                    val eventId = dao.insert(
                        FeedEvent(
                            timeMillis = now,
                            spotId = spotId,
                            foodType = "Makanan kering",
                            quantity = "",
                            unit = "g",
                            unknownCats = 0,
                            water = false,
                            cleaned = false,
                            photoPath = null,
                            note = "",
                        )
                    )
                    dao.insert(FeedParticipant(feedId = eventId, strayId = strayId, eating = true))
                }
            }
        } else {
            today.forEach { event ->
                dao.participantsOnce(event.id)
                    .filter { it.strayId == strayId && it.eating }
                    .forEach { row -> dao.setParticipantEating(row.id, false) }
            }
        }
        true
    }

    suspend fun saveStrayWithSpots(stray: StrayCat, spotIds: List<Long>): Long = db.withTransaction {
        val id = if (stray.id == 0L) dao.insert(stray) else { dao.update(stray); stray.id }
        dao.clearSpotsForCat(id)
        spotIds.forEach { dao.insert(CatSpot(id, it)) }
        id
    }
}
