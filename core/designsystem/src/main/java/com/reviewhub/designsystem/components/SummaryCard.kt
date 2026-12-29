package com.reviewhub.designsystem.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.reviewhub.designsystem.R
import com.reviewhub.designsystem.theme.ReviewHubTheme

/** Compatibility surface for existing dashboard callers. New screens should use [StatTile]. */
@Composable
fun SummaryCard(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    StatTile(
        value = value,
        label = label,
        icon = icon,
        modifier = modifier,
        emphasis = StatEmphasis.Urgent,
    )
}

@Preview
@Composable
private fun SummaryCardPreview() {
    ReviewHubTheme {
        SummaryCard(
            value = "2",
            label = stringResource(R.string.preview_summary_label),
            icon = Icons.Filled.PriorityHigh,
        )
    }
}
