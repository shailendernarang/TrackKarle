package com.example.wealthtracker.data.sync

import com.example.wealthtracker.data.local.InvestmentEntity

/**
 * Mirrors local Room data to the signed-in user's cloud copy.
 * Room stays the source the UI reads from; the cloud is the backup that
 * follows the user to a new phone.
 */
interface CloudSync {
    /** Fire-and-forget write of one row. Queued by Firestore while offline. */
    fun push(entity: InvestmentEntity)

    /** Marks rows as deleted in the cloud so other devices drop them too. */
    fun markDeleted(entities: List<InvestmentEntity>)

    /**
     * Run once after sign-in: pull the cloud copy into Room, then upload every
     * local row the cloud doesn't have yet (or has an older version of).
     * Returns how many rows were uploaded and downloaded.
     */
    suspend fun syncAfterSignIn(): SyncResult

    /** Permanently deletes every cloud document of the signed-in user. */
    suspend fun deleteAllCloudData()
}

data class SyncResult(val uploaded: Int, val downloaded: Int, val removed: Int)

/** Used in tests and before Firebase is configured. */
object NoOpCloudSync : CloudSync {
    override fun push(entity: InvestmentEntity) = Unit
    override fun markDeleted(entities: List<InvestmentEntity>) = Unit
    override suspend fun syncAfterSignIn() = SyncResult(0, 0, 0)
    override suspend fun deleteAllCloudData() = Unit
}
