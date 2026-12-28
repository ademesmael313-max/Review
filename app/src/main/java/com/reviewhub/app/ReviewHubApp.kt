package com.reviewhub.app

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.reviewhub.dashboard.DashboardRoute
import com.reviewhub.reviewdetail.REVIEW_DETAIL_ROUTE
import com.reviewhub.reviewdetail.REVIEW_ID_ARG
import com.reviewhub.reviewdetail.ReviewDetailRoute
import com.reviewhub.reviewdetail.reviewDetailRoute

private const val DASHBOARD_ROUTE = "dashboard"

@Composable
fun ReviewHubApp() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = DASHBOARD_ROUTE,
    ) {
        composable(DASHBOARD_ROUTE) {
            DashboardRoute(
                onReviewSelected = { reviewId ->
                    navController.navigate(reviewDetailRoute(reviewId)) {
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
            val reviewId = entry.arguments?.getString(REVIEW_ID_ARG).orEmpty()
            ReviewDetailRoute(
                reviewId = reviewId,
                onBack = navController::popBackStack,
            )
        }
    }
}
