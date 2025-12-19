package com.example.catmusic.playback

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.catmusic.domain.model.Song
import com.example.catmusic.domain.playback.PlaybackController
import com.example.catmusic.domain.playback.PlaybackState
import com.example.catmusic.domain.playback.PlayMode
import com.example.catmusic.domain.repository.MusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackControllerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MusicRepository,
) : PlaybackController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var lastKnownIndex: Int = -1
    private var lastRetryMid: String? = null
    private var lastRetryElapsedMs: Long = 0L

    init {
        scope.launch {
            startProgressLoop()
        }
    }

    override suspend fun setQueueAndPlay(queue: List<Song>, startIndex: Int) {
        if (queue.isEmpty()) return
        val ctl = ensureController()

        val resolved = resolvePlayableQueue(queue, startIndex)
        val resolvedQueue = resolved.queue
        if (resolvedQueue.isEmpty()) return
        val resolvedStartIndex = resolved.startIndex.coerceIn(0, resolvedQueue.lastIndex)

        val items = resolvedQueue.map { it.toMediaItem() }
        ctl.setMediaItems(items, resolvedStartIndex, 0L)
        applyPlayMode(ctl, _state.value.playMode)
        ctl.prepare()
        ctl.play()

        _state.value = _state.value.copy(
            queue = resolvedQueue,
            currentIndex = resolvedStartIndex,
        )
        lastKnownIndex = resolvedStartIndex
    }

    override fun playPause() {
        scope.launch {
            runCatching { ensureController() }
                .onSuccess { ctl ->
                    if (ctl.isPlaying) ctl.pause() else ctl.play()
                }
        }
    }

    override fun next() {
        scope.launch {
            runCatching { ensureController() }
                .onSuccess { 
                    if (it.hasNextMediaItem()) it.seekToNextMediaItem() 
                }
        }
    }

    override fun previous() {
        scope.launch {
            runCatching { ensureController() }
                .onSuccess { 
                    if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem()
                }
        }
    }

    override fun seekTo(positionMs: Long) {
        scope.launch {
            runCatching { ensureController() }
                .onSuccess { it.seekTo(positionMs) }
        }
    }

    override fun togglePlayMode() {
        scope.launch {
            val ctl = ensureController()
            val currentMode = _state.value.playMode
            val newMode = when (currentMode) {
                PlayMode.SEQUENCE -> PlayMode.SHUFFLE
                PlayMode.SHUFFLE -> PlayMode.SINGLE
                PlayMode.SINGLE -> PlayMode.SEQUENCE
            }

            applyPlayMode(ctl, newMode)
            _state.value = _state.value.copy(playMode = newMode)
        }
    }

    override fun play(songId: Int) {
        scope.launch {
            val ctl = ensureController()
            val index = _state.value.queue.indexOfFirst { it.id == songId }
            if (index != -1) {
                ctl.seekToDefaultPosition(index)
                ctl.play()
            }
        }
    }

    private suspend fun ensureController(): MediaController {
        controller?.let { return it }

        ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))

        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val ctl = withContext(Dispatchers.IO) { future.get() }
        controller = ctl

        ctl.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(isPlaying = isPlaying)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val previousIndex = lastKnownIndex.takeIf { it >= 0 } ?: _state.value.currentIndex
                val previousSong = _state.value.queue.getOrNull(previousIndex)
                val newIndex = ctl.currentMediaItemIndex
                val history = if (previousSong == null) {
                    _state.value.history
                } else {
                    buildList {
                        add(previousSong)
                        _state.value.history
                            .asSequence()
                            .filterNot { it.id == previousSong.id }
                            .take(100)
                            .forEach { add(it) }
                    }
                }

                lastKnownIndex = newIndex
                _state.value = _state.value.copy(currentIndex = newIndex, history = history)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.value = _state.value.copy(durationMs = ctl.duration.coerceAtLeast(0L))
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                super.onPlayerError(error)
                error.printStackTrace()

                val index = ctl.currentMediaItemIndex
                val song = _state.value.queue.getOrNull(index) ?: return
                val mid = song.mid
                if (mid.isBlank()) return

                val now = SystemClock.elapsedRealtime()
                val isRapidRepeat = lastRetryMid == mid && (now - lastRetryElapsedMs) < 8_000L
                lastRetryMid = mid
                lastRetryElapsedMs = now

                scope.launch {
                    if (!isRapidRepeat) {
                        val refreshed = runCatching { repository.getSongUrls(listOf(mid))[mid] }.getOrNull()
                        val normalized = refreshed?.let(::normalizeUrl).orEmpty()
                        if (normalized.isNotBlank()) {
                            val updated = song.copy(url = normalized)
                            val newQueue = _state.value.queue.toMutableList()
                            if (index in newQueue.indices) {
                                newQueue[index] = updated
                                _state.value = _state.value.copy(queue = newQueue)
                            }
                            runCatching {
                                ctl.replaceMediaItem(index, updated.toMediaItem())
                                ctl.prepare()
                                ctl.play()
                            }
                            return@launch
                        }
                    }

                    // Fallback: skip to next item to keep playback moving.
                    runCatching {
                        if (ctl.hasNextMediaItem()) ctl.seekToNextMediaItem() else ctl.seekToDefaultPosition(0)
                        ctl.play()
                    }
                }
            }
        })

        _state.value = _state.value.copy(
            isPlaying = ctl.isPlaying,
            currentIndex = ctl.currentMediaItemIndex,
            durationMs = ctl.duration.coerceAtLeast(0L)
        )
        lastKnownIndex = ctl.currentMediaItemIndex

        return ctl
    }

    private fun startProgressLoop() {
        scope.launch {
            while (isActive) {
                val ctl = controller
                if (ctl != null) {
                    _state.value = _state.value.copy(
                        positionMs = ctl.currentPosition.coerceAtLeast(0L),
                        durationMs = ctl.duration.coerceAtLeast(0L),
                        currentIndex = ctl.currentMediaItemIndex,
                        isPlaying = ctl.isPlaying,
                    )
                }
                delay(500)
            }
        }
    }

    override fun remove(index: Int) {
        scope.launch {
            val ctl = ensureController()
            val currentQueue = _state.value.queue.toMutableList()
            if (index in currentQueue.indices) {
                ctl.removeMediaItem(index)
                currentQueue.removeAt(index)
                // If we removed the currently playing item, the controller handles skipping.
                // We just need to sync the state.
                // However, since we listener updates state, we might just need to update our local truth?
                // But let's trust the listener to update queue... wait, MediaController listeners don't give us the full queue easily without querying.
                // Let's rely on internal state update or refetch?
                // Actually Media3 controller handles queue. We should trust it.
                // But our state.queue comes from where? 
                // helper: We manually set it in setQueueAndPlay.
                // So we must update our local state copy.
                _state.value = _state.value.copy(queue = currentQueue)
            }
        }
    }

    private fun Song.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(name)
            .setArtist(singer)
            .setArtworkUri(if (picUrl.isBlank()) null else android.net.Uri.parse(picUrl))
            .build()
        return MediaItem.Builder()
            .setUri(url)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun applyPlayMode(ctl: MediaController, mode: PlayMode) {
        when (mode) {
            PlayMode.SEQUENCE -> {
                ctl.shuffleModeEnabled = false
                ctl.repeatMode = Player.REPEAT_MODE_OFF
            }
            PlayMode.SHUFFLE -> {
                ctl.shuffleModeEnabled = true
                ctl.repeatMode = Player.REPEAT_MODE_ALL
            }
            PlayMode.SINGLE -> {
                ctl.shuffleModeEnabled = false
                ctl.repeatMode = Player.REPEAT_MODE_ONE
            }
        }
    }

    private data class ResolvedQueue(val queue: List<Song>, val startIndex: Int)

    private suspend fun resolvePlayableQueue(queue: List<Song>, requestedIndex: Int): ResolvedQueue {
        val needsUrl = queue.filter { it.url.isBlank() && it.mid.isNotBlank() }
        val urlMap = if (needsUrl.isEmpty()) {
            emptyMap()
        } else {
            runCatching { repository.getSongUrls(needsUrl.map { it.mid }) }.getOrDefault(emptyMap())
        }

        val playable = ArrayList<Song>(queue.size)
        var start: Int? = null
        queue.forEachIndexed { index, song ->
            val resolved = if (song.url.isBlank()) urlMap[song.mid] else song.url
            val normalized = resolved?.let(::normalizeUrl).orEmpty()
            if (normalized.isBlank()) return@forEachIndexed

            val updated = if (song.url == normalized) song else song.copy(url = normalized)
            playable.add(updated)
            if (start == null && index >= requestedIndex) start = playable.lastIndex
        }
        return ResolvedQueue(queue = playable, startIndex = start ?: 0)
    }

    private fun normalizeUrl(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            else -> "https://$trimmed"
        }
    }
}
