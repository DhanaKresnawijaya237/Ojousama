package com.ojousama.ittgtb.tracking

import com.ojousama.ittgtb.data.UsageSessionEntity

/**
 * Merges consecutive same-app chunks (e.g. 5-minute periodic durability checkpoints)
 * into single clean sessions for UI display without altering underlying synced Room rows.
 * Input may be in any order; output is sorted newest-first by `startedAtMs`.
 */
fun coalesceUsageSessions(
    sessions: List<UsageSessionEntity>,
    maxGapMs: Long = 15_000L,
): List<UsageSessionEntity> {
    if (sessions.size <= 1) return sessions
    val chronological = sessions.sortedBy { it.startedAtMs }
    val merged = ArrayList<UsageSessionEntity>(chronological.size)

    for (next in chronological) {
        val prev = merged.lastOrNull()
        val canMerge = prev != null &&
            prev.appPackage == next.appPackage &&
            prev.appLabel == next.appLabel &&
            prev.nightDate == next.nightDate &&
            prev.duringBedtime == next.duringBedtime &&
            prev.source == next.source &&
            next.startedAtMs <= prev.endedAtMs + maxGapMs

        if (canMerge && prev != null) {
            val combinedEnd = maxOf(prev.endedAtMs, next.endedAtMs)
            val combinedDurationSec = ((combinedEnd - prev.startedAtMs) / 1000L)
                .toInt()
                .coerceAtLeast(prev.durationSec + next.durationSec)
            merged[merged.lastIndex] = prev.copy(
                endedAtMs = combinedEnd,
                durationSec = combinedDurationSec,
                synced = prev.synced && next.synced,
            )
        } else {
            merged.add(next)
        }
    }

    return merged.sortedByDescending { it.startedAtMs }
}
