package com.ojousama.ittgtb.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "usage_sessions",
    indices = [
        Index(value = ["client_session_id"], unique = true),
        Index(value = ["night_date", "started_at_ms"]),
        Index(value = ["synced"]),
    ]
)
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,

    @ColumnInfo(name = "client_session_id")
    val clientSessionId: String,

    @ColumnInfo(name = "night_date")
    val nightDate: String, // ISO YYYY-MM-DD

    @ColumnInfo(name = "source")
    val source: String, // "live" or "backfill"

    @ColumnInfo(name = "app_package")
    val appPackage: String,

    @ColumnInfo(name = "app_label")
    val appLabel: String,

    @ColumnInfo(name = "started_at_ms")
    val startedAtMs: Long,

    @ColumnInfo(name = "ended_at_ms")
    val endedAtMs: Long,

    @ColumnInfo(name = "duration_sec")
    val durationSec: Int,

    @ColumnInfo(name = "during_bedtime")
    val duringBedtime: Boolean,

    @ColumnInfo(name = "synced")
    val synced: Boolean = false,
)
