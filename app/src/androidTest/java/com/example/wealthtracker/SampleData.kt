package com.example.wealthtracker

import com.example.wealthtracker.data.local.InvestmentEntity
import com.example.wealthtracker.data.repository.CasImportSummary
import com.example.wealthtracker.data.repository.InvestmentRepository
import com.example.wealthtracker.importer.CasHolding
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Made-up portfolio used by the screenshot and walkthrough tests. */
object SampleData {
    val holdings = listOf(
        CasHolding("1234567890/12", "Parag Parikh Flexi Cap Fund - Direct Plan Growth", "INF879O01027", 1234.567, 85.43, "19-Dec-2026", 80000.0, 105469.06),
        CasHolding("9988776655", "Quant Small Cap Fund - Growth - Direct Plan", "INF966L01689", 210.0, 250.0, "19-Dec-2026", 48000.0, 52500.0),
        CasHolding("1234567890/12", "HDFC Index Fund - Nifty 50 Plan - Direct Plan", "INF179K01WA6", 150.25, 230.4, "19-Dec-2026", 30000.0, 34617.6),
        CasHolding("4455667788", "Aditya Birla Sun Life Liquid Fund - Growth-Direct Plan", "INF209K01VA3", 12.345, 420.12, "19-Dec-2026", 5000.0, 5186.42)
    )

    fun entities(): List<InvestmentEntity> = holdings.map {
        InvestmentEntity(
            type = it.schemeName, amount = it.marketValue, investmentType = "Mutual Fund",
            source = InvestmentEntity.SOURCE_CAS, schemeName = it.schemeName, isin = it.isin,
            folio = it.folio, units = it.units, nav = it.nav, navDate = it.navDate, costValue = it.costValue
        )
    } + listOf(
        InvestmentEntity(type = "FD", amount = 200000.0, investmentType = "FD", bankName = "HDFC Bank"),
        InvestmentEntity(type = "PPF", amount = 150000.0, investmentType = "PPF"),
        InvestmentEntity(type = "Gold", amount = 60000.0, investmentType = "Gold")
    )

    fun repo(): InvestmentRepository = SampleRepo(entities())

    private class SampleRepo(items: List<InvestmentEntity>) : InvestmentRepository {
        private val flow = MutableStateFlow(items.mapIndexed { i, e -> e.copy(id = i + 1L) })
        override fun observeInvestments(): Flow<List<InvestmentEntity>> = flow
        override suspend fun addInvestment(type: String, amount: Double, investmentType: String, bankName: String?) {}
        override suspend fun deleteInvestment(entity: InvestmentEntity) {}
        override suspend fun deleteByIds(ids: List<Long>) {}
        override suspend fun deleteAll() {}
        override suspend fun updateInvestment(entity: InvestmentEntity) {}
        override suspend fun exportCsv(items: List<InvestmentEntity>) = ""
        override suspend fun exportJson(items: List<InvestmentEntity>) = "[]"
        override suspend fun importCsv(csv: String) {}
        override suspend fun importJson(json: String) {}
        override suspend fun importCasHoldings(holdings: List<CasHolding>) = CasImportSummary(0, 0)
    }
}
