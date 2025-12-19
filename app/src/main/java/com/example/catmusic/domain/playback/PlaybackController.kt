package com.example.catmusic.domain.playback

import com.example.catmusic.domain.model.Song
import kotlinx.coroutines.flow.StateFlow

interface PlaybackController {
    val state: StateFlow<PlaybackState>

    suspend fun setQueueAndPlay(queue: List<Song>, startIndex: Int)
    fun playPause()
    fun next()
    fun previous()
    fun seekTo(positionMs: Long)
    fun togglePlayMode()
    fun play(songId: Int)
    fun remove(index: Int)
}
