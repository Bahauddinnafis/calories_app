package com.nafis.calories.data.local

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Same schema history as the original Android app, so existing installs keep their data. */
internal object DatabaseMigrations {

    private const val TABLE = "scan_history_v2"

    private val MIGRATION_4_5 = migration(4, 5,
        "ALTER TABLE $TABLE ADD COLUMN consumedWeightG REAL",
        "ALTER TABLE $TABLE ADD COLUMN mealType TEXT"
    )

    private val MIGRATION_5_6 = migration(5, 6,
        "ALTER TABLE $TABLE ADD COLUMN isUserCorrected INTEGER NOT NULL DEFAULT 0"
    )

    private val MIGRATION_6_7 = migration(6, 7)

    private val MIGRATION_7_8 = migration(7, 8)

    private val MIGRATION_8_9 = migration(8, 9,
        "ALTER TABLE $TABLE ADD COLUMN aiNoticeText TEXT",
        "ALTER TABLE $TABLE ADD COLUMN addOnsJson TEXT NOT NULL DEFAULT '[]'",
        "ALTER TABLE $TABLE ADD COLUMN logSource TEXT",
        "ALTER TABLE $TABLE ADD COLUMN referenceId TEXT",
        "ALTER TABLE $TABLE ADD COLUMN remoteId TEXT",
        "ALTER TABLE $TABLE ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'pending'",
        "ALTER TABLE $TABLE ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0"
    )

    private val MIGRATION_9_10 = migration(9, 10,
        "ALTER TABLE $TABLE ADD COLUMN nutritionNote TEXT"
    )

    private val MIGRATION_10_11 = migration(10, 11)

    private val MIGRATION_11_12 = migration(11, 12,
        "ALTER TABLE $TABLE ADD COLUMN analysisState TEXT NOT NULL DEFAULT 'server'",
        "ALTER TABLE $TABLE ADD COLUMN analysisAttempts INTEGER NOT NULL DEFAULT 0",
        "UPDATE $TABLE SET analysisState = 'offline_pending' WHERE scanId LIKE 'offline-%'",
        "CREATE TABLE IF NOT EXISTS `pending_scans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`imagePath` TEXT NOT NULL, `capturedAt` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
            "`attempts` INTEGER NOT NULL, `resultJson` TEXT)"
    )

    private val MIGRATION_12_13 = migration(12, 13,
        "ALTER TABLE $TABLE ADD COLUMN hydrationMl REAL"
    )

    private val MIGRATION_13_14 = migration(13, 14,
        "CREATE TABLE IF NOT EXISTS `workout_sessions` (`clientId` TEXT NOT NULL, `workoutType` TEXT NOT NULL, " +
            "`workoutName` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER NOT NULL, " +
            "`timezone` TEXT NOT NULL, `activeDurationS` INTEGER NOT NULL, `pausedDurationS` INTEGER NOT NULL, " +
            "`steps` INTEGER, `distanceM` REAL, `gpsCoveredS` INTEGER, `peakSpeedKmh` REAL, " +
            "`stepsSource` TEXT NOT NULL, `distanceSource` TEXT NOT NULL, `weightKg` REAL NOT NULL, " +
            "`metUsed` REAL NOT NULL, `activeKcal` REAL NOT NULL, `calcVersion` TEXT NOT NULL, " +
            "`catalogVersion` TEXT NOT NULL, `syncStatus` TEXT NOT NULL, `remoteId` TEXT, `deletedAt` INTEGER, " +
            "PRIMARY KEY(`clientId`))",
        "CREATE INDEX IF NOT EXISTS `index_workout_sessions_startedAt` ON `workout_sessions` (`startedAt`)"
    )

    private val MIGRATION_14_15 = migration(14, 15,
        "ALTER TABLE `workout_sessions` ADD COLUMN `pauseEventsJson` TEXT NOT NULL DEFAULT '[]'"
    )

    private val MIGRATION_15_16 = migration(15, 16,
        "ALTER TABLE `scan_history_v2` ADD COLUMN `totalFreeSugarsG` REAL",
        "ALTER TABLE `scan_history_v2` ADD COLUMN `freeSugarsSource` TEXT"
    )

    val all: Array<Migration> = arrayOf(
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11,
        MIGRATION_11_12,
        MIGRATION_12_13,
        MIGRATION_13_14,
        MIGRATION_14_15,
        MIGRATION_15_16
    )

    private fun migration(from: Int, to: Int, vararg statements: String): Migration =
        object : Migration(from, to) {
            override fun migrate(connection: SQLiteConnection) {
                statements.forEach(connection::execSQL)
            }
        }
}