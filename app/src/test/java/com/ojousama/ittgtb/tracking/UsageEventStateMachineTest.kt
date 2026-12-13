package com.ojousama.ittgtb.tracking

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageEventStateMachineTest {

    @Test
    fun `closes unpaired ACTIVITY_RESUMED when screen locks or keyguard shows`() {
        val t0 = 1_000_000L
        val events = listOf(
            UsageEventRecord("com.google.android.youtube", UsageEventKind.ACTIVITY_RESUMED, t0),
            // No ACTIVITY_PAUSED emitted before screen turns off!
            UsageEventRecord("android", UsageEventKind.SCREEN_NON_INTERACTIVE, t0 + 120_000L),
        )

        val intervals = UsageEventStateMachine.extractIntervals(
            events = events,
            windowStartMs = t0 - 10_000L,
            windowEndMs = t0 + 600_000L,
        )

        assertEquals(1, intervals.size)
        assertEquals("com.google.android.youtube", intervals[0].packageName)
        assertEquals(120_000L, intervals[0].durationMs)
    }

    @Test
    fun `switching directly to another app closes previous unpaired app`() {
        val t0 = 2_000_000L
        val events = listOf(
            UsageEventRecord("com.instagram.android", UsageEventKind.ACTIVITY_RESUMED, t0),
            UsageEventRecord("com.google.android.youtube", UsageEventKind.ACTIVITY_RESUMED, t0 + 45_000L),
            UsageEventRecord("com.google.android.youtube", UsageEventKind.ACTIVITY_PAUSED, t0 + 105_000L),
        )

        val intervals = UsageEventStateMachine.extractIntervals(
            events = events,
            windowStartMs = t0,
            windowEndMs = t0 + 200_000L,
        )

        assertEquals(2, intervals.size)
        assertEquals("com.instagram.android", intervals[0].packageName)
        assertEquals(45_000L, intervals[0].durationMs)
        assertEquals("com.google.android.youtube", intervals[1].packageName)
        assertEquals(60_000L, intervals[1].durationMs)
    }

    @Test
    fun `mergedTotalDurationSec prevents double counting overlapping live and backfill sessions`() {
        val base = 10_000_000L
        val spans = listOf(
            base to (base + 60_000L),             // live session: 0..60s
            (base + 2_000L) to (base + 63_000L),  // backfill jitter: 2..63s (overlaps live!)
            (base + 120_000L) to (base + 150_000L), // separate 30s session
        )

        // Union should be 63s + 30s = 93s (not 60 + 61 + 30 = 151s)
        assertEquals(93, UsageEventStateMachine.mergedTotalDurationSec(spans))
    }
}
