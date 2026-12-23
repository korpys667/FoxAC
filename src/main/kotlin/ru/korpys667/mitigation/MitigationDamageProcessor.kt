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

import ru.korpys667.damage.DamageProcessor
import ru.korpys667.player.FoxACPlayer

class MitigationDamageProcessor : DamageProcessor {

  override fun reset(foxacPlayer: FoxACPlayer) {
    foxacPlayer.combat.damageMultiplier = 1.0
  }

  override fun applyProbability(foxacPlayer: FoxACPlayer, probability: Double) {
    refresh(foxacPlayer)
  }

  fun refresh(foxacPlayer: FoxACPlayer) {
    foxacPlayer.combat.damageMultiplier =
      foxacPlayer.mitigation.multiplierFor(MitigationSettings.MELEE)
  }
}
