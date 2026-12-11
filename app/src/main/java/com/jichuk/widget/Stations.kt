package com.jichuk.widget

import android.content.Context

/** 위젯에서 보는 역 목록. ⇄ 버튼으로 차례대로 바뀐다. */
data class Station(
    val query: String,      // 네이버 검색어
    val direction: String,  // 읽어올 칸: "○○ 방면"
    val title: String       // 위젯 왼쪽 위 제목
)

object Stations {
    val list = listOf(
        Station(query = "지축역", direction = "오금", title = "지축→서울"),
        Station(query = "동대입구역", direction = "대화", title = "동대입구→지축")
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("w", Context.MODE_PRIVATE)

    fun current(ctx: Context): Station =
        list[prefs(ctx).getInt("station", 0).coerceIn(0, list.size - 1)]

    fun toggle(ctx: Context) {
        val next = (prefs(ctx).getInt("station", 0) + 1) % list.size
        prefs(ctx).edit().putInt("station", next).apply()
    }
}
