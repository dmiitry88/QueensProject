package ru.mirea.dvinokurov.queens

import ru.mirea.dvinokurov.queens.AgentState
import ru.mirea.dvinokurov.repository.KnowledgeBase
import ru.mirea.dvinokurov.queens.StateColor

class QueensPuzzleSolver(
    private val knowledgeBase: KnowledgeBase,
) {

    private fun agentState(n: Int, row: Int, col: Int): AgentState =
        knowledgeBase.getAgentState(n, row, col)

    fun solveNQueensAsRows(n: Int): List<QueenSolution> =
        solveNQueensAsRows(n, IntArray(n) { -1 }) { _, _ -> true }

    fun solveNQueensAsRows(n: Int, cellAllowed: (row: Int, col: Int) -> Boolean): List<QueenSolution> =
        solveNQueensAsRows(n, IntArray(n) { -1 }, cellAllowed)

    fun solveNQueensAsRows(n: Int, fixedRowsByColumn: IntArray): List<QueenSolution> =
        solveNQueensAsRows(n, fixedRowsByColumn) { _, _ -> true }

    /**
     * [fixedRowsByColumn][col] — зафиксированная строка ферзя в столбце col, либо -1 (столбец свободен).
     */
    fun solveNQueensAsRows(
        n: Int,
        fixedRowsByColumn: IntArray,
        cellAllowed: (row: Int, col: Int) -> Boolean,
    ): List<QueenSolution> {
        if (n <= 0) return emptyList()
        require(fixedRowsByColumn.size == n)

        val result = ArrayList<QueenSolution>()
        val rowsByColumn = IntArray(n)

        fun appendSolution() {
            var totalCost = 0
            var unified: StateColor? = null
            for (c in 0 until n) {
                val r = rowsByColumn[c]
                val st = agentState(n, r, c)
                totalCost += st.cost
                unified = st.color
            }
            result.add(
                QueenSolution(
                    rowsByColumn.clone(),
                    totalCost,
                    unified ?: StateColor.RED,
                ),
            )
        }

        fun backtracking(prevQueen: Queen?, currentCol: Int) {
            if (currentCol == n) {
                appendSolution()
                return
            }
            val fixedRow = fixedRowsByColumn[currentCol]
            if (fixedRow >= 0) {
                if (!cellAllowed(fixedRow, currentCol)) return
                val st = agentState(n, fixedRow, currentCol)
                val queen = Queen(fixedRow, currentCol, st, prevQueen)
                if (!queen.hasPlace()) return
                rowsByColumn[currentCol] = fixedRow
                backtracking(queen, currentCol + 1)
                return
            }
            for (row in 0 until n) {
                if (!cellAllowed(row, currentCol)) continue
                val st = agentState(n, row, currentCol)
                val queen = Queen(row, currentCol, st, prevQueen)
                if (!queen.hasPlace()) continue
                rowsByColumn[currentCol] = row
                backtracking(queen, currentCol + 1)
            }
        }

        backtracking(null, 0)
        return result
    }

    /** Есть ли хотя бы одно решение с учётом фиксаций и допустимых клеток. */
    fun hasSolution(
        n: Int,
        fixedRowsByColumn: IntArray,
        cellAllowed: (row: Int, col: Int) -> Boolean,
    ): Boolean {
        if (n <= 0) return true
        require(fixedRowsByColumn.size == n)

        fun backtracking(prevQueen: Queen?, currentCol: Int): Boolean {
            if (currentCol == n) return true
            val fixedRow = fixedRowsByColumn[currentCol]
            if (fixedRow >= 0) {
                if (!cellAllowed(fixedRow, currentCol)) return false
                val st = agentState(n, fixedRow, currentCol)
                val queen = Queen(fixedRow, currentCol, st, prevQueen)
                if (!queen.hasPlace()) return false
                return backtracking(queen, currentCol + 1)
            }
            for (row in 0 until n) {
                if (!cellAllowed(row, currentCol)) continue
                val st = agentState(n, row, currentCol)
                val queen = Queen(row, currentCol, st, prevQueen)
                if (!queen.hasPlace()) continue
                if (backtracking(queen, currentCol + 1)) return true
            }
            return false
        }
        return backtracking(null, 0)
    }
}