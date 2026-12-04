package com.jichuk.widget

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import java.net.URLEncoder

data class NaverTrain(val destination: String, val time: String)
data class NaverResult(val trains: List<NaverTrain>, val snippet: String)

/**
 * 네이버에서 "지축역"을 검색한 화면을 보이지 않게 열고,
 * '오금 방면' 실시간 칸에 적힌 2개의 시간을 그대로 읽어온다.
 * 반드시 메인 스레드에서 호출.
 */
object NaverFetcher {

    private const val QUERY = "지축역"
    private const val DIRECTION = "오금"          // 서울방향 = 오금 방면
    private const val TIMEOUT_MS = 9_000L
    private const val POLL_MS = 600L

    private val TIME_REGEX =
        Regex("^(\\d+\\s*분(\\s*\\d+\\s*초)?(\\s*후)?|곧\\s*도착|도착|진입|전역\\s*(도착|출발|진입)|\\d+\\s*번째\\s*전역.*)$")

    @SuppressLint("SetJavaScriptEnabled")
    fun fetch(context: Context, host: ViewGroup? = null, callback: (NaverResult?, String?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        // 화면(Activity)에 붙여야 백그라운드에서 멈추지 않고 확실히 동작함
        val web = WebView(if (host != null) context else context.applicationContext)
        if (host != null) {
            web.alpha = 0f
            host.addView(web, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        // 저장된 옛날 화면 말고 항상 새로 받아오기
        web.settings.cacheMode = WebSettings.LOAD_NO_CACHE
        web.clearCache(true)
        web.webViewClient = WebViewClient()

        val start = System.currentTimeMillis()
        var done = false
        var lastSnippet = ""

        fun finish(result: NaverResult?, error: String?) {
            if (done) return
            done = true
            main.removeCallbacksAndMessages(null)
            runCatching { host?.removeView(web); web.stopLoading(); web.destroy() }
            callback(result, error)
        }

        lateinit var poll: Runnable
        poll = Runnable {
            if (done) return@Runnable
            web.evaluateJavascript("(function(){return document.body ? document.body.innerText : ''})()") { raw ->
                val text = runCatching { JSONArray("[$raw]").optString(0, "") }.getOrDefault("")
                val r = parse(text)
                if (r.snippet.isNotEmpty()) lastSnippet = r.snippet
                val elapsed = System.currentTimeMillis() - start
                when {
                    r.trains.size >= 2 -> finish(r, null)
                    r.trains.isNotEmpty() && elapsed > 5_000 -> finish(r, null)
                    elapsed > TIMEOUT_MS ->
                        if (r.trains.isNotEmpty()) finish(r, null)
                        else finish(NaverResult(emptyList(), lastSnippet), "네이버에서 시간을 못 찾음")
                    else -> main.postDelayed(poll, POLL_MS)
                }
            }
        }

        web.loadUrl(
            "https://m.search.naver.com/search.naver?query=" + URLEncoder.encode(QUERY, "UTF-8") +
                "&t=" + System.currentTimeMillis() // 매번 다른 주소 → 새 화면
        )
        main.postDelayed(poll, 1_200)
        // 어떤 경우에도 일정 시간이 지나면 끝냄 (멈춤 방지)
        main.postDelayed({
            finish(if (lastSnippet.isNotEmpty()) NaverResult(emptyList(), lastSnippet) else null, "시간 초과 - 다시 눌러주세요")
        }, TIMEOUT_MS + 3_000)
    }

    /** 화면 글자에서 '오금 방면' 칸만 잘라 시간 2개를 찾는다. */
    fun parse(pageText: String): NaverResult {
        val lines = pageText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val startIdx = lines.indexOfFirst { it.replace(" ", "").startsWith("${DIRECTION}방면") }
        if (startIdx < 0) return NaverResult(emptyList(), "")

        val block = mutableListOf<String>()
        for (i in startIdx + 1 until minOf(lines.size, startIdx + 25)) {
            val l = lines[i]
            if (l.contains("방면") || l.contains("시간표") || l.contains("첫차")) break
            block += l
        }

        val trains = mutableListOf<NaverTrain>()
        var lastDest = DIRECTION
        for (l in block) {
            // "오금 6분" 처럼 한 줄에 같이 있는 경우
            val inline = Regex("^(\\S+)\\s+(\\d+\\s*분.*|곧\\s*도착|도착|진입)$").find(l)
            when {
                TIME_REGEX.matches(l) -> trains += NaverTrain(lastDest, l)
                inline != null && !inline.groupValues[1].endsWith("분") ->
                    trains += NaverTrain(inline.groupValues[1], inline.groupValues[2])
                else -> lastDest = l
            }
            if (trains.size == 2) break
        }
        return NaverResult(trains, block.joinToString(" | "))
    }
}
