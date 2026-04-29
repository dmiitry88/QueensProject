package ru.mirea.dvinokurov.distributed.rabbit

data class RabbitEnvelope(
    val command: RabbitCommand,
    val payload: RabbitPayload = RabbitPayload(),
)
