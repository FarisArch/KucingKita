package com.kucingkita.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Cat::class, FeedingLog::class, WeightLog::class, VetRecord::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "kucingkita.db")
                .build().also { inst = it }
        }
    }
}

/** Single access point for data. Swap/extend this for cloud sync later. */
class CatRepository(private val dao: AppDao) {
    val cats = dao.cats()
    fun cat(id: Long) = dao.cat(id)
    fun feedings(id: Long) = dao.feedings(id)
    fun weights(id: Long) = dao.weights(id)
    fun vets(id: Long) = dao.vets(id)
    suspend fun add(c: Cat) = dao.insert(c)
    suspend fun remove(c: Cat) = dao.delete(c)
    suspend fun add(f: FeedingLog) = dao.insert(f)
    suspend fun remove(f: FeedingLog) = dao.delete(f)
    suspend fun add(w: WeightLog) = dao.insert(w)
    suspend fun remove(w: WeightLog) = dao.delete(w)
    suspend fun add(v: VetRecord) = dao.insert(v)
    suspend fun remove(v: VetRecord) = dao.delete(v)
}
