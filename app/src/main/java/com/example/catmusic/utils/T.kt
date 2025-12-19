package com.example.catmusic.utils

import android.content.Context
import android.widget.Toast

object T {
    private var toast: Toast? = null

    fun showToast(content: String?) {
        toast!!.setText(content)
        toast!!.show()
    }

    fun init(context: Context?) {
        toast = Toast.makeText(
            context,
            "",
            Toast.LENGTH_SHORT
        )
    }
}
