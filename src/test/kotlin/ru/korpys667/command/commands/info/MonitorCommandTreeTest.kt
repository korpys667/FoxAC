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
package ru.korpys667.command.commands.info

import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.incendo.cloud.CommandManager
import org.incendo.cloud.execution.ExecutionCoordinator
import org.incendo.cloud.internal.CommandRegistrationHandler
import ru.korpys667.monitor.core.MonitorSettingsService
import ru.korpys667.monitor.hud.MonitorHudService
import ru.korpys667.monitor.hud.MonitorOutputRegistry
import ru.korpys667.sender.Sender

class MonitorCommandTreeTest {
  private class TestManager :
    CommandManager<Sender>(
      ExecutionCoordinator.simpleCoordinator(),
      CommandRegistrationHandler.nullCommandRegistrationHandler(),
    ) {
    override fun hasPermission(sender: Sender, permission: String): Boolean = true
  }

  private fun registerAll(): TestManager {
    val manager = TestManager()
    MonitorCommand(mockk(relaxed = true), mockk(relaxed = true), mockk(relaxed = true))
      .register(manager)
    MonitorSettingsCommand(
        mockk<MonitorSettingsService>(relaxed = true),
        mockk<MonitorHudService>(relaxed = true),
        mockk<MonitorOutputRegistry>(relaxed = true),
        mockk(relaxed = true),
        mockk(relaxed = true),
      )
      .register(manager)
    MonitorInfoCommand(
        mockk<MonitorSettingsService>(relaxed = true),
        mockk<MonitorHudService>(relaxed = true),
        mockk<MonitorOutputRegistry>(relaxed = true),
      )
      .register(manager)
    return manager
  }

  private fun chains(manager: TestManager): List<String> =
    manager.commands().map { command ->
      command.components().joinToString(" ") { component -> component.name() }
    }

  @Test
  fun `every monitor command registers without a duplicate chain`() {
    val registered = chains(registerAll())

    assertTrue(registered.isNotEmpty())
    assertEquals(registered.size, registered.toSet().size, "two commands claim the same chain")
  }

  @Test
  fun `the whole documented command surface is present`() {
    val registered = chains(registerAll()).toSet()

    val expected =
      listOf(
        "foxac monitor",
        "foxac monitor target",
        "foxac monitor add target",
        "foxac monitor remove target",
        "foxac monitor clear",
        "foxac monitor auto",
        "foxac monitor all",
        "foxac monitor suspicious",
        "foxac monitor manual",
        "foxac monitor stop",
        "foxac monitor list",
        "foxac monitor reset",
        "foxac monitor settings",
        "foxac monitor help",
        "foxac monitor output",
        "foxac monitor output output",
        "foxac monitor output add output",
        "foxac monitor output remove output",
        "foxac monitor set output output",
        "foxac monitor set chat style",
        "foxac monitor mode mode",
        "foxac monitor set mode mode",
        "foxac monitor theme theme",
        "foxac monitor set theme theme",
        "foxac monitor name mode",
        "foxac monitor set name mode",
        "foxac monitor ping state",
        "foxac monitor set ping state",
        "foxac monitor dmg state",
        "foxac monitor set dmg state",
        "foxac monitor trend state",
        "foxac monitor set trend state",
        "foxac prob",
        "foxac prob target",
      )

    assertTrue(
      expected.all { it in registered },
      "missing: ${expected.filterNot { it in registered }}",
    )
  }
}
