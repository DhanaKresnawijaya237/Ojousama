package com.ojousama.ittgtb.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackerLogDao {

    @Insert
    suspend fun insert(log: TrackerLogEntity)

    @Query("SELECT * FROM tracker_logs ORDER BY timestamp_ms DESC, id DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int = 120): Flow<List<TrackerLogEntity>>

    @Query("SELECT * FROM tracker_logs ORDER BY timestamp_ms DESC, id DESC LIMIT :limit")
    suspend fun getRecentLogs(limit: Int = 200): List<TrackerLogEntity>

    @Query("DELETE FROM tracker_logs WHERE id NOT IN (SELECT id FROM tracker_logs ORDER BY timestamp_ms DESC, id DESC LIMIT :keepCount)")
    suspend fun trimOldLogs(keepCount: Int = 500)

    @Query("DELETE FROM tracker_logs")
    suspend fun clearAll()
}
