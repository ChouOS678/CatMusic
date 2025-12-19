package com.example.catmusic.bean

class Recommend {
    var code: Int = 0
    var result: Result? = null

    class Result {
        var sliders: MutableList<Sliders?>? = null
        var albums: MutableList<Albums?>? = null

        class Sliders {
            var id: String? = null
            var pic: String? = null
            var link: String? = null
        }

        class Albums {
            var id: Long = 0
            var username: String? = null
            var title: String? = null
            var pic: String? = null
        }
    }
}
