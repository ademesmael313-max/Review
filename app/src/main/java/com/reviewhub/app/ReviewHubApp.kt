package com.reviewhub.app

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reviewhub.designsystem.components.LocalReviewAnimatedVisibilityScope
import com.reviewhub.designsystem.components.LocalReviewSharedTransitionScope
import com.reviewhub.designsystem.components.ReviewBottomNav
import com.reviewhub.designsystem.components.ReviewTab
import com.reviewhub.domain.model.ThemePreference
import com.reviewhub.accounts.AccountsRoute
import com.reviewhub.billing.BillingRoute
import com.reviewhub.home.HomeRoute
import com.reviewhub.inbox.InboxRoute
import com.reviewhub.onboarding.OnboardingScreen
import com.reviewhub.reviewdetail.REVIEW_DETAIL_ROUTE
import com.reviewhub.reviewdetail.REVIEW_ID_ARG
import com.reviewhub.reviewdetail.ReviewDetailRoute
import com.reviewhub.replydraft.REPLY_DRAFT_REVIEW_ID_ARG
import com.reviewhub.replydraft.REPLY_DRAFT_ROUTE
import com.reviewhub.replydraft.ReplyDraftRoute
import com.reviewhub.replydraft.replyDraftRoute
import com.reviewhub.reviewdetail.reviewDetailRoute
import com.reviewhub.settings.SettingsRoute

private const val ONBOARDING_ROUTE = "onboarding"
private const val HOME_ROUTE = "home"
private const val INBOX_ROUTE = "inbox"
private const val SETTINGS_ROUTE = "settings"
private const val ACCOUNTS_ROUTE = "accounts"
private const val BILLING_ROUTE = "billing"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ReviewHubApp(navigator: ReviewNavigator) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val pendingReviewId by navigator.pendingReviewId.collectAsState()

    LaunchedEffect(pendingReviewId) {
        val reviewId = pendingReviewId ?: return@LaunchedEffect
        navController.navigate(reviewDetailRoute(reviewId)) { launchSingleTop = true }
        navigator.consume()
    }
    val themeViewModel: MainViewModel = hiltViewModel()
    val theme by themeViewModel.theme.collectAsStateWithLifecycle()

    val darkTheme = when (theme) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val currentTab = when (route) {
        HOME_ROUTE -> ReviewTab.HOME
        INBOX_ROUTE -> ReviewTab.INBOX
        SETTINGS_ROUTE -> ReviewTab.SETTINGS
        else -> null
    }

    com.reviewhub.designsystem.theme.ReviewHubTheme(darkTheme = darkTheme) {
        androidx.compose.material3.Scaffold(
            bottomBar = {
                if (currentTab != null) {
                    ReviewBottomNav(
                        current = currentTab,
                        onSelect = { tab ->
                            val destination = when (tab) {
                                ReviewTab.HOME -> HOME_ROUTE
                                ReviewTab.INBOX -> INBOX_ROUTE
                                ReviewTab.SETTINGS -> SETTINGS_ROUTE
                            }
                            navController.navigate(destination) {
                                popUpTo(HOME_ROUTE) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
            },
        ) { padding ->
            SharedTransitionLayout {
                CompositionLocalProvider(LocalReviewSharedTransitionScope provides this@SharedTransitionLayout) {
                    NavHost(
                        navController = navController,
                        startDestination = ONBOARDING_ROUTE,
                        modifier = Modifier.padding(padding),
                    ) {
                        composable(ONBOARDING_ROUTE) {
                            OnboardingScreen(
                                onFinish = {
                                    navController.navigate(HOME_ROUTE) {
                                        popUpTo(ONBOARDING_ROUTE) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                        composable(HOME_ROUTE) {
                            CompositionLocalProvider(LocalReviewAnimatedVisibilityScope provides this) {
                                HomeRoute(
                                    onOpenReview = { reviewId ->
                                        navController.navigate(reviewDetailRoute(reviewId)) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                        }
                        composable(INBOX_ROUTE) {
                            CompositionLocalProvider(LocalReviewAnimatedVisibilityScope provides this) {
                                InboxRoute(
                                    onOpenReview = { reviewId ->
                                        navController.navigate(reviewDetailRoute(reviewId)) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                        }
                        composable(SETTINGS_ROUTE) {
                            SettingsRoute(
                                onOpenAccounts = {
                                    navController.navigate(ACCOUNTS_ROUTE) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenBilling = {
                                    navController.navigate(BILLING_ROUTE) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                        composable(
                            route = REVIEW_DETAIL_ROUTE,
                            arguments = listOf(
                                navArgument(REVIEW_ID_ARG) { type = NavType.StringType },
                            ),
                        ) { entry ->
                            CompositionLocalProvider(LocalReviewAnimatedVisibilityScope provides this) {
                                ReviewDetailRoute(
                                    reviewId = entry.arguments?.getString(REVIEW_ID_ARG).orEmpty(),
                                    onBack = navController::popBackStack,
                                    onOpenDrafts = { id ->
                                        navController.navigate(replyDraftRoute(id)) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                        }
                        composable(route = ACCOUNTS_ROUTE) {
                            AccountsRoute(onBack = navController::popBackStack)
                        }
                        composable(route = BILLING_ROUTE) {
                            BillingRoute(onBack = navController::popBackStack)
                        }
                        composable(
                            route = REPLY_DRAFT_ROUTE,
                            arguments = listOf(
                                navArgument(REPLY_DRAFT_REVIEW_ID_ARG) { type = NavType.StringType },
                            ),
                        ) { entry ->
                            ReplyDraftRoute(
                                reviewId = entry.arguments?.getString(REPLY_DRAFT_REVIEW_ID_ARG).orEmpty(),
                                onBack = navController::popBackStack,
                            )
                        }
                    }
                }
            }
        }
    }
}
