package com.reviewhub.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewDao {
    @Query("SELECT * FROM reviews")
    fun observeAll(): Flow<List<ReviewEntity>>

    @Query("SELECT * FROM reviews WHERE id = :reviewId")
    fun observeById(reviewId: String): Flow<ReviewEntity?>

    @Query("SELECT COUNT(*) FROM reviews")
    suspend fun count(): Int

    @Upsert
    suspend fun upsertAll(reviews: List<ReviewEntity>)

    @Query(
        """
        UPDATE reviews
        SET replyComment = :comment, replyUpdatedAtEpochMillis = :updatedAtEpochMillis
        WHERE id = :reviewId
        """,
    )
    suspend fun updateReply(
        reviewId: String,
        comment: String,
        updatedAtEpochMillis: Long,
    ): Int
}
