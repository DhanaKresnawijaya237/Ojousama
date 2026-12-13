package com.ojousama.ittgtb.tracking

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import com.ojousama.ittgtb.data.TrackerLogEntity
import com.ojousama.ittgtb.data.TrackerPreferences
import com.ojousama.ittgtb.data.TrackingDatabase
import com.ojousama.ittgtb.data.UsageSessionEntity
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class BackfillResult(
    val nightDate: LocalDate,
    val sessionsRecorded: Int,
    val bedtimeUsageSec: Int,
    val skippedReason: String? = null,
)

class MorningBackfillRunner(
    private val context: Context,
    private val prefs: TrackerPreferences,
    private val db: TrackingDatabase,
    private val appResolver: AppResolver,
) {

    /**
     * Queries Android's OS-level UsageStatsManager.queryEvents() across the entire completed
     * bedtime window (`[bedtime_start - 1h, bedtime_end]`) to reconcile any intervals missed
     * during Airplane Mode or OEM service kills (spec §2.4 & §4.3).
     */
    suspend fun runForCompletedNight(
        now: Instant = Instant.now(),
        force: Boolean = false,
    ): BackfillResult {
        val schedule = prefs.getSchedule()
        val nightDate = NightDateCalculator.latestCompletedNightDate(now, schedule)
        val nightKey = nightDate.toString()

        if (!force && prefs.lastBackfilledNightDate == nightKey) {
            return BackfillResult(
                nightDate = nightDate,
                sessionsRecorded = 0,
                bedtimeUsageSec = 0,
                skippedReason = "Already backfilled $nightKey",
            )
        }

        if (!PermissionChecker.hasUsageStatsPermission(context)) {
            db.trackerLogDao().insert(
                TrackerLogEntity(
                    timestampMs = System.currentTimeMillis(),
                    category = "BACKFILL",
                    message = "Skipped morning backfill for $nightKey: PACKAGE_USAGE_STATS revoked",
                )
            )
            return BackfillResult(
                nightDate = nightDate,
                sessionsRecorded = 0,
                bedtimeUsageSec = 0,
                skippedReason = "Usage Access permission revoked",
            )
        }

        val window = NightDateCalculator.windowForNight(nightDate, schedule)
        val windowStartMs = window.captureStart.toEpochMilli()
        val windowEndMs = minOf(window.bedtimeEnd.toEpochMilli(), now.toEpochMilli())
        if (windowEndMs <= windowStartMs) {
            return BackfillResult(
                nightDate = nightDate,
                sessionsRecorded = 0,
                bedtimeUsageSec = 0,
                skippedReason = "Bedtime window has not started yet",
            )
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return BackfillResult(
                nightDate = nightDate,
                sessionsRecorded = 0,
                bedtimeUsageSec = 0,
                skippedReason = "UsageStatsManager unavailable",
            )

        val rawEvents = queryEventRecords(usm, windowStartMs, windowEndMs)
        val intervals = UsageEventStateMachine.extractIntervals(
            events = rawEvents,
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs,
            minDurationMs = 1_000L,
        )

        val privatePackages = prefs.privatePackages
        val entities = mutableListOf<UsageSessionEntity>()
        val bedtimeSpans = mutableListOf<Pair<Long, Long>>()

        for (interval in intervals) {
            val resolved = appResolver.resolve(interval.packageName, privatePackages) ?: continue
            val segments = NightDateCalculator.splitInterval(
                startedAtMs = interval.startedAtMs,
                endedAtMs = interval.endedAtMs,
                schedule = schedule,
                retainAllSegments = false,
            )
            for (seg in segments) {
                if (seg.durationSec <= 0) continue
                if (seg.duringBedtime) {
                    bedtimeSpans.add(seg.startedAtMs to seg.endedAtMs)
                }
                // Deterministic clientSessionId for idempotent backfill re-runs
                val deterministicId = UUID.nameUUIDFromBytes(
                    "backfill|${seg.nightDate}|${resolved.packageName}|${seg.startedAtMs}|${seg.endedAtMs}".toByteArray()
                ).toString()
                entities.add(
                    UsageSessionEntity(
                        clientSessionId = deterministicId,
                        nightDate = seg.nightDate.toString(),
                        source = "backfill",
                        appPackage = resolved.packageName,
                        appLabel = resolved.label,
                        startedAtMs = seg.startedAtMs,
                        endedAtMs = seg.endedAtMs,
                        durationSec = seg.durationSec,
                        duringBedtime = seg.duringBedtime,
                        synced = false,
                    )
                )
            }
        }

        // Replace prior backfill snapshot for this night cleanly if forced
        if (force) {
            db.usageSessionDao().deleteBackfillForNight(nightKey)
        }
        if (entities.isNotEmpty()) {
            db.usageSessionDao().insertAllIgnore(entities)
        }
        prefs.lastBackfilledNightDate = nightKey

        val mergedBedtimeSec = UsageEventStateMachine.mergedTotalDurationSec(bedtimeSpans)
        db.trackerLogDao().insert(
            TrackerLogEntity(
                timestampMs = System.currentTimeMillis(),
                category = "BACKFILL",
                message = "Completed OS backfill for $nightKey: ${entities.size} intervals, ${mergedBedtimeSec}s during bedtime",
            )
        )
        db.trackerLogDao().trimOldLogs()

        return BackfillResult(
            nightDate = nightDate,
            sessionsRecorded = entities.size,
            bedtimeUsageSec = mergedBedtimeSec,
        )
    }

    companion object {
        fun queryEventRecords(
            usm: UsageStatsManager,
            startMs: Long,
            endMs: Long,
        ): List<UsageEventRecord> {
            val usageEvents = usm.queryEvents(startMs, endMs) ?: return emptyList()
            val records = mutableListOf<UsageEventRecord>()
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val kind = mapEventType(event.eventType) ?: continue
                records.add(
                    UsageEventRecord(
                        packageName = event.packageName ?: "",
                        kind = kind,
                        timestampMs = event.timeStamp,
                    )
                )
            }
            return records
        }

        private fun mapEventType(eventType: Int): UsageEventKind? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                when (eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> return UsageEventKind.ACTIVITY_RESUMED
                    UsageEvents.Event.ACTIVITY_PAUSED -> return UsageEventKind.ACTIVITY_PAUSED
                    UsageEvents.Event.ACTIVITY_STOPPED -> return UsageEventKind.ACTIVITY_PAUSED
                }
            } else {
                @Suppress("DEPRECATION")
                when (eventType) {
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> return UsageEventKind.ACTIVITY_RESUMED
                    UsageEvents.Event.MOVE_TO_BACKGROUND -> return UsageEventKind.ACTIVITY_PAUSED
                }
            }
            return when (eventType) {
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> UsageEventKind.SCREEN_NON_INTERACTIVE
                UsageEvents.Event.KEYGUARD_SHOWN -> UsageEventKind.KEYGUARD_SHOWN
                UsageEvents.Event.DEVICE_SHUTDOWN -> UsageEventKind.DEVICE_SHUTDOWN
                else -> null
            }
        }
    }
}
