package com.example.catmusic.ui.player

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.catmusic.domain.playback.PlayMode
import com.example.catmusic.domain.model.Song
import com.example.catmusic.utils.LyricsParser
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun PlayerRoute(
    viewModel: PlayerViewModel = hiltViewModel(),
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val lyrics by viewModel.lyrics.observeAsState(initial = emptyList())
    val currentLyricLine = remember(lyrics, state.positionMs) {
        LyricsParser.currentLine(lyrics, state.positionMs).orEmpty()
    }
    val currentLyricIndex = remember(lyrics, state.positionMs) {
        LyricsParser.currentIndex(lyrics, state.positionMs)
    }
    
    PlayerScreen(
        onBack = onBack,
        title = state.currentSong?.name.orEmpty(),
        artist = state.currentSong?.singer.orEmpty(),
        picUrl = state.currentSong?.picUrl.orEmpty(),
        isPlaying = state.isPlaying,
        positionMs = state.positionMs,
        durationMs = state.durationMs,
        lyrics = lyrics,
        currentLyricLine = currentLyricLine,
        currentLyricIndex = currentLyricIndex,
        queue = state.queue,
        history = state.history,
        currentIndex = state.currentIndex,
        onSeek = viewModel::seekTo,
        onPlayPause = viewModel::playPause,
        onNext = viewModel::next,
        onPrevious = viewModel::previous,
        onTogglePlayMode = viewModel::togglePlayMode,
        onPlaySong = viewModel::play,
        onSetQueueAndPlay = viewModel::setQueueAndPlay,
        onRemove = viewModel::remove,
        playMode = state.playMode
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun PlayerScreen(
    onBack: () -> Unit,
    title: String,
    artist: String,
    picUrl: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    lyrics: List<com.example.catmusic.bean.LyricBean>,
    currentLyricLine: String,
    currentLyricIndex: Int,
    queue: List<com.example.catmusic.domain.model.Song>,
    history: List<Song>,
    currentIndex: Int,
    playMode: PlayMode = PlayMode.SEQUENCE,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayMode: () -> Unit,
    onPlaySong: (Int) -> Unit,
    onSetQueueAndPlay: (List<Song>, Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    var showPlaylist by remember { mutableStateOf(false) }
    var playlistTabIndex by remember { mutableIntStateOf(0) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pagerState = rememberPagerState(initialPage = 0) { 2 }
    val configuration = LocalConfiguration.current
    val discSize = remember(configuration) {
        val minSide = minOf(configuration.screenWidthDp, configuration.screenHeightDp).toFloat()
        (minSide * 0.62f).dp.coerceIn(220.dp, 340.dp)
    }
    val isLyricsPage by remember { derivedStateOf { (pagerState.currentPage % 2) == 1 } }
    val scope = rememberCoroutineScope()
    val swipeThresholdPx = with(LocalDensity.current) { 28.dp.toPx() }
    
    if (showPlaylist) {
        ModalBottomSheet(
            onDismissRequest = { showPlaylist = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TabRow(selectedTabIndex = playlistTabIndex) {
                    Tab(
                        selected = playlistTabIndex == 0,
                        onClick = { playlistTabIndex = 0 },
                        text = { Text("当前播放 (${queue.size})") },
                    )
                    Tab(
                        selected = playlistTabIndex == 1,
                        onClick = { playlistTabIndex = 1 },
                        text = { Text("历史播放 (${history.size})") },
                    )
                }

                when (playlistTabIndex) {
                    0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(queue) { index, song ->
                            val isCurrent = index == currentIndex
                            val color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                ) {
                                    Text(
                                        text = song.name,
                                        color = color,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = song.singer,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onPlaySong(song.id)
                                        showPlaylist = false
                                    },
                                ) {
                                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Play")
                                }
                                IconButton(onClick = { onRemove(index) }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove",
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        if (history.isEmpty()) {
                            Text(
                                text = "暂无历史播放记录",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(history) { index, song ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp),
                                        ) {
                                            Text(
                                                text = song.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = song.singer,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onSetQueueAndPlay(history, index)
                                                showPlaylist = false
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Play From History",
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BackgroundLayer(picUrl = picUrl)
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = title.ifBlank { "正在播放" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = Color.White,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        navigationIconContentColor = Color.White,
                        titleContentColor = Color.White,
                    ),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // 3. Vinyl (page 0) / Lyrics (page 1) - swipe left/right
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isLyricsPage) Modifier.weight(1f) else Modifier.height(discSize + 36.dp)),
                ) { page ->
                    when (page) {
                        0 -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Box(
                                modifier = Modifier
                                    .offset(y = (8).dp)
                                    .size(discSize),
                                contentAlignment = Alignment.Center
                            ) {
                                VinylDisc(
                                    picUrl = picUrl,
                                    isPlaying = isPlaying,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Tonearm(
                                    isPlaying = isPlaying,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-8).dp, y = (-18).dp)
                                        .size(84.dp, 128.dp),
                                )
                            }
                        }

                        else -> LyricsDetailPage(
                            lyrics = lyrics,
                            currentLyricIndex = currentLyricIndex,
                            isPlaying = isPlaying,
                            onPlayPause = onPlayPause,
                            onSeek = onSeek,
                        )
                    }
                }

                if (isLyricsPage) return@Column

                Spacer(modifier = Modifier.height(6.dp))

                // 4. Song Info & Controls (hide only the "details" part on lyrics page)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    if (!isLyricsPage) {
                        val swipeToLyricsModifier = Modifier.pointerInput(pagerState.currentPage) {
                            var dragSum = 0f
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, dragAmount ->
                                    dragSum += dragAmount
                                },
                                onDragCancel = { dragSum = 0f },
                                onDragEnd = {
                                    val absDrag = kotlin.math.abs(dragSum)
                                    if (absDrag >= swipeThresholdPx) {
                                        val target = when {
                                            dragSum < 0f -> 1
                                            dragSum > 0f -> 0
                                            else -> pagerState.currentPage
                                        }
                                        scope.launch { pagerState.animateScrollToPage(target) }
                                    }
                                    dragSum = 0f
                                },
                            )
                        }

                        // Info
                        Column(modifier = swipeToLyricsModifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title.ifBlank { "Choose a Song" },
                                        color = Color.White,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = artist.ifBlank { "Unknown Artist" },
                                            color = Color.White.copy(alpha = 0.7f),
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = Color.Transparent,
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Text(
                                                text = "HQ",
                                                color = Color.White.copy(alpha = 0.8f),
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = { /* TODO */ }) {
                                    Icon(
                                        imageVector = Icons.Default.FavoriteBorder,
                                        contentDescription = "Like",
                                        tint = Color.White
                                    )
                                }
                            }

                            if (currentLyricLine.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = currentLyricLine,
                                    color = Color.White.copy(alpha = 0.75f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Action Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val iconTint = Color.White.copy(alpha = 0.7f)
                            Icon(Icons.Default.Share, contentDescription = "Download", tint = iconTint)
                            Icon(Icons.Default.Comment, contentDescription = "Comments", tint = iconTint)
                            Icon(Icons.Default.MoreVert, contentDescription = "More", tint = iconTint)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Leave breathing room between details and the playback bar.
                    Spacer(modifier = Modifier.weight(1f))

                // Progress
                val safeDuration = durationMs.coerceAtLeast(0L)
                val safePosition = positionMs.coerceIn(0L, if (safeDuration == 0L) 0L else safeDuration)
                
                MusicProgressBar(
                    value = if (safeDuration == 0L) 0f else safePosition.toFloat(),
                    valueRange = if (safeDuration == 0L) 0f..1f else 0f..safeDuration.toFloat(),
                    enabled = safeDuration > 0L,
                    onValueChange = { onSeek(it.toLong()) },
                    markerPosition = 0.7f,
                    currentTimeText = formatTime(safePosition),
                    totalTimeText = formatTime(safeDuration),
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Playlist (Queue + History)
                    IconButton(onClick = { showPlaylist = true }) {
                        Icon(
                            imageVector = Icons.Default.QueueMusic,
                            contentDescription = "Playlist",
                            tint = Color.White.copy(alpha = 0.7f)
                        )
                    }

                    IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    // Play/Pause Fab-like
                    Surface(
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier.size(80.dp),
                        onClick = onPlayPause
                    ) {
                       Box(contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.2f),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                           Icon(
                               imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                               contentDescription = if (isPlaying) "Pause" else "Play",
                               tint = Color.White,
                               modifier = Modifier.size(48.dp)
                           )
                       }
                    }

                    IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    // PlayMode (Sequence / Shuffle / Single Loop)
                    IconButton(onClick = onTogglePlayMode) {
                        val icon = when (playMode) {
                            PlayMode.SEQUENCE -> Icons.Default.Repeat
                            PlayMode.SHUFFLE -> Icons.Default.Shuffle
                            PlayMode.SINGLE -> Icons.Default.RepeatOne
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = "Mode",
                            tint = if (playMode == PlayMode.SEQUENCE) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
}

@Composable
private fun BackgroundLayer(picUrl: String) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (picUrl.isNotBlank()) {
            AsyncImage(
                model = picUrl,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .customBlur(50.dp),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.DarkGray)
            )
        }
        // Overlay gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.3f),
                            Color.Black.copy(alpha = 0.2f),
                            Color.Black.copy(alpha = 0.9f)
                        )
                    )
                )
        )
    }
}

private fun Modifier.customBlur(radius: Dp): Modifier {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.graphicsLayer {
            renderEffect = createBlurRenderEffect(radius.value)
        }
    } else {
        this.graphicsLayer {
            alpha = 0.6f
            scaleX = 1.2f
            scaleY = 1.2f
        }
    }
}

@Composable
private fun VinylDisc(
    picUrl: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            rotation.animateTo(
                targetValue = rotation.value + 360f * 1000, 
                animationSpec = tween(10000 * 1000, easing = LinearEasing)
            )
        } else {
             rotation.stop()
        }
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = rotation.value % 360f
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Black Vinyl Record
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2
            drawCircle(
                color = Color(0xFF101010),
                radius = radius
            )
            // Grooves
            for (i in 1..8) {
                 drawCircle(
                    color = Color(0xFF222222),
                    radius = radius * (0.4f + (i * 0.07f)),
                    style = Stroke(width = 1.5.dp.toPx())
                 )
            }
        }

        // 2. Album Cover
        if (picUrl.isNotBlank()) {
            AsyncImage(
                model = picUrl,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize(0.65f)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
             Box(
                 modifier = Modifier
                     .fillMaxSize(0.65f)
                     .clip(CircleShape)
                     .background(Color.Gray)
             )
        }
    }
}

