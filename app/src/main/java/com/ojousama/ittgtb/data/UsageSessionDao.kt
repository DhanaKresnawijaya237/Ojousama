package com.ojousama.ittgtb.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageSessionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(session: UsageSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(sessions: List<UsageSessionEntity>): List<Long>

    @Query("SELECT * FROM usage_sessions ORDER BY started_at_ms DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int = 50): Flow<List<UsageSessionEntity>>

    @Query("SELECT COUNT(*) FROM usage_sessions WHERE synced = 0")
    fun observeUnsyncedCount(): Flow<Int>

    @Query("SELECT * FROM usage_sessions WHERE night_date = :nightDate AND during_bedtime = 1")
    suspend fun getBedtimeSessionsForNight(nightDate: String): List<UsageSessionEntity>

    @Query("SELECT * FROM usage_sessions WHERE synced = 0 ORDER BY started_at_ms ASC LIMIT :limit")
    suspend fun getUnsyncedBatch(limit: Int = 100): List<UsageSessionEntity>

    @Query("UPDATE usage_sessions SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<Long>)

    @Query("DELETE FROM usage_sessions WHERE night_date = :nightDate AND source = 'backfill'")
    suspend fun deleteBackfillForNight(nightDate: String)

    @Query("DELETE FROM usage_sessions WHERE night_date >= :fromDate AND night_date <= :toDate")
    suspend fun deleteDateRange(fromDate: String, toDate: String)

    @Query("DELETE FROM usage_sessions")
    suspend fun clearAll()
}
