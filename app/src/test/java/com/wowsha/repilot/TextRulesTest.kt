package com.wowsha.repilot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextRulesTest {
    private val em = "—"
    private val en = "–"

    @Test
    fun emDashBetweenWordsBecomesComma() {
        assertEquals("wait, what", removeDashes("wait${em}what"))
        assertEquals("Hello, world", removeDashes("Hello $em world"))
    }

    @Test
    fun dashBeforePunctuationDoesNotLeaveStrayComma() {
        assertEquals("wait!", removeDashes("wait$em!"))
    }

    @Test
    fun trailingAndLeadingDashes() {
        assertEquals("stop...", removeDashes("stop$em"))
        assertEquals("yes", removeDashes("$em yes"))
    }

    @Test
    fun numberRangesKeepAHyphen() {
        assertEquals("5-7", removeDashes("5${en}7"))
    }

    @Test
    fun plainHyphensAreUntouched() {
        assertEquals("well-known", removeDashes("well-known"))
    }

    @Test
    fun thinkingBlocksAreHidden() {
        assertEquals("Hi", stripThinking("<think>secret</think>Hi"))
        assertEquals("", stripThinking("<think>still thinking"))
        assertEquals("Hello", cleanReply("<think>x</think>Hello"))
    }

    @Test
    fun cleanReplyRemovesDashesToo() {
        assertEquals("a, b", cleanReply("a${em}b"))
    }
}
