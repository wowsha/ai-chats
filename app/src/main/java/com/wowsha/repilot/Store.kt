package com.wowsha.repilot

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Snapshot(
    val personas: List<Persona>,
    val providers: List<ProviderConfig>,
    val chats: Map<String, List<ChatMessage>>,
    val themeMode: String,
    val activeProviderId: String?,
    val braveKey: String
)

/** Saves everything to one JSON file in the app's private storage. */
object Store {
    fun load(file: File): Snapshot {
        if (!file.exists()) {
            return Snapshot(emptyList(), emptyList(), emptyMap(), "system", null, "")
        }
        val root = JSONObject(file.readText())
        val chatsObj = root.optJSONObject("chats") ?: JSONObject()
        val chats = chatsObj.keys().asSequence().associateWith { key ->
            chatsObj.getJSONArray(key).mapObjects { it.toMessage() }
        }
        val settings = root.optJSONObject("settings") ?: JSONObject()
        return Snapshot(
            personas = root.optJSONArray("personas").mapObjects { it.toPersona() },
            providers = root.optJSONArray("providers").mapObjects { it.toProvider() },
            chats = chats,
            themeMode = settings.optString("themeMode", "system"),
            activeProviderId = settings.str("activeProviderId"),
            braveKey = settings.optString("braveKey", "")
        )
    }

    fun save(file: File, s: Snapshot) {
        val chatsObj = JSONObject()
        s.chats.forEach { (key, messages) ->
            chatsObj.put(key, JSONArray(messages.map { it.toJson() }))
        }
        val settings = JSONObject()
            .put("themeMode", s.themeMode)
            .put("activeProviderId", s.activeProviderId ?: JSONObject.NULL)
            .put("braveKey", s.braveKey)
        val root = JSONObject()
            .put("personas", JSONArray(s.personas.map { it.toJson() }))
            .put("providers", JSONArray(s.providers.map { it.toJson() }))
            .put("chats", chatsObj)
            .put("settings", settings)
        file.writeText(root.toString())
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
        research = str("research")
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
}
