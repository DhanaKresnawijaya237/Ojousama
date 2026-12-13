package com.ojousama.ittgtb.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class NightDateCalculatorTest {

    private val sgZone = ZoneId.of("Asia/Singapore")
    private val overnightSchedule = BedtimeSchedule(
        bedtimeStart = LocalTime.of(23, 30),
        bedtimeEnd = LocalTime.of(7, 0),
        graceMinutes = 5,
        zoneId = sgZone,
    )

    @Test
    fun `overnight activity at 01_40 belongs to previous calendar night_date`() {
        val instant = ZonedDateTime.of(2026, 12, 14, 1, 40, 0, 0, sgZone).toInstant()
        assertEquals(LocalDate.of(2026, 12, 13), NightDateCalculator.nightDateFor(instant, overnightSchedule))
        assertTrue(NightDateCalculator.isInsideBedtime(instant, overnightSchedule))
    }

    @Test
    fun `same-day late owl schedule 01_00 to 09_00 anchors to same date`() {
        val lateOwl = BedtimeSchedule(
            bedtimeStart = LocalTime.of(1, 0),
            bedtimeEnd = LocalTime.of(9, 0),
            graceMinutes = 5,
            zoneId = sgZone,
        )
        val at0230 = ZonedDateTime.of(2026, 12, 14, 2, 30, 0, 0, sgZone).toInstant()
        val at0930 = ZonedDateTime.of(2026, 12, 14, 9, 30, 0, 0, sgZone).toInstant()

        assertEquals(LocalDate.of(2026, 12, 14), NightDateCalculator.nightDateFor(at0230, lateOwl))
        assertTrue(NightDateCalculator.isInsideBedtime(at0230, lateOwl))
        assertFalse(NightDateCalculator.isInsideBedtime(at0930, lateOwl))
    }

    @Test
    fun `boundary splitting splits session spanning bedtime_start into two rows`() {
        val start = ZonedDateTime.of(2026, 12, 13, 23, 15, 0, 0, sgZone).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 12, 13, 23, 45, 0, 0, sgZone).toInstant().toEpochMilli()

        val segments = NightDateCalculator.splitInterval(start, end, overnightSchedule, retainAllSegments = false)

        assertEquals(2, segments.size)
        assertEquals(LocalDate.of(2026, 12, 13), segments[0].nightDate)
        assertFalse(segments[0].duringBedtime)
        assertEquals(900, segments[0].durationSec)

        assertEquals(LocalDate.of(2026, 12, 13), segments[1].nightDate)
        assertTrue(segments[1].duringBedtime)
        assertEquals(900, segments[1].durationSec)
    }

    @Test
    fun `latestCompletedNightDate advances right after bedtime_end`() {
        val at0659 = ZonedDateTime.of(2026, 12, 14, 6, 59, 0, 0, sgZone).toInstant()
        val at0701 = ZonedDateTime.of(2026, 12, 14, 7, 1, 0, 0, sgZone).toInstant()

        assertEquals(LocalDate.of(2026, 12, 12), NightDateCalculator.latestCompletedNightDate(at0659, overnightSchedule))
        assertEquals(LocalDate.of(2026, 12, 13), NightDateCalculator.latestCompletedNightDate(at0701, overnightSchedule))
    }

    @Test
    fun `handles DST spring-forward transition cleanly`() {
        val nyZone = ZoneId.of("America/New_York")
        val nySchedule = BedtimeSchedule(
            bedtimeStart = LocalTime.of(23, 30),
            bedtimeEnd = LocalTime.of(7, 0),
            graceMinutes = 5,
            zoneId = nyZone,
        )
        // 2026-03-08 is US DST spring-forward (2:00 AM -> 3:00 AM), so 23:30->07:00 is 6.5 hours instead of 7.5 hours
        val window = NightDateCalculator.windowForNight(LocalDate.of(2026, 3, 7), nySchedule)
        val durationMinutes = (window.bedtimeEnd.epochSecond - window.bedtimeStart.epochSecond) / 60
        assertEquals(390L, durationMinutes)
    }
}
