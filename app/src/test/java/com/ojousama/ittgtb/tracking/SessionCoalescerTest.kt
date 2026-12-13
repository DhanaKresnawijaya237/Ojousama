package com.ojousama.ittgtb.tracking

import com.ojousama.ittgtb.data.UsageSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionCoalescerTest {

    private fun chunk(
        id: Long,
        pkg: String,
        label: String,
        startSec: Long,
        endSec: Long,
        duringBedtime: Boolean = true,
        source: String = "live",
    ) = UsageSessionEntity(
        id = id,
        clientSessionId = "c-$id",
        nightDate = "2026-12-13",
        source = source,
        appPackage = pkg,
        appLabel = label,
        startedAtMs = startSec * 1000L,
        endedAtMs = endSec * 1000L,
        durationSec = (endSec - startSec).toInt(),
        duringBedtime = duringBedtime,
        synced = true,
    )

    @Test
    fun mergesConsecutiveFiveMinuteChunksOfSameApp() {
        val input = listOf(
            chunk(3, "com.instagram.android", "Instagram", 600, 900),
            chunk(2, "com.instagram.android", "Instagram", 300, 600),
            chunk(1, "com.instagram.android", "Instagram", 0, 300),
        )
        val merged = coalesceUsageSessions(input)
        assertEquals(1, merged.size)
        assertEquals(0L, merged[0].startedAtMs)
        assertEquals(900_000L, merged[0].endedAtMs)
        assertEquals(900, merged[0].durationSec)
    }

    @Test
    fun separatesDifferentAppsOrLargeGaps() {
        val input = listOf(
            chunk(4, "com.instagram.android", "Instagram", 1000, 1300),
            chunk(3, "com.google.android.youtube", "YouTube", 600, 900),
            chunk(2, "com.instagram.android", "Instagram", 300, 600),
            chunk(1, "com.instagram.android", "Instagram", 0, 300),
        )
        val merged = coalesceUsageSessions(input)
        assertEquals(3, merged.size)
        // Newest-first order
        assertEquals("Instagram", merged[0].appLabel)
        assertEquals(300, merged[0].durationSec)
        assertEquals("YouTube", merged[1].appLabel)
        assertEquals(300, merged[1].durationSec)
        assertEquals("Instagram", merged[2].appLabel)
        assertEquals(600, merged[2].durationSec)
    }
}
