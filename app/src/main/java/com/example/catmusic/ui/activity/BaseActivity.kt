package com.example.catmusic.ui.activity

import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.IdRes
import androidx.appcompat.app.AppCompatActivity
import com.example.catmusic.R

open class BaseActivity : AppCompatActivity() {
    private var mIvBack: ImageView? = null
    private var mIvMe: ImageView? = null
    private var mTvTitle: TextView? = null

    /**
     * findViewById
     * @param id
     * @param <T>
     * @return
    </T> */
    protected fun <T : View?> fd(@IdRes id: Int): T? {
        return findViewById<T?>(id)
    }

    /**
     * 初始化NavigationBar
     * @param isShowBack
     * @param title
     * @param isShowMe
     */
    protected fun initTabBar(isShowBack: Boolean, title: String?, isShowMe: Boolean) {
        mIvBack = fd<ImageView>(R.id.tv_back)
        mTvTitle = fd<TextView>(R.id.tv_title)
        mIvMe = fd<ImageView>(R.id.tv_logo_header)

        mIvBack!!.setVisibility(if (isShowBack) View.VISIBLE else View.GONE)
        mIvMe!!.setVisibility(if (isShowMe) View.VISIBLE else View.GONE)
        mTvTitle!!.setText(title)



        mIvBack!!.setOnClickListener(object : View.OnClickListener {
            override fun onClick(v: View?) {
                onBackPressed()
            }
        })

        //        mIvMe.setOnClickListener(new View.OnClickListener() {
//            @Override
//            public void onClick(View v) {
//                startActivity(new Intent(BaseActivity.this, MeActivity.class));
//            }
//        });
    }
}
