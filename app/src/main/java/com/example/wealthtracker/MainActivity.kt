@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.example.wealthtracker

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.wealthtracker.auth.AppUser
import com.example.wealthtracker.ui.InvestmentViewModel
import com.example.wealthtracker.ui.auth.AuthViewModel
import com.example.wealthtracker.ui.auth.LoginScreen
import com.example.wealthtracker.ui.importer.ImportStatementScreen
import com.example.wealthtracker.ui.motion.LocalAnimatedScope
import com.example.wealthtracker.ui.motion.LocalSharedScope
import com.example.wealthtracker.ui.motion.Motion
import com.example.wealthtracker.ui.motion.SharedKeys
import com.example.wealthtracker.ui.motion.shared
import com.example.wealthtracker.ui.screens.CalculatorsScreen
import com.example.wealthtracker.ui.screens.DashboardScreen
import com.example.wealthtracker.ui.screens.InvestmentScreen
import com.example.wealthtracker.ui.theme.WealthTrackerTheme
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Phase { Splash, Login, App }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** A CAS PDF shared into the app (Share → TrackKarle), waiting to be imported. */
    private var sharedPdf by mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readSharedPdf(intent)
    }

    @Suppress("DEPRECATION")
    private fun readSharedPdf(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "application/pdf") {
            sharedPdf = intent.getParcelableExtra(Intent.EXTRA_STREAM)
        } else if (intent?.action == Intent.ACTION_VIEW && intent.type == "application/pdf") {
            sharedPdf = intent.data
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 12+ system splash
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readSharedPdf(intent)
        // Initialize Google Mobile Ads SDK
        MobileAds.initialize(this)
        // Enable test ads on this device to avoid policy violations during development
        val requestConfiguration = RequestConfiguration.Builder()
            .setTestDeviceIds(listOf("FBDCD822095FC6704834758AED843A43"))
            .build()
        MobileAds.setRequestConfiguration(requestConfiguration)

        setContent {
            WealthTrackerTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val authVm: AuthViewModel = hiltViewModel()
                    val user by authVm.user.collectAsState()

                    // Skip the animated splash when opened from a share
                    var splashDone by remember { mutableStateOf(sharedPdf != null) }
                    LaunchedEffect(Unit) {
                        delay(1800)
                        splashDone = true
                    }
                    val phase = when {
                        !splashDone -> Phase.Splash
                        user == null -> Phase.Login
                        else -> Phase.App
                    }

                    // One continuous surface: the splash logo glides into the
                    // sign-in screen, and sign-in dissolves into the app.
                    SharedTransitionLayout {
                        CompositionLocalProvider(LocalSharedScope provides this) {
                            AnimatedContent(
                                targetState = phase,
                                transitionSpec = { Motion.phaseEnter() togetherWith Motion.phaseExit() },
                                label = "phase"
                            ) { p ->
                                CompositionLocalProvider(LocalAnimatedScope provides this) {
                                    when (p) {
                                        Phase.Splash -> SplashContent()
                                        Phase.Login -> LoginScreen(authVm)
                                        Phase.App -> user?.let { AppContent(authVm, it) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Goes to a main screen without piling up history: if it's already
     * behind us, slide back to it; otherwise open it once.
     */
    private fun NavHostController.goTo(route: String) {
        if (!popBackStack(route, inclusive = false)) {
            navigate(route) { launchSingleTop = true }
        }
    }

    @Composable
    private fun AppContent(authVm: AuthViewModel, user: AppUser) {
        val authMessage by authVm.message.collectAsState()
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(authMessage) {
            authMessage?.let { snackbar.showSnackbar(it); authVm.consumeMessage() }
        }
        val sharedScope = LocalSharedScope.current

        Box(Modifier.fillMaxSize()) {
            val nav = rememberNavController()
            val vm: InvestmentViewModel = hiltViewModel()
            var startRoute by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                // winner: first non-empty list OR timeout fallback
                launch {
                    vm.investments.collect { list ->
                        if (list.isNotEmpty() && startRoute == null) {
                            startRoute = if (sharedPdf != null) "invest" else "dashboard"
                        }
                    }
                }
                launch {
                    delay(600)
                    if (startRoute == null) startRoute = "invest"
                }
            }
            if (startRoute != null) {
                // Shared PDF arrives (at launch or while open): go to import.
                // Runs after NavHost below is composed, so the graph is set.
                LaunchedEffect(sharedPdf) {
                    if (sharedPdf != null && nav.currentDestination?.route != "import") nav.navigate("import")
                }
                NavHost(
                    navController = nav,
                    startDestination = startRoute!!,
                    enterTransition = Motion.enter,
                    exitTransition = Motion.exit,
                    popEnterTransition = Motion.popEnter,
                    popExitTransition = Motion.popExit
                ) {
                    composable("dashboard") {
                        CompositionLocalProvider(LocalSharedScope provides sharedScope, LocalAnimatedScope provides this) {
                            DashboardScreen(
                                onAddClick = { nav.goTo("invest") },
                                onOpenInvestments = { nav.goTo("invest") },
                                onOpenCalculators = { nav.navigate("calculators?tab=fd") }
                            )
                        }
                    }
                    composable("invest") {
                        CompositionLocalProvider(LocalSharedScope provides sharedScope, LocalAnimatedScope provides this) {
                            val canGoBack = nav.previousBackStackEntry != null
                            InvestmentScreen(
                                onOpenDashboard = { nav.goTo("dashboard") },
                                onOpenCalculators = { nav.navigate("calculators") },
                                onBack = { nav.popBackStack() },
                                showBack = canGoBack,
                                onOpenImport = { nav.navigate("import") },
                                onSignOut = { authVm.signOut(this@MainActivity) },
                                userEmail = user.email
                            )
                        }
                    }
                    composable("import") {
                        ImportStatementScreen(
                            onBack = { nav.popBackStack() },
                            onFinished = {
                                nav.navigate("dashboard") {
                                    popUpTo("import") { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            userEmail = user.email,
                            sharedPdf = sharedPdf,
                            onSharedPdfConsumed = { sharedPdf = null }
                        )
                    }
                    composable(
                        route = "calculators?tab={tab}",
                        arguments = listOf(navArgument("tab") {
                            defaultValue = ""
                            type = NavType.StringType
                        })
                    ) { backStackEntry ->
                        val tab = backStackEntry.arguments?.getString("tab")
                        val canGoBack = nav.previousBackStackEntry != null
                        CalculatorsScreen(
                            onBack = { nav.popBackStack() },
                            initialTab = tab,
                            showBack = canGoBack
                        )
                    }
                }
            } else {
                // lightweight placeholder while computing start
                Box(Modifier.fillMaxSize()) {}
            }
            SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
        }
    }
}

@Composable
private fun SplashContent() {
    val comp by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.money_investment))
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LottieAnimation(
                composition = comp,
                iterations = Int.MAX_VALUE,
                isPlaying = true,
                modifier = Modifier.fillMaxSize(0.35f)
            )
            val inf = rememberInfiniteTransition(label = "splash_text")
            val scale by inf.animateFloat(
                initialValue = 0.97f,
                targetValue = 1.04f,
                animationSpec = infiniteRepeatable(
                    animation = tween(900, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "scale"
            )
            // Same element as the sign-in title: it glides up into place
            Text(
                text = "TrackKarle",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .shared(SharedKeys.BRAND)
                    .graphicsLayer(scaleX = scale, scaleY = scale)
            )
        }
        if (comp != null) {
            Text(
                text = "Secure • Backed up to your Google account",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            )
        }
    }
}
