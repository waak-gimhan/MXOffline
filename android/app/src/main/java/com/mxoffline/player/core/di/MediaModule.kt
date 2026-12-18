package com.mxoffline.player.core.di

import com.mxoffline.player.core.media.AndroidVideoMetadataExtractor
import com.mxoffline.player.core.media.VideoMetadataExtractor
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaModule {

    @Binds
    @Singleton
    abstract fun bindVideoMetadataExtractor(
        impl: AndroidVideoMetadataExtractor,
    ): VideoMetadataExtractor
}
