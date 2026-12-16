package com.musicdaw.di

import android.content.Context
import com.musicdaw.audio.AudioEngine
import com.musicdaw.data.entity.AppDatabase
import com.musicdaw.data.repository.ProjectRepository
import com.musicdaw.domain.repository.ProjectRepository as DomainProjectRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@dagger.hilt.android.qualifiers.ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getInstance(context)
    }

    @Provides
    @Singleton
    fun provideProjectRepository(
        database: AppDatabase,
        @dagger.hilt.android.qualifiers.ApplicationContext context: Context
    ): DomainProjectRepository {
        return ProjectRepository(database, context)
    }

    @Provides
    @Singleton
    fun provideAudioEngine(@dagger.hilt.android.qualifiers.ApplicationContext context: Context): AudioEngine {
        return AudioEngine(context)
    }
}