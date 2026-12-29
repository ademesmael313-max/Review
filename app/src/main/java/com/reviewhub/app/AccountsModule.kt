package com.reviewhub.app

import com.reviewhub.data.account.CallableClient
import com.reviewhub.data.account.DemoAccountRepository
import com.reviewhub.data.account.DemoFacebookRepository
import com.reviewhub.data.account.HttpFacebookRepository
import com.reviewhub.data.account.FunctionsConfig
import com.reviewhub.data.account.GoogleIdTokenProvider
import com.reviewhub.data.account.FirebaseAccountRepository
import com.reviewhub.domain.repository.AccountRepository
import com.reviewhub.domain.repository.FacebookRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Selects the account backend. `FIREBASE_ENABLED` is false until a Firebase project is
 * configured, so the demo repository keeps the app usable offline.
 */
@Module
@InstallIn(SingletonComponent::class)
object AccountsModule {
    @Provides
    @Singleton
    fun provideFunctionsConfig(): FunctionsConfig = FunctionsConfig(BuildConfig.FIREBASE_PROJECT_ID)

    @Provides
    @Singleton
    fun provideGoogleIdTokenProvider(provider: ActivityGoogleIdTokenProvider): GoogleIdTokenProvider = provider

    @Provides
    @Singleton
    fun provideCallableClient(
        config: FunctionsConfig,
        firebase: FirebaseAccountRepository,
    ): CallableClient = CallableClient(config) { firebase.currentIdToken() }

    @Provides
    @Singleton
    fun provideFacebookRepository(
        demo: DemoFacebookRepository,
        http: HttpFacebookRepository,
    ): FacebookRepository = if (BuildConfig.FIREBASE_ENABLED) http else demo

    @Provides
    @Singleton
    fun provideAccountRepository(
        demo: DemoAccountRepository,
        firebase: FirebaseAccountRepository,
    ): AccountRepository = if (BuildConfig.FIREBASE_ENABLED) firebase else demo
}
