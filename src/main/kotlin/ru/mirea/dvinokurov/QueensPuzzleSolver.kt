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

    fun solveNQueensAsRows(n: Int): List<IntArray> {
        if (n <= 0) {
            return emptyList()
        }

        return solveNQueens(n).map { queens ->
            IntArray(n).also { rowsByColumn ->
                queens.forEach { queen ->
                    rowsByColumn[queen.col] = queen.row
                }
            }
        }
    }

    fun solveNQueensAsRows(n: Int, cellAllowed: (row: Int, col: Int) -> Boolean): List<IntArray> {
        if (n <= 0) return emptyList()

        val result = ArrayList<IntArray>()
        val rowsByColumn = IntArray(n)

        fun backtracking(prevQueen: Queen?, currentCol: Int) {
            if (currentCol == n) {
                // rowsByColumn already filled by recursion
                result.add(rowsByColumn.clone())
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
}