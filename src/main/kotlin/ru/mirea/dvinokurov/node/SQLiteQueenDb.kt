package ru.mirea.dvinokurov.node

import ru.mirea.dvinokurov.queens.AgentState
import ru.mirea.dvinokurov.queens.StateColor
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.random.Random

class SQLiteQueenDb(private val dbPath: Path) {
    private val jdbcUrl = "jdbc:sqlite:${dbPath.toAbsolutePath()}"

    init {
        Files.createDirectories(dbPath.parent)
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.createStatement().use { st ->
                st.execute(
                    """
                    CREATE TABLE IF NOT EXISTS states (
                        row_idx INTEGER PRIMARY KEY,
                        cost INTEGER NOT NULL,
                        color TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                st.execute(
                    """
                    CREATE TABLE IF NOT EXISTS meta (
                        k TEXT PRIMARY KEY,
                        v INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                st.execute("INSERT OR IGNORE INTO meta(k, v) VALUES ('current_row', 0)")
            }
        }
    }

    fun ensureRows(rows: Int) {
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.autoCommit = false
            conn.prepareStatement(
                """
                INSERT OR IGNORE INTO states(row_idx, cost, color) VALUES (?, ?, ?)
                """.trimIndent(),
            ).use { ps ->
                for (r in 0 until rows) {
                    ps.setInt(1, r)
                    ps.setInt(2, Random.nextInt(1, 11))
                    ps.setString(3, randomColor().name)
                    ps.executeUpdate()
                }
            }
            conn.prepareStatement("DELETE FROM states WHERE row_idx >= ?").use { ps ->
                ps.setInt(1, rows)
                ps.executeUpdate()
            }
            conn.commit()
        }
    }

    fun getState(row: Int): AgentState =
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement("SELECT cost, color FROM states WHERE row_idx = ?").use { ps ->
                ps.setInt(1, row)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) return@use AgentState(1, StateColor.RED)
                    AgentState(rs.getInt("cost"), StateColor.valueOf(rs.getString("color")))
                }
            }
        }

    fun setState(row: Int, state: AgentState) {
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement(
                """
                INSERT INTO states(row_idx, cost, color) VALUES (?, ?, ?)
                ON CONFLICT(row_idx) DO UPDATE SET cost = excluded.cost, color = excluded.color
                """.trimIndent(),
            ).use { ps ->
                ps.setInt(1, row)
                ps.setInt(2, state.cost)
                ps.setString(3, state.color.name)
                ps.executeUpdate()
            }
        }
    }

    fun getCurrentRow(): Int =
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement("SELECT v FROM meta WHERE k = 'current_row'").use { ps ->
                ps.executeQuery().use { rs -> if (rs.next()) rs.getInt("v") else 0 }
            }
        }

    fun setCurrentRow(row: Int) {
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement(
                "INSERT INTO meta(k, v) VALUES ('current_row', ?) ON CONFLICT(k) DO UPDATE SET v = excluded.v",
            ).use { ps ->
                ps.setInt(1, row)
                ps.executeUpdate()
            }
        }
    }

    fun rowCount(): Int =
        DriverManager.getConnection(jdbcUrl).use { conn ->
            conn.prepareStatement("SELECT COUNT(*) AS c FROM states").use { ps ->
                ps.executeQuery().use { rs -> if (rs.next()) rs.getInt("c") else 0 }
            }
        }

    fun randomizeCosts() {
        val count = rowCount()
        for (r in 0 until count) {
            val st = getState(r)
            setState(r, st.copy(cost = Random.nextInt(1, 11)))
        }
    }

    fun randomizeColors() {
        val count = rowCount()
        for (r in 0 until count) {
            val st = getState(r)
            setState(r, st.copy(color = randomColor()))
        }
    }

    fun fillColor(color: StateColor) {
        val count = rowCount()
        for (r in 0 until count) {
            val st = getState(r)
            setState(r, st.copy(color = color))
        }
    }

    private fun randomColor(): StateColor =
        if (Random.nextBoolean()) StateColor.RED else StateColor.BLUE
}
