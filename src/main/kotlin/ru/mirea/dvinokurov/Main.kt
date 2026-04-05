package ru.mirea.dvinokurov

import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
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

private enum class CellColor {
    BLUE,
    RED
}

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
    private val calculateBasicButton = JButton("Рассчитать без настроек")
    private val clearBoardButton = JButton("Очистить")
    private val calculateWeightButton = JButton("Рассчитать вес")
    private val previousButton = JButton("◀")
    private val nextButton = JButton("▶")
    private val autoPlayButton = JButton("Показать все по очереди")
    private val setColorButton = JButton("Установить цвет")
    private val chooseColorComboBox = JComboBox<String>(arrayOf("Красный", "Синий"))
    private val variantsComboBox = JComboBox<String>()
    private val sortByWeightAscButton = JButton("По возрастанию веса")
    private val sortByWeightDescButton = JButton("По убыванию веса")
    private val bottomMessageLabel = JLabel("")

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
        add(createBottomPanel(), BorderLayout.SOUTH)

        calculateButton.addActionListener { recalculate() }
        calculateBasicButton.addActionListener { recalculateBasic() }
        clearBoardButton.addActionListener { clearBoardToPlain() }
        calculateWeightButton.addActionListener {
            boardPanel.randomizeWeights()
            updateControlsState()
        }
        previousButton.addActionListener { showSolutionAt(currentIndex - 1) }
        nextButton.addActionListener { showSolutionAt(currentIndex + 1) }
        autoPlayButton.addActionListener {
            if (autoPlayTimer.isRunning) stopAutoPlay() else startAutoPlay()
        }
        setColorButton.addActionListener {
            boardPanel.randomizeColors()
            updateControlsState()
        }
        variantsComboBox.addActionListener {
            val selected = variantsComboBox.selectedIndex
            if (selected >= 0 && selected != currentIndex) {
                showSolutionAt(selected)
            }
        }
        sortByWeightAscButton.addActionListener { sortCurrentSolutions(ascending = true) }
        sortByWeightDescButton.addActionListener { sortCurrentSolutions(ascending = false) }

        boardPanel.updateBoardSize(8)
        updateControlsState()

        pack()
        setLocationRelativeTo(null)
    }

    private fun createBottomPanel(): JPanel {
        val panel = JPanel(FlowLayout(FlowLayout.RIGHT))
        panel.border = BorderFactory.createEmptyBorder(0, 0, 8, 16)
        bottomMessageLabel.preferredSize = Dimension(420, 20)
        panel.add(bottomMessageLabel)
        return panel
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
        panel.add(calculateBasicButton, gbc)

        gbc.gridy = 4
        panel.add(clearBoardButton, gbc)

        gbc.gridy = 5
        panel.add(calculateWeightButton, gbc)

        gbc.gridy = 6
        panel.add(setColorButton, gbc)

        gbc.gridy = 7
        panel.add(JLabel("Цвет для размещения ферзей:"), gbc)

        gbc.gridy = 8
        panel.add(chooseColorComboBox, gbc)

        gbc.gridy = 9
        panel.add(JLabel("Выбор варианта:"), gbc)

        gbc.gridy = 10
        variantsComboBox.preferredSize = Dimension(180, 28)
        panel.add(variantsComboBox, gbc)

        gbc.gridy = 11
        panel.add(JLabel("Сортировка по сумме весов:"), gbc)

        val sortPanel = JPanel(FlowLayout(FlowLayout.CENTER, 6, 0))
        sortByWeightAscButton.toolTipText =
            "Доступно при заданных весах клеток. Сортировка по сумме весов всех ферзей в каждом варианте."
        sortByWeightDescButton.toolTipText = sortByWeightAscButton.toolTipText
        sortPanel.add(sortByWeightAscButton)
        sortPanel.add(sortByWeightDescButton)

        gbc.gridy = 12
        panel.add(sortPanel, gbc)

        val variantNavPanel = JPanel(FlowLayout(FlowLayout.CENTER, 8, 0))
        previousButton.preferredSize = Dimension(72, 32)
        nextButton.preferredSize = Dimension(72, 32)
        variantNavPanel.add(previousButton)
        variantNavPanel.add(nextButton)

        gbc.gridy = 13
        panel.add(variantNavPanel, gbc)

        gbc.gridy = 14
        panel.add(autoPlayButton, gbc)

        gbc.gridy = 15
        gbc.weighty = 1.0
        panel.add(JPanel(), gbc)

        return panel
    }

    private fun queenPlacementColorFromCombo(): CellColor = when (chooseColorComboBox.selectedItem) {
        "Синий" -> CellColor.BLUE
        else -> CellColor.RED
    }

    private fun recalculate() {
        stopAutoPlay()
        bottomMessageLabel.text = ""
        val n = (sizeSpinner.value as? Int)
        if (n == null || n !in MIN_N..MAX_N) {
            JOptionPane.showMessageDialog(this, "Размер N должен быть в диапазоне $MIN_N..$MAX_N.")
            return
        }

        boardPanel.updateBoardSize(n)

        if (!boardPanel.areCellColorsInitialized()) {
            bottomMessageLabel.text = "Сначала нажмите \"Установить цвет\"."
            currentSolutions = emptyList()
            currentIndex = -1
            boardPanel.showEmptyBoardMessage("Нет данных о цвете клеток")
            variantsComboBox.removeAllItems()
            updateControlsState()
            return
        }

        val placementColor = queenPlacementColorFromCombo()
        currentSolutions = solver.solveNQueensAsRows(n) { row, col ->
            boardPanel.isCellOfColor(row, col, placementColor)
        }
        variantsComboBox.removeAllItems()

        if (currentSolutions.isEmpty()) {
            currentIndex = -1
            boardPanel.showEmptyBoardMessage("Для выбранного цвета решений не существует")
            bottomMessageLabel.text = ""
            updateControlsState()
            return
        }

        currentSolutions.indices.forEach { idx ->
            variantsComboBox.addItem("Вариант ${idx + 1}")
        }

        boardPanel.setSolutionsSummary("Найдено решений: ${currentSolutions.size}")
        showSolutionAt(0)
    }

    private fun recalculateBasic() {
        stopAutoPlay()
        bottomMessageLabel.text = ""
        val n = (sizeSpinner.value as? Int)
        if (n == null || n !in MIN_N..MAX_N) {
            JOptionPane.showMessageDialog(this, "Размер N должен быть в диапазоне $MIN_N..$MAX_N.")
            return
        }

        boardPanel.updateBoardSize(n)
        currentSolutions = solver.solveNQueensAsRows(n)
        variantsComboBox.removeAllItems()

        if (currentSolutions.isEmpty()) {
            currentIndex = -1
            boardPanel.showEmptyBoardMessage("Для N=$n классических расстановок нет")
            updateControlsState()
            return
        }

        currentSolutions.indices.forEach { idx ->
            variantsComboBox.addItem("Вариант ${idx + 1}")
        }

        boardPanel.setSolutionsSummary("Найдено решений: ${currentSolutions.size}")
        showSolutionAt(0)
    }

    private fun clearBoardToPlain() {
        stopAutoPlay()
        bottomMessageLabel.text = ""
        currentSolutions = emptyList()
        currentIndex = -1
        variantsComboBox.removeAllItems()
        val n = sizeSpinner.value as? Int
        if (n == null || n !in MIN_N..MAX_N) {
            JOptionPane.showMessageDialog(this, "Размер N должен быть в диапазоне $MIN_N..$MAX_N.")
            return
        }
        boardPanel.showPlainBoard(n)
        updateControlsState()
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

    private fun sortCurrentSolutions(ascending: Boolean) {
        if (currentSolutions.size <= 1) return
        if (!boardPanel.hasWeights()) return
        stopAutoPlay()
        val bySum = compareBy<IntArray> { boardPanel.sumWeightsForSolution(it) }
        currentSolutions =
            if (ascending) currentSolutions.sortedWith(bySum) else currentSolutions.sortedWith(bySum.reversed())
        variantsComboBox.removeAllItems()
        currentSolutions.indices.forEach { idx ->
            variantsComboBox.addItem("Вариант ${idx + 1}")
        }
        showSolutionAt(0)
    }

    private fun showSolutionAt(index: Int) {
        if (currentSolutions.isEmpty() || index !in currentSolutions.indices) {
            return
        }
        currentIndex = index
        boardPanel.showSolution(currentSolutions[index], index + 1)
        variantsComboBox.selectedIndex = index
        bottomMessageLabel.text = ""
        updateControlsState()
    }

    private fun updateControlsState() {
        val hasSolutions = currentSolutions.isNotEmpty()
        val isAutoPlaying = autoPlayTimer.isRunning
        val canSortByWeight =
            hasSolutions &&
                currentSolutions.size > 1 &&
                boardPanel.hasWeights()
        variantsComboBox.isEnabled = hasSolutions
        previousButton.isEnabled = hasSolutions && currentIndex > 0 && !isAutoPlaying
        nextButton.isEnabled = hasSolutions && currentIndex in 0 until currentSolutions.lastIndex && !isAutoPlaying
        autoPlayButton.isEnabled = hasSolutions
        sortByWeightAscButton.isEnabled = canSortByWeight && !isAutoPlaying
        sortByWeightDescButton.isEnabled = canSortByWeight && !isAutoPlaying
    }
}

