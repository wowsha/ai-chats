package com.wowsha.repilot

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Web search: DuckDuckGo by default (no key), Brave Search if the user adds a key. */
object Search {
    fun search(query: String, braveKey: String): List<String> =
        if (braveKey.isNotBlank()) brave(query, braveKey) else duckDuckGo(query)

    private fun duckDuckGo(query: String): List<String> {
        val url = "https://api.duckduckgo.com/?q=${enc(query)}&format=json&no_html=1&skip_disambig=1"
        val json = JSONObject(get(url, emptyMap()))
        val out = mutableListOf<String>()
        val abstract = json.optString("AbstractText")
        if (abstract.isNotBlank()) out += "${json.optString("AbstractSource")}: $abstract"
        val related = json.optJSONArray("RelatedTopics")
        if (related != null) {
            for (i in 0 until related.length()) {
                val text = related.optJSONObject(i)?.optString("Text").orEmpty()
                if (text.isNotBlank()) out += text
            }
        }
        return out.take(8)
    }

    private fun brave(query: String, key: String): List<String> {
        val url = "https://api.search.brave.com/res/v1/web/search?q=${enc(query)}&count=8"
        val json = JSONObject(get(url, mapOf("X-Subscription-Token" to key)))
        val results = json.optJSONObject("web")?.optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map { i ->
            val r = results.getJSONObject(i)
            "${r.optString("title")} (${r.optString("url")}): ${r.optString("description")}"
        }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String, headers: Map<String, String>): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("User-Agent", "Repilot/0.1 (Android)")
        headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw ApiException("Search returned HTTP $code")
        return text
    }
}
