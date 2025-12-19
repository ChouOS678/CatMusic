package com.example.catmusic.ui.activity

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager.widget.ViewPager.OnPageChangeListener
import com.example.catmusic.R
import com.example.catmusic.adapter.AblumsRecycleViewAdapter
import com.example.catmusic.adapter.LooperPagerAdapter
import com.example.catmusic.arch.Resource
import com.example.catmusic.bean.Recommend
import com.example.catmusic.bean.Recommend.Result.Sliders
import com.example.catmusic.ui.activity.MyViewPager.OnViewPagerTouchListener
import com.example.catmusic.viewmodel.HomeViewModel

class HomeActivity : BaseActivity(), OnViewPagerTouchListener, OnPageChangeListener {
    private var mlooperPager: MyViewPager? = null
    private var mLooperPagerAdaper: LooperPagerAdapter? = null
    private var sliders: List<Sliders> = emptyList()
    private var albums: List<Recommend.Result.Albums> = emptyList()
    private var homeViewModel: HomeViewModel? = null
    private var mhandler: Handler? = null
    private var mIsTouch = false
    private var mDotWrap: LinearLayout? = null
    private var mRecyclerView: RecyclerView? = null
    private var mStatusView: TextView? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mhandler = Handler(Looper.getMainLooper())
        setContentView(R.layout.activity_home)
        // 第一步： 初始化TabBar 和获取所用到的控件
        initTabBar(false, "乐猫音乐", true)

        initView()
        // 第二步： 初始化轮播图数据
        initRecommendData()
    }

    //  初始化视图
    private fun initView() {
        mlooperPager = findViewById(R.id.looper_pager)
        mRecyclerView = findViewById(R.id.ablums_list)
        mStatusView = findViewById(R.id.home_status)

        mRecyclerView?.layoutManager = LinearLayoutManager(this)
        mRecyclerView?.adapter = AblumsRecycleViewAdapter(this, albums)
    }

    // 初始化推荐歌曲数据
    private fun initRecommendData() {
        homeViewModel = ViewModelProvider(this).get<HomeViewModel>(HomeViewModel::class.java)
        homeViewModel!!.getRecommend().observe(this, Observer { resource: Resource<Recommend>? ->
            if (resource == null) {
                return@observe
            }
            if (resource.status == Resource.Status.LOADING) {
                if (mStatusView != null) {
                    mStatusView!!.setVisibility(View.VISIBLE)
                    mStatusView!!.setText("加载中...")
                }
                return@observe
            }
            if (resource.status == Resource.Status.ERROR) {
                if (mStatusView != null) {
                    mStatusView!!.setVisibility(View.VISIBLE)
                    val error = resource.error
                    val detail =
                        if (error == null) "" else (error.javaClass.getSimpleName() + (if (error.message == null) "" else (": " + error.message)))
                    mStatusView!!.setText(if (detail.isEmpty()) "加载失败，请检查网络" else ("加载失败\n" + detail))
                }
                if (resource.error != null) {
                    Log.e(TAG, "loadRecommend failed", resource.error)
                }
                return@observe
            }
            if (resource.status != Resource.Status.SUCCESS || resource.data == null) {
                return@observe
            }

            val data = resource.data
            if (data.result == null) {
                if (mStatusView != null) {
                    mStatusView!!.setVisibility(View.VISIBLE)
                    mStatusView!!.setText("接口返回空数据")
                }
                return@observe
            }
            sliders = data.result?.sliders.orEmpty().filterNotNull()
            albums = data.result?.albums.orEmpty().filterNotNull()
            if (sliders.isNotEmpty()) {
                initLooperPage()
            }
            initAblumsRecycleAdapter()
            if (mStatusView != null) {
                mStatusView!!.setVisibility(View.GONE)
            }
        })
        homeViewModel!!.loadRecommend()
    }

    private fun initAblumsRecycleAdapter() {
        mRecyclerView?.adapter = AblumsRecycleViewAdapter(this, albums)
    }

    private fun initLooperPage() {
        /**
         * 设置适配器
         */
        mLooperPagerAdaper = LooperPagerAdapter(this, sliders)
        mlooperPager?.adapter = mLooperPagerAdaper
        mlooperPager?.addOnPageChangeListener(this)
        mlooperPager?.OnViewPagerTouchListener(this)

        /**
         * 根据图片数量生成 dot
         */
        mDotWrap = findViewById<LinearLayout>(R.id.dot_wrap)
        insertPoint()
        // 初始默认显示 2000*size页
        val size = mLooperPagerAdaper?.realSize ?: 0
        if (size > 0) {
            mlooperPager?.setCurrentItem(2000 * size, false)
        }
    }

    //  根据sliders的数量，动态生成轮播图指示器
    private fun insertPoint() {
        mDotWrap?.removeAllViews()
        for (i in sliders.indices) {
            val dot = View(this)
            val layoutParams = LinearLayout.LayoutParams(40, 40)
            layoutParams.leftMargin = 5
            dot.setBackground(ContextCompat.getDrawable(this, R.drawable.shap_pointer))
            dot.setLayoutParams(layoutParams)
            mDotWrap?.addView(dot)
        }
    }

    // 当切换到应用窗口，执行定时自动播放操作
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (mhandler != null) {
            mhandler!!.post(mLooperTask)
        }
    }

    // 当窗口失去焦点，删除自动播放操作（轮播图停止播放）
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (mhandler != null) {
            mhandler!!.removeCallbacks(mLooperTask)
        }
    }

    /**
     * 自动切换实现逻辑
     */
    private val mLooperTask: Runnable = object : Runnable {
        override fun run() {
            if (!mIsTouch) {
                val pager = mlooperPager ?: return
                var currentItem = pager.currentItem
                pager.setCurrentItem(++currentItem, true)
            }
            mhandler?.postDelayed(this, (3 * 1000).toLong())
        }
    }

    //     当用户触摸轮播图，设置flag，控制轮播图停止滚动
    override fun onPagerTouch(isTouch: Boolean) {
        mIsTouch = isTouch
    }

    override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
    }

    /**
     * ViewPager 滚动结束的回调方法
     */
    override fun onPageSelected(position: Int) {
        val realPosition: Int
        val size = mLooperPagerAdaper?.realSize ?: 0
        if (size != 0) {
            realPosition = position % size
        } else {
            realPosition = 0
        }
        setSlectDot(realPosition)
    }

    // 当前滚动的轮播指示器设置 R.drawable.shap_pointer_selector  其它轮播图指示器按钮设置R.drawable.shap_pointer
    private fun setSlectDot(realPosition: Int) {
        val wrap = mDotWrap ?: return
        for (i in 0 until wrap.childCount) {
            val dot = wrap.getChildAt(i)
            if (i != realPosition) {
                dot.setBackgroundResource(R.drawable.shap_pointer)
            } else {
                dot.setBackgroundResource(R.drawable.shap_pointer_selector)
            }
        }
    }

    override fun onPageScrollStateChanged(state: Int) {
    }

    override fun onPagerTouch(isTouch: Boolean?) {
        TODO("Not yet implemented")
    }

    companion object {
        private const val TAG = "HomeActivity"
    }
}
