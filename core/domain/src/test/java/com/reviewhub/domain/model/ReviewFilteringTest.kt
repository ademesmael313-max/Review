package com.reviewhub.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewFilteringTest {
    private val urgentOld = googleReview("urgent-old", rating = 1, createdAt = 100)
    private val urgentNew = googleReview("urgent-new", rating = 2, createdAt = 300)
    private val repliedLow = googleReview(
        id = "replied-low",
        rating = 2,
        createdAt = 200,
        reply = OwnerReply("We have addressed this.", 250),
    )
    private val positive = googleReview("positive", rating = 5, createdAt = 400)
    private val notRecommended = facebookReview(
        id = "fb-not-recommended",
        recommendation = FacebookRecommendation.NOT_RECOMMENDED,
        createdAt = 350,
    )
    private val recommended = facebookReview(
        id = "fb-recommended",
        recommendation = FacebookRecommendation.RECOMMENDED,
        createdAt = 250,
    )

    @Test
    fun `all filter preserves every review`() {
        val reviews = listOf(urgentOld, positive, repliedLow)

        assertEquals(reviews, reviews.applyFilter(ReviewFilter.ALL))
    }

    @Test
    fun `needs attention contains only unanswered negative reviews`() {
        val result = listOf(urgentOld, urgentNew, repliedLow, positive, notRecommended)
            .applyFilter(ReviewFilter.NEEDS_ATTENTION)

        assertEquals(setOf("urgent-old", "urgent-new", "fb-not-recommended"), result.map(Review::id).toSet())
    }

    @Test
    fun `handled negative reviews leave the attention queue`() {
        val handled = urgentOld.copy(handled = true)

        assertEquals(emptyList<Review>(), listOf(handled).applyFilter(ReviewFilter.NEEDS_ATTENTION))
    }

    @Test
    fun `low ratings includes replied and unanswered negative reviews`() {
        val result = listOf(urgentOld, repliedLow, positive, notRecommended)
            .applyFilter(ReviewFilter.LOW_RATINGS)

        assertEquals(setOf("urgent-old", "replied-low", "fb-not-recommended"), result.map(Review::id).toSet())
    }

    @Test
    fun `triage order puts unanswered negative reviews first and newest positive last`() {
        val result = listOf(positive, urgentNew, repliedLow, urgentOld).sortedForTriage()

        assertEquals(
            listOf("urgent-old", "urgent-new", "replied-low", "positive"),
            result.map(Review::id),
        )
    }

    @Test
    fun `average rating rounds to one decimal`() {
        val average = listOf(urgentOld, urgentNew, positive).averageRating()

        assertEquals(2.7, average?.roundedToOneDecimal())
    }

    @Test
    fun `facebook recommendations are excluded from the star average`() {
        val average = listOf(urgentOld, positive, notRecommended, recommended).averageRating()

        // Only 1 and 5 count: (1 + 5) / 2 = 3.0
        assertEquals(3.0, average?.roundedToOneDecimal())
    }

    @Test
    fun `average is null when only facebook reviews exist`() {
        assertNull(listOf(notRecommended, recommended).averageRating())
    }

    @Test
    fun `empty review list has no average`() {
        assertNull(emptyList<Review>().averageRating())
    }

    @Test
    fun `inbox filters narrow by source location rating and unanswered`() {
        val downtownFacebook = notRecommended
        val airportGoogle = urgentNew.copy(id = "airport-google", locationId = ReviewLocations.AIRPORT)
        val all = listOf(urgentOld, urgentNew, positive, downtownFacebook, airportGoogle, recommended)

        assertEquals(
            setOf("fb-not-recommended", "fb-recommended"),
            all.applyInboxFilters(InboxFilters(source = ReviewSource.FACEBOOK)).map(Review::id).toSet(),
        )
        assertEquals(
            setOf("airport-google"),
            all.applyInboxFilters(InboxFilters(locationId = ReviewLocations.AIRPORT)).map(Review::id).toSet(),
        )
        assertEquals(
            setOf("urgent-old", "urgent-new", "airport-google"),
            all.applyInboxFilters(InboxFilters(ratingBand = RatingBand.LOW)).map(Review::id).toSet(),
        )
        assertEquals(
            setOf("urgent-old", "urgent-new", "airport-google", "fb-not-recommended", "fb-recommended", "positive"),
            all.applyInboxFilters(InboxFilters(unansweredOnly = true)).map(Review::id).toSet(),
        )
    }

    @Test
    fun `inbox search matches reviewer name and comment`() {
        val named = positive.copy(reviewerName = "Maple Regular", comment = "Great flat white")
        val other = urgentOld.copy(reviewerName = "Someone Else", comment = "Cold coffee")

        assertEquals(
            setOf("positive"),
            listOf(named, other).applyInboxFilters(InboxFilters(query = "maple")).map(Review::id).toSet(),
        )
        assertEquals(
            setOf("positive"),
            listOf(named, other).applyInboxFilters(InboxFilters(query = "flat white")).map(Review::id).toSet(),
        )
    }

    @Test
    fun `trend buckets skip facebook reviews and stay chronological`() {
        val now = 10L * 24 * 60 * 60 * 1000
        val reviews = listOf(
            googleReview("old", rating = 1, createdAt = now - 8L * 24 * 60 * 60 * 1000),
            googleReview("new", rating = 5, createdAt = now - 1L * 24 * 60 * 60 * 1000),
            recommended,
        )

        val trend = reviews.ratingTrend(dayCount = 10, nowEpochMillis = now)

        assertEquals(10, trend.size)
        assertTrue(trend[1] > 0.0)
        assertTrue(trend[8] > 0.0)
    }

    private fun googleReview(
        id: String,
        rating: Int,
        createdAt: Long,
        reply: OwnerReply? = null,
    ) = Review(
        id = id,
        reviewerName = "Demo reviewer",
        avatarUrl = null,
        source = ReviewSource.GOOGLE,
        locationId = ReviewLocations.DOWNTOWN,
        rating = rating,
        recommendation = null,
        comment = "Demo review",
        createdAtEpochMillis = createdAt,
        reply = reply,
    )

    private fun facebookReview(
        id: String,
        recommendation: FacebookRecommendation,
        createdAt: Long,
    ) = Review(
        id = id,
        reviewerName = "Demo reviewer",
        avatarUrl = null,
        source = ReviewSource.FACEBOOK,
        locationId = ReviewLocations.RIVERSIDE,
        rating = null,
        recommendation = recommendation,
        comment = "Demo review",
        createdAtEpochMillis = createdAt,
        reply = null,
    )
}
