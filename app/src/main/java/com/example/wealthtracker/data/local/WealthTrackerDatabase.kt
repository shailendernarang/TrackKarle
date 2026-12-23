package com.example.wealthtracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [InvestmentEntity::class, DebtEntity::class],
    version = 6,
    exportSchema = true
)
abstract class WealthTrackerDatabase : RoomDatabase() {
    abstract fun investmentDao(): InvestmentDao
    abstract fun debtDao(): DebtDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE investments ADD COLUMN investmentType TEXT NOT NULL DEFAULT 'Others'")
        db.execSQL("ALTER TABLE investments ADD COLUMN bankName TEXT")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE investments ADD COLUMN fdStartDate TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN fdMaturityDate TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN fdRate REAL")
        db.execSQL("ALTER TABLE investments ADD COLUMN fdTenure TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN mfDate TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN ppfFy TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN ppfDate TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN npsTier TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN npsDate TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN goldType TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN goldDate TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN hiPolicyName TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN hiRenewalDate TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN stockName TEXT")
        db.execSQL("ALTER TABLE investments ADD COLUMN stockDate TEXT")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS debts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, debtType TEXT NOT NULL, principalAmount REAL NOT NULL, outstandingBalance REAL NOT NULL, interestRate REAL NOT NULL, emiAmount REAL NOT NULL, startDate TEXT NOT NULL DEFAULT '', tenureMonths INTEGER NOT NULL DEFAULT 0, createdAt INTEGER NOT NULL)")
    }
}

// Normalise investments that were incorrectly saved with investmentType = 'Stocks'.
// The canonical DB discriminator for stock/equity investments is 'Equity'.
// The display label "Stocks" lives only in the UI layer.
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE investments SET investmentType = 'Equity' WHERE investmentType = 'Stocks'")
    }
}

// Cloud backup + statement import columns. Each existing row gets its own
// random id so it maps to one Firestore document.
val MIGRATION_5_6 = object : Migration(5, 6) {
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
        db.execSQL(
            "UPDATE investments SET remoteId = lower(hex(randomblob(4))) || '-' || lower(hex(randomblob(2))) || '-' || " +
                "lower(hex(randomblob(2))) || '-' || lower(hex(randomblob(2))) || '-' || lower(hex(randomblob(6))) " +
                "WHERE remoteId = ''"
        )
        db.execSQL("UPDATE investments SET updatedAt = createdAt WHERE updatedAt = 0")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_investments_remoteId ON investments(remoteId)")
    }
}
