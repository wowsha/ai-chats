package com.wowsha.repilot

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.concurrent.Executors

/** App-wide state. Every change is saved to disk in the background. */
object AppState {
    private var file: File? = null
    private val io = Executors.newSingleThreadExecutor()

    val personas = mutableStateListOf<Persona>()
    val providers = mutableStateListOf<ProviderConfig>()
    val conversations = mutableStateListOf<Conversation>()

    var themeMode by mutableStateOf("system")
    var activeProviderId by mutableStateOf<String?>(null)
    var braveKey by mutableStateOf("")
    var globalPrompt by mutableStateOf(DEFAULT_GLOBAL_PROMPT)

    fun init(f: File) {
        if (file != null) return
        file = f
        val s = Store.load(f)
        personas.addAll(s.personas)
        providers.addAll(s.providers)
        conversations.addAll(s.conversations)
        themeMode = s.themeMode
        activeProviderId = s.activeProviderId
        braveKey = s.braveKey
        globalPrompt = s.globalPrompt
    }

    private fun save() {
        val f = file ?: return
        val snapshot = Snapshot(
            personas = personas.toList(),
            providers = providers.toList(),
            conversations = conversations.toList(),
            themeMode = themeMode,
            activeProviderId = activeProviderId,
            braveKey = braveKey,
            globalPrompt = globalPrompt
        )
        io.execute {
            try {
                Store.save(f, snapshot)
            } catch (e: Exception) {
                // Saving again on the next change will retry.
            }
        }
    }

    // ---- Providers -------------------------------------------------------

    fun activeProvider(): ProviderConfig? =
        providers.firstOrNull { it.id == activeProviderId } ?: providers.firstOrNull()

    fun upsertProvider(c: ProviderConfig) {
        val i = providers.indexOfFirst { it.id == c.id }
        if (i >= 0) providers[i] = c else providers.add(c)
        if (activeProviderId == null) activeProviderId = c.id
        save()
    }

    fun deleteProvider(id: String) {
        providers.removeAll { it.id == id }
        if (activeProviderId == id) activeProviderId = providers.firstOrNull()?.id
        save()
    }

    fun setActiveProvider(id: String) {
        activeProviderId = id
        save()
    }

    // ---- Characters ------------------------------------------------------

    fun personaById(id: String): Persona? = personas.firstOrNull { it.id == id }

    fun upsertPersona(p: Persona) {
        val i = personas.indexOfFirst { it.id == p.id }
        if (i >= 0) personas[i] = p else personas.add(p)
        save()
    }

    fun deletePersona(id: String) {
        personas.firstOrNull { it.id == id }?.avatarPath?.let { File(it).delete() }
        conversations.filter { it.personaId == id }.forEach { Generator.stop(it.id) }
        conversations.removeAll { it.personaId == id }
        personas.removeAll { it.id == id }
        save()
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

    /** Starts a new chat. Reuses the latest one if nothing has been said in it yet. */
    fun newConversation(personaId: String): String {
        val latest = latestConversation(personaId)
        if (latest != null && latest.messages.none { it.role == "user" }) {
            val greeting = personaById(personaId)?.greeting.orEmpty()
            val current = latest.messages.firstOrNull()?.content.orEmpty()
            if (greeting != current) {
                updateConversation(latest.id) { it.copy(messages = greetingFor(personaId, it.createdAt)) }
            }
            return latest.id
        }
        val t = now()
        val c = Conversation(newId(), personaId, DEFAULT_TITLE, t, t, greetingFor(personaId, t))
        conversations.add(c)
        save()
        return c.id
    }

    private fun updateConversation(id: String, change: (Conversation) -> Conversation) {
        val i = conversations.indexOfFirst { it.id == id }
        if (i >= 0) {
            conversations[i] = change(conversations[i])
            save()
        }
    }

    fun appendMessage(convId: String, m: ChatMessage) {
        updateConversation(convId) { c ->
            val retitle = m.role == "user" && c.title == DEFAULT_TITLE
            c.copy(
                messages = c.messages + m,
                updatedAt = m.createdAt,
                title = if (retitle) titleFrom(m.content) else c.title
            )
        }
    }

    fun deleteMessage(convId: String, messageId: String) {
        updateConversation(convId) { c -> c.copy(messages = c.messages.filter { it.id != messageId }) }
    }

    fun renameConversation(convId: String, title: String) {
        updateConversation(convId) { it.copy(title = titleFrom(title)) }
    }

    fun deleteConversation(id: String) {
        Generator.stop(id)
        conversations.removeAll { it.id == id }
        save()
    }

    fun clearAllChats() {
        conversations.forEach { Generator.stop(it.id) }
        conversations.clear()
        save()
    }

    // ---- Settings --------------------------------------------------------

    fun setTheme(mode: String) {
        themeMode = mode
        save()
    }

    fun updateGlobalPrompt(text: String) {
        globalPrompt = text
        save()
    }

    fun updateBraveKey(key: String) {
        braveKey = key
        save()
    }
}
