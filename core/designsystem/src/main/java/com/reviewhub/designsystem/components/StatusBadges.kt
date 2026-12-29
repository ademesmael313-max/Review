package com.reviewhub.designsystem.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.R

enum class ReviewSource { Google, Facebook, Other }

enum class Sentiment { Urgent, Neutral, Resolved }

@Composable
fun SourceBadge(
    source: ReviewSource,
    modifier: Modifier = Modifier,
) {
    val label = when (source) {
        ReviewSource.Google -> R.string.source_google
        ReviewSource.Facebook -> R.string.source_facebook
        ReviewSource.Other -> R.string.source_other
    }
    val icon = when (source) {
        ReviewSource.Google -> Icons.Outlined.Business
        ReviewSource.Facebook -> Icons.Outlined.Business
        ReviewSource.Other -> Icons.Outlined.Business
    }
    StatusBadge(
        labelRes = label,
        icon = icon,
        container = MaterialTheme.colorScheme.primaryContainer,
        content = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier,
    )
}

@Composable
fun SentimentChip(
    sentiment: Sentiment,
    modifier: Modifier = Modifier,
) {
    val label = when (sentiment) {
        Sentiment.Urgent -> R.string.sentiment_urgent
        Sentiment.Neutral -> R.string.sentiment_neutral
        Sentiment.Resolved -> R.string.sentiment_resolved
    }
    val icon = when (sentiment) {
        Sentiment.Urgent -> Icons.Outlined.Schedule
        Sentiment.Neutral -> Icons.Outlined.Schedule
        Sentiment.Resolved -> Icons.Outlined.CheckCircle
    }
    val colors = when (sentiment) {
        Sentiment.Urgent -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        Sentiment.Neutral -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        Sentiment.Resolved -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
    StatusBadge(
        labelRes = label,
        icon = icon,
        container = colors.first,
        content = colors.second,
        modifier = modifier,
    )
}

@Composable
fun StatusBadge(
    @StringRes labelRes: Int,
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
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
            textAlign = TextAlign.Start,
        )
    }
}
