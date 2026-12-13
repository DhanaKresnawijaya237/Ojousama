package com.ojousama.ittgtb.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tracker_logs",
    indices = [Index(value = ["timestamp_ms"])]
)
data class TrackerLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,

    @ColumnInfo(name = "timestamp_ms")
    val timestampMs: Long,

    @ColumnInfo(name = "category")
    val category: String, // SERVICE, SCREEN, APP, WORKER, BACKFILL, PERMISSION

    @ColumnInfo(name = "message")
    val message: String,
)
