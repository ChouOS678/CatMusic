# CatMusic（Jetpack Compose + Media3）

一个基于 **Jetpack Compose（Material3）** 的在线音乐播放器示例项目：支持首页推荐、专辑歌曲列表、播放器页（唱片/歌词页左右滑动切换）、歌词解析与实时滚动、高亮居中显示、播放队列与历史播放列表、播放模式（顺序/随机/单曲循环）、自定义极简进度条、Media3 前台播放服务通知等。

> 说明：仓库中同时保留了一套 **旧版 XML Activity + MediaPlayer** 的实现（`ui/activity`、`service/MusicService`、`adapter`、`viewmodel` 等）。当前应用入口已切换为 Compose 版本（`MainActivity`），旧版代码仅用于参考/对照。

---

## 架构（MVVM + Repository + Media3 + Server）

本项目整体采用 **MVVM + Repository** 的 UI 架构，并使用 **Media3（ExoPlayer + MediaSessionService）** 承担播放与前台通知。数据侧通过 **Retrofit + OkHttp** 与上层服务端（Server）进行 HTTP 通信获取推荐、专辑、播放 URL、歌词等，再由 Repository 映射为 domain model 供 UI 使用。

### 分层结构（Layering）
- UI（Compose）：`ui/home`、`ui/songlist`、`ui/player` 负责渲染与交互
- ViewModel：`ui/*/*ViewModel.kt` 负责业务编排、调用 repository / playback controller、维护 UI 状态（`StateFlow` / `LiveData`）
- Domain：`domain/model`、`domain/repository`、`domain/playback` 定义稳定接口与数据结构（`MusicRepository`、`PlaybackController`、`PlaybackState`）
- Data（Repository 实现）：`data/repository/DefaultMusicRepository.kt` 负责请求 API、DTO→Domain 映射、网络容错（重试/分批）
- Network：`net/ApiService.kt` + `di/NetworkModule.kt` 提供 Retrofit/OkHttp（含拦截器与连接参数）
- Playback：`playback/PlaybackService.kt` + `playback/PlaybackControllerImpl.kt` 负责队列/播放模式/历史/错误兜底，并在需要时向 Server 刷新播放 URL
- Utils：`utils/LyricsParser.kt` 负责 LRC 解析与根据播放进度二分定位当前歌词行

### 架构图（模块依赖）
> 如果你的 Markdown 预览不支持 Mermaid，这里提供一个可直接渲染的 ASCII 架构图（推荐阅读）。

```text
┌────────────────────────────────────────── UI（Jetpack Compose）──────────────────────────────────────────┐
│  HomeRoute                 SongListRoute                                 PlayerRoute                     │
└───────────────┬───────────────────┬───────────────────────────────────────────┬───────────────────────────┘
                │                   │                                           │
                v                   v                                           v
┌────────────────────────────── ViewModel（MVVM） ─────────────────────────────────────────────────────────┐
│ HomeViewModel             SongListViewModel                              PlayerViewModel                │
└───────────────┬───────────────────┬───────────────────────────────────────────┬───────────────────────────┘
                │                   │                                           │
                │  读数据/拉取数据   │                                           │  拉取歌词、控制播放、订阅状态
                v                   v                                           v
┌────────────────────────────────── Domain（接口与模型）───────────────────────────────────────────────────┐
│  MusicRepository（接口）            PlaybackController（接口）             PlaybackState/PlayMode          │
│  Song/Album/Slider/Lyrics（模型）                                                                    │
└───────────────┬───────────────────────────────────────┬──────────────────────────────────────────────────┘
                │                                       │
                │                                       v
                │                          ┌──────────────────────── Playback（Media3）────────────────────┐
                │                          │ PlaybackControllerImpl -> MediaController/SessionToken         │
                │                          │                         -> PlaybackService(MediaSessionService)│
                │                          │                         -> ExoPlayer + Notification            │
                │                          └────────────────────────────────────────────────────────────────┘
                v
┌────────────────────────────── Data（Repository 实现）────────────────────────────────────────────────────┐
│ DefaultMusicRepository：callWithRetry / mid[] 分批 / DTO->Domain 映射                                     │
└───────────────┬──────────────────────────────────────────────────────────────────────────────────────────┘
                v
┌────────────────────────────── Network（HTTP 通信）───────────────────────────────────────────────────────┐
│ Retrofit(ApiService) -> OkHttpClient(拦截器/超时/连接策略) -> 上层服务端 Server(API) -> JSON/DTO           │
└──────────────────────────────────────────────────────────────────────────────────────────────────────────┘
```

