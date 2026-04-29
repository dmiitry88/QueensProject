package ru.mirea.dvinokurov.distributed

interface DistributedCoordinator : AutoCloseable {
    fun startNodes(boardSize: Int)
    fun findAllSolutions(boardSize: Int): List<IntArray>
}
