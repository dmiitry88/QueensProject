package ru.mirea.dvinokurov

class Queen(
    val row: Int,
    val col: Int,
    val prevQueen: Queen?
) {
    fun hasPlace(): Boolean {
        if (prevQueen == null) return true
        return prevQueen.hasPlace(row, col)
    }

    private fun hasPlace(nextRow: Int, nextCol: Int): Boolean {
        if (nextRow == row
            || nextCol == col
            || row - col == nextRow - nextCol
            || row + col == nextRow + nextCol) {
            return false
        }
        if (prevQueen == null) {
            return true
        }
        return prevQueen.hasPlace(nextRow, nextCol)
    }
}