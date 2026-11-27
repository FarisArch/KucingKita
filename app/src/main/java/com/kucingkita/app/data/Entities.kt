package com.kucingkita.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "cats")
data class Cat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val breed: String = "",
    val birthDateMillis: Long? = null,
    val notes: String = "",
)

@Entity(
    tableName = "feeding_logs",
    foreignKeys = [ForeignKey(Cat::class, ["id"], ["catId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("catId")],
)
data class FeedingLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val catId: Long,
    val timeMillis: Long,
    val food: String,
    val amountGrams: Int? = null,
)

@Entity(
    tableName = "weight_logs",
    foreignKeys = [ForeignKey(Cat::class, ["id"], ["catId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("catId")],
)
data class WeightLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val catId: Long,
    val timeMillis: Long,
    val kg: Double,
)

@Entity(
    tableName = "vet_records",
    foreignKeys = [ForeignKey(Cat::class, ["id"], ["catId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("catId")],
)
data class VetRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val catId: Long,
    val title: String,
    val dateMillis: Long,
    val nextDueMillis: Long? = null,
    val notes: String = "",
    @ColumnInfo(defaultValue = "0") val done: Boolean = false,
)
