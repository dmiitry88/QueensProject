package ru.mirea.dvinokurov.queens

import ru.mirea.dvinokurov.queens.StateColor

/** Состояние клетки: стоимость и цвет. */
data class AgentState(
    val cost: Int,
    val color: StateColor,
)