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
 * Stateless inline button used for actions like the three-dots menu or the
 * trailing icons next to the include/exclude inputs.
 */
class InlineActionButton(
    text: String? = null,
    icon: Icon? = null,
    tooltip: String? = null,
) : JLabel(text, icon, SwingConstants.CENTER) {

    private val listeners = mutableListOf<(MouseEvent) -> Unit>()
    private var hovered: Boolean = false

    init {
        toolTipText = tooltip
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        isOpaque = false
        border = JBUI.Borders.empty(2, 6)
        horizontalTextPosition = CENTER
        addMouseListener(object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                if (!isEnabled) return
                listeners.forEach { it(e) }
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

    fun addClickListener(listener: (MouseEvent) -> Unit) {
        listeners.add(listener)
    }

    override fun getPreferredSize(): Dimension {
        val base = super.getPreferredSize()
        return Dimension(maxOf(base.width, 22), maxOf(base.height, 22))
    }

    override fun paintComponent(g: Graphics) {
        if (hovered) {
            val g2 = g.create() as Graphics2D
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                g2.color = HOVER_BG
                g2.fillRoundRect(0, 0, width, height, 6, 6)
            } finally {
                g2.dispose()
            }
        }
        super.paintComponent(g)
    }

    companion object {
        private val HOVER_BG: JBColor = JBColor(0xE8E8E8, 0x4E5052)
    }
}
