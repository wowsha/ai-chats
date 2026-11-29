package com.wowsha.repilot

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Web search. With a Brave key it uses Brave Search. Without one it uses DuckDuckGo web results
 * and Wikipedia, both free and without a key. The DuckDuckGo "instant answer" API alone is not
 * enough: it returns nothing for most people and characters.
 */
object Search {
    /** [note] receives problems from individual sources, so one failing source does not hide the rest. */
    fun search(query: String, braveKey: String, note: (String) -> Unit = {}): List<String> {
        val out = ArrayList<String>()
        if (braveKey.isNotBlank()) {
            try {
                out += brave(query, braveKey)
            } catch (e: Exception) {
                note("  Brave failed: ${e.message}")
            }
        } else {
            try {
                out += duckDuckGoWeb(query)
            } catch (e: Exception) {
                note("  DuckDuckGo failed: ${e.message}")
            }
        }
        try {
            out += wikipedia(query)
        } catch (e: Exception) {
            note("  Wikipedia failed: ${e.message}")
        }
        return out.distinct()
    }

    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0 Mobile Safari/537.36"

    private fun duckDuckGoWeb(query: String): List<String> {
        val html = get("https://html.duckduckgo.com/html/?q=${enc(query)}", emptyMap(), "text/html")
        return parseDuckDuckGoHtml(html)
    }

    /** Pulls titles and snippets out of the DuckDuckGo HTML results page. */
    fun parseDuckDuckGoHtml(html: String): List<String> {
        val titles = Regex("""class="result__a"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).map { clean(it.groupValues[1]) }.toList()
        val snippets = Regex("""class="result__snippet"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).map { clean(it.groupValues[1]) }.toList()
        val out = ArrayList<String>()
        for (i in snippets.indices) {
            val title = titles.getOrNull(i).orEmpty()
            if (snippets[i].isNotBlank()) out += if (title.isBlank()) snippets[i] else "$title: ${snippets[i]}"
        }
        return out.take(8)
    }

    private fun clean(fragment: String): String =
        fragment.replace(Regex("<[^>]*>"), "")
            .replace("&amp;", "&").replace("&quot;", "\"").replace("&#x27;", "'").replace("&#39;", "'")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ").trim()

    private fun wikipedia(query: String): List<String> {
        val url = "https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=${enc(query)}" +
            "&gsrlimit=3&prop=extracts&exintro=1&explaintext=1&exchars=900&format=json"
        val pages = JSONObject(get(url, emptyMap(), "application/json"))
            .optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val items = pages.keys().asSequence().map { pages.getJSONObject(it) }
            .sortedBy { it.optInt("index", 99) }.toList()
        return items.mapNotNull {
            val text = it.optString("extract").replace(Regex("\\s+"), " ").trim()
            if (text.isBlank()) null else "Wikipedia, ${it.optString("title")}: $text"
        }
    }

    private fun brave(query: String, key: String): List<String> {
        val url = "https://api.search.brave.com/res/v1/web/search?q=${enc(query)}&count=8"
        val json = JSONObject(get(url, mapOf("X-Subscription-Token" to key), "application/json"))
        val results = json.optJSONObject("web")?.optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map { i ->
            val r = results.getJSONObject(i)
            "${r.optString("title")} (${r.optString("url")}): ${r.optString("description")}"
        }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String, headers: Map<String, String>, accept: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Accept", accept)
        conn.setRequestProperty("User-Agent", BROWSER_UA)
        headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw ApiException("HTTP $code")
        return text
    }
}
