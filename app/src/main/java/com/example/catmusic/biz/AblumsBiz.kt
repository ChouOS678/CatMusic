package com.example.catmusic.biz

import com.example.catmusic.bean.Ablums
import com.example.catmusic.net.ApiClient.service
import com.example.catmusic.net.CommonCallback

class AblumsBiz {
    fun getAblums(ablumsId: Long, callback: CommonCallback<Ablums?>) {
        service!!.getAlbum(ablumsId).enqueue(callback)
    }
}
