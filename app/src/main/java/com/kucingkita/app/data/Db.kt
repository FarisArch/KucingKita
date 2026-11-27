package com.kucingkita.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Cat::class, FeedingLog::class, FeedingSchedule::class, WeightLog::class, VetRecord::class,
        StrayCat::class, Spot::class, Sighting::class, StrayFeeding::class, HealthNote::class, CareMember::class],
    version = 4,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "kucingkita.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { inst = it }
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

/** Single access point for data. Swap/extend this for cloud sync later. */
class CatRepository(private val dao: AppDao) {
    val cats = dao.cats()
    fun cat(id: Long) = dao.cat(id)
    fun feedings(id: Long) = dao.feedings(id)
    fun schedules(id: Long) = dao.schedules(id)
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

    val strays = dao.strays()
    fun stray(id: Long) = dao.stray(id)
    val spots = dao.spots()
    fun sightings(id: Long) = dao.sightings(id)
    fun strayFeedings(id: Long) = dao.strayFeedings(id)
    fun healthNotes(id: Long) = dao.healthNotes(id)
    fun careMembers(id: Long) = dao.careMembers(id)
    fun allHealthNotes() = dao.allHealthNotes()
    fun allSightings() = dao.allSightings()
    fun fedSince(ms: Long) = dao.strayFeedingsSince(ms)
    suspend fun add(s: StrayCat) = dao.insert(s)
    suspend fun update(s: StrayCat) = dao.update(s)
    suspend fun remove(s: StrayCat) = dao.delete(s)
    suspend fun add(p: Spot) = dao.insert(p)
    suspend fun remove(p: Spot) = dao.delete(p)
    suspend fun add(s: Sighting) = dao.insert(s)
    suspend fun remove(s: Sighting) = dao.delete(s)
    suspend fun add(f: StrayFeeding) = dao.insert(f)
    suspend fun remove(f: StrayFeeding) = dao.delete(f)
    suspend fun add(h: HealthNote) = dao.insert(h)
    suspend fun remove(h: HealthNote) = dao.delete(h)
    suspend fun add(m: CareMember) = dao.insert(m)
    suspend fun remove(m: CareMember) = dao.delete(m)
}
