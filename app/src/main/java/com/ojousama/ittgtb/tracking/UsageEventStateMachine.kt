package com.ojousama.ittgtb.tracking

enum class UsageEventKind {
    ACTIVITY_RESUMED,
    ACTIVITY_PAUSED,
    SCREEN_NON_INTERACTIVE,
    KEYGUARD_SHOWN,
    DEVICE_SHUTDOWN,
}

data class UsageEventRecord(
    val packageName: String,
    val kind: UsageEventKind,
    val timestampMs: Long,
)

data class UsageInterval(
    val packageName: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
) {
    val durationMs: Long get() = (endedAtMs - startedAtMs).coerceAtLeast(0L)
}

/**
 * Pure Kotlin state machine that converts raw UsageStatsManager events into clean closed intervals.
 * Handles unpaired ACTIVITY_RESUMED events (app crashes, swipe-kills, screen locks, device shutdowns)
 * so an interval can never remain open indefinitely.
 */
object UsageEventStateMachine {

    /**
     * Parses chronological [events] inside `[windowStartMs, windowEndMs]` into closed [UsageInterval]s.
     * Any interval shorter than [minDurationMs] (default 1s) is ignored as transient noise.
     */
    fun extractIntervals(
        events: List<UsageEventRecord>,
        windowStartMs: Long,
        windowEndMs: Long,
        minDurationMs: Long = 1_000L,
    ): List<UsageInterval> {
        if (events.isEmpty() || windowEndMs <= windowStartMs) return emptyList()

        val sorted = events.sortedBy { it.timestampMs }
        val result = mutableListOf<UsageInterval>()

        var activePackage: String? = null
        var activeStartMs: Long = 0L

        fun closeActive(endMs: Long) {
            val pkg = activePackage ?: return
            val clampedStart = activeStartMs.coerceIn(windowStartMs, windowEndMs)
            val clampedEnd = endMs.coerceIn(windowStartMs, windowEndMs)
            if (clampedEnd - clampedStart >= minDurationMs) {
                result.add(UsageInterval(pkg, clampedStart, clampedEnd))
            }
            activePackage = null
            activeStartMs = 0L
        }

        for (event in sorted) {
            when (event.kind) {
                UsageEventKind.ACTIVITY_RESUMED -> {
                    if (activePackage == event.packageName) {
                        // Same package resumed another activity; keep single continuous session
                        continue
                    }
                    if (activePackage != null) {
                        closeActive(event.timestampMs)
                    }
                    activePackage = event.packageName
                    activeStartMs = event.timestampMs
                }

                UsageEventKind.ACTIVITY_PAUSED -> {
                    if (activePackage == event.packageName) {
                        closeActive(event.timestampMs)
                    }
                }

                UsageEventKind.SCREEN_NON_INTERACTIVE,
                UsageEventKind.KEYGUARD_SHOWN,
                UsageEventKind.DEVICE_SHUTDOWN -> {
                    closeActive(event.timestampMs)
                }
            }
        }

        // If an app was still active at the end of the query window, cap it cleanly at windowEndMs.
        if (activePackage != null) {
            closeActive(windowEndMs)
        }

        return mergeAdjacentSamePackage(result, maxGapMs = 1_500L)
    }

    /**
     * Merges consecutive intervals for the same package separated by <= [maxGapMs]
     * (e.g. rapid activity transitions within the same app).
     */
    fun mergeAdjacentSamePackage(
        intervals: List<UsageInterval>,
        maxGapMs: Long = 1_500L,
    ): List<UsageInterval> {
        if (intervals.size <= 1) return intervals
        val sorted = intervals.sortedBy { it.startedAtMs }
        val merged = mutableListOf<UsageInterval>()
        var current = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.packageName == current.packageName && next.startedAtMs - current.endedAtMs <= maxGapMs) {
                current = current.copy(endedAtMs = maxOf(current.endedAtMs, next.endedAtMs))
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    /**
     * Computes union total duration in seconds across potentially overlapping intervals
     * (prevents double-counting when live polling and morning backfill overlap).
     */
    fun mergedTotalDurationSec(intervals: List<Pair<Long, Long>>): Int {
        if (intervals.isEmpty()) return 0
        val sorted = intervals
            .filter { it.second > it.first }
            .sortedBy { it.first }
        if (sorted.isEmpty()) return 0

        var totalMs = 0L
        var curStart = sorted[0].first
        var curEnd = sorted[0].second
        for (i in 1 until sorted.size) {
            val (s, e) = sorted[i]
            if (s <= curEnd) {
                curEnd = maxOf(curEnd, e)
            } else {
                totalMs += (curEnd - curStart)
                curStart = s
                curEnd = e
            }
        }
        totalMs += (curEnd - curStart)
        return (totalMs / 1000L).toInt()
    }
}
