package com.reviewhub.onboarding

import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.components.ReviewPrimaryButton
import com.reviewhub.designsystem.theme.ReviewHubMotion
import kotlinx.coroutines.launch

private data class OnboardingPage(
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
)

private val pages = listOf(
    OnboardingPage(R.string.onboarding_page1_title, R.string.onboarding_page1_body),
    OnboardingPage(R.string.onboarding_page2_title, R.string.onboarding_page2_body),
    OnboardingPage(R.string.onboarding_page3_title, R.string.onboarding_page3_body),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.titleLarge) },
                actions = {
                    if (pagerState.currentPage < pages.lastIndex) {
                        TextButton(onClick = onFinish) {
                            Text(stringResource(R.string.onboarding_skip))
                        }
                    }
                },
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PageIndicator(currentPage = pagerState.currentPage, pageCount = pages.size)
                if (pagerState.currentPage == pages.lastIndex) {
                    ReviewPrimaryButton(
                        labelRes = R.string.onboarding_try_demo,
                        onClick = onFinish,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    ReviewPrimaryButton(
                        labelRes = R.string.onboarding_next,
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    ) { padding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            beyondViewportPageCount = 1,
        ) { page ->
            val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).let { it }
            OnboardingPageContent(
                page = pages[page],
                pageIndex = page,
                offset = offset,
            )
        }
    }
}

@Composable
private fun OnboardingPageContent(
    page: OnboardingPage,
    pageIndex: Int,
    offset: Float,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        OnboardingIllustration(pageIndex = pageIndex, offset = offset)
        Text(
            text = stringResource(page.titleRes),
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.alpha((1f - kotlin.math.abs(offset) * 0.4f).coerceIn(0.2f, 1f)),
        )
        Text(
            text = stringResource(page.bodyRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun OnboardingIllustration(pageIndex: Int, offset: Float) {
    val reducedMotion = ReviewHubMotion.prefersReducedMotion
    val transition = rememberInfiniteTransition(label = "onboarding")
    val drift by if (reducedMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(3600),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "drift",
        )
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh

    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.8f)
            .aspectRatio(1f),
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.36f
        val shift = drift * size.minDimension * 0.03f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.22f), primary.copy(alpha = 0.02f)),
                center = center,
                radius = radius * 1.6f,
            ),
            radius = radius * 1.6f,
            center = center,
        )
        drawCircle(
            color = surface,
            radius = radius,
            center = center,
        )
        drawCircle(
            color = primary,
            radius = radius,
            center = center,
            style = Stroke(width = 3.dp.toPx()),
        )

        when (pageIndex) {
            0 -> {
                // A stack of review cards.
                repeat(3) { index ->
                    val y = center.y - radius * 0.45f + index * radius * 0.45f
                    drawRoundRect(
                        color = if (index == 0) primary.copy(alpha = 0.85f) else surface,
                        topLeft = Offset(center.x - radius * 0.55f, y),
                        size = androidx.compose.ui.geometry.Size(radius * 1.1f, radius * 0.3f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius * 0.12f, radius * 0.12f),
                        style = if (index == 0) androidx.compose.ui.graphics.drawscope.Fill else Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            1 -> {
                // A rising line with a highlighted point.
                val path = Path().apply {
                    moveTo(center.x - radius * 0.6f, center.y + radius * 0.35f)
                    lineTo(center.x - radius * 0.2f, center.y + radius * 0.05f)
                    lineTo(center.x + radius * 0.1f, center.y + radius * 0.2f)
                    lineTo(center.x + radius * 0.55f, center.y - radius * 0.35f)
                }
                drawPath(
                    path = path,
                    color = secondary,
                    style = Stroke(width = 4.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
                drawCircle(
                    color = secondary,
                    radius = 7.dp.toPx(),
                    center = Offset(center.x + radius * 0.55f, center.y - radius * 0.35f),
                )
            }

            else -> {
                // A reply bubble with a check.
                drawRoundRect(
                    color = tertiary.copy(alpha = 0.9f),
                    topLeft = Offset(center.x - radius * 0.55f, center.y - radius * 0.3f),
                    size = androidx.compose.ui.geometry.Size(radius * 1.1f, radius * 0.62f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius * 0.18f, radius * 0.18f),
                )
                val tail = Path().apply {
                    moveTo(center.x - radius * 0.2f, center.y + radius * 0.32f)
                    lineTo(center.x - radius * 0.05f, center.y + radius * 0.52f)
                    lineTo(center.x + radius * 0.08f, center.y + radius * 0.32f)
                    close()
                }
                drawPath(path = tail, color = tertiary.copy(alpha = 0.9f))
                drawCircle(
                    color = Color.White,
                    radius = radius * 0.16f,
                    center = Offset(center.x + radius * 0.12f, center.y + shift),
                )
            }
        }
    }
}

@Composable
private fun PageIndicator(currentPage: Int, pageCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            Box(
                modifier = Modifier
                    .size(width = if (selected) 24.dp else 8.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    ),
            )
        }
    }
}

