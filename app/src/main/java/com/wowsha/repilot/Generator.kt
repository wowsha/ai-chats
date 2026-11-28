package com.wowsha.repilot

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Runs replies in the background so they keep streaming even if you leave the chat screen.
 * The screens read the maps below to show progress.
 */
object Generator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = HashMap<String, Job>()

    /** conversation id -> text received so far ("" while waiting for the first words). */
    val streaming = mutableStateMapOf<String, String>()

    /** conversation id -> id the reply message will get once it is finished. */
    val streamIds = mutableStateMapOf<String, String>()

    /** conversation id -> short status such as "Researching ...". */
    val status = mutableStateMapOf<String, String>()

    /** conversation id -> last error message. */
    val errors = mutableStateMapOf<String, String>()

    fun isBusy(convId: String): Boolean = streaming.containsKey(convId)

    fun stop(convId: String) {
        jobs[convId]?.cancel()
    }

    fun start(convId: String) {
        if (streaming.containsKey(convId)) return
        val conv = AppState.conversation(convId) ?: return
        val cfg = AppState.activeProvider()
        if (cfg == null) {
            errors[convId] = "Add an AI provider in Settings first."
            return
        }

        errors.remove(convId)
        val messageId = newId()
        streaming[convId] = ""
        streamIds[convId] = messageId

        jobs[convId] = scope.launch {
            val raw = StringBuilder()
            try {
                var persona = AppState.personaById(conv.personaId)
                    ?: throw ApiException("This character no longer exists.")

                // Existing characters are researched once, before the first reply.
                if (persona.isExisting && persona.research == null) {
                    status[convId] = "Researching ${persona.name}..."
                    val brief = try {
                        withContext(Dispatchers.IO) { Research.run(persona, cfg, AppState.braveKey) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        errors[convId] = "Research failed (${e.message}). Replying without it."
                        ""
                    }
                    AppState.upsertPersona(persona.copy(research = brief))
                    persona = AppState.personaById(persona.id) ?: persona
                }
                status.remove(convId)

                val history = (AppState.conversation(convId)?.messages ?: emptyList())
                    .takeLast(40)
                    .map { it.role to it.content }

                val system = persona.systemPromptText(AppState.globalPrompt)
                Api.chatStream(cfg, listOf("system" to system) + history)
                    .collect { piece ->
                        raw.append(piece)
                        streaming[convId] = cleanReply(raw.toString())
                    }

                if (cleanReply(raw.toString()).isBlank()) {
                    throw ApiException("The model sent an empty reply.")
                }
            } catch (e: CancellationException) {
                // Stopped by the user. Whatever arrived so far is kept.
            } catch (e: Exception) {
                errors[convId] = e.message ?: "Request failed"
            } finally {
                val text = cleanReply(raw.toString()).trim()
                if (text.isNotEmpty()) {
                    AppState.appendMessage(convId, ChatMessage(messageId, "assistant", text, now()))
                }
                streaming.remove(convId)
                streamIds.remove(convId)
                status.remove(convId)
                jobs.remove(convId)
            }
        }
    }
}
