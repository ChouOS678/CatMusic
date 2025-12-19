package com.example.catmusic.data

import com.example.catmusic.bean.Ablums
import com.example.catmusic.bean.LyricResponse
import com.example.catmusic.bean.Recommend
import com.example.catmusic.bean.SongUrlsResponse
import com.example.catmusic.net.ApiClient.service
import com.example.catmusic.net.ApiService
import retrofit2.Call

class MusicRepository @JvmOverloads constructor(private val apiService: ApiService = service) {
    val recommend: Call<Recommend?>?
        get() = apiService.getRecommend()

    fun getAlbum(albumId: Long): Call<Ablums?>? {
        return apiService.getAlbum(albumId)
    }

    fun getLyric(mid: String?): Call<LyricResponse?>? {
        return apiService.getLyric(mid)
    }

    fun getSongsUrl(mids: MutableList<String?>?): Call<SongUrlsResponse?>? {
        return apiService.getSongsUrl(mids)
    }
}
