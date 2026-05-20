package com.github.clandher.intellijsearcheditorplugin.service

import com.github.clandher.intellijsearcheditorplugin.model.ContextLine
import com.github.clandher.intellijsearcheditorplugin.model.FileMatches
import com.github.clandher.intellijsearcheditorplugin.model.LineMatch
import com.github.clandher.intellijsearcheditorplugin.model.MatchRange
import com.github.clandher.intellijsearcheditorplugin.model.SearchResults
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.fileEditor.impl.LoadTextUtil
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vcs.changes.ChangeListManager
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import java.util.regex.PatternSyntaxException

@Service(Service.Level.PROJECT)
class SearchService(private val project: Project) {

    fun search(
        query: String,
        caseSensitive: Boolean,
        wholeWords: Boolean,
        regex: Boolean,
        includeGlobs: String,
        excludeGlobs: String,
        contextBefore: Int,
        contextAfter: Int,
        indicator: ProgressIndicator,
        restrictToFiles: Collection<VirtualFile>? = null,
        useIgnoreFiles: Boolean = false,
    ): SearchResults {
        val before = contextBefore.coerceAtLeast(0)
        val after = contextAfter.coerceAtLeast(0)
        if (query.isBlank()) {
            return SearchResults(
                query, caseSensitive, wholeWords, regex,
                includeGlobs, excludeGlobs, before, after, emptyList(),
            )
        }

        val pattern: Regex = try {
            buildPattern(query, caseSensitive, wholeWords, regex)
        } catch (e: PatternSyntaxException) {
            return SearchResults(
                query, caseSensitive, wholeWords, regex,
                includeGlobs, excludeGlobs, before, after, emptyList(),
                patternError = e.description ?: e.message ?: "Invalid regex",
            )
        }

        val includePatterns = parseGlobs(includeGlobs)
        val excludePatterns = parseGlobs(excludeGlobs)
        val projectDir = ReadAction.compute<VirtualFile?, RuntimeException> { project.guessProjectDir() }
        val ignoreFilter: ((VirtualFile) -> Boolean)? = if (useIgnoreFiles) buildIgnoreFilter() else null

        val baseFiles = if (restrictToFiles != null) {
            ReadAction.compute<List<VirtualFile>, RuntimeException> {
                restrictToFiles.filter { isScannable(it) }
            }
        } else {
            collectScannableFiles(indicator)
        }

        val filesToScan = baseFiles.filter { file ->
            if (ignoreFilter != null && ignoreFilter(file)) return@filter false
            matchesGlobs(file, projectDir, includePatterns, excludePatterns)
        }

        indicator.isIndeterminate = false
        val fileMatches = ArrayList<FileMatches>()
        filesToScan.forEachIndexed { idx, file ->
            indicator.checkCanceled()
            indicator.fraction = (idx + 1).toDouble() / filesToScan.size.coerceAtLeast(1)
            indicator.text2 = file.presentableUrl

            val matches = ReadAction.compute<List<LineMatch>, RuntimeException> {
                if (!file.isValid) emptyList() else scanFile(file, pattern, before, after)
            }
            if (matches.isNotEmpty()) {
                fileMatches.add(FileMatches(file, matches))
            }
        }

        fileMatches.sortBy { it.file.path }
        return SearchResults(
            query, caseSensitive, wholeWords, regex,
            includeGlobs, excludeGlobs, before, after, fileMatches,
        )
    }

    private fun buildPattern(query: String, caseSensitive: Boolean, wholeWords: Boolean, regex: Boolean): Regex {
        val core = if (regex) query else Regex.escape(query)
        val src = if (wholeWords) "\\b(?:$core)\\b" else core
        val opts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        return Regex(src, opts)
    }

    private fun parseGlobs(value: String): List<Regex> =
        value.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { compileGlob(it) }

    private fun compileGlob(pattern: String): Regex? {
        val normalized = if ('/' in pattern) pattern else "**/$pattern"
        val sb = StringBuilder("^")
        var i = 0
        while (i < normalized.length) {
            val c = normalized[i]
            when {
                c == '*' && i + 1 < normalized.length && normalized[i + 1] == '*' -> {
                    if (i + 2 < normalized.length && normalized[i + 2] == '/') {
                        sb.append("(?:.*/)?")
                        i += 3
                    } else {
                        sb.append(".*")
                        i += 2
                    }
                }
                c == '*' -> { sb.append("[^/]*"); i++ }
                c == '?' -> { sb.append("[^/]"); i++ }
                c in REGEX_META -> { sb.append('\\').append(c); i++ }
                else -> { sb.append(c); i++ }
            }
        }
        sb.append("$")
        return try {
            Regex(sb.toString(), RegexOption.IGNORE_CASE)
        } catch (_: PatternSyntaxException) {
            null
        }
    }

