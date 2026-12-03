package com.lucy.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object OnboardingRoute

@Serializable
data object HomeRoute

@Serializable
data object TransactionsRoute

@Serializable
data object GoalsRoute

@Serializable
data class GoalDetailRoute(val goalId: String)

@Serializable
data object AnalyticsRoute

@Serializable
data object RewardsRoute

@Serializable
data object SettingsRoute

@Serializable
data object NavigationSettingsRoute

@Serializable
data object ThemesRoute

@Serializable
data object MascotStudioRoute

@Serializable
data object CloudAccountRoute

@Serializable
data object CurrencyExchangeRoute
