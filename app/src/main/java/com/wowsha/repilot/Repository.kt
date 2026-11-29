package com.wowsha.repilot

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.room.Room
import java.io.File
import java.util.concurrent.Executors

/**
 * All persistence lives here: the Room database, secret encryption, and the one-time import
 * of the old data.json. Reads happen once at startup. Every later change is written as a small
 * targeted update on a single background thread, so writes keep their order and never block the UI.
 */
class Repository(private val ctx: Context) {
    private val db = Room.databaseBuilder(ctx, RepilotDb::class.java, "repilot.db")
        .addMigrations(MIGRATION_1_2)
        .build()
    private val dao = db.dao()
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private fun background(block: () -> Unit) {
        io.execute {
            try {
                block()
            } catch (e: Exception) {
                Log.e("Repilot", "Database write failed", e)
            }
        }
    }

    /** Loads everything on the background thread, then calls back on the main thread. */
    fun loadAsync(onLoaded: (Snapshot) -> Unit) {
        io.execute {
            val snapshot = try {
                load()
            } catch (e: Exception) {
                Log.e("Repilot", "Could not read the database", e)
                Snapshot(emptyList(), emptyList(), emptyList(), "system", null, "")
            }
            main.post { onLoaded(snapshot) }
        }
    }

    private fun load(): Snapshot {
        importLegacyJson()
        val settings = dao.settings().associate { it.key to it.value }
        val messages = dao.messages().groupBy { it.conversationId }
        val conversations = dao.conversations().map { c ->
            Conversation(
                id = c.id,
                personaId = c.personaId,
                title = c.title,
                createdAt = c.createdAt,
                updatedAt = c.updatedAt,
                messages = (messages[c.id] ?: emptyList()).map { it.toModel() },
                summary = c.summary,
                compactedThroughId = c.compactedThroughId
            )
        }
        return Snapshot(
            personas = dao.personas().map { it.toModel() },
            providers = dao.providers().map { it.toModel() },
            conversations = conversations,
            themeMode = settings["themeMode"] ?: "system",
            activeProviderId = settings["activeProviderId"]?.ifBlank { null },
            braveKey = SecretBox.decrypt(settings["braveKey"] ?: ""),
            globalPrompt = settings["globalPrompt"] ?: DEFAULT_GLOBAL_PROMPT,
            nerdMode = settings["nerdMode"] == "1",
            fontId = settings["font"] ?: "quicksand",
            readingSpeed = settings["readingSpeed"] ?: DEFAULT_READING_SPEED,
            serverUrl = settings["serverUrl"] ?: "",
            serverUser = settings["serverUser"] ?: "",
            serverToken = SecretBox.decrypt(settings["serverToken"] ?: ""),
            welcomeSeen = settings["welcomeSeen"] == "1",
            likedTags = settings["likedTags"] ?: ""
        )
    }

    /** Moves data from the old plain-text data.json into the database, then deletes that file. */
    private fun importLegacyJson() {
        val legacy = File(ctx.filesDir, "data.json")
        if (!legacy.exists()) return
        if (dao.personas().isNotEmpty() || dao.providers().isNotEmpty() || dao.conversations().isNotEmpty()) return
        val old = LegacyStore.read(legacy) ?: return

        db.runInTransaction(Runnable {
            old.personas.forEach { dao.upsertPersona(it.toRow()) }
            old.providers.forEach { dao.upsertProvider(it.toRow()) }
            old.conversations.forEach { c ->
                dao.upsertConversation(c.toRow())
                dao.upsertMessages(c.messages.map { it.toRow(c.id) })
            }
            dao.upsertSetting(SettingRow("themeMode", old.themeMode))
            dao.upsertSetting(SettingRow("activeProviderId", old.activeProviderId ?: ""))
            dao.upsertSetting(SettingRow("braveKey", SecretBox.encrypt(old.braveKey)))
            dao.upsertSetting(SettingRow("globalPrompt", old.globalPrompt))
        })

        // The old file held API keys as plain text, so it must not stay on disk.
        legacy.delete()
        File(ctx.filesDir, "data.json.tmp").delete()
    }

    // ---- Writes ----------------------------------------------------------

    fun savePersona(p: Persona) = background { dao.upsertPersona(p.toRow()) }

    fun deletePersona(id: String) = background {
        db.runInTransaction(Runnable {
            dao.deleteConversationsFor(id)
            dao.deletePersona(id)
        })
    }

    fun saveProvider(c: ProviderConfig) = background { dao.upsertProvider(c.toRow()) }

    fun deleteProvider(id: String) = background { dao.deleteProvider(id) }

    fun saveConversation(c: Conversation) = background { dao.upsertConversation(c.toRow()) }

    fun saveMessage(conversationId: String, m: ChatMessage) =
        background { dao.upsertMessage(m.toRow(conversationId)) }

    fun deleteMessage(id: String) = background { dao.deleteMessage(id) }

    fun replaceMessages(conversationId: String, messages: List<ChatMessage>) = background {
        db.runInTransaction(Runnable {
            dao.deleteMessagesIn(conversationId)
            dao.upsertMessages(messages.map { it.toRow(conversationId) })
        })
    }

    fun deleteConversation(id: String) = background { dao.deleteConversation(id) }

    fun clearConversations() = background { dao.deleteAllConversations() }

    fun saveSetting(key: String, value: String, secret: Boolean = false) = background {
        dao.upsertSetting(SettingRow(key, if (secret) SecretBox.encrypt(value) else value))
    }

    // ---- Mapping ---------------------------------------------------------

    private fun Persona.toRow() = PersonaRow(
        id = id, name = name, avatarPath = avatarPath, description = description,
        personality = personality, greeting = greeting, exampleDialogue = exampleDialogue,
        systemPrompt = systemPrompt, isExisting = isExisting, research = research, createdAt = createdAt,
        remoteId = remoteId, remoteVersion = remoteVersion, remoteOwner = remoteOwner,
        isMine = isMine, allowForking = allowForking, tags = tags
    )

    private fun PersonaRow.toModel() = Persona(
        id = id, name = name, avatarPath = avatarPath, description = description,
        personality = personality, greeting = greeting, exampleDialogue = exampleDialogue,
        systemPrompt = systemPrompt, isExisting = isExisting, research = research, createdAt = createdAt,
        remoteId = remoteId, remoteVersion = remoteVersion, remoteOwner = remoteOwner,
        isMine = isMine, allowForking = allowForking, tags = tags
    )

    private fun ProviderConfig.toRow() = ProviderRow(
        id = id, presetId = presetId, name = name, baseUrl = baseUrl,
        apiKey = SecretBox.encrypt(apiKey), model = model, effort = effort, contextWindow = contextWindow
    )

    private fun ProviderRow.toModel() = ProviderConfig(
        id = id, presetId = presetId, name = name, baseUrl = baseUrl,
        apiKey = SecretBox.decrypt(apiKey), model = model, effort = effort, contextWindow = contextWindow
    )

    private fun Conversation.toRow() = ConversationRow(
        id = id, personaId = personaId, title = title, createdAt = createdAt, updatedAt = updatedAt,
        summary = summary, compactedThroughId = compactedThroughId
    )

    private fun ChatMessage.toRow(conversationId: String) = MessageRow(
        id = id, conversationId = conversationId, role = role, content = content, createdAt = createdAt,
        outputTokens = outputTokens, genMillis = genMillis, ttftMillis = ttftMillis
    )

    private fun MessageRow.toModel() = ChatMessage(
        id = id, role = role, content = content, createdAt = createdAt,
        outputTokens = outputTokens, genMillis = genMillis, ttftMillis = ttftMillis
    )
}