@Composable
private fun Tonearm(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    // Rotation: 0f = Playing (Default On-Record position)
    // -30f = Resting (Rotated CCW towards outside) - Assuming Pivot Top-Right and vector Down-Left
    
    val targetRotation = if (isPlaying) 0f else -30f
    val rotation by animateFloatAsState(
        targetValue = targetRotation,
        animationSpec = tween(durationMillis = 1000),
        label = "tonearm"
    )

    Canvas(modifier = modifier) {
        val pivotX = size.width * 0.7f
        val pivotY = size.height * 0.1f
        
        rotate(degrees = rotation, pivot = Offset(pivotX, pivotY)) { 
            // Draw Arm Structure
            // Base/Pivot
            drawCircle(
                color = Color(0xFFE0E0E0),
                radius = 14.dp.toPx(),
                center = Offset(pivotX, pivotY)
            )
            drawCircle(
                color = Color(0xFF444444),
                radius = 6.dp.toPx(),
                center = Offset(pivotX, pivotY)
            )

            // Arm itself
            val path = Path().apply {
                moveTo(pivotX, pivotY)
                quadraticBezierTo(
                    pivotX - 10.dp.toPx(),
                    size.height * 0.5f,
                    size.width * 0.2f, 
                    size.height * 0.85f 
                )
            }
            
            drawPath(
                path = path,
                color = Color(0xFFCCCCCC),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            )
            
            // Headshell
            drawCircle(
                color = Color(0xFF222222),
                radius = 10.dp.toPx(),
                center = Offset(size.width * 0.2f, size.height * 0.85f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicProgressBar(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
    markerPosition: Float,
    currentTimeText: String,
    totalTimeText: String,
    modifier: Modifier = Modifier,
) {
    val safeRange = if (valueRange.endInclusive > valueRange.start) valueRange else 0f..1f
    val safeValue = value.coerceIn(safeRange.start, safeRange.endInclusive)
    val safeMarker = markerPosition.coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            value = safeValue,
            onValueChange = { if (enabled) onValueChange(it) },
            enabled = enabled,
            valueRange = safeRange,
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent,
            ),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(Color.Black, CircleShape)
                )
            },
            track = { sliderState ->
                val trackHeight = 2.dp
                val markerRadius = 2.dp

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val y = size.height / 2f
                        val startX = 0f
                        val endX = size.width

                        val rangeStart = sliderState.valueRange.start
                        val rangeEnd = sliderState.valueRange.endInclusive
                        val fraction = if (rangeEnd > rangeStart) {
                            ((sliderState.value - rangeStart) / (rangeEnd - rangeStart)).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val activeX = fraction * size.width

                        drawLine(
                            color = Color.LightGray,
                            start = Offset(startX, y),
                            end = Offset(endX, y),
                            strokeWidth = trackHeight.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = Color.Black,
                            start = Offset(startX, y),
                            end = Offset(activeX, y),
                            strokeWidth = trackHeight.toPx(),
                            cap = StrokeCap.Round,
                        )

                        val markerX = safeMarker * size.width
                        drawCircle(
                            color = Color.Black,
                            radius = markerRadius.toPx(),
                            center = Offset(markerX, y),
                        )
                    }
                }
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = currentTimeText,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )
            Text(
                text = totalTimeText,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}

@Composable
private fun LyricsDetailPage(
    lyrics: List<com.example.catmusic.bean.LyricBean>,
    currentLyricIndex: Int,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubToken by remember { mutableIntStateOf(0) }
    var scrubIndex by remember { mutableIntStateOf(-1) }
    var autoScrolling by remember { mutableStateOf(false) }

    // Auto-follow current lyric while not scrubbing.
    LaunchedEffect(currentLyricIndex, isScrubbing, lyrics.size) {
        if (!isScrubbing && lyrics.isNotEmpty() && currentLyricIndex >= 0) {
            autoScrolling = true
            try {
                listState.animateScrollToItem(currentLyricIndex.coerceIn(0, lyrics.lastIndex))
            } finally {
                autoScrolling = false
            }
        }
    }

    // Detect user scroll and compute centered lyric as scrub target.
    LaunchedEffect(listState, lyrics.size) {
        if (lyrics.isEmpty()) return@LaunchedEffect

        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { it }
            .collectLatest {
                if (autoScrolling) return@collectLatest
                isScrubbing = true

                snapshotFlow { centerItemIndex(listState) }
                    .distinctUntilChanged()
                    .collectLatest { idx ->
                        if (idx >= 0) {
                            scrubIndex = idx
                            scrubToken += 1
                        }
                    }
            }
    }

    // Keep the arrow visible for 5s after last user movement; then return to live.
    LaunchedEffect(scrubToken, isScrubbing) {
        if (!isScrubbing) return@LaunchedEffect
        val captured = scrubToken
        delay(5_000)
        if (isScrubbing && scrubToken == captured) {
            isScrubbing = false
            scrubIndex = -1
            if (lyrics.isNotEmpty() && currentLyricIndex >= 0) {
                autoScrolling = true
                try {
                    listState.animateScrollToItem(currentLyricIndex.coerceIn(0, lyrics.lastIndex))
                } finally {
                    autoScrolling = false
                }
            }
        }
    }

    val arrowTargetMs by remember(lyrics, scrubIndex) {
        derivedStateOf { lyrics.getOrNull(scrubIndex)?.startPoint?.toLong() ?: -1L }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (lyrics.isEmpty()) {
            Text(
                text = "暂无歌词",
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.Center),
            )
            return@Box
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Keep the highlighted line visually centered by using large top/bottom padding.
            // This also reduces how many lines are visible at once (readability-first).
            val centerPadding = ((maxHeight / 2) - 32.dp).coerceAtLeast(0.dp)

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = centerPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(lyrics) { index, item ->
                    val isCurrent = !isScrubbing && index == currentLyricIndex
                    val isTarget = isScrubbing && index == scrubIndex
                    val alpha = when {
                        isCurrent || isTarget -> 1f
                        else -> 0.42f
                    }
                    val weight = if (isCurrent || isTarget) FontWeight.SemiBold else FontWeight.Normal
                    Text(
                        text = item.lyric.orEmpty(),
                        color = Color.White.copy(alpha = alpha),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            fontWeight = weight,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Fade at start/end (subtle).
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(56.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(72.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                    )
                )
        )

        if (isScrubbing && arrowTargetMs >= 0L) {
            Surface(
                color = Color.Black.copy(alpha = 0.35f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .clickable {
                        onSeek(arrowTargetMs)
                        isScrubbing = false
                        scrubIndex = -1
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowLeft,
                        contentDescription = "Seek",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = formatTime(arrowTargetMs),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // Single play button (lyrics detail page only).
        Surface(
            onClick = onPlayPause,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.35f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 32.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.padding(14.dp),
            )
        }
    }
}

private fun centerItemIndex(state: androidx.compose.foundation.lazy.LazyListState): Int {
    val layout = state.layoutInfo
    val items = layout.visibleItemsInfo
    if (items.isEmpty()) return -1
    val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
    var bestIndex = items.first().index
    var bestDist = Int.MAX_VALUE
    for (item in items) {
        val center = item.offset + (item.size / 2)
        val dist = abs(center - viewportCenter)
        if (dist < bestDist) {
            bestDist = dist
            bestIndex = item.index
        }
    }
    return bestIndex
}
