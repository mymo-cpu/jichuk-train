package com.jichuk.widget

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (24 * resources.displayMetrics.density).toInt()

        val title = TextView(this).apply { text = "지축역 → 서울방향 위젯"; textSize = 22f }
        val guide = TextView(this).apply {
            text = "네이버에서 '지축역'을 검색했을 때 나오는 오금 방면 실시간 시간 2개를 그대로 보여줍니다.\n\n" +
                "1. 홈 화면 길게 누르기 → 위젯 → '지축 열차' 추가\n" +
                "2. 위젯을 누를 때마다 네이버에서 새로 불러옵니다 (자동 갱신 없음, 데이터 절약)"
            textSize = 15f
            setPadding(0, pad / 2, 0, pad / 2)
        }
        val result = TextView(this).apply { textSize = 15f; setTextIsSelectable(true); setPadding(0, pad, 0, 0) }
        val testBtn = Button(this).apply { text = "지금 네이버에서 불러오기" }

        testBtn.setOnClickListener {
            result.text = "네이버 읽는 중…"
            NaverFetcher.fetch(this, findViewById(android.R.id.content), Stations.current(this)) { r, error ->
                val lines = r?.trains?.joinToString("\n") { "${it.destination}  ${it.time}" } ?: ""
                result.text = (if (error != null) "⚠ $error\n" else "") + lines +
                    "\n\n[읽은 글자]\n" + (r?.snippet?.ifBlank { "(오금 방면 칸을 못 찾음)" } ?: "-")
                TrainWidgetProvider.render(this, r?.trains, error)
            }
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            addView(title); addView(guide); addView(testBtn); addView(result)
        }
        setContentView(ScrollView(this).apply { addView(col) })
    }
}
