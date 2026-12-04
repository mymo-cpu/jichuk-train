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
        RefreshReceiver.refreshNow(context)
    }

    override fun onEnabled(context: Context) {
        RefreshReceiver.refreshNow(context)
    }

    override fun onDisabled(context: Context) {
        RefreshReceiver.cancel(context)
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
            val tap = PendingIntent.getBroadcast(
                ctx, 1,
                Intent(ctx, RefreshReceiver::class.java).setAction(RefreshReceiver.ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.root, tap)

            val now = SimpleDateFormat("HH:mm", Locale.KOREA).format(Date())
            views.setTextViewText(R.id.updated, if (error == null) "$now 기준 · 눌러서 갱신" else "$now ⚠ 다시 누르기")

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
