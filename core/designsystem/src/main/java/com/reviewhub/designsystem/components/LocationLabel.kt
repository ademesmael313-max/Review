package com.reviewhub.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.reviewhub.designsystem.R
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ReviewLocations

/** Stable location id to display label. Keeps the domain free of Android resources. */
@Composable
fun locationLabel(location: ReviewLocation): String = when (location.id) {
    ReviewLocations.DOWNTOWN -> stringResource(R.string.location_downtown)
    ReviewLocations.RIVERSIDE -> stringResource(R.string.location_riverside)
    ReviewLocations.AIRPORT -> stringResource(R.string.location_airport)
    else -> location.id
}
