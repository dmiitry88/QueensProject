package ru.mirea.dvinokurov.queens

import ru.mirea.dvinokurov.queens.AgentState

/**
 * Агент-ферзь: позиция и состояние клетки из базы знаний.
 * [hasPlace] учитывает отсутствие шаха соседей слева и совпадение цвета состояния с соседом слева.
 */
class Queen(
    val row: Int,
    val col: Int,
    val cellState: AgentState,
    val prevQueen: Queen?,
) {
    fun hasPlace(): Boolean {
        if (prevQueen == null) return true
        if (!prevQueen.canPlaceNextGeometrically(row, col)) return false
        return cellState.color == prevQueen.cellState.color
    }

    private fun canPlaceNextGeometrically(nextRow: Int, nextCol: Int): Boolean {
        if (nextRow == row ||
            nextCol == col ||
            row - col == nextRow - nextCol ||
            row + col == nextRow + nextCol
        ) {
            return false
        }
        return prevQueen?.canPlaceNextGeometrically(nextRow, nextCol) ?: true
    }
}