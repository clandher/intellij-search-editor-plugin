package com.github.clandher.intellijsearcheditorplugin.ui

import com.github.clandher.intellijsearcheditorplugin.bundle.SearchEditorBundle
import com.github.clandher.intellijsearcheditorplugin.model.ContextLine
import com.github.clandher.intellijsearcheditorplugin.model.FileMatches
import com.github.clandher.intellijsearcheditorplugin.model.LineMatch
import com.github.clandher.intellijsearcheditorplugin.model.SearchResults
import com.github.clandher.intellijsearcheditorplugin.service.SearchEditorSettings
import com.github.clandher.intellijsearcheditorplugin.service.SearchService
import com.intellij.icons.AllIcons
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.JBColor
import com.intellij.ui.JBIntSpinner
import com.intellij.ui.SimpleColoredComponent
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.Alarm
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import java.awt.FlowLayout
import java.awt.event.ActionEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.util.TreeMap
import javax.swing.AbstractAction
import javax.swing.BorderFactory
import javax.swing.BoxLayout
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.KeyStroke
import javax.swing.event.DocumentEvent
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath
import javax.swing.tree.TreeSelectionModel

internal sealed class TreeRow {
    data class FileRow(val file: VirtualFile, val matchCount: Int, val relativePath: String) : TreeRow()
    data class MatchRow(val file: VirtualFile, val match: LineMatch) : TreeRow()
    data class ContextRow(val file: VirtualFile, val line: ContextLine) : TreeRow()
    data object SeparatorRow : TreeRow()
}

