package ru.mirea.dvinokurov.repository

import ru.mirea.dvinokurov.queens.AgentState

/** База знаний о состояниях клеток для разных размеров доски. */
interface KnowledgeBase {
    /**
     * Гарантирует наличие таблицы и полного набора состояний для [n]×[n];
     * при отсутствии записей заполняет случайными значениями и обновляет кэш.
     */
    fun ensureBoardSize(n: Int)

    fun getAgentState(n: Int, row: Int, col: Int): AgentState

    fun setAgentState(n: Int, row: Int, col: Int, state: AgentState)

    /** Случайные стоимости (1..10) для всех клеток размера [n]. */
    fun randomizeCostsForBoard(n: Int)

    /** Случайные цвета для всех клеток размера [n]. */
    fun randomizeColorsForBoard(n: Int)
}