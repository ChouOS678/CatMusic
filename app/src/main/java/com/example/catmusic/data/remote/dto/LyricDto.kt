package com.example.catmusic.data.remote.dto

data class LyricDto(
    val code: Int = -1,
    val result: ResultDto? = null,
) {
    data class ResultDto(
        val lyric: String? = null,
    )
}

