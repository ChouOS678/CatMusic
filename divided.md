# CatMusic 项目拆解（C/S 架构 + 4 人分工讲解版）

> 立场声明（Pauli 式严苛）：以下内容只以代码与构建配置为准；“能跑起来”不等于“工程上站得住”。我会同时给出实现解读与不可回避的缺陷/风险点。

## 0. 项目一句话
CatMusic 是一个 **Android 客户端（Kotlin + Jetpack Compose + Media3）** 通过 **HTTP 调用 Node/Express 代理服务**获取推荐/专辑/歌词/播放 URL，并用 **Media3(ExoPlayer + MediaSessionService)** 做前台播放与通知的在线音乐播放器示例。

## 1. C/S 架构总览（必须先讲清楚）

### 1.1 Client（Android，重点）
- **UI 框架**：Jetpack Compose（Material3）+ Navigation Compose
- **架构**：MVVM + Repository +（Domain 接口稳定层）
- **网络**：Retrofit + OkHttp（Gson 解析）
- **播放**：Media3 ExoPlayer + MediaSessionService + PlayerNotificationManager
- **DI**：Hilt（`@HiltAndroidApp` + `@HiltViewModel` + `@Module/@Binds/@Provides`）
- **并发与状态**：Coroutines + `StateFlow`（局部仍混用 `LiveData`，见 Player）

入口与关键声明：
- 启动 Activity：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/app/MainActivity.kt`
- Application：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/app/CatMusicApplication.kt`
- 播放服务声明：`CatMusic/catmusic_client/app/src/main/AndroidManifest.xml`

### 1.2 Server（Node/Express，略讲）
服务端本质是“**后端代理（Backend-for-Frontend）**”：对客户端提供 `/api/*`，内部用 `axios` 访问第三方（QQ 音乐相关接口），做签名、过滤付费歌曲、数据整形后返回给客户端。

- 入口：`CatMusic/catmusic_server/catmusic_server/prod.server.js`
- 路由与数据处理：`CatMusic/catmusic_server/catmusic_server/router.js`
- 签名：`CatMusic/catmusic_server/catmusic_server/sign.js`

客户端实际依赖的最小 API 集合（以客户端 `ApiService` 为准）：
- `GET /api/getRecommend`：轮播图 + 推荐专辑
- `GET /api/getAlbum?id=<albumId>`：专辑歌曲元信息（含 `mid`）
- `GET /api/getSongsUrl?mid[]=<mid1>&mid[]=<mid2>...`：`mid -> url`
- `GET /api/getLyric?mid=<mid>`：歌词文本（LRC）

### 1.3 端到端数据流（从“点歌”到“听到”）
1. 首页加载：`HomeViewModel.refresh()` → `MusicRepository.getRecommendFeed()` → `GET /api/getRecommend`
2. 进入专辑：`SongListViewModel.load(albumId)` → `GET /api/getAlbum` 拿到歌曲列表（含 `mid`）
3. 播放 URL 解析（两段式兜底）：
   - 先在列表页：`MusicRepository.getSongUrls(mids)` → 合并到 `Song.url`
   - 再在播放控制层：`PlaybackControllerImpl.resolvePlayableQueue()` 二次补全/过滤空 URL
4. 启动播放：`PlaybackControllerImpl.setQueueAndPlay()` → 绑定/创建 `MediaController` → 向 `PlaybackService` 的 ExoPlayer 设置队列并 `play()`
5. 歌词：`PlayerViewModel` / `SongListViewModel` 在 `mid` 变化时 `GET /api/getLyric` → `LyricsParser.parse()` → UI 根据 `positionMs` 高亮当前行

### 1.4 “Pauli 检查清单”（架构层面硬伤/风险）
- **明文 HTTP**：`AndroidManifest.xml` 开启 `usesCleartextTraffic="true"`，并在 `network_security_config.xml` 允许明文；同时 `Config.BASEURL` 也是 `http://...`。这不是“方便”，这是**安全债务**。
- **BaseURL 硬编码**：`Config.BASEURL` 指向固定域名；切环境靠注释切换（真机 IP / 模拟器 IP），不可复现、不可配置、不可 CI。
- **服务端 CORS 全开**：`prod.server.js` `Access-Control-Allow-Origin: *`；CSRF 保护逻辑被注释掉。示例可以，但必须在讲解中明确：**不可直接上生产**。
- **Legacy 与 Compose 共存方式非常规**：项目通过 `app/build.gradle` 的 `sourceSets` “白名单”方式排除旧 XML 代码；这会让维护成本上升（文件在仓库里却不参与编译，读代码容易误判）。

