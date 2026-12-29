package com.reviewhub.data.demo

import android.content.Context
import com.reviewhub.data.local.ReviewDao
import com.reviewhub.data.repository.toEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface ReviewSeeder {
    suspend fun seedIfEmpty()
}

/** Seeds the local Room table once so every feature has realistic demo content to render. */
@Singleton
class DemoReviewSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ReviewDao,
) : ReviewSeeder {
    override suspend fun seedIfEmpty() {
        if (dao.count() > 0) return
        val reviews = DemoReviewSeed.build(context, System.currentTimeMillis())
        dao.insertAll(reviews.map { it.toEntity() })
    }
}
