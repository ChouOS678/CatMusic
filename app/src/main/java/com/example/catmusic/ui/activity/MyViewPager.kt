package com.example.catmusic.ui.activity

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import androidx.viewpager.widget.ViewPager

class MyViewPager : ViewPager {
    private var mTouchListener: OnViewPagerTouchListener? = null

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.getAction()) {
            MotionEvent.ACTION_DOWN -> if (mTouchListener != null) {
                mTouchListener!!.onPagerTouch(true)
            }

            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP -> if (mTouchListener != null) {
                mTouchListener!!.onPagerTouch(false)
            }
        }

        return super.onTouchEvent(ev)
    }

    fun OnViewPagerTouchListener(listener: OnViewPagerTouchListener?) {
        this.mTouchListener = listener
    }

    interface OnViewPagerTouchListener {
        fun onPagerTouch(isTouch: Boolean?)
    }
}
