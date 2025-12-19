package com.example.catmusic.net

import com.example.catmusic.data.remote.dto.AlbumDto
import com.example.catmusic.data.remote.dto.LyricDto
import com.example.catmusic.data.remote.dto.RecommendDto
import com.example.catmusic.data.remote.dto.SongUrlsDto
import retrofit2.http.GET
import retrofit2.http.Query

interface ApiService {
    @GET("api/getRecommend")
    suspend fun getRecommend(): RecommendDto

    @GET("api/getAlbum")
    suspend fun getAlbum(@Query("id") albumId: Long): AlbumDto

    @GET("api/getLyric")
    suspend fun getLyric(@Query("mid") mid: String): LyricDto

    @GET("api/getSongsUrl")
    suspend fun getSongsUrl(@Query("mid[]") mids: List<String>): SongUrlsDto
}
