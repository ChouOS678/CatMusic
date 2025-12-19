package com.example.catmusic.bean

import java.io.Serializable

class Ablums : Serializable {
    var code: Int? = null
    var result: Result? = null

    class Result {
        var songs: MutableList<Songs?>? = null
    }

    class Songs : Serializable {
        var id: Int? = null
        var mid: String? = null
        var name: String? = null
        var singer: String? = null
        var url: String? = null
        var duration: Int? = null
        var pic: String? = null
        var album: String? = null
    }
}
