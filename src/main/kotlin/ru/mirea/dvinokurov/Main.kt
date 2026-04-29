package ru.mirea.dvinokurov

import ru.mirea.dvinokurov.queens.AgentState
import ru.mirea.dvinokurov.queens.QueenSolution
import ru.mirea.dvinokurov.queens.QueensPuzzleSolver
import ru.mirea.dvinokurov.queens.StateColor
import ru.mirea.dvinokurov.repository.KnowledgeBase
import ru.mirea.dvinokurov.repository.SQLiteKnowledgeBase
import java.awt.BasicStroke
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
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JSpinner
import javax.swing.SpinnerNumberModel
import javax.swing.SwingUtilities
import javax.swing.JTextArea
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
    private val knowledgeBase: KnowledgeBase = SQLiteKnowledgeBase()
    private val solver = QueensPuzzleSolver(knowledgeBase)
    private val dbPreviewArea = JTextArea()
    private val boardPanel = ChessBoardPanel(
        knowledgeBase,
        solver,
        { cellAllowedForFixedQueens() },
        { refreshDatabasePreview() },
    )
    private val sizeSpinner = JSpinner(SpinnerNumberModel(8, MIN_N, MAX_N, 1))
    private val calculateButton = JButton("Применить N")
    private val calculateBasicButton = JButton("Поиск всех решений")
    private val saveStateButton = JButton("Сохранить состояние")
    private val distributedModeCheckBox = JCheckBox("Сетевое взаимодействие")
    private val clearBoardButton = JButton("Очистить")
    private val calculateWeightButton = JButton("Рассчитать вес")
    private val previousButton = JButton("◀")
    private val nextButton = JButton("▶")
    private val autoPlayButton = JButton("Показать все по очереди")
    private val setColorButton = JButton("Установить цвет")
    private val chooseColorComboBox = JComboBox<String>(arrayOf("Красный", "Синий"))
    private val variantsComboBox = JComboBox<String>()
    private val selectedAgentComboBox = JComboBox<String>()
    private val addAgentRowButton = JButton("+ строка")
    private val removeAgentRowButton = JButton("- строка")
    private val bottomMessageLabel = JLabel("")

    private var currentSolutions: List<QueenSolution> = emptyList()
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
        saveStateButton.addActionListener { saveCurrentState() }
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
        selectedAgentComboBox.addActionListener { updateAgentRowsButtonsState() }
        addAgentRowButton.addActionListener {
            val col = selectedAgentComboBox.selectedIndex
            if (col >= 0) {
                boardPanel.changeAgentRows(col, +1)
                refreshDatabasePreview()
                updateAgentRowsButtonsState()
            }
        }
        removeAgentRowButton.addActionListener {
            val col = selectedAgentComboBox.selectedIndex
            if (col >= 0) {
                boardPanel.changeAgentRows(col, -1)
                refreshDatabasePreview()
                updateAgentRowsButtonsState()
            }
        }
        distributedModeCheckBox.addActionListener {
            bottomMessageLabel.text =
                if (distributedModeCheckBox.isSelected) {
                    "Сетевое взаимодействие включено"
                } else {
                    "Сетевое взаимодействие выключено"
                }
        }

        boardPanel.updateBoardSize(8)
        refillAgentSelector(8)
        refreshDatabasePreview()
        updateControlsState()

        pack()
        setLocationRelativeTo(null)
    }

    private fun createBottomPanel(): JPanel {
        val panel = JPanel(BorderLayout(0, 8))
        panel.border = BorderFactory.createEmptyBorder(0, 12, 8, 16)

        val topRow = JPanel(FlowLayout(FlowLayout.RIGHT, 0, 0))
        bottomMessageLabel.preferredSize = Dimension(420, 20)
        topRow.add(bottomMessageLabel)

        dbPreviewArea.isEditable = false
        dbPreviewArea.lineWrap = false
        dbPreviewArea.rows = 5
        dbPreviewArea.font = Font(Font.MONOSPACED, Font.PLAIN, 12)
        val scroll = JScrollPane(dbPreviewArea)
        scroll.preferredSize = Dimension(760, 130)
        scroll.border = BorderFactory.createTitledBorder("Сохраненные состояния из БД (states)")

        panel.add(topRow, BorderLayout.NORTH)
        panel.add(scroll, BorderLayout.CENTER)
        return panel
    }

    private fun refreshDatabasePreview() {
        val n = boardPanel.currentBoardSize()
        val sb = StringBuilder()
        sb.append("board_size=").append(n).append('\n')
        sb.append("col,row,cost,color,available").append('\n')
        for (col in 0 until n) {
            for (row in 0 until n) {
                val st = knowledgeBase.getAgentState(n, row, col)
                sb.append(col)
                    .append(',')
                    .append(row)
                    .append(',')
                    .append(st.cost)
                    .append(',')
                    .append(st.color.name)
                    .append(',')
                    .append(boardPanel.isAgentStateAvailable(row, col))
                    .append('\n')
            }
        }
        dbPreviewArea.text = sb.toString()
        dbPreviewArea.caretPosition = 0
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
        panel.add(saveStateButton, gbc)

        gbc.gridy = 5
        panel.add(distributedModeCheckBox, gbc)

        gbc.gridy = 6
        panel.add(clearBoardButton, gbc)

        gbc.gridy = 7
        panel.add(calculateWeightButton, gbc)

        gbc.gridy = 8
        panel.add(setColorButton, gbc)

        gbc.gridy = 9
        panel.add(JLabel("Цвет для размещения ферзей:"), gbc)

        gbc.gridy = 10
        panel.add(chooseColorComboBox, gbc)

        gbc.gridy = 11
        panel.add(JLabel("Состояние агента:"), gbc)

        gbc.gridy = 12
        panel.add(selectedAgentComboBox, gbc)

        val agentRowsPanel = JPanel(FlowLayout(FlowLayout.CENTER, 6, 0))
        agentRowsPanel.add(addAgentRowButton)
        agentRowsPanel.add(removeAgentRowButton)
        gbc.gridy = 13
        panel.add(agentRowsPanel, gbc)

        gbc.gridy = 14
        panel.add(JLabel("Выбор варианта:"), gbc)

        gbc.gridy = 15
        variantsComboBox.preferredSize = Dimension(180, 28)
        panel.add(variantsComboBox, gbc)

        val variantNavPanel = JPanel(FlowLayout(FlowLayout.CENTER, 8, 0))
        previousButton.preferredSize = Dimension(72, 32)
        nextButton.preferredSize = Dimension(72, 32)
        variantNavPanel.add(previousButton)
        variantNavPanel.add(nextButton)

        gbc.gridy = 16
        panel.add(variantNavPanel, gbc)

        gbc.gridy = 17
        panel.add(autoPlayButton, gbc)

        gbc.gridy = 18
        gbc.weighty = 1.0
        panel.add(JPanel(), gbc)

        return panel
    }

    private fun refillAgentSelector(n: Int) {
        val previous = selectedAgentComboBox.selectedIndex
        selectedAgentComboBox.removeAllItems()
        for (col in 0 until n) {
            selectedAgentComboBox.addItem("Агент ${col + 1}")
        }
        selectedAgentComboBox.selectedIndex =
            if (previous in 0 until n) previous else if (n > 0) 0 else -1
        updateAgentRowsButtonsState()
    }

    private fun updateAgentRowsButtonsState() {
        val col = selectedAgentComboBox.selectedIndex
        if (col < 0) {
            addAgentRowButton.isEnabled = false
            removeAgentRowButton.isEnabled = false
            return
        }
        addAgentRowButton.isEnabled = boardPanel.canIncreaseAgentRows(col)
        removeAgentRowButton.isEnabled = boardPanel.canDecreaseAgentRows(col)
    }

    private fun queenPlacementColorFromCombo(): StateColor = when (chooseColorComboBox.selectedItem) {
        "Синий" -> StateColor.BLUE
        else -> StateColor.RED
    }

    /** Допустимость клетки при фиксациях (цвет состояния из базы знаний совпадает с выбранным в комбобоксе). */
    private fun cellAllowedForFixedQueens(): (Int, Int) -> Boolean {
        val placementColor = queenPlacementColorFromCombo()
        return { r, c -> boardPanel.isAgentStateAvailable(r, c) && boardPanel.isCellOfStateColor(r, c, placementColor) }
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
        refillAgentSelector(n)
        currentSolutions = emptyList()
        currentIndex = -1
        variantsComboBox.removeAllItems()
        boardPanel.setSolutionsSummary(null)
        bottomMessageLabel.text = "Количество агентов обновлено: $n"
        updateControlsState()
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
        refillAgentSelector(n)
        currentSolutions = solver.solveNQueensAsRows(
            n,
            boardPanel.fixedRowsSnapshot(),
        ) { row, col ->
            boardPanel.isAgentStateAvailable(row, col)
        }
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
        refillAgentSelector(n)
        updateControlsState()
    }

    private fun saveCurrentState() {
        // Данные уже пишутся в SQLite при каждом изменении; кнопка фиксирует текущий снимок для пользователя.
        refreshDatabasePreview()
        bottomMessageLabel.text = "Состояние агентов сохранено в БД"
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
        boardPanel.showSolution(currentSolutions[index].rowsByColumn, index + 1)
        variantsComboBox.selectedIndex = index
        bottomMessageLabel.text = ""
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

private class ChessBoardPanel(
    private val knowledgeBase: KnowledgeBase,
    private val solver: QueensPuzzleSolver,
    private val cellAllowedSupplier: () -> (Int, Int) -> Boolean,
    private val onDatabaseChanged: () -> Unit,
) : JPanel() {
    private var n: Int = 8
    private var solutionRowsByColumn: IntArray? = null
    private var title: String = "Доска"
    private var overlayMessage: String? = null
    private var solutionsSummaryUnderBoard: String? = null

    private var displayWeights = false
    private var displayColors = false

    /** Строка ферзя в столбце или -1, если столбец не зафиксирован. */
    private var fixedRowsByColumn: IntArray = IntArray(n) { -1 }
    /** Количество доступных состояний (строк) для каждого агента-столбца. */
    private var activeRowsByColumn: IntArray = IntArray(n) { n }

    private val boardOffsetX = 30
    private val boardOffsetY = 46
    private val hintFirstBaselineY = 40
    /** Базовый зазор под строкой подсказки и дополнительный отступ до верха доски. */
    private val hintGapBelowPx = 15
    private val hintExtraPaddingBelowPx = 14
    /** Высота полосы с крестиками (приоритеты по столбцам). */
    private val lockStripHeightPx = 18
    /** Пустая строка сразу под полосой крестиков (панель приоритетов). */
    private val emptyLineBetweenPrioritiesAndBoardPx = 14
    /** Место под подписи столбцов 1…N над клетками. */
    private val columnLabelSpaceAboveGridPx = 12

    private fun headerHeightAboveGridPx(): Int =
        lockStripHeightPx + emptyLineBetweenPrioritiesAndBoardPx + columnLabelSpaceAboveGridPx
    private val solutionsSummaryBelowBoardPx = 34
    /** Один размер для «Найдено решений…» и сообщений под доской (в т.ч. об отсутствии решений). */
    private val boardBottomStatusFontPt = 19f

    private fun showEditHint(): Boolean = displayWeights || displayColors

    private fun boardTopY(): Int =
        if (!showEditHint()) boardOffsetY
        else boardOffsetY + hintGapBelowPx + hintExtraPaddingBelowPx

    /** Верхняя граница клеток доски (под полосой приоритетов, подписями и зазором). */
    private fun gridTopY(): Int = boardTopY() + headerHeightAboveGridPx()

    init {
        border = BorderFactory.createEmptyBorder(12, 12, 12, 12)

        addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                val clickX = e.x
                val clickY = e.y

                if (SwingUtilities.isLeftMouseButton(e) && handleColumnLockClick(clickX, clickY)) {
                    return
                }

                val topY = gridTopY()
                val withinBoard = clickX >= boardOffsetX &&
                    clickX < boardOffsetX + CELL_SIZE * n &&
                    clickY >= topY &&
                    clickY < topY + CELL_SIZE * n
                if (!withinBoard) return

                val col = (clickX - boardOffsetX) / CELL_SIZE
                val row = (clickY - topY) / CELL_SIZE
                if (row !in 0 until n || col !in 0 until n) return
                if (!isAgentStateAvailable(row, col)) return

                when {
                    SwingUtilities.isLeftMouseButton(e) && e.isShiftDown ->
                        setFixedQueenAtColumn(col, row)
                    SwingUtilities.isLeftMouseButton(e) -> editCellColor(row, col)
                    SwingUtilities.isRightMouseButton(e) -> editCellWeight(row, col)
                    else -> Unit
                }
            }
        })
    }

    fun fixedRowsSnapshot(): IntArray = fixedRowsByColumn.copyOf()
    fun currentBoardSize(): Int = n
    fun isAgentStateAvailable(row: Int, col: Int): Boolean = row in 0 until activeRowsByColumn[col]
    fun canIncreaseAgentRows(col: Int): Boolean = col in 0 until n && activeRowsByColumn[col] < n
    fun canDecreaseAgentRows(col: Int): Boolean = col in 0 until n && activeRowsByColumn[col] > 1

    fun changeAgentRows(col: Int, delta: Int) {
        if (col !in 0 until n || delta == 0) return
        val next = (activeRowsByColumn[col] + delta).coerceIn(1, n)
        if (next == activeRowsByColumn[col]) return
        activeRowsByColumn[col] = next
        if (fixedRowsByColumn[col] >= next) fixedRowsByColumn[col] = -1
        if (solutionRowsByColumn?.getOrNull(col)?.let { it >= next } == true) {
            solutionRowsByColumn = null
            overlayMessage = "Решение сброшено: изменены состояния агента ${col + 1}"
        }
        repaint()
        onDatabaseChanged()
    }

    private fun resetFixedRows() {
        fixedRowsByColumn = IntArray(n) { -1 }
    }

    private fun lockStripBottomY(): Int = boardTopY() + lockStripHeightPx

    private fun handleColumnLockClick(clickX: Int, clickY: Int): Boolean {
        val yTop = boardTopY()
        val yBottom = lockStripBottomY()
        if (clickY < yTop || clickY >= yBottom) return false
        if (clickX < boardOffsetX || clickX >= boardOffsetX + CELL_SIZE * n) return false
        val col = (clickX - boardOffsetX) / CELL_SIZE
        if (col !in 0 until n) return false
        toggleColumnLock(col)
        return true
    }

    private fun toggleColumnLock(col: Int) {
        if (fixedRowsByColumn[col] >= 0) {
            fixedRowsByColumn[col] = -1
            repaint()
            return
        }
        val allow = cellAllowedSupplier()
        val trial = fixedRowsByColumn.copyOf()
        var chosen: Int? = null
        for (row in 0 until n) {
            trial[col] = row
            if (solver.hasSolution(n, trial, allow)) {
                chosen = row
                break
            }
        }
        if (chosen == null) {
            JOptionPane.showMessageDialog(
                this,
                "Нет расстановки с учётом текущих фиксаций и допустимых клеток (цвета).",
                "Фиксация столбца",
                JOptionPane.WARNING_MESSAGE,
            )
            return
        }
        fixedRowsByColumn[col] = chosen
        repaint()
    }

    private fun setFixedQueenAtColumn(col: Int, row: Int) {
        val allow = cellAllowedSupplier()
        val trial = fixedRowsByColumn.copyOf()
        trial[col] = row
        if (!solver.hasSolution(n, trial, allow)) {
            JOptionPane.showMessageDialog(
                this,
                "Ферзь в этой клетке несовместим с остальными фиксациями или цветом клеток.",
                "Фиксация ферзя",
                JOptionPane.WARNING_MESSAGE,
            )
            return
        }
        fixedRowsByColumn[col] = row
        repaint()
    }

    fun updateBoardSize(newSize: Int) {
        val sizeChanged = newSize != n
        n = newSize

        solutionRowsByColumn = null
        title = "Доска ${n}x$n"
        overlayMessage = null

        knowledgeBase.ensureBoardSize(newSize)

        if (sizeChanged) {
            displayWeights = false
            displayColors = false
            solutionsSummaryUnderBoard = null
            resetFixedRows()
            activeRowsByColumn = IntArray(n) { n }
        }

        revalidate()
        repaint()
        onDatabaseChanged()
    }

    fun setSolutionsSummary(text: String?) {
        solutionsSummaryUnderBoard = text
        revalidate()
        repaint()
        onDatabaseChanged()
    }

    /** Обычная шахматная доска N×N: без весов, цветов клеток и ферзей. */
    fun showPlainBoard(newN: Int) {
        n = newN
        knowledgeBase.ensureBoardSize(newN)
        displayWeights = false
        displayColors = false
        solutionRowsByColumn = null
        title = "Доска ${n}x$n"
        overlayMessage = null
        solutionsSummaryUnderBoard = null
        resetFixedRows()
        activeRowsByColumn = IntArray(n) { n }
        revalidate()
        repaint()
        onDatabaseChanged()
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

    /** Сумма стоимостей состояний клеток с ферзями (по базе знаний). */
    fun sumWeightsForSolution(rowsByColumn: IntArray): Int {
        var sum = 0
        for (col in rowsByColumn.indices) {
            val row = rowsByColumn[col]
            sum += knowledgeBase.getAgentState(n, row, col).cost
        }
        return sum
    }

    fun isCellOfStateColor(row: Int, col: Int, desired: StateColor): Boolean =
        isAgentStateAvailable(row, col) && knowledgeBase.getAgentState(n, row, col).color == desired

    fun randomizeWeights() {
        knowledgeBase.randomizeCostsForBoard(n)
        displayWeights = true
        overlayMessage = null
        revalidate()
        repaint()
        onDatabaseChanged()
    }

    fun randomizeColors() {
        knowledgeBase.randomizeColorsForBoard(n)
        displayColors = true
        overlayMessage = null
        revalidate()
        repaint()
    }

    private fun editCellWeight(row: Int, col: Int) {
        if (!displayWeights) {
            JOptionPane.showMessageDialog(this, "Сначала нажмите \"Рассчитать вес\".")
            return
        }
        val current = knowledgeBase.getAgentState(n, row, col).cost
        val input = JOptionPane.showInputDialog(this, "Введите вес (1..10):", current.toString()) ?: return
        val newVal = input.trim().toIntOrNull() ?: return
        if (newVal !in 1..10) return

        val st = knowledgeBase.getAgentState(n, row, col)
        knowledgeBase.setAgentState(n, row, col, AgentState(newVal, st.color))
        repaint()
        onDatabaseChanged()
    }

    private fun editCellColor(row: Int, col: Int) {
        if (!displayColors) {
            JOptionPane.showMessageDialog(this, "Сначала нажмите \"Установить цвет\".")
            return
        }
        val current = knowledgeBase.getAgentState(n, row, col).color
        val option = JOptionPane.showOptionDialog(
            this,
            "Выберите цвет состояния клетки:",
            "Цвет состояния",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            arrayOf("Синий", "Красный"),
            when (current) {
                StateColor.BLUE -> 0
                StateColor.RED -> 1
                StateColor.GREEN -> 1
            },
        )
        if (option !in 0..1) return

        val newColor =
            when (option) {
                0 -> StateColor.BLUE
                else -> StateColor.RED
            }
        val st = knowledgeBase.getAgentState(n, row, col)
        knowledgeBase.setAgentState(n, row, col, AgentState(st.cost, newColor))
        repaint()
        onDatabaseChanged()
    }

    override fun getPreferredSize(): Dimension {
        val extraHint =
            if (showEditHint()) hintGapBelowPx + hintExtraPaddingBelowPx else 0
        val extraSummary = if (solutionsSummaryUnderBoard != null) solutionsSummaryBelowBoardPx else 0
        return Dimension(
            CELL_SIZE * n + 54,
            CELL_SIZE * n + 86 + extraHint + extraSummary + headerHeightAboveGridPx(),
        )
    }

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        val g2 = g as Graphics2D
        g2.font = g2.font.deriveFont(Font.BOLD, 18f)
        g2.color = Color(35, 35, 35)
        g2.drawString(title, 12, 24)

        if (!showEditHint()) {
            g2.font = g2.font.deriveFont(Font.PLAIN, 12f)
            g2.color = Color(0, 90, 35)
            g2.drawString(
                "Shift + ЛКМ - Установка приоритета агента",
                12,
                hintFirstBaselineY,
            )
            g2.font = g2.font.deriveFont(Font.BOLD, 18f)
        }

        if (showEditHint()) {
            g2.font = g2.font.deriveFont(Font.PLAIN, 12f)
            g2.color = Color(0, 110, 40)
            val w = displayWeights
            val c = displayColors
            val queens = solutionRowsByColumn
            val weightsSumSuffix =
                if (displayWeights && queens != null) {
                    " · Сумма стоимостей (totalCost): ${sumWeightsForSolution(queens)}"
                } else {
                    ""
                }
            val hint = when {
                w && c ->
                    "ЛКМ — цвет · ПКМ — вес · Shift + ЛКМ - Установка приоритета агента$weightsSumSuffix"
                w ->
                    "ПКМ — вес · Shift + ЛКМ - Установка приоритета агента$weightsSumSuffix"
                else ->
                    "ЛКМ — цвет · Shift + ЛКМ - Установка приоритета агента"
            }
            g2.drawString(hint, 12, hintFirstBaselineY)
            g2.font = g2.font.deriveFont(Font.BOLD, 18f)
        }

        val offsetX = boardOffsetX
        val gridTop = gridTopY()
        val lockBottom = lockStripBottomY()
        drawColumnLockStrip(g2, offsetX, boardTopY(), lockBottom)

        // Рисуем только доступные клетки для каждого агента-столбца.
        for (col in 0 until n) {
            val allowedRows = activeRowsByColumn[col]
            for (row in 0 until allowedRows) {
                val base =
                    if ((row + col) % 2 == 0) Color(218, 188, 148) else Color(125, 82, 48)
                g2.color = base
                g2.fillRect(offsetX + col * CELL_SIZE, gridTop + row * CELL_SIZE, CELL_SIZE, CELL_SIZE)
            }
        }

        // Недоступные состояния агента (строки выше лимита для столбца): спецфон + диагональная штриховка
        for (col in 0 until n) {
            val allowedRows = activeRowsByColumn[col]
            for (row in allowedRows until n) {
                val x = offsetX + col * CELL_SIZE
                val y = gridTop + row * CELL_SIZE
                g2.color = Color(90, 90, 90, 145)
                g2.fillRect(x, y, CELL_SIZE, CELL_SIZE)
                val oldClip = g2.clip
                g2.clipRect(x, y, CELL_SIZE, CELL_SIZE)
                g2.color = Color(40, 40, 40, 180)
                var d = -CELL_SIZE
                while (d <= CELL_SIZE) {
                    g2.drawLine(x + d, y, x + d + CELL_SIZE, y + CELL_SIZE)
                    d += 8
                }
                g2.clip = oldClip
            }
        }

        // Накладываем цвета состояний из базы знаний (если включён показ) только на доступные клетки.
        if (displayColors) {
            for (col in 0 until n) {
                val allowedRows = activeRowsByColumn[col]
                for (row in 0 until allowedRows) {
                    when (knowledgeBase.getAgentState(n, row, col).color) {
                        StateColor.BLUE -> {
                            g2.color = Color(0, 102, 204, 110)
                            g2.fillRect(offsetX + col * CELL_SIZE, gridTop + row * CELL_SIZE, CELL_SIZE, CELL_SIZE)
                        }
                        StateColor.RED -> {
                            g2.color = Color(220, 50, 50, 110)
                            g2.fillRect(offsetX + col * CELL_SIZE, gridTop + row * CELL_SIZE, CELL_SIZE, CELL_SIZE)
                        }
                        StateColor.GREEN -> {
                            g2.color = Color(40, 160, 60, 110)
                            g2.fillRect(offsetX + col * CELL_SIZE, gridTop + row * CELL_SIZE, CELL_SIZE, CELL_SIZE)
                        }
                    }
                }
            }
        }

        // Обводка доски
        g2.color = Color(20, 20, 20)
        g2.drawRect(offsetX, gridTop, CELL_SIZE * n, CELL_SIZE * n)

        drawBoardCoordinates(g2, offsetX, gridTop)

        // Стоимости состояний (если включён показ) только на доступных клетках.
        if (displayWeights) {
            g2.font = g2.font.deriveFont(Font.PLAIN, 12f)
            for (col in 0 until n) {
                val allowedRows = activeRowsByColumn[col]
                for (row in 0 until allowedRows) {
                    val w = knowledgeBase.getAgentState(n, row, col).cost
                    val textColor = if (displayColors) Color.WHITE else Color(30, 30, 30)
                    g2.color = textColor
                    g2.drawString(w.toString(), offsetX + col * CELL_SIZE + 6, gridTop + row * CELL_SIZE + 16)
                }
            }
            g2.font = g2.font.deriveFont(Font.BOLD, 18f)
        }

        // Ферзи: полное решение или только зафиксированные позиции
        val queens = solutionRowsByColumn
        g2.font = g2.font.deriveFont(Font.PLAIN, 42f)
        when {
            queens != null -> {
                g2.font = g2.font.deriveFont(Font.PLAIN, 42f)
                g2.color = Color.BLACK
                for (col in queens.indices) {
                    val row = queens[col]
                    if (isAgentStateAvailable(row, col)) {
                        drawQueenGlyph(g2, offsetX, gridTop, col, row)
                    }
                }
            }
            else -> {
                g2.font = g2.font.deriveFont(Font.PLAIN, 42f)
                g2.color = Color(55, 55, 55)
                for (col in 0 until n) {
                    val row = fixedRowsByColumn[col]
                    if (row >= 0 && isAgentStateAvailable(row, col)) {
                        drawQueenGlyph(g2, offsetX, gridTop, col, row)
                    }
                }
            }
        }

        var yBelowBoard = gridTop + CELL_SIZE * n + 24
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

    private fun drawColumnLockStrip(g2: Graphics2D, offsetX: Int, yTop: Int, yBottom: Int) {
        val oldStroke = g2.stroke
        val h = yBottom - yTop
        for (col in 0 until n) {
            val x0 = offsetX + col * CELL_SIZE
            val locked = fixedRowsByColumn[col] >= 0
            g2.color = if (locked) Color(255, 228, 228) else Color(236, 236, 236)
            g2.fillRect(x0, yTop, CELL_SIZE, h)
            g2.color = if (locked) Color(175, 28, 28) else Color(72, 72, 72)
            g2.stroke = BasicStroke(2f)
            val padX = 20
            val padY = 5.coerceAtMost(h / 2 - 2)
            val x1 = x0 + padX
            val x2 = x0 + CELL_SIZE - padX
            val ya = yTop + padY
            val yb = yBottom - padY
            g2.drawLine(x1, ya, x2, yb)
            g2.drawLine(x2, ya, x1, yb)
            g2.stroke = BasicStroke(1f)
            g2.color = Color(130, 130, 130)
            g2.drawRect(x0, yTop, CELL_SIZE - 1, h - 1)
        }
        g2.stroke = oldStroke
    }

    private fun drawQueenGlyph(g2: Graphics2D, offsetX: Int, gridTop: Int, col: Int, row: Int) {
        val x = offsetX + col * CELL_SIZE + CELL_SIZE / 4
        val y = gridTop + row * CELL_SIZE + (CELL_SIZE * 0.75).toInt()
        g2.drawString("\u265B", x, y)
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
