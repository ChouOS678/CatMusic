# develop.md

<!--
ASCII-only header (tooling-safe).
This file documents CatMusic legacy (XML + MediaPlayer) vs current refactor (Compose + Media3).
Keep this header ASCII to avoid Windows apply_patch unicode truncation issues. 0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz.
-->

本文档的“旧项目”= CatMusic 初始版本（XML Activity + `MediaPlayer` + `Service/Binder` + 回调式网络）。
本文档的“新项目”= CatMusic 当前重构版本（Compose + Media3 + `PlaybackController` 单一状态源 + Repository/Domain 分层 + Hilt + 容错）。

按你点名的 4 个点说明：
- 歌词详情页：歌词进度调整“小箭头”控制
- 单一歌词显示（当前一句）
- 获取历史歌词记录
- 通知栏显示当前歌曲简要信息

---

## 1) 歌词详情页：歌词进度调整“小箭头”控制（滑动选行 -> 一键跳转）

### 旧项目怎么做
- `PlayerActivity` 在 Activity 内部用正则解析歌词，并交给自定义 `LyricView`；进度更新依赖 `Timer`/轮询，想要“滚动选中某句并跳转”不够直观，逻辑也分散。
- 代码主要在：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/activity/PlayerActivity.kt`

### 新项目怎么实现
新项目把歌词页做成 Compose 的“歌词详情页”（`HorizontalPager` 第 2 页），核心逻辑集中在 `LyricsDetailPage()`：

1. **实时高亮 + 自动跟随**：
   - `PlayerRoute` 用 `LyricsParser.currentIndex(lyrics, positionMs)` 计算 `currentLyricIndex`。
   - 非手动拖动时（`isScrubbing=false`），`LaunchedEffect` 自动滚动到当前行。

2. **手动滚动进入 scrubbing**：
   - 监听 `LazyColumn` 是否在滚动（`listState.isScrollInProgress`），一旦用户滚动进入 `isScrubbing=true`。
   - 计算“视口中心行”（`centerItemIndex(listState)`）作为目标行 `scrubIndex`。

3. **右侧浮动“小箭头”控件（进度调整）**：
   - scrubbing 状态下显示；展示目标行时间 `formatTime(arrowTargetMs)`。
   - 点击后触发 `onSeek(arrowTargetMs)`，跳转播放进度到该句歌词开始时间。

4. **5 秒无操作自动回到实时歌词**：
   - 用户停止滚动后 5 秒（无新的 scrubbing 动作），自动退出 scrubbing 并滚回当前行。

核心代码（scrubbing + 小箭头跳转 + 5s 回到实时）：
```kotlin
// CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt
@Composable
private fun LyricsDetailPage(
  lyrics: List<LyricBean>,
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

  // 1) 自动跟随当前行（非 scrubbing）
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

  // 2) 用户滚动 -> 进入 scrubbing，并持续更新目标行（视口中心行）
  LaunchedEffect(listState, lyrics.size) {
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

  // 3) 5 秒无操作 -> 退出 scrubbing，回到实时行
  LaunchedEffect(scrubToken, isScrubbing) {
    if (!isScrubbing) return@LaunchedEffect
    val captured = scrubToken
    delay(5_000)
    if (isScrubbing && scrubToken == captured) {
      isScrubbing = false
      scrubIndex = -1
    }
  }

  val arrowTargetMs by remember(lyrics, scrubIndex) {
    derivedStateOf { lyrics.getOrNull(scrubIndex)?.startPoint?.toLong() ?: -1L }
  }

  // 4) 小箭头（右侧浮动）-> 点击 seek 到目标歌词时间
  if (isScrubbing && arrowTargetMs >= 0L) {
    Surface(
      shape = RoundedCornerShape(999.dp),
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .clickable {
          onSeek(arrowTargetMs)
          isScrubbing = false
          scrubIndex = -1
        },
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = Icons.Default.KeyboardArrowLeft, contentDescription = "Seek")
        Text(text = formatTime(arrowTargetMs))
      }
    }
  }
}
```

调用链（点击小箭头后真正“调进度”）：
- `LyricsDetailPage.onSeek()` -> `PlayerViewModel.seekTo()` -> `PlaybackControllerImpl.seekTo(positionMs)` -> `MediaController.seekTo(positionMs)`

---

## 2) 单一歌词显示（当前一句：播放页 + 歌单页）

### 新项目怎么实现
**思路：**把“当前一句歌词”当成纯计算结果：`lyrics + positionMs -> currentLine`。

- 播放页：`PlayerRoute` 用 `LyricsParser.currentLine()` 计算 `currentLyricLine`，并在唱片页只展示 1 行（`maxLines=1`）。
- 歌单页：`SongListViewModel` 订阅 `PlaybackController.state`，同样用 `currentLine()` 计算 `nowPlayingLyricLine`，在歌单头部展示。

核心代码（播放页当前一句）：
```kotlin
// CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt
val currentLyricLine = remember(lyrics, state.positionMs) {
  LyricsParser.currentLine(lyrics, state.positionMs).orEmpty()
}

