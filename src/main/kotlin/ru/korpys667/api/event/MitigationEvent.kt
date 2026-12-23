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
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package ru.korpys667.api.event

import java.util.UUID

data class MitigationEvent(
  val playerId: UUID,
  val playerName: String,
  val mitigationId: String,
  val tier: String,
  val score: Double,
  override var cancelled: Boolean = false,
) : FoxACCancellableEvent

data class MitigationRuleEvent(
  val playerId: UUID,
  val playerName: String,
  val fromRule: String,
  val toRule: String,
  val score: Double,
  val reason: String,
) : FoxACEvent
