package com.example.catmusic.adapter

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.catmusic.R
import com.example.catmusic.bean.Recommend
import com.example.catmusic.ui.activity.SongListActivity
import com.squareup.picasso.Picasso

class AblumsRecycleViewAdapter(
    private val context: Context,
    private val albums: List<Recommend.Result.Albums>
) : RecyclerView.Adapter<AblumsRecycleViewAdapter.ViewHolder>() {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.ablums_list, parent, false)
        return ViewHolder(view)
    }

    // 当列表项出现在可视区， 就会执行一次
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val ablum = albums[position]

        Picasso.get().load(ablum.pic).placeholder(R.drawable.loading).into(holder.ablumsIcon)

        holder.ablumsTitle.text = ablum.title ?: ""
        holder.ablumsDescription.text = ablum.title ?: ""

        holder.itemView.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                val intent = Intent(context, SongListActivity::class.java)
                intent.putExtra("ablumId", ablum.id)
                intent.putExtra("albumPic", ablum.pic)
                intent.putExtra("albumTitle", ablum.title)
                context.startActivity(intent)
            }
        })
    }

    override fun getItemCount(): Int {
        return albums.size
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ablumsIcon: ImageView = itemView.findViewById(R.id.ablums_icon)
        val ablumsTitle: TextView = itemView.findViewById(R.id.ablums_title)
        val ablumsDescription: TextView = itemView.findViewById(R.id.ablums_des)

        // itemView为布局文件
    }
}
