package com.wowsha.repilot

/** Builds a character brief from web search results before the first chat message. */
object Research {
    fun run(persona: Persona, cfg: ProviderConfig, braveKey: String): String {
        val snippets = (Search.search("${persona.name} character", braveKey) +
            Search.search("${persona.name} personality and biography", braveKey))
            .distinct()
            .take(14)
        val sources = if (snippets.isEmpty()) "(no search results found)"
        else snippets.joinToString("\n") { "- $it" }
        return Api.chat(
            cfg,
            listOf(
                "system" to "You prepare short character briefs for roleplay chats. Use the search " +
                    "snippets and the user's description. If the snippets are thin, say so and rely " +
                    "on the description. Cover: who the character is, personality, speaking style, " +
                    "key facts, and how to behave in chat. Keep it under 350 words.",
                "user" to "Character: ${persona.name}\nUser description: ${persona.description}\n\n" +
                    "Search snippets:\n$sources"
            )
        )
    }
}
