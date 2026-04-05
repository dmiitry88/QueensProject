package ru.mirea.dvinokurov

class QueensPuzzleSolver {

    fun solveNQueens(n: Int): List<List<Queen>> {
        val result = ArrayList<List<Queen>>()
        val queens = ArrayList<Queen>()
        fun backtracking(prevQueen: Queen?, currentCol: Int) {
            if (currentCol == n) {
                result.add(ArrayList(queens))
                return
            }
            for (row in 0 until n) {
                val queen = Queen(row, currentCol, prevQueen)
                if (queen.hasPlace()) {
                    queens.add(queen)
                    backtracking(queen, currentCol + 1)
                    queens.removeLast()
                }
            }
        }
        backtracking(null, 0)
        return result
    }

    fun solveNQueensAsRows(n: Int): List<IntArray> =
        solveNQueensAsRows(n, IntArray(n) { -1 }) { _, _ -> true }

    fun solveNQueensAsRows(n: Int, cellAllowed: (row: Int, col: Int) -> Boolean): List<IntArray> =
        solveNQueensAsRows(n, IntArray(n) { -1 }, cellAllowed)

    fun solveNQueensAsRows(n: Int, fixedRowsByColumn: IntArray): List<IntArray> =
        solveNQueensAsRows(n, fixedRowsByColumn) { _, _ -> true }

    /**
     * [fixedRowsByColumn][col] — зафиксированная строка ферзя в столбце col, либо -1 (столбец свободен).
     */
    fun solveNQueensAsRows(
        n: Int,
        fixedRowsByColumn: IntArray,
        cellAllowed: (row: Int, col: Int) -> Boolean,
    ): List<IntArray> {
        if (n <= 0) return emptyList()
        require(fixedRowsByColumn.size == n)

        val result = ArrayList<IntArray>()
        val rowsByColumn = IntArray(n)

        fun backtracking(prevQueen: Queen?, currentCol: Int) {
            if (currentCol == n) {
                result.add(rowsByColumn.clone())
                return
            }
            val fixedRow = fixedRowsByColumn[currentCol]
            if (fixedRow >= 0) {
                if (!cellAllowed(fixedRow, currentCol)) return
                val queen = Queen(fixedRow, currentCol, prevQueen)
                if (!queen.hasPlace()) return
                rowsByColumn[currentCol] = fixedRow
                backtracking(queen, currentCol + 1)
                return
            }
            for (row in 0 until n) {
                if (!cellAllowed(row, currentCol)) continue
                val queen = Queen(row, currentCol, prevQueen)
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
                val queen = Queen(fixedRow, currentCol, prevQueen)
                if (!queen.hasPlace()) return false
                return backtracking(queen, currentCol + 1)
            }
            for (row in 0 until n) {
                if (!cellAllowed(row, currentCol)) continue
                val queen = Queen(row, currentCol, prevQueen)
                if (!queen.hasPlace()) continue
                if (backtracking(queen, currentCol + 1)) return true
            }
            return false
        }
        return backtracking(null, 0)
    }
}