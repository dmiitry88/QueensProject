package ru.mirea.dvinokurov.distributed

import ru.mirea.dvinokurov.distributed.rabbit.RabbitRpcClient
import ru.mirea.dvinokurov.node.QueenDbManager

fun main(args: Array<String>) {
    val params = args.associate {
        val parts = it.split("=", limit = 2)
        parts[0].removePrefix("--") to parts.getOrElse(1) { "" }
    }
    val col = params["col"]?.toIntOrNull() ?: error("Missing --col")
    val size = params["size"]?.toIntOrNull() ?: error("Missing --size")
    val host = params["host"] ?: "localhost"

    val db = QueenDbManager().dbForColumn(col)
    val rpc = RabbitRpcClient(host, AgentNode.queueName(col))
    AgentNode(col, size, db, rpc).use { node ->
        node.start()
        while (true) {
            Thread.sleep(1000)
        }
    }
}
