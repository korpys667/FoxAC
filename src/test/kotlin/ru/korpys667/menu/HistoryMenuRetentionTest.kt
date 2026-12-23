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
package ru.korpys667.menu

import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import ru.korpys667.database.AiPrediction

class HistoryMenuRetentionTest {
  private val now = Instant.parse("2026-12-19T12:00:00Z")

  private fun prediction(hoursAgo: Long): AiPrediction =
    AiPrediction(0.5, now.minus(hoursAgo, ChronoUnit.HOURS))

  @Test
  fun `detections up to 99 hours old are kept`() {
    val kept = recentPredictions(listOf(prediction(1), prediction(98), prediction(99)), now)

    assertEquals(3, kept.size)
  }

  @Test
  fun `detections older than 99 hours are dropped`() {
    val dropped = recentPredictions(listOf(prediction(100), prediction(200)), now)

    assertEquals(0, dropped.size)
  }

  @Test
  fun `the first page holds the newest detections`() {
    val oldest = AiPrediction(0.1, now.minus(30, ChronoUnit.HOURS))
    val middle = AiPrediction(0.5, now.minus(20, ChronoUnit.HOURS))
    val newest = AiPrediction(0.9, now.minus(10, ChronoUnit.HOURS))

    val pages = historyPages(listOf(oldest, newest, middle))

    assertEquals(listOf(newest, middle, oldest), pages.flatten())
  }

  @Test
  fun `only one page per menu slot is kept`() {
    val many = (1..600L).map { index -> AiPrediction(0.5, now.minus(index, ChronoUnit.MINUTES)) }

    assertEquals(HISTORY_MENU_SLOTS, historyPages(many).size)
  }
}
