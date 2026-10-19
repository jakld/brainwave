package com.jakld.brainwave.domain

/**
 * The small Markdown subset Brainwave renders: headings, bullet/numbered lists, `- [ ]` checklists,
 * quotes, rules, code fences, and inline **bold**, _italic_, ~~strike~~, `code` and links.
 * Parsing is line-based, so a checkbox knows its source line and can be toggled in place.
 */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val indent: Int, val text: String) : MdBlock
    data class Numbered(val indent: Int, val number: String, val text: String) : MdBlock
    data class Check(val indent: Int, val checked: Boolean, val text: String, val line: Int) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val text: String) : MdBlock
    data object Rule : MdBlock
    data object Blank : MdBlock
}

object Markdown {
    private val heading = Regex("""^(#{1,3})\s+(.*)$""")
    private val check = Regex("""^(\s*)[-*+]\s+\[([ xX])]\s?(.*)$""")
    private val bullet = Regex("""^(\s*)[-*+]\s+(.*)$""")
    private val numbered = Regex("""^(\s*)(\d+)[.)]\s+(.*)$""")
    private val quote = Regex("""^>\s?(.*)$""")
    private val rule = Regex("""^\s*([-*_])(\s*\1){2,}\s*$""")

    /** Prefix that continues a list on Enter: indent, marker and (unchecked) box. */
    private val listPrefix = Regex("""^(\s*)([-*+]\s+\[[ xX]]\s|[-*+]\s+|\d+[.)]\s+)""")

