package com.example.catmusic.utils

object TimeUtils {
    fun milltoTimeFormat(timeMill: Int): String {
        val seconds = timeMill / 1000

        val minute = seconds / 60

        val second = seconds % 60

        var strsecond = ""
        if (second < 10) {
            strsecond = "0" + second
        } else {
            strsecond = second.toString() + ""
        }

        var strminute = ""
        if (minute < 10) {
            strminute = "0" + minute
        } else {
            strminute = minute.toString() + ""
        }

        return strminute + ":" + strsecond
    }

    fun fromatTimeTomill(time: String): Int {
        val parts: Array<String?> =
            time.split(":".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        val minutes = parts[0]!!.toInt()

        // Splitting seconds and milliseconds
        val secondsAndMillis: Array<String?> =
            parts[1]!!.split("\\.".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
        val seconds = secondsAndMillis[0]!!.toInt()

        // Calculate total seconds
        val totalSeconds = (minutes * 60 + seconds) * 1000
        return totalSeconds
    }
}
