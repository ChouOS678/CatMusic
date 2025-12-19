package com.example.catmusic.biz

import com.example.catmusic.bean.SongUrlsResponse
import com.example.catmusic.net.ApiClient.service
import com.example.catmusic.net.CommonCallback

class SongUrlsBiz {
    fun getSongUrls(mids: MutableList<String?>?, callback: CommonCallback<SongUrlsResponse?>) {
        service!!.getSongsUrl(mids).enqueue(callback)
    }
}
