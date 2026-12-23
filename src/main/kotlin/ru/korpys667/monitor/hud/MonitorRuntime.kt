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
package ru.korpys667.monitor.hud

import ru.korpys667.FoxAC
import ru.korpys667.api.event.FoxACEventBus
import ru.korpys667.monitor.core.MonitorSettingsLifecycle
import ru.korpys667.monitor.core.MonitorSettingsService

class MonitorRuntime(
  private val plugin: FoxAC,
  private val settingsService: MonitorSettingsService,
  private val hudService: MonitorHudService,
  private val index: MonitorTargetIndex,
  private val liveChatListener: MonitorLiveChatListener,
  private val eventBus: FoxACEventBus,
) {
  fun enable() {
    plugin.server.pluginManager.registerEvents(MonitorSettingsLifecycle(settingsService), plugin)
    plugin.server.pluginManager.registerEvents(MonitorLifecycle(hudService, index), plugin)
    plugin.server.onlinePlayers.forEach { settingsService.prewarm(it.uniqueId) }
    liveChatListener.register(eventBus, plugin)
  }

  fun disable() {
    hudService.stopAll()
  }

  fun reload() {
    settingsService.reload()
    hudService.reload()
  }
}
