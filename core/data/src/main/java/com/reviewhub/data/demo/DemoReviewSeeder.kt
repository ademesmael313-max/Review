package com.reviewhub.data.demo

import android.content.Context
import com.reviewhub.data.local.ReviewDao
import com.reviewhub.data.local.ReviewEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface ReviewSeeder {
    suspend fun ensureSeeded()
}

@Singleton
class DemoReviewSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reviewDao: ReviewDao,
) : ReviewSeeder {
    private val seedMutex = Mutex()

    override suspend fun ensureSeeded() = seedMutex.withLock {
        withContext(Dispatchers.IO) {
            if (reviewDao.count() > 0) return@withContext

            val now = System.currentTimeMillis()
            reviewDao.upsertAll(
                demoReviews.map { seed ->
                    ReviewEntity(
                        id = seed.id,
                        reviewerName = context.getString(seed.reviewerNameRes),
                        avatarUrl = null,
                        rating = seed.rating,
                        comment = context.getString(seed.commentRes),
                        createdAtEpochMillis = now - seed.ageMillis,
                        replyComment = seed.replyRes?.let(context::getString),
                        replyUpdatedAtEpochMillis = seed.replyAgeMillis?.let { now - it },
                    )
                },
            )
        }
    }
}
