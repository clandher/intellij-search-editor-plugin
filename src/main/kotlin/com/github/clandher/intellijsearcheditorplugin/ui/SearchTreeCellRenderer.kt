package com.github.clandher.intellijsearcheditorplugin.ui

import com.github.clandher.intellijsearcheditorplugin.model.MatchRange
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import javax.swing.JTree
import javax.swing.tree.DefaultMutableTreeNode

internal class SearchTreeCellRenderer : ColoredTreeCellRenderer() {

    override fun customizeCellRenderer(
        tree: JTree,
        value: Any?,
        selected: Boolean,
        expanded: Boolean,
        leaf: Boolean,
        row: Int,
        hasFocus: Boolean,
    ) {
        val node = value as? DefaultMutableTreeNode ?: return
        when (val data = node.userObject) {
            is TreeRow.FileRow -> renderFile(data)
            is TreeRow.MatchRow -> renderMatch(data)
            is TreeRow.ContextRow -> renderContext(data)
            TreeRow.SeparatorRow -> renderSeparator()
            else -> append(data?.toString().orEmpty())
        }
    }

    private fun renderFile(row: TreeRow.FileRow) {
        icon = row.file.fileType.icon
        append(row.file.name, SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
        append("  ${row.relativePath}", SimpleTextAttributes.GRAYED_ATTRIBUTES)
        val matches = if (row.matchCount == 1) "1 match" else "${row.matchCount} matches"
        append("  ($matches)", SimpleTextAttributes.GRAYED_ATTRIBUTES)
    }

    private fun renderMatch(row: TreeRow.MatchRow) {
        append("${row.match.lineNumber + 1}: ", SimpleTextAttributes.GRAYED_ATTRIBUTES)
        val expanded = expandTabs(row.match.lineText)
        renderHighlighted(
            text = expanded.text,
            ranges = listOf(MatchRange(row.match.matchStart, row.match.matchEnd)),
            offsetMap = expanded.offsets,
            base = SimpleTextAttributes.REGULAR_ATTRIBUTES,
            highlight = matchHighlightAttributes(),
        )
    }

    private fun renderContext(row: TreeRow.ContextRow) {
        append("${row.line.lineNumber + 1}: ", SimpleTextAttributes.GRAYED_ATTRIBUTES)
        val expanded = expandTabs(row.line.text)
        renderHighlighted(
            text = expanded.text,
            ranges = row.line.matches,
            offsetMap = expanded.offsets,
            base = SimpleTextAttributes.GRAYED_ATTRIBUTES,
            highlight = contextHighlightAttributes(),
        )
    }

    private fun renderSeparator() {
        append("──────────────────────────", SimpleTextAttributes.GRAYED_ATTRIBUTES)
    }

    private fun renderHighlighted(
        text: String,
        ranges: List<MatchRange>,
        offsetMap: IntArray,
        base: SimpleTextAttributes,
        highlight: SimpleTextAttributes,
    ) {
        if (ranges.isEmpty()) {
            append(text, base)
            return
        }
        val sorted = ranges
            .map { MatchRange(mapOffset(offsetMap, it.start), mapOffset(offsetMap, it.end)) }
            .filter { it.end > it.start && it.start < text.length }
            .sortedBy { it.start }

        var cursor = 0
        for (r in sorted) {
            val start = r.start.coerceAtMost(text.length)
            val end = r.end.coerceAtMost(text.length)
            if (start > cursor) {
                append(text.substring(cursor, start), base)
            }
            if (end > start) {
                append(text.substring(start, end), highlight)
            }
            cursor = end.coerceAtLeast(cursor)
        }
        if (cursor < text.length) {
            append(text.substring(cursor), base)
        }
    }

    private fun mapOffset(offsetMap: IntArray, originalOffset: Int): Int = when {
        offsetMap.isEmpty() -> originalOffset
        originalOffset < 0 -> 0
        originalOffset >= offsetMap.size -> offsetMap.last()
        else -> offsetMap[originalOffset]
    }

    private data class ExpandedLine(val text: String, val offsets: IntArray)

    /**
     * Preserves leading whitespace so context lines keep their original code indentation,
     * but normalises hard tabs to [TAB_WIDTH] spaces so the tree renderer measures every
     * line consistently. Returns an offset map: `offsets[i]` is the column in the expanded
     * string corresponding to the character that was originally at index `i`.
     */
    private fun expandTabs(s: String): ExpandedLine {
        val map = IntArray(s.length + 1)
        val sb = StringBuilder(s.length)
        var col = 0
        for (i in s.indices) {
            map[i] = col
            val ch = s[i]
            if (ch == '\t') {
                val pad = TAB_WIDTH - (col % TAB_WIDTH)
                repeat(pad) { sb.append(' ') }
                col += pad
            } else {
                sb.append(ch)
                col++
            }
        }
        map[s.length] = col
        return ExpandedLine(sb.toString(), map)
    }

    private fun matchHighlightAttributes(): SimpleTextAttributes =
        SimpleTextAttributes(
            SimpleTextAttributes.STYLE_SEARCH_MATCH or SimpleTextAttributes.STYLE_BOLD,
            null,
        )

    private fun contextHighlightAttributes(): SimpleTextAttributes =
        SimpleTextAttributes(SimpleTextAttributes.STYLE_SEARCH_MATCH, null)

    companion object {
        private const val TAB_WIDTH: Int = 4
    }
}
