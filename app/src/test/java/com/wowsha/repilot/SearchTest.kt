package com.wowsha.repilot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    @Test
    fun parsesDuckDuckGoHtml() {
        val html = """
            <a rel="nofollow" class="result__a" href="https://x">MrBeast - <b>Wikipedia</b></a>
            <a class="result__snippet" href="https://x">Jimmy Donaldson &amp; his <b>YouTube</b> channel.</a>
            <a class="result__a" href="https://y">Second</a>
            <a class="result__snippet" href="https://y">Another &quot;result&quot;.</a>
        """.trimIndent()
        val out = Search.parseDuckDuckGoHtml(html)
        assertEquals(2, out.size)
        assertEquals("MrBeast - Wikipedia: Jimmy Donaldson & his YouTube channel.", out[0])
        assertTrue(out[1].endsWith("Another \"result\"."))
    }

    @Test
    fun emptyPageGivesNoResults() {
        assertTrue(Search.parseDuckDuckGoHtml("<html></html>").isEmpty())
    }
}
