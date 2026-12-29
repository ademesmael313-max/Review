package com.reviewhub.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import com.reviewhub.data.demo.DemoReviewSeeder
import com.reviewhub.data.demo.ReviewSeeder
import com.reviewhub.data.local.ReviewDao
import com.reviewhub.data.local.ReviewDatabase
import com.reviewhub.data.preferences.ReviewPreferenceStore
import com.reviewhub.data.preferences.ReviewPreferences
import com.reviewhub.data.preferences.reviewDataStore
import com.reviewhub.data.repository.ReviewRepositoryImpl
import com.reviewhub.data.repository.SettingsRepositoryImpl
import com.reviewhub.domain.repository.ReviewRepository
import com.reviewhub.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ReviewDatabase =
        Room.databaseBuilder(context, ReviewDatabase::class.java, "review_hub.db")
            .addMigrations(ReviewDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun provideReviewDao(database: ReviewDatabase): ReviewDao = database.reviewDao()

    @Provides
    @Singleton
    fun provideReviewDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        reviewDataStore(context)
}

@Module
@InstallIn(SingletonComponent::class)
    abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindReviewSeeder(seeder: DemoReviewSeeder): ReviewSeeder

    @Binds
    @Singleton
    abstract fun bindReviewPreferences(store: ReviewPreferenceStore): ReviewPreferences

    @Binds
    @Singleton
    abstract fun bindReviewRepository(repository: ReviewRepositoryImpl): ReviewRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(repository: SettingsRepositoryImpl): SettingsRepository
}