if (currentLyricLine.isNotBlank()) {
  Text(
    text = currentLyricLine,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}
```

核心代码（歌单页当前一句）：
```kotlin
// CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/songlist/SongListViewModel.kt
playbackController.state.collect { playbackState ->
  val song = playbackState.currentSong
  val mid = song?.mid.orEmpty()
  if (mid.isNotBlank() && mid != currentMid) {
    currentMid = mid
    currentLyrics = LyricsParser.parse(repository.getLyrics(mid).raw)
  }
  val line = LyricsParser.currentLine(currentLyrics, playbackState.positionMs).orEmpty()
  _state.update { it.copy(nowPlayingLyricLine = line) }
}
```

---

## 3) 获取历史歌词记录（历史播放列表 + 历史歌词缓存）

这一条在新项目里拆成两个层面：

### 3.1 历史播放列表（歌曲维度）
- 新项目在 `PlaybackControllerImpl` 里监听 `onMediaItemTransition()`，把“上一首”写入 `PlaybackState.history`（去重 + 截断）。
- 播放页底部弹层里有“历史播放”Tab，直接展示 `history`，点击可从历史列表重新开播。

核心代码（写 history）：
```kotlin
// CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt
override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
  val previousSong = _state.value.queue.getOrNull(previousIndex)
  val history = if (previousSong == null) _state.value.history else buildList {
    add(previousSong)
    _state.value.history.asSequence()
      .filterNot { it.id == previousSong.id }
      .take(100)
      .forEach { add(it) }
  }
  _state.value = _state.value.copy(currentIndex = newIndex, history = history)
}
```

核心代码（播放页读取并使用 history）：
```kotlin
// CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt
Tab(text = { Text("历史播放 (${history.size})") }, selected = playlistTabIndex == 1, onClick = { playlistTabIndex = 1 })
...
IconButton(onClick = { onSetQueueAndPlay(history, index) }) { Icon(Icons.Default.PlayArrow, null) }
```

### 3.2 历史歌词缓存（歌词维度）
“历史歌词记录”如果按用户体验理解，通常是：**回到之前听过的歌，歌词能立刻出现**，不需要每次都重新请求。

新项目在 `PlayerViewModel` 里维护一个 LRU 缓存（按 `mid` 缓存解析后的歌词行列表）：
- 切歌时先查缓存；命中则直接显示（即“获取历史歌词记录”）。
- 未命中才请求 `musicRepository.getLyrics(mid)` 并解析入缓存。

核心代码：
```kotlin
// CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/player/PlayerViewModel.kt
private val lyricsCacheMaxSize = 50
private val lyricsCache = LinkedHashMap<String, List<LyricBean>>(lyricsCacheMaxSize, 0.75f, true)

private suspend fun loadLyrics(mid: String) {
  val cached = synchronized(lyricsCache) { lyricsCache[mid] }
  if (cached != null) {
    _lyrics.value = cached
    return
  }

  val parsed = LyricsParser.parse(musicRepository.getLyrics(mid).raw)
  synchronized(lyricsCache) {
    lyricsCache[mid] = parsed
    if (lyricsCache.size > lyricsCacheMaxSize) {
      val it = lyricsCache.entries.iterator(); it.next(); it.remove()
    }
  }
  _lyrics.value = parsed
}
```

---

## 4) 通知栏显示当前歌曲简要信息（标题/歌手）

### 旧项目怎么做
- 旧版 `MusicService` 是 `Service + MediaPlayer`，没有 `MediaSession` / `PlayerNotificationManager` 的标准链路，通知栏难以稳定展示“当前歌曲信息”。

### 新项目怎么实现
新项目用 Media3 的标准播放服务：

1. **构建 `MediaItem` 时写入 `MediaMetadata`（title/artist/artwork）**。
2. **`PlaybackService` 通过 `PlayerNotificationManager` 从 `player.mediaMetadata` 取字段显示到通知栏**。

核心代码（写入 title/artist）：
```kotlin
// CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt
private fun Song.toMediaItem(): MediaItem {
  val metadata = MediaMetadata.Builder()
    .setTitle(name)
    .setArtist(singer)
    .setArtworkUri(if (picUrl.isBlank()) null else Uri.parse(picUrl))
    .build()
  return MediaItem.Builder().setUri(url).setMediaMetadata(metadata).build()
}
```

核心代码（通知栏读 metadata 并展示）：
```kotlin
// CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/playback/PlaybackService.kt
notificationManager = PlayerNotificationManager.Builder(this, NOTIFICATION_ID, NOTIFICATION_CHANNEL_ID)
  .setMediaDescriptionAdapter(object : PlayerNotificationManager.MediaDescriptionAdapter {
    override fun getCurrentContentTitle(player: Player): CharSequence {
      return player.mediaMetadata.title ?: "CatMusic"
    }
    override fun getCurrentContentText(player: Player): CharSequence? {
      return player.mediaMetadata.artist
    }
  })
  .build()
  .apply { setPlayer(player!!) }
```

---

## 代码入口索引（按功能）

- 歌词详情页 + 小箭头跳转：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt`（`LyricsDetailPage`）
- 单一歌词显示：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt`（`currentLyricLine`） + `CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/songlist/SongListViewModel.kt`
- 历史歌词记录：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt`（`PlaybackState.history`） + `CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/player/PlayerViewModel.kt`（`lyricsCache`）
- 通知栏简要信息：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/playback/PlaybackService.kt` + `CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt`
