package com.example.catmusic.lyric

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import com.example.catmusic.R
import com.example.catmusic.bean.LyricBean

class LyricView : AppCompatTextView {
    var mActiveLyricColor: Int = 0
    var mActiveLyricFontSize: Float = 0f
    var mLyricColor: Int = 0
    var mLyricFontSize: Float = 0f
    var mPaint: Paint? = null
    var mHalfViewW: Int = 0
    var mHalfViewH: Int = 0
    var mLyricLineHeight: Float = 0f
    var mCurrentLine: Int = 0
    var mLyricList: MutableList<LyricBean> = ArrayList()

    constructor(context: Context) : super(context) {
        init()
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init()
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(
        context,
        attrs,
        defStyleAttr
    ) {
        init()
    }

    private fun init() {
        // 初始化高亮歌词颜色和字体大小
        mActiveLyricColor = getResources().getColor(R.color.theme)
        mActiveLyricFontSize = getResources().getDimension(R.dimen.T2)
        // 正常歌词颜色和字体大小
        mLyricColor = getResources().getColor(R.color.t3color)
        mLyricFontSize = getResources().getDimension(R.dimen.T3)
        // 初始化画笔
        mPaint = Paint()
        mPaint!!.setColor(mActiveLyricColor)
        mPaint!!.setTextSize(mActiveLyricFontSize)
        mPaint!!.setAntiAlias(true)


        // 行高
        mLyricLineHeight = getResources().getDimension(R.dimen.lyric_line_height)
        // 初始化高亮行
        mCurrentLine = 0
    }

    fun setLyricData(lyricData: List<LyricBean>) {
        this.mLyricList = lyricData.toMutableList()
    }

    // 按行滚动歌词
    fun roll(currentTime: Int, durationTime: Int) {
        for (i in mLyricList.indices) {
            val startPoint = mLyricList[i].startPoint
            val nextPoint: Int
            if (i == mLyricList.size - 1) {
                nextPoint = durationTime
            } else {
                nextPoint = mLyricList[i + 1].startPoint
            }

            if (currentTime >= startPoint && currentTime < nextPoint) {
                mCurrentLine = i
                break
            }
        }
        // 从新绘制当前画布
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        mHalfViewW = w / 2
        mHalfViewH = h / 2
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // drawSingleText(canvas);
        drawMultiText(canvas)
    }

    // 绘制单行歌词
    private fun drawSingleText(canvas: Canvas) {
        val text = "歌词加载中......."
        // 设置歌词位置
        // x =   view.width/2 - text.width/2      y =  view.height/2 + text.height/2
        // text.width  text.height
        val rect = Rect()
        mPaint!!.getTextBounds(
            text,
            0,
            text.length,
            rect
        ) // rect引用传递，传递进去则rect具有left top right bottom值
        val mHalfTextH = rect.height() / 2
        val drawY = mHalfViewH + mHalfTextH
        drawHorizonal(canvas, text, drawY)
    }

    // 绘制多行文字
    private fun drawMultiText(canvas: Canvas) {
        if (mLyricList.size == 0) return
        // 居中行歌词
        val text = mLyricList[mCurrentLine].lyric.orEmpty()
        // 设置歌词位置
        // x =   view.width/2 - text.width/2      y =  view.height/2 + text.height/2
        // text.width  text.height
        val rect = Rect()
        mPaint!!.getTextBounds(
            text,
            0,
            text.length,
            rect
        ) // rect引用传递，传递进去则rect具有left top right bottom值
        val mHalfTextH = rect.height() / 2
        val centerY = mHalfViewH + mHalfTextH
        // 绘制歌词
        for (i in mLyricList.indices) {
            if (i == mCurrentLine) {
                mPaint!!.setColor(mActiveLyricColor)
                mPaint!!.setTextSize(mActiveLyricFontSize)
            } else {
                mPaint!!.setColor(mLyricColor)
                mPaint!!.setTextSize(mLyricFontSize)
            }
            // 其它歌词 y轴位置    drawY=  居中行y + （绘制行号 - 居中行号）* 行高
            val drawY = (centerY + (i - mCurrentLine) * mLyricLineHeight).toInt()
            drawHorizonal(canvas, mLyricList[i].lyric.orEmpty(), drawY)
        }
    }

    private fun drawHorizonal(canvas: Canvas, text: String, drawY: Int) {
        val mHalfTextW = (mPaint!!.measureText(text, 0, text.length) / 2).toInt()
        val drawX = mHalfViewW - mHalfTextW
        canvas.drawText(text, drawX.toFloat(), drawY.toFloat(), mPaint!!)
    }
}
