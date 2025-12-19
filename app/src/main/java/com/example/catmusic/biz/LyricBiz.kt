package com.example.catmusic.biz

import com.example.catmusic.bean.LyricResponse
import com.example.catmusic.net.ApiClient.service
import com.example.catmusic.net.CommonCallback

class LyricBiz {
    fun getLyric(mid: String?, callback: CommonCallback<LyricResponse?>) {
        service!!.getLyric(mid).enqueue(callback)
    }
}
