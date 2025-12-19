package com.example.catmusic.domain.playback

import com.example.catmusic.domain.model.Song

data class PlaybackState(
    val queue: List<Song> = emptyList(),
    val history: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playMode: PlayMode = PlayMode.SEQUENCE,
) {
    val currentSong: Song?
        get() = queue.getOrNull(currentIndex)
}

enum class PlayMode {
    SEQUENCE, // Order
    SHUFFLE,  // Random
    SINGLE,   // Single Loop
}
