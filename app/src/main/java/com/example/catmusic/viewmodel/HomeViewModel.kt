package com.example.catmusic.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.catmusic.arch.Resource
import com.example.catmusic.bean.Recommend
import com.example.catmusic.data.MusicRepository
import com.example.catmusic.net.CommonCallback

class HomeViewModel : ViewModel() {
    private val repository = MusicRepository()
    private val recommend = MutableLiveData<Resource<Recommend?>?>()

    fun getRecommend(): LiveData<Resource<Recommend?>?> {
        return recommend
    }

    fun loadRecommend() {
        recommend.setValue(Resource.Companion.loading<Recommend?>())
        repository.getRecommend().enqueue(object : CommonCallback<Recommend?>() {
            override fun onError(e: Exception?) {
                recommend.postValue(Resource.Companion.error<Recommend?>(e))
            }

            override fun onSuccess(response: Recommend?) {
                recommend.postValue(Resource.Companion.success<Recommend?>(response))
            }
        })
    }
}