### 与上层服务端通信（Server / HTTP 数据获取）
**通信入口与配置**
- 基地址：`app/src/main/java/com/example/catmusic/config/Config.kt`（`BASEURL`）
- Retrofit/OkHttp：`app/src/main/java/com/example/catmusic/di/NetworkModule.kt`
  - 强制 `HTTP_1_1`，并设置短连接相关 header（`Connection: close`、`Accept-Encoding: identity`）
  - `RetryOnUnexpectedEndOfStreamInterceptor`：针对 `unexpected end of stream` 做轻量重试
  - 超时与连接池参数见 `NetworkModule.kt`

**接口约定（由 Server 提供）**：`app/src/main/java/com/example/catmusic/net/ApiService.kt`
- `GET /api/getRecommend`：推荐页数据（轮播图/推荐专辑）
- `GET /api/getAlbum?id=<albumId>`：专辑歌曲元信息（`mid/name/singer/pic/...`）
- `GET /api/getSongsUrl?mid[]=...`：将歌曲 `mid` 映射为可播放 `url`
- `GET /api/getLyric?mid=<mid>`：歌词原始文本（LRC）

**Repository 如何使用这些接口**
- `DefaultMusicRepository` 是 Compose 版本的唯一数据入口：
  - `callWithRetry()`：对 `IOException` 进行指数退避重试
  - `getSongUrls()`：对 `mid[]` **分批请求（chunked(50)）**，避免 URI 过长导致的 HTTP 414
  - DTO→domain model 映射后再返回给 ViewModel

**播放链路中对 Server 的“二次兜底”**
- 当播放发生错误（例如 URL 失效）时，`PlaybackControllerImpl` 会用 `mid` 调 `MusicRepository.getSongUrls()` 尝试刷新 URL；刷新失败则自动切到下一首，保证播放不中断。

### 典型数据流（UI -> Server -> UI）
```text
UI（进入页面/刷新）
  -> ViewModel（触发 load/refresh）
    -> DefaultMusicRepository（调用接口）
      -> Retrofit(ApiService)
        -> OkHttpClient（拦截器/超时/重试）
          -> Server（HTTP GET）
          <- Server（JSON）
        <- OkHttp（DTO）
      <- Retrofit（DTO）
    <- Repository（domain model：映射/过滤/容错后）
  <- ViewModel（StateFlow 更新）
<- UI（Compose 重组渲染）
```

### 典型播放流（UI -> Media3）
```text
UI（点击播放/下一首/拖动进度）
  -> ViewModel（调用播放接口）
    -> PlaybackControllerImpl
      -> startForegroundService(PlaybackService)
      -> MediaController.Builder(SessionToken(PlaybackService)).buildAsync()
      -> setMediaItems / prepare / play / seekTo
      -> ExoPlayer 播放
      -> StateFlow<PlaybackState> 持续更新（position/duration/index/isPlaying）
    <- ViewModel 订阅 state 并派生 UI 状态
<- UI（Compose 重组）
```

### 关键设计点
- **播放状态单一事实源：** `PlaybackController.state: StateFlow<PlaybackState>`，播放器页/歌单页都通过它拿到当前歌曲、进度、是否播放并派生 UI。
- **Server 数据可用性兜底：** `DefaultMusicRepository.getSongUrls()` 分批、可重试；`PlaybackControllerImpl` 在错误时刷新 URL，失败则跳下一首避免卡死。
- **歌词可读性优先：** `LyricsParser` 解析 LRC；歌词详情页“高亮居中 + 适度字体 + 轻量拖动跳转（点箭头才 seek）”。

## 1. 快速开始（运行/配置）

### 1.1 环境要求
- Android Studio（建议使用最新稳定版）
- JDK 17（本项目 `compileOptions` / `kotlinOptions` 为 17）
- Android SDK：`minSdk 21`，`targetSdk 36`

### 1.2 配置后端接口地址（必须）
本项目**不内置歌曲库**，歌曲列表/封面/播放地址/歌词都来自后端 API。

- 修改 `app/src/main/java/com/example/catmusic/config/Config.kt` 的 `BASEURL`
  - 真机示例：`http://192.168.48.192:3000/`
  - 模拟器示例：`http://10.0.2.2:3000/`

