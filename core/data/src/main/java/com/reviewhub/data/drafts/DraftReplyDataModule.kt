package com.reviewhub.data.drafts

import com.reviewhub.domain.repository.ReplyTemplateRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DraftReplyDataModule {
    @Binds
    @Singleton
    abstract fun bindReplyTemplateRepository(store: ReplyTemplateStore): ReplyTemplateRepository
}
