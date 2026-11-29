package com.wowsha.repilot

/** Builds a character brief from web search results before the first chat message. */
object Research {
    /**
     * [log] receives a line for every step, so nerd mode can show what is being searched and found.
     * It is called from a background thread.
     */
    fun run(persona: Persona, cfg: ProviderConfig, braveKey: String, log: (String) -> Unit = {}): String {
        val engine = if (braveKey.isNotBlank()) "Brave Search" else "DuckDuckGo + Wikipedia"
        val queries = listOf(persona.name, "${persona.name} personality biography")

        val found = ArrayList<String>()
        for (query in queries) {
            log("Searching $engine: \"$query\"")
            try {
                val results = Search.search(query, braveKey) { log(it) }
                log("  ${results.size} result(s)")
                results.forEach { log("  - " + it.replace("\n", " ").take(220)) }
                found += results
            } catch (e: Exception) {
                log("  search failed: ${e.message}")
            }
        }

        val snippets = found.distinct().take(14)
        if (snippets.isEmpty()) log("No search results. Using only the description you wrote.")
        log("Asking ${cfg.model} to write a character brief from ${snippets.size} snippet(s)...")

        val sources = if (snippets.isEmpty()) "(no search results found)"
        else snippets.joinToString("\n") { "- $it" }
        val reply = Api.chat(
            cfg,
            listOf(
                "system" to "You prepare short character briefs for roleplay chats. Use the search " +
                    "snippets and the user's description. If the snippets are thin, say so and rely " +
                    "on the description. Cover: who the character is, personality, speaking style, " +
                    "key facts, and how to behave in chat. Keep it under 350 words. Do not use em dashes.",
                "user" to "Character: ${persona.name}\nUser description: ${persona.description}\n\n" +
                    "Search snippets:\n$sources"
            )
        )
        val brief = cleanReply(reply).trim()
        log("Brief ready (${brief.length} characters).")
        return brief
    }
}
