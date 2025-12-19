package com.example.catmusic.adapter

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.viewpager.widget.PagerAdapter
import com.example.catmusic.R
import com.example.catmusic.bean.Recommend.Result.Sliders
import com.squareup.picasso.Picasso

class LooperPagerAdapter
/**
 * @param mContext  上下文
 * @param sliders 轮播图数据
 */(private val context: Context, private val sliders: List<Sliders>) : PagerAdapter() {
    // 设置轮播图数量， return Integer.MAX_VALUE 表示返回无穷多屏(其实是伪循环播放)
    override fun getCount(): Int {
        return if (sliders.isEmpty()) 0 else Int.MAX_VALUE
    }

    // 它在每次滑动页面时调用，position为滑动到当前页的索引
    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        if (sliders.isEmpty()) {
            val imageView = ImageView(context)
            container.addView(imageView)
            return imageView
        }
        val realPosition = position % sliders.size
        val imageView = ImageView(context)
        // Picasso 是一个在 Android 开发中广泛使用的图像加载库。
        Picasso.get().load(sliders[realPosition].pic).placeholder(R.drawable.loading)
            .into(imageView)
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP)
        container.addView(imageView)
        return imageView
    }

    override fun destroyItem(container: ViewGroup, position: Int, `object`: Any) {
        // super.destroyItem(container, position, object);
        container.removeView(`object` as View)
    }

    override fun isViewFromObject(view: View, `object`: Any): Boolean {
        return view === `object`
    }

    val realSize: Int
        //     返回sliders的数量
        get() = sliders.size
}
