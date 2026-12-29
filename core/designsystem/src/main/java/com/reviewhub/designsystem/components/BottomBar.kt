package com.reviewhub.designsystem.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.reviewhub.designsystem.R
import com.reviewhub.designsystem.theme.ReviewHubTokens

@Composable
fun ReviewBottomBar(
    @StringRes titleRes: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    onLeadingClick: () -> Unit,
    @StringRes actionLabelRes: Int = R.string.action_send,
    onAction: () -> Unit,
    actionEnabled: Boolean = true,
) {
    BottomAppBar(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = ReviewHubTokens.elevation.overlay,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledIconButton(onClick = onLeadingClick, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Icon(leadingIcon, contentDescription = stringResource(R.string.action_back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ReviewPrimaryButton(
                labelRes = actionLabelRes,
                onClick = onAction,
                enabled = actionEnabled,
                icon = Icons.AutoMirrored.Filled.Send,
            )
        }
    }
}
