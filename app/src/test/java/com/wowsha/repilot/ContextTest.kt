package com.wowsha.repilot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextTest {
    private val persona = Persona("p", "Ada", null, "", "", "", "", "", false, null)

    private fun conv(count: Int, size: Int = 40, summary: String = "", through: String? = null) = Conversation(
        id = "c", personaId = "p", title = "t", createdAt = 0, updatedAt = 0,
        messages = (0 until count).map {
            ChatMessage("m$it", if (it % 2 == 0) "user" else "assistant", "x".repeat(size), it.toLong())
        },
        summary = summary, compactedThroughId = through
    )

    @Test
    fun estimatesAboutFourCharactersPerToken() {
        assertEquals(0, estimateTokens(""))
        assertEquals(25, estimateTokens("a".repeat(100)))
        assertEquals(10, estimateTokens("あ".repeat(10)))
    }

    @Test
    fun knownModelsGetTheirWindowAndUnknownGetsDefault() {
        assertEquals(1_000_000, defaultContextWindow("gemini-2.0-flash"))
        assertEquals(200_000, defaultContextWindow("claude-sonnet"))
        assertEquals(128_000, defaultContextWindow("something-new"))
    }

    @Test
    fun explicitWindowWinsOverGuess() {
        val cfg = ProviderConfig("i", "custom", "n", "u", "k", "gpt-4o", "off", 32_000)
        assertEquals(32_000, contextWindowOf(cfg))
        assertEquals(128_000, contextWindowOf(cfg.copy(contextWindow = 0)))
    }

    @Test
    fun activeMessagesSkipsSummarizedPart() {
        val c = conv(6, through = "m2")
        assertEquals(listOf("m3", "m4", "m5"), activeMessages(c).map { it.id })
        assertEquals(6, activeMessages(conv(6)).size)
        assertEquals(6, activeMessages(conv(6, through = "missing")).size)
    }

    @Test
    fun longChatsAreTrimmedFromTheOldestEnd() {
        val c = conv(100, size = 400)
        val plan = buildPlan(c, persona, "rules", 2_000)
        assertTrue(plan.messages.size < 100)
        assertEquals("m99", c.messages.last().id)
        assertEquals(c.messages.last().content, plan.messages.last().second)
        assertTrue(plan.messages.size >= 2)
    }

    @Test
    fun shortChatsAreSentWhole() {
        val plan = buildPlan(conv(50), persona, "rules", 100_000)
        assertEquals(50, plan.messages.size)
    }

    @Test
    fun summaryGoesIntoSystemText() {
        val text = systemTextFor(conv(4, summary = "They met at sea."), persona, "rules")
        assertTrue(text.contains("They met at sea."))
        assertTrue(!systemTextFor(conv(4), persona, "rules").contains("Memory of the earlier"))
    }

    @Test
    fun statsLine() {
        assertNull(formatStats(ChatMessage("a", "user", "hi", 0, 10, 1000, 100)))
        assertNull(formatStats(ChatMessage("a", "assistant", "hi", 0)))
        val line = formatStats(ChatMessage("a", "assistant", "hi", 0, 100, 2000, 800))
        assertNotNull(line)
        assertTrue(line!!.contains("~50.0 tok/s"))
        assertTrue(line.contains("~100 tokens"))
        assertTrue(line.contains("first token 0.8s"))
    }
}
