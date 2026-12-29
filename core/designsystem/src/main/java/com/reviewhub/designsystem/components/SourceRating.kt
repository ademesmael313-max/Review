package com.reviewhub.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.R
import com.reviewhub.domain.model.FacebookRecommendation
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewSource

/**
 * Source-aware rating. Google reviews show stars; Facebook reviews show a recommendation,
 * because Facebook has no star scale. The two are never mixed into one visual.
 */
@Composable
fun SourceRating(
    review: Review,
    modifier: Modifier = Modifier,
    showValue: Boolean = true,
) {
    when (review.source) {
        ReviewSource.GOOGLE -> {
            val rating = review.rating
            if (rating != null) {
                RatingStars(rating = rating, modifier = modifier, showValue = showValue)
            }
        }

        ReviewSource.FACEBOOK -> RecommendationChip(
            recommendation = review.recommendation,
            modifier = modifier,
        )
    }
}

@Composable
fun RecommendationChip(
    recommendation: FacebookRecommendation?,
    modifier: Modifier = Modifier,
) {
    val (labelRes, icon, container, content) = when (recommendation) {
        FacebookRecommendation.RECOMMENDED -> Quad(
            R.string.recommendation_recommended,
            Icons.Outlined.ThumbUp,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )

        FacebookRecommendation.NOT_RECOMMENDED, null -> Quad(
            R.string.recommendation_not_recommended,
            Icons.Outlined.ThumbDown,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )
    }
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .background(container, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = content,
        )
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
