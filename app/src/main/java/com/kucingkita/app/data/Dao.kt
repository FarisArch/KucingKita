package com.kucingkita.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    /* ---------- kucing sendiri ---------- */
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
    @Query("SELECT * FROM feeding_schedules") fun allSchedules(): Flow<List<FeedingSchedule>>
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
    @Query("SELECT * FROM vet_records WHERE catId = :catId") fun vetRecordsForCat(catId: Long): Flow<List<VetRecord>>
    @Query("SELECT * FROM cats WHERE id = :id") suspend fun catOnce(id: Long): Cat?

    /* ---------- kucing jalanan ---------- */
    @Query("SELECT * FROM strays ORDER BY name") fun strays(): Flow<List<StrayCat>>
    @Query("SELECT * FROM strays WHERE id = :id") fun stray(id: Long): Flow<StrayCat?>
    @Query("SELECT * FROM strays WHERE id = :id") suspend fun strayOnce(id: Long): StrayCat?
    @Insert suspend fun insert(s: StrayCat): Long
    @Update suspend fun update(s: StrayCat)
    @Delete suspend fun delete(s: StrayCat)

    /* ---------- spot makan ---------- */
    @Query("SELECT * FROM spots ORDER BY name") fun spots(): Flow<List<Spot>>
    @Query("SELECT * FROM spots WHERE id = :id") fun spot(id: Long): Flow<Spot?>
    @Query("SELECT * FROM spots WHERE id = :id") suspend fun spotOnce(id: Long): Spot?
    @Insert suspend fun insert(s: Spot): Long
    @Update suspend fun update(s: Spot)
    @Delete suspend fun delete(s: Spot)

    @Query("SELECT * FROM cat_spots") fun catSpots(): Flow<List<CatSpot>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(cs: CatSpot)
    @Query("DELETE FROM cat_spots WHERE strayId = :strayId") suspend fun clearSpotsForCat(strayId: Long)
    @Query("DELETE FROM cat_spots WHERE strayId = :strayId AND spotId = :spotId")
    suspend fun removeCatSpot(strayId: Long, spotId: Long)

    @Query("SELECT * FROM spot_logs WHERE spotId = :spotId ORDER BY timeMillis DESC")
    fun spotLogs(spotId: Long): Flow<List<SpotLog>>
    @Query("SELECT * FROM spot_logs ORDER BY timeMillis DESC") fun allSpotLogs(): Flow<List<SpotLog>>
    @Insert suspend fun insert(l: SpotLog)
    @Delete suspend fun delete(l: SpotLog)

    @Query("SELECT * FROM spot_schedules WHERE spotId = :spotId ORDER BY hour, minute")
    fun spotSchedules(spotId: Long): Flow<List<SpotSchedule>>
    @Query("SELECT * FROM spot_schedules") fun allSpotSchedules(): Flow<List<SpotSchedule>>
    @Query("SELECT * FROM spot_schedules WHERE enabled = 1") suspend fun enabledSpotSchedules(): List<SpotSchedule>
    @Query("SELECT * FROM spot_schedules WHERE id = :id") suspend fun spotScheduleOnce(id: Long): SpotSchedule?
    @Insert suspend fun insert(s: SpotSchedule): Long
    @Update suspend fun update(s: SpotSchedule)
    @Delete suspend fun delete(s: SpotSchedule)

    /* ---------- sighting ---------- */
    @Query("SELECT * FROM sightings WHERE strayId = :id ORDER BY timeMillis DESC") fun sightings(id: Long): Flow<List<Sighting>>
    @Query("SELECT * FROM sightings WHERE spotId = :spotId ORDER BY timeMillis DESC")
    fun sightingsForSpot(spotId: Long): Flow<List<Sighting>>
    @Query("SELECT * FROM sightings ORDER BY timeMillis DESC") fun allSightings(): Flow<List<Sighting>>
    @Query("SELECT MAX(timeMillis) FROM sightings WHERE strayId = :id") suspend fun lastSeenAt(id: Long): Long?
    @Insert suspend fun insert(s: Sighting): Long
    @Update suspend fun update(s: Sighting)
    @Delete suspend fun delete(s: Sighting)

    @Query("SELECT * FROM health_notes WHERE strayId = :id ORDER BY timeMillis DESC")
    fun healthNotes(id: Long): Flow<List<HealthNote>>
    @Query("SELECT * FROM health_notes ORDER BY timeMillis DESC") fun allHealthNotes(): Flow<List<HealthNote>>
    @Insert suspend fun insert(h: HealthNote)
    @Delete suspend fun delete(h: HealthNote)

    @Query("SELECT * FROM stray_vet_records WHERE strayId = :id ORDER BY dateMillis DESC, id DESC")
    fun strayVets(id: Long): Flow<List<StrayVetRecord>>
    @Query("SELECT * FROM stray_vet_records ORDER BY dateMillis DESC, id DESC")
    fun allStrayVets(): Flow<List<StrayVetRecord>>
    @Insert suspend fun insert(v: StrayVetRecord): Long
    @Delete suspend fun delete(v: StrayVetRecord)
    @Query("UPDATE stray_vet_records SET done = :done WHERE id = :id")
    suspend fun setStrayVetDone(id: Long, done: Boolean)

    @Query("SELECT * FROM care_members WHERE strayId = :id ORDER BY id")
    fun careMembers(id: Long): Flow<List<CareMember>>
    @Insert suspend fun insert(m: CareMember)
    @Delete suspend fun delete(m: CareMember)

    /* ---------- log bagi makan ---------- */
    @Query("SELECT * FROM feed_events ORDER BY timeMillis DESC") fun feedEvents(): Flow<List<FeedEvent>>
    @Query("SELECT * FROM feed_events WHERE spotId = :spotId ORDER BY timeMillis DESC")
    fun feedEventsForSpot(spotId: Long): Flow<List<FeedEvent>>
    @Query(
        "SELECT e.* FROM feed_events e INNER JOIN feed_participants p ON p.feedId = e.id " +
            "WHERE p.strayId = :strayId ORDER BY e.timeMillis DESC"
    )
    fun feedEventsForCat(strayId: Long): Flow<List<FeedEvent>>
    @Query("SELECT * FROM feed_events WHERE timeMillis >= :since") fun feedEventsSince(since: Long): Flow<List<FeedEvent>>
    @Query(
        "SELECT * FROM feed_events WHERE spotId = :spotId AND timeMillis >= :start " +
            "AND timeMillis < :endExclusive AND timeMillis <= :now ORDER BY timeMillis DESC, id DESC"
    )
    suspend fun spotFeedEventsOnDayOnce(spotId: Long, start: Long, endExclusive: Long, now: Long): List<FeedEvent>
    @Insert suspend fun insert(e: FeedEvent): Long
    @Delete suspend fun delete(e: FeedEvent)

    @Query("SELECT * FROM feed_participants") fun allParticipants(): Flow<List<FeedParticipant>>
    @Query("SELECT * FROM feed_participants WHERE feedId = :feedId") fun participants(feedId: Long): Flow<List<FeedParticipant>>
    @Query("SELECT * FROM feed_participants WHERE feedId = :feedId ORDER BY id") suspend fun participantsOnce(feedId: Long): List<FeedParticipant>
    @Query("SELECT * FROM feed_participants WHERE strayId = :strayId") fun participantsForCat(strayId: Long): Flow<List<FeedParticipant>>
    @Insert suspend fun insert(p: FeedParticipant)
    @Query("UPDATE feed_participants SET eating = :eating WHERE id = :id")
    suspend fun setParticipantEating(id: Long, eating: Boolean)
    @Query("SELECT EXISTS(SELECT 1 FROM cat_spots WHERE strayId = :strayId AND spotId = :spotId)")
    suspend fun isCatAtSpot(strayId: Long, spotId: Long): Boolean
    @androidx.room.Transaction
    @Query("SELECT * FROM feed_events ORDER BY timeMillis DESC")
    fun feedSessions(): Flow<List<FeedSession>>
}
