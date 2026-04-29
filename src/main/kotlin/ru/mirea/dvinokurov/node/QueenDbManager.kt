package ru.mirea.dvinokurov.node

import java.nio.file.Files
import java.nio.file.Path

class QueenDbManager(
    private val rootDir: Path = Path.of(System.getProperty("user.home"), ".queensproject", "queen_dbs"),
) {
    init {
        Files.createDirectories(rootDir)
    }

    fun dbForColumn(col: Int): SQLiteQueenDb =
        SQLiteQueenDb(rootDir.resolve("queen_$col.db"))
}
