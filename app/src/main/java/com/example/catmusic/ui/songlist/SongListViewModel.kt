package com.example.catmusic.ui.songlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.catmusic.bean.LyricBean
import com.example.catmusic.domain.repository.MusicRepository
import com.example.catmusic.domain.playback.PlaybackController
import com.example.catmusic.utils.LyricsParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SongListViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val playbackController: PlaybackController,
) : ViewModel() {

    private val _state = MutableStateFlow(SongListUiState())
    val state: StateFlow<SongListUiState> = _state.asStateFlow()

    private var currentMid: String? = null
    private var currentLyrics: List<LyricBean> = emptyList()

    init {
        viewModelScope.launch {
            playbackController.state.collect { playbackState ->
                val song = playbackState.currentSong
                val mid = song?.mid.orEmpty()
                if (mid.isBlank()) {
                    _state.update { it.copy(nowPlayingSongId = null, nowPlayingTitle = "", nowPlayingLyricLine = "") }
                    return@collect
                }

                if (mid != currentMid) {
                    currentMid = mid
                    currentLyrics = runCatching { LyricsParser.parse(repository.getLyrics(mid).raw) }
                        .getOrDefault(emptyList())
                }

                val line = LyricsParser.currentLine(currentLyrics, playbackState.positionMs).orEmpty()
                _state.update {
                    it.copy(
                        nowPlayingSongId = song?.id,
                        nowPlayingTitle = song?.name.orEmpty(),
                        nowPlayingLyricLine = line,
                    )
                }
            }
        }
    }

    fun load(albumId: Long, albumTitle: String, albumPicUrl: String) {
        _state.update { it.copy(isLoading = true, error = null, albumId = albumId, albumTitle = albumTitle, albumPicUrl = albumPicUrl) }
        viewModelScope.launch {
            runCatching { repository.getAlbumSongs(albumId) }
                .onSuccess { songs ->
                    val mids = songs.map { it.mid }.filter { it.isNotBlank() }
                    val urls = runCatching { repository.getSongUrls(mids) }.getOrDefault(emptyMap())
                    val merged = songs.map { song ->
                        val resolved = urls[song.mid]
                        if (resolved.isNullOrBlank()) song else song.copy(url = resolved)
                    }

                    _state.update { it.copy(isLoading = false, songs = merged) }
                }
                .onFailure { throwable ->
                    _state.update { it.copy(isLoading = false, error = throwable.message ?: throwable.javaClass.simpleName) }
                }
        }
    }

    fun playSong(index: Int) {
        val songs = _state.value.songs
        if (songs.isEmpty()) return
        val safeIndex = index.coerceIn(0, songs.lastIndex)
        viewModelScope.launch {
            playbackController.setQueueAndPlay(queue = songs, startIndex = safeIndex)
        }
    }
}
