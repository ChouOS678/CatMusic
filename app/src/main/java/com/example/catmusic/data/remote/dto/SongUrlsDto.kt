package com.example.catmusic.data.remote.dto

data class SongUrlsDto(
    val code: Int = -1,
    val result: ResultDto? = null,
) {
    data class ResultDto(
        val map: Map<String, String?>? = null,
    )
}

