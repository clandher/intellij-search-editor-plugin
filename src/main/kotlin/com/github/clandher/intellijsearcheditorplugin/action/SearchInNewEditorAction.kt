package com.github.clandher.intellijsearcheditorplugin.action

import com.github.clandher.intellijsearcheditorplugin.bundle.SearchEditorBundle
import com.github.clandher.intellijsearcheditorplugin.editor.SearchResultsVirtualFile
import com.github.clandher.intellijsearcheditorplugin.model.SearchResults
import com.github.clandher.intellijsearcheditorplugin.service.SearchEditorSettings
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.DumbAware

class SearchInNewEditorAction : AnAction(), DumbAware {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = e.project != null
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val selected = e.getData(CommonDataKeys.EDITOR)
            ?.selectionModel
            ?.selectedText
            ?.takeIf { it.isNotBlank() }
            ?.trim()

        val settings = SearchEditorSettings.getInstance()
        val initialQuery = selected.orEmpty()

        val initial = SearchResults(
            query = initialQuery,
            caseSensitive = settings.caseSensitive,
            wholeWords = settings.wholeWords,
            regex = settings.regex,
            includeGlobs = settings.includeGlobs,
            excludeGlobs = settings.excludeGlobs,
            contextBefore = settings.contextLines,
            contextAfter = settings.contextLines,
            fileMatches = emptyList(),
        )

        val tabName = if (initialQuery.isBlank()) {
            SearchEditorBundle.message("editor.tab.empty")
        } else {
            SearchEditorBundle.message("editor.tab.name", initialQuery)
        }

        val file = SearchResultsVirtualFile(tabName, initial)
        FileEditorManager.getInstance(project).openFile(file, true)
    }
}
