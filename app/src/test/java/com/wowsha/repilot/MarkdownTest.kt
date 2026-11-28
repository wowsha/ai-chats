package com.wowsha.repilot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTest {
    private fun plain(s: String) = inlineMarkdown(s).text

    @Test
    fun boldAndItalicMarkersAreRemoved() {
        assertEquals("bold and it", plain("**bold** and *it*"))
        assertEquals("both", plain("***both***"))
        assertEquals("under", plain("_under_"))
    }

    @Test
    fun stylesNest() {
        assertEquals("a b c", plain("**a *b* c**"))
        assertEquals("a b c", plain("*a **b** c*"))
    }

    @Test
    fun roleplayActionsWork() {
        assertEquals("smiles softly and waves", plain("*smiles softly* and waves"))
    }

    @Test
    fun strikethroughAndCode() {
        assertEquals("gone", plain("~~gone~~"))
        assertEquals("x = 1", plain("`x = 1`"))
    }

    @Test
    fun unclosedAndSpacedMarkersStayLiteral() {
        assertEquals("2 * 3 * 4", plain("2 * 3 * 4"))
        assertEquals("*oops", plain("*oops"))
        assertEquals("**oops", plain("**oops"))
        assertEquals("snake_case_word", plain("snake_case_word"))
    }

    @Test
    fun escapesWork() {
        assertEquals("*not italic*", plain("\\*not italic\\*"))
    }

    @Test
    fun webLinksKeepTheirLabelAndOtherBracketsStayLiteral() {
        assertEquals("site", plain("[site](https://example.com)"))
        assertEquals("[smiles](softly)", plain("[smiles](softly)"))
        assertEquals("[x](javascript:alert(1))", plain("[x](javascript:alert(1))"))
    }

    @Test
    fun blocksAreRecognised() {
        val blocks = parseBlocks("# Title\n\nHello\nthere\n\n- one\n- two\n1. first\n\n> quoted\n\n---")
        assertEquals(
            listOf(
                MdHeading(1, "Title"),
                MdParagraph("Hello\nthere"),
                MdListItem("•", 0, "one"),
                MdListItem("•", 0, "two"),
                MdListItem("1.", 0, "first"),
                MdQuote("quoted"),
                MdRule
            ),
            blocks
        )
    }

    @Test
    fun codeFencesAndUnclosedFences() {
        assertEquals(listOf(MdCode("a\nb")), parseBlocks("```\na\nb\n```"))
        assertEquals(listOf(MdCode("still going")), parseBlocks("```kotlin\nstill going"))
    }

    @Test
    fun actionLinesAreNotMistakenForLists() {
        assertEquals(listOf(MdParagraph("*waves* hi")), parseBlocks("*waves* hi"))
    }

    @Test
    fun nestedListsKeepIndent() {
        val blocks = parseBlocks("- a\n  - b")
        assertTrue(blocks[1] is MdListItem && (blocks[1] as MdListItem).indent == 1)
    }
}