---

## 2. Part A（讲解人 1）：工程入口 + DI/网络基础设施（含 Server 轻量概览）

### 2.1 技术栈
- Gradle/AGP：Android Gradle Plugin `8.9.1`，Kotlin `2.1.10`
- Hilt：`com.google.dagger:hilt-android:2.52`
- Retrofit/OkHttp：`retrofit2:2.11.0`，`okhttp:4.12.0`

### 2.2 讲解目标（要讲清楚的事实）
- 客户端“从哪里启动”“路由怎么跳”“依赖怎么注入”“网络怎么建”
- 为什么要做拦截器/超时/HTTP_1_1 强制（以及代价是什么）
- Server 只讲：提供哪些 `/api/*`，为什么客户端需要它

### 2.3 关键文件
- 构建与依赖：`CatMusic/catmusic_client/app/build.gradle`
- Application/Hilt：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/app/CatMusicApplication.kt`
- 导航入口：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/app/MainActivity.kt`
- 网络 DI：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/di/NetworkModule.kt`
- 服务器地址：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/config/Config.kt`

### 2.4 核心 Kotlin 代码（必须读得懂）

**(1) Hilt Application**
```kotlin
@HiltAndroidApp
class CatMusicApplication : Application()
```

**(2) Compose Navigation 入口（路由骨架）**
```kotlin
NavHost(navController = navController, startDestination = NavDestinations.HOME) {
  composable(NavDestinations.HOME) { HomeRoute(onAlbumClick = { id, title, pic -> ... }) }
  composable(NavDestinations.SongList.route) { SongListRoute(..., onOpenPlayer = { navController.navigate(NavDestinations.PLAYER) }) }
  composable(NavDestinations.PLAYER) { PlayerRoute(onBack = { navController.popBackStack() }) }
}
```

**(3) OkHttp/Retrofit 的统一构建（注意：这里“强制关闭连接池/强制 close”是关键设计点）**
```kotlin
return OkHttpClient.Builder()
  .protocols(listOf(Protocol.HTTP_1_1))
  .connectTimeout(10, TimeUnit.SECONDS)
  .readTimeout(10, TimeUnit.SECONDS)
  .writeTimeout(10, TimeUnit.SECONDS)
  .retryOnConnectionFailure(true)
  .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
  .addInterceptor(RetryOnUnexpectedEndOfStreamInterceptor())
  .addInterceptor { chain ->
    chain.proceed(chain.request().newBuilder()
      .header("Connection", "close")
      .header("Accept-Encoding", "identity")
      .build())
  }
  .build()
```

### 2.5 Pauli 式质疑（讲解时要敢讲）
- `ConnectionPool(0, ...) + Connection: close`：这是在**用性能换稳定**；如果后端/网络一旦稳定，这套配置反而是“自残式降级”。
- `RetryOnUnexpectedEndOfStreamInterceptor` 内部使用 `Thread.sleep(...)`：虽然发生在 OkHttp 线程池里，但本质是阻塞；更优解是用 OkHttp 的重试策略/或在上层协程侧处理退避。
- `android:usesCleartextTraffic="true"` + `BASEURL=http://...`：从安全评审视角，这是直接 FAIL。

---

## 3. Part B（讲解人 2）：数据层（DTO → Domain）+ Repository 容错策略

### 3.1 技术栈
- Retrofit suspend API + Gson
- Kotlin Coroutines（重试/退避/分批）
- Domain Model（稳定数据结构）

### 3.2 讲解目标
- “接口返回长什么样（DTO）→ 应用内部怎么用（Domain）→ UI 拿到什么（UiState）”
- 解释 `getSongsUrl` 为什么要 `chunked(50)`（HTTP 414 的工程背景）
- 解释 `callWithRetry` 的边界：**只重试 `IOException`**，不重试业务错误码

