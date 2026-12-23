package com.example.wealthtracker.data.repository

import com.example.wealthtracker.data.local.InvestmentDao
import com.example.wealthtracker.data.local.InvestmentEntity
import com.example.wealthtracker.data.sync.CloudSync
import com.example.wealthtracker.importer.CasHolding
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class DefaultInvestmentRepository @Inject constructor(
    private val dao: InvestmentDao,
    private val cloud: CloudSync
) : InvestmentRepository {

    /** Writes to Room, then mirrors the row to the signed-in user's cloud backup. */
    private suspend fun save(entity: InvestmentEntity) {
        dao.insert(entity)
        cloud.push(entity)
    }

    override fun observeInvestments(): Flow<List<InvestmentEntity>> = dao.observeAll()

    override suspend fun getInvestmentCount(): Int = dao.getInvestmentCount()

    override suspend fun addInvestment(type: String, amount: Double, investmentType: String, bankName: String?) {
        save(
            InvestmentEntity(
                type = type,
                amount = amount,
                investmentType = investmentType,
                bankName = bankName
            )
        )
    }

    override suspend fun addInvestmentFull(entity: InvestmentEntity) {
        save(entity.copy(updatedAt = System.currentTimeMillis()))
    }

    override suspend fun deleteInvestment(entity: InvestmentEntity) {
        dao.delete(entity)
        cloud.markDeleted(listOf(entity))
    }

    override suspend fun deleteByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        val rows = dao.getByIds(ids)
        dao.deleteByIds(ids)
        cloud.markDeleted(rows)
    }

    override suspend fun deleteAll() {
        val rows = dao.getAllOnce()
        dao.deleteAll()
        cloud.markDeleted(rows)
    }

    override suspend fun updateInvestment(entity: InvestmentEntity) {
        val stamped = entity.copy(updatedAt = System.currentTimeMillis())
        dao.update(stamped)
        cloud.push(stamped)
    }

    /**
     * Adds statement holdings. A holding already imported for the same
     * folio + ISIN is updated in place, so a newer statement refreshes
     * values instead of creating duplicates.
     */
    override suspend fun importCasHoldings(holdings: List<CasHolding>): CasImportSummary {
        var added = 0
        var updated = 0
        val now = System.currentTimeMillis()
        for (h in holdings) {
            val existing = dao.findCasHolding(h.folio, h.isin)
            val row = InvestmentEntity(
                type = h.schemeName,
                // Invested amount, like every other entry; current value comes from units × NAV
                amount = h.costValue?.takeIf { it > 0 } ?: h.marketValue,
                investmentType = "Mutual Fund",
                source = InvestmentEntity.SOURCE_CAS,
                schemeName = h.schemeName,
                isin = h.isin,
                folio = h.folio,
                units = h.units,
                nav = h.nav,
                navDate = h.navDate,
                costValue = h.costValue,
                updatedAt = now
            )
            if (existing == null) {
                save(row)
                added++
            } else {
                val merged = row.copy(id = existing.id, remoteId = existing.remoteId, createdAt = existing.createdAt, mfDate = existing.mfDate)
                dao.update(merged)
                cloud.push(merged)
                updated++
            }
        }
        return CasImportSummary(added = added, updated = updated)
    }

    override suspend fun exportCsv(items: List<InvestmentEntity>): String {
        val header = "id,type,amount,createdAt,investmentType,bankName"
        val rows = items.joinToString("\n") { e ->
            listOf(e.id, e.type, e.amount, e.createdAt, e.investmentType, e.bankName ?: "").joinToString(",")
        }
        return "$header\n$rows"
    }

    override suspend fun exportJson(items: List<InvestmentEntity>): String {
        val body = items.joinToString(",") { e ->
            "{" +
                "\"id\":${e.id},\"type\":\"${e.type}\",\"amount\":${e.amount},\"createdAt\":${e.createdAt},\"investmentType\":\"${e.investmentType}\",\"bankName\":\"${e.bankName ?: ""}\"" +
            "}"
        }
        return "[${body}]"
    }

    override suspend fun importCsv(csv: String) {
        val lines = csv.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) return
        val data = lines.drop(1)
        for (line in data) {
            val cols = line.split(",")
            if (cols.size >= 6) {
                val type = cols[1]
                val amount = cols[2].toDoubleOrNull() ?: continue
                val createdAt = cols[3].toLongOrNull() ?: System.currentTimeMillis()
                val invType = cols[4]
                val bank = cols[5].ifBlank { null }
                save(
                    InvestmentEntity(
                        type = type,
                        amount = amount,
                        createdAt = createdAt,
                        investmentType = invType,
                        bankName = bank
                    )
                )
            }
        }
    }

    override suspend fun importJson(json: String) {
        val items = json.trim().removePrefix("[").removeSuffix("]").split(Regex("},\\s*\\{"))
        for (raw in items) {
            val obj = raw.trim().removePrefix("{").removeSuffix("}")
            if (obj.isBlank()) continue
            val map = obj.split(",").associate {
                val parts = it.split(":", limit = 2)
                val key = parts[0].trim().removePrefix("\"").removeSuffix("\"")
                val value = parts[1].trim().removePrefix("\"").removeSuffix("\"")
                key to value
            }
            val type = map["type"] ?: continue
            val amount = map["amount"]?.toDoubleOrNull() ?: continue
            val createdAt = map["createdAt"]?.toLongOrNull() ?: System.currentTimeMillis()
            val invType = map["investmentType"] ?: "Others"
            val bank = map["bankName"].orEmpty().ifBlank { null }
            save(
                InvestmentEntity(
                    type = type,
                    amount = amount,
                    createdAt = createdAt,
                    investmentType = invType,
                    bankName = bank
                )
            )
        }
    }
}
