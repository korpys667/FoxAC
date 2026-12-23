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
package ru.korpys667.mitigation

import ru.korpys667.database.DatabaseManager
import ru.korpys667.database.StoredScore
import ru.korpys667.player.FoxACPlayer
import ru.korpys667.scheduler.SchedulerService

class MitigationScoreStore(
  private val databaseManager: DatabaseManager,
  private val scheduler: SchedulerService,
  private val settings: () -> MitigationSettings,
  private val clock: () -> Long = System::currentTimeMillis,
) {

  fun restoreOnLogin(foxacPlayer: FoxACPlayer) {
    val score = settings().score
    if (!score.persistEnabled) return

    scheduler.runAsync {
      val stored = databaseManager.database.loadMitigationScore(foxacPlayer.uuid) ?: return@runAsync
      if (!foxacPlayer.player.isOnline) return@runAsync

      val now = clock()
      val age = now - stored.updatedAt
      if (age < 0L || age > score.persistTtlMillis) return@runAsync

      val decayed = ScoreMath.decay(stored.score, age, score.halfLifeMillis)
      scheduler.runSync(foxacPlayer.player) {
        if (!foxacPlayer.player.isOnline) return@runSync
        foxacPlayer.mitigation.restore(decayed, now, score)
        foxacPlayer.mitigation.history = ScoreHistory(stored.sessions, stored.days, stored.lastDay)
      }
    }
  }

  fun save(foxacPlayer: FoxACPlayer) {
    if (!settings().score.persistEnabled) return

    val state = foxacPlayer.mitigation
    val seen = state.history
    if (state.score == 0.0 && seen == ScoreHistory.EMPTY) return

    databaseManager.database.saveMitigationScore(
      foxacPlayer.uuid,
      StoredScore(
        score = state.score,
        updatedAt = clock(),
        sessions = seen.sessions,
        days = seen.days,
        lastDay = seen.lastDay,
      ),
    )
  }
}
