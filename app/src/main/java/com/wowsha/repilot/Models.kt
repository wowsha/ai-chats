package com.wowsha.repilot

import java.util.UUID

const val DEFAULT_TITLE = "New chat"

data class Persona(
    val id: String,
    val name: String,
    val avatarPath: String?,
    val description: String,
    val personality: String,
    val greeting: String,
    val exampleDialogue: String,
    val systemPrompt: String,
    val isExisting: Boolean,
    val research: String?,
    val createdAt: Long = 0L
)

data class ChatMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val createdAt: Long
)

data class Conversation(
    val id: String,
    val personaId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messages: List<ChatMessage>
)

data class ProviderConfig(
    val id: String,
    val presetId: String,
    val name: String,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val effort: String // "off", "low", "medium", "high"
)

data class Preset(val id: String, val name: String, val baseUrl: String)

val PRESETS = listOf(
    Preset("openai", "OpenAI", "https://api.openai.com/v1"),
    Preset("groq", "Groq", "https://api.groq.com/openai/v1"),
    Preset("openrouter", "OpenRouter", "https://openrouter.ai/api/v1"),
    Preset("gemini", "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai"),
    Preset("anthropic", "Anthropic", "https://api.anthropic.com/v1"),
    Preset("nvidia", "NVIDIA NIM", "https://integrate.api.nvidia.com/v1"),
    Preset("custom", "Custom", "")
)

val EFFORTS = listOf("off", "low", "medium", "high")

fun newId(): String = UUID.randomUUID().toString()

fun now(): Long = System.currentTimeMillis()

fun titleFrom(text: String): String {
    val clean = text.replace(Regex("\\s+"), " ").trim()
    return if (clean.isEmpty()) DEFAULT_TITLE else clean.take(40)
}

/** Heuristic: show the thinking control only for models that usually support it. */
fun supportsThinking(model: String): Boolean {
    val m = model.lowercase()
    return listOf("o1", "o3", "o4", "gpt-5", "reason", "r1", "thinking", "qwen3", "gemini-2.5", "gemini-3")
        .any { m.contains(it) }
}

/** Removes <think>...</think> blocks that some reasoning models put inside the reply. */
fun stripThinking(raw: String): String {
    var s = raw
    while (true) {
        val start = s.indexOf("<think>")
        if (start < 0) break
        val end = s.indexOf("</think>", start)
        s = if (end < 0) s.substring(0, start) else s.substring(0, start) + s.substring(end + 8)
    }
    return s.trimStart()
}

fun Persona.systemPromptText(): String = buildString {
    appendLine("You are roleplaying as $name. Stay in character and reply the way $name would.")
    appendLine("Write in first person like a real chat: conversational, usually one to four short paragraphs.")
    appendLine("Put actions or narration between *asterisks*. Do not mention being an AI unless $name would.")
    if (description.isNotBlank()) appendLine("Description: $description")
    if (personality.isNotBlank()) appendLine("Personality: $personality")
    if (exampleDialogue.isNotBlank()) appendLine("Example dialogue:\n$exampleDialogue")
    if (!research.isNullOrBlank()) appendLine("Researched background (from web search):\n$research")
    if (systemPrompt.isNotBlank()) appendLine(systemPrompt)
}
