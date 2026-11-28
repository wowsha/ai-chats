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
    val globalPrompt: String = DEFAULT_GLOBAL_PROMPT
)

/** Saves everything to one JSON file in the app's private storage. */
object Store {
    fun load(file: File): Snapshot {
        val empty = Snapshot(emptyList(), emptyList(), emptyList(), "system", null, "")
        if (!file.exists()) return empty
        return try {
            parse(file.readText())
        } catch (e: Exception) {
            // Keep the unreadable file around instead of overwriting it.
            file.renameTo(File(file.parentFile, file.name + ".corrupt"))
            empty
        }
    }

    private fun parse(text: String): Snapshot {
        val root = JSONObject(text)
        val settings = root.optJSONObject("settings") ?: JSONObject()
        var conversations: List<Conversation> =
            root.optJSONArray("conversations").mapObjects { it.toConversation() }

        // Older versions kept one chat per character under "chats".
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

    fun save(file: File, s: Snapshot) {
        val settings = JSONObject()
            .put("themeMode", s.themeMode)
            .put("activeProviderId", s.activeProviderId ?: JSONObject.NULL)
            .put("braveKey", s.braveKey)
            .put("globalPrompt", s.globalPrompt)
        val root = JSONObject()
            .put("personas", JSONArray(s.personas.map { it.toJson() }))
            .put("providers", JSONArray(s.providers.map { it.toJson() }))
            .put("conversations", JSONArray(s.conversations.map { it.toJson() }))
            .put("settings", settings)
        val json = root.toString()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json)
        if (!tmp.renameTo(file)) {
            file.writeText(json)
            tmp.delete()
        }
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

    private fun Persona.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("avatarPath", avatarPath ?: JSONObject.NULL)
        .put("description", description)
        .put("personality", personality)
        .put("greeting", greeting)
        .put("exampleDialogue", exampleDialogue)
        .put("systemPrompt", systemPrompt)
        .put("isExisting", isExisting)
        .put("research", research ?: JSONObject.NULL)
        .put("createdAt", createdAt)

    private fun JSONObject.toProvider() = ProviderConfig(
        id = getString("id"),
        presetId = optString("presetId"),
        name = optString("name"),
        baseUrl = optString("baseUrl"),
        apiKey = optString("apiKey"),
        model = optString("model"),
        effort = optString("effort", "off")
    )

    private fun ProviderConfig.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("presetId", presetId)
        .put("name", name)
        .put("baseUrl", baseUrl)
        .put("apiKey", apiKey)
        .put("model", model)
        .put("effort", effort)

    private fun JSONObject.toMessage() = ChatMessage(
        id = getString("id"),
        role = getString("role"),
        content = getString("content"),
        createdAt = optLong("createdAt")
    )

    private fun ChatMessage.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("role", role)
        .put("content", content)
        .put("createdAt", createdAt)

    private fun JSONObject.toConversation() = Conversation(
        id = getString("id"),
        personaId = getString("personaId"),
        title = optString("title", DEFAULT_TITLE),
        createdAt = optLong("createdAt"),
        updatedAt = optLong("updatedAt"),
        messages = optJSONArray("messages").mapObjects { it.toMessage() }
    )

    private fun Conversation.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("personaId", personaId)
        .put("title", title)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)
        .put("messages", JSONArray(messages.map { it.toJson() }))
}
