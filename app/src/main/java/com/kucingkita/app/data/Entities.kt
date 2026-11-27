package com.kucingkita.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** gender: 0 = tak pasti, 1 = jantan, 2 = betina */
@Entity(tableName = "cats")
data class Cat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val breed: String = "",
    val birthDateMillis: Long? = null,
    val notes: String = "",
    @ColumnInfo(defaultValue = "0") val gender: Int = 0,
    val photoPath: String? = null,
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
    tableName = "feeding_schedules",
    foreignKeys = [ForeignKey(Cat::class, ["id"], ["catId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("catId")],
)
data class FeedingSchedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val catId: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    val grams: Int? = null,
    val enabled: Boolean = true,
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

/** Kucing jalanan / komuniti. */
@Entity(tableName = "strays")
data class StrayCat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val photoPath: String? = null,
    val description: String = "",
    val spotId: Long? = null,
    val neutered: Boolean = false,
    val neuterDateMillis: Long? = null,
    val procedure: String = "",
    val clinic: String = "",
)

@Entity(tableName = "spots")
data class Spot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val area: String = "",
)

@Entity(
    tableName = "sightings",
    foreignKeys = [ForeignKey(StrayCat::class, ["id"], ["strayId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("strayId")],
)
data class Sighting(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val strayId: Long,
    val timeMillis: Long,
    val place: String,
    val note: String = "",
)

@Entity(
    tableName = "stray_feedings",
    foreignKeys = [ForeignKey(StrayCat::class, ["id"], ["strayId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("strayId")],
)
data class StrayFeeding(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val strayId: Long,
    val timeMillis: Long,
    val food: String,
    val amount: String = "",
)

@Entity(
    tableName = "health_notes",
    foreignKeys = [ForeignKey(StrayCat::class, ["id"], ["strayId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("strayId")],
)
data class HealthNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val strayId: Long,
    val timeMillis: Long,
    val note: String,
)

@Entity(
    tableName = "care_members",
    foreignKeys = [ForeignKey(StrayCat::class, ["id"], ["strayId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("strayId")],
)
data class CareMember(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val strayId: Long,
    val name: String,
    val role: String = "Feeder",
)
