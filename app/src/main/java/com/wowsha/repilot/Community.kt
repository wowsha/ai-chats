package com.wowsha.repilot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class CommunityException(message: String) : Exception(message)

data class RemoteCard(
    val id: String,
    val name: String,
    val description: String,
    val tags: List<String>,
    val allowForking: Boolean,
    val owner: String,
    val latestVersion: Int,
    val likes: Int,
    val liked: Boolean,
    val forkedFrom: String?,
    val updatedAt: Long
)

data class RemoteVersionInfo(val number: Int, val changelog: String, val createdAt: Long)

data class RemoteDetail(val card: RemoteCard, val versions: List<RemoteVersionInfo>)

/** Talks to a Repilot community server. Everything here blocks, so call it from Dispatchers.IO. */
object Community {
    /**
     * Cleans up what a person typed as the server address. Only https is accepted, because the
     * password and sign-in token would otherwise travel in clear text.
     */
    fun normalizeUrl(input: String): String {
        var url = input.trim()
        if (url.isEmpty()) throw CommunityException("Enter the server address.")
        if (url.startsWith("http://", ignoreCase = true)) {
            throw CommunityException("Only https:// servers are supported, so your password is never sent in clear text.")
        }
        if (!url.startsWith("https://", ignoreCase = true)) url = "https://$url"
        url = url.trimEnd('/')
        if (url.endsWith("/api")) url = url.removeSuffix("/api")
        try {
            val host = URL(url).host
            if (host.isNullOrBlank()) throw CommunityException("That does not look like a server address.")
        } catch (e: java.net.MalformedURLException) {
            throw CommunityException("That does not look like a server address.")
        }
        return url
    }

    fun parseTags(text: String): List<String> =
        text.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(8)

    // ---- Accounts --------------------------------------------------------

    fun register(url: String, user: String, password: String): Pair<String, String> =
        auth(url, "register", user, password)

    fun login(url: String, user: String, password: String): Pair<String, String> =
        auth(url, "login", user, password)

    private fun auth(url: String, path: String, user: String, password: String): Pair<String, String> {
        val base = normalizeUrl(url)
        val r = call(base, "POST", "/api/$path", JSONObject().put("username", user.trim()).put("password", password), null)
        return r.getString("username") to r.getString("token")
    }

    fun logout() {
        try {
            call(AppState.serverUrl, "POST", "/api/logout", null, AppState.serverToken)
        } catch (e: Exception) {
            // The token is forgotten locally either way.
        }
    }

    // ---- Browsing --------------------------------------------------------

    fun explore(tags: List<String>, sort: String, query: String): List<RemoteCard> {
        val path = "/api/explore?sort=$sort&limit=40" +
            "&tags=" + URLEncoder.encode(tags.joinToString(","), "UTF-8") +
            "&q=" + URLEncoder.encode(query.trim(), "UTF-8")
        val items = call(AppState.serverUrl, "GET", path, null, token()).getJSONArray("items")
        return (0 until items.length()).map { card(items.getJSONObject(it)) }
    }

    fun detail(id: String): RemoteDetail {
        val r = call(AppState.serverUrl, "GET", "/api/characters/$id", null, token())
        val vs = r.getJSONArray("versions")
        return RemoteDetail(
            card(r),
            (0 until vs.length()).map {
                val v = vs.getJSONObject(it)
                RemoteVersionInfo(v.getInt("number"), v.optString("changelog"), v.optLong("created_at"))
            }
        )
    }

    fun versionContent(id: String, number: Int): JSONObject =
        call(AppState.serverUrl, "GET", "/api/characters/$id/versions/$number", null, token()).getJSONObject("content")

    fun latest(ids: List<String>): Map<String, Int> {
        if (ids.isEmpty()) return emptyMap()
        val body = JSONObject().put("ids", JSONArray(ids.take(200)))
        val r = call(AppState.serverUrl, "POST", "/api/latest", body, token())
        return r.keys().asSequence().associateWith { r.getInt(it) }
    }

    // ---- Actions ---------------------------------------------------------

    fun like(id: String, on: Boolean): Int =
        call(AppState.serverUrl, if (on) "POST" else "DELETE", "/api/characters/$id/like", null, token()).getInt("likes")

    fun report(id: String, reason: String) {
        call(AppState.serverUrl, "POST", "/api/characters/$id/report", JSONObject().put("reason", reason), token())
    }

    fun deleteRemote(id: String) {
        call(AppState.serverUrl, "DELETE", "/api/characters/$id", null, token())
    }

    fun setForking(id: String, allow: Boolean) {
        call(AppState.serverUrl, "POST", "/api/characters/$id/meta", JSONObject().put("allow_forking", allow), token())
    }

    fun publish(p: Persona, allowForking: Boolean, tags: List<String>, changelog: String): RemoteCard {
        val body = JSONObject()
            .put("content", contentOf(p))
            .put("allow_forking", allowForking)
            .put("tags", JSONArray(tags))
            .put("changelog", changelog)
        return card(call(AppState.serverUrl, "POST", "/api/characters", body, token()))
    }

    fun publishVersion(remoteId: String, p: Persona, changelog: String): Int {
        val body = JSONObject().put("content", contentOf(p)).put("changelog", changelog)
        return call(AppState.serverUrl, "POST", "/api/characters/$remoteId/versions", body, token()).getInt("version")
    }