    /**
     * Returns a predicate that flags a file as "ignored" if it would be hidden by
     * either the IDE's File Types → Ignore Files and Folders list, or by VCS ignore
     * rules (`.gitignore`, `.hgignore`, etc.) as reported by [ChangeListManager].
     */
    private fun buildIgnoreFilter(): (VirtualFile) -> Boolean {
        val fileTypeManager = FileTypeManager.getInstance()
        val changeListManager = ChangeListManager.getInstance(project)
        return { file ->
            fileTypeManager.isFileIgnored(file) || changeListManager.isIgnoredFile(file)
        }
    }

    private fun matchesGlobs(
        file: VirtualFile,
        projectDir: VirtualFile?,
        include: List<Regex>,
        exclude: List<Regex>,
    ): Boolean {
        if (include.isEmpty() && exclude.isEmpty()) return true
        val relative = projectDir?.let { VfsUtilCore.getRelativePath(file, it) } ?: file.path
        if (include.isNotEmpty() && include.none { it.matches(relative) }) return false
        if (exclude.any { it.matches(relative) }) return false
        return true
    }

    private fun collectScannableFiles(indicator: ProgressIndicator): List<VirtualFile> {
        val files = ArrayList<VirtualFile>()
        ReadAction.run<RuntimeException> {
            ProjectFileIndex.getInstance(project).iterateContent { file ->
                indicator.checkCanceled()
                if (isScannable(file)) files.add(file)
                true
            }
        }
        return files
    }

    private fun isScannable(file: VirtualFile): Boolean {
        if (file.isDirectory) return false
        if (!file.isValid) return false
        if (file.length <= 0 || file.length > MAX_FILE_SIZE) return false
        if (file.fileType.isBinary) return false
        return true
    }

    private fun scanFile(
        file: VirtualFile,
        pattern: Regex,
        contextBefore: Int,
        contextAfter: Int,
    ): List<LineMatch> {
        val text: CharSequence = try {
            LoadTextUtil.loadText(file)
        } catch (_: Exception) {
            return emptyList()
        }

        val lines = splitLines(text)
        val matches = ArrayList<LineMatch>()
        for ((index, line) in lines.withIndex()) {
            val match = pattern.find(line) ?: continue
            matches.add(
                LineMatch(
                    lineNumber = index,
                    lineText = line,
                    matchStart = match.range.first,
                    matchEnd = match.range.last + 1,
                    precedingLines = collectContext(lines, index, -contextBefore, -1, pattern),
                    followingLines = collectContext(lines, index, 1, contextAfter, pattern),
                ),
            )
        }
        return matches
    }

    private fun collectContext(
        lines: List<String>,
        anchor: Int,
        relStart: Int,
        relEnd: Int,
        pattern: Regex,
    ): List<ContextLine> {
        if (relStart > relEnd) return emptyList()
        val result = ArrayList<ContextLine>()
        for (rel in relStart..relEnd) {
            val idx = anchor + rel
            if (idx < 0 || idx >= lines.size) continue
            val text = lines[idx]
            val matches = pattern.findAll(text)
                .map { MatchRange(it.range.first, it.range.last + 1) }
                .toList()
            result.add(ContextLine(lineNumber = idx, text = text, matches = matches))
        }
        return result
    }

    private fun splitLines(text: CharSequence): List<String> {
        val out = ArrayList<String>()
        val length = text.length
        var start = 0
        var i = 0
        while (i < length) {
            if (text[i] == '\n') {
                out.add(text.subSequence(start, i).toString())
                start = i + 1
            }
            i++
        }
        if (start <= length) {
            out.add(text.subSequence(start, length).toString())
        }
        return out
    }

    companion object {
        private const val MAX_FILE_SIZE = 2L * 1024 * 1024 // 2 MB cap per file
        private const val REGEX_META = ".+()[]{}^$|\\"
    }
}