class SearchResultsPanel(
    private val project: Project,
    initial: SearchResults,
    parentDisposable: Disposable,
) : JPanel(BorderLayout()) {

    private val settings: SearchEditorSettings = SearchEditorSettings.getInstance()

    private val queryField: JBTextField = JBTextField(initial.query, 32)
    private val contextSpinner: JBIntSpinner =
        JBIntSpinner(maxOf(initial.contextBefore, initial.contextAfter), 0, 50)
    private val caseSensitiveCheck: JBCheckBox =
        JBCheckBox(SearchEditorBundle.message("editor.toolbar.caseSensitive"), initial.caseSensitive)
    private val wholeWordsCheck: JBCheckBox =
        JBCheckBox(SearchEditorBundle.message("editor.toolbar.wholeWords"), initial.wholeWords)
    private val regexCheck: JBCheckBox =
        JBCheckBox(SearchEditorBundle.message("editor.toolbar.regex"), initial.regex)
    private val includeField: JBTextField = JBTextField(initial.includeGlobs).apply {
        toolTipText = SearchEditorBundle.message("editor.toolbar.includeTooltip")
    }
    private val excludeField: JBTextField = JBTextField(initial.excludeGlobs).apply {
        toolTipText = SearchEditorBundle.message("editor.toolbar.excludeTooltip")
    }

    private val headerLabel: JBLabel = JBLabel().apply {
        icon = AllIcons.Actions.Find
        border = JBUI.Borders.empty(4, 12, 8, 12)
    }
    private val treeRoot: DefaultMutableTreeNode = DefaultMutableTreeNode("root")
    private val treeModel: DefaultTreeModel = DefaultTreeModel(treeRoot)
    private val tree: Tree = Tree(treeModel)
    private val scrollPane: JBScrollPane = JBScrollPane(tree)
    private val stickyHeader: SimpleColoredComponent = SimpleColoredComponent().apply {
        border = JBUI.Borders.empty(2, 6)
    }
    private val stickyHeaderPanel: JPanel = JPanel(BorderLayout()).apply {
        background = JBColor.background()
        border = BorderFactory.createMatteBorder(0, 0, 1, 0, JBColor.border())
        add(stickyHeader, BorderLayout.CENTER)
        isVisible = false
    }

    private val alarm: Alarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, parentDisposable)

    @Volatile
    private var searchInFlight: Boolean = false

    @Volatile
    private var pendingRerun: Boolean = false

    private var history: MutableList<String> = settings.recentQueries.toMutableList()
    private var historyIndex: Int = -1
    private var suppressHistoryReset: Boolean = false

    val preferredFocusComponent: JComponent get() = queryField

    init {
        border = JBUI.Borders.empty()

        tree.isRootVisible = false
        tree.showsRootHandles = true
        tree.cellRenderer = SearchTreeCellRenderer()
        tree.selectionModel.selectionMode = TreeSelectionModel.SINGLE_TREE_SELECTION
        tree.toggleClickCount = 0
        wireNavigation()

        val top = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createMatteBorder(0, 0, 1, 0, JBColor.border())
            add(buildToolbar())
            add(headerLabel)
        }

        add(top, BorderLayout.NORTH)

        val resultsArea = JPanel(BorderLayout())
        resultsArea.add(stickyHeaderPanel, BorderLayout.NORTH)
        resultsArea.add(scrollPane, BorderLayout.CENTER)
        add(resultsArea, BorderLayout.CENTER)

        scrollPane.viewport.addChangeListener { updateStickyHeader() }

        wireListeners()
        rebuildTree(initial)
        updateIdleHeader()

        if (initial.query.isNotBlank()) {
            scheduleSearch(immediate = true)
        }
    }

    private fun buildToolbar(): JComponent {
        val container = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
        }

        val row1 = JPanel(FlowLayout(FlowLayout.LEFT, 8, 4))
        row1.add(JBLabel(SearchEditorBundle.message("editor.toolbar.query")))
        row1.add(queryField)
        row1.add(JBLabel(SearchEditorBundle.message("editor.toolbar.context")))
        row1.add(contextSpinner)
        row1.add(caseSensitiveCheck)
        row1.add(wholeWordsCheck)
        row1.add(regexCheck)

        container.add(row1)
        container.add(buildFilterRow(SearchEditorBundle.message("editor.toolbar.include"), includeField))
        container.add(buildFilterRow(SearchEditorBundle.message("editor.toolbar.exclude"), excludeField))
        return container
    }

    private fun buildFilterRow(labelText: String, field: JBTextField): JComponent {
        val row = JPanel(BorderLayout(8, 0)).apply {
            border = JBUI.Borders.empty(2, 8)
        }
        row.add(JBLabel(labelText), BorderLayout.WEST)
        row.add(field, BorderLayout.CENTER)
        return row
    }

    private fun wireListeners() {
        queryField.document.addDocumentListener(object : DocumentAdapter() {
            override fun textChanged(e: DocumentEvent) {
                if (!suppressHistoryReset) historyIndex = -1
                scheduleSearch()
            }
        })
        val debouncedTextListener = object : DocumentAdapter() {
            override fun textChanged(e: DocumentEvent) = scheduleSearch()
        }
        includeField.document.addDocumentListener(debouncedTextListener)
        excludeField.document.addDocumentListener(debouncedTextListener)

        contextSpinner.addChangeListener {
            scheduleSearch(immediate = true)
        }
        caseSensitiveCheck.addActionListener {
            scheduleSearch(immediate = true)
        }
        wholeWordsCheck.addActionListener {
            scheduleSearch(immediate = true)
        }
        regexCheck.addActionListener {
            scheduleSearch(immediate = true)
        }

        val older = object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent) = browseHistory(direction = +1)
        }
        val newer = object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent) = browseHistory(direction = -1)
        }
        queryField.inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), KEY_HIST_OLDER)
        queryField.inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), KEY_HIST_NEWER)
        queryField.actionMap.put(KEY_HIST_OLDER, older)
        queryField.actionMap.put(KEY_HIST_NEWER, newer)

        val submit = object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent) = scheduleSearch(immediate = true)
        }
        queryField.inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), KEY_SUBMIT)
        queryField.actionMap.put(KEY_SUBMIT, submit)
    }

    private fun scheduleSearch(immediate: Boolean = false) {
        alarm.cancelAllRequests()
        val delay = if (immediate) 0 else IDLE_DELAY_MS
        alarm.addRequest({ runSearch() }, delay)
    }

    private fun browseHistory(direction: Int) {
        if (history.isEmpty()) return
        val nextIndex = (historyIndex + direction).coerceIn(-1, history.size - 1)
        if (nextIndex == historyIndex) return
        historyIndex = nextIndex
        val newText = if (nextIndex == -1) "" else history[nextIndex]
        suppressHistoryReset = true
        try {
            queryField.text = newText
            queryField.caretPosition = newText.length
        } finally {
            suppressHistoryReset = false
        }
        scheduleSearch(immediate = true)
    }

    private fun runSearch() {
        if (searchInFlight) {
            pendingRerun = true
            return
        }
        val query = queryField.text?.trim().orEmpty()
        val context = contextSpinner.number
        val caseSensitive = caseSensitiveCheck.isSelected
        val wholeWords = wholeWordsCheck.isSelected
        val regex = regexCheck.isSelected
        val include = includeField.text.orEmpty()
        val exclude = excludeField.text.orEmpty()

        // Persist settings on every executed search.
        settings.contextLines = context
        settings.caseSensitive = caseSensitive
        settings.wholeWords = wholeWords
        settings.regex = regex
        settings.includeGlobs = include
        settings.excludeGlobs = exclude

        if (query.isBlank()) {
            rebuildTree(
                SearchResults(
                    query = "",
                    caseSensitive = caseSensitive,
                    wholeWords = wholeWords,
                    regex = regex,
                    includeGlobs = include,
                    excludeGlobs = exclude,
                    contextBefore = context,
                    contextAfter = context,
                    fileMatches = emptyList(),
                )
            )
            updateIdleHeader()
            return
        }

        settings.pushQuery(query)
        history = settings.recentQueries.toMutableList()

        searchInFlight = true
        val title = SearchEditorBundle.message("progress.title", query)
        object : Task.Backgroundable(project, title, true) {
            @Volatile
            private var results: SearchResults? = null

            override fun run(indicator: ProgressIndicator) {
                indicator.text = title
                results = project.service<SearchService>()
                    .search(query, caseSensitive, wholeWords, regex, include, exclude, context, context, indicator)
            }

            override fun onFinished() {
                ApplicationManager.getApplication().invokeLater {
                    searchInFlight = false
                    results?.let { rebuildTree(it) }
                    if (pendingRerun) {
                        pendingRerun = false
                        runSearch()
                    }
                }
            }
        }.queue()
    }

    private fun rebuildTree(results: SearchResults) {
        updateHeader(results)
        treeRoot.removeAllChildren()
        val projectDir = project.guessProjectDir()
        for (fm in results.fileMatches) {
            val fileNode = DefaultMutableTreeNode(toFileRow(fm, projectDir))
            populateFileNode(fileNode, fm)
            treeRoot.add(fileNode)
        }
        treeModel.reload()
        expandAll()
        updateStickyHeader()
    }

    private fun updateStickyHeader() {
        if (tree.rowCount == 0) {
            stickyHeaderPanel.isVisible = false
            return
        }
        val viewRect = scrollPane.viewport.viewRect
        val topRow = tree.getClosestRowForLocation(0, viewRect.y)
        if (topRow < 0) {
            stickyHeaderPanel.isVisible = false
            return
        }
        val topPath = tree.getPathForRow(topRow) ?: run {
            stickyHeaderPanel.isVisible = false
            return
        }
        val fileNode = findFileAncestor(topPath) ?: run {
            stickyHeaderPanel.isVisible = false
            return
        }
        val fileRow = fileNode.userObject as? TreeRow.FileRow ?: run {
            stickyHeaderPanel.isVisible = false
            return
        }

        // Hide the sticky strip when the natural file row is itself visible at the
        // top of the viewport — no point duplicating the row.
        val fileRowBounds = tree.getPathBounds(TreePath(fileNode.path))
        if (fileRowBounds != null && fileRowBounds.y >= viewRect.y) {
            stickyHeaderPanel.isVisible = false
            return
        }

        renderStickyFileRow(fileRow)
        stickyHeaderPanel.isVisible = true
    }

    private fun renderStickyFileRow(row: TreeRow.FileRow) {
        stickyHeader.clear()
        stickyHeader.icon = row.file.fileType.icon
        stickyHeader.append(row.file.name, SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
        stickyHeader.append("  ${row.relativePath}", SimpleTextAttributes.GRAYED_ATTRIBUTES)
        val matches = if (row.matchCount == 1) "1 match" else "${row.matchCount} matches"
        stickyHeader.append("  ($matches)", SimpleTextAttributes.GRAYED_ATTRIBUTES)
    }

    private fun findFileAncestor(path: TreePath): DefaultMutableTreeNode? {
        var node = path.lastPathComponent as? DefaultMutableTreeNode ?: return null
        while (node.userObject !is TreeRow.FileRow) {
            node = node.parent as? DefaultMutableTreeNode ?: return null
        }
        return node
    }

    private fun populateFileNode(fileNode: DefaultMutableTreeNode, fm: FileMatches) {
        val rowsByLine = TreeMap<Int, TreeRow>()
        val matchLineNumbers: Set<Int> = fm.matches.mapTo(HashSet()) { it.lineNumber }

        // Match rows always win for their line; insert them first.
        for (match in fm.matches) {
            rowsByLine[match.lineNumber] = TreeRow.MatchRow(fm.file, match)
        }
        // Context rows fill the gaps, never overriding a match line.
        for (match in fm.matches) {
            for (ctx in match.precedingLines) {
                if (ctx.lineNumber in matchLineNumbers) continue
                rowsByLine.putIfAbsent(ctx.lineNumber, TreeRow.ContextRow(fm.file, ctx))
            }
            for (ctx in match.followingLines) {
                if (ctx.lineNumber in matchLineNumbers) continue
                rowsByLine.putIfAbsent(ctx.lineNumber, TreeRow.ContextRow(fm.file, ctx))
            }
        }

        // Walk in ascending line order; separator only on real gaps.
        var lastLine: Int? = null
        for ((lineNumber, row) in rowsByLine) {
            val prev = lastLine
            if (prev != null && lineNumber > prev + 1) {
                fileNode.add(DefaultMutableTreeNode(TreeRow.SeparatorRow))
            }
            fileNode.add(DefaultMutableTreeNode(row))
            lastLine = lineNumber
        }
    }

    private fun updateHeader(results: SearchResults) {
        headerLabel.text = when {
            results.patternError != null ->
                SearchEditorBundle.message("editor.header.regexError", results.patternError)
            results.totalFiles == 0 ->
                SearchEditorBundle.message("editor.header.noResults", results.query)
            else -> SearchEditorBundle.message(
                "editor.header.summary",
                results.totalMatches,
                results.totalFiles,
                results.query,
            )
        }
    }

    private fun updateIdleHeader() {
        if (queryField.text.isNullOrBlank()) {
            headerLabel.text = SearchEditorBundle.message("editor.header.idle")
        }
    }

    private fun toFileRow(fileMatches: FileMatches, projectDir: VirtualFile?): TreeRow.FileRow {
        val relative = projectDir
            ?.let { VfsUtilCore.getRelativePath(fileMatches.file, it) }
            ?: fileMatches.file.path
        return TreeRow.FileRow(fileMatches.file, fileMatches.matches.size, relative)
    }

    private fun expandAll() {
        val path = TreePath(treeRoot)
        var i = 0
        while (i < treeRoot.childCount) {
            tree.expandPath(path.pathByAddingChild(treeRoot.getChildAt(i)))
            i++
        }
    }

    private fun wireNavigation() {
        tree.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                val path = tree.getPathForLocation(e.x, e.y) ?: return
                val node = path.lastPathComponent as? DefaultMutableTreeNode ?: return
                when (val row = node.userObject) {
                    is TreeRow.MatchRow -> navigateToMatch(row.file, row.match)
                    is TreeRow.ContextRow -> navigateToLine(row.file, row.line.lineNumber)
                    is TreeRow.FileRow -> if (e.clickCount >= 2) openFile(row.file)
                    else -> Unit
                }
            }
        })
        tree.addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                if (e.keyCode != KeyEvent.VK_ENTER) return
                val path = tree.selectionPath ?: return
                val node = path.lastPathComponent as? DefaultMutableTreeNode ?: return
                when (val row = node.userObject) {
                    is TreeRow.MatchRow -> navigateToMatch(row.file, row.match)
                    is TreeRow.ContextRow -> navigateToLine(row.file, row.line.lineNumber)
                    is TreeRow.FileRow -> openFile(row.file)
                    else -> Unit
                }
            }
        })
    }

    private fun navigateToMatch(file: VirtualFile, match: LineMatch) {
        if (!file.isValid) return
        OpenFileDescriptor(project, file, match.lineNumber, match.matchStart.coerceAtLeast(0))
            .navigate(true)
    }

    private fun navigateToLine(file: VirtualFile, lineNumber: Int) {
        if (!file.isValid) return
        OpenFileDescriptor(project, file, lineNumber, 0).navigate(true)
    }

    private fun openFile(file: VirtualFile) {
        if (!file.isValid) return
        OpenFileDescriptor(project, file).navigate(true)
    }

    companion object {
        private const val IDLE_DELAY_MS: Int = 400
        private const val KEY_HIST_OLDER: String = "search.history.older"
        private const val KEY_HIST_NEWER: String = "search.history.newer"
        private const val KEY_SUBMIT: String = "search.submit"
    }
}