同时项目开启了明文 HTTP：
- `app/src/main/AndroidManifest.xml`：`android:usesCleartextTraffic="true"`
- `app/src/main/res/xml/network_security_config.xml`：`cleartextTrafficPermitted="true"`

### 1.3 运行
- Android Studio 直接 Run `app`
- 或命令行：`./gradlew :app:assembleDebug`

---

## 2. 项目结构（按模块/包划分）

### 2.1 应用入口与导航（Compose）
- 应用入口：`app/src/main/java/com/example/catmusic/app/MainActivity.kt`
  - `NavHost` 管理路由：欢迎页（可选）→ 首页 → 专辑列表页 → 播放器页
- 路由定义：`app/src/main/java/com/example/catmusic/app/NavDestinations.kt`
- Hilt Application：`app/src/main/java/com/example/catmusic/app/CatMusicApplication.kt`

**Core Snippet（Navigation）**
```kotlin
// app/src/main/java/com/example/catmusic/app/MainActivity.kt
NavHost(navController = navController, startDestination = NavDestinations.HOME) {
    composable(NavDestinations.HOME) {
        HomeRoute(onAlbumClick = { id, title, pic ->
            navController.navigate(NavDestinations.SongList.createRoute(id, title, pic))
        })
    }
    composable(NavDestinations.SongList.route) { backStackEntry ->
        val albumId = backStackEntry.arguments?.getString("id")?.toLongOrNull() ?: 0L
        SongListRoute(albumId = albumId, albumTitle = /*...*/, albumPicUrl = /*...*/, onBack = { navController.popBackStack() }, onOpenPlayer = { navController.navigate(NavDestinations.PLAYER) })
    }
    composable(NavDestinations.PLAYER) { PlayerRoute(onBack = { navController.popBackStack() }) }
}

// app/src/main/java/com/example/catmusic/app/NavDestinations.kt
object NavDestinations {
  const val HOME = "home"
  const val PLAYER = "player"
  object SongList {
    const val route = "songList?id={id}&title={title}&pic={pic}"
    fun createRoute(id: Long, title: String, picUrl: String) =
      "songList?id=$id&title=${Uri.encode(title)}&pic=${Uri.encode(picUrl)}"
  }
}
```

### 2.x Core Code Snippets (by module)

#### 2.3 DI (NetworkModule)
```kotlin
// app/src/main/java/com/example/catmusic/di/NetworkModule.kt
@Provides @Singleton
fun provideOkHttpClient(): OkHttpClient =
  OkHttpClient.Builder()
    .protocols(listOf(Protocol.HTTP_1_1))
    .retryOnConnectionFailure(true)
    .addInterceptor(RetryOnUnexpectedEndOfStreamInterceptor())
    .addInterceptor { chain ->
      chain.proceed(
        chain.request().newBuilder()
          .header("Connection", "close")
          .header("Accept-Encoding", "identity")
          .header("User-Agent", "CatMusic/1.0 (Android)")
          .build()
      )
    }
    .build()

@Provides @Singleton
fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit =
  Retrofit.Builder()
    .baseUrl(Config.BASEURL)
    .client(okHttpClient)
    .addConverterFactory(GsonConverterFactory.create())
    .build()
```

#### 2.4 API (Retrofit interface)
```kotlin
// app/src/main/java/com/example/catmusic/net/ApiService.kt
interface ApiService {
  @GET("api/getRecommend") suspend fun getRecommend(): RecommendDto
  @GET("api/getAlbum") suspend fun getAlbum(@Query("id") albumId: Long): AlbumDto
  @GET("api/getLyric") suspend fun getLyric(@Query("mid") mid: String): LyricDto
  @GET("api/getSongsUrl") suspend fun getSongsUrl(@Query("mid[]") mids: List<String>): SongUrlsDto
}
```

#### 2.5 Repository (retry + url batching)
```kotlin
// app/src/main/java/com/example/catmusic/data/repository/DefaultMusicRepository.kt
override suspend fun getSongUrls(mids: List<String>): Map<String, String> {
  if (mids.isEmpty()) return emptyMap()
  val results = mutableMapOf<String, String>()
  mids.chunked(50).forEach { batch -> // avoid HTTP 414
    val dto = callWithRetry { apiService.getSongsUrl(batch) }
    if (dto.code == 0) dto.result?.map.orEmpty().forEach { (mid, url) ->
      if (!url.isNullOrBlank()) results[mid] = url
    }
  }
  return results
}

private suspend fun <T> callWithRetry(
  maxAttempts: Int = 3,
  initialDelayMs: Long = 300L,
  maxDelayMs: Long = 2_000L,
  block: suspend () -> T,
): T {
  var delayMs = initialDelayMs
  repeat(maxAttempts - 1) {
    try { return block() } catch (t: Throwable) {
      if (t !is IOException) throw t
      delay(delayMs); delayMs = (delayMs * 2).coerceAtMost(maxDelayMs)
    }
  }
  return block()
}
```

