package com.github.clandher.intellijsearcheditorplugin.model

import com.intellij.openapi.vfs.VirtualFile

data class MatchRange(val start: Int, val end: Int)

data class ContextLine(
    val lineNumber: Int,
    val text: String,
    val matches: List<MatchRange>,
)

data class LineMatch(
    val lineNumber: Int,
    val lineText: String,
    val matchStart: Int,
    val matchEnd: Int,
    val precedingLines: List<ContextLine> = emptyList(),
    val followingLines: List<ContextLine> = emptyList(),
)

data class FileMatches(
    val file: VirtualFile,
    val matches: List<LineMatch>,
)

data class SearchResults(
    val query: String,
    val caseSensitive: Boolean,
    val wholeWords: Boolean,
    val regex: Boolean,
    val includeGlobs: String,
    val excludeGlobs: String,
    val contextBefore: Int,
    val contextAfter: Int,
    val fileMatches: List<FileMatches>,
    val patternError: String? = null,
) {
    val totalMatches: Int get() = fileMatches.sumOf { it.matches.size }
    val totalFiles: Int get() = fileMatches.size
}
