package com.example.catmusic.ui.songlist

import com.example.catmusic.domain.model.Song

data class SongListUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val albumId: Long = 0L,
    val albumTitle: String = "",
    val albumPicUrl: String = "",
    val songs: List<Song> = emptyList(),
    val nowPlayingSongId: Int? = null,
    val nowPlayingTitle: String = "",
    val nowPlayingLyricLine: String = "",
)
