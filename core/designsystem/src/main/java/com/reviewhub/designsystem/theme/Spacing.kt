package com.reviewhub.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class Spacing(
    val xSmall: Dp = 4.dp,
    val small: Dp = 8.dp,
    val medium: Dp = 16.dp,
    val large: Dp = 24.dp,
    val xLarge: Dp = 32.dp,
)

data class CornerRadius(
    val small: Dp = 12.dp,
    val medium: Dp = 20.dp,
    val large: Dp = 28.dp,
    val pill: Dp = 999.dp,
)

data class MotionTokens(
    val tapSpringDamping: Float = 0.72f,
    val screenSpringDamping: Float = 0.82f,
    val successSpringDamping: Float = 0.48f,
    val tapSpringStiffness: Float = 720f,
    val screenSpringStiffness: Float = 320f,
    val successSpringStiffness: Float = 460f,
    val reducedMotionDurationMillis: Int = 0,
)

data class ElevationTokens(
    val card: Dp = 2.dp,
    val overlay: Dp = 8.dp,
)

data class ReviewHubDesignTokens(
    val spacing: Spacing = Spacing(),
    val corners: CornerRadius = CornerRadius(),
    val motion: MotionTokens = MotionTokens(),
    val elevation: ElevationTokens = ElevationTokens(),
)

val LocalReviewHubDesignTokens = staticCompositionLocalOf { ReviewHubDesignTokens() }

object ReviewHubTokens {
    val spacing: Spacing
        @Composable @ReadOnlyComposable get() = LocalReviewHubDesignTokens.current.spacing
    val corners: CornerRadius
        @Composable @ReadOnlyComposable get() = LocalReviewHubDesignTokens.current.corners
    val motion: MotionTokens
        @Composable @ReadOnlyComposable get() = LocalReviewHubDesignTokens.current.motion
    val elevation: ElevationTokens
        @Composable @ReadOnlyComposable get() = LocalReviewHubDesignTokens.current.elevation
}
