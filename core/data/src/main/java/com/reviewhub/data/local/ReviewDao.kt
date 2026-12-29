package com.reviewhub.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewDao {
    @Query("SELECT * FROM reviews")
    fun observeAll(): Flow<List<ReviewEntity>>

    @Query("SELECT * FROM reviews WHERE id = :reviewId")
    fun observeById(reviewId: String): Flow<ReviewEntity?>

    @Query("SELECT COUNT(*) FROM reviews")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reviews: List<ReviewEntity>)

    @Query("UPDATE reviews SET replyComment = :comment, replyUpdatedAtEpochMillis = :updatedAt WHERE id = :reviewId")
    suspend fun updateReply(reviewId: String, comment: String, updatedAt: Long)

    @Query("UPDATE reviews SET handled = :handled WHERE id = :reviewId")
    suspend fun updateHandled(reviewId: String, handled: Boolean)
}
