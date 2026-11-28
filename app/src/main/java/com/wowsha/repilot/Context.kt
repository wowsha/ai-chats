package com.wowsha.repilot

import java.util.Locale
import kotlin.math.ceil

/** Newest messages that are always kept word for word when compacting. */
const val KEEP_RECENT = 8

/** Compact automatically once this share of the context window is used. */
const val COMPACT_AT = 0.80

private const val PER_MESSAGE_OVERHEAD = 4

/**
 * Rough token estimate: about 4 characters per token for most text, and one token per
 * character for Chinese, Japanese and Korean. Real tokenizers differ, so every number
 * shown to the user is marked as approximate.
 */
fun estimateTokens(text: String): Int {
    var tokens = 0.0
    for (c in text) tokens += if (c.code >= 0x2E80) 1.0 else 0.25
    return ceil(tokens).toInt()
}

/** A guess at the context size, used when the provider does not report one. */
fun defaultContextWindow(model: String): Int {
    val m = model.lowercase()
    return when {
        "gpt-4.1" in m -> 1_000_000
        "gpt-5" in m -> 400_000
        m.startsWith("o1") || m.startsWith("o3") || m.startsWith("o4") -> 200_000
        "gpt-4o" in m || "gpt-4-turbo" in m -> 128_000
        "gpt-3.5" in m -> 16_000
        "gpt-4" in m -> 8_000
        "claude" in m -> 200_000
        "gemini" in m -> 1_000_000
        "llama-3.1" in m || "llama3.1" in m || "llama-3.3" in m || "llama3.3" in m || "llama-4" in m -> 128_000
        "llama3" in m || "llama-3" in m -> 8_000
        "mistral" in m || "mixtral" in m -> 32_000
        "deepseek" in m -> 64_000
        "qwen" in m -> 32_000
        "gemma" in m -> 8_000
        else -> 128_000
    }
}

fun contextWindowOf(cfg: ProviderConfig): Int =
    if (cfg.contextWindow > 0) cfg.contextWindow else defaultContextWindow(cfg.model)

/** The messages that are still sent to the model: everything after the summarized part. */
fun activeMessages(conv: Conversation): List<ChatMessage> {
    val boundary = conv.compactedThroughId ?: return conv.messages
    val index = conv.messages.indexOfFirst { it.id == boundary }
    return if (index < 0) conv.messages else conv.messages.drop(index + 1)
}

/** Character rules and research, plus the memory notes if the chat has been compacted. */
fun systemTextFor(conv: Conversation, persona: Persona, globalPrompt: String): String {
    val base = persona.systemPromptText(globalPrompt)
    return if (conv.summary.isBlank()) {
        base
    } else {
        base + "\nMemory of the earlier conversation. This already happened, so do not repeat it:\n" +
            conv.summary.trim() + "\n"
    }
}

/** Estimated tokens the next request would use, before any trimming. */
fun contextTokens(conv: Conversation, persona: Persona, globalPrompt: String): Int =
    estimateTokens(systemTextFor(conv, persona, globalPrompt)) +
        activeMessages(conv).sumOf { estimateTokens(it.content) + PER_MESSAGE_OVERHEAD }

class RequestPlan(val system: String, val messages: List<Pair<String, String>>)

/**
 * Builds what is actually sent. If the chat still does not fit the window after compaction,
 * the oldest messages are left out, but the newest two are always kept.
 */
fun buildPlan(conv: Conversation, persona: Persona, globalPrompt: String, window: Int): RequestPlan {
    val system = systemTextFor(conv, persona, globalPrompt)
    var messages = activeMessages(conv)
    var tokens = estimateTokens(system) + messages.sumOf { estimateTokens(it.content) + PER_MESSAGE_OVERHEAD }
    while (tokens > window && messages.size > 2) {
        tokens -= estimateTokens(messages.first().content) + PER_MESSAGE_OVERHEAD
        messages = messages.drop(1)
    }
    return RequestPlan(system, messages.map { it.role to it.content })
}

/** The nerd mode line under a reply, or null if there is nothing to show. */
fun formatStats(m: ChatMessage): String? {
    if (m.role != "assistant" || m.outputTokens <= 0) return null
    val parts = ArrayList<String>()
    if (m.genMillis >= 300) {
        parts.add(String.format(Locale.US, "~%.1f tok/s", m.outputTokens * 1000f / m.genMillis))
    }
    parts.add("~${m.outputTokens} tokens")
    if (m.ttftMillis > 0) {
        parts.add(String.format(Locale.US, "first token %.1fs", m.ttftMillis / 1000f))
    }
    if (m.genMillis > 0) {
        parts.add(String.format(Locale.US, "%.1fs", (m.ttftMillis + m.genMillis) / 1000f))
    }
    return parts.joinToString(" · ")
}
