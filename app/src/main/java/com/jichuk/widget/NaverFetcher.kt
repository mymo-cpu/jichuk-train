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

    private const val TIMEOUT_MS = 12_000L
    private const val POLL_MS = 600L

    private val TIME_REGEX =
        Regex("^(\\d+\\s*분(\\s*\\d+\\s*초)?(\\s*후)?|곧\\s*도착|도착|진입|전역\\s*(도착|출발|진입)|\\d+\\s*번째\\s*전역.*)$")

    @SuppressLint("SetJavaScriptEnabled")
    fun fetch(
        context: Context,
        host: ViewGroup? = null,
        station: Station = Stations.list[0],
        callback: (NaverResult?, String?) -> Unit) {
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
        var clickedAt = 0L          // 네이버 '새로고침' 버튼을 누른 시각
        var latest: NaverResult? = null

        fun finish(result: NaverResult?, error: String?) {
            if (done) return
            done = true
            main.removeCallbacksAndMessages(null)
            runCatching { host?.removeView(web); web.stopLoading(); web.destroy() }
            callback(result, error)
        }

        // 처음 뜬 숫자는 미리 만들어 둔 옛날 값일 수 있어서,
        // 네이버 화면의 새로고침(↻)을 한 번 눌러 최신 숫자로 바꾼 뒤 읽는다.
        val clickRefreshJs = """
            (function(){
              var n=0;
              document.querySelectorAll('button,a,[role=button]').forEach(function(el){
                var t=((el.getAttribute('aria-label')||'')+' '+(el.innerText||'')+' '+(el.className||'')).toString();
                if(/새로고침|refresh|reload/i.test(t)){ try{el.click();n++;}catch(e){} }
              });
              return n;
            })()
        """.trimIndent()

        lateinit var poll: Runnable
        poll = Runnable {
            if (done) return@Runnable
            web.evaluateJavascript("(function(){return document.body ? document.body.innerText : ''})()") { raw ->
                val text = runCatching { JSONArray("[$raw]").optString(0, "") }.getOrDefault("")
                val r = parse(text, station.direction)
                if (r.snippet.isNotEmpty()) lastSnippet = r.snippet
                if (r.trains.isNotEmpty()) latest = r
                val now = System.currentTimeMillis()
                when {
                    // 1단계: 숫자가 처음 보이면 새로고침 버튼 누르기
                    r.trains.isNotEmpty() && clickedAt == 0L -> {
                        clickedAt = now
                        web.evaluateJavascript(clickRefreshJs, null)
                        main.postDelayed(poll, POLL_MS)
                    }
                    // 2단계: 새로고침 후 3초 기다렸다가 가장 마지막 숫자 사용
                    clickedAt != 0L && now - clickedAt >= 3_000 && latest != null -> finish(latest, null)
                    now - start > TIMEOUT_MS ->
                        if (latest != null) finish(latest, null)
                        else finish(NaverResult(emptyList(), lastSnippet), "네이버에서 시간을 못 찾음")
                    else -> main.postDelayed(poll, POLL_MS)
                }
            }
        }

        web.loadUrl(
            "https://m.search.naver.com/search.naver?query=" + URLEncoder.encode(station.query, "UTF-8") +
                "&t=" + System.currentTimeMillis() // 매번 다른 주소 → 새 화면
        )
        main.postDelayed(poll, 1_200)
        // 어떤 경우에도 일정 시간이 지나면 끝냄 (멈춤 방지)
        main.postDelayed({
            finish(if (lastSnippet.isNotEmpty()) NaverResult(emptyList(), lastSnippet) else null, "시간 초과 - 다시 눌러주세요")
        }, TIMEOUT_MS + 3_000)
    }

    /** 화면 글자에서 '오금 방면' 칸만 잘라 시간 2개를 찾는다. */
    fun parse(pageText: String, direction: String): NaverResult {
        val lines = pageText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val startIdx = lines.indexOfFirst { it.replace(" ", "").startsWith("${direction}방면") }
        if (startIdx < 0) return NaverResult(emptyList(), "")

        val block = mutableListOf<String>()
        for (i in startIdx + 1 until minOf(lines.size, startIdx + 25)) {
            val l = lines[i]
            if (l.contains("방면") || l.contains("시간표") || l.contains("첫차")) break
            block += l
        }

        val trains = mutableListOf<NaverTrain>()
        var lastDest = direction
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
