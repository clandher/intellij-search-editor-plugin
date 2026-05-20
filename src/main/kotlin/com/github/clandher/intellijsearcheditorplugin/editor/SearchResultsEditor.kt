package com.github.clandher.intellijsearcheditorplugin.editor

import com.github.clandher.intellijsearcheditorplugin.ui.SearchResultsPanel
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorLocation
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import java.beans.PropertyChangeListener
import javax.swing.JComponent

class SearchResultsEditor(
    project: Project,
    private val file: SearchResultsVirtualFile,
) : UserDataHolderBase(), FileEditor {

    private val panel = SearchResultsPanel(project, file.results, this)

    override fun getComponent(): JComponent = panel
    override fun getPreferredFocusedComponent(): JComponent = panel.preferredFocusComponent
    override fun getName(): String = "Search Results"
    override fun getFile(): VirtualFile = file

    override fun setState(state: FileEditorState) = Unit
    override fun isModified(): Boolean = false
    override fun isValid(): Boolean = true

    override fun addPropertyChangeListener(listener: PropertyChangeListener) = Unit
    override fun removePropertyChangeListener(listener: PropertyChangeListener) = Unit

    override fun getCurrentLocation(): FileEditorLocation? = null

    override fun dispose() = Unit
}
