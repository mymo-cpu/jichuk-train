package com.jichuk.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 위젯을 누를 때만 네이버를 읽어 갱신한다 (자동 갱신 없음 → 데이터 절약).
 */
class RefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REFRESH) return
        val app = context.applicationContext
        if (!TrainWidgetProvider.hasWidgets(app)) return

        TrainWidgetProvider.showLoading(app)
        val pending = goAsync()
        try {
            NaverFetcher.fetch(app) { result, error ->
                TrainWidgetProvider.render(app, result?.trains, error)
                pending.finish()
            }
        } catch (e: Exception) {
            TrainWidgetProvider.render(app, null, "불러오기 실패")
            pending.finish()
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.jichuk.widget.REFRESH"

        fun refreshNow(ctx: Context) {
            ctx.sendBroadcast(Intent(ctx, RefreshReceiver::class.java).setAction(ACTION_REFRESH))
        }

        fun cancel(ctx: Context) { /* 자동 갱신이 없으므로 할 일 없음 */ }
    }
}
