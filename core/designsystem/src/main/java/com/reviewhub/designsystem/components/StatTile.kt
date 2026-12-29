package com.reviewhub.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.theme.ReviewHubTokens

@Composable
fun StatTile(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    emphasis: StatEmphasis = StatEmphasis.Neutral,
) {
    val container = when (emphasis) {
        StatEmphasis.Neutral -> MaterialTheme.colorScheme.surfaceContainer
        StatEmphasis.Urgent -> MaterialTheme.colorScheme.errorContainer
        StatEmphasis.Success -> MaterialTheme.colorScheme.tertiaryContainer
        StatEmphasis.Star -> MaterialTheme.colorScheme.secondaryContainer
    }
    val content = when (emphasis) {
        StatEmphasis.Neutral -> MaterialTheme.colorScheme.onSurface
        StatEmphasis.Urgent -> MaterialTheme.colorScheme.onErrorContainer
        StatEmphasis.Success -> MaterialTheme.colorScheme.onTertiaryContainer
        StatEmphasis.Star -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = ReviewHubTokens.elevation.card),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = content)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = content, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

enum class StatEmphasis { Neutral, Urgent, Success, Star }
