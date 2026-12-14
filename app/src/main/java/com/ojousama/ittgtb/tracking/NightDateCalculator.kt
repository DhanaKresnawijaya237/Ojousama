package com.ojousama.ittgtb.tracking

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class BedtimeSchedule(
    val bedtimeStart: LocalTime = LocalTime.of(23, 30),
    val bedtimeEnd: LocalTime = LocalTime.of(7, 0),
    val graceMinutes: Int = 5,
    val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    /** True for standard overnight schedules like 23:30 -> 07:00. */
    val isOvernight: Boolean
        get() = bedtimeStart.isAfter(bedtimeEnd)
}

data class BedtimeWindow(
    val nightDate: LocalDate,
    val captureStart: Instant, // bedtimeStart - 1 hour (spec §6.3)
    val bedtimeStart: Instant,
    val bedtimeEnd: Instant,
)

data class SplitSessionSegment(
    val nightDate: LocalDate,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val duringBedtime: Boolean,
) {
    val durationSec: Int
        get() = ((endedAtMs - startedAtMs).coerceAtLeast(0L) / 1000L).toInt()
}

object NightDateCalculator {

    /**
     * Returns the UTC bounds for a given [nightDate] under [schedule], resolving DST via IANA [ZoneId].
     */
    fun windowForNight(nightDate: LocalDate, schedule: BedtimeSchedule): BedtimeWindow {
        val startZdt = ZonedDateTime.of(nightDate, schedule.bedtimeStart, schedule.zoneId)
        val endDate = if (schedule.isOvernight) nightDate.plusDays(1) else nightDate
        val endZdt = ZonedDateTime.of(endDate, schedule.bedtimeEnd, schedule.zoneId)
        val captureStart = startZdt.minusHours(1).toInstant()
        return BedtimeWindow(
            nightDate = nightDate,
            captureStart = captureStart,
            bedtimeStart = startZdt.toInstant(),
            bedtimeEnd = endZdt.toInstant(),
        )
    }

    /**
     * Determines the evening anchor `night_date` for [instant] under [schedule].
     * For overnight schedules (e.g., 23:30 -> 07:00), times before `bedtimeEnd` belong to yesterday's night.
     */
    fun nightDateFor(instant: Instant, schedule: BedtimeSchedule): LocalDate {
        val local = instant.atZone(schedule.zoneId)
        return if (schedule.isOvernight && local.toLocalTime().isBefore(schedule.bedtimeEnd)) {
            local.toLocalDate().minusDays(1)
        } else {
            local.toLocalDate()
        }
    }

    /** True if [instant] falls inside `[bedtimeStart, bedtimeEnd)` of its corresponding night. */
    fun isInsideBedtime(instant: Instant, schedule: BedtimeSchedule): Boolean {
        val night = nightDateFor(instant, schedule)
        val w = windowForNight(night, schedule)
        return !instant.isBefore(w.bedtimeStart) && instant.isBefore(w.bedtimeEnd)
    }

    /**
     * Computes the strict sleep core `[start + edge, end - edge]` as a formatted string like `"03:30 – 08:30"`,
     * matching the backend guardrail that caps each edge buffer at 1/4 of the total sleep window.
     */
    fun formatStrictCoreRange(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        graceMinutes: Int,
    ): String {
        val startTotal = startHour * 60 + startMinute
        val endTotal = endHour * 60 + endMinute
        val durationMin = if (endTotal > startTotal) {
            endTotal - startTotal
        } else {
            (24 * 60 - startTotal) + endTotal
        }
        val effectiveEdge = graceMinutes.coerceAtLeast(0).coerceAtMost(durationMin / 4)
        val coreStart = (startTotal + effectiveEdge) % (24 * 60)
        val coreEnd = (endTotal - effectiveEdge + 24 * 60) % (24 * 60)
        return "%02d:%02d – %02d:%02d".format(
            coreStart / 60,
            coreStart % 60,
            coreEnd / 60,
            coreEnd % 60,
        )
    }

    /**
     * Returns the most recently completed `night_date` whose `bedtime_end` has already passed as of [now].
     */
    fun latestCompletedNightDate(now: Instant, schedule: BedtimeSchedule): LocalDate {
        val today = now.atZone(schedule.zoneId).toLocalDate()
        val candidates = listOf(today, today.minusDays(1), today.minusDays(2))
        for (candidate in candidates) {
            val w = windowForNight(candidate, schedule)
            if (!now.isBefore(w.bedtimeEnd)) {
                return candidate
            }
        }
        return today.minusDays(1)
    }

    /**
     * Splits an interval `[startedAtMs, endedAtMs]` along `bedtime_start` and `bedtime_end` boundaries.
     * Segments outside `[bedtime_start - 1h, bedtime_end]` are still tagged `duringBedtime = false`
     * when [retainAllSegments] is true (useful for Phase 1 diagnostics), or filtered to the capture window
     * when [retainAllSegments] is false (matching spec §6.3 storage reduction).
     */
    fun splitInterval(
        startedAtMs: Long,
        endedAtMs: Long,
        schedule: BedtimeSchedule,
        retainAllSegments: Boolean = true,
    ): List<SplitSessionSegment> {
        if (endedAtMs <= startedAtMs) return emptyList()

        val startInstant = Instant.ofEpochMilli(startedAtMs)
        val endInstant = Instant.ofEpochMilli(endedAtMs)

        val firstNight = nightDateFor(startInstant, schedule).minusDays(1)
        val lastNight = nightDateFor(endInstant, schedule).plusDays(1)

        val windows = mutableListOf<BedtimeWindow>()
        var d = firstNight
        while (!d.isAfter(lastNight)) {
            windows.add(windowForNight(d, schedule))
            d = d.plusDays(1)
        }

        // Collect all split points inside (startedAtMs, endedAtMs)
        val cutPoints = sortedSetOf(startedAtMs, endedAtMs)
        for (w in windows) {
            val bs = w.bedtimeStart.toEpochMilli()
            val be = w.bedtimeEnd.toEpochMilli()
            val cs = w.captureStart.toEpochMilli()
            if (bs in (startedAtMs + 1) until endedAtMs) cutPoints.add(bs)
            if (be in (startedAtMs + 1) until endedAtMs) cutPoints.add(be)
            if (cs in (startedAtMs + 1) until endedAtMs) cutPoints.add(cs)
        }

        val sorted = cutPoints.toList()
        val result = mutableListOf<SplitSessionSegment>()
        for (i in 0 until sorted.size - 1) {
            val segStart = sorted[i]
            val segEnd = sorted[i + 1]
            if (segEnd <= segStart) continue
            val midpoint = Instant.ofEpochMilli(segStart + (segEnd - segStart) / 2)
            val matchingWindow = windows.firstOrNull { w ->
                !midpoint.isBefore(w.captureStart) && midpoint.isBefore(w.bedtimeEnd)
            }
            if (matchingWindow != null) {
                val duringBedtime = !midpoint.isBefore(matchingWindow.bedtimeStart) &&
                    midpoint.isBefore(matchingWindow.bedtimeEnd)
                result.add(
                    SplitSessionSegment(
                        nightDate = matchingWindow.nightDate,
                        startedAtMs = segStart,
                        endedAtMs = segEnd,
                        duringBedtime = duringBedtime,
                    )
                )
            } else if (retainAllSegments) {
                result.add(
                    SplitSessionSegment(
                        nightDate = nightDateFor(midpoint, schedule),
                        startedAtMs = segStart,
                        endedAtMs = segEnd,
                        duringBedtime = false,
                    )
                )
            }
        }
        return result
    }
}
