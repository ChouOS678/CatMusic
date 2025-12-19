package com.example.catmusic.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.catmusic.bean.LyricBean
import com.example.catmusic.domain.playback.PlaybackController
import com.example.catmusic.domain.playback.PlaybackState
import com.example.catmusic.domain.repository.MusicRepository
import com.example.catmusic.utils.LyricsParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import com.example.catmusic.domain.model.Song
import java.util.LinkedHashMap
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackController: PlaybackController,
    private val musicRepository: MusicRepository,
) : ViewModel() {
    val state: StateFlow<PlaybackState> = playbackController.state

    private val _lyrics = MutableLiveData<List<LyricBean>>()
    val lyrics: LiveData<List<LyricBean>> = _lyrics

    private var currentMid: String? = null

    private val lyricsCacheMaxSize = 50
    private val lyricsCache = LinkedHashMap<String, List<LyricBean>>(lyricsCacheMaxSize, 0.75f, true)

    init {
        viewModelScope.launch {
            state.collect { playbackState ->
                val mid = playbackState.currentSong?.mid
                if (mid != null && mid != currentMid) {
                    currentMid = mid
                    loadLyrics(mid)
                }
            }
        }
    }

    private suspend fun loadLyrics(mid: String) {
        val cached = synchronized(lyricsCache) { lyricsCache[mid] }
        if (cached != null) {
            _lyrics.value = cached
            return
        }
        try {
            val lyricsData = musicRepository.getLyrics(mid)
            val parsed = LyricsParser.parse(lyricsData.raw)
            synchronized(lyricsCache) {
                lyricsCache[mid] = parsed
                if (lyricsCache.size > lyricsCacheMaxSize) {
                    val it = lyricsCache.entries.iterator()
                    if (it.hasNext()) {
                        it.next()
                        it.remove()
                    }
                }
            }
            _lyrics.value = parsed
        } catch (e: Exception) {
            e.printStackTrace()
            _lyrics.value = emptyList()
        }
    }

    fun playPause() = playbackController.playPause()
    fun next() = playbackController.next()
    fun previous() = playbackController.previous()
    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun togglePlayMode() = playbackController.togglePlayMode()
    fun play(songId: Int) = playbackController.play(songId)
    fun remove(index: Int) = playbackController.remove(index)

    fun setQueueAndPlay(queue: List<Song>, startIndex: Int) {
        viewModelScope.launch {
            playbackController.setQueueAndPlay(queue = queue, startIndex = startIndex)
        }
    }
}
