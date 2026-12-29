package com.reviewhub.replydraft

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.reviewhub.designsystem.theme.ReviewHubMotion
import kotlinx.coroutines.delay

/**
 * Reveals text character by character. The animation is skipped for reduced-motion users and
 * can be skipped by the owner with the Skip button.
 */
@Composable
fun TypingRevealText(
    text: String,
    skip: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val reducedMotion = ReviewHubMotion.prefersReducedMotion
    var visible by remember(text) {
        mutableIntStateOf(if (reducedMotion) text.length else 0)
    }

    LaunchedEffect(text, skip, reducedMotion) {
        if (reducedMotion || skip) {
            visible = text.length
            return@LaunchedEffect
        }
        visible = 0
        for (index in 1..text.length) {
            delay(12)
            visible = index
        }
    }

    Text(
        text = text.take(visible),
        style = style,
        modifier = modifier,
    )
}
