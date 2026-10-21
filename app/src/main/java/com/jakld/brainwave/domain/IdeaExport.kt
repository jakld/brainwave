package com.jakld.brainwave.domain

import com.jakld.brainwave.data.db.IdeaEntity
import com.jakld.brainwave.data.db.ThoughtEntity

/**
 * An idea as Markdown, the same for "convert to note", "copy as text" and sharing:
 * open thoughts as `- [ ]`, done ones as `- [x]`, discarded ones under their own heading.
 */
object IdeaExport {
    fun markdown(idea: IdeaEntity, thoughts: List<ThoughtEntity>, discardedHeading: String, withTitle: Boolean): String {
        val sorted = thoughts.sortedBy { it.createdAt }
        val active = sorted.filter { it.status != ThoughtStatus.DISCARDED }
        val discarded = sorted.filter { it.status == ThoughtStatus.DISCARDED }
        val sections = buildList {
            if (withTitle) add("# ${idea.title}")
            if (idea.description.isNotBlank()) add(idea.description.trim())
            if (active.isNotEmpty()) {
                add(active.joinToString("\n") { item(if (it.status == ThoughtStatus.DONE) "- [x] " else "- [ ] ", it.text) })
            }
            if (discarded.isNotEmpty()) {
                add("## $discardedHeading\n" + discarded.joinToString("\n") { item("- ", it.text) })
            }
        }
        return sections.joinToString("\n\n")
    }

    /** Continuation lines are indented, so a multi-line thought stays one list item. */
    private fun item(marker: String, text: String) = marker + text.trim().replace("\n", "\n  ")
}
