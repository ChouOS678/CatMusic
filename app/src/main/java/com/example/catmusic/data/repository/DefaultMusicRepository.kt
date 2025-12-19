package com.example.catmusic.data.repository

import com.example.catmusic.data.remote.dto.AlbumDto
import com.example.catmusic.data.remote.dto.LyricDto
import com.example.catmusic.data.remote.dto.RecommendDto
import com.example.catmusic.data.remote.dto.SongUrlsDto
import com.example.catmusic.domain.model.Album
import com.example.catmusic.domain.model.Lyrics
import com.example.catmusic.domain.model.RecommendFeed
import com.example.catmusic.domain.model.Slider
import com.example.catmusic.domain.model.Song
import com.example.catmusic.domain.repository.MusicRepository
import com.example.catmusic.net.ApiService
import kotlinx.coroutines.delay
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultMusicRepository @Inject constructor(
    private val apiService: ApiService,
) : MusicRepository {
    override suspend fun getRecommendFeed(): RecommendFeed {
        val dto = callWithRetry { apiService.getRecommend() }
        requireSuccess(dto.code, "getRecommend")

        val result = dto.result ?: throw ApiException("getRecommend: missing result")
        val sliders = result.sliders.orEmpty()
            .filterNotNull()
            .map { Slider(id = it.id.orEmpty(), picUrl = it.pic.orEmpty(), link = it.link.orEmpty()) }

        val albums = result.albums.orEmpty()
            .filterNotNull()
            .map {
                Album(
                    id = it.id ?: 0L,
                    username = it.username.orEmpty(),
                    title = it.title.orEmpty(),
                    picUrl = it.pic.orEmpty(),
                )
            }

        return RecommendFeed(sliders = sliders, albums = albums)
    }

    override suspend fun getAlbumSongs(albumId: Long): List<Song> {
        val dto = callWithRetry { apiService.getAlbum(albumId) }
        requireSuccess(dto.code, "getAlbum")

        val songs = dto.result?.songs.orEmpty().filterNotNull()
        return songs.map { it.toDomain() }
    }

    override suspend fun getSongUrls(mids: List<String>): Map<String, String> {
        if (mids.isEmpty()) return emptyMap()
        
        val results = mutableMapOf<String, String>()
        // Batch requests to prevent HTTP 414 URI Too Long
        mids.chunked(50).forEach { batch ->
            try {
                val dto = callWithRetry { apiService.getSongsUrl(batch) }
                if (dto.code == 0) {
                    val map = dto.result?.map.orEmpty()
                    map.forEach { (mid, url) ->
                        if (!url.isNullOrBlank()) {
                            results[mid] = url
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                // Continue with other batches even if one fails
            }
        }
        return results
    }

    override suspend fun getLyrics(mid: String): Lyrics {
        val dto = callWithRetry { apiService.getLyric(mid) }
        requireSuccess(dto.code, "getLyric")
        val raw = dto.result?.lyric.orEmpty()
        return Lyrics(raw = raw)
    }

    private fun AlbumDto.SongDto.toDomain(): Song {
        return Song(
            id = id ?: 0,
            mid = mid.orEmpty(),
            name = name.orEmpty(),
            singer = singer.orEmpty(),
            url = url.orEmpty(),
            durationSeconds = duration ?: 0,
            picUrl = pic.orEmpty(),
            album = album.orEmpty(),
        )
    }

    private fun requireSuccess(code: Int, api: String) {
        if (code != 0) throw ApiException("$api: error code=$code")
    }

    private suspend fun <T> callWithRetry(
        maxAttempts: Int = 3,
        initialDelayMs: Long = 300L,
        maxDelayMs: Long = 2_000L,
        block: suspend () -> T,
    ): T {
        var delayMs = initialDelayMs
        var lastError: Throwable? = null
        repeat(maxAttempts) { attempt ->
            try {
                return block()
            } catch (t: Throwable) {
                lastError = t
                val retriable = t is IOException
                val isLast = attempt == maxAttempts - 1
                if (!retriable || isLast) throw t
                delay(delayMs)
                delayMs = (delayMs * 2).coerceAtMost(maxDelayMs)
            }
        }
        throw lastError ?: IllegalStateException("callWithRetry: unreachable")
    }

    class ApiException(message: String) : RuntimeException(message)
}
