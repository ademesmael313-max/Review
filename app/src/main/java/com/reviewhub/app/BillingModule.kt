package com.reviewhub.app

import com.reviewhub.data.billing.DemoAlertsRepository
import com.reviewhub.data.billing.DemoBillingProvider
import com.reviewhub.data.billing.HttpAlertsRepository
import com.reviewhub.data.billing.PlayBillingProvider
import com.reviewhub.domain.repository.AlertsRepository
import com.reviewhub.data.crash.CrashReporter
import com.reviewhub.data.crash.FirebaseCrashReporter
import com.reviewhub.data.crash.NoOpCrashReporter
import com.reviewhub.domain.repository.BillingProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Picks the billing and alerts backends. Both default to the demo implementations so the
 * app runs without Play Billing or a Firebase project configured.
 */
@Module
@InstallIn(SingletonComponent::class)
object BillingModule {
    @Provides
    @Singleton
    fun provideBillingProvider(
        demo: DemoBillingProvider,
        play: PlayBillingProvider,
    ): BillingProvider = if (BuildConfig.BILLING_ENABLED) play else demo

    @Provides
    @Singleton
    fun provideCrashReporter(): CrashReporter =
        if (BuildConfig.FIREBASE_ENABLED) FirebaseCrashReporter() else NoOpCrashReporter()

    @Provides
    @Singleton
    fun provideAlertsRepository(
        demo: DemoAlertsRepository,
        http: HttpAlertsRepository,
    ): AlertsRepository = if (BuildConfig.FIREBASE_ENABLED) http else demo
}
