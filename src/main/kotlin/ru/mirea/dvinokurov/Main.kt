package ru.mirea.dvinokurov

import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JSpinner
import javax.swing.SpinnerNumberModel
import javax.swing.SwingUtilities
import javax.swing.Timer
import javax.swing.UIManager

private const val CELL_SIZE = 64
private const val MIN_N = 1
private const val MAX_N = 16
private const val AUTO_PLAY_DELAY_MS = 900

fun main() {
    SwingUtilities.invokeLater {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
        QueensFrame().isVisible = true
    }
}

private class QueensFrame : JFrame("Задача о N ферзях") {
    private val solver = QueensPuzzleSolver()
    private val boardPanel = ChessBoardPanel()
    private val sizeSpinner = JSpinner(SpinnerNumberModel(8, MIN_N, MAX_N, 1))
    private val calculateButton = JButton("Рассчитать")
    private val previousButton = JButton("◀")
    private val nextButton = JButton("▶")
    private val autoPlayButton = JButton("Показать все по очереди")
    private val variantsComboBox = JComboBox<String>()
    private val statusLabel = JLabel("Введите размер N и нажмите \"Рассчитать\"")
    private val rangeHintLabel = JLabel("Допустимый диапазон: $MIN_N..$MAX_N")

    private var currentSolutions: List<IntArray> = emptyList()
    private var currentIndex = -1
    private val autoPlayTimer = Timer(AUTO_PLAY_DELAY_MS) {
        if (currentSolutions.isEmpty()) {
            stopAutoPlay()
            return@Timer
        }
        val nextIndex = if (currentIndex >= currentSolutions.lastIndex) 0 else currentIndex + 1
        showSolutionAt(nextIndex)
    }

    init {
        defaultCloseOperation = EXIT_ON_CLOSE
        layout = BorderLayout(12, 12)
        add(boardPanel, BorderLayout.CENTER)
        add(createControlsPanel(), BorderLayout.EAST)

        calculateButton.addActionListener { recalculate() }
        previousButton.addActionListener { showSolutionAt(currentIndex - 1) }
        nextButton.addActionListener { showSolutionAt(currentIndex + 1) }
        autoPlayButton.addActionListener {
            if (autoPlayTimer.isRunning) stopAutoPlay() else startAutoPlay()
        }
        variantsComboBox.addActionListener {
            val selected = variantsComboBox.selectedIndex
            if (selected >= 0 && selected != currentIndex) {
                showSolutionAt(selected)
            }
        }

        boardPanel.updateBoardSize(8)
        updateControlsState()

        pack()
        setLocationRelativeTo(null)
    }

    private fun createControlsPanel(): JPanel {
        val panel = JPanel(GridBagLayout())
        panel.border = BorderFactory.createEmptyBorder(12, 4, 12, 12)
        val gbc = GridBagConstraints().apply {
            fill = GridBagConstraints.HORIZONTAL
            insets = Insets(6, 6, 6, 6)
            weightx = 1.0
            gridx = 0
        }

        gbc.gridy = 0
        panel.add(JLabel("Размер доски (N):"), gbc)

        gbc.gridy = 1
        panel.add(sizeSpinner, gbc)

        gbc.gridy = 2
        panel.add(calculateButton, gbc)

        gbc.gridy = 3
        panel.add(rangeHintLabel, gbc)

        gbc.gridy = 4
        panel.add(JLabel("Выбор варианта:"), gbc)

        gbc.gridy = 5
        variantsComboBox.preferredSize = Dimension(180, 28)
        panel.add(variantsComboBox, gbc)

        gbc.gridy = 6
        panel.add(previousButton, gbc)

        gbc.gridy = 7
        panel.add(nextButton, gbc)

        gbc.gridy = 8
        panel.add(autoPlayButton, gbc)

        gbc.gridy = 9
        gbc.weighty = 1.0
        panel.add(JPanel(), gbc)

        gbc.gridy = 10
        gbc.weighty = 0.0
        statusLabel.preferredSize = Dimension(180, 52)
        panel.add(statusLabel, gbc)

        return panel
    }

    private fun recalculate() {
        stopAutoPlay()
        val n = (sizeSpinner.value as? Int)
        if (n == null || n !in MIN_N..MAX_N) {
            JOptionPane.showMessageDialog(this, "Размер N должен быть в диапазоне $MIN_N..$MAX_N.")
            return
        }

        currentSolutions = solver.solveNQueensAsRows(n)
        boardPanel.updateBoardSize(n)
        variantsComboBox.removeAllItems()

        if (currentSolutions.isEmpty()) {
            currentIndex = -1
            boardPanel.showEmptyBoardMessage("Для N=$n допустимых расстановок нет")
            statusLabel.text = "Решений нет"
            updateControlsState()
            return
        }

        currentSolutions.indices.forEach { idx ->
            variantsComboBox.addItem("Вариант ${idx + 1}")
        }

        statusLabel.text = "Найдено решений: ${currentSolutions.size}"
        showSolutionAt(0)
    }

