package com.example.catmusic.domain.model

data class Song(
    val id: Int,
    val mid: String,
    val name: String,
    val singer: String,
    val url: String,
    val durationSeconds: Int,
    val picUrl: String,
    val album: String,
)
