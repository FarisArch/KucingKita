package com.kucingkita.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/* ---------- kucing sendiri ---------- */

/** Status neuter kucing sendiri: 0 tak pasti, 1 belum neuter, 2 dah neuter. */
object Neuter {
    const val TAK_PASTI = 0
    const val BELUM = 1
    const val DAH_NEUTER = 2
    val labels = listOf("Tak pasti", "Belum neuter", "Dah neuter")
    fun label(v: Int) = labels.getOrElse(v) { labels[0] }
}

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
    @ColumnInfo(defaultValue = "0") val neuterStatus: Int = Neuter.TAK_PASTI,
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

/* ---------- kucing jalanan ---------- */

/** status TNR: 0 tak pasti, 1 belum neuter, 2 dah plan, 3 dalam pemulihan, 4 dah neuter */
object Tnr {
    const val TAK_PASTI = 0
    const val BELUM = 1
    const val DAH_PLAN = 2
    const val PEMULIHAN = 3
    const val DAH_NEUTER = 4
    val labels = listOf("Tak pasti", "Belum neuter", "Dah plan", "Dalam pemulihan", "Dah neuter")
    fun label(v: Int) = labels.getOrElse(v) { labels[0] }
}

/** sex: 0 tak pasti, 1 jantan, 2 betina */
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
    @ColumnInfo(defaultValue = "") val markings: String = "",
    @ColumnInfo(defaultValue = "") val estimatedAge: String = "",
    @ColumnInfo(defaultValue = "0") val sex: Int = 0,
    @ColumnInfo(defaultValue = "0") val tnrStatus: Int = Tnr.TAK_PASTI,
    val tnrDateMillis: Long? = null,
    val tnrCostRm: Double? = null,
    val tnrPhotoPath: String? = null,
    @ColumnInfo(defaultValue = "") val tnrNotes: String = "",
    val tnrFollowUpMillis: Long? = null,
)

@Entity(tableName = "spots")
data class Spot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** keterangan lokasi (teks bebas, boleh tanpa koordinat) */
    val area: String = "",
    val photoPath: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    @ColumnInfo(defaultValue = "") val notes: String = "",
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    val accuracy: Float? = null,
    val locationSource: String? = null,
)

/** kaitan kucing jalanan dengan spot makan (banyak ke banyak) */
@Entity(
    tableName = "cat_spots",
    primaryKeys = ["strayId", "spotId"],
    foreignKeys = [
        ForeignKey(StrayCat::class, ["id"], ["strayId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Spot::class, ["id"], ["spotId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("spotId")],
)
data class CatSpot(
    val strayId: Long,
    val spotId: Long,
)

@Entity(
    tableName = "sightings",
    foreignKeys = [
        ForeignKey(StrayCat::class, ["id"], ["strayId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Spot::class, ["id"], ["spotId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("strayId"), Index("spotId")],
)
data class Sighting(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val strayId: Long,
    val timeMillis: Long,
    /** keterangan tempat (boleh tanpa GPS) */
    val place: String,
    val note: String = "",
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracy: Float? = null,
    val spotId: Long? = null,
    val photoPath: String? = null,
    @ColumnInfo(defaultValue = "") val appetite: String = "",
    @ColumnInfo(defaultValue = "") val behaviour: String = "",
    @ColumnInfo(defaultValue = "") val health: String = "",
    val locationSource: String? = null,
)

/** Satu log bagi makan (boleh untuk spot = kumpulan, atau kucing individu). */
@Entity(
    tableName = "feed_events",
    foreignKeys = [ForeignKey(Spot::class, ["id"], ["spotId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("spotId")],
)
data class FeedEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timeMillis: Long,
    val spotId: Long? = null,
    /** Makanan kering / Makanan basah / Campur */
    val foodType: String = "Makanan kering",
    val quantity: String = "",
    val unit: String = "g",
    @ColumnInfo(defaultValue = "0") val unknownCats: Int = 0,
    @ColumnInfo(defaultValue = "0") val water: Boolean = false,
    @ColumnInfo(defaultValue = "0") val cleaned: Boolean = false,
    val photoPath: String? = null,
    val note: String = "",
)

/** Siapa yang hadir dalam satu log, dan sama ada betul-betul makan. */
@Entity(
    tableName = "feed_participants",
    foreignKeys = [
        ForeignKey(FeedEvent::class, ["id"], ["feedId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(StrayCat::class, ["id"], ["strayId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("feedId"), Index("strayId")],
)
data class FeedParticipant(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val feedId: Long,
    val strayId: Long,
    @ColumnInfo(defaultValue = "1") val eating: Boolean = true,
)

/** type: "water" = isi air, "clean" = bersihkan kawasan */
@Entity(
    tableName = "spot_logs",
    foreignKeys = [ForeignKey(Spot::class, ["id"], ["spotId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("spotId")],
)
data class SpotLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val spotId: Long,
    val timeMillis: Long,
    val type: String,
    val note: String = "",
)

@Entity(
    tableName = "spot_schedules",
    foreignKeys = [ForeignKey(Spot::class, ["id"], ["spotId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("spotId")],
)
data class SpotSchedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val spotId: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    @ColumnInfo(defaultValue = "1") val enabled: Boolean = true,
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
    tableName = "stray_vet_records",
    foreignKeys = [ForeignKey(StrayCat::class, ["id"], ["strayId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("strayId")],
)
data class StrayVetRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val strayId: Long,
    val title: String,
    val dateMillis: Long,
    val notes: String = "",
    @ColumnInfo(defaultValue = "0") val done: Boolean = false,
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
    val role: String,
)

data class FeedSession(
    @androidx.room.Embedded val event: FeedEvent,
    @androidx.room.Relation(parentColumn = "id", entityColumn = "feedId")
    val participants: List<FeedParticipant>,
)