#### 2.7 Media3 (Manifest + SessionToken)
```xml
<!-- app/src/main/AndroidManifest.xml -->
<service
  android:name=".playback.PlaybackService"
  android:exported="false"
  android:foregroundServiceType="mediaPlayback">
  <intent-filter>
    <action android:name="androidx.media3.session.MediaSessionService" />
  </intent-filter>
</service>
```

```kotlin
// app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt
private suspend fun ensureController(): MediaController {
  controller?.let { return it }
  ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))
  val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
  controller = withContext(Dispatchers.IO) { MediaController.Builder(context, token).buildAsync().get() }
  return controller!!
}
```

```kotlin
// app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt
override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
  val previousSong = _state.value.queue.getOrNull(lastKnownIndex)
  val newIndex = ctl.currentMediaItemIndex
  val history = if (previousSong == null) _state.value.history else buildList {
    add(previousSong)
    _state.value.history.asSequence().filterNot { it.id == previousSong.id }.take(100).forEach { add(it) }
  }
  lastKnownIndex = newIndex
  _state.value = _state.value.copy(currentIndex = newIndex, history = history)
}

override fun onPlayerError(error: PlaybackException) {
  val index = ctl.currentMediaItemIndex
  val song = _state.value.queue.getOrNull(index) ?: return
  scope.launch {
    val refreshed = runCatching { repository.getSongUrls(listOf(song.mid))[song.mid] }.getOrNull()
    val normalized = refreshed?.let(::normalizeUrl).orEmpty()
    if (normalized.isNotBlank()) {
      val updated = song.copy(url = normalized)
      ctl.replaceMediaItem(index, updated.toMediaItem())
      ctl.prepare(); ctl.play()
    } else {
      if (ctl.hasNextMediaItem()) ctl.seekToNextMediaItem() else ctl.seekToDefaultPosition(0)
      ctl.play()
    }
  }
}
```

#### 3.2 Home carousel (auto loop + dots)
```kotlin
// app/src/main/java/com/example/catmusic/ui/home/HomeRoute.kt
val pageCount = Int.MAX_VALUE
val initialPage = (Int.MAX_VALUE / 2).let { it - (it % sliderCount) }
val pagerState = rememberPagerState(initialPage = initialPage) { pageCount }

LaunchedEffect(sliderCount) {
  while (true) {
    delay(8_000)
    if (!pagerState.isScrollInProgress) pagerState.animateScrollToPage(pagerState.currentPage + 1)
  }
}
```

#### 3.3 Song list item (visual hierarchy without layout changes)
```kotlin
// app/src/main/java/com/example/catmusic/ui/songlist/SongListRoute.kt
val titleStyle = SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
val chipStyle = SpanStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, color = Color(0xFF888888), background = Color(0xFFF5F5F5))
val text = buildAnnotatedString {
  withStyle(titleStyle) { append(song.name) }
  append("  ")
  withStyle(chipStyle) { append("\u00A0${song.singer}\u00A0") }
}
Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
```

#### 3.4 Player pager (disc <-> lyrics) + expanded swipe area
```kotlin
// app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt
val pagerState = rememberPagerState(initialPage = 0) { 2 }
HorizontalPager(state = pagerState, userScrollEnabled = true) { page ->
  when (page) {
    0 -> /* disc + controls */
    1 -> LyricsDetailPage(/*...*/)
  }
}

// extra swipe area on the single-lyric region
Modifier.pointerInput(pagerState) {
  detectHorizontalDragGestures { _, dragAmount ->
    if (dragAmount > swipeThresholdPx) scope.launch { pagerState.animateScrollToPage(0) }
    if (dragAmount < -swipeThresholdPx) scope.launch { pagerState.animateScrollToPage(1) }
  }
}
```

