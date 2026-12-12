package com.kucingkita.app.ui

import com.kucingkita.app.data.FeedEvent
import com.kucingkita.app.data.SpotLog
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TraceTest {
    private val at8 = LocalDateTime.of(2026, 12, 12, 8, 0)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun matchesScheduleByLocalHourAndMinute() {
        assertEquals("dari jadual 08:00", scheduleSourceText(at8, listOf(8 to 0)))
        assertNull(scheduleSourceText(at8, listOf(9 to 0)))
        assertNull(scheduleSourceText(at8, emptyList()))
    }

    @Test fun spotLogLinksOnlyWhenSameTimeAndFlag() {
        val waterFeed = FeedEvent(id = 1, timeMillis = at8, spotId = 1, water = true, cleaned = false)
        val waterLog = SpotLog(id = 1, spotId = 1, timeMillis = at8, type = "water")
        val cleanLog = SpotLog(id = 2, spotId = 1, timeMillis = at8, type = "clean")
        assertEquals("dari log makan ${fmtTime(at8)}", spotLogSourceText(waterLog, listOf(waterFeed)))
        assertNull(spotLogSourceText(cleanLog, listOf(waterFeed)))
        assertNull(spotLogSourceText(waterLog, emptyList()))
    }
}
