package com.ojousama.ittgtb.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UsageSessionEntity::class,
        TrackerLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class TrackingDatabase : RoomDatabase() {
    abstract fun usageSessionDao(): UsageSessionDao
    abstract fun trackerLogDao(): TrackerLogDao

    companion object {
        @Volatile
        private var INSTANCE: TrackingDatabase? = null

        fun getInstance(context: Context): TrackingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrackingDatabase::class.java,
                    "ojousama_tracking.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
