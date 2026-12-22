package com.example.wealthtracker.ui

import com.example.wealthtracker.data.local.InvestmentEntity
import com.example.wealthtracker.data.repository.InvestmentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeRepo : InvestmentRepository {
    private val backing = mutableListOf<InvestmentEntity>()
    private val flow = MutableStateFlow<List<InvestmentEntity>>(emptyList())

    override fun observeInvestments(): Flow<List<InvestmentEntity>> = flow

    override suspend fun addInvestment(type: String, amount: Double, investmentType: String, bankName: String?) {
        val e = InvestmentEntity(type = type, amount = amount, investmentType = investmentType, bankName = bankName)
        backing.add(e)
        flow.value = backing.toList()
    }

    override suspend fun deleteInvestment(entity: InvestmentEntity) {
        backing.removeIf { it.id == entity.id }
        flow.value = backing.toList()
    }

    override suspend fun deleteByIds(ids: List<Long>) {
        backing.removeIf { it.id in ids }
        flow.value = backing.toList()
    }

    override suspend fun deleteAll() {
        backing.clear()
        flow.value = emptyList()
    }

    override suspend fun updateInvestment(entity: InvestmentEntity) {
        val idx = backing.indexOfFirst { it.id == entity.id }
        if (idx >= 0) backing[idx] = entity
        flow.value = backing.toList()
    }

    override suspend fun exportCsv(items: List<InvestmentEntity>): String = ""
    override suspend fun exportJson(items: List<InvestmentEntity>): String = "[]"
    override suspend fun importCsv(csv: String) {}
    override suspend fun importJson(json: String) {}
    override suspend fun importCasHoldings(holdings: List<com.example.wealthtracker.importer.CasHolding>) =
        com.example.wealthtracker.data.repository.CasImportSummary(0, 0)
}

@OptIn(ExperimentalCoroutinesApi::class)
class InvestmentViewModelTest {

    // viewModelScope runs on Dispatchers.Main, which plain JVM tests don't have
    @Before fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    /** The StateFlows use SharingStarted.Lazily, so they only update while collected. */
    private fun TestScope.observe(vm: InvestmentViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.investments.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.filteredInvestments.collect {} }
    }

    @Test
    fun filtering_respects_type_and_sorting() = runTest {
        val repo = FakeRepo()
        val vm = InvestmentViewModel(repo)
        observe(vm)
        repo.addInvestment("Fixed Deposit", 1000.0, "FD", "HDFC")
        repo.addInvestment("Gold", 500.0, "Gold", null)
        repo.addInvestment("Mutual Fund", 700.0, "Mutual Fund", null)
        advanceUntilIdle()

        // No filter -> size 3
        assertEquals(3, vm.filteredInvestments.value.size)

        // Filter to FD -> only FD
        vm.setTypeFilter("FD")
        advanceUntilIdle()
        val onlyFd = vm.filteredInvestments.value
        assertEquals(1, onlyFd.size)
        assertEquals("FD", onlyFd.first().investmentType)

        // Filter All -> back to 3
        vm.setTypeFilter(null)
        advanceUntilIdle()
        assertEquals(3, vm.filteredInvestments.value.size)
    }

    @Test
    fun add_validation_gates() = runTest {
        val repo = FakeRepo()
        val vm = InvestmentViewModel(repo)
        observe(vm)

        // Invalid amount
        vm.addInvestment("0", "Gold", null)
        // FD without bank
        vm.addInvestment("1000", "FD", null)
        // Others without name
        vm.addInvestment("1000", "Others", null, displayName = "")
        advanceUntilIdle()
        assertTrue(vm.investments.value.isEmpty())

        // Valid FD
        vm.addInvestment("1500", "FD", "SBI")
        advanceUntilIdle()
        assertEquals(1, vm.investments.value.size)

        // Valid Others with name
        vm.addInvestment("2000", "Others", null, displayName = "US Stocks")
        advanceUntilIdle()
        assertEquals(2, vm.investments.value.size)
    }
}
