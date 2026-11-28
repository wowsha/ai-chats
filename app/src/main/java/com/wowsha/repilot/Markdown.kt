package com.wowsha.repilot

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- Blocks --------------------------------------------------------------

sealed interface MdBlock
data class MdParagraph(val text: String) : MdBlock
data class MdHeading(val level: Int, val text: String) : MdBlock
data class MdListItem(val marker: String, val indent: Int, val text: String) : MdBlock
data class MdQuote(val text: String) : MdBlock
data class MdCode(val code: String) : MdBlock
data object MdRule : MdBlock

private val HEADING = Regex("^(#{1,6})\\s+(.*)$")
private val LIST_ITEM = Regex("^(\\s*)([-+*]|\\d{1,3}[.)])\\s+(.*)$")
private val RULE = Regex("^\\s{0,3}([-*_])(\\s*\\1){2,}\\s*$")

/**
 * Splits text into headings, lists, quotes, code blocks, rules and paragraphs.
 * Single line breaks inside a paragraph are kept, which suits chat. An unclosed code fence runs
 * to the end, so a half-streamed code block already looks right.
 */
fun parseBlocks(text: String): List<MdBlock> {
    val lines = text.replace("\r\n", "\n").split("\n")
    val out = ArrayList<MdBlock>()
    val paragraph = StringBuilder()

    fun flush() {
        if (paragraph.isNotEmpty()) {
            out.add(MdParagraph(paragraph.toString()))
            paragraph.setLength(0)
        }
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                flush()
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[i])
                    i++
                }
                out.add(MdCode(code.toString()))
            }
            trimmed.isEmpty() -> flush()
            RULE.matches(line) -> {
                flush()
                out.add(MdRule)
            }
            HEADING.matches(trimmed) -> {
                flush()
                val m = HEADING.find(trimmed)!!
                out.add(MdHeading(m.groupValues[1].length, m.groupValues[2].trim()))
            }
            trimmed.startsWith(">") -> {
                flush()
                val quote = StringBuilder()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    if (quote.isNotEmpty()) quote.append('\n')
                    quote.append(lines[i].trim().removePrefix(">").removePrefix(" "))
                    i++
                }
                out.add(MdQuote(quote.toString()))
                continue
            }
            LIST_ITEM.matches(line) -> {
                flush()
                val m = LIST_ITEM.find(line)!!
                val marker = m.groupValues[2]
                out.add(MdListItem(if (marker[0].isDigit()) marker else "•", m.groupValues[1].length / 2, m.groupValues[3]))
            }
            else -> {
                if (paragraph.isNotEmpty()) paragraph.append('\n')
                paragraph.append(line)
            }
        }
        i++
    }
    flush()
    return out
}

// ---- Inline --------------------------------------------------------------

private const val ESCAPABLE = "\\`*_~[]()#>-+!."

/**
 * Handles `code`, ***bold italic***, **bold**, __bold__, *italic*, _italic_, ~~strike~~,
 * [links](https://...) and backslash escapes. Styles nest, so **bold with *italic* inside** works.
 * Markers that never close, or that sit next to spaces (like "2 * 3 * 4"), stay as plain text.
 */
fun inlineMarkdown(text: String, codeBackground: Color = Color(0x33888888)): AnnotatedString =
    buildAnnotatedString { appendInline(text, codeBackground) }

private fun boundaryBefore(text: String, i: Int): Boolean = i == 0 || !text[i - 1].isLetterOrDigit()

/** Finds the closing marker for a span that starts at [from], or -1. */
private fun findClose(text: String, from: Int, marker: String): Int {
    var j = from
    while (j <= text.length - marker.length) {
        if (text[j] == '\\') {
            j += 2
            continue
        }
        if (text.startsWith(marker, j)) {
            val single = marker.length == 1
            if (single && j + 1 < text.length && text[j + 1] == marker[0]) {
                // A doubled marker inside a single-marker span belongs to nested bold, skip it.
                j += 2
                continue
            }
            val contentBefore = j > from && !text[j - 1].isWhitespace()
            val after = j + marker.length
            val wordEdge = marker[0] != '_' || after >= text.length || !text[after].isLetterOrDigit()
            if (contentBefore && wordEdge) return j
        }
        j++
    }
    return -1
}

