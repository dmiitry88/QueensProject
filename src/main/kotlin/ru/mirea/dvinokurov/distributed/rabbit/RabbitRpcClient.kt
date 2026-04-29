package ru.mirea.dvinokurov.distributed.rabbit

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.rabbitmq.client.AMQP
import com.rabbitmq.client.Channel
import com.rabbitmq.client.Connection
import com.rabbitmq.client.ConnectionFactory
import com.rabbitmq.client.DeliverCallback
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeoutException

class RabbitRpcClient(
    host: String,
    private val queueName: String,
) : AutoCloseable {
    private val mapper = jacksonObjectMapper()
    private val factory = ConnectionFactory().apply { this.host = host }
    private val connection: Connection = factory.newConnection("queens-rpc-$queueName")
    private val channel: Channel = connection.createChannel()
    private val handlers = ConcurrentHashMap<RabbitCommand, (RabbitPayload) -> RabbitPayload>()

    init {
        channel.queueDeclare(queueName, true, false, false, null)
    }

    fun registerHandler(command: RabbitCommand, handler: (RabbitPayload) -> RabbitPayload) {
        handlers[command] = handler
    }

    fun startConsuming() {
        val callback = DeliverCallback { _, delivery ->
            val envelope = mapper.readValue(delivery.body, RabbitEnvelope::class.java)
            val payload = handlers[envelope.command]?.invoke(envelope.payload)
                ?: RabbitPayload(success = false, message = "No handler for ${envelope.command}")
            val response = RabbitEnvelope(envelope.command, payload)
            val replyTo = delivery.properties.replyTo
            if (!replyTo.isNullOrBlank()) {
                val props = AMQP.BasicProperties.Builder()
                    .correlationId(delivery.properties.correlationId)
                    .build()
                channel.basicPublish("", replyTo, props, mapper.writeValueAsBytes(response))
            }
            channel.basicAck(delivery.envelope.deliveryTag, false)
        }
        channel.basicConsume(queueName, false, callback) { _ -> }
    }

    fun call(targetQueue: String, command: RabbitCommand, payload: RabbitPayload): RabbitPayload {
        channel.queueDeclare(targetQueue, true, false, false, null)
        val replyQueue = channel.queueDeclare("", false, true, true, null).queue
        val correlationId = UUID.randomUUID().toString()

        val props = AMQP.BasicProperties.Builder()
            .correlationId(correlationId)
            .replyTo(replyQueue)
            .build()

        val request = mapper.writeValueAsBytes(RabbitEnvelope(command, payload))
        channel.basicPublish("", targetQueue, props, request)

        var response: RabbitPayload? = null
        val tag = channel.basicConsume(replyQueue, true, { _, delivery ->
            if (delivery.properties.correlationId == correlationId) {
                val env = mapper.readValue(delivery.body, RabbitEnvelope::class.java)
                response = env.payload
            }
        }, { _ -> })

        val timeoutMs = 5000L
        val started = System.currentTimeMillis()
        while (response == null && System.currentTimeMillis() - started < timeoutMs) {
            Thread.sleep(10)
        }
        channel.basicCancel(tag)
        return response ?: RabbitPayload(success = false, message = "RPC timeout for $command")
    }

    override fun close() {
        try {
            channel.close()
        } catch (_: TimeoutException) {
        }
        connection.close()
    }
}
