package com.example.catmusic.bean

class LyricResponse {
    var code: Int = 0
    var result: Result? = null

    class Result {
        var lyric: String? = null
    }
}

