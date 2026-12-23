package com.example.wealthtracker.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface InvestmentDao {
    @Query("SELECT * FROM investments ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<InvestmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: InvestmentEntity): Long

    @Delete
    suspend fun delete(entity: InvestmentEntity)

    @Update
    suspend fun update(entity: InvestmentEntity)

    @Query("DELETE FROM investments WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM investments")
    suspend fun deleteAll()

    // One-shot query used for migration from unencrypted to encrypted DB
    @Query("SELECT * FROM investments")
    suspend fun getAllOnce(): List<InvestmentEntity>

    @Query("SELECT * FROM investments WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteId(remoteId: String): InvestmentEntity?

    @Query("SELECT * FROM investments WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<InvestmentEntity>

    @Query("SELECT * FROM investments WHERE source = 'cas' AND folio = :folio AND isin = :isin LIMIT 1")
    suspend fun findCasHolding(folio: String, isin: String): InvestmentEntity?

    // Database integrity checks for update safety (backward compatible)
    @Query("SELECT COUNT(*) FROM investments")
    suspend fun getInvestmentCount(): Int

    // Safe query that works even if createdAt column doesn't exist in older versions
    @Query("SELECT COUNT(*) FROM investments WHERE id > 0")
    suspend fun getValidInvestmentCount(): Int

    // Safe query with fallback for older database versions
    @Query("SELECT COALESCE(MAX(id), 0) FROM investments")
    suspend fun getLatestInvestmentId(): Long
}
