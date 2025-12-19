package com.example.catmusic.ui.home

import com.example.catmusic.domain.model.Album
import com.example.catmusic.domain.model.Slider

data class HomeUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val sliders: List<Slider> = emptyList(),
    val albums: List<Album> = emptyList(),
)

