package com.github.clandher.intellijsearcheditorplugin.service

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service

@Service(Service.Level.APP)
@State(
    name = "SearchInNewEditorSettings",
    storages = [Storage("search-in-new-editor.xml")],
)
class SearchEditorSettings : PersistentStateComponent<SearchEditorSettings.State> {

    class State {
        var contextLines: Int = 0
        var contextEnabled: Boolean = true
        var caseSensitive: Boolean = false
        var wholeWords: Boolean = false
        var regex: Boolean = false
        var includeGlobs: String = ""
        var excludeGlobs: String = ""
        var filtersVisible: Boolean = false
        var onlyOpenEditors: Boolean = false
        var useIgnoreFiles: Boolean = false
        var recentQueries: MutableList<String> = mutableListOf()
    }

    private var state: State = State()

    override fun getState(): State = state
    override fun loadState(loaded: State) {
        state = loaded
        if (state.contextLines < 0) state.contextLines = 0
        while (state.recentQueries.size > MAX_HISTORY) {
            state.recentQueries.removeAt(state.recentQueries.lastIndex)
        }
    }

    var contextLines: Int
        get() = state.contextLines
        set(value) {
            state.contextLines = value.coerceAtLeast(0)
        }

    var caseSensitive: Boolean
        get() = state.caseSensitive
        set(value) {
            state.caseSensitive = value
        }

    var wholeWords: Boolean
        get() = state.wholeWords
        set(value) {
            state.wholeWords = value
        }

    var regex: Boolean
        get() = state.regex
        set(value) {
            state.regex = value
        }

    var includeGlobs: String
        get() = state.includeGlobs
        set(value) {
            state.includeGlobs = value
        }

    var excludeGlobs: String
        get() = state.excludeGlobs
        set(value) {
            state.excludeGlobs = value
        }

    var contextEnabled: Boolean
        get() = state.contextEnabled
        set(value) {
            state.contextEnabled = value
        }

    var filtersVisible: Boolean
        get() = state.filtersVisible
        set(value) {
            state.filtersVisible = value
        }

    var onlyOpenEditors: Boolean
        get() = state.onlyOpenEditors
        set(value) {
            state.onlyOpenEditors = value
        }

    var useIgnoreFiles: Boolean
        get() = state.useIgnoreFiles
        set(value) {
            state.useIgnoreFiles = value
        }

    val recentQueries: List<String> get() = state.recentQueries.toList()

    /**
     * Adds `query` to the front of the history, applying prefix-dedup so that
     * a stream of keystrokes ("fo", "foo", "foob", "foobar") collapses into a
     * single entry. Also handles backspace by treating a shorter prefix of the
     * current head as a no-op.
     */
    fun pushQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val list = state.recentQueries
        if (list.isNotEmpty()) {
            val head = list.first()
            if (head == trimmed) return
            if (head.startsWith(trimmed)) return
            if (trimmed.startsWith(head)) {
                list[0] = trimmed
                return
            }
        }
        list.remove(trimmed)
        list.add(0, trimmed)
        while (list.size > MAX_HISTORY) list.removeAt(list.lastIndex)
    }

    companion object {
        const val MAX_HISTORY: Int = 20
        fun getInstance(): SearchEditorSettings = service()
    }
}
