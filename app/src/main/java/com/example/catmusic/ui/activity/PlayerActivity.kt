package com.example.catmusic.ui.activity

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.SeekBar.OnSeekBarChangeListener
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import com.example.catmusic.R
import com.example.catmusic.arch.Resource
import com.example.catmusic.bean.Ablums.Songs
import com.example.catmusic.bean.LyricBean
import com.example.catmusic.bean.LyricResponse
import com.example.catmusic.listener.MyPlayerListener
import com.example.catmusic.lyric.LyricView
import com.example.catmusic.service.MusicService
import com.example.catmusic.service.MusicService.MusicBind
import com.example.catmusic.utils.PlayMode
import com.example.catmusic.utils.TimeUtils
import com.example.catmusic.viewmodel.PlayerViewModel
import com.squareup.picasso.Picasso
import java.util.Timer
import java.util.TimerTask
import java.util.regex.Pattern

class PlayerActivity : AppCompatActivity() {
    var song_thumbnail: ImageView? = null
    var play_btn: ImageView? = null
    var next_btn: ImageView? = null
    var pre_btn: ImageView? = null
    var song_title: TextView? = null
    var current_time: TextView? = null
    var duration_time: TextView? = null
    var currentIndex: Int = 0
    var process_bar: SeekBar? = null
    var mCurSong: Songs? = null
    var timer: Timer? = null
    var isDragBar: Boolean = false // 标记是否在拖动进度条
    var musicBind: MusicBind? = null

    // 标记当前播放模式
    var currentPlayMode: Int = PlayMode.PLAY_MODE_ORDER

    private var msongs: MutableList<Songs> = mutableListOf()

    var loop_btn: ImageView? = null
    var random_btn: ImageView? = null

    var lyricView: LyricView? = null
    private var viewModel: PlayerViewModel? = null

    var mLyricList: MutableList<LyricBean?> = ArrayList<LyricBean?>()

    // service连接器
    private val conn: ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(componentName: ComponentName?, iBinder: IBinder?) {
            // 传递者
            musicBind = iBinder as MusicBind
            musicBind!!.updateMusicList(msongs)
            musicBind!!.updateCurrentIndex(currentIndex)
            musicBind!!.setPlayMode(currentPlayMode)
            mCurSong = msongs[currentIndex]

            // 获取当前歌曲歌词
            getCurrentLyric(mCurSong!!.mid)

            musicBind!!.setMyPlayerListener(object : MyPlayerListener {
                override fun onComplete(songIndex: Int, song: Songs?) {
                }

                override fun onNext(songIndex: Int, song: Songs) {
                    currentIndex = songIndex
                    mCurSong = song
                    setCurrentSongInfo()

                    updateProcess()
                    getCurrentLyric(mCurSong!!.mid)
                    // 如果原本是暂停状态，上下歌曲切换是播放状态，所以应该将图标的状态切换成播放状态
                    play_btn!!.setImageResource(R.drawable.pause_active)
                }

                override fun onPre(songIndex: Int, song: Songs) {
                    currentIndex = songIndex
                    mCurSong = song
                    setCurrentSongInfo()

                    updateProcess()
                    getCurrentLyric(mCurSong!!.mid)
                    play_btn!!.setImageResource(R.drawable.pause_active)
                }

                override fun onPause(songIndex: Int, song: Songs?) {
                }

                override fun onPlay(songIndex: Int, song: Songs?) {
                    updateProcess()
                }
            })
            setCurrentSongInfo()
            updateProcess()
        }

        private fun getCurrentLyric(mid: String?) {
            if (viewModel != null) {
                viewModel!!.loadLyric(mid)
            }
        }

