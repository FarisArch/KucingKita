package com.kucingkita.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kucingkita.app.data.FeedParticipant
import com.kucingkita.app.data.SpotLog
import java.time.ZoneId

private data class HistoryRow(
    val time: Long,
    val title: String,
    val main: String,
    val note: String = "",
)

private data class HistoryData(
    val title: String,
    val rows: List<HistoryRow>,
)

/**
 * Senarai penuh untuk satu jenis sejarah. Data datang dari aliran sedia ada;
 * tiada had `take()` di sini, jadi semua rekod boleh dicapai.
 * Kepala tarikh dikumpul ikut hari tempatan.
 */
@Composable
fun HistoryScreen(vm: AppViewModel, kind: String, onBack: () -> Unit) {
    val ownedFeeds by vm.selFeedings.collectAsStateWithLifecycle(emptyList())
    val ownedSchedules by vm.selSchedules.collectAsStateWithLifecycle(emptyList())
    val strayFeeds by vm.selCatFeeds.collectAsStateWithLifecycle(emptyList())
    val straySightings by vm.selSightings.collectAsStateWithLifecycle(emptyList())
    val strayHealth by vm.selHealth.collectAsStateWithLifecycle(emptyList())
    val strayVets by vm.selStrayVets.collectAsStateWithLifecycle(emptyList())
    val spotFeeds by vm.selSpotFeeds.collectAsStateWithLifecycle(emptyList())
    val spotLogs by vm.selSpotLogs.collectAsStateWithLifecycle(emptyList())
    val spotSightings by vm.selSpotSightings.collectAsStateWithLifecycle(emptyList())
    val spotSchedules by vm.selSpotSchedules.collectAsStateWithLifecycle(emptyList())
    val allSpotSchedules by vm.allSpotSchedules.collectAsStateWithLifecycle(emptyList())
    val participants by vm.allParticipants.collectAsStateWithLifecycle(emptyList())
    val strays by vm.strays.collectAsStateWithLifecycle(emptyList())

    val data = historyData(
        kind = kind,
        ownedFeeds = ownedFeeds,
        ownedSchedules = ownedSchedules.map { it.hour to it.minute },
        strayFeeds = strayFeeds,
        straySightings = straySightings,
        strayHealth = strayHealth,
        strayVets = strayVets,
        spotFeeds = spotFeeds,
        spotLogs = spotLogs,
        spotSightings = spotSightings,
        spotSchedules = spotSchedules.map { it.hour to it.minute },
        allSpotSchedules = allSpotSchedules.map { it.hour to it.minute },        participants = participants,
        strays = strays.map { it.id to it.name }.toMap(),
    )

    Column {
        TopBar(data.title, onBack)
        if (data.rows.isEmpty()) {
            Empty("Belum ada rekod.")
        } else {
            val grouped = data.rows.groupBy {
                java.time.Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).toLocalDate()
            }.toSortedMap(compareByDescending { it })
            LazyColumn(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                grouped.forEach { (day, rows) ->
                    item(key = "day-$day") {
                        Text(
                            fmtDate(day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()),
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextTeal,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    items(rows) { row ->
                        Card2(Modifier.fillMaxWidth()) {
                            Text(row.title, fontSize = 11.sp, color = TextTeal)
                            Text(row.main, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (row.note.isNotBlank()) Text(row.note, fontSize = 12.sp, color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

private fun historyData(
    kind: String,
    ownedFeeds: List<com.kucingkita.app.data.FeedingLog>,
    ownedSchedules: List<Pair<Int, Int>>,
    strayFeeds: List<com.kucingkita.app.data.FeedEvent>,
    straySightings: List<com.kucingkita.app.data.Sighting>,
    strayHealth: List<com.kucingkita.app.data.HealthNote>,
    strayVets: List<com.kucingkita.app.data.StrayVetRecord>,
    spotFeeds: List<com.kucingkita.app.data.FeedEvent>,
    spotLogs: List<SpotLog>,
    spotSightings: List<com.kucingkita.app.data.Sighting>,
    spotSchedules: List<Pair<Int, Int>>,
    allSpotSchedules: List<Pair<Int, Int>>,
    participants: List<FeedParticipant>,
    strays: Map<Long, String>,
): HistoryData = when (kind) {
    "ownedfeed" -> HistoryData(
        "Semua Log Makan",
        ownedFeeds.map {
            HistoryRow(
                it.timeMillis, fmtTime(it.timeMillis),
                it.food + (it.amountGrams?.let { g -> " · $g g" } ?: ""),
                scheduleSourceText(it.timeMillis, ownedSchedules) ?: "",
            )
        },
    )
    "strayfeed" -> HistoryData(
        "Semua Log Makan",
        strayFeeds.map { e ->
            val names = participants.filter { it.feedId == e.id && it.eating }
                .mapNotNull { p -> strays[p.strayId] }
            HistoryRow(
                e.timeMillis, fmtTime(e.timeMillis),
                feedAmountText(e.foodType, e.quantity, e.unit),
                listOfNotNull(
                    names.takeIf { it.isNotEmpty() }?.joinToString(", "),
                    scheduleSourceText(e.timeMillis, allSpotSchedules),
                    e.note.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
            )
        },
    )
    "straysightings" -> HistoryData(
        "Semua Sighting",
        straySightings.map { g ->
            HistoryRow(
                g.timeMillis, fmtDateTime(g.timeMillis),
                g.place.ifBlank { if (g.lat != null) coordsText(g.lat, g.lon) else "Tiada lokasi" },
                g.note,
            )
        },
    )
    "strayhealth" -> HistoryData(
        "Semua Nota & Rekod Vet",
        (
            strayHealth.map { h -> HistoryRow(h.timeMillis, "Nota kesihatan · ${fmtDateTime(h.timeMillis)}", h.note) } +
                strayVets.map { v ->
                    HistoryRow(
                        v.dateMillis,
                        "Rekod vet · ${fmtDateTime(v.dateMillis)}" + if (v.done) " · Dah siap" else "",
                        v.title,
                        v.notes,
                    )
                }
            ).sortedByDescending { it.time },
    )
    "spotfeed" -> HistoryData(
        "Semua Log Makan",
        spotFeeds.map { e ->
            val names = participants.filter { it.feedId == e.id && it.eating }
                .mapNotNull { p -> strays[p.strayId] }
            HistoryRow(
                e.timeMillis, fmtTime(e.timeMillis),
                feedAmountText(e.foodType, e.quantity, e.unit),
                listOfNotNull(
                    names.takeIf { it.isNotEmpty() }?.joinToString(", "),
                    scheduleSourceText(e.timeMillis, spotSchedules),
                    e.note.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
            )
        },
    )
    "spotlogs" -> HistoryData(
        "Semua Rekod Air & Bersih",
        spotLogs.map { l ->
            HistoryRow(
                l.timeMillis, fmtTime(l.timeMillis),
                if (l.type == "water") "Isi air" else "Bersih kawasan",
                listOfNotNull(spotLogSourceText(l, spotFeeds), l.note.takeIf { it.isNotBlank() }).joinToString(" · "),
            )
        },
    )
    "spotsightings" -> HistoryData(
        "Semua Sighting",
        spotSightings.map { g ->
            HistoryRow(
                g.timeMillis, fmtDateTime(g.timeMillis),
                strays[g.strayId] ?: "Kucing",
                listOfNotNull(g.place.takeIf { it.isNotBlank() }, g.note.takeIf { it.isNotBlank() }).joinToString(" · "),
            )
        },
    )
    else -> HistoryData("Sejarah", emptyList())
}
