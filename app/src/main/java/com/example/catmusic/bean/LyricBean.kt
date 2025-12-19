package com.example.catmusic.bean

// 一行歌词bean
class LyricBean(var startPoint: Int, var lyric: String?) {
    override fun toString(): String {
        return "LyricBean{" +
                "startPoint=" + startPoint +
                ", lyric='" + lyric + '\'' +
                '}'
    }
}
