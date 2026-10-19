package com.jakld.brainwave.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MarkdownTest {
    @Test
    fun parsesBlocks() {
        val blocks = Markdown.parse("# Title\n\nSome text\nmore\n- [ ] open\n- [x] done\n- bullet\n2. second\n> quote\n---")
        assertEquals(
            listOf(
                MdBlock.Heading(1, "Title"),
                MdBlock.Blank,
                MdBlock.Paragraph("Some text\nmore"),
                MdBlock.Check(0, false, "open", 4),
                MdBlock.Check(0, true, "done", 5),
                MdBlock.Bullet(0, "bullet"),
                MdBlock.Numbered(0, "2", "second"),
                MdBlock.Quote("quote"),
                MdBlock.Rule,
            ),
            blocks,
        )
    }

    @Test
    fun togglesOnlyThatLine() {
        val src = "a\n- [ ] one\n  - [x] two"
        assertEquals("a\n- [x] one\n  - [x] two", Markdown.toggleCheck(src, 1))
        assertEquals("a\n- [ ] one\n  - [ ] two", Markdown.toggleCheck(src, 2))
        assertEquals(src, Markdown.toggleCheck(src, 0))
    }

    @Test
    fun progress() {
        assertEquals(1 to 3, Markdown.checklistProgress("- [x] a\n- [ ] b\n* [ ] c\ntext"))
        assertNull(Markdown.checklistProgress("no list"))
    }

    @Test
    fun plainStripsMarkers() {
        assertEquals("Title\n☐ open\n☑ done\n• bold and italic", Markdown.plain("## Title\n- [ ] open\n- [x] done\n- **bold** and _italic_"))
    }

    @Test
    fun continuesChecklist() {
        val before = "- [x] milk"
        val after = "- [x] milk\n"
        assertEquals("- [x] milk\n- [ ] " to 17, Markdown.continueList(before, after, 11))
    }

    @Test
    fun continuesNumbers() {
        assertEquals("1. a\n2. " to 8, Markdown.continueList("1. a", "1. a\n", 5))
    }

    @Test
    fun enterOnEmptyItemEndsList() {
        assertEquals("- a\n" to 4, Markdown.continueList("- a\n- ", "- a\n- \n", 7))
    }

    @Test
    fun ignoresPasteAndPlainLines() {
        assertNull(Markdown.continueList("text", "text\n", 5))
        assertNull(Markdown.continueList("- a", "- a\nb\n", 7))
    }

    @Test
    fun togglesLinePrefix() {
        assertEquals("- [ ] buy" to 9, Markdown.toggleLinePrefix("buy", 3, "- [ ] "))
        assertEquals("buy" to 3, Markdown.toggleLinePrefix("- [ ] buy", 9, "- [ ] "))
        // Switching list type replaces the marker.
        assertEquals("- [ ] buy" to 9, Markdown.toggleLinePrefix("- buy", 5, "- [ ] "))
    }

    @Test
    fun wraps() {
        assertEquals(Triple("a **b** c", 4, 5), Markdown.wrapSelection("a b c", 2, 3, "**"))
        assertTrue(Markdown.wrapSelection("", 0, 0, "_").first == "__")
    }
}
