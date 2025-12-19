package com.example.catmusic.app

import android.net.Uri

object NavDestinations {
    const val WELCOME = "welcome"
    const val HOME = "home"
    const val PLAYER = "player"

    object SongList {
        const val route = "songList?id={id}&title={title}&pic={pic}"
        fun createRoute(id: Long, title: String, picUrl: String): String {
            return "songList?id=$id&title=${Uri.encode(title)}&pic=${Uri.encode(picUrl)}"
        }
    }
}