### 3.3 关键文件
- API 定义：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/net/ApiService.kt`
- Repository 接口：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/domain/repository/MusicRepository.kt`
- Repository 实现：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/data/repository/DefaultMusicRepository.kt`
- DTO：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/data/remote/dto/RecommendDto.kt` 等
- Domain：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/domain/model/Song.kt` 等

### 3.4 核心 Kotlin 代码

**(1) Retrofit 接口（以客户端为准的“契约”）**
```kotlin
@GET("api/getSongsUrl")
suspend fun getSongsUrl(@Query("mid[]") mids: List<String>): SongUrlsDto
```

**(2) DTO → Domain 映射（把 null/缺省“收口”在数据层）**
```kotlin
private fun AlbumDto.SongDto.toDomain(): Song = Song(
  id = id ?: 0,
  mid = mid.orEmpty(),
  name = name.orEmpty(),
  singer = singer.orEmpty(),
  url = url.orEmpty(),
  durationSeconds = duration ?: 0,
  picUrl = pic.orEmpty(),
  album = album.orEmpty(),
)
```

**(3) 播放 URL 分批（防止 414 URI Too Long）**
```kotlin
mids.chunked(50).forEach { batch ->
  val dto = callWithRetry { apiService.getSongsUrl(batch) }
  if (dto.code == 0) dto.result?.map.orEmpty().forEach { (mid, url) -> ... }
}
```

**(4) 只对 `IOException` 重试的指数退避**
```kotlin
repeat(maxAttempts) { attempt ->
  try { return block() } catch (t: Throwable) {
    val retriable = t is IOException
    if (!retriable || attempt == maxAttempts - 1) throw t
    delay(delayMs); delayMs = (delayMs * 2).coerceAtMost(maxDelayMs)
  }
}
```

### 3.5 Pauli 式质疑
- `getSongUrls()` 对单批失败 `catch Exception` 后继续：这是“可用性优先”，但会让问题**沉默**（只 `printStackTrace`）；至少应向上抛出可观测错误或打结构化日志。
- `requireSuccess(code)` 只看 `code!=0`：缺少对 `result==null` 的一致校验策略（目前 `getRecommendFeed()` 有 `missing result`，其他 API 主要靠 `orEmpty()` 淹掉异常）。

---

## 4. Part C（讲解人 3）：播放内核（Media3 Service + Controller + 状态机）

### 4.1 技术栈
- Media3：`media3-exoplayer` + `media3-session` + `media3-ui`
- 前台服务 + 通知：`MediaSessionService` + `PlayerNotificationManager`
- 状态：`StateFlow<PlaybackState>`

### 4.2 讲解目标
- 解释“为什么要服务”：Android 后台播放、通知、控制中心的必需品
- 解释“为什么要 Controller 层”：把 UI 与 Media3 细节解耦（UI 只认 `PlaybackController` 接口）
- 解释“出错怎么办”：播放 URL 为空/过期时的刷新与跳过策略

### 4.3 关键文件
- 服务：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/playback/PlaybackService.kt`
- 控制器接口：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/domain/playback/PlaybackController.kt`
- 控制器实现：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/playback/PlaybackControllerImpl.kt`
- 播放状态模型：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/domain/playback/PlaybackState.kt`

### 4.4 核心 Kotlin 代码

**(1) MediaSessionService：创建 ExoPlayer + MediaSession + Notification**
```kotlin
player = ExoPlayer.Builder(this).build()
mediaSession = MediaSession.Builder(this, player!!).build()
notificationManager = PlayerNotificationManager.Builder(this, NOTIFICATION_ID, NOTIFICATION_CHANNEL_ID)
  .setMediaDescriptionAdapter(...)
  .setNotificationListener(...)
  .build()
  .apply { setPlayer(player!!) }
