package com.example.wealthtracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [InvestmentEntity::class],
    version = 3,
    exportSchema = false
)
abstract class WealthTrackerDatabase : RoomDatabase() {
    abstract fun investmentDao(): InvestmentDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE investments ADD COLUMN investmentType TEXT NOT NULL DEFAULT 'Others'")
        db.execSQL("ALTER TABLE investments ADD COLUMN bankName TEXT")
    }
}

/** Adds cloud-sync and statement-import columns. Existing rows get a fresh remoteId. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE investments ADD COLUMN remoteId TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE investments ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE investments ADD COLUMN source TEXT NOT NULL DEFAULT 'manual'")
        db.execSQL("ALTER TABLE investments ADD COLUMN schemeName TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN isin TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN folio TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN units REAL")
        db.execSQL("ALTER TABLE investments ADD COLUMN nav REAL")
        db.execSQL("ALTER TABLE investments ADD COLUMN navDate TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN costValue REAL")
        // UUID-like random id for each existing row
        db.execSQL(
            "UPDATE investments SET remoteId = lower(hex(randomblob(4))) || '-' || lower(hex(randomblob(2))) || '-' || " +
                "lower(hex(randomblob(2))) || '-' || lower(hex(randomblob(2))) || '-' || lower(hex(randomblob(6))) " +
                "WHERE remoteId = ''"
        )
        db.execSQL("UPDATE investments SET updatedAt = createdAt WHERE updatedAt = 0")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_investments_remoteId ON investments(remoteId)")
    }
}
