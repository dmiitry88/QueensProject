package ru.mirea.dvinokurov.distributed

import ru.mirea.dvinokurov.distributed.rabbit.RabbitCommand
import ru.mirea.dvinokurov.distributed.rabbit.RabbitPayload
import ru.mirea.dvinokurov.distributed.rabbit.RabbitRpcClient

class ProcessDistributedCoordinator(
    private val rabbitHost: String = "localhost",
) : DistributedCoordinator {
    private val spawnedProcesses = ArrayList<Process>()
    private val coordinatorRpc = RabbitRpcClient(rabbitHost, "queen.coordinator.rpc")

    override fun startNodes(boardSize: Int) {
        if (spawnedProcesses.isNotEmpty()) return
        for (col in 0 until boardSize) {
            val pb = ProcessBuilder(
                "java",
                "-cp",
                System.getProperty("java.class.path"),
                "ru.mirea.dvinokurov.distributed.QueenNodeMainKt",
                "--col=$col",
                "--size=$boardSize",
                "--host=$rabbitHost",
            )
            pb.redirectErrorStream(true)
            spawnedProcesses += pb.start()
        }
        Thread.sleep(1200)
    }

    override fun findAllSolutions(boardSize: Int): List<IntArray> {
        startNodes(boardSize)
        val solutions = ArrayList<IntArray>()
        while (true) {
            val ok = coordinatorRpc.call(AgentNode.queueName(boardSize - 1), RabbitCommand.FIND_SOLUTION, RabbitPayload())
            if (ok.success != true) break

            val rows = IntArray(boardSize)
            for (col in 0 until boardSize) {
                val ans = coordinatorRpc.call(AgentNode.queueName(col), RabbitCommand.GET_ROW, RabbitPayload())
                rows[col] = ans.row ?: 0
            }
            solutions += rows

            val advance = coordinatorRpc.call(
                AgentNode.queueName(boardSize - 1),
                RabbitCommand.ADVANCE_ANY,
                RabbitPayload(),
            )
            if (advance.success != true) break
        }
        return solutions
    }

    override fun close() {
        coordinatorRpc.close()
        spawnedProcesses.forEach { p ->
            if (p.isAlive) p.destroy()
        }
        spawnedProcesses.clear()
    }
}
