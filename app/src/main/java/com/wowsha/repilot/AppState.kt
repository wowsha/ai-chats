package com.wowsha.repilot

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/**
 * What the screens show. Changes are applied here first, then handed to the [Repository]
 * as small updates, so this object no longer knows anything about how data is stored.
 */
object AppState {
    private var repo: Repository? = null

    val personas = mutableStateListOf<Persona>()
    val providers = mutableStateListOf<ProviderConfig>()
    val conversations = mutableStateListOf<Conversation>()

    var themeMode by mutableStateOf("system")
    var activeProviderId by mutableStateOf<String?>(null)
    var braveKey by mutableStateOf("")
    var globalPrompt by mutableStateOf(DEFAULT_GLOBAL_PROMPT)
    var nerdMode by mutableStateOf(false)
    var fontId by mutableStateOf("quicksand")
    var readingSpeed by mutableStateOf(DEFAULT_READING_SPEED)

    // Community server (optional). Empty serverUrl means everything stays local.
    var serverUrl by mutableStateOf("")
    var serverUser by mutableStateOf("")
    var serverToken by mutableStateOf("")
    var welcomeSeen by mutableStateOf(true)
    var likedTags by mutableStateOf("")

    /** remote character id -> newest version number on the server, from the last check. */
    val latestRemote = mutableStateMapOf<String, Int>()

    /** False until the database has been read. The UI waits for this. */
    var loaded by mutableStateOf(false)
        private set

    fun init(ctx: Context) {
        if (repo != null) return
        val r = Repository(ctx.applicationContext)
        repo = r
        r.loadAsync { s ->
            personas.addAll(s.personas)
            providers.addAll(s.providers)
            conversations.addAll(s.conversations)
            themeMode = s.themeMode
            activeProviderId = s.activeProviderId
            braveKey = s.braveKey
            globalPrompt = s.globalPrompt
            nerdMode = s.nerdMode
            fontId = s.fontId
            readingSpeed = s.readingSpeed
            serverUrl = s.serverUrl
            serverUser = s.serverUser
            serverToken = s.serverToken
            welcomeSeen = s.welcomeSeen
            likedTags = s.likedTags
            loaded = true
        }
    }

    // ---- Providers -------------------------------------------------------

    fun activeProvider(): ProviderConfig? =
        providers.firstOrNull { it.id == activeProviderId } ?: providers.firstOrNull()

    fun upsertProvider(c: ProviderConfig) {
        val i = providers.indexOfFirst { it.id == c.id }
        if (i >= 0) providers[i] = c else providers.add(c)
        repo?.saveProvider(c)
        if (activeProviderId == null) setActiveProvider(c.id)
    }

    fun deleteProvider(id: String) {
        providers.removeAll { it.id == id }
        repo?.deleteProvider(id)
        if (activeProviderId == id) setActiveProvider(providers.firstOrNull()?.id ?: "")
    }

    fun setActiveProvider(id: String) {
        activeProviderId = id.ifBlank { null }
        repo?.saveSetting("activeProviderId", id)
    }

    // ---- Characters ------------------------------------------------------

    fun personaById(id: String): Persona? = personas.firstOrNull { it.id == id }

    fun upsertPersona(p: Persona) {
        val i = personas.indexOfFirst { it.id == p.id }
        if (i >= 0) personas[i] = p else personas.add(p)
        repo?.savePersona(p)
    }

    fun deletePersona(id: String) {
        personas.firstOrNull { it.id == id }?.avatarPath?.let { File(it).delete() }
        conversations.filter { it.personaId == id }.forEach { Generator.stop(it.id) }
        conversations.removeAll { it.personaId == id }
        personas.removeAll { it.id == id }
        repo?.deletePersona(id)
    }

    // ---- Conversations ---------------------------------------------------

    fun conversation(id: String): Conversation? = conversations.firstOrNull { it.id == id }

    fun conversationsFor(personaId: String): List<Conversation> =
        conversations.filter { it.personaId == personaId }.sortedByDescending { it.updatedAt }

    fun latestConversation(personaId: String): Conversation? =
        conversations.filter { it.personaId == personaId }.maxByOrNull { it.updatedAt }

    private fun greetingFor(personaId: String, time: Long): List<ChatMessage> {
        val p = personaById(personaId)
        return if (p != null && p.greeting.isNotBlank()) {
            listOf(ChatMessage(newId(), "assistant", p.greeting, time))
        } else {
            emptyList()
        }
    }

    private fun mutate(id: String, change: (Conversation) -> Conversation): Conversation? {
        val i = conversations.indexOfFirst { it.id == id }
        if (i < 0) return null
        val updated = change(conversations[i])
        conversations[i] = updated
        return updated
    }