#### 3.4 Minimalist progress bar (custom Slider)
```kotlin
// app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt
Slider(
  value = safeValue,
  onValueChange = { onValueChange(it) },
  modifier = Modifier.fillMaxWidth().height(32.dp), // keep touch target
  colors = SliderDefaults.colors(
    thumbColor = Color.Transparent,
    activeTrackColor = Color.Transparent,
    inactiveTrackColor = Color.Transparent,
  ),
  thumb = { Box(Modifier.size(12.dp).background(Color.Black, CircleShape)) },
  track = { sliderState ->
    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
      val fraction = ((sliderState.value - sliderState.valueRange.start) /
        (sliderState.valueRange.endInclusive - sliderState.valueRange.start)).coerceIn(0f, 1f)
      drawLine(Color.LightGray, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), cap = StrokeCap.Round)
      drawLine(Color.Black, Offset(0f, center.y), Offset(size.width * fraction, center.y), 2.dp.toPx(), cap = StrokeCap.Round)
      drawCircle(Color.Black, radius = 2.dp.toPx(), center = Offset(size.width * markerPosition, center.y))
    }
  }
)
```

#### 3.4 Lyrics detail (center highlight + scrubbing arrow + 5s timeout)
```kotlin
// app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt
val listState = rememberLazyListState()
var isScrubbing by remember { mutableStateOf(false) }
var scrubToken by remember { mutableIntStateOf(0) }
var scrubIndex by remember { mutableIntStateOf(-1) }

LaunchedEffect(listState, lyrics.size) {
  snapshotFlow { listState.isScrollInProgress }
    .distinctUntilChanged()
    .filter { it }
    .collectLatest {
      isScrubbing = true
      snapshotFlow { centerItemIndex(listState) }
        .distinctUntilChanged()
        .collectLatest { idx -> scrubIndex = idx; scrubToken++ }
    }
}

LaunchedEffect(scrubToken, isScrubbing) {
  if (!isScrubbing) return@LaunchedEffect
  val captured = scrubToken
  delay(5_000)
  if (isScrubbing && scrubToken == captured) { isScrubbing = false; scrubIndex = -1 }
}

// arrow bubble: only seek on click (no auto-jump)
val arrowTargetMs = lyrics.getOrNull(scrubIndex)?.startPoint?.toLong() ?: -1L
Surface(modifier = Modifier.clickable { if (arrowTargetMs >= 0) onSeek(arrowTargetMs) }) { Text(formatTime(arrowTargetMs)) }
```

#### 4 Lyrics parser (LRC parse + binary search)
```kotlin
// app/src/main/java/com/example/catmusic/utils/LyricsParser.kt
private val timeTag = Pattern.compile("\\\\[(\\\\d{2}):(\\\\d{2})\\\\.(\\\\d{2,3})]")

fun parse(raw: String): List<LyricBean> {
  val result = ArrayList<LyricBean>(128)
  raw.lineSequence().forEach { line ->
    val matcher = timeTag.matcher(line)
    val times = ArrayList<Int>(2)
    var lastEnd = 0
    while (matcher.find()) { /* parse mm:ss.xx -> ms; lastEnd = matcher.end() */ }
    if (times.isEmpty()) return@forEach
    val text = line.substring(lastEnd).trim()
    times.forEach { t -> result.add(LyricBean(t, text)) }
  }
  return result.sortedBy { it.startPoint }
}

fun currentIndex(lyrics: List<LyricBean>, positionMs: Long): Int {
  val pos = positionMs.coerceAtLeast(0L).toInt()
  var lo = 0; var hi = lyrics.lastIndex; var best = 0
  while (lo <= hi) {
    val mid = (lo + hi) ushr 1
    if (lyrics[mid].startPoint <= pos) { best = mid; lo = mid + 1 } else hi = mid - 1
  }
  return best
}
```

### 2.2 配置（Config）
- 后端基地址：`app/src/main/java/com/example/catmusic/config/Config.kt`

### 2.3 依赖注入（Hilt DI）
- 网络：`app/src/main/java/com/example/catmusic/di/NetworkModule.kt`
  - OkHttp：强制 `HTTP_1_1`、短连接、`RetryOnUnexpectedEndOfStreamInterceptor`、日志
  - Retrofit：`baseUrl = Config.BASEURL`
- Repository 绑定：`app/src/main/java/com/example/catmusic/di/RepositoryModule.kt`
- PlaybackController 绑定：`app/src/main/java/com/example/catmusic/di/PlaybackModule.kt`

