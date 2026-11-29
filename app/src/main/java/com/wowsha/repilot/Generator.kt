package com.wowsha.repilot

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CONTINUE_HINT =
    "(Continue the scene. Write your next message without waiting for me.)"

private const val SUMMARY_RULES =
    "You write memory notes for a long roleplay chat so it can continue after the old messages are " +
        "removed. Write plain text with short paragraphs or simple lines, no headings, no em dashes. " +
        "Keep what matters: who the characters are, the user's name and preferences, relationships, " +
        "key events in order, promises and plans, important facts, the current situation, and the tone " +
        "of the conversation. Drop small talk and repetition. Keep it under 350 words. If previous " +
        "memory notes are given, merge them with the new messages into one updated set of notes."

/**
 * Runs replies in the background so they keep streaming even if you leave the chat.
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

    /** conversation id -> lines describing what research is searching and finding (nerd mode). */
    val researchLog = mutableStateMapOf<String, List<String>>()

    /** conversation id -> estimated tokens per second while a reply streams. */
    val liveSpeed = mutableStateMapOf<String, Float>()

    /** conversation ids whose memory is being compacted right now. */
    val compacting = mutableStateMapOf<String, Boolean>()

    fun isWorking(convId: String): Boolean =
        streaming.containsKey(convId) || compacting.containsKey(convId)

    fun stop(convId: String) {
        jobs[convId]?.cancel()
    }

    private fun log(convId: String, line: String) {
        // Called from a background thread, so hop to the main thread before touching state.
        scope.launch { researchLog[convId] = (researchLog[convId] ?: emptyList()) + line }
    }

    fun start(convId: String) {
        if (isWorking(convId)) return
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
            val charsPerSecond = readingCharsPerSecond(AppState.readingSpeed)
            var shown = 0.0
            var pacer: Job? = null
            var requestAt = 0L
            var firstAt = 0L
            var lastAt = 0L
            try {
                var persona = AppState.personaById(conv.personaId)
                    ?: throw ApiException("This character no longer exists.")

                // Existing characters are researched once, before the first reply.
                if (persona.isExisting && persona.research == null) {
                    status[convId] = "Researching ${persona.name}..."
                    researchLog.remove(convId)
                    val brief = try {
                        withContext(Dispatchers.IO) {
                            Research.run(persona, cfg, AppState.braveKey) { line -> log(convId, line) }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        log(convId, "Research failed: ${e.message}")
                        errors[convId] = "Research failed (${e.message}). Replying without it."
                        ""
                    }
                    AppState.upsertPersona(persona.copy(research = brief))
                    persona = AppState.personaById(persona.id) ?: persona
                }

                // Make room first if the chat is close to the model's limit.
                val window = contextWindowOf(cfg)
                val current = AppState.conversation(convId)
                    ?: throw ApiException("This chat no longer exists.")
                if (contextTokens(current, persona, AppState.globalPrompt) >= window * COMPACT_AT) {
                    status[convId] = "Compacting memory..."
                    try {
                        compactConversation(convId, cfg)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        errors[convId] = "Could not compact the chat (${e.message}). Continuing without it."
                    }
                }
                status.remove(convId)

                val latest = AppState.conversation(convId)
                    ?: throw ApiException("This chat no longer exists.")
                val plan = buildPlan(latest, persona, AppState.globalPrompt, window)

                requestAt = now()
                if (charsPerSecond > 0) {
                    // Reveals the reply at a readable pace, however fast the model produced it.
                    pacer = launch {
                        var last = now()
                        while (true) {
                            delay(33)
                            val t = now()
                            val visible = cleanReply(raw.toString())
                            shown = pacedStep(shown, visible.length, charsPerSecond, t - last)
                            last = t
                            streaming[convId] = visible.substring(0, snapToWord(visible, shown.toInt()))
                        }
                    }
                }
                // Sent with an empty input box: nudge the character to carry on by itself.
                val outgoing = if (plan.messages.lastOrNull()?.first == "user") plan.messages
                else plan.messages + ("user" to CONTINUE_HINT)
                Api.chatStream(cfg, listOf("system" to plan.system) + outgoing)
                    .collect { piece ->
                        val t = now()
                        if (firstAt == 0L) firstAt = t
                        lastAt = t
                        raw.append(piece)
                        val visible = cleanReply(raw.toString())
                        if (charsPerSecond <= 0) streaming[convId] = visible
                        if (lastAt - firstAt >= 500) {
                            liveSpeed[convId] = estimateTokens(visible) * 1000f / (lastAt - firstAt)
                        }
                    }

                if (cleanReply(raw.toString()).isBlank()) {
                    throw ApiException("The model sent an empty reply.")
                }

                // The model may be done long before the reader is. Let the text finish appearing.
                while (pacer != null && shown.toInt() < cleanReply(raw.toString()).length) delay(50)
            } catch (e: CancellationException) {
                // Stopped by the user. Whatever arrived so far is kept.
            } catch (e: Exception) {
                errors[convId] = e.message ?: "Request failed"
            } finally {
                pacer?.cancel()
                val text = cleanReply(raw.toString()).trim()
                if (text.isNotEmpty()) {
                    val generation = if (firstAt > 0) lastAt - firstAt else 0L
                    val firstToken = if (firstAt > 0 && requestAt > 0) firstAt - requestAt else 0L
                    AppState.appendMessage(
                        convId,
                        ChatMessage(messageId, "assistant", text, now(), estimateTokens(text), generation, firstToken)
                    )
                }
                streaming.remove(convId)
                streamIds.remove(convId)
                status.remove(convId)
                liveSpeed.remove(convId)
                researchLog.remove(convId)
                jobs.remove(convId)
            }
        }
    }

    /** Summarizes older messages on request. [onDone] gets a short message for the user. */
    fun compact(convId: String, onDone: (String) -> Unit) {
        if (isWorking(convId)) {
            onDone("Wait for the current reply to finish first.")
            return
        }
        val cfg = AppState.activeProvider()
        if (cfg == null) {
            onDone("Add an AI provider in Settings first.")
            return
        }
        compacting[convId] = true
        status[convId] = "Compacting memory..."
        jobs[convId] = scope.launch {
            var message = "Cancelled."
            try {
                val count = compactConversation(convId, cfg)
                message = if (count > 0) {
                    "Summarized $count earlier messages to free up context."
                } else {
                    "Nothing to compact yet. The newest $KEEP_RECENT messages are always kept."
                }
            } catch (e: CancellationException) {
                // Cancelled by the user.
            } catch (e: Exception) {
                message = "Could not compact: ${e.message}"
            } finally {
                compacting.remove(convId)
                status.remove(convId)
                jobs.remove(convId)
                onDone(message)
            }
        }
    }

    /** Folds older messages into the chat's memory notes. Returns how many were summarized. */
    private suspend fun compactConversation(convId: String, cfg: ProviderConfig): Int {
        val conv = AppState.conversation(convId) ?: return 0
        val active = activeMessages(conv)
        val cut = active.size - KEEP_RECENT
        if (cut < 2) return 0

        val old = active.take(cut)
        val who = AppState.personaById(conv.personaId)?.name ?: "Character"
        val transcript = old.joinToString("\n\n") {
            (if (it.role == "user") "User" else who) + ": " + it.content
        }
        val prompt = buildString {
            if (conv.summary.isNotBlank()) {
                append("Previous memory notes:\n").append(conv.summary.trim()).append("\n\n")
            }
            append("New messages to fold in:\n").append(transcript)
        }

        // Thinking is not needed for summarizing, so it is turned off to save time and cost.
        val reply = withContext(Dispatchers.IO) {
            Api.chat(cfg.copy(effort = "off"), listOf("system" to SUMMARY_RULES, "user" to prompt))
        }
        val summary = cleanReply(reply).trim()
        if (summary.isBlank()) throw ApiException("The model returned an empty summary.")

        AppState.setSummary(convId, summary, old.last().id)
        return old.size
    }
}
