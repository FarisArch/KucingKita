package com.kucingkita.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM cats ORDER BY name") fun cats(): Flow<List<Cat>>
    @Query("SELECT * FROM cats WHERE id = :id") fun cat(id: Long): Flow<Cat?>
    @Insert suspend fun insert(c: Cat): Long
    @Delete suspend fun delete(c: Cat)

    @Query("SELECT * FROM feeding_logs WHERE catId = :id ORDER BY timeMillis DESC")
    fun feedings(id: Long): Flow<List<FeedingLog>>
    @Insert suspend fun insert(f: FeedingLog)
    @Delete suspend fun delete(f: FeedingLog)

    @Query("SELECT * FROM weight_logs WHERE catId = :id ORDER BY timeMillis ASC")
    fun weights(id: Long): Flow<List<WeightLog>>
    @Insert suspend fun insert(w: WeightLog)
    @Delete suspend fun delete(w: WeightLog)

    @Query("SELECT * FROM vet_records WHERE catId = :id ORDER BY dateMillis DESC")
    fun vets(id: Long): Flow<List<VetRecord>>
    @Insert suspend fun insert(v: VetRecord)
    @Delete suspend fun delete(v: VetRecord)

    @Query("SELECT * FROM vet_records WHERE done = 0 AND nextDueMillis IS NOT NULL AND nextDueMillis <= :until")
    suspend fun dueVets(until: Long): List<VetRecord>
    @Query("UPDATE vet_records SET done = :done WHERE id = :id") suspend fun setDone(id: Long, done: Boolean)
    @Query("SELECT * FROM cats WHERE id = :id") suspend fun catOnce(id: Long): Cat?
}