### 2.4 网络层（net）
- API 定义：`app/src/main/java/com/example/catmusic/net/ApiService.kt`
  - `GET /api/getRecommend`
  - `GET /api/getAlbum?id=<albumId>`
  - `GET /api/getSongsUrl?mid[]=...`
  - `GET /api/getLyric?mid=<mid>`
- 连接异常重试：`app/src/main/java/com/example/catmusic/net/RetryOnUnexpectedEndOfStreamInterceptor.kt`
- 旧版 Callback 封装（XML 时代）：`app/src/main/java/com/example/catmusic/net/CommonCallback.kt`
- 旧版 Retrofit 单例（与 Hilt 并存）：`app/src/main/java/com/example/catmusic/net/ApiClient.kt`

### 2.5 数据层（data）
- DTO（网络返回结构）：`app/src/main/java/com/example/catmusic/data/remote/dto/`
- Repository 实现（Compose 版本使用）：`app/src/main/java/com/example/catmusic/data/repository/DefaultMusicRepository.kt`
  - `callWithRetry()`：对 `IOException` 做指数退避重试
  - `getSongUrls()`：对 `mid[]` 分批（`chunked(50)`）防止请求过长（避免 HTTP 414）
  - 将 DTO 映射为 domain model（`Song/Album/Slider/Lyrics`）
- 旧版同步/回调式 Repository（XML 时代）：`app/src/main/java/com/example/catmusic/data/MusicRepository.kt`

### 2.6 领域模型（domain）
- Models：`app/src/main/java/com/example/catmusic/domain/model/`
  - `Song`、`Album`、`Slider`、`RecommendFeed`、`Lyrics`
- Repository 接口：`app/src/main/java/com/example/catmusic/domain/repository/MusicRepository.kt`
- 播放状态与模式：`app/src/main/java/com/example/catmusic/domain/playback/PlaybackState.kt`
  - `PlaybackState.queue`：当前播放队列
  - `PlaybackState.history`：历史播放（用于左侧“历史播放”列表）
  - `PlayMode`：`SEQUENCE / SHUFFLE / SINGLE`
- 播放控制接口：`app/src/main/java/com/example/catmusic/domain/playback/PlaybackController.kt`

### 2.7 播放（Media3）
#### 2.7.1 前台播放服务 + 通知
- Service：`app/src/main/java/com/example/catmusic/playback/PlaybackService.kt`
  - 基于 `MediaSessionService` + `ExoPlayer`
  - `PlayerNotificationManager`：前台通知栏播放控制
- Manifest 声明（关键）：`app/src/main/AndroidManifest.xml`
  - 为 `PlaybackService` 增加 `intent-filter action="androidx.media3.session.MediaSessionService"`，用于 `SessionToken` 正确解析，避免运行时崩溃：
    - `IllegalArgumentException: Failed to resolve SessionToken ... Manifest doesn't declare ...`

#### 2.7.2 播放控制器（队列/历史/容错）
- 控制器实现：`app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt`
  - `setQueueAndPlay()`：在播放前解析/过滤不可播放歌曲（空 URL），并设置队列
  - URL 规范化：`normalizeUrl()` 支持 `//xxx`、无协议等情况
  - 播放进度轮询：每 500ms 同步 `positionMs/durationMs/isPlaying/currentIndex`
  - 历史播放：在 `onMediaItemTransition` 中将上一首加入 `history`（去重并最多保留 100 条）
  - 容错重试：`onPlayerError` 时尝试刷新当前 `mid` 的 URL 并替换媒体项；失败则自动跳到下一首避免“卡死”

---

## 3. UI 模块（Compose / Material3）

### 3.1 欢迎页（可选入口）
- `app/src/main/java/com/example/catmusic/ui/welcome/WelcomeRoute.kt`

### 3.2 首页（推荐 + 自动轮播）
- 页面：`app/src/main/java/com/example/catmusic/ui/home/HomeRoute.kt`
- 状态/VM：`app/src/main/java/com/example/catmusic/ui/home/HomeViewModel.kt`、`app/src/main/java/com/example/catmusic/ui/home/HomeUiState.kt`
- 轮播实现要点（按需求实现）
  - 8 秒自动切换到下一张图
  - 无限循环：`HorizontalPager` 使用 `Int.MAX_VALUE` 作为 `pageCount`，并将初始页定位到中间，靠 `page % sliderCount` 映射真实数据
  - 右下角“涟漪灰点”：中间最大点为当前页，其左右对称逐渐变小

