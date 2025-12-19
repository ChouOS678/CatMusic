package com.example.catmusic.data.remote.dto

data class AlbumDto(
    val code: Int = -1,
    val result: ResultDto? = null,
) {
    data class ResultDto(
        val songs: List<SongDto?>? = null,
    )

    data class SongDto(
        val id: Int? = null,
        val mid: String? = null,
        val name: String? = null,
        val singer: String? = null,
        val url: String? = null,
        val duration: Int? = null,
        val pic: String? = null,
        val album: String? = null,
    )
}

