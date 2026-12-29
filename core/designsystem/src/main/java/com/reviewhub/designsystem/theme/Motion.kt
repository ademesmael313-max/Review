package com.reviewhub.designsystem.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalView

object ReviewHubMotion {
    @Composable
    fun tap(): AnimationSpec<Float> = spring(
        dampingRatio = ReviewHubTokens.motion.tapSpringDamping,
        stiffness = ReviewHubTokens.motion.tapSpringStiffness,
    )

    @Composable
    fun screen(): AnimationSpec<Float> = spring(
        dampingRatio = ReviewHubTokens.motion.screenSpringDamping,
        stiffness = ReviewHubTokens.motion.screenSpringStiffness,
    )

    @Composable
    fun success(): AnimationSpec<Float> = spring(
        dampingRatio = ReviewHubTokens.motion.successSpringDamping,
        stiffness = ReviewHubTokens.motion.successSpringStiffness,
    )

    val prefersReducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalView.current.isShown && isReducedMotionEnabled(LocalView.current)

    private fun isReducedMotionEnabled(view: android.view.View): Boolean {
        val accessibilityManager = view.context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE)
            as? android.view.accessibility.AccessibilityManager
        return accessibilityManager?.isEnabled == true &&
            accessibilityManager.isTouchExplorationEnabled
    }
}
