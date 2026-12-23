@file:OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)

package com.example.wealthtracker

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.wealthtracker.ui.InvestmentViewModel
import com.example.wealthtracker.ui.importer.ImportState
import com.example.wealthtracker.ui.importer.ImportSteps
import com.example.wealthtracker.ui.motion.LocalAnimatedScope
import com.example.wealthtracker.ui.motion.LocalSharedScope
import com.example.wealthtracker.ui.motion.Motion
import com.example.wealthtracker.ui.screens.DashboardScreen
import com.example.wealthtracker.ui.screens.InvestmentScreen
import com.example.wealthtracker.ui.theme.WealthTrackerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Scripted walk through the real screens with sample data, played in real
 * time so it can be screen-recorded. Dashboard → Investments → Dashboard →
 * Investments → Import (password → reading → preview → done).
 */
@RunWith(AndroidJUnit4::class)
class FlowDemoTest {

    @get:Rule val compose = createComposeRule()

    /** Advance the (paused) UI clock frame by frame at roughly real speed. */
    private fun play(ms: Long) {
        repeat((ms / 16).toInt()) {
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(16)
        }
    }

    @Test
    fun walkthrough() {
        compose.mainClock.autoAdvance = false // Lottie loops forever
        val vm = InvestmentViewModel(SampleData.repo())
        var importState by mutableStateOf<ImportState>(ImportState.Start)
        lateinit var nav: NavHostController

        compose.setContent {
            WealthTrackerTheme(darkTheme = false, dynamicColor = false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    nav = rememberNavController()
                    SharedTransitionLayout {
                        val shared = this
                        NavHost(
                            navController = nav,
                            startDestination = "dashboard",
                            enterTransition = Motion.enter,
                            exitTransition = Motion.exit,
                            popEnterTransition = Motion.popEnter,
                            popExitTransition = Motion.popExit
                        ) {
                            composable("dashboard") {
                                CompositionLocalProvider(LocalSharedScope provides shared, LocalAnimatedScope provides this) {
                                    DashboardScreen(viewModel = vm, onAddClick = {}, onOpenInvestments = { nav.navigate("invest") })
                                }
                            }
                            composable("invest") {
                                CompositionLocalProvider(LocalSharedScope provides shared, LocalAnimatedScope provides this) {
                                    InvestmentScreen(
                                        viewModel = vm,
                                        onOpenDashboard = { nav.popBackStack() },
                                        showBack = true,
                                        onBack = { nav.popBackStack() },
                                        userEmail = "shailender@gmail.com"
                                    )
                                }
                            }
                            composable("import") {
                                Scaffold(topBar = { TopAppBar(title = { Text("Import statement") }) }) { inner ->
                                    ImportSteps(importState, Modifier.padding(inner))
                                }
                            }
                        }
                    }
                }
            }
        }

        play(3000) // dashboard settles in, totals count up
        compose.onNodeWithContentDescription("Investments").performClick()
        play(2600) // total travels into the investments footer, rows settle
        compose.onNodeWithContentDescription("Dashboard").performClick()
        play(2200)
        compose.onNodeWithContentDescription("Investments").performClick()
        play(1600)
        compose.runOnUiThread { nav.navigate("import") }
        play(1800)
        compose.runOnUiThread { importState = ImportState.NeedPassword("CAS_01042025_19122026.pdf") }
        play(1600)
        compose.runOnUiThread { importState = ImportState.Working("Reading statement…") }
        play(1000)
        compose.runOnUiThread { importState = ImportState.Preview(SampleData.holdings) }
        play(2800)
        compose.runOnUiThread { importState = ImportState.Done(4, 0) }
        play(2800)
    }
}
