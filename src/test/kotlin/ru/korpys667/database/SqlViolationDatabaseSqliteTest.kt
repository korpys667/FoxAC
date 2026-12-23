/*
 * This file is part of FoxAC - https://github.com/korpys667/FoxAC
 * Copyright 2026 korpys667, Harmovskiy, Licensed under GPLv3.
 *
 * FoxAC is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * FoxAC is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package ru.korpys667.database

import io.mockk.mockk
import java.nio.file.Files
import java.sql.DriverManager
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.jetbrains.exposed.v1.jdbc.Database
import org.junit.jupiter.api.Test
import ru.korpys667.config.ConfigManager
import ru.korpys667.monitor.core.MonitorChatStyle
import ru.korpys667.monitor.core.MonitorMode
import ru.korpys667.monitor.core.MonitorNameMode
import ru.korpys667.monitor.core.MonitorOutputKind
import ru.korpys667.monitor.core.MonitorSettings
import ru.korpys667.monitor.core.MonitorTheme

class SqlViolationDatabaseSqliteTest {

  @Test
  fun `reads sqlite violations through sqlite-compatible instant decoding`() {
    val databaseFile = Files.createTempFile("foxac-sqlite-violations-", ".db").toFile()
    databaseFile.deleteOnExit()
    val jdbcUrl = "jdbc:sqlite:${databaseFile.absolutePath}"
    initSchema(jdbcUrl)

    val createdAt = 1_766_344_566_889L
    val createdAtInstantText =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
        .format(Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()).toLocalDateTime())
    val playerId = UUID.fromString("00000000-0000-0000-0000-000000000001")
    DriverManager.getConnection(jdbcUrl).use { connection ->
      connection
        .prepareStatement(
          """
          INSERT INTO violations(server, uuid, player_name, check_name, verbose, vl, created_at, created_at_instant)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?)
          """
            .trimIndent()
        )
        .use { statement ->
          statement.setString(1, "test")
          statement.setString(2, playerId.toString())
          statement.setString(3, "PlayerOne")
          statement.setString(4, "Aim")
          statement.setString(5, "legacy")
          statement.setInt(6, 12)
          statement.setLong(7, createdAt)
          statement.setString(8, createdAtInstantText)
          statement.executeUpdate()
        }
    }

    val configManager = mockk<ConfigManager>(relaxed = true)
    val database = Database.connect(jdbcUrl, driver = "org.sqlite.JDBC")
    val violationDatabase = SqlViolationDatabase(configManager, database)

    val playerViolations = violationDatabase.getViolations(playerId, page = 1, limit = 10)
    val recentViolations =
      violationDatabase.getViolations(page = 1, limit = 10, since = createdAt - 1)

    assertEquals(1, playerViolations.size)
    assertEquals(1, recentViolations.size)
    assertEquals(Instant.ofEpochMilli(createdAt), playerViolations.single().createdAt)
    assertEquals(1, violationDatabase.getLogCount(since = createdAt - 1))
    assertEquals(1, violationDatabase.getUniqueViolatorsSince(createdAt - 1))
  }

  @Test
  fun `stores punishments and monitor settings on fresh sqlite`() {
    val databaseFile = Files.createTempFile("foxac-sqlite-runtime-", ".db").toFile()
    databaseFile.deleteOnExit()
    val jdbcUrl = "jdbc:sqlite:${databaseFile.absolutePath}"
    initSchema(jdbcUrl)

    val configManager = mockk<ConfigManager>(relaxed = true)
    val database = Database.connect(jdbcUrl, driver = "org.sqlite.JDBC")
    val violationDatabase = SqlViolationDatabase(configManager, database)
    val playerId = UUID.randomUUID()
    val settings =
      MonitorSettings(
        mode = MonitorMode.COMPACT,
        theme = MonitorTheme.CALM,
        showPing = true,
        showDmg = false,
        showTrend = true,
        showCollect = true,
        showInference = true,
        showName = MonitorNameMode.AUTO,
      )

    assertEquals(1, violationDatabase.incrementViolationLevel(playerId, "default"))
    assertEquals(2, violationDatabase.incrementViolationLevel(playerId, "default"))
    assertEquals(2, violationDatabase.getViolationLevel(playerId, "default"))

    violationDatabase.saveMonitorSettings(playerId, settings)
    assertEquals(settings, violationDatabase.loadMonitorSettings(playerId))

    violationDatabase.resetViolationLevel(playerId, "default")
    assertEquals(0, violationDatabase.getViolationLevel(playerId, "default"))
    assertNotNull(violationDatabase.loadMonitorSettings(playerId))
  }

  @Test
  fun `monitor output and chat style round-trip`() {
    val databaseFile = Files.createTempFile("foxac-sqlite-output-", ".db").toFile()
    databaseFile.deleteOnExit()
    val jdbcUrl = "jdbc:sqlite:${databaseFile.absolutePath}"
    initSchema(jdbcUrl)
    val database = Database.connect(jdbcUrl, driver = "org.sqlite.JDBC")
    val violationDatabase = SqlViolationDatabase(mockk(relaxed = true), database)
    val playerId = UUID.randomUUID()
    val settings =
      MonitorSettings(
        mode = MonitorMode.FULL,
        theme = MonitorTheme.VIVID,
        showPing = false,
        showDmg = true,
        showTrend = false,
        showName = MonitorNameMode.ALWAYS,
        outputs = setOf(MonitorOutputKind.BOSSBAR),
        chatStyle = MonitorChatStyle.LIVE,
      )

    violationDatabase.saveMonitorSettings(playerId, settings)

    val loaded = violationDatabase.loadMonitorSettings(playerId)
    assertEquals(setOf(MonitorOutputKind.BOSSBAR), loaded?.outputs)
    assertEquals(MonitorChatStyle.LIVE, loaded?.chatStyle)
    assertEquals(settings, loaded)
  }

  @Test
  fun `rows written before the output columns existed load as action bar`() {
    val databaseFile = Files.createTempFile("foxac-sqlite-legacy-row-", ".db").toFile()
    databaseFile.deleteOnExit()
    val jdbcUrl = "jdbc:sqlite:${databaseFile.absolutePath}"
    initSchema(jdbcUrl)
    val playerId = UUID.randomUUID()
    DriverManager.getConnection(jdbcUrl).use { connection ->
      connection.createStatement().use { statement ->
        // Simulates a row written by an old plugin version: no output kinds were stored back then,
        // and the chat style defaulted to LIVE.
        statement.executeUpdate(
          "INSERT INTO monitor_settings (uuid, mode, theme, show_ping, show_dmg, show_trend, " +
            "show_name, output_kind, chat_style) " +
            "VALUES ('$playerId', 'COMPACT', 'CALM', 1, 1, 1, 'AUTO', '', 'LIVE')"
        )
      }
    }
    val database = Database.connect(jdbcUrl, driver = "org.sqlite.JDBC")

    val loaded = SqlViolationDatabase(mockk(relaxed = true), database).loadMonitorSettings(playerId)

    assertEquals(setOf(MonitorOutputKind.ACTIONBAR), loaded?.outputs)
    assertEquals(MonitorChatStyle.LIVE, loaded?.chatStyle)
  }

  @Test
  fun `the mitigation log is ordered by when the episode ended, not when it began`() {
    val databaseFile = Files.createTempFile("foxac-sqlite-mitigation-log-", ".db").toFile()
    databaseFile.deleteOnExit()
    val jdbcUrl = "jdbc:sqlite:${databaseFile.absolutePath}"
    initSchema(jdbcUrl)
    val database = Database.connect(jdbcUrl, driver = "org.sqlite.JDBC")
    val violationDatabase = SqlViolationDatabase(mockk(relaxed = true), database)
    val hunted = UUID.randomUUID()
    val other = UUID.randomUUID()

    violationDatabase.recordMitigation(
      hunted,
      entry("PlayerOne", "blatant", "high", 39.9, startedAt = 1_000L, endedAt = 9_000L),
    )
    violationDatabase.recordMitigation(
      hunted,
      entry("PlayerOne", "strong", "mid", 22.4, startedAt = 4_000L, endedAt = 5_000L),
    )
    violationDatabase.recordMitigation(
      other,
      entry("PlayerTwo", "sustained", "mid", 16.1, startedAt = 6_000L, endedAt = 7_000L),
    )

    val mine = violationDatabase.getMitigationLog(hunted, limit = 10)
    assertEquals(
      listOf("blatant", "strong"),
      mine.map { it.rule },
      "blatant started first but ended last, so it must lead the log",
    )
    assertEquals(39.9, mine.first().score)
    assertEquals(1_000L, mine.first().startedAt)

    val everyone = violationDatabase.getMitigationLog(limit = 10)
    assertEquals(listOf("blatant", "sustained", "strong"), everyone.map { it.rule })
    assertEquals("PlayerTwo", everyone[1].playerName)
    assertEquals(1, violationDatabase.getMitigationLog(hunted, limit = 1).size)
  }

  @Test
  fun `the ai snapshot survives a round trip and stays absent until it is written`() {
    val databaseFile = Files.createTempFile("foxac-sqlite-ai-snapshot-", ".db").toFile()
    databaseFile.deleteOnExit()
    val jdbcUrl = "jdbc:sqlite:${databaseFile.absolutePath}"
    initSchema(jdbcUrl)
    val database = Database.connect(jdbcUrl, driver = "org.sqlite.JDBC")
    val violationDatabase = SqlViolationDatabase(mockk(relaxed = true), database)
    val playerId = UUID.randomUUID()

    assertEquals(null, violationDatabase.loadAiSnapshot(playerId), "nothing was written yet")

    violationDatabase.saveAiSnapshot(
      playerId,
      AiSnapshot(
        highWindows = 41L,
        windows = 900L,
        low = 500L,
        middle = 300L,
        high = 100L,
        savedAt = 1_786_000_000_000L,
      ),
    )

    val loaded = assertNotNull(violationDatabase.loadAiSnapshot(playerId))
    assertEquals(41L, loaded.highWindows)
    assertEquals(900L, loaded.windows)
    assertEquals(listOf(500L, 300L, 100L), listOf(loaded.low, loaded.middle, loaded.high))
    assertEquals(1_786_000_000_000L, loaded.savedAt)

    violationDatabase.saveAiSnapshot(playerId, loaded.copy(windows = 950L))
    assertEquals(950L, violationDatabase.loadAiSnapshot(playerId)?.windows, "a second save updates")
  }

  @Test
  fun `ai predictions round-trip newest first and prune by age`() {
    val databaseFile = Files.createTempFile("foxac-sqlite-predictions-", ".db").toFile()
    databaseFile.deleteOnExit()
    val jdbcUrl = "jdbc:sqlite:${databaseFile.absolutePath}"
    initSchema(jdbcUrl)
    val database = Database.connect(jdbcUrl, driver = "org.sqlite.JDBC")
    val violationDatabase = SqlViolationDatabase(mockk(relaxed = true), database)
    val playerId = UUID.randomUUID()
    val other = UUID.randomUUID()

    violationDatabase.logAiPrediction(playerId, 0.12, 1_000L)
    violationDatabase.logAiPrediction(playerId, 0.87, 2_000L)
    violationDatabase.logAiPrediction(playerId, 0.50, 3_000L)
    violationDatabase.logAiPrediction(other, 0.99, 4_000L)

    val mine = violationDatabase.getAiPredictions(playerId, limit = 2)
    assertEquals(listOf(0.50, 0.87), mine.map { it.probability }, "newest first, limited")
    assertEquals(Instant.ofEpochMilli(3_000L), mine.first().createdAt)
    assertEquals(1, violationDatabase.getAiPredictions(other, limit = 10).size)

    assertEquals(2, violationDatabase.pruneAiPredictions(before = 2_500L))
    assertEquals(
      listOf(0.50),
      violationDatabase.getAiPredictions(playerId, limit = 10).map { it.probability },
    )
    assertEquals(1, violationDatabase.getAiPredictions(other, limit = 10).size)
  }

  @Suppress("LongParameterList")
  private fun entry(
    name: String,
    rule: String,
    tier: String,
    score: Double,
    startedAt: Long,
    endedAt: Long,
  ) =
    MitigationLogEntry(
      serverName = "test",
      playerName = name,
      rule = rule,
      tier = tier,
      score = score,
      startedAt = startedAt,
      endedAt = endedAt,
    )

  @Suppress("LongMethod")
  private fun initSchema(jdbcUrl: String) {
    SqlViolationDatabase.createMissingTables(Database.connect(jdbcUrl, driver = "org.sqlite.JDBC"))
  }
}
