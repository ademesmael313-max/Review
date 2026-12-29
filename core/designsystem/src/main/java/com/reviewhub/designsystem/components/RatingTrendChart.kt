package com.reviewhub.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.theme.ReviewHubMotion

/**
 * Self-drawing rating trend. The line and its area fill animate in from left to right; reduced
 * motion users see the completed chart immediately.
 */
@Composable
fun RatingTrendChart(
    values: List<Double>,
    modifier: Modifier = Modifier,
    maxRating: Double = 5.0,
    contentDescription: String? = null,
) {
    val reducedMotion = ReviewHubMotion.prefersReducedMotion
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            progress.animateTo(1f, animationSpec = tween(durationMillis = 1100))
        }
    }

    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(168.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        val data = values.filter { it > 0.0 }
        if (data.isEmpty()) return@Canvas

        val width = size.width
        val height = size.height

        for (index in 0..4) {
            val y = height * index / 4f
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val step = if (data.size == 1) 0f else width / (data.size - 1)
        val points = data.mapIndexed { index, value ->
            val normalized = (value / maxRating).toFloat().coerceIn(0f, 1f)
            Offset(x = index * step, y = height - normalized * height)
        }

        val visibleWidth = width * progress.value
        val visiblePoints = mutableListOf<Offset>()
        points.forEachIndexed { index, point ->
            when {
                point.x <= visibleWidth -> visiblePoints += point
                index > 0 && visiblePoints.isNotEmpty() -> {
                    val previous = visiblePoints.last()
                    val segment = point.x - previous.x
                    val fraction = if (segment <= 0f) 1f else (visibleWidth - previous.x) / segment
                    visiblePoints += Offset(
                        x = previous.x + (point.x - previous.x) * fraction.coerceIn(0f, 1f),
                        y = previous.y + (point.y - previous.y) * fraction.coerceIn(0f, 1f),
                    )
                }
            }
        }
        if (visiblePoints.isEmpty()) return@Canvas

        val linePath = Path().apply {
            moveTo(visiblePoints.first().x, visiblePoints.first().y)
            visiblePoints.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val areaPath = Path().apply {
            addPath(linePath)
            lineTo(visiblePoints.last().x, height)
            lineTo(visiblePoints.first().x, height)
            close()
        }

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.22f), lineColor.copy(alpha = 0.02f)),
                startY = 0f,
                endY = height,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = 3.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        visiblePoints.forEachIndexed { index, point ->
            val isLast = index == visiblePoints.lastIndex
            val radius = if (isLast) 5.dp.toPx() else 3.dp.toPx()
            drawCircle(color = lineColor, radius = radius, center = point)
            if (isLast) {
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = radius * 0.45f, center = point)
            }
        }
    }
}
