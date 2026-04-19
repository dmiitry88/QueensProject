package ru.mirea.dvinokurov.repository

import ru.mirea.dvinokurov.queens.StateColor
import ru.mirea.dvinokurov.queens.AgentState
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.random.Random

/**
 * Реализация базы знаний на SQLite: таблица [states] с ключом (board_size, col, row),
 * поля [cost], [color]. Кэш в памяти для текущего размера доски.
 */
class SQLiteKnowledgeBase(dbPath: Path = defaultDbPath()) : KnowledgeBase {

    private val jdbcUrl = "jdbc:sqlite:${dbPath.toAbsolutePath()}"

    /** Кэш: индекс row * n + col для текущего [cachedBoardSize]. */
    private var cachedBoardSize: Int = -1
    private var cache: Array<AgentState> = emptyArray()

    init {
        Files.createDirectories(dbPath.parent)
        initSchema()
    }

    private fun initSchema() {
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.createStatement().use { st ->
                st.execute(
                    """
                    CREATE TABLE IF NOT EXISTS states (
                        board_size INTEGER NOT NULL,
                        col INTEGER NOT NULL,
                        row INTEGER NOT NULL,
                        cost INTEGER NOT NULL,
                        color TEXT NOT NULL,
                        PRIMARY KEY (board_size, col, row)
                    )
                    """.trimIndent(),
                )
            }
        }
    }

    override fun ensureBoardSize(n: Int) {
        if (n <= 0) {
            cachedBoardSize = -1
            cache = emptyArray()
            return
        }
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.autoCommit = false
            try {
                val insert =
                    conn.prepareStatement(
                        """
                        INSERT OR IGNORE INTO states (board_size, col, row, cost, color)
                        VALUES (?, ?, ?, ?, ?)
                        """.trimIndent(),
                    )
                for (col in 0 until n) {
                    for (row in 0 until n) {
                        insert.setInt(1, n)
                        insert.setInt(2, col)
                        insert.setInt(3, row)
                        insert.setInt(4, Random.Default.nextInt(1, 11))
                        insert.setString(5, randomColor().name)
                        insert.executeUpdate()
                    }
                }
                insert.close()
                conn.commit()
            } catch (e: SQLException) {
                conn.rollback()
                throw e
            }
        }
        reloadCache(n)
    }

    private fun reloadCache(n: Int) {
        val arr = Array(n * n) { AgentState(1, StateColor.RED) }
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement(
                """
                SELECT col, row, cost, color FROM states WHERE board_size = ?
                ORDER BY col, row
                """.trimIndent(),
            ).use { ps ->
                ps.setInt(1, n)
                ps.executeQuery().use { rs ->
                    while (rs.next()) {
                        val col = rs.getInt("col")
                        val row = rs.getInt("row")
                        val cost = rs.getInt("cost")
                        val color = StateColor.valueOf(rs.getString("color"))
                        arr[row * n + col] = AgentState(cost, color)
                    }
                }
            }
        }
        cachedBoardSize = n
        cache = arr
    }

    override fun getAgentState(n: Int, row: Int, col: Int): AgentState {
        require(n == cachedBoardSize && n > 0) { "Вызовите ensureBoardSize($n) перед чтением состояния." }
        return cache[row * n + col]
    }

    override fun setAgentState(n: Int, row: Int, col: Int, state: AgentState) {
        require(n == cachedBoardSize) { "Размер доски не совпадает с кэшем." }
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement(
                """
                UPDATE states SET cost = ?, color = ?
                WHERE board_size = ? AND col = ? AND row = ?
                """.trimIndent(),
            ).use { ps ->
                ps.setInt(1, state.cost)
                ps.setString(2, state.color.name)
                ps.setInt(3, n)
                ps.setInt(4, col)
                ps.setInt(5, row)
                ps.executeUpdate()
            }
        }
        cache[row * n + col] = state
    }

    override fun randomizeCostsForBoard(n: Int) {
        require(n == cachedBoardSize) { "Сначала задайте размер доски." }
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement(
                """
                UPDATE states SET cost = ? WHERE board_size = ? AND col = ? AND row = ?
                """.trimIndent(),
            ).use { ps ->
                for (col in 0 until n) {
                    for (row in 0 until n) {
                        val cost = Random.Default.nextInt(1, 11)
                        ps.setInt(1, cost)
                        ps.setInt(2, n)
                        ps.setInt(3, col)
                        ps.setInt(4, row)
                        ps.executeUpdate()
                        val old = cache[row * n + col]
                        cache[row * n + col] = AgentState(cost, old.color)
                    }
                }
            }
        }
    }

    override fun randomizeColorsForBoard(n: Int) {
        require(n == cachedBoardSize) { "Сначала задайте размер доски." }
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement(
                """
                UPDATE states SET color = ? WHERE board_size = ? AND col = ? AND row = ?
                """.trimIndent(),
            ).use { ps ->
                for (col in 0 until n) {
                    for (row in 0 until n) {
                        val color = randomColor()
                        ps.setString(1, color.name)
                        ps.setInt(2, n)
                        ps.setInt(3, col)
                        ps.setInt(4, row)
                        ps.executeUpdate()
                        val old = cache[row * n + col]
                        cache[row * n + col] = AgentState(old.cost, color)
                    }
                }
            }
        }
    }

    private companion object {
        fun randomColor(): StateColor =
            when (Random.Default.nextInt(2)) {
                0 -> StateColor.RED
                else -> StateColor.BLUE
            }

        fun defaultDbPath(): Path {
            val dir = Path.of(System.getProperty("user.home"), ".queensproject")
            return dir.resolve("knowledge.db")
        }
    }
}