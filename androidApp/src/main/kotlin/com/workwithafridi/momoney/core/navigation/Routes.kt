package com.workwithafridi.momoney.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

// Launch & auth
@Serializable data object SplashRoute
@Serializable data object OnboardingRoute
@Serializable data object SignInRoute

// Main graph
@Serializable data object MainGraph
@Serializable data object MarketRoute
@Serializable data object PortfolioRoute
@Serializable data object ActivityRoute
@Serializable data object ProfileRoute

// Nested destinations
@Serializable data class ExpandedChartRoute(val interval: String)
@Serializable data object AssetDetailRoute
@Serializable data class TradeDetailRoute(val tradeId: String)
@Serializable data object SettingsRoute
@Serializable data object DiagnosticsRoute
@Serializable data object AboutRoute

enum class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    Market(MarketRoute, "Market", Icons.Rounded.CandlestickChart, Icons.Outlined.CandlestickChart),
    Portfolio(PortfolioRoute, "Portfolio", Icons.Rounded.DonutLarge, Icons.Outlined.DonutLarge),
    Activity(ActivityRoute, "Activity", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    Profile(ProfileRoute, "Profile", Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle),
}
