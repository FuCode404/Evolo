package com.evolo.app.di

import com.evolo.app.data.ai.AiClient
import com.evolo.app.data.ai.AiHttpClient
import com.evolo.app.data.ai.AndroidSecretStore
import com.evolo.app.data.ai.SecretStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {
    @Binds
    @Singleton
    abstract fun bindAiClient(client: AiHttpClient): AiClient

    @Binds
    @Singleton
    abstract fun bindSecretStore(store: AndroidSecretStore): SecretStore
}
