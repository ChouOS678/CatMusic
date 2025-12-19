package com.example.catmusic.service

import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaPlayer.OnCompletionListener
import android.media.MediaPlayer.OnPreparedListener
import android.os.Binder
import android.os.IBinder
import com.example.catmusic.bean.Ablums
import com.example.catmusic.bean.Ablums.Songs
import com.example.catmusic.listener.MyPlayerListener
import com.example.catmusic.utils.PlayMode
import java.io.IOException
import java.util.Random

class MusicService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private var currentIndex = 0
    private var curPlayMode = 0
    private var msongs: MutableList<Songs>? = null
    private var myPlayerListener: MyPlayerListener? = null

    override fun onCreate() {
        super.onCreate()
        if (mediaPlayer == null) {
            mediaPlayer = MediaPlayer()
            // 监听播放器播放状态
            mediaPlayer!!.setOnCompletionListener(object : OnCompletionListener {
                override fun onCompletion(mediaPlayer: MediaPlayer?) {
                    // TODO  异步问题直接调用了next， 加个判断
                    val process: Int = this@MusicService.curProcess
                    if (process > 0) {
                        // 当歌曲播放完后，应进行下一首播放
                        next()
                    }
                }
            })
            msongs = ArrayList<Songs>()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return MusicBind(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (mediaPlayer != null) {
            mediaPlayer!!.stop()
            mediaPlayer!!.release()
            mediaPlayer = null
        }
    }

    private fun updateMusicList(msongs: MutableList<Songs>) {
        this.msongs = msongs
    }

    private fun updateCurrentIndex(currentIndex: Int) {
        if (msongs.isNullOrEmpty()) {
            return
        }
        if (currentIndex >= msongs!!.size || currentIndex < 0) {
            return
        }
        this.currentIndex = currentIndex
        // 播放该条歌曲
        val song = msongs!!.get(currentIndex)
        val songUrl = song.url ?: ""
        try {
            // 先释放资源
            try {
                mediaPlayer!!.stop()
            } catch (ignored: IllegalStateException) {
            }
            mediaPlayer!!.reset()
            // 如果歌曲没有音频后缀 .m4a则为无效歌曲，如：http://isure.stream.qqmusic.qq.com/
            if (songUrl.isEmpty() || songUrl == "http://isure.stream.qqmusic.qq.com/") {
                next()
            } else {
                // 再开启新的播放
                mediaPlayer!!.setDataSource(songUrl)

                // 使用异步缓冲
                mediaPlayer!!.prepareAsync()

                mediaPlayer!!.setOnPreparedListener(object : OnPreparedListener {
                    override fun onPrepared(mp: MediaPlayer?) {
                        mediaPlayer!!.start()
                        // 缓冲完，同步歌曲信息
                        if (myPlayerListener != null) {
                            myPlayerListener!!.onPlay(currentIndex, this@MusicService.curSong)
                        }
                    }
                })
            }
        } catch (e: IOException) {
            throw RuntimeException(e)
        }
    }

    val isPlaying: Boolean
        get() = mediaPlayer?.isPlaying == true

    fun pause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        }
    }

    fun play() {
        val player = mediaPlayer ?: return
        if (!player.isPlaying) {
            player.start()
        }
    }

    // 上一首
    fun previous() {
        // 当播放下一首时，应对播放模式进行判断
        // 循环播放
        if (curPlayMode == PlayMode.PLAY_MODE_LOOP) {
            updateCurrentIndex(currentIndex)
            // 随机播放
        } else if (curPlayMode == PlayMode.PLAY_MODE_RANDOM) {
            val preRandomIndex = this.random
            updateCurrentIndex(preRandomIndex)
            // 顺序播放
        } else {
            var preIndex = currentIndex - 1
            if (preIndex < 0) {
                preIndex = msongs!!.size - 1
            }
            updateCurrentIndex(preIndex)
        }
        if (myPlayerListener != null) {
            myPlayerListener!!.onPre(currentIndex, this.curSong)
        }
    }

    // 下一首
    fun next() {
        // 当播放下一首时，应对播放模式进行判断
        // 循环播放
        if (curPlayMode == PlayMode.PLAY_MODE_LOOP) {
            updateCurrentIndex(currentIndex)
            // 随机播放
        } else if (curPlayMode == PlayMode.PLAY_MODE_RANDOM) {
            val nextRandomIndex = this.random
            updateCurrentIndex(nextRandomIndex)
            // 顺序播放
        } else {
            var nextIndex = currentIndex + 1
            if (nextIndex > msongs!!.size - 1) {
                nextIndex = 0
            }
            updateCurrentIndex(nextIndex)
        }

        if (myPlayerListener != null) {
            myPlayerListener!!.onNext(currentIndex, this.curSong)
        }
    }

    private val random: Int
        get() {
            val random = Random()
            return random.nextInt(msongs!!.size)
        }
    val curSong: Ablums.Songs?
        // 获取当前歌曲
        get() {
            if (msongs.isNullOrEmpty()) {
                return null
            }
            if (currentIndex < 0 || currentIndex >= msongs!!.size) {
                return null
            }
            return msongs!!.get(currentIndex)
        }

    private val curProcess: Int
        // 返回播放器进度
        get() = mediaPlayer?.currentPosition ?: 0
    private val duration: Int
        // 返回歌曲总时长
        get() = mediaPlayer?.duration ?: 0

    // 拖拽后，设置进度
    fun seekTo(progress: Int) {
        mediaPlayer!!.seekTo(progress)
    }

    // 设置播放模式
    private fun setPlayMode(mode: Int) {
        this.curPlayMode = mode
    }

    fun setMyPlayerListener(PlayerListener: MyPlayerListener?) {
        this.myPlayerListener = PlayerListener
    }

    inner class MusicBind(private val musicService: MusicService) : Binder() {
        fun startPlay() {
        }

        fun updateMusicList(msongs: MutableList<Songs>) {
            musicService.updateMusicList(msongs)
        }

        fun updateCurrentIndex(currentIndex: Int) {
            musicService.updateCurrentIndex(currentIndex)
        }

        val isPlaying: Boolean
            get() = musicService.isPlaying

        fun pause() {
            musicService.pause()
        }

        fun play() {
            musicService.play()
        }

        // 上一首
        fun previous() {
            musicService.previous()
        }

        // 下一首
        fun next() {
            musicService.next()
        }

        val curSong: Ablums.Songs?
            // 获取当前是哪首歌
            get() = musicService.curSong
        val curProcess: Int
            get() = musicService.curProcess
        val duration: Int
            get() = musicService.duration

        fun seekTo(progress: Int) {
            musicService.seekTo(progress)
        }

        // 设置播放模式
        fun setPlayMode(mode: Int) {
            musicService.setPlayMode(mode)
        }

        fun setMyPlayerListener(PlayerListener: MyPlayerListener?) {
            musicService.setMyPlayerListener(PlayerListener)
        }
    }
}
