package com.reviewhub.app

import com.reviewhub.data.drafts.DemoDraftReplyClient
import com.reviewhub.data.drafts.HttpDraftReplyClient
import com.reviewhub.domain.repository.DraftReplyClient
import com.reviewhub.domain.repository.DraftReplyConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * App-level wiring for the AI drafting function. When DRAFT_REPLY_URL is empty the demo
 * client is used; once Firebase Auth/App Check are configured, [AppDraftReplyConfig] can
 * return real tokens from those SDKs.
 */
@Module
@InstallIn(SingletonComponent::class)
object DraftReplyModule {
    @Provides
    @Singleton
    fun provideDraftReplyConfig(): DraftReplyConfig = AppDraftReplyConfig()

    @Provides
    @Singleton
    fun provideDraftReplyClient(config: DraftReplyConfig): DraftReplyClient =
        if (config.endpoint.isNullOrBlank()) {
            DemoDraftReplyClient()
        } else {
            HttpDraftReplyClient(config)
        }
}

class AppDraftReplyConfig : DraftReplyConfig {
    override val endpoint: String? = BuildConfig.DRAFT_REPLY_URL.takeIf { it.isNotBlank() }

    override suspend fun idToken(): String? = null

    override suspend fun appCheckToken(): String? = null
}
