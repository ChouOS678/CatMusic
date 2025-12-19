package com.example.catmusic.listener

import com.example.catmusic.bean.Ablums.Songs


interface MyPlayerListener {
    fun onComplete(songIndex: Int, song: Songs?)
    fun onNext(songIndex: Int, song: Songs?)
    fun onPre(songIndex: Int, song: Songs?)
    fun onPause(songIndex: Int, song: Songs?)
    fun onPlay(songIndex: Int, song: Songs?)
}
