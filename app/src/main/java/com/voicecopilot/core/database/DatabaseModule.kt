package com.voicecopilot.core.database

import android.content.Context
import androidx.room.Room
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
    fun provideDatabase(@ApplicationContext context: Context): CopilotDatabase =
        Room.databaseBuilder(context, CopilotDatabase::class.java, "copilot.db")
            .fallbackToDestructiveMigration() // prototype: wipe on schema change
            .build()

    @Provides
    fun provideSessionDao(db: CopilotDatabase): SessionDao = db.sessionDao()

    @Provides
    fun provideUtteranceDao(db: CopilotDatabase): UtteranceDao = db.utteranceDao()

    @Provides
    fun provideFactDao(db: CopilotDatabase): FactDao = db.factDao()
}
