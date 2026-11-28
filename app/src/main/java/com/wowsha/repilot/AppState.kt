package com.wowsha.repilot

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** App-wide state. Every change is saved to disk right away. */
object AppState {
    private var file: File? = null

    val personas = mutableStateListOf<Persona>()
    val providers = mutableStateListOf<ProviderConfig>()
    val chats = mutableStateMapOf<String, List<ChatMessage>>()

    var themeMode by mutableStateOf("system")
    var activeProviderId by mutableStateOf<String?>(null)
    var braveKey by mutableStateOf("")

    fun init(f: File) {
        file = f
        val s = Store.load(f)
        personas.clear()
        personas.addAll(s.personas)
        providers.clear()
        providers.addAll(s.providers)
        chats.clear()
        chats.putAll(s.chats)
        themeMode = s.themeMode
        activeProviderId = s.activeProviderId
        braveKey = s.braveKey
    }

    private fun save() {
        val f = file ?: return
        Store.save(
            f,
            Snapshot(
                personas = personas.toList(),
                providers = providers.toList(),
                chats = chats.toMap(),
                themeMode = themeMode,
                activeProviderId = activeProviderId,
                braveKey = braveKey
            )
        )
    }

    fun activeProvider(): ProviderConfig? =
        providers.firstOrNull { it.id == activeProviderId } ?: providers.firstOrNull()

    fun personaById(id: String): Persona? = personas.firstOrNull { it.id == id }

    fun upsertPersona(p: Persona) {
        val i = personas.indexOfFirst { it.id == p.id }
        if (i >= 0) personas[i] = p else personas.add(p)
        save()
    }

    fun deletePersona(id: String) {
        personas.removeAll { it.id == id }
        chats.remove(id)
        save()
    }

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

    fun messagesFor(personaId: String): List<ChatMessage> = chats[personaId] ?: emptyList()

    fun appendMessage(personaId: String, m: ChatMessage) {
        chats[personaId] = messagesFor(personaId) + m
        save()
    }

    fun setTheme(mode: String) {
        themeMode = mode
        save()
    }

    fun updateBraveKey(key: String) {
        braveKey = key
        save()
    }
}