    /** Starts a new chat. Reuses the latest one if nothing has been said in it yet. */
    fun newConversation(personaId: String): String {
        val latest = latestConversation(personaId)
        if (latest != null && latest.messages.none { it.role == "user" }) {
            val greeting = personaById(personaId)?.greeting.orEmpty()
            val current = latest.messages.firstOrNull()?.content.orEmpty()
            if (greeting != current) {
                val updated = mutate(latest.id) { it.copy(messages = greetingFor(personaId, it.createdAt)) }
                if (updated != null) repo?.replaceMessages(updated.id, updated.messages)
            }
            return latest.id
        }
        val t = now()
        val c = Conversation(newId(), personaId, DEFAULT_TITLE, t, t, greetingFor(personaId, t))
        conversations.add(c)
        repo?.saveConversation(c)
        c.messages.forEach { repo?.saveMessage(c.id, it) }
        return c.id
    }

    fun appendMessage(convId: String, m: ChatMessage) {
        val updated = mutate(convId) { c ->
            val retitle = m.role == "user" && c.title == DEFAULT_TITLE
            c.copy(
                messages = c.messages + m,
                updatedAt = m.createdAt,
                title = if (retitle) titleFrom(m.content) else c.title
            )
        } ?: return
        repo?.saveConversation(updated)
        repo?.saveMessage(convId, m)
    }

    fun deleteMessage(convId: String, messageId: String) {
        val updated = mutate(convId) { c ->
            val remaining = c.messages.filter { it.id != messageId }
            if (c.compactedThroughId == messageId) {
                // Keep the summary boundary valid by moving it to the message before the deleted one.
                val before = c.messages.takeWhile { it.id != messageId }.lastOrNull()?.id
                if (before == null) {
                    c.copy(messages = remaining, summary = "", compactedThroughId = null)
                } else {
                    c.copy(messages = remaining, compactedThroughId = before)
                }
            } else {
                c.copy(messages = remaining)
            }
        } ?: return
        repo?.deleteMessage(messageId)
        repo?.saveConversation(updated)
    }

    /** Stores memory notes for the messages up to and including [throughMessageId]. */
    fun setSummary(convId: String, summary: String, throughMessageId: String) {
        val updated = mutate(convId) {
            it.copy(summary = summary, compactedThroughId = throughMessageId)
        } ?: return
        repo?.saveConversation(updated)
    }

    fun renameConversation(convId: String, title: String) {
        val updated = mutate(convId) { it.copy(title = titleFrom(title)) } ?: return
        repo?.saveConversation(updated)
    }

    fun deleteConversation(id: String) {
        Generator.stop(id)
        conversations.removeAll { it.id == id }
        repo?.deleteConversation(id)
    }

    fun clearAllChats() {
        conversations.forEach { Generator.stop(it.id) }
        conversations.clear()
        repo?.clearConversations()
    }

    // ---- Settings --------------------------------------------------------

    fun setTheme(mode: String) {
        themeMode = mode
        repo?.saveSetting("themeMode", mode)
    }

    fun updateReadingSpeed(id: String) {
        readingSpeed = id
        repo?.saveSetting("readingSpeed", id)
    }

    fun setFont(id: String) {
        fontId = id
        repo?.saveSetting("font", id)
    }

    fun updateNerdMode(on: Boolean) {
        nerdMode = on
        repo?.saveSetting("nerdMode", if (on) "1" else "0")
    }

    fun markWelcomeSeen() {
        welcomeSeen = true
        repo?.saveSetting("welcomeSeen", "1")
    }

    val signedIn: Boolean get() = serverUrl.isNotBlank() && serverToken.isNotBlank()

    fun setServer(url: String) {
        serverUrl = url
        repo?.saveSetting("serverUrl", url)
    }

    fun setSession(user: String, token: String) {
        serverUser = user
        serverToken = token
        repo?.saveSetting("serverUser", user)
        repo?.saveSetting("serverToken", token, secret = true)
    }

    fun rememberLiked(tags: List<String>) {
        val all = (tags + likedTags.split(",")).map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(30)
        likedTags = all.joinToString(",")
        repo?.saveSetting("likedTags", likedTags)
    }

    /** Tags that describe what this person likes: liked characters plus the ones they downloaded. */
    fun interestTags(): List<String> =
        (likedTags.split(",") + personas.filter { it.remoteId != null }.flatMap { it.tags.split(",") })
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20)

    fun updateBraveKey(key: String) {
        braveKey = key
        repo?.saveSetting("braveKey", key, secret = true)
    }

    fun updateGlobalPrompt(text: String) {
        globalPrompt = text
        repo?.saveSetting("globalPrompt", text)
    }
}