### 3.3 专辑/歌单页（歌曲列表 + 视觉层级）
- 页面：`app/src/main/java/com/example/catmusic/ui/songlist/SongListRoute.kt`
- 状态/VM：`app/src/main/java/com/example/catmusic/ui/songlist/SongListViewModel.kt`、`app/src/main/java/com/example/catmusic/ui/songlist/SongListUiState.kt`
- 已实现内容
  - 顶部 `TopAppBar` 返回按钮（更符合手机操作）
  - 专辑封面缩略图 + 专辑名
  - “正在播放：歌曲名 + 单行歌词”提示（实时从 `PlaybackController.state` 更新）
  - 列表项可读性优化（不改布局结构，仅改样式）
    - Song Title：半粗/加粗、16sp、主文本色
    - Song Description（歌手/分类信息）：12sp、灰色，并以“Chip/Badge”背景呈现（`#F5F5F5` + padding）

### 3.4 播放器页（唱片页 ↔ 歌词详情页）
- 页面：`app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt`
- VM：`app/src/main/java/com/example/catmusic/ui/player/PlayerViewModel.kt`

#### 3.4.1 页面结构（左右滑动）
- `HorizontalPager(pageCount = 2)`
  - Page 0：唱片/播放控制页（含播放栏、进度条、播放模式、队列入口等）
  - Page 1：歌词详情页（隐藏播放栏，只保留一个右下角播放按钮）
- 扩大“滑动切换区域”：将滑动手势扩展到**单一歌词显示区域**（不再仅限于唱片区域），便于单手操作切换页

#### 3.4.2 唱片 UI（更贴近手机屏幕）
- 唱片尺寸根据屏幕自适应：`discSize` 由 `min(screenWidthDp, screenHeightDp)` 计算，并限制范围（避免过大/过小）
- 唱片与歌曲名/单一歌词/播放栏之间做了多轮间距调整，使布局更紧凑但不拥挤（目标：歌名+单句歌词靠近唱片，播放栏下方留空隙）
- 顶部返回：`TopAppBar` + back icon（解决“顶部无退出按钮”）

#### 3.4.3 播放控制（队列/历史/播放模式）
- 左侧入口：弹出 `ModalBottomSheet` 显示
  - Tab1：当前播放队列（queue）
  - Tab2：历史播放列表（history）
  - 支持点击某首切换播放、移除队列项等
- 右侧入口：播放模式切换 `SEQUENCE → SHUFFLE → SINGLE`
  - 图标：`Repeat / Shuffle / RepeatOne`
  - 行为对应 `PlaybackControllerImpl.applyPlayMode()`（Media3 的 shuffle/repeatMode）

#### 3.4.4 自定义极简进度条（替换默认 Slider 外观）
- Composable：`MusicProgressBar`（在 `PlayerRoute.kt` 内）
- 设计要点
  - 使用 Material3 `Slider` 的 `thumb`/`track` 自定义外观
  - Thumb：12dp 黑色圆点，无阴影/无光晕
  - Track：2dp 超细线条（黑色已播放 + 灰色未播放）
  - 静态 marker：在轨道上绘制一个固定黑色小圆点（`markerPosition`）
  - 触控面积保持可用：Slider 外层高度仍为 `32.dp`
  - 下方显示当前时间与总时长（`Arrangement.SpaceBetween`）

#### 3.4.5 歌词详情页（高亮居中 + 轻量拖动跳转）
- 页面：`LyricsDetailPage`（在 `PlayerRoute.kt` 内）
- 交互（按需求实现）
  - 当前高亮行**位于屏幕中央**（通过 `LazyColumn` 的大 `contentPadding` 实现），并使用更大的字体，减少一次显示行数，提高可读性
  - 上下拖动歌词时：不会直接跳转播放进度
  - 屏幕右侧出现一个“跳转小箭头/气泡”（显示目标时间）
    - 仅当用户点击该气泡才 `seekTo()`
  - 用户停止拖动后保留 5 秒，期间不影响当前播放；5 秒无操作自动回到实时滚动位置并隐藏气泡
  - 顶部/底部渐隐遮罩：实现“歌词开头与结束若隐若现”效果
  - 歌词详情页隐藏播放栏，仅保留右下角一个播放按钮（方便用户单手暂停/播放）

---

## 4. 歌词模块（解析与当前行计算）
- 解析器：`app/src/main/java/com/example/catmusic/utils/LyricsParser.kt`
  - 支持解析 LRC 时间标签：`[mm:ss.xx]`
  - 提供 `currentLine()` / `currentIndex()`：根据 `positionMs` 二分定位当前歌词行
