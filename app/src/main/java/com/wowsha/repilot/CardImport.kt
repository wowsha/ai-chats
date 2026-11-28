package com.wowsha.repilot

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONObject

data class ImportedCard(
    val name: String,
    val description: String,
    val personality: String,
    val greeting: String,
    val exampleDialogue: String,
    val systemPrompt: String,
    val avatarPath: String?
)

/**
 * Reads character cards, the format used to move characters between chat apps.
 * Supports .json files and .png files with the card embedded (V1, V2 and V3 cards),
 * plus the simple name/title/greeting/definition JSON that Character.AI export tools produce.
 */
object CardImport {
    fun read(ctx: Context, uri: Uri): ImportedCard? {
        try {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val png = isPng(bytes)
            val json = if (png) pngCardJson(bytes) else String(bytes, Charsets.UTF_8)
            if (json.isNullOrBlank()) return null

            val root = JSONObject(json.trim().removePrefix("﻿"))
            val d = root.optJSONObject("data") ?: root

            val name = firstText(d, "name", "char_name").ifBlank { firstText(root, "name", "char_name") }
            if (name.isBlank()) return null

            fun fill(text: String, forGreeting: Boolean): String {
                val user = if (forGreeting) "you" else "User"
                return text
                    .replace("{{char}}", name, ignoreCase = true)
                    .replace("<BOT>", name)
                    .replace("{{user}}", user, ignoreCase = true)
                    .replace("<USER>", user)
                    .trim()
            }

            val scenario = firstText(d, "scenario")
            val description = buildString {
                append(fill(firstText(d, "description", "title"), false))
                if (scenario.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append("Scenario: ").append(fill(scenario, false))
                }
            }

            return ImportedCard(
                name = name,
                description = description,
                personality = fill(firstText(d, "personality"), false),
                greeting = fill(firstText(d, "first_mes", "greeting"), true),
                exampleDialogue = fill(firstText(d, "mes_example", "definition"), false),
                systemPrompt = fill(firstText(d, "system_prompt"), false),
                avatarPath = if (png) saveAvatar(ctx, uri) else null
            )
        } catch (e: Exception) {
            return null
        }
    }

    private fun firstText(obj: JSONObject, vararg keys: String): String {
        for (k in keys) {
            val v = obj.opt(k)
            if (v is String && v.isNotBlank()) return v
        }
        return ""
    }

    private fun isPng(b: ByteArray): Boolean =
        b.size > 8 &&
            b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() &&
            b[2] == 'N'.code.toByte() && b[3] == 'G'.code.toByte()

    /** Finds the card JSON hidden in a PNG text chunk ("ccv3" or "chara", base64 encoded). */
    private fun pngCardJson(b: ByteArray): String? {
        var pos = 8
        var found: String? = null
        while (pos + 8 <= b.size) {
            val length = ((b[pos].toInt() and 0xFF) shl 24) or
                ((b[pos + 1].toInt() and 0xFF) shl 16) or
                ((b[pos + 2].toInt() and 0xFF) shl 8) or
                (b[pos + 3].toInt() and 0xFF)
            val type = String(b, pos + 4, 4, Charsets.ISO_8859_1)
            val dataStart = pos + 8
            if (length < 0 || dataStart + length > b.size) break

            if (type == "tEXt") {
                var sep = dataStart
                while (sep < dataStart + length && b[sep] != 0.toByte()) sep++
                val keyword = String(b, dataStart, sep - dataStart, Charsets.ISO_8859_1)
                if (keyword == "ccv3" || keyword == "chara") {
                    val text = String(b, sep + 1, dataStart + length - sep - 1, Charsets.ISO_8859_1)
                    val decoded = String(Base64.decode(text, Base64.DEFAULT), Charsets.UTF_8)
                    if (keyword == "ccv3") return decoded
                    found = decoded
                }
            }
            if (type == "IEND") break
            pos = dataStart + length + 4 // skip the CRC
        }
        return found
    }
}
