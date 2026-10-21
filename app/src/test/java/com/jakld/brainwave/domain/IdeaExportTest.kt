package com.jakld.brainwave.domain

import com.jakld.brainwave.data.db.IdeaEntity
import com.jakld.brainwave.data.db.ThoughtEntity
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class IdeaExportTest {
    private val t0 = Instant.parse("2026-01-01T00:00:00Z")
    private fun idea(description: String = "") = IdeaEntity("i", "App", description, createdAt = t0, updatedAt = t0)
    private fun thought(id: String, text: String, status: ThoughtStatus = ThoughtStatus.OPEN, minute: Long) =
        ThoughtEntity(id, "i", text, t0.plusSeconds(minute * 60), t0, status)

    @Test
    fun checklistAndDiscardedSection() {
        val thoughts = listOf(
            thought("c", "Widget", ThoughtStatus.DISCARDED, 3),
            thought("a", "Kotlin", ThoughtStatus.DONE, 1),
            thought("b", "Dark mode\nwith system default", minute = 2),
        )
        assertEquals(
            "# App\n\nA notes app\n\n- [x] Kotlin\n- [ ] Dark mode\n  with system default\n\n## Verworfen\n- Widget",
            IdeaExport.markdown(idea("A notes app"), thoughts, "Verworfen", withTitle = true),
        )
    }

    @Test
    fun noEmptySections() {
        assertEquals("- [ ] one", IdeaExport.markdown(idea(), listOf(thought("a", "one", minute = 1)), "Discarded", withTitle = false))
        assertEquals("# App", IdeaExport.markdown(idea(), emptyList(), "Discarded", withTitle = true))
        assertEquals("## Discarded\n- gone", IdeaExport.markdown(idea(), listOf(thought("a", "gone", ThoughtStatus.DISCARDED, 1)), "Discarded", withTitle = false))
    }

    @Test
    fun convertedNoteHasTappableChecklist() {
        val md = IdeaExport.markdown(idea(), listOf(thought("a", "x", ThoughtStatus.DONE, 1), thought("b", "y", minute = 2)), "D", withTitle = false)
        assertEquals(1 to 2, Markdown.checklistProgress(md))
    }
}
