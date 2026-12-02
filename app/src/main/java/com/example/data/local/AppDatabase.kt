package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MonitorSnapshotEntity::class, CustomCounterEntity::class],
    version = 3,
    exportSchema = false,
)
@TypeConverters(DirectionConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun monitorSnapshotDao(): MonitorSnapshotDao
    abstract fun customCounterDao(): CustomCounterDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE monitor_snapshots ADD COLUMN monitorPreset TEXT NOT NULL DEFAULT 'VODAFONE_RED'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE monitor_snapshots ADD COLUMN counterKey TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "UPDATE monitor_snapshots SET counterKey = monitorPreset WHERE counterKey = ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_counters (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        counterKey TEXT NOT NULL,
                        name TEXT NOT NULL,
                        url TEXT NOT NULL,
                        cssSelector TEXT NOT NULL,
                        includeInParallel INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "red_counter_monitor.db",
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
