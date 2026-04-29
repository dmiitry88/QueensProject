package ru.mirea.dvinokurov.distributed.rabbit

import ru.mirea.dvinokurov.queens.StateColor

data class RabbitPayload(
    val fromCol: Int? = null,
    val toCol: Int? = null,
    val row: Int? = null,
    val color: StateColor? = null,
    val success: Boolean? = null,
    val message: String? = null,
)
