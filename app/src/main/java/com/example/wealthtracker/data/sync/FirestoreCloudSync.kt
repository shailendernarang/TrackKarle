package com.example.wealthtracker.data.sync

import android.util.Log
import com.example.wealthtracker.auth.FirebaseProvider
import com.example.wealthtracker.data.local.InvestmentDao
import com.example.wealthtracker.data.local.InvestmentEntity
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firestore layout: users/{uid}/investments/{remoteId}
 * A deleted row keeps its document with deleted = true (a tombstone), so a
 * second device that still has the row removes it instead of re-uploading it.
 */
@Singleton
class FirestoreCloudSync @Inject constructor(
    private val dao: InvestmentDao,
    private val firebase: FirebaseProvider
) : CloudSync {

    private fun collection(): CollectionReference? {
        val uid = firebase.auth?.currentUser?.uid ?: return null
        val db = firebase.firestore ?: return null
        return db.collection("users").document(uid).collection("investments")
    }

    override fun push(entity: InvestmentEntity) {
        val col = collection() ?: return
        col.document(entity.remoteId)
            .set(entity.toMap(), SetOptions.merge())
            .addOnFailureListener { Log.w(TAG, "push failed for ${entity.remoteId}", it) }
    }

    override fun markDeleted(entities: List<InvestmentEntity>) {
        val col = collection() ?: return
        val firestore = col.firestore
        if (entities.isEmpty()) return
        val now = System.currentTimeMillis()
        // Firestore batches are capped at 500 writes
        entities.chunked(450).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { e ->
                batch.set(
                    col.document(e.remoteId),
                    mapOf("deleted" to true, "updatedAt" to now),
                    SetOptions.merge()
                )
            }
            batch.commit().addOnFailureListener { Log.w(TAG, "markDeleted failed", it) }
        }
    }

    override suspend fun syncAfterSignIn(): SyncResult {
        val col = collection() ?: return SyncResult(0, 0, 0)
        val firestore = col.firestore

        // 1) Read the cloud copy
        val remoteDocs = col.get().await().documents
        val remoteById = remoteDocs.associateBy { it.id }

        var downloaded = 0
        var removed = 0
        // 2) Apply cloud changes to Room
        for (doc in remoteDocs) {
            val local = dao.getByRemoteId(doc.id)
            val remoteUpdated = doc.getLong("updatedAt") ?: 0L
            if (doc.getBoolean("deleted") == true) {
                if (local != null) { dao.delete(local); removed++ }
                continue
            }
            val incoming = doc.toEntity() ?: continue
            if (local == null) {
                dao.insert(incoming)
                downloaded++
            } else if (remoteUpdated > local.updatedAt) {
                dao.update(incoming.copy(id = local.id))
                downloaded++
            }
        }

        // 3) Upload local rows the cloud lacks or has older
        var uploaded = 0
        val toUpload = dao.getAllOnce().filter { local ->
            val remote = remoteById[local.remoteId]
            remote == null || (remote.getBoolean("deleted") != true &&
                (remote.getLong("updatedAt") ?: 0L) < local.updatedAt)
        }
        toUpload.chunked(450).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { batch.set(col.document(it.remoteId), it.toMap(), SetOptions.merge()) }
            batch.commit().await()
            uploaded += chunk.size
        }
        return SyncResult(uploaded = uploaded, downloaded = downloaded, removed = removed)
    }

    override suspend fun deleteAllCloudData() {
        val col = collection() ?: return
        val firestore = col.firestore
        val docs = col.get().await().documents
        docs.chunked(450).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    private fun InvestmentEntity.toMap(): Map<String, Any?> = mapOf(
        "type" to type,
        "amount" to amount,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
        "investmentType" to investmentType,
        "bankName" to bankName,
        "source" to source,
        "schemeName" to schemeName,
        "isin" to isin,
        "folio" to folio,
        "units" to units,
        "nav" to nav,
        "navDate" to navDate,
        "costValue" to costValue,
        "deleted" to false
    )

    private fun DocumentSnapshot.toEntity(): InvestmentEntity? {
        val type = getString("type") ?: return null
        val amount = getDouble("amount") ?: return null
        return InvestmentEntity(
            type = type,
            amount = amount,
            createdAt = getLong("createdAt") ?: System.currentTimeMillis(),
            investmentType = getString("investmentType") ?: "Others",
            bankName = getString("bankName"),
            remoteId = id,
            updatedAt = getLong("updatedAt") ?: 0L,
            source = getString("source") ?: InvestmentEntity.SOURCE_MANUAL,
            schemeName = getString("schemeName"),
            isin = getString("isin"),
            folio = getString("folio"),
            units = getDouble("units"),
            nav = getDouble("nav"),
            navDate = getString("navDate"),
            costValue = getDouble("costValue")
        )
    }

    private companion object { const val TAG = "FirestoreCloudSync" }
}
