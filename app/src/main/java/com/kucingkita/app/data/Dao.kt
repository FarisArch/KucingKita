package com.kucingkita.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM cats ORDER BY name") fun cats(): Flow<List<Cat>>
    @Query("SELECT * FROM cats WHERE id = :id") fun cat(id: Long): Flow<Cat?>
    @Insert suspend fun insert(c: Cat): Long
    @Update suspend fun update(c: Cat)
    @Delete suspend fun delete(c: Cat)

    @Query("SELECT * FROM feeding_logs WHERE catId = :id ORDER BY timeMillis DESC")
    fun feedings(id: Long): Flow<List<FeedingLog>>
    @Insert suspend fun insert(f: FeedingLog)
    @Delete suspend fun delete(f: FeedingLog)

    @Query("SELECT * FROM feeding_schedules WHERE catId = :id ORDER BY hour, minute")
    fun schedules(id: Long): Flow<List<FeedingSchedule>>
    @Insert suspend fun insert(s: FeedingSchedule): Long
    @Update suspend fun update(s: FeedingSchedule)
    @Delete suspend fun delete(s: FeedingSchedule)
    @Query("SELECT * FROM feeding_schedules WHERE enabled = 1") suspend fun enabledSchedules(): List<FeedingSchedule>
    @Query("SELECT * FROM feeding_schedules WHERE id = :id") suspend fun scheduleOnce(id: Long): FeedingSchedule?

    @Query("SELECT * FROM weight_logs WHERE catId = :id ORDER BY timeMillis ASC")
    fun weights(id: Long): Flow<List<WeightLog>>
    @Insert suspend fun insert(w: WeightLog)
    @Delete suspend fun delete(w: WeightLog)

    @Query("SELECT * FROM vet_records WHERE catId = :id ORDER BY dateMillis DESC")
    fun vets(id: Long): Flow<List<VetRecord>>
    @Insert suspend fun insert(v: VetRecord)
    @Delete suspend fun delete(v: VetRecord)

    @Query("UPDATE vet_records SET done = :done WHERE id = :id") suspend fun setDone(id: Long, done: Boolean)
    @Query("SELECT * FROM vet_records WHERE done = 0 AND nextDueMillis IS NOT NULL AND nextDueMillis <= :until")
    suspend fun dueVets(until: Long): List<VetRecord>
    @Query("SELECT * FROM cats WHERE id = :id") suspend fun catOnce(id: Long): Cat?

    // ---- kucing jalanan ----
    @Query("SELECT * FROM strays ORDER BY name") fun strays(): Flow<List<StrayCat>>
    @Query("SELECT * FROM strays WHERE id = :id") fun stray(id: Long): Flow<StrayCat?>
    @Insert suspend fun insert(s: StrayCat): Long
    @Update suspend fun update(s: StrayCat)
    @Delete suspend fun delete(s: StrayCat)

    @Query("SELECT * FROM spots ORDER BY name") fun spots(): Flow<List<Spot>>
    @Insert suspend fun insert(p: Spot): Long
    @Update suspend fun update(p: Spot)
    @Delete suspend fun delete(p: Spot)

    @Query("SELECT * FROM sightings WHERE strayId = :id ORDER BY timeMillis DESC") fun sightings(id: Long): Flow<List<Sighting>>
    @Query("SELECT * FROM sightings ORDER BY timeMillis DESC") fun allSightings(): Flow<List<Sighting>>
    @Insert suspend fun insert(s: Sighting)
    @Delete suspend fun delete(s: Sighting)

    @Query("SELECT * FROM stray_feedings WHERE strayId = :id ORDER BY timeMillis DESC") fun strayFeedings(id: Long): Flow<List<StrayFeeding>>
    @Query("SELECT * FROM stray_feedings WHERE timeMillis >= :since") fun strayFeedingsSince(since: Long): Flow<List<StrayFeeding>>
    @Insert suspend fun insert(f: StrayFeeding)
    @Delete suspend fun delete(f: StrayFeeding)

    @Query("SELECT * FROM health_notes WHERE strayId = :id ORDER BY timeMillis DESC") fun healthNotes(id: Long): Flow<List<HealthNote>>
    @Query("SELECT * FROM health_notes ORDER BY timeMillis DESC") fun allHealthNotes(): Flow<List<HealthNote>>
    @Insert suspend fun insert(h: HealthNote)
    @Delete suspend fun delete(h: HealthNote)

    @Query("SELECT * FROM care_members WHERE strayId = :id ORDER BY id") fun careMembers(id: Long): Flow<List<CareMember>>
    @Insert suspend fun insert(m: CareMember)
    @Delete suspend fun delete(m: CareMember)
}
