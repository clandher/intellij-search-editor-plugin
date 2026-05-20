package com.github.clandher.intellijsearcheditorplugin.ui

import com.intellij.ui.JBColor
import com.intellij.util.ui.JBUI
import java.awt.Cursor
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.Icon
import javax.swing.JLabel
import javax.swing.SwingConstants

/**
 * Small toggle "chip" used inside the search bar to replicate the inline
 * Match-case / Whole-words / Regex / Show-context buttons from VS Code's
 * search panel. Paints a rounded background when [selected] is true.
 */
class InlineToggleButton(
    text: String? = null,
    icon: Icon? = null,
    tooltip: String? = null,
    selected: Boolean = false,
) : JLabel(text, icon, SwingConstants.CENTER) {

    private val listeners = mutableListOf<(Boolean) -> Unit>()
    private var hovered: Boolean = false

    var isSelected: Boolean = selected
        set(value) {
            if (field == value) return
            field = value
            repaint()
        }

    init {
        toolTipText = tooltip
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        isOpaque = false
        border = JBUI.Borders.empty(2, 6)
        horizontalTextPosition = CENTER
        addMouseListener(object : MouseAdapter() {
            // mousePressed (not mouseClicked) so a click registers even if the
            // cursor moves a pixel between press and release — Swing's
            // mouseClicked refuses to fire in that case.
            override fun mousePressed(e: MouseEvent) {
                if (!isEnabled) return
                isSelected = !isSelected
                listeners.forEach { it(isSelected) }
            }

            override fun mouseEntered(e: MouseEvent) {
                hovered = true
                repaint()
            }

            override fun mouseExited(e: MouseEvent) {
                hovered = false
                repaint()
            }
        })
    }

    fun addToggleListener(listener: (Boolean) -> Unit) {
        listeners.add(listener)
    }

    override fun getPreferredSize(): Dimension {
        val base = super.getPreferredSize()
        return Dimension(maxOf(base.width, 22), maxOf(base.height, 22))
    }

    override fun paintComponent(g: Graphics) {
        val g2 = g.create() as Graphics2D
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            val bg = when {
                isSelected -> SELECTED_BG
                hovered -> HOVER_BG
                else -> null
            }
            if (bg != null) {
                g2.color = bg
                g2.fillRoundRect(0, 0, width, height, 6, 6)
            }
        } finally {
            g2.dispose()
        }
        super.paintComponent(g)
    }

    companion object {
        // Higher contrast so it's obvious when a toggle is on (especially in dark themes).
        private val SELECTED_BG: JBColor = JBColor(0xA8C7F4, 0x365880)
        private val HOVER_BG: JBColor = JBColor(0xE0E0E0, 0x4E5052)
    }
}
