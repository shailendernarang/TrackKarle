package com.example.wealthtracker.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * One holding or manual entry.
 *
 * [remoteId] is the stable id used for the Firestore document
 * (users/{uid}/investments/{remoteId}), so the same row maps to the same
 * cloud document on every device.
 *
 * The statement fields (schemeName … costValue) are filled only for rows
 * imported from a CAMS/KFintech Consolidated Account Statement.
 */
@Entity(
    tableName = "investments",
    indices = [Index(value = ["remoteId"], unique = true)]
)
data class InvestmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val investmentType: String = "Others",
    val bankName: String? = null,
    // v3: cloud sync
    val remoteId: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    // v3: statement import
    val source: String = SOURCE_MANUAL,
    val schemeName: String? = null,
    val isin: String? = null,
    val folio: String? = null,
    val units: Double? = null,
    val nav: Double? = null,
    val navDate: String? = null,
    val costValue: Double? = null
) {
    companion object {
        const val SOURCE_MANUAL = "manual"
        const val SOURCE_CAS = "cas"
    }
}
