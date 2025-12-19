package com.example.catmusic.ui.activity

import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.catmusic.R
import com.example.catmusic.adapter.SongsRecycleViewAdapter
import com.example.catmusic.arch.Resource
import com.example.catmusic.bean.Ablums
import com.example.catmusic.bean.Ablums.Songs
import com.example.catmusic.bean.SongUrlsResponse
import com.example.catmusic.viewmodel.SongListViewModel
import com.squareup.picasso.Picasso

class SongListActivity : BaseActivity() {
    var albumId: Long = 0
    var albumPic: String? = null
    var albumTitle: String? = null
    var malbumPic: ImageView? = null
    var malbumTitle: TextView? = null
    var malbumTotle: TextView? = null
    var mSongsList: RecyclerView? = null
    var mSongs: MutableList<Songs?>? = null

    private var viewModel: SongListViewModel? = null
    private var songsRecycleViewAdapter: SongsRecycleViewAdapter? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_song_list)
        initTabBar(true, "歌曲列表", true)
        val intent = getIntent()
        albumId = intent.getLongExtra("ablumId", 0)
        albumPic = intent.getStringExtra("albumPic")
        albumTitle = intent.getStringExtra("albumTitle")
        initView()
        initViewModel()
        viewModel!!.loadAlbum(albumId)
    }

    private fun initSongUrl() {
        if (mSongs == null) {
            return
        }
        val mids: MutableList<String?> = ArrayList<String?>()
        for (i in mSongs!!.indices) {
            mids.add(mSongs!!.get(i)!!.mid)
        }
        viewModel!!.loadSongUrls(mids)
    }

    private fun initView() {
        malbumPic = findViewById<ImageView?>(R.id.ablum_pic)
        malbumTitle = findViewById<TextView>(R.id.ablum_title)
        malbumTotle = findViewById<TextView>(R.id.album_totel)
        mSongsList = findViewById<RecyclerView>(R.id.songs_list)
    }

    private fun initViewModel() {
        viewModel = ViewModelProvider(this).get<SongListViewModel>(SongListViewModel::class.java)

        viewModel!!.getAlbum().observe(this, Observer { resource: Resource<Ablums?>? ->
            if (resource == null) {
                return@observe
            }
            if (resource.status != Resource.Status.SUCCESS || resource.data == null) {
                return@observe
            }
            val result = resource.data!!.result
            if (result == null) {
                return@observe
            }
            mSongs = result.songs
            Picasso.get().load(albumPic).placeholder(R.drawable.loading).into(malbumPic)
            malbumTitle!!.setText(albumTitle)
            malbumTotle!!.setText("一共" + mSongs!!.size + "首歌曲")
            initSongsRecycleViewAdapter()
            initSongUrl()
        })

        viewModel!!.getSongUrls().observe(this, Observer { resource: Resource<SongUrlsResponse?>? ->
            if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null || mSongs == null) {
                return@observe
            }
            val result = resource.data!!.result
            val map = if (result != null) result.map else null
            if (map == null) {
                return@observe
            }

            for (i in mSongs!!.indices.reversed()) {
                val mid = mSongs!!.get(i)!!.mid
                val url = map.get(mid)
                if (url != null && !url.isEmpty()) {
                    mSongs!!.get(i)!!.url = url
                } else {
                    mSongs!!.removeAt(i)
                }
            }
            malbumTotle!!.setText("一共" + mSongs!!.size + "首歌曲")
            if (songsRecycleViewAdapter != null) {
                songsRecycleViewAdapter!!.notifyDataSetChanged()
            }
        })
    }

    private fun initSongsRecycleViewAdapter() {
        songsRecycleViewAdapter = SongsRecycleViewAdapter(this, mSongs)
        val linearLayoutManager = LinearLayoutManager(this)
        mSongsList!!.setLayoutManager(linearLayoutManager)
        mSongsList!!.setAdapter(songsRecycleViewAdapter)
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}