        override fun onServiceDisconnected(componentName: ComponentName?) {
        }
    }

    private fun updateProcess() {
        // 获取歌曲当前时间
        val process = musicBind!!.getCurProcess()
        current_time!!.setText(TimeUtils.milltoTimeFormat(process))

        // 获取总时间
        val duration = musicBind!!.getDuration()
        duration_time!!.setText(TimeUtils.milltoTimeFormat(duration))

        // 更新进度条
        process_bar!!.setMax(duration)
        process_bar!!.setProgress(process)

        // 每隔200毫秒获取最新播放进度
        timer = Timer()
        timer!!.schedule(object : TimerTask() {
            override fun run() {
                val process = musicBind!!.getCurProcess()
                // Android不允许在子线程修改UI  timer是子线程
                runOnUiThread(object : Runnable {
                    override fun run() {
                        // 只有当没有拖拽进度条的时候， 才更新进度
                        if (!isDragBar) {
                            process_bar!!.setProgress(process)
                            lyricView!!.roll(musicBind!!.getCurProcess(), musicBind!!.getDuration())
                        }
                    }
                })
            }
        }, 0, 200)
    }

    // 设置当前歌曲的UI界面信息
    private fun setCurrentSongInfo() {
        Picasso.get().load(mCurSong!!.pic).into(song_thumbnail)
        song_title!!.setText(mCurSong!!.name)
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)
        viewModel = ViewModelProvider(this).get<PlayerViewModel?>(PlayerViewModel::class.java)
        initView()
        // 拿到当前播放歌曲信息：歌曲名、url、歌曲封面等信息
        val intent = getIntent()
        msongs = (intent.getSerializableExtra("msongs") as? MutableList<Songs>) ?: mutableListOf()
        currentIndex = intent.getIntExtra("current_index", 0)
        if (msongs.isEmpty()) {
            Toast.makeText(this, "没有可播放的歌曲", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        if (currentIndex < 0 || currentIndex >= msongs.size) {
            currentIndex = 0
        }

        // 绑定Service
        startMusicService()
        // 初始化事件
        initEvent()
    }

    private fun initView() {
        song_thumbnail = findViewById<ImageView>(R.id.song_thumbnail)
        song_title = findViewById<TextView>(R.id.song_title)
        play_btn = findViewById<ImageView>(R.id.play_btn)
        pre_btn = findViewById<ImageView>(R.id.pre_btn)
        next_btn = findViewById<ImageView>(R.id.next_btn)
        current_time = findViewById<TextView>(R.id.current_time)
        duration_time = findViewById<TextView>(R.id.duration)
        process_bar = findViewById<SeekBar>(R.id.seek_bar)
        loop_btn = findViewById<ImageView>(R.id.loop_btn)
        random_btn = findViewById<ImageView>(R.id.random_btn)
        lyricView = findViewById<LyricView>(R.id.lyric)

        viewModel!!.getLyric().observe(this, Observer { resource: Resource<LyricResponse?>? ->
            if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null) {
                return@observe
            }
            val result = resource.data!!.result
            val lyric = if (result != null && result.lyric != null) result.lyric else ""

            val regex = "\\[([^\\[a-z]+)\\]([^\\[\\n]+)"
            val pattern = Pattern.compile(regex)
            val matcher = pattern.matcher(lyric)
            mLyricList.clear()
            while (matcher.find()) {
                val time = matcher.group(1)
                val lyricText = matcher.group(2)
                Log.d("lyric", time + "-" + lyricText)
                mLyricList.add(LyricBean(TimeUtils.fromatTimeTomill(time), lyricText))
            }
            lyricView!!.setLyricData(mLyricList)
        })
    }

    private fun initEvent() {
        play_btn!!.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                // 首先从服务中拿到播放器的播放状态
                if (musicBind!!.isPlaying) {
                    musicBind!!.pause() // 暂停
                    play_btn!!.setImageResource(R.drawable.play_active)
                } else {
                    // 播放
                    musicBind!!.play()
                    play_btn!!.setImageResource(R.drawable.pause_active)
                }
            }
        })
        val preHandler = Handler(Looper.getMainLooper())
        val preSongRunnable: Runnable = object : Runnable {
            override fun run() {
                musicBind!!.previous()
                mCurSong = musicBind!!.getCurSong()
                setCurrentSongInfo()
                updateProcess()
            }
        }
        pre_btn!!.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                // 移除之前的任务，确保不会执行
                preHandler.removeCallbacks(preSongRunnable)

                //设置延迟执行下一首歌曲的任务
                preHandler.postDelayed(preSongRunnable, 200)
            }
        })

        val nextHandler = Handler(Looper.getMainLooper())
        val nextSongRunnable: Runnable = object : Runnable {
            override fun run() {
                musicBind!!.next()
                mCurSong = musicBind!!.getCurSong()
                setCurrentSongInfo()
                updateProcess()
            }
        }

        next_btn!!.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                // 移除之前的任务，确保不会执行
                nextHandler.removeCallbacks(nextSongRunnable)

                //设置延迟执行下一首歌曲的任务
                nextHandler.postDelayed(nextSongRunnable, 200)
            }
        })
        // 对进度条的拖拽进行监听
        process_bar!!.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            // 手拖拽和播放器播放改变都会执行此方法
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, b: Boolean) {
                // 当用户拖拽进度条到某个位置， 需要将拖拽的值传递到MusicService中
                current_time!!.setText(TimeUtils.milltoTimeFormat(progress))
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isDragBar = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                isDragBar = false
                musicBind!!.seekTo(seekBar.getProgress())
            }
        })
        // 播放模式  循环播放
        loop_btn!!.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                if (currentPlayMode != PlayMode.PLAY_MODE_LOOP) {
                    currentPlayMode = PlayMode.PLAY_MODE_LOOP
                    musicBind!!.setPlayMode(PlayMode.PLAY_MODE_LOOP)
                    loop_btn!!.setImageResource(R.drawable.loop_active)
                    random_btn!!.setImageResource(R.drawable.random)
                    Toast.makeText(this@PlayerActivity, "循环播放", Toast.LENGTH_SHORT).show()
                } else {
                    currentPlayMode = PlayMode.PLAY_MODE_ORDER
                    musicBind!!.setPlayMode(PlayMode.PLAY_MODE_ORDER)
                    loop_btn!!.setImageResource(R.drawable.loop)
                    Toast.makeText(this@PlayerActivity, "顺序播放", Toast.LENGTH_SHORT).show()
                }
            }
        })
        // 随机播放
        random_btn!!.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                if (currentPlayMode != PlayMode.PLAY_MODE_RANDOM) {
                    currentPlayMode = PlayMode.PLAY_MODE_RANDOM
                    musicBind!!.setPlayMode(PlayMode.PLAY_MODE_RANDOM)
                    random_btn!!.setImageResource(R.drawable.random_active)
                    loop_btn!!.setImageResource(R.drawable.loop)
                    Toast.makeText(this@PlayerActivity, "随机播放", Toast.LENGTH_SHORT).show()
                } else {
                    currentPlayMode = PlayMode.PLAY_MODE_ORDER
                    musicBind!!.setPlayMode(PlayMode.PLAY_MODE_ORDER)
                    random_btn!!.setImageResource(R.drawable.random)
                    Toast.makeText(this@PlayerActivity, "顺序播放", Toast.LENGTH_SHORT).show()
                }
            }
        })
    }

    // 启动服务
    private fun startMusicService() {
        val intent = Intent(this, MusicService::class.java)
        bindService(intent, conn, BIND_AUTO_CREATE)
        startService(intent)
    }

    //     当页面销毁的时候，释放关闭timer
    override fun onDestroy() {
        super.onDestroy()
        if (timer != null) {
            timer!!.cancel()
            timer = null
        }
    }
}