    fun fork(id: String): RemoteCard =
        card(call(AppState.serverUrl, "POST", "/api/characters/$id/fork", null, token()))

    // ---- Local copies ----------------------------------------------------

    /**
     * Saves a server character as a local one, or updates the copy you already have.
     * Returns the local character. Chats are never touched or uploaded.
     */
    fun saveLocalCopy(ctx: Context, card: RemoteCard, content: JSONObject, version: Int): Persona {
        val existing = AppState.personas.firstOrNull { it.remoteId == card.id }
        val mine = card.owner.equals(AppState.serverUser, ignoreCase = true)
        val avatar = content.optString("avatar").takeIf { it.isNotBlank() }?.let { saveAvatarBase64(ctx, it) }
            ?: existing?.avatarPath
        val persona = Persona(
            id = existing?.id ?: newId(),
            name = content.optString("name"),
            avatarPath = avatar,
            description = content.optString("description"),
            personality = content.optString("personality"),
            greeting = content.optString("greeting"),
            exampleDialogue = content.optString("exampleDialogue"),
            systemPrompt = content.optString("systemPrompt"),
            isExisting = content.optBoolean("isExisting"),
            research = null, // researched again on this device before the first reply
            createdAt = existing?.createdAt ?: now(),
            remoteId = card.id,
            remoteVersion = version,
            remoteOwner = card.owner,
            isMine = mine,
            allowForking = card.allowForking,
            tags = card.tags.joinToString(",")
        )
        AppState.upsertPersona(persona)
        AppState.latestRemote[card.id] = maxOf(card.latestVersion, version)
        return persona
    }

    /** Asks the server which downloaded characters have newer versions. Silent on failure. */
    fun checkUpdates() {
        if (AppState.serverUrl.isBlank()) return
        val ids = AppState.personas.mapNotNull { it.remoteId }
        if (ids.isEmpty()) return
        try {
            val latest = latest(ids)
            latest.forEach { (id, n) -> AppState.latestRemote[id] = n }
        } catch (e: Exception) {
            // Offline or the server is gone. Nothing to show.
        }
    }

    fun hasUpdate(p: Persona): Boolean {
        val id = p.remoteId ?: return false
        return !p.isMine && (AppState.latestRemote[id] ?: 0) > p.remoteVersion
    }

    // ---- Internals -------------------------------------------------------

    private fun token(): String? = AppState.serverToken.ifBlank { null }

    private fun contentOf(p: Persona): JSONObject {
        val o = JSONObject()
            .put("name", p.name)
            .put("description", p.description)
            .put("personality", p.personality)
            .put("greeting", p.greeting)
            .put("exampleDialogue", p.exampleDialogue)
            .put("systemPrompt", p.systemPrompt)
            .put("isExisting", p.isExisting)
        val avatar = p.avatarPath?.let { avatarBase64(it) }
        if (avatar != null) o.put("avatar", avatar)
        return o
    }

    private fun avatarBase64(path: String): String? = try {
        val bitmap = BitmapFactory.decodeFile(path) ?: return null
        val side = minOf(bitmap.width, bitmap.height, 256)
        val scaled = Bitmap.createScaledBitmap(bitmap, side, side, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }

    private fun saveAvatarBase64(ctx: Context, data: String): String? = try {
        val bytes = Base64.decode(data, Base64.DEFAULT)
        val file = File(ctx.filesDir, "avatars/${newId()}.jpg")
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        // Reject anything that is not a real image.
        if (BitmapFactory.decodeFile(file.path) == null) {
            file.delete()
            null
        } else file.path
    } catch (e: Exception) {
        null
    }

    private fun card(o: JSONObject): RemoteCard {
        val tags = o.optJSONArray("tags")
        return RemoteCard(
            id = o.getString("id"),
            name = o.optString("name"),
            description = o.optString("description"),
            tags = if (tags == null) emptyList() else (0 until tags.length()).map { tags.getString(it) },
            allowForking = o.optBoolean("allow_forking"),
            owner = o.optString("owner"),
            latestVersion = o.optInt("latest_version"),
            likes = o.optInt("likes"),
            liked = o.optBoolean("liked"),
            forkedFrom = if (o.isNull("forked_from")) null else o.optString("forked_from"),
            updatedAt = o.optLong("updated_at")
        )
    }

    private fun call(base: String, method: String, path: String, body: JSONObject?, token: String?): JSONObject {
        if (base.isBlank()) throw CommunityException("No community server is set up. Add one in Settings.")
        val conn = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("Accept", "application/json")
            if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw CommunityException(errorText(code, text))
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        } catch (e: CommunityException) {
            throw e
        } catch (e: java.io.IOException) {
            throw CommunityException("Could not reach the server (${e.message ?: "network error"}).")
        } catch (e: org.json.JSONException) {
            throw CommunityException("That address did not answer like a Repilot server.")
        } finally {
            conn.disconnect()
        }
    }

    fun errorText(code: Int, body: String): String {
        val detail = try {
            val d = JSONObject(body).opt("detail")
            when (d) {
                is String -> d
                is JSONArray -> d.optJSONObject(0)?.optString("msg") ?: ""
                else -> ""
            }
        } catch (e: Exception) {
            ""
        }
        return if (detail.isNotBlank()) detail else "The server returned an error ($code)."
    }
}
