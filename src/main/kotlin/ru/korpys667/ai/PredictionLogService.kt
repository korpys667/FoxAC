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
package ru.korpys667.ai

import ru.korpys667.api.event.AiPredictionEvent
import ru.korpys667.api.event.FoxACEventBus
import ru.korpys667.database.DatabaseManager
import ru.korpys667.scheduler.SchedulerService

/**
 * Stores every AI detection in the database so the history menu can list them all, not only the
 * ones that ended in a flag, and prunes the ones older than [RETENTION_HOURS] hours.
 */
class PredictionLogService(
  private val databaseManager: DatabaseManager,
  private val scheduler: SchedulerService,
  private val eventBus: FoxACEventBus,
) {
  fun start() {
    eventBus.subscribe(this, AiPredictionEvent::class.java) { event -> log(event) }
    scheduler.runTimerAsync(Runnable { prune() }, PRUNE_INITIAL_DELAY_MS, PRUNE_PERIOD_MS)
  }

  private fun log(event: AiPredictionEvent) {
    runCatching {
      databaseManager.database.logAiPrediction(
        event.playerId,
        event.shownProbability,
        System.currentTimeMillis(),
      )
    }
  }

  private fun prune() {
    val cutoff = System.currentTimeMillis() - RETENTION_MILLIS
    runCatching { databaseManager.database.pruneAiPredictions(cutoff) }
  }

  private companion object {
    private const val RETENTION_HOURS = 99L
    private const val MILLIS_PER_HOUR = 60L * 60L * 1000L
    private const val RETENTION_MILLIS = RETENTION_HOURS * MILLIS_PER_HOUR
    private const val PRUNE_INITIAL_DELAY_MS = 60_000L
    private const val PRUNE_PERIOD_MS = MILLIS_PER_HOUR
  }
}
