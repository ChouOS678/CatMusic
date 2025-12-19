package com.example.catmusic.adapter

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.catmusic.R
import com.example.catmusic.bean.Ablums.Songs
import com.example.catmusic.ui.activity.PlayerActivity
import com.squareup.picasso.Picasso
import java.io.Serializable

class SongsRecycleViewAdapter(
    private val mContext: Context,
    private val msongs: MutableList<Songs>?
) : RecyclerView.Adapter<SongsRecycleViewAdapter.ViewHolder?>() {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view =
            LayoutInflater.from(parent.getContext()).inflate(R.layout.songs_list, parent, false)
        val holder: ViewHolder = SongsRecycleViewAdapter.ViewHolder(view)
        return holder
    }

    override fun onBindViewHolder(holder: ViewHolder, @SuppressLint("RecyclerView") position: Int) {
        if (msongs == null || msongs.isEmpty()) {
            return
        }
        // 当前渲染item的索引
        val song = msongs.get(position)
        Picasso.get().load(song.getPic()).placeholder(R.drawable.loading).into(holder.mSong_icon)
        holder.mSinger.setText(song.getSinger())
        holder.mSong_title.setText(song.getName())

        holder.itemContainer.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                // 点击的歌曲传递到播放页面
                val intent = Intent(mContext, PlayerActivity::class.java)
                intent.putExtra("current_index", position)
                intent.putExtra("msongs", msongs as Serializable?)
                mContext.startActivity(intent)
            }
        })
    }

    override fun getItemCount(): Int {
        return if (msongs == null) 0 else msongs.size
    }

    internal inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        var mSong_icon: ImageView?
        var mSong_title: TextView
        var mSinger: TextView
        var itemContainer: LinearLayout

        init {
            mSong_icon = itemView.findViewById<ImageView?>(R.id.song_icon)
            mSong_title = itemView.findViewById<TextView>(R.id.song_title)
            mSinger = itemView.findViewById<TextView>(R.id.singer)

            itemContainer = itemView.findViewById<LinearLayout>(R.id.item_container)
        }
    }
}
