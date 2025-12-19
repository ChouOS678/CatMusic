package com.example.catmusic.di

import com.example.catmusic.data.repository.DefaultMusicRepository
import com.example.catmusic.domain.repository.MusicRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindMusicRepository(impl: DefaultMusicRepository): MusicRepository
}

