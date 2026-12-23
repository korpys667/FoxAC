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
package ru.korpys667.api.event

import java.util.UUID
import kotlinx.collections.immutable.ImmutableList

/**
 * Fired when a punish group actions set is selected for a player.
 *
 * This event is dispatched on the calling thread.
 */
data class PunishmentTriggeredEvent(
  val playerId: UUID,
  val playerName: String,
  val checkName: String,
  val groupName: String,
  val violationLevel: Int,
  val actions: ImmutableList<String>,
  val debug: String,
  val labels: Set<String> = emptySet(),
  override var cancelled: Boolean = false,
) : FoxACCancellableEvent
