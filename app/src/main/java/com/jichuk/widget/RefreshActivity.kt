package com.jichuk.widget

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView

/**
 * 위젯을 누르면 잠깐 뜨는 투명 화면.
 * 화면에 떠 있는 동안 네이버를 확실하게 새로 읽고, 위젯을 갱신한 뒤 바로 닫힌다.
 */
class RefreshActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density

        val root = FrameLayout(this)
        val label = TextView(this).apply {
            text = "🚇 네이버에서 불러오는 중…"
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding((20 * d).toInt(), (12 * d).toInt(), (20 * d).toInt(), (12 * d).toInt())
            background = GradientDrawable().apply {
                setColor(0xE61C1C1E.toInt())
                cornerRadius = 24 * d
            }
        }
        root.addView(label, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply { bottomMargin = (120 * d).toInt() })
        setContentView(root)

        TrainWidgetProvider.showLoading(this)
        NaverFetcher.fetch(this, root) { result, error ->
            TrainWidgetProvider.render(applicationContext, result?.trains, error)
            finish()
            overridePendingTransition(0, 0)
        }
    }
}