- 旧版自绘歌词控件（XML 时代）：`app/src/main/java/com/example/catmusic/lyric/LyricView.kt`

---

## 5. 后端 API 与数据流（从页面到播放）

### 5.1 API（由 `ApiService` 约定）
- 推荐：`GET /api/getRecommend`（轮播图 `sliders`、推荐专辑 `albums`）
- 专辑：`GET /api/getAlbum?id=<albumId>`（歌曲元信息：`mid/name/singer/pic/...`）
- 播放 URL：`GET /api/getSongsUrl?mid[]=<mid1>&mid[]=<mid2>...`（`mid → url`）
- 歌词：`GET /api/getLyric?mid=<mid>`（歌词文本）

### 5.2 Compose 版本数据流
1. 首页推荐
   - `HomeViewModel` → `MusicRepository.getRecommendFeed()`
2. 专辑歌曲列表
   - `SongListViewModel.load()` → `MusicRepository.getAlbumSongs(albumId)`
3. 播放前 URL 解析/合并
   - `SongListViewModel.load()` → `MusicRepository.getSongUrls(mids)` 合并到歌曲列表
   - `PlaybackControllerImpl.setQueueAndPlay()` 也会二次兜底：过滤空 URL，并尝试补全缺失 URL
4. 歌词
   - `PlayerViewModel` / `SongListViewModel` 在歌曲 `mid` 变化时拉取 `getLyrics(mid)` 并解析

---

## 6. 旧版（Legacy）模块说明（保留但默认不走）
以下代码来自 XML/RecyclerView/MediaPlayer 时代，目前 `AndroidManifest` 的启动 Activity 已切为 Compose 的 `MainActivity`：

- XML Activity：`app/src/main/java/com/example/catmusic/ui/activity/`
  - `HomeActivity`、`SongListActivity`、`PlayerActivity`、`WelcomeActivity`
- RecyclerView Adapter：`app/src/main/java/com/example/catmusic/adapter/`
- 旧版 ViewModel：`app/src/main/java/com/example/catmusic/viewmodel/`
- 旧版播放 Service（MediaPlayer）：`app/src/main/java/com/example/catmusic/service/MusicService.kt`
- 旧版业务层：`app/src/main/java/com/example/catmusic/biz/`
- 旧版播放模式常量：`app/src/main/java/com/example/catmusic/utils/PlayMode.kt`（与 `domain.playback.PlayMode` 不同）

建议：如果只维护 Compose 版本，可以考虑逐步删除或隔离 legacy 代码，避免概念重复与误用。

---

## 7. 常见问题（Troubleshooting）

### 7.1 运行时崩溃：SessionToken 解析失败
错误特征：`Failed to resolve SessionToken ... Manifest doesn't declare ...`

解决：确保 `PlaybackService` 在 `app/src/main/AndroidManifest.xml` 中声明了：
- `<action android:name="androidx.media3.session.MediaSessionService" />`

### 7.2 大量歌曲无法播放 / 播放地址为空
可能原因：后端未返回 URL、URL 无协议或被限制。

项目侧已做的处理：
- `DefaultMusicRepository.getSongUrls()` 分批请求，尽量拿到更多 URL
- `PlaybackControllerImpl` 过滤空 URL，并对错误尝试刷新 URL；失败则跳下一首

### 7.3 网络不稳定：`unexpected end of stream`
项目已在 OkHttp 增加 `RetryOnUnexpectedEndOfStreamInterceptor`（仅对 GET/HEAD 且非 one-shot body 生效）。

---

## 8. 关键文件索引（方便快速定位）
- 入口/导航：`app/src/main/java/com/example/catmusic/app/MainActivity.kt`
- 首页：`app/src/main/java/com/example/catmusic/ui/home/HomeRoute.kt`
- 歌单页：`app/src/main/java/com/example/catmusic/ui/songlist/SongListRoute.kt`
- 播放器页：`app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt`
- 播放服务：`app/src/main/java/com/example/catmusic/playback/PlaybackService.kt`
- 播放控制：`app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt`
- 网络/仓库：`app/src/main/java/com/example/catmusic/di/NetworkModule.kt`、`app/src/main/java/com/example/catmusic/data/repository/DefaultMusicRepository.kt`
- 歌词解析：`app/src/main/java/com/example/catmusic/utils/LyricsParser.kt`

