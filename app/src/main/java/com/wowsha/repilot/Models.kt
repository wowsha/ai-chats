package com.wowsha.repilot

import java.util.UUID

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
    val research: String?
)

data class ChatMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val createdAt: Long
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

/** Heuristic: show the thinking control only for models that usually support it. */
fun supportsThinking(model: String): Boolean {
    val m = model.lowercase()
    return listOf("o1", "o3", "o4", "gpt-5", "reason", "r1", "thinking", "qwen3", "gemini-2.5", "gemini-3")
        .any { m.contains(it) }
}

fun Persona.systemPromptText(): String = buildString {
    appendLine("You are roleplaying as $name. Stay in character and reply the way $name would.")
    if (description.isNotBlank()) appendLine("Description: $description")
    if (personality.isNotBlank()) appendLine("Personality: $personality")
    if (exampleDialogue.isNotBlank()) appendLine("Example dialogue:\n$exampleDialogue")
    if (!research.isNullOrBlank()) appendLine("Researched background (from web search):\n$research")
    if (systemPrompt.isNotBlank()) appendLine(systemPrompt)
}
