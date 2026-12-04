package com.jichuk.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TrainWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // 처음 추가했을 때: 눌러달라는 안내만 표시 (자동으로 데이터 쓰지 않음)
        if (!context.getSharedPreferences("w", Context.MODE_PRIVATE).getBoolean("loaded", false)) {
            render(context, null, "눌러서 불러오기")
        }
    }

    companion object {
        fun hasWidgets(ctx: Context): Boolean =
            AppWidgetManager.getInstance(ctx)
                .getAppWidgetIds(ComponentName(ctx, TrainWidgetProvider::class.java)).isNotEmpty()

        /** 누르자마자 '불러오는 중' 표시 */
        fun showLoading(ctx: Context) {
            val manager = AppWidgetManager.getInstance(ctx)
            val ids = manager.getAppWidgetIds(ComponentName(ctx, TrainWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = RemoteViews(ctx.packageName, R.layout.widget_train)
            views.setTextViewText(R.id.updated, "불러오는 중…")
            manager.partiallyUpdateAppWidget(ids, views)
        }

        fun render(ctx: Context, trains: List<NaverTrain>?, error: String?) {
            val manager = AppWidgetManager.getInstance(ctx)
            val ids = manager.getAppWidgetIds(ComponentName(ctx, TrainWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val views = RemoteViews(ctx.packageName, R.layout.widget_train)

            // 위젯을 누르면 즉시 새로고침
            // 누르면 잠깐 투명 화면을 띄워 네이버를 새로 읽음 (백그라운드보다 확실함)
            val tap = PendingIntent.getActivity(
                ctx, 2,
                Intent(ctx, RefreshActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                ),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.root, tap)

            val now = SimpleDateFormat("HH:mm", Locale.KOREA).format(Date())
            views.setTextViewText(R.id.updated, if (error == null) "$now 기준 · 눌러서 갱신" else "눌러서 갱신")

            val rows = listOf(
                Triple(R.id.chrono1, R.id.status1, R.id.dest1),
                Triple(R.id.chrono2, R.id.status2, R.id.dest2)
            )
            rows.forEachIndexed { i, (chrono, status, dest) ->
                views.setViewVisibility(chrono, View.GONE)
                views.setViewVisibility(status, View.VISIBLE)
                val t = trains?.getOrNull(i)
                if (t == null) {
                    views.setTextViewText(status, "--")
                    views.setTextViewText(dest, if (i == 0) (error ?: "정보 없음") else "")
                } else {
                    views.setTextViewText(status, t.time.replace(" 후", ""))
                    val d = if (t.destination.endsWith("행")) t.destination else "${t.destination}행"
                    views.setTextViewText(dest, d)
                }
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
