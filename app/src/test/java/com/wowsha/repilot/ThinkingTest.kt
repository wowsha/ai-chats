package com.wowsha.repilot

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThinkingTest {
    private fun cfg(preset: String, effort: String, url: String = "") =
        ProviderConfig("i", preset, "n", url, "k", "m", effort)

    private fun body(c: ProviderConfig) = JSONObject().also { applyThinking(it, c) }

    @Test
    fun defaultSendsNothing() {
        for (p in listOf("openai", "anthropic", "openrouter", "nvidia")) {
            assertEquals(0, body(cfg(p, "off")).length())
        }
    }

    @Test
    fun openAiStyleSendsReasoningEffortIncludingNone() {
        assertEquals("high", body(cfg("openai", "high")).getString("reasoning_effort"))
        assertEquals("none", body(cfg("gemini", "none")).getString("reasoning_effort"))
        assertEquals("xhigh", body(cfg("custom", "xhigh")).getString("reasoning_effort"))
    }

    @Test
    fun nvidiaUsesASwitch() {
        val on = body(cfg("nvidia", "on")).getJSONObject("chat_template_kwargs")
        assertTrue(on.getBoolean("thinking"))
        val off = body(cfg("nvidia", "none")).getJSONObject("chat_template_kwargs")
        assertFalse(off.getBoolean("thinking"))
        assertFalse(off.getBoolean("enable_thinking"))
    }

    @Test
    fun anthropicUsesBudgets() {
        assertEquals(16384, body(cfg("anthropic", "high")).getJSONObject("thinking").getInt("budget_tokens"))
        assertEquals(4000, body(cfg("anthropic", "4000")).getJSONObject("thinking").getInt("budget_tokens"))
        assertEquals("disabled", body(cfg("anthropic", "none")).getJSONObject("thinking").getString("type"))
    }

    @Test
    fun openRouterUsesReasoningObject() {
        assertEquals("low", body(cfg("openrouter", "low")).getJSONObject("reasoning").getString("effort"))
        assertFalse(body(cfg("openrouter", "none")).getJSONObject("reasoning").getBoolean("enabled"))
    }

    @Test
    fun styleIsDetectedFromCustomUrls() {
        assertEquals("openrouter", thinkingStyle(cfg("custom", "low", "https://openrouter.ai/api/v1")))
        assertEquals("nvidia", thinkingStyle(cfg("custom", "low", "https://integrate.api.nvidia.com/v1")))
        assertEquals("openai", thinkingStyle(cfg("custom", "low", "http://x")))
    }
}
