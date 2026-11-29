package com.wowsha.repilot

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ApiException(message: String) : Exception(message)

data class ModelInfo(val id: String, val contextLength: Int?)

/** OpenAI-compatible client. Every preset uses its provider's OpenAI-compatible endpoint. */
object Api {
    fun listModels(baseUrl: String, apiKey: String): List<ModelInfo> {
        val body = request("GET", "${baseUrl.trimEnd('/')}/models", baseUrl, apiKey, null)
        val data = JSONObject(body).optJSONArray("data")
            ?: throw ApiException("Unexpected response from the models endpoint")
        return (0 until data.length())
            .map { data.getJSONObject(it) }
            .map { m ->
                // Providers name the context size differently. Many do not report it at all.
                val size = listOf("context_length", "context_window", "max_model_len", "max_context_length")
                    .firstOrNull { m.has(it) && m.optInt(it) > 0 }
                    ?.let { m.optInt(it) }
                ModelInfo(m.getString("id").removePrefix("models/"), size)
            }
            .sortedBy { it.id }
    }

    /** One-shot reply, used for character research. */
    fun chat(cfg: ProviderConfig, messages: List<Pair<String, String>>): String {
        val body = request(
            "POST",
            "${cfg.baseUrl.trimEnd('/')}/chat/completions",
            cfg.baseUrl,
            cfg.apiKey,
            payload(cfg, messages, false)
        )
        return parseFull(body)
    }

    /**
     * One request with optional tool definitions. Returns the assistant message as the provider
     * sent it, including any tool_calls, so it can be put straight back into the conversation.
     */
    fun chatRaw(cfg: ProviderConfig, messages: JSONArray, tools: JSONArray?): JSONObject {
        val obj = JSONObject().put("model", cfg.model).put("messages", messages)
        if (tools != null) obj.put("tools", tools)
        if (cfg.effort != "off") obj.put("reasoning_effort", cfg.effort)
        val body = request(
            "POST",
            "${cfg.baseUrl.trimEnd('/')}/chat/completions",
            cfg.baseUrl,
            cfg.apiKey,
            obj.toString()
        )
        val choices = JSONObject(body).optJSONArray("choices")
            ?: throw ApiException("No choices in the response")
        return choices.getJSONObject(0).getJSONObject("message")
    }

    /** Streaming reply. Emits pieces of text as they arrive. */
    fun chatStream(cfg: ProviderConfig, messages: List<Pair<String, String>>): Flow<String> =
        callbackFlow<String> {
            val conn = URL("${cfg.baseUrl.trimEnd('/')}/chat/completions").openConnection() as HttpURLConnection
            val worker = launch(Dispatchers.IO) {
                try {
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 20_000
                    conn.readTimeout = 120_000
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("Accept", "text/event-stream")
                    conn.setRequestProperty("Accept-Encoding", "identity")
                    applyAuth(conn, cfg.baseUrl, cfg.apiKey)
                    conn.doOutput = true
                    conn.outputStream.use { it.write(payload(cfg, messages, true).toByteArray()) }

                    val code = conn.responseCode
                    if (code !in 200..299) {
                        val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                        throw ApiException(friendlyError(code, err))
                    }

                    val type = conn.contentType.orEmpty()
                    if (type.contains("json") && !type.contains("event-stream")) {
                        // The server ignored streaming and sent the whole reply at once.
                        val whole = conn.inputStream.bufferedReader().use { it.readText() }
                        channel.send(parseFull(whole))
                    } else {
                        conn.inputStream.bufferedReader().use { reader ->
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (!line.startsWith("data:")) continue
                                val data = line.removePrefix("data:").trim()
                                if (data == "[DONE]") break
                                if (data.isEmpty()) continue
                                val piece = parseDelta(data)
                                if (piece.isNotEmpty()) channel.send(piece)
                            }
                        }
                    }
                    channel.close()
                } catch (e: Exception) {
                    channel.close(e)
                }
            }
            awaitClose {
                worker.cancel()
                conn.disconnect()
            }
        }

    private fun payload(cfg: ProviderConfig, messages: List<Pair<String, String>>, stream: Boolean): String {
        val arr = JSONArray()
        messages.forEach { (role, content) ->
            arr.put(JSONObject().put("role", role).put("content", content))
        }
        val obj = JSONObject().put("model", cfg.model).put("messages", arr)
        if (stream) obj.put("stream", true)
        if (cfg.effort != "off") obj.put("reasoning_effort", cfg.effort)
        return obj.toString()
    }

    private fun parseDelta(data: String): String {
        return try {
            val choices = JSONObject(data).optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                ""
            } else {
                val delta = choices.getJSONObject(0).optJSONObject("delta")
                val content = delta?.opt("content")
                if (content is String) content else ""
            }
        } catch (e: Exception) {
            ""
        }
    }

    private fun parseFull(body: String): String {
        val choices = JSONObject(body).optJSONArray("choices")
            ?: throw ApiException("No choices in the response")
        return choices.getJSONObject(0).getJSONObject("message").optString("content")
    }

    private fun applyAuth(conn: HttpURLConnection, baseUrl: String, apiKey: String) {
        if (apiKey.isBlank()) return
        conn.setRequestProperty("Authorization", "Bearer $apiKey")
        if (baseUrl.contains("anthropic.com")) {
            conn.setRequestProperty("x-api-key", apiKey)
            conn.setRequestProperty("anthropic-version", "2023-06-01")
        }
    }

    fun friendlyError(code: Int, body: String): String {
        val parsed = try {
            JSONObject(body).optJSONObject("error")?.optString("message") ?: ""
        } catch (e: Exception) {
            ""
        }
        val detail = if (parsed.isBlank()) body.take(200) else parsed
        val head = when (code) {
            401, 403 -> "The API key was rejected ($code)"
            404 -> "Not found ($code). Check the base URL and model name"
            429 -> "Rate limit or quota reached ($code)"
            else -> "Request failed ($code)"
        }
        return if (detail.isBlank()) head else "$head: $detail"
    }

    private fun request(method: String, url: String, baseUrl: String, apiKey: String, body: String?): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 20_000
        conn.readTimeout = 120_000
        conn.setRequestProperty("Accept", "application/json")
        applyAuth(conn, baseUrl, apiKey)
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw ApiException(friendlyError(code, text))
        return text
    }
}
