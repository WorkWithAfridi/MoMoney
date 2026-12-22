package com.workwithafridi.momoney.core.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.workwithafridi.momoney.core.designsystem.component.MoSnackbarHost
import com.workwithafridi.momoney.core.designsystem.theme.MoTheme
import com.workwithafridi.momoney.core.designsystem.theme.Motion
import com.workwithafridi.momoney.core.ui.LocalSnackbarHostState
import com.workwithafridi.momoney.feature.activity.ActivityScreen
import com.workwithafridi.momoney.feature.activity.TradeDetailScreen
import com.workwithafridi.momoney.feature.auth.SignInScreen
import com.workwithafridi.momoney.feature.market.ExpandedChartScreen
import com.workwithafridi.momoney.feature.market.MarketScreen
import com.workwithafridi.momoney.feature.onboarding.OnboardingScreen
import com.workwithafridi.momoney.feature.portfolio.AssetDetailScreen
import com.workwithafridi.momoney.feature.portfolio.PortfolioScreen
import com.workwithafridi.momoney.feature.profile.AboutScreen
import com.workwithafridi.momoney.feature.profile.DiagnosticsScreen
import com.workwithafridi.momoney.feature.profile.ProfileScreen
import com.workwithafridi.momoney.feature.profile.SettingsScreen
import com.workwithafridi.momoney.feature.splash.SplashDestination
import com.workwithafridi.momoney.feature.splash.SplashScreen

@Composable
fun MoMoneyApp() {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { destination.isRoute(it.route) }

    CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
        Scaffold(
            containerColor = MoTheme.colors.background,
            contentWindowInsets = WindowInsets(0),
            snackbarHost = { MoSnackbarHost(snackbarHostState) },
            bottomBar = {
                AnimatedVisibility(
                    visible = showBottomBar,
                    enter = slideInVertically(tween(Motion.MEDIUM)) { it } + fadeIn(),
                    exit = slideOutVertically(tween(Motion.SHORT)) { it } + fadeOut(),
                ) {
                    MoBottomBar(destination) { navController.navigateToTab(it.route) }
                }
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = SplashRoute,
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding),
                enterTransition = { fadeIn(tween(Motion.MEDIUM)) },
                exitTransition = { fadeOut(tween(Motion.SHORT)) },
            ) {
                composable<SplashRoute> {
                    SplashScreen(onFinished = { target ->
                        val route: Any = when (target) {
                            SplashDestination.Onboarding -> OnboardingRoute
                            SplashDestination.SignIn -> SignInRoute
                            SplashDestination.Main -> MainGraph
                        }
                        navController.navigate(route) { popUpTo<SplashRoute> { inclusive = true } }
                    })
                }
                composable<OnboardingRoute> {
                    OnboardingScreen(onFinished = {
                        navController.navigate(SignInRoute) { popUpTo<OnboardingRoute> { inclusive = true } }
                    })
                }
                composable<SignInRoute> {
                    SignInScreen(onSignedIn = {
                        navController.navigate(MainGraph) { popUpTo<SignInRoute> { inclusive = true } }
                    })
                }
                navigation<MainGraph>(startDestination = MarketRoute) {
                    composable<MarketRoute>(enterTransition = tabEnter, exitTransition = tabExit) {
                        MarketScreen(
                            onExpandChart = { navController.navigate(ExpandedChartRoute(it.label)) },
                            onOpenDiagnostics = { navController.navigate(DiagnosticsRoute) },
                            onViewReceipt = { navController.navigate(TradeDetailRoute(it)) },
                            onOpenPortfolio = { navController.navigateToTab(PortfolioRoute) },
                        )
                    }
                    composable<PortfolioRoute>(enterTransition = tabEnter, exitTransition = tabExit) {
                        PortfolioScreen(
                            onOpenAsset = { navController.navigate(AssetDetailRoute) },
                            onOpenTrade = { navController.navigate(TradeDetailRoute(it)) },
                            onGoToMarket = { navController.navigateToTab(MarketRoute) },
                            onOpenDiagnostics = { navController.navigate(DiagnosticsRoute) },
                        )
                    }
                    composable<ActivityRoute>(enterTransition = tabEnter, exitTransition = tabExit) {
                        ActivityScreen(
                            onOpenTrade = { navController.navigate(TradeDetailRoute(it)) },
                            onGoToMarket = { navController.navigateToTab(MarketRoute) },
                        )
                    }
                    composable<ProfileRoute>(enterTransition = tabEnter, exitTransition = tabExit) {
                        ProfileScreen(
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenDiagnostics = { navController.navigate(DiagnosticsRoute) },
                            onOpenAbout = { navController.navigate(AboutRoute) },
                            onSignedOut = {
                                navController.navigate(SignInRoute) { popUpTo<MainGraph> { inclusive = true } }
                            },
                        )
                    }
                    detail<ExpandedChartRoute> { ExpandedChartScreen(onBack = navController::popBackStack) }
                    detail<AssetDetailRoute> {
                        AssetDetailScreen(
                            onBack = navController::popBackStack,
                            onOpenTrade = { navController.navigate(TradeDetailRoute(it)) },
                            onOpenActivity = { navController.navigateToTab(ActivityRoute) },
                        )
                    }
                    detail<TradeDetailRoute> { TradeDetailScreen(onBack = navController::popBackStack) }
                    detail<SettingsRoute> { SettingsScreen(onBack = navController::popBackStack) }
                    detail<DiagnosticsRoute> { DiagnosticsScreen(onBack = navController::popBackStack) }
                    detail<AboutRoute> { AboutScreen(onBack = navController::popBackStack) }
                }
            }
        }
    }
}

private val tabEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = { fadeIn(tween(Motion.MEDIUM)) }
private val tabExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = { fadeOut(tween(Motion.SHORT)) }

/** Nested screens slide in from the end and back out on return. */
private inline fun <reified T : Any> androidx.navigation.NavGraphBuilder.detail(
    noinline content: @Composable androidx.compose.animation.AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable<T>(
        enterTransition = { slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.Emphasized)) { it / 4 } + fadeIn(tween(Motion.MEDIUM)) },
        exitTransition = { fadeOut(tween(Motion.SHORT)) },
        popEnterTransition = { fadeIn(tween(Motion.MEDIUM)) },
        popExitTransition = { slideOutHorizontally(tween(Motion.MEDIUM, easing = Motion.Emphasized)) { it / 4 } + fadeOut(tween(Motion.SHORT)) },
        content = content,
    )
}

/** Switches tabs with state save/restore and without stacking duplicate destinations. */
fun NavController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo<MarketRoute> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavDestination?.isRoute(route: Any): Boolean =
    this?.hierarchy?.any { it.hasRoute(route::class) } == true

@Composable
private fun MoBottomBar(destination: NavDestination?, onSelect: (TopLevelDestination) -> Unit) {
    NavigationBar(containerColor = MoTheme.colors.surface, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
        TopLevelDestination.entries.forEach { item ->
            val selected = destination.isRoute(item.route)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(item) },
                icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = null) },
                label = { Text(item.label, style = MoTheme.type.labelMedium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MoTheme.colors.primary,
                    selectedTextColor = MoTheme.colors.textPrimary,
                    indicatorColor = MoTheme.colors.primaryMuted,
                    unselectedIconColor = MoTheme.colors.textTertiary,
                    unselectedTextColor = MoTheme.colors.textTertiary,
                ),
            )
        }
    }
}
