package com.lucy.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.graphics.vector.ImageVector
import com.lucy.app.R
import com.lucy.app.data.prefs.NavTabId

data class TopLevelDestinationMeta(
    val id: NavTabId,
    val route: Any,
    val labelRes: Int,
    val fallbackLabel: String,
    val description: String,
    val icon: ImageVector,
    val deepLinkPath: String,
) {
    val isEssential: Boolean get() = id.isEssential
}

object NavigationTabCatalog {
    const val DEEP_LINK_SCHEME = "lucy"
    const val DEEP_LINK_HOST = "app"
    const val DEEP_LINK_BASE_URI = "$DEEP_LINK_SCHEME://$DEEP_LINK_HOST"

    val entries: List<TopLevelDestinationMeta> = listOf(
        TopLevelDestinationMeta(
            id = NavTabId.HOME,
            route = HomeRoute,
            labelRes = R.string.nav_home,
            fallbackLabel = "Home",
            description = "Main dashboard, active goals overview, and daily streak.",
            icon = Icons.Outlined.Home,
            deepLinkPath = "$DEEP_LINK_BASE_URI/home",
        ),
        TopLevelDestinationMeta(
            id = NavTabId.TRANSACTIONS,
            route = TransactionsRoute,
            labelRes = R.string.nav_transactions,
            fallbackLabel = "Transactions",
            description = "Full ledger, income/expense filters, and category history.",
            icon = Icons.Outlined.AccountBalanceWallet,
            deepLinkPath = "$DEEP_LINK_BASE_URI/transactions",
        ),
        TopLevelDestinationMeta(
            id = NavTabId.GOALS,
            route = GoalsRoute,
            labelRes = R.string.nav_goals,
            fallbackLabel = "Goals",
            description = "Savings targets, deposits, withdrawals, and milestones.",
            icon = Icons.Outlined.Flag,
            deepLinkPath = "$DEEP_LINK_BASE_URI/goals",
        ),
        TopLevelDestinationMeta(
            id = NavTabId.ANALYTICS,
            route = AnalyticsRoute,
            labelRes = R.string.nav_analytics,
            fallbackLabel = "Analytics",
            description = "Spending categories, cashflow charts, and real data insights.",
            icon = Icons.Outlined.BarChart,
            deepLinkPath = "$DEEP_LINK_BASE_URI/analytics",
        ),
        TopLevelDestinationMeta(
            id = NavTabId.REWARDS,
            route = RewardsRoute,
            labelRes = R.string.nav_rewards,
            fallbackLabel = "Rewards",
            description = "XP levels, daily check-ins, and 250 achievement badges.",
            icon = Icons.Outlined.EmojiEvents,
            deepLinkPath = "$DEEP_LINK_BASE_URI/rewards",
        ),
    )

    private val byId = entries.associateBy { it.id }

    fun metaFor(id: NavTabId): TopLevelDestinationMeta =
        byId.getValue(id)
}
