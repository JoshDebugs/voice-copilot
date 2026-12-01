package com.voicecopilot.di

import com.voicecopilot.data.memory.RoomMemoryRepository
import com.voicecopilot.domain.llm.LlmProvider
import com.voicecopilot.domain.memory.MemoryRepository
import com.voicecopilot.domain.speaker.SpeakerIdentifier
import com.voicecopilot.domain.stt.SttProvider
import com.voicecopilot.llm.RoutingLlmProvider
import com.voicecopilot.speaker.FirstSpeakerIdentifier
import com.voicecopilot.speech.RoutingSttProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    /** Bind the routing engine as the app-wide [SttProvider]. */
    @Binds
    @Singleton
    abstract fun bindSttProvider(impl: RoutingSttProvider): SttProvider

    @Binds
    @Singleton
    abstract fun bindSpeakerIdentifier(impl: FirstSpeakerIdentifier): SpeakerIdentifier

    @Binds
    @Singleton
    abstract fun bindLlmProvider(impl: RoutingLlmProvider): LlmProvider

    @Binds
    @Singleton
    abstract fun bindMemoryRepository(impl: RoomMemoryRepository): MemoryRepository

    companion object {
        @Provides
        @Singleton
        fun provideOkHttpClient(): OkHttpClient =
            OkHttpClient.Builder()
                // Keep the streaming socket alive across brief silences.
                .pingInterval(15, TimeUnit.SECONDS)
                .build()
    }
}
