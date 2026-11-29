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

    private val PRIVATE_V4 = Regex("^(10\\.|127\\.|0\\.|169\\.254\\.|192\\.168\\.|172\\.(1[6-9]|2\\d|3[01])\\.).*")

    /**
     * Pages the AI asks to open come from the model, and the model can be steered by text on web
     * pages. So only public web addresses are allowed, never the phone's own network.
     */
    fun isPublicUrl(url: String): Boolean {
        val parsed = try { URL(url) } catch (e: Exception) { return false }
        if (parsed.protocol != "https" && parsed.protocol != "http") return false
        val host = parsed.host.lowercase()
        if (host.isBlank() || !host.contains('.') || host.contains(':')) return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal") ||
            host.endsWith(".localdomain") || host.endsWith(".lan")
        ) return false
        if (host.all { it.isDigit() || it == '.' }) {
            // A raw IP address: only allow it if it is not a private range.
            return !PRIVATE_V4.matches(host)
        }
        return true
    }

    /** Turns an HTML page into plain text. */
    fun htmlToText(html: String): String =
        clean(
            html.replace(Regex("(?is)<(script|style|noscript|svg|head)[^>]*>.*?</\\1>"), " ")
                .replace(Regex("(?i)<(br|/p|/div|/li|/h[1-6])[^>]*>"), " ")
        )

    /** Downloads a page and returns its text, at most [maxChars] long. Redirects are checked. */
    fun fetchPage(startUrl: String, maxChars: Int = 6000): String {
        var url = startUrl
        for (attempt in 0 until 4) {
            if (!isPublicUrl(url)) throw ApiException("Not a public web address")
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("User-Agent", BROWSER_UA)
            conn.setRequestProperty("Accept", "text/html,text/plain")
            val code = conn.responseCode
            if (code in 300..399) {
                val next = conn.getHeaderField("Location") ?: throw ApiException("Bad redirect")
                url = URL(URL(url), next).toString()
                conn.disconnect()
                continue
            }
            if (code !in 200..299) throw ApiException("HTTP $code")
            val type = conn.contentType.orEmpty().lowercase()
            if (type.isNotEmpty() && !type.contains("text") && !type.contains("html")) {
                throw ApiException("Not a text page")
            }
            val raw = conn.inputStream.use { stream ->
                val buffer = ByteArray(400_000)
                var total = 0
                while (total < buffer.size) {
                    val n = stream.read(buffer, total, buffer.size - total)
                    if (n < 0) break
                    total += n
                }
                String(buffer, 0, total, Charsets.UTF_8)
            }
            return htmlToText(raw).take(maxChars)
        }
        throw ApiException("Too many redirects")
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
