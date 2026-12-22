package com.example.wealthtracker

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.wealthtracker.data.local.InvestmentEntity
import com.example.wealthtracker.data.repository.CasImportSummary
import com.example.wealthtracker.data.repository.InvestmentRepository
import com.example.wealthtracker.importer.CasHolding
import com.example.wealthtracker.ui.InvestmentViewModel
import com.example.wealthtracker.ui.auth.LoginContent
import com.example.wealthtracker.ui.importer.ImportState
import com.example.wealthtracker.ui.importer.PasswordStep
import com.example.wealthtracker.ui.importer.PreviewStep
import com.example.wealthtracker.ui.importer.StartStep
import com.example.wealthtracker.ui.screens.DashboardScreen
import com.example.wealthtracker.ui.screens.InvestmentScreen
import com.example.wealthtracker.ui.theme.WealthTrackerTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Renders the screens with sample data and saves PNGs to
 * /sdcard/Android/data/<app id>/files/screens for review. Not a pass/fail test.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {

    @get:Rule val compose = createComposeRule()

    private val sampleHoldings = listOf(
        CasHolding("1234567890/12", "Parag Parikh Flexi Cap Fund - Direct Plan Growth", "INF879O01027", 1234.567, 85.43, "19-Dec-2026", 80000.0, 105469.06),
        CasHolding("9988776655", "Quant Small Cap Fund - Growth - Direct Plan", "INF966L01689", 210.0, 250.0, "19-Dec-2026", 48000.0, 52500.0),
        CasHolding("1234567890/12", "HDFC Index Fund - Nifty 50 Plan - Direct Plan", "INF179K01WA6", 150.25, 230.4, "19-Dec-2026", 30000.0, 34617.6),
        CasHolding("4455667788", "Aditya Birla Sun Life Liquid Fund - Growth-Direct Plan", "INF209K01VA3", 12.345, 420.12, "19-Dec-2026", 5000.0, 5186.42)
    )

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false // Lottie loops forever; don't wait for idle
        compose.setContent {
            WealthTrackerTheme(darkTheme = false, dynamicColor = false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "screens")
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ImportFrame(content: @Composable () -> Unit) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text("Import statement") },
                navigationIcon = { IconButton(onClick = {}) { Icon(Icons.Default.ArrowBack, null) } }
            )
        }) { inner -> Column(Modifier.padding(inner).padding(horizontal = 20.dp).fillMaxSize()) { content() } }
    }

    @Test fun s01_login() = shot("01_login") {
        LoginContent(isConfigured = true, busy = false, error = null, onSignIn = {})
    }

    @Test fun s02_import_start() = shot("02_import_start") {
        ImportFrame { StartStep({}, {}, {}, {}) }
    }

    @Test fun s03_import_password() = shot("03_import_password") {
        ImportFrame { PasswordStep(ImportState.NeedPassword("CAS_01042025_19122026.pdf"), {}, {}) }
    }

    @Test fun s04_import_preview() = shot("04_import_preview") {
        ImportFrame { PreviewStep(sampleHoldings, {}, {}) }
    }

    @Test fun s05_investments_after_import() {
        val vm = InvestmentViewModel(SampleRepo(sampleEntities()))
        shot("05_investments") { InvestmentScreen(viewModel = vm, showBack = false, userEmail = "shailender@gmail.com") }
    }

    @Test fun s06_dashboard_after_import() {
        val vm = InvestmentViewModel(SampleRepo(sampleEntities()))
        shot("06_dashboard") { DashboardScreen(viewModel = vm, onAddClick = {}, onOpenInvestments = {}) }
    }

    private fun sampleEntities(): List<InvestmentEntity> = sampleHoldings.map {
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
