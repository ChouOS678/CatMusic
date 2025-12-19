package com.example.catmusic.ui.activity

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.example.catmusic.R

class WelcomeActivity : AppCompatActivity() {
    private var mBtnSkip: Button? = null
    private val mHandler = Handler(Looper.getMainLooper())
    private val mRunnableToLogin: Runnable = object : Runnable {
        override fun run() {
            toLoginActivity()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_welcome)
        initView()
        initEvent()
        mHandler.postDelayed(mRunnableToLogin, 3000)
    }

    private fun initEvent() {
        mBtnSkip!!.setOnClickListener(object : View.OnClickListener {
            override fun onClick(view: View?) {
                // 点击按钮，就应该取消自动跳转
                mHandler.removeCallbacks(mRunnableToLogin)
                toLoginActivity()
            }
        })
    }

    private fun initView() {
        mBtnSkip = findViewById<Button>(R.id.skip_btn)
    }

    /*
     * 跳转到主页的方法
     * */
    private fun toLoginActivity() {
        val intent = Intent(this, HomeActivity::class.java)
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        mHandler.removeCallbacks(mRunnableToLogin)
    }
}
