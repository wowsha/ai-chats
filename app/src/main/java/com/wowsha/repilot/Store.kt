package com.wowsha.repilot

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Snapshot(
    val personas: List<Persona>,
    val providers: List<ProviderConfig>,
    val conversations: List<Conversation>,
    val themeMode: String,
    val activeProviderId: String?,
    val braveKey: String,
    val globalPrompt: String = DEFAULT_GLOBAL_PROMPT,
    val nerdMode: Boolean = false,
    val fontId: String = "quicksand",
    val readingSpeed: String = DEFAULT_READING_SPEED,
    val serverUrl: String = "",
    val serverUser: String = "",
    val serverToken: String = "",
    val welcomeSeen: Boolean = false,
    val likedTags: String = ""
)

/**
 * Read-only importer for the old single-file format (data.json). It exists only so people
 * who used earlier versions keep their data. Nothing is ever written in this format again.
 */
object LegacyStore {
    fun read(file: File): Snapshot? {
        if (!file.exists()) return null
        return try {
            parse(file.readText())
        } catch (e: Exception) {
            null
        }
    }

    private fun parse(text: String): Snapshot {
        val root = JSONObject(text)
        val settings = root.optJSONObject("settings") ?: JSONObject()
        var conversations: List<Conversation> =
            root.optJSONArray("conversations").mapObjects { it.toConversation() }

        // The very first version kept one chat per character under "chats".
        if (conversations.isEmpty()) {
            val old = root.optJSONObject("chats")
            if (old != null) {
                conversations = old.keys().asSequence().mapNotNull { personaId ->
                    val msgs = old.getJSONArray(personaId).mapObjects { it.toMessage() }
                    if (msgs.isEmpty()) null else Conversation(
                        id = newId(),
                        personaId = personaId,
                        title = titleFrom(msgs.firstOrNull { it.role == "user" }?.content ?: ""),
                        createdAt = msgs.first().createdAt,
                        updatedAt = msgs.last().createdAt,
                        messages = msgs
                    )
                }.toList()
            }
        }

        return Snapshot(
            personas = root.optJSONArray("personas").mapObjects { it.toPersona() },
            providers = root.optJSONArray("providers").mapObjects { it.toProvider() },
            conversations = conversations,
            themeMode = settings.optString("themeMode", "system"),
            activeProviderId = settings.str("activeProviderId"),
            braveKey = settings.optString("braveKey", ""),
            globalPrompt = settings.optString("globalPrompt", DEFAULT_GLOBAL_PROMPT)
        )
    }

    private fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T): List<T> =
        if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }

    private fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key)

    private fun JSONObject.toPersona() = Persona(
        id = getString("id"),
        name = optString("name"),
        avatarPath = str("avatarPath"),
        description = optString("description"),
        personality = optString("personality"),
        greeting = optString("greeting"),
        exampleDialogue = optString("exampleDialogue"),
        systemPrompt = optString("systemPrompt"),
        isExisting = optBoolean("isExisting"),
        research = str("research"),
        createdAt = optLong("createdAt")
    )

    private fun JSONObject.toProvider() = ProviderConfig(
        id = getString("id"),
        presetId = optString("presetId"),
        name = optString("name"),
        baseUrl = optString("baseUrl"),
        apiKey = optString("apiKey"),
        model = optString("model"),
        effort = optString("effort", "off")
    )

    private fun JSONObject.toMessage() = ChatMessage(
        id = getString("id"),
        role = getString("role"),
        content = getString("content"),
        createdAt = optLong("createdAt")
    )

    private fun JSONObject.toConversation() = Conversation(
        id = getString("id"),
        personaId = getString("personaId"),
        title = optString("title", DEFAULT_TITLE),
        createdAt = optLong("createdAt"),
        updatedAt = optLong("updatedAt"),
        messages = optJSONArray("messages").mapObjects { it.toMessage() }
    )
}
