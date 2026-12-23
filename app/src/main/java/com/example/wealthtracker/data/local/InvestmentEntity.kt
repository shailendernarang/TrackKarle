package com.example.wealthtracker.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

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
    // FD
    val fdStartDate: String? = null,
    val fdMaturityDate: String? = null,
    val fdRate: Double? = null,
    val fdTenure: String? = null,
    // Mutual Fund
    val mfDate: String? = null,
    // PPF
    val ppfFy: String? = null,
    val ppfDate: String? = null,
    // NPS
    val npsTier: String? = null,
    val npsDate: String? = null,
    // Gold
    val goldType: String? = null,
    val goldDate: String? = null,
    // Health Insurance
    val hiPolicyName: String? = null,
    val hiRenewalDate: String? = null,
    // Stocks
    val stockName: String? = null,
    val stockDate: String? = null,
    // v6: cloud backup. remoteId is the Firestore document id
    // (users/{uid}/investments/{remoteId}), stable across devices.
    val remoteId: String = UUID.randomUUID().toString(),
    val updatedAt: Long = System.currentTimeMillis(),
    // v6: rows imported from a CAMS/KFintech Consolidated Account Statement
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
