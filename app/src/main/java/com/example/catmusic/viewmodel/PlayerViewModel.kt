package com.example.catmusic.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.catmusic.arch.Resource
import com.example.catmusic.bean.LyricResponse
import com.example.catmusic.data.MusicRepository
import com.example.catmusic.net.CommonCallback

class PlayerViewModel : ViewModel() {
    private val repository = MusicRepository()
    private val lyric = MutableLiveData<Resource<LyricResponse?>?>()

    fun getLyric(): LiveData<Resource<LyricResponse?>?> {
        return lyric
    }

    fun loadLyric(mid: String?) {
        lyric.setValue(Resource.Companion.loading<LyricResponse?>())
        repository.getLyric(mid).enqueue(object : CommonCallback<LyricResponse?>() {
            override fun onError(e: Exception?) {
                lyric.postValue(Resource.Companion.error<LyricResponse?>(e))
            }

            override fun onSuccess(response: LyricResponse?) {
                lyric.postValue(Resource.Companion.success<LyricResponse?>(response))
            }
        })
    }
}

