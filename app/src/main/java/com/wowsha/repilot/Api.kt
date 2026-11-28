package com.wowsha.repilot

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ApiException(message: String) : Exception(message)

/** OpenAI-compatible client. Every preset uses its provider's OpenAI-compatible endpoint. */
object Api {
    fun listModels(baseUrl: String, apiKey: String): List<String> {
        val body = request("GET", "${baseUrl.trimEnd('/')}/models", apiKey, null)
        val data = JSONObject(body).optJSONArray("data")
            ?: throw ApiException("Unexpected response from the models endpoint")
        return (0 until data.length()).map { data.getJSONObject(it).getString("id") }.sorted()
    }

    fun chat(cfg: ProviderConfig, messages: List<Pair<String, String>>): String {
        val arr = JSONArray()
        messages.forEach { (role, content) ->
            arr.put(JSONObject().put("role", role).put("content", content))
        }
        val payload = JSONObject().put("model", cfg.model).put("messages", arr)
        if (cfg.effort != "off") payload.put("reasoning_effort", cfg.effort)
        val body = request(
            "POST",
            "${cfg.baseUrl.trimEnd('/')}/chat/completions",
            cfg.apiKey,
            payload.toString()
        )
        val choices = JSONObject(body).optJSONArray("choices")
            ?: throw ApiException("No choices in the response")
        return choices.getJSONObject(0).getJSONObject("message").optString("content")
    }

    private fun request(method: String, url: String, apiKey: String, body: String?): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 20_000
        conn.readTimeout = 120_000
        conn.setRequestProperty("Accept", "application/json")
        if (apiKey.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $apiKey")
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw ApiException("HTTP $code: ${text.take(300)}")
        return text
    }
}
