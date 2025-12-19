package com.example.catmusic.data.remote.dto

data class RecommendDto(
    val code: Int = -1,
    val result: ResultDto? = null,
) {
    data class ResultDto(
        val sliders: List<SliderDto?>? = null,
        val albums: List<AlbumDto?>? = null,
    )

    data class SliderDto(
        val id: String? = null,
        val pic: String? = null,
        val link: String? = null,
    )

    data class AlbumDto(
        val id: Long? = null,
        val username: String? = null,
        val title: String? = null,
        val pic: String? = null,
    )
}