```

**(2) UI 侧只拿接口：`PlaybackController.state`**
```kotlin
interface PlaybackController {
  val state: StateFlow<PlaybackState>
  suspend fun setQueueAndPlay(queue: List<Song>, startIndex: Int)
  fun playPause(); fun next(); fun previous()
}
```

**(3) 播放错误兜底：尝试刷新 URL；频繁重复则跳过**
```kotlin
override fun onPlayerError(error: PlaybackException) {
  val song = _state.value.queue.getOrNull(ctl.currentMediaItemIndex) ?: return
  val mid = song.mid
  val isRapidRepeat = lastRetryMid == mid && (now - lastRetryElapsedMs) < 8_000L
  if (!isRapidRepeat) {
    val refreshed = repository.getSongUrls(listOf(mid))[mid]
    ...
    ctl.replaceMediaItem(index, updated.toMediaItem()); ctl.prepare(); ctl.play()
  } else {
    if (ctl.hasNextMediaItem()) ctl.seekToNextMediaItem() else ctl.seekToDefaultPosition(0)
    ctl.play()
  }
}
```

### 4.5 Pauli 式质疑
- `startProgressLoop()` 固定 `delay(500)` 轮询：实现简单但并不精确；更合理是监听 `onPositionDiscontinuity`、`onIsPlayingChanged`，或用 `Player` 的回调驱动 UI（轮询只能算“廉价同步”）。
- `PlaybackState.history` 只在 `onMediaItemTransition` 更新：如果发生 seek/重复播放/随机播放，历史语义需严格定义，否则“历史”会变成“最近一次切歌记录”。

---

## 5. Part D（讲解人 4）：UI/交互（Compose 页面 + ViewModel 状态 + 歌词解析）

### 5.1 技术栈
- Compose Material3 + Navigation Compose + Coil
- `StateFlow`（Home/SongList）+ `LiveData`（Player 的 lyrics）混用
- 歌词解析：正则 + 二分定位（`LyricsParser`）

### 5.2 讲解目标
- 分页面讲清楚：Home（推荐）/ SongList（列表）/ Player（播放页）
- ViewModel 如何驱动 UI：`UiState` 的 loading/error/data 三态
- 歌词链路：拉取 → 解析 → 随播放进度定位当前行 → 高亮/居中/可拖动跳转

### 5.3 关键文件
- Home：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/home/HomeRoute.kt`
- SongList：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/songlist/SongListRoute.kt`
- Player：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/player/PlayerRoute.kt`
- ViewModel：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/ui/*/*ViewModel.kt`
- 歌词解析：`CatMusic/catmusic_client/app/src/main/java/com/example/catmusic/utils/LyricsParser.kt`

### 5.4 核心 Kotlin 代码

**(1) Home：状态三分支（loading / error / content）**
```kotlin
when {
  state.isLoading -> CircularProgressIndicator()
  state.error != null -> Text("加载失败：${state.error}")
  else -> LazyColumn { ... }
}
```

**(2) SongList：订阅播放状态并显示“正在播放 + 当前歌词行”**
```kotlin
playbackController.state.collect { playbackState ->
  val mid = playbackState.currentSong?.mid.orEmpty()
  if (mid != currentMid) currentLyrics = LyricsParser.parse(repository.getLyrics(mid).raw)
  val line = LyricsParser.currentLine(currentLyrics, playbackState.positionMs).orEmpty()
  _state.update { it.copy(nowPlayingTitle = playbackState.currentSong?.name.orEmpty(), nowPlayingLyricLine = line) }
}
```

**(3) 歌词：二分定位当前行（核心算法）**
```kotlin
while (lo <= hi) {
  val mid = (lo + hi) ushr 1
  if (lyrics[mid].startPoint <= pos) { best = mid; lo = mid + 1 } else hi = mid - 1
}
```

**(4) Player：歌词缓存（LRU 近似）避免频繁拉取**
```kotlin
private val lyricsCache = LinkedHashMap<String, List<LyricBean>>(50, 0.75f, true)
...
lyricsCache[mid] = parsed
if (lyricsCache.size > 50) lyricsCache.entries.iterator().apply { next(); remove() }
```

### 5.5 Pauli 式质疑
- `LyricsParser.parse()` 对空歌词行写入 `"бн"`：这是明显的“脏数据/编码残留”；应该用空串或显式的占位常量，并且解释 UI 如何处理。
- `PlayerViewModel` 混用 `StateFlow`（播放状态）+ `LiveData`（歌词）：能用但不优雅；要么全 `StateFlow`，要么统一为 `UiState`（避免双范式带来的生命周期/测试复杂度）。
- `PlayerRoute.kt` 超长文件：UI 组件没有进一步拆分会导致可维护性下降（复用、测试、review 都变难）。

---

## 6. 附录：你在讲解时必须说清楚的“编译边界”
Compose 版本之所以能和旧版共存，是因为 `app/build.gradle` 手动指定了编译源目录（白名单）。也就是说：仓库里看得到的很多 `.kt` 并不参与编译。

```gradle
sourceSets {
  main {
    java.srcDirs = [
      'src/main/java/com/example/catmusic/app',
      'src/main/java/com/example/catmusic/config',
      'src/main/java/com/example/catmusic/bean',
      'src/main/java/com/example/catmusic/data/remote',
      'src/main/java/com/example/catmusic/data/repository',
      'src/main/java/com/example/catmusic/di',
      'src/main/java/com/example/catmusic/domain',
      'src/main/java/com/example/catmusic/lyric',
      'src/main/java/com/example/catmusic/net',
      'src/main/java/com/example/catmusic/playback',
      'src/main/java/com/example/catmusic/ui/home',
      'src/main/java/com/example/catmusic/ui/player',
      'src/main/java/com/example/catmusic/ui/songlist',
      'src/main/java/com/example/catmusic/ui/welcome',
      'src/main/java/com/example/catmusic/utils',
    ]
  }
}
```

> Pauli 结论：如果要长期维护，建议把 legacy 代码挪到独立 module 或独立 sourceSet（例如 `src/legacy/java`），而不是靠“列目录白名单”维持表面整洁。
