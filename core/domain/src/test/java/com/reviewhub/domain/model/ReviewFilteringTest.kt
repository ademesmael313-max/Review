package com.reviewhub.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReviewFilteringTest {
    private val urgentOld = review("urgent-old", rating = 1, createdAt = 100)
    private val urgentNew = review("urgent-new", rating = 2, createdAt = 300)
    private val repliedLow = review(
        id = "replied-low",
        rating = 2,
        createdAt = 200,
        reply = OwnerReply("We have addressed this.", 250),
    )
    private val positive = review("positive", rating = 5, createdAt = 400)

    @Test
    fun `all filter preserves every review`() {
        val reviews = listOf(urgentOld, positive, repliedLow)

        assertEquals(reviews, reviews.applyFilter(ReviewFilter.ALL))
    }

    @Test
    fun `needs attention contains only unanswered low ratings`() {
        val result = listOf(urgentOld, urgentNew, repliedLow, positive)
            .applyFilter(ReviewFilter.NEEDS_ATTENTION)

        assertEquals(setOf("urgent-old", "urgent-new"), result.map(Review::id).toSet())
    }

    @Test
    fun `low ratings includes replied and unanswered reviews`() {
        val result = listOf(urgentOld, repliedLow, positive)
            .applyFilter(ReviewFilter.LOW_RATINGS)

        assertEquals(setOf("urgent-old", "replied-low"), result.map(Review::id).toSet())
    }

    @Test
    fun `triage order puts unanswered low ratings first and newest positive last`() {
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
    fun `empty review list has no average`() {
        assertNull(emptyList<Review>().averageRating())
    }

    private fun review(
        id: String,
        rating: Int,
        createdAt: Long,
        reply: OwnerReply? = null,
    ) = Review(
        id = id,
        reviewerName = "Demo reviewer",
        avatarUrl = null,
        rating = rating,
        comment = "Demo review",
        createdAtEpochMillis = createdAt,
        reply = reply,
    )
}
