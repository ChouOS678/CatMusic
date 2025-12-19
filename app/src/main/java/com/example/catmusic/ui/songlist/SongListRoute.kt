package com.example.catmusic.ui.songlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage

@Composable
fun SongListRoute(
    albumId: Long,
    albumTitle: String,
    albumPicUrl: String,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    viewModel: SongListViewModel = hiltViewModel(),
) {
    LaunchedEffect(albumId, albumTitle, albumPicUrl) {
        viewModel.load(albumId = albumId, albumTitle = albumTitle, albumPicUrl = albumPicUrl)
    }
    val state by viewModel.state.collectAsState()
    SongListScreen(
        state = state,
        onBack = onBack,
        onSongClick = {
            viewModel.playSong(it)
            onOpenPlayer()
        },
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun SongListScreen(
    state: SongListUiState,
    onBack: () -> Unit,
    onSongClick: (Int) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.albumTitle.ifBlank { "歌单" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            state.error != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(text = "加载失败，请检查网络：${state.error}")
                }
            }
            else -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row {
                            if (state.albumPicUrl.isNotBlank()) {
                                AsyncImage(
                                    model = state.albumPicUrl,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .aspectRatio(1f),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = state.albumTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.nowPlayingTitle.isNotBlank()) {
                                    Text(
                                        text = "正在播放：${state.nowPlayingTitle}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (state.nowPlayingLyricLine.isNotBlank()) {
                                        Text(
                                            text = state.nowPlayingLyricLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.Gray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                items(state.songs.indices.toList()) { index ->
                    val song = state.songs[index]
                    val isPlaying = state.nowPlayingSongId != null && song.id == state.nowPlayingSongId
                    val suffix = if (song.url.isBlank()) "（待解析）" else ""

                    val titleStyle = SpanStyle(
                        fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val chipStyle = SpanStyle(
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = Color(0xFF888888),
                        background = Color(0xFFF5F5F5),
                    )
                    val text = buildAnnotatedString {
                        withStyle(titleStyle) { append(song.name) }
                        append("  ")
                        withStyle(chipStyle) { append("\u00A0${song.singer}$suffix\u00A0") }
                    }
                    Text(
                        text = text,
                        modifier = Modifier
                            .clickable { onSongClick(index) }
                            .padding(8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            }
        }
    }
}
