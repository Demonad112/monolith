package com.edge.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DeviceEntity::class,
        HrSampleEntity::class,
        RrIntervalEntity::class,
        Spo2SampleEntity::class,
        SkinTempSampleEntity::class,
        RespSampleEntity::class,
        GravitySampleEntity::class,
        BatterySampleEntity::class,
        SleepSessionEntity::class,
        WorkoutEntity::class,
        DailyMetricEntity::class,
        HealthConnectSyncLedgerEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class EdgeDatabase : RoomDatabase() {
    abstract fun telemetryDao(): TelemetryDao

    companion object {
        private const val DB_NAME = "monolith_telemetry.db"

        fun build(context: Context): EdgeDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                EdgeDatabase::class.java,
                DB_NAME,
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }
}