    private fun startAutoPlay() {
        if (currentSolutions.isEmpty()) return
        autoPlayTimer.start()
        autoPlayButton.text = "Остановить показ"
        updateControlsState()
    }

    private fun stopAutoPlay() {
        autoPlayTimer.stop()
        autoPlayButton.text = "Показать все по очереди"
        updateControlsState()
    }

    private fun showSolutionAt(index: Int) {
        if (currentSolutions.isEmpty() || index !in currentSolutions.indices) {
            return
        }
        currentIndex = index
        boardPanel.showSolution(currentSolutions[index], index + 1)
        variantsComboBox.selectedIndex = index
        updateControlsState()
    }

    private fun updateControlsState() {
        val hasSolutions = currentSolutions.isNotEmpty()
        val isAutoPlaying = autoPlayTimer.isRunning
        variantsComboBox.isEnabled = hasSolutions
        previousButton.isEnabled = hasSolutions && currentIndex > 0 && !isAutoPlaying
        nextButton.isEnabled = hasSolutions && currentIndex in 0 until currentSolutions.lastIndex && !isAutoPlaying
        autoPlayButton.isEnabled = hasSolutions
    }
}

private class ChessBoardPanel : JPanel() {
    private var n: Int = 8
    private var solutionRowsByColumn: IntArray? = null
    private var title: String = "Доска"
    private var overlayMessage: String? = null

    init {
        border = BorderFactory.createEmptyBorder(12, 12, 12, 12)
    }

    fun updateBoardSize(newSize: Int) {
        n = newSize
        solutionRowsByColumn = null
        title = "Доска ${n}x$n"
        overlayMessage = null
        revalidate()
        repaint()
    }

    fun showSolution(rowsByColumn: IntArray, variantNumber: Int) {
        solutionRowsByColumn = rowsByColumn
        title = "Вариант $variantNumber"
        overlayMessage = null
        repaint()
    }

    fun showEmptyBoardMessage(message: String) {
        solutionRowsByColumn = null
        title = "Нет решений"
        overlayMessage = message
        repaint()
    }

    override fun getPreferredSize(): Dimension {
        return Dimension(CELL_SIZE * n + 54, CELL_SIZE * n + 86)
    }

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        val g2 = g as Graphics2D
        g2.font = g2.font.deriveFont(Font.BOLD, 18f)
        g2.color = Color(35, 35, 35)
        g2.drawString(title, 12, 24)

        val offsetX = 30
        val offsetY = 46

        for (row in 0 until n) {
            for (col in 0 until n) {
                g2.color = if ((row + col) % 2 == 0) Color(240, 217, 181) else Color(181, 136, 99)
                g2.fillRect(offsetX + col * CELL_SIZE, offsetY + row * CELL_SIZE, CELL_SIZE, CELL_SIZE)
            }
        }

        g2.color = Color(20, 20, 20)
        g2.drawRect(offsetX, offsetY, CELL_SIZE * n, CELL_SIZE * n)

        drawBoardCoordinates(g2, offsetX, offsetY)

        val queens = solutionRowsByColumn
        if (queens != null) {
            g2.font = g2.font.deriveFont(Font.PLAIN, 42f)
            for (col in queens.indices) {
                val row = queens[col]
                val x = offsetX + col * CELL_SIZE + CELL_SIZE / 4
                val y = offsetY + row * CELL_SIZE + (CELL_SIZE * 0.75).toInt()
                g2.color = if ((row + col) % 2 == 0) Color(33, 33, 33) else Color(245, 245, 245)
                g2.drawString("\u265B", x, y)
            }
        }

        overlayMessage?.let {
            g2.font = g2.font.deriveFont(Font.BOLD, 16f)
            g2.color = Color(170, 25, 25)
            g2.drawString(it, 12, offsetY + CELL_SIZE * n + 24)
        }
    }

    private fun drawBoardCoordinates(g2: Graphics2D, offsetX: Int, offsetY: Int) {
        g2.font = g2.font.deriveFont(Font.PLAIN, 13f)
        g2.color = Color(60, 60, 60)
        for (i in 0 until n) {
            val colLabel = (i + 1).toString()
            val colX = offsetX + i * CELL_SIZE + CELL_SIZE / 2 - 4
            g2.drawString(colLabel, colX, offsetY - 8)

            val rowLabel = (i + 1).toString()
            val rowY = offsetY + i * CELL_SIZE + CELL_SIZE / 2 + 4
            g2.drawString(rowLabel, 10, rowY)
        }
    }
}
