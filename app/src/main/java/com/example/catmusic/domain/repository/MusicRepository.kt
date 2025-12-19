package com.example.catmusic.domain.repository

import com.example.catmusic.domain.model.Lyrics
import com.example.catmusic.domain.model.RecommendFeed
import com.example.catmusic.domain.model.Song

interface MusicRepository {
    suspend fun getRecommendFeed(): RecommendFeed
    suspend fun getAlbumSongs(albumId: Long): List<Song>
    suspend fun getSongUrls(mids: List<String>): Map<String, String>
    suspend fun getLyrics(mid: String): Lyrics
}

