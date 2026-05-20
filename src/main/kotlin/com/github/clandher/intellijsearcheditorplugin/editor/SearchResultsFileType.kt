package com.github.clandher.intellijsearcheditorplugin.editor

import com.intellij.icons.AllIcons
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.vfs.VirtualFile
import javax.swing.Icon

class SearchResultsFileType private constructor() : FileType {

    override fun getName(): String = "SearchResults"
    override fun getDescription(): String = "Search-in-project results"
    override fun getDefaultExtension(): String = "search-results"
    override fun getIcon(): Icon = AllIcons.Actions.Find
    override fun isBinary(): Boolean = false
    override fun isReadOnly(): Boolean = true
    override fun getCharset(file: VirtualFile, content: ByteArray): String = Charsets.UTF_8.name()

    companion object {
        @JvmField
        val INSTANCE: SearchResultsFileType = SearchResultsFileType()
    }
}