private fun AnnotatedString.Builder.appendInline(text: String, codeBg: Color) {
    val n = text.length
    var i = 0
    while (i < n) {
        val c = text[i]

        if (c == '\\' && i + 1 < n && ESCAPABLE.indexOf(text[i + 1]) >= 0) {
            append(text[i + 1])
            i += 2
            continue
        }

        if (c == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }

        if (c == '[') {
            val close = text.indexOf(']', i + 1)
            if (close > i + 1 && close + 1 < n && text[close + 1] == '(') {
                val end = text.indexOf(')', close + 2)
                if (end > close + 2) {
                    val label = text.substring(i + 1, close)
                    val url = text.substring(close + 2, end).trim()
                    // Only web links become tappable. Anything else, like "[smiles](softly)", stays as written.
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        withLink(
                            LinkAnnotation.Url(
                                url,
                                TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
                            )
                        ) { append(label) }
                        i = end + 1
                        continue
                    }
                }
            }
        }

        if (c == '*' && text.startsWith("***", i)) {
            val end = text.indexOf("***", i + 3)
            if (end > i + 3) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                    appendInline(text.substring(i + 3, end), codeBg)
                }
                i = end + 3
                continue
            }
        }

        if ((c == '*' || c == '_' || c == '~') && i + 1 < n && text[i + 1] == c) {
            val marker = "$c$c"
            val canOpen = i + 2 < n && !text[i + 2].isWhitespace() && (c != '_' || boundaryBefore(text, i))
            val end = if (canOpen) findClose(text, i + 2, marker) else -1
            if (end > 0) {
                val style = if (c == '~') {
                    SpanStyle(textDecoration = TextDecoration.LineThrough)
                } else {
                    SpanStyle(fontWeight = FontWeight.Bold)
                }
                withStyle(style) { appendInline(text.substring(i + 2, end), codeBg) }
                i = end + 2
            } else {
                append(marker)
                i += 2
            }
            continue
        }

        if (c == '*' || c == '_') {
            val canOpen = i + 1 < n && !text[i + 1].isWhitespace() && (c != '_' || boundaryBefore(text, i))
            val end = if (canOpen) findClose(text, i + 1, c.toString()) else -1
            if (end > 0) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    appendInline(text.substring(i + 1, end), codeBg)
                }
                i = end + 1
                continue
            }
        }

        append(c)
        i++
    }
}

// ---- Rendering -----------------------------------------------------------

@Composable
fun MarkdownText(text: String, color: Color, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseBlocks(text) }
    val codeBackground = color.copy(alpha = 0.12f)
    val body = MaterialTheme.typography.bodyLarge

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (block in blocks) {
            when (block) {
                is MdParagraph -> Text(inlineMarkdown(block.text, codeBackground), color = color, style = body)
                is MdHeading -> Text(
                    inlineMarkdown(block.text, codeBackground),
                    color = color,
                    fontWeight = FontWeight.Bold,
                    style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        3 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                )
                is MdListItem -> Row(modifier = Modifier.padding(start = (block.indent * 16).dp)) {
                    Text(block.marker, color = color, style = body, modifier = Modifier.width(24.dp))
                    Text(inlineMarkdown(block.text, codeBackground), color = color, style = body)
                }
                is MdQuote -> Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(color.copy(alpha = 0.4f))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(inlineMarkdown(block.text, codeBackground), color = color.copy(alpha = 0.85f), style = body)
                }
                is MdCode -> CodeBlock(block.code, color, codeBackground)
                MdRule -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(color.copy(alpha = 0.3f))
                )
            }
        }
    }
}

@Composable
private fun CodeBlock(code: String, color: Color, background: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .horizontalScroll(rememberScrollState())
            .padding(10.dp)
    ) {
        Text(code, color = color, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
    }
}
