package com.example.catmusic.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.catmusic.arch.Resource
import com.example.catmusic.bean.Ablums
import com.example.catmusic.bean.SongUrlsResponse
import com.example.catmusic.data.MusicRepository
import com.example.catmusic.net.CommonCallback

class SongListViewModel : ViewModel() {
    private val repository = MusicRepository()

    private val album = MutableLiveData<Resource<Ablums?>?>()
    private val songUrls = MutableLiveData<Resource<SongUrlsResponse?>?>()

    fun getAlbum(): LiveData<Resource<Ablums?>?> {
        return album
    }

    fun getSongUrls(): LiveData<Resource<SongUrlsResponse?>?> {
        return songUrls
    }

    fun loadAlbum(albumId: Long) {
        album.setValue(Resource.Companion.loading<Ablums?>())
        repository.getAlbum(albumId).enqueue(object : CommonCallback<Ablums?>() {
            override fun onError(e: Exception?) {
                album.postValue(Resource.Companion.error<Ablums?>(e))
            }

            override fun onSuccess(response: Ablums?) {
                album.postValue(Resource.Companion.success<Ablums?>(response))
            }
        })
    }

    fun loadSongUrls(mids: MutableList<String?>?) {
        songUrls.setValue(Resource.Companion.loading<SongUrlsResponse?>())
        repository.getSongsUrl(mids).enqueue(object : CommonCallback<SongUrlsResponse?>() {
            override fun onError(e: Exception?) {
                songUrls.postValue(Resource.Companion.error<SongUrlsResponse?>(e))
            }

            override fun onSuccess(response: SongUrlsResponse?) {
                songUrls.postValue(Resource.Companion.success<SongUrlsResponse?>(response))
            }
        })
    }
}

