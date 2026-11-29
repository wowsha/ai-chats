package com.wowsha.repilot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CommunityTest {
    @Test
    fun addsHttpsAndTrimsSlash() {
        assertEquals("https://repilot.example.com", Community.normalizeUrl(" repilot.example.com/ "))
        assertEquals("https://a.b", Community.normalizeUrl("https://a.b/api"))
    }

    @Test
    fun refusesPlainHttp() {
        try {
            Community.normalizeUrl("http://example.com")
            fail("expected an error")
        } catch (e: CommunityException) {
            assertTrue(e.message!!.contains("https"))
        }
    }

    @Test
    fun parsesTags() {
        assertEquals(listOf("a", "b c"), Community.parseTags(" A, b c ,a,,"))
        assertEquals(8, Community.parseTags("1,2,3,4,5,6,7,8,9,10").size)
    }

    @Test
    fun readsServerErrors() {
        assertEquals("Wrong username or password", Community.errorText(401, """{"detail":"Wrong username or password"}"""))
        assertEquals("bad", Community.errorText(422, """{"detail":[{"msg":"bad"}]}"""))
        assertTrue(Community.errorText(500, "oops").contains("500"))
    }
}
