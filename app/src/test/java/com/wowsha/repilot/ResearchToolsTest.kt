package com.wowsha.repilot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResearchToolsTest {
    @Test
    fun onlyPublicAddressesAreReadable() {
        assertTrue(Search.isPublicUrl("https://en.wikipedia.org/wiki/Minecraft"))
        assertTrue(Search.isPublicUrl("http://example.com/a"))
        assertFalse(Search.isPublicUrl("http://localhost:8080/"))
        assertFalse(Search.isPublicUrl("http://192.168.1.1/admin"))
        assertFalse(Search.isPublicUrl("http://10.0.0.5/"))
        assertFalse(Search.isPublicUrl("http://172.20.1.1/"))
        assertFalse(Search.isPublicUrl("http://127.0.0.1/"))
        assertFalse(Search.isPublicUrl("http://169.254.169.254/latest/meta-data"))
        assertFalse(Search.isPublicUrl("http://[::1]/"))
        assertFalse(Search.isPublicUrl("http://printer.local/"))
        assertFalse(Search.isPublicUrl("file:///etc/passwd"))
        assertFalse(Search.isPublicUrl("not a url"))
    }

    @Test
    fun htmlBecomesText() {
        val html = "<html><head><title>x</title></head><body><script>bad()</script><p>Hello &amp; welcome</p><div>World</div></body></html>"
        assertEquals("Hello & welcome World", Search.htmlToText(html))
    }
}
