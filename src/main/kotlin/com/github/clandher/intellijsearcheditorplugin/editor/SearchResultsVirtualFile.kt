package com.github.clandher.intellijsearcheditorplugin.editor

import com.github.clandher.intellijsearcheditorplugin.model.SearchResults
import com.intellij.testFramework.LightVirtualFile

class SearchResultsVirtualFile(
    displayName: String,
    val results: SearchResults,
) : LightVirtualFile(displayName, SearchResultsFileType.INSTANCE, "") {

    init {
        isWritable = false
    }
}