    fun parse(src: String): List<MdBlock> {
        val out = mutableListOf<MdBlock>()
        val lines = src.lines()
        val para = StringBuilder()
        fun flush() {
            if (para.isNotEmpty()) out += MdBlock.Paragraph(para.toString())
            para.clear()
        }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.trimStart().startsWith("```")) {
                flush()
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[i])
                    i++
                }
                out += MdBlock.Code(code.toString())
                i++
                continue
            }
            val block: MdBlock? = when {
                line.isBlank() -> MdBlock.Blank
                rule.matches(line) -> MdBlock.Rule
                else -> heading.matchEntire(line)?.let { MdBlock.Heading(it.groupValues[1].length, it.groupValues[2]) }
                    ?: check.matchEntire(line)?.let { MdBlock.Check(indentOf(it.groupValues[1]), it.groupValues[2] != " ", it.groupValues[3], i) }
                    ?: bullet.matchEntire(line)?.let { MdBlock.Bullet(indentOf(it.groupValues[1]), it.groupValues[2]) }
                    ?: numbered.matchEntire(line)?.let { MdBlock.Numbered(indentOf(it.groupValues[1]), it.groupValues[2], it.groupValues[3]) }
                    ?: quote.matchEntire(line)?.let { MdBlock.Quote(it.groupValues[1]) }
            }
            if (block == null) {
                if (para.isNotEmpty()) para.append('\n')
                para.append(line)
            } else {
                flush()
                // Collapse runs of blank lines into one spacer.
                if (block != MdBlock.Blank || out.lastOrNull() != MdBlock.Blank) out += block
            }
            i++
        }
        flush()
        while (out.lastOrNull() == MdBlock.Blank) out.removeAt(out.lastIndex)
        while (out.firstOrNull() == MdBlock.Blank) out.removeAt(0)
        return out
    }

    private fun indentOf(ws: String) = ws.replace("\t", "  ").length / 2

    /** Flips the checkbox on [line] of [src]; other lines are untouched. */
    fun toggleCheck(src: String, line: Int): String {
        val lines = src.lines().toMutableList()
        val m = check.matchEntire(lines.getOrNull(line) ?: return src) ?: return src
        val checked = m.groupValues[2] != " "
        val boxAt = lines[line].indexOf('[')
        lines[line] = lines[line].replaceRange(boxAt, boxAt + 3, if (checked) "[ ]" else "[x]")
        return lines.joinToString("\n")
    }

    /** (checked, total) checklist items, or null if there are none. */
    fun checklistProgress(src: String): Pair<Int, Int>? {
        var done = 0
        var total = 0
        for (l in src.lineSequence()) {
            val m = check.matchEntire(l) ?: continue
            total++
            if (m.groupValues[2] != " ") done++
        }
        return if (total == 0) null else done to total
    }

    /** Plain text for list previews, notifications and sharing: markers removed, boxes as ☐/☑. */
    fun plain(src: String): String = src.lines().joinToString("\n") { line ->
        check.matchEntire(line)?.let { "${it.groupValues[1]}${if (it.groupValues[2] != " ") "☑" else "☐"} ${it.groupValues[3]}" }
            ?: heading.matchEntire(line)?.groupValues?.get(2)
            ?: bullet.matchEntire(line)?.let { "${it.groupValues[1]}• ${it.groupValues[2]}" }
            ?: quote.matchEntire(line)?.groupValues?.get(1)
            ?: if (line.trimStart().startsWith("```")) "" else line
    }.let(::stripInline).trim()

    fun stripInline(s: String): String = s
        .replace(Regex("""\[([^]]+)]\(([^)]+)\)"""), "$1")
        .replace(Regex("""(\*\*|__)(.+?)\1"""), "$2")
        .replace(Regex("""~~(.+?)~~"""), "$1")
        .replace(Regex("""(?<![\w*])[*_]([^*_\n]+)[*_](?![\w*])"""), "$1")
        .replace(Regex("""`([^`]+)`"""), "$1")

    /**
     * List continuation for the editor. Called with the text before and after an edit; when the edit
     * inserted a single newline right after a list item, returns the new text and cursor with the
     * marker continued (numbers counted up, boxes unchecked). Enter on an empty item ends the list.
     */
    fun continueList(before: String, after: String, cursor: Int): Pair<String, Int>? {
        if (after.length != before.length + 1 || cursor < 1 || cursor > after.length || after[cursor - 1] != '\n') return null
        if (after.removeRange(cursor - 1, cursor) != before) return null
        val lineStart = after.lastIndexOf('\n', cursor - 2) + 1
        val prevLine = after.substring(lineStart, cursor - 1)
        val m = listPrefix.find(prevLine) ?: return null
        val prefix = m.value
        if (prevLine.length == prefix.length) {
            // Empty item: remove its marker and the new line instead of continuing.
            val text = after.removeRange(lineStart, cursor)
            return text to lineStart
        }
        val next = numbered.matchEntire(prevLine)?.let { n ->
            val sep = prefix.trimEnd().last()
            "${n.groupValues[1]}${n.groupValues[2].toInt() + 1}$sep "
        } ?: prefix.replace(Regex("""\[[xX]]"""), "[ ]")
        return after.substring(0, cursor) + next + after.substring(cursor) to cursor + next.length
    }

    /** Toggles a line prefix (e.g. "- [ ] ") on the line containing [cursor]. */
    fun toggleLinePrefix(src: String, cursor: Int, prefix: String): Pair<String, Int> {
        val c = cursor.coerceIn(0, src.length)
        val start = src.lastIndexOf('\n', c - 1) + 1
        val line = src.substring(start).substringBefore('\n')
        val existing = listPrefix.find(line)?.value ?: heading.find(line)?.let { line.takeWhile { ch -> ch == '#' } + " " }
        return if (existing == prefix) {
            src.removeRange(start, start + prefix.length) to (c - prefix.length).coerceAtLeast(start)
        } else {
            val without = if (existing != null && line.startsWith(existing)) src.removeRange(start, start + existing.length) else src
            val shift = prefix.length - (if (existing != null && line.startsWith(existing)) existing.length else 0)
            without.substring(0, start) + prefix + without.substring(start) to (c + shift).coerceAtLeast(start + prefix.length)
        }
    }

    /** Wraps the selection in [marker] (or inserts a pair and puts the cursor between). */
    fun wrapSelection(src: String, start: Int, end: Int, marker: String): Triple<String, Int, Int> {
        val s = minOf(start, end).coerceIn(0, src.length)
        val e = maxOf(start, end).coerceIn(0, src.length)
        val text = src.substring(0, s) + marker + src.substring(s, e) + marker + src.substring(e)
        return Triple(text, s + marker.length, e + marker.length)
    }
}
