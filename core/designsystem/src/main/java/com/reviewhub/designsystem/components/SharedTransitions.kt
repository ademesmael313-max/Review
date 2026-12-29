package com.reviewhub.designsystem.components

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.rememberSharedContentState
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * App-level scopes for shared-element transitions between a review card and its detail screen.
 * The app provides these around its NavHost; components degrade gracefully when absent.
 */
val LocalReviewSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalReviewAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.reviewSharedElement(
    key: String?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
): Modifier = if (key != null && animatedVisibilityScope != null) {
    Modifier.sharedElement(
        sharedContentState = rememberSharedContentState(key),
        animatedVisibilityScope = animatedVisibilityScope,
    )
} else {
    Modifier
}
