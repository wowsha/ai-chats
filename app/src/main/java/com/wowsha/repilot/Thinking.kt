package com.wowsha.repilot

import org.json.JSONObject

/**
 * Providers ask for "thinking" in different ways, so the choice stored in ProviderConfig.effort is
 * turned into the right request fields here. Stored values:
 *   "off"  send nothing, let the model use its own default
 *   "none" ask the model not to think
 *   "minimal", "low", "medium", "high" levels (any other text is sent as is, e.g. "xhigh")
 *   "on"   for providers that only have a switch
 */
fun thinkingStyle(cfg: ProviderConfig): String = when {
    cfg.presetId == "anthropic" || cfg.baseUrl.contains("anthropic.com") -> "anthropic"
    cfg.presetId == "openrouter" || cfg.baseUrl.contains("openrouter.ai") -> "openrouter"
    cfg.presetId == "nvidia" || cfg.baseUrl.contains("nvidia.com") -> "nvidia"
    else -> "openai"
}

/** The choices shown as chips, as (stored value, label). */
fun thinkingChoices(style: String): List<Pair<String, String>> = when (style) {
    "nvidia" -> listOf("off" to "Default", "none" to "Thinking off", "on" to "Thinking on")
    "anthropic" -> listOf(
        "off" to "Default", "none" to "Off", "low" to "Low", "medium" to "Medium", "high" to "High"
    )
    else -> listOf(
        "off" to "Default", "none" to "None", "minimal" to "Minimal",
        "low" to "Low", "medium" to "Medium", "high" to "High"
    )
}

private fun anthropicBudget(effort: String): Int = when (effort) {
    "minimal" -> 1024
    "low" -> 2048
    "medium" -> 8192
    "high" -> 16384
    else -> effort.toIntOrNull()?.coerceAtLeast(1024) ?: 8192 // a number means tokens
}

/** Adds the thinking fields for this provider to a request body. Does nothing for "off". */
fun applyThinking(body: JSONObject, cfg: ProviderConfig) {
    val e = cfg.effort.trim()
    if (e.isEmpty() || e == "off") return
    when (thinkingStyle(cfg)) {
        "anthropic" -> {
            if (e == "none") {
                body.put("thinking", JSONObject().put("type", "disabled"))
            } else {
                body.put(
                    "thinking",
                    JSONObject().put("type", "enabled").put("budget_tokens", anthropicBudget(e))
                )
            }
        }
        "openrouter" -> {
            body.put(
                "reasoning",
                if (e == "none") JSONObject().put("enabled", false) else JSONObject().put("effort", e)
            )
        }
        "nvidia" -> {
            // NIM models use different switch names, so both common ones are sent.
            val on = e != "none"
            body.put(
                "chat_template_kwargs",
                JSONObject().put("thinking", on).put("enable_thinking", on)
            )
        }
        else -> body.put("reasoning_effort", e)
    }
}
