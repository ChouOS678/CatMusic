package com.example.catmusic.app

import com.example.catmusic.data.repository.DefaultMusicRepository
import com.example.catmusic.domain.repository.MusicRepository
import com.example.catmusic.net.ApiClient

object AppGraph {
    val musicRepository: MusicRepository by lazy {
        DefaultMusicRepository(ApiClient.service)
    }
}

