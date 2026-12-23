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
package ru.korpys667.api

import ru.korpys667.api.event.FoxACEventBus
import ru.korpys667.api.service.AiApi
import ru.korpys667.api.service.CheckApi
import ru.korpys667.api.service.MonitorApi
import ru.korpys667.api.service.PunishmentApi

/**
 * Public API surface for FoxAC.
 *
 * Obtain an instance via [ru.korpys667.api.FoxACApiProvider.get].
 */
interface FoxACApi {
  /** AI-related data access and status. */
  fun ai(): AiApi

  /** Check metadata and per-player check listing. */
  fun checks(): CheckApi

  /** Violation and punishment accessors. */
  fun punishments(): PunishmentApi

  /** Current monitor snapshot data (probability/buffer/ping/dmg). */
  fun monitor(): MonitorApi

  /** FoxAC event bus for subscribing to internal events. */
  fun events(): FoxACEventBus
}
