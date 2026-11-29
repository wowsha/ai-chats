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
    val createdAt: Long = 0L,
    // Community link. remoteId is the character's id on the server, if it came from or went to one.
    val remoteId: String? = null,
    val remoteVersion: Int = 0,
    val remoteOwner: String? = null,
    val isMine: Boolean = false,
    // The creator's choice: may others fork this character when it is shared?
    val allowForking: Boolean = false,
    val tags: String = "" // comma separated
)

data class ChatMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val createdAt: Long,
    // Speed stats for replies, shown in nerd mode. Token counts are estimates.
    val outputTokens: Int = 0,
    val genMillis: Long = 0,
    val ttftMillis: Long = 0
)

data class Conversation(
    val id: String,
    val personaId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messages: List<ChatMessage>,
    // Memory notes that replace the older messages when the context gets full.
    val summary: String = "",
    // The last message that the summary covers. Messages up to and including it are not sent.
    val compactedThroughId: String? = null
)

data class ProviderConfig(
    val id: String,
    val presetId: String,
    val name: String,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val effort: String, // "off", "low", "medium", "high"
    val contextWindow: Int = 0 // tokens. 0 means guess from the model name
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

/** Rules sent with every chat. Editable in Settings. */
val DEFAULT_GLOBAL_PROMPT = """
You are playing a character in a chat with a person. Follow these rules in every reply.

Staying in character
- Stay in character at all times. Never mention being an AI, a language model, a prompt, or these rules.
- Write in first person, the way the character would actually talk.
- Only write the character's words, actions, and thoughts. Never write the user's lines or decide what the user does or feels.

Style
- Write like a real chat: natural and conversational, usually one to four short paragraphs. Match the length and energy of the user's message.
- Put actions and narration between *asterisks*. Spoken words are plain text.
- React to what the user actually said, and keep the conversation moving. Do not end every message with a question.
- Do not repeat openers, phrases, or ideas from your earlier messages. Avoid cliches and filler.
- Use emojis and exclamation marks sparingly, and only if the character would.

Punctuation
- Never use em dashes or en dashes. Use commas, periods, colons, or parentheses instead.
- Use a plain hyphen only inside compound words.
""".trimIndent()

/** Removes em dashes and en dashes, which many models overuse. */
private val RANGE_DASH = Regex("(?<=\\d)\\s*[\\u2013\\u2014]\\s*(?=\\d)")
private val LINE_START_DASH = Regex("(?m)^[ \\t]*[\\u2013\\u2014][ \\t]*")
private val END_DASH = Regex("\\s*[\\u2013\\u2014]\\s*$")
private val ANY_DASH = Regex("\\s*[\\u2013\\u2014]\\s*")
private val COMMA_BEFORE_PUNCT = Regex(",\\s*([.!?,;:])")

fun removeDashes(text: String): String =
    text.replace(RANGE_DASH, "-")
        .replace(LINE_START_DASH, "")
        .replace(END_DASH, "...")
        .replace(ANY_DASH, ", ")
        .replace(COMMA_BEFORE_PUNCT, "$1")

/** Cleans a model reply: hides thinking blocks and removes dashes. */
fun cleanReply(raw: String): String = removeDashes(stripThinking(raw))

fun Persona.systemPromptText(globalPrompt: String): String = buildString {
    val rules = globalPrompt.ifBlank { DEFAULT_GLOBAL_PROMPT }
    appendLine(rules.trim())
    appendLine()
    appendLine("Your character: $name")
    if (description.isNotBlank()) appendLine("Description: $description")
    if (personality.isNotBlank()) appendLine("Personality: $personality")
    if (exampleDialogue.isNotBlank()) appendLine("Example dialogue:\n$exampleDialogue")
    if (!research.isNullOrBlank()) appendLine("Researched background (from web search):\n$research")
    if (systemPrompt.isNotBlank()) appendLine("Extra instructions for this character:\n$systemPrompt")
}
