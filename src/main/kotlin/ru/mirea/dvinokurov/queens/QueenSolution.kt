package ru.mirea.dvinokurov.queens

import ru.mirea.dvinokurov.queens.StateColor

/**
 * Найденное решение: расстановка по строкам в столбцах, суммарная стоимость
 * и общий цвет (все клетки решения совместимы по цвету с соседом слева).
 */
data class QueenSolution(
    val rowsByColumn: IntArray,
    val totalCost: Int,
    val unifiedColor: StateColor,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as QueenSolution
        if (totalCost != other.totalCost) return false
        if (unifiedColor != other.unifiedColor) return false
        if (!rowsByColumn.contentEquals(other.rowsByColumn)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = rowsByColumn.contentHashCode()
        result = 31 * result + totalCost
        result = 31 * result + unifiedColor.hashCode()
        return result
    }
}