package ru.mirea.dvinokurov.distributed

import ru.mirea.dvinokurov.distributed.rabbit.RabbitCommand
import ru.mirea.dvinokurov.distributed.rabbit.RabbitPayload
import ru.mirea.dvinokurov.distributed.rabbit.RabbitRpcClient
import ru.mirea.dvinokurov.node.SQLiteQueenDb
import ru.mirea.dvinokurov.queens.StateColor

class AgentNode(
    private val col: Int,
    private val boardSize: Int,
    private val db: SQLiteQueenDb,
    private val rpcClient: RabbitRpcClient,
) : AutoCloseable {

    init {
        db.ensureRows(boardSize)
        registerHandlers()
    }

    private fun registerHandlers() {
        rpcClient.registerHandler(RabbitCommand.GET_ROW) {
            val row = db.getCurrentRow()
            val st = db.getState(row)
            RabbitPayload(row = row, color = st.color, success = true)
        }
        rpcClient.registerHandler(RabbitCommand.CAN_ATTACK) { payload ->
            val localRow = db.getCurrentRow()
            val localColor = db.getState(localRow).color
            val attack = canAttack(payload.fromCol ?: -1, payload.row ?: -1, payload.color, localRow, localColor)
            RabbitPayload(success = !attack, row = localRow, color = localColor)
        }
        rpcClient.registerHandler(RabbitCommand.ADVANCE_ANY) {
            RabbitPayload(success = advanceAny(), row = db.getCurrentRow(), color = db.getState(db.getCurrentRow()).color)
        }
        rpcClient.registerHandler(RabbitCommand.FIND_SOLUTION) {
            RabbitPayload(success = findSolution(), row = db.getCurrentRow(), color = db.getState(db.getCurrentRow()).color)
        }
    }

    fun start() {
        rpcClient.startConsuming()
    }

    private fun findSolution(): Boolean {
        if (col == 0) return true
        val leftQueue = queueName(col - 1)
        for (row in 0 until db.rowCount()) {
            db.setCurrentRow(row)
            val my = db.getState(row)
            val left = rpcClient.call(leftQueue, RabbitCommand.GET_ROW, RabbitPayload())
            val ok = rpcClient.call(
                leftQueue,
                RabbitCommand.CAN_ATTACK,
                RabbitPayload(fromCol = col, row = row, color = my.color),
            )
            if (ok.success == true && left.color == my.color) return true
            if (row == db.rowCount() - 1) {
                val adv = rpcClient.call(leftQueue, RabbitCommand.ADVANCE_ANY, RabbitPayload())
                if (adv.success != true) return false
            }
        }
        return false
    }

    private fun advanceAny(): Boolean {
        val start = db.getCurrentRow() + 1
        for (r in start until db.rowCount()) {
            db.setCurrentRow(r)
            if (col == 0 || findSolution()) return true
        }
        db.setCurrentRow(0)
        if (col == 0) return false
        val left = rpcClient.call(queueName(col - 1), RabbitCommand.ADVANCE_ANY, RabbitPayload())
        return left.success == true && findSolution()
    }

    private fun canAttack(
        otherCol: Int,
        otherRow: Int,
        otherColor: StateColor?,
        localRow: Int,
        localColor: StateColor,
    ): Boolean {
        if (otherCol < 0 || otherRow < 0) return false
        if (otherColor != null && otherColor != localColor) return true
        val deltaCol = kotlin.math.abs(col - otherCol)
        val deltaRow = kotlin.math.abs(localRow - otherRow)
        return localRow == otherRow || deltaRow == deltaCol
    }

    override fun close() {
        rpcClient.close()
    }

    companion object {
        fun queueName(col: Int): String = "queen.node.$col"
    }
}
