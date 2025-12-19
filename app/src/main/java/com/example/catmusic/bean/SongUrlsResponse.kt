package com.example.catmusic.bean

class SongUrlsResponse {
    var code: Int = 0
    var result: Result? = null

    class Result {
        var map: MutableMap<String?, String?>? = null
    }
}