private class ChessBoardPanel : JPanel() {
    private var n: Int = 8
    private var solutionRowsByColumn: IntArray? = null
    private var title: String = "Доска"
    private var overlayMessage: String? = null
    private var solutionsSummaryUnderBoard: String? = null

    private var cellWeights: IntArray? = null
    private var cellColors: Array<CellColor?>? = null

    private val boardOffsetX = 30
    private val boardOffsetY = 46
    private val hintFirstBaselineY = 40
    /** Базовый зазор под строкой подсказки и дополнительный отступ до верха доски. */
    private val hintGapBelowPx = 15
    private val hintExtraPaddingBelowPx = 14
    private val solutionsSummaryBelowBoardPx = 34
    /** Один размер для «Найдено решений…» и сообщений под доской (в т.ч. об отсутствии решений). */
    private val boardBottomStatusFontPt = 19f

    private fun showEditHint(): Boolean = cellWeights != null || cellColors != null

    private fun boardTopY(): Int =
        if (!showEditHint()) boardOffsetY
        else boardOffsetY + hintGapBelowPx + hintExtraPaddingBelowPx

    init {
        border = BorderFactory.createEmptyBorder(12, 12, 12, 12)

        addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                val clickX = e.x
                val clickY = e.y

                val topY = boardTopY()
                val withinBoard = clickX >= boardOffsetX &&
                    clickX < boardOffsetX + CELL_SIZE * n &&
                    clickY >= topY &&
                    clickY < topY + CELL_SIZE * n
                if (!withinBoard) return

                val col = (clickX - boardOffsetX) / CELL_SIZE
                val row = (clickY - topY) / CELL_SIZE
                if (row !in 0 until n || col !in 0 until n) return

                when {
                    SwingUtilities.isLeftMouseButton(e) -> editCellColor(row, col)
                    SwingUtilities.isRightMouseButton(e) -> editCellWeight(row, col)
                    else -> Unit
                }
            }
        })
    }

    fun updateBoardSize(newSize: Int) {
        val sizeChanged = newSize != n
        n = newSize

        solutionRowsByColumn = null
        title = "Доска ${n}x$n"
        overlayMessage = null

        if (sizeChanged) {
            cellWeights = null
            cellColors = null
            solutionsSummaryUnderBoard = null
        }

        revalidate()
        repaint()
    }

    fun setSolutionsSummary(text: String?) {
        solutionsSummaryUnderBoard = text
        revalidate()
        repaint()
    }

    /** Обычная шахматная доска N×N: без весов, цветов клеток и ферзей. */
    fun showPlainBoard(newN: Int) {
        n = newN
        cellWeights = null
        cellColors = null
        solutionRowsByColumn = null
        title = "Доска ${n}x$n"
        overlayMessage = null
        solutionsSummaryUnderBoard = null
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
        solutionsSummaryUnderBoard = null
        repaint()
    }

    fun areCellColorsInitialized(): Boolean = cellColors != null

    fun hasWeights(): Boolean = cellWeights != null

    /** Сумма весов клеток, на которых стоят ферзи в данном решении. */
    fun sumWeightsForSolution(rowsByColumn: IntArray): Int {
        val w = cellWeights ?: return 0
        var sum = 0
        for (col in rowsByColumn.indices) {
            val row = rowsByColumn[col]
            sum += w[row * n + col]
        }
        return sum
    }

    fun isCellOfColor(row: Int, col: Int, desiredColor: CellColor): Boolean {
        val colors = cellColors ?: return false
        val idx = row * n + col
        return colors[idx] == desiredColor
    }

    fun randomizeWeights() {
        cellWeights = IntArray(n * n) { kotlin.random.Random.nextInt(1, 11) }
        overlayMessage = null
        revalidate()
        repaint()
    }

    fun randomizeColors() {
        cellColors = Array<CellColor?>(n * n) {
            if (kotlin.random.Random.nextBoolean()) CellColor.BLUE else CellColor.RED
        }
        overlayMessage = null
        revalidate()
        repaint()
    }

    private fun editCellWeight(row: Int, col: Int) {
        val weights = cellWeights ?: run {
            JOptionPane.showMessageDialog(this, "Сначала нажмите \"Рассчитать вес\".")
            return
        }
        val idx = row * n + col

        val current = weights[idx]
        val input = JOptionPane.showInputDialog(this, "Введите вес (1..10):", current.toString()) ?: return
        val newVal = input.trim().toIntOrNull() ?: return
        if (newVal !in 1..10) return

        weights[idx] = newVal
        repaint()
    }

    private fun editCellColor(row: Int, col: Int) {
        val colors = cellColors ?: run {
            JOptionPane.showMessageDialog(this, "Сначала нажмите \"Установить цвет\".")
            return
        }
        val idx = row * n + col

        val current = colors[idx]
        val option = JOptionPane.showOptionDialog(
            this,
            "Выберите цвет клетки:",
            "Цвет клетки",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            arrayOf("Синий", "Красный"),
            when (current) {
                CellColor.BLUE -> 0
                else -> 1
            }
        )
        if (option !in 0..1) return

        colors[idx] = if (option == 0) CellColor.BLUE else CellColor.RED
        repaint()
    }

    override fun getPreferredSize(): Dimension {
        val extraHint =
            if (showEditHint()) hintGapBelowPx + hintExtraPaddingBelowPx else 0
        val extraSummary = if (solutionsSummaryUnderBoard != null) solutionsSummaryBelowBoardPx else 0
        return Dimension(CELL_SIZE * n + 54, CELL_SIZE * n + 86 + extraHint + extraSummary)
    }

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        val g2 = g as Graphics2D
        g2.font = g2.font.deriveFont(Font.BOLD, 18f)
        g2.color = Color(35, 35, 35)
        g2.drawString(title, 12, 24)

        if (showEditHint()) {
            g2.font = g2.font.deriveFont(Font.PLAIN, 12f)
            g2.color = Color(0, 110, 40)
            val w = cellWeights != null
            val c = cellColors != null
            val queens = solutionRowsByColumn
            val weightsSumSuffix =
                if (cellWeights != null && queens != null) {
                    " · Сумма весов всех ферзей: ${sumWeightsForSolution(queens)}"
                } else {
                    ""
                }
            val hint = when {
                w && c -> "ЛКМ — изменить цвет · ПКМ — изменить вес$weightsSumSuffix"
                w -> "ПКМ — изменить вес$weightsSumSuffix"
                else -> "ЛКМ — изменить цвет"
            }
            g2.drawString(hint, 12, hintFirstBaselineY)
            g2.font = g2.font.deriveFont(Font.BOLD, 18f)
        }

        val offsetX = boardOffsetX
        val offsetY = boardTopY()

        // Рисуем основу доски
        for (row in 0 until n) {
            for (col in 0 until n) {
                val base =
                    if ((row + col) % 2 == 0) Color(218, 188, 148) else Color(125, 82, 48)
                g2.color = base
                g2.fillRect(offsetX + col * CELL_SIZE, offsetY + row * CELL_SIZE, CELL_SIZE, CELL_SIZE)
            }
        }

        // Накладываем цвета клеток (синий/красный)
        val colors = cellColors
        if (colors != null) {
            for (row in 0 until n) {
                for (col in 0 until n) {
                    val idx = row * n + col
                    when (colors[idx]) {
                        CellColor.BLUE -> {
                            g2.color = Color(0, 102, 204, 110)
                            g2.fillRect(offsetX + col * CELL_SIZE, offsetY + row * CELL_SIZE, CELL_SIZE, CELL_SIZE)
                        }
                        CellColor.RED -> {
                            g2.color = Color(220, 50, 50, 110)
                            g2.fillRect(offsetX + col * CELL_SIZE, offsetY + row * CELL_SIZE, CELL_SIZE, CELL_SIZE)
                        }
                        null -> Unit
                    }
                }
            }
        }

        // Обводка доски
        g2.color = Color(20, 20, 20)
        g2.drawRect(offsetX, offsetY, CELL_SIZE * n, CELL_SIZE * n)

        drawBoardCoordinates(g2, offsetX, offsetY)

        // Отображаем веса клеток поверх фона
        val weights = cellWeights
        if (weights != null) {
            g2.font = g2.font.deriveFont(Font.PLAIN, 12f)
            for (row in 0 until n) {
                for (col in 0 until n) {
                    val idx = row * n + col
                    val w = weights[idx]
                    val textColor = if (colors != null) Color.WHITE else Color(30, 30, 30)
                    g2.color = textColor
                    g2.drawString(w.toString(), offsetX + col * CELL_SIZE + 6, offsetY + row * CELL_SIZE + 16)
                }
            }
            g2.font = g2.font.deriveFont(Font.BOLD, 18f)
        }

        // Рисуем ферзей (чёрные, как и раньше)
        val queens = solutionRowsByColumn
        if (queens != null) {
            g2.font = g2.font.deriveFont(Font.PLAIN, 42f)
            g2.color = Color.BLACK
            for (col in queens.indices) {
                val row = queens[col]
                val x = offsetX + col * CELL_SIZE + CELL_SIZE / 4
                val y = offsetY + row * CELL_SIZE + (CELL_SIZE * 0.75).toInt()
                g2.drawString("\u265B", x, y)
            }
        }

        var yBelowBoard = offsetY + CELL_SIZE * n + 24
        overlayMessage?.let {
            g2.font = g2.font.deriveFont(Font.BOLD, boardBottomStatusFontPt)
            g2.color = Color(170, 25, 25)
            g2.drawString(it, 12, yBelowBoard)
            yBelowBoard += g2.fontMetrics.height + 4
        }
        solutionsSummaryUnderBoard?.let { summary ->
            g2.font = g2.font.deriveFont(Font.BOLD, boardBottomStatusFontPt)
            g2.color = Color(0, 130, 55)
            g2.drawString(summary, 12, yBelowBoard)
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
