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
package ru.korpys667.api.internal

import java.util.Optional
import java.util.UUID
import ru.korpys667.api.model.MonitorSnapshot
import ru.korpys667.api.service.MonitorApi
import ru.korpys667.monitor.core.MonitorSampler
import ru.korpys667.player.PlayerDataManager

class MonitorApiImpl(
  private val playerDataManager: PlayerDataManager,
  private val sampler: MonitorSampler,
) : MonitorApi {
  override fun getSnapshot(playerId: UUID): Optional<MonitorSnapshot> {
    val foxacPlayer = playerDataManager.getPlayer(playerId) ?: return Optional.empty()
    val sample = sampler.sample(foxacPlayer.player)
    if (!sample.aiActive) {
      return Optional.empty()
    }
    return Optional.of(
      MonitorSnapshot(
        sample.probability,
        sample.buffer,
        sample.rawPing,
        sample.damageMultiplier,
        sample.prob90,
      )
    )
  }
}
