package com.example.catmusic.biz

import com.example.catmusic.bean.Recommend
import com.example.catmusic.net.ApiClient.service
import com.example.catmusic.net.CommonCallback

class RecommendBiz {
    fun getRecommend(callback: CommonCallback<Recommend?>) {
        service!!.getRecommend().enqueue(callback)
    }
}
