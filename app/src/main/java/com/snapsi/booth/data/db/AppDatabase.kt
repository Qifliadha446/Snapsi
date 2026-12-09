package com.snapsi.booth.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        EventEntity::class, LayoutEntity::class, AssetEntity::class, EventAssetEntity::class,
        SessionEntity::class, MediaEntity::class, ShareRecordEntity::class, PaymentRecordEntity::class,
        RecordEventEntity::class, PrintUsageEntity::class, VoucherEntity::class, ShareTokenEntity::class,
        SurveyAnswerEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun events(): EventDao
    abstract fun layouts(): LayoutDao
    abstract fun assets(): AssetDao
    abstract fun sessions(): SessionDao
    abstract fun media(): MediaDao
    abstract fun shares(): ShareDao
    abstract fun payments(): PaymentDao
    abstract fun recordEvents(): RecordEventDao
    abstract fun printUsage(): PrintUsageDao
    abstract fun vouchers(): VoucherDao
    abstract fun shareTokens(): ShareTokenDao
    abstract fun survey(): SurveyDao

    companion object {
        const val NAME = "snapsi.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()

        /** Round A: retake count per session (Round A retake limit) and the survey answer table (F12). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `session` ADD COLUMN `retakeCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `survey_answer` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eventId` TEXT NOT NULL, " +
                        "`sessionId` TEXT NOT NULL, `mediaFileName` TEXT, `question` TEXT NOT NULL, `answer` TEXT NOT NULL, `at` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_survey_answer_eventId` ON `survey_answer` (`eventId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_survey_answer_sessionId` ON `survey_answer` (`sessionId`)")
            }
        }

        /** Round C/D: price package per session and payment, paper length per print. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `session` ADD COLUMN `packageId` TEXT")
                db.execSQL("ALTER TABLE `session` ADD COLUMN `packageName` TEXT")
                db.execSQL("ALTER TABLE `session` ADD COLUMN `packagePrice` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `session` ADD COLUMN `packagePrints` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `payment_record` ADD COLUMN `packageName` TEXT")
                db.execSQL("ALTER TABLE `payment_record` ADD COLUMN `packagePrints` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `print_usage` ADD COLUMN `paperMm` INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
