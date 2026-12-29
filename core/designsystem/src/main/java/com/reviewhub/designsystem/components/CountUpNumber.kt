package com.reviewhub.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.Locale
import com.reviewhub.designsystem.theme.ReviewHubMotion

/**
 * Counts up to a target value when it first appears. Reduced-motion users see the final value
 * immediately, and value changes animate rather than snapping.
 */
@Composable
fun CountUpNumber(
    value: Double,
    modifier: Modifier = Modifier,
    decimals: Int = 1,
    style: TextStyle = MaterialTheme.typography.displayMedium,
) {
    val reducedMotion = ReviewHubMotion.prefersReducedMotion
    val target = value.toFloat()
    val animated = remember { Animatable(if (reducedMotion) target else 0f) }

    LaunchedEffect(target) {
        if (reducedMotion) {
            animated.snapTo(target)
        } else {
            animated.animateTo(target, animationSpec = tween(durationMillis = 900))
        }
    }

    val formatted = String.format(Locale.current.platformLocale, "%.${decimals}f", animated.value)
    Text(
        text = formatted,
        style = style,
        modifier = modifier,
    )
}
