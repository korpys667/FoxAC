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
package ru.korpys667.punishment

import io.mockk.every
import io.mockk.mockk
import java.util.UUID
import java.util.logging.Logger
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import net.kyori.adventure.platform.bukkit.BukkitAudiences
import ru.korpys667.FoxAC
import ru.korpys667.checks.ICheck
import ru.korpys667.checks.impl.ai.AiCheck
import ru.korpys667.config.ConfigManager
import ru.korpys667.config.LocaleManager
import ru.korpys667.coroutines.FoxACCoroutines
import ru.korpys667.database.DatabaseManager
import ru.korpys667.mitigation.MitigationState
import ru.korpys667.player.FoxACPlayer
import ru.korpys667.scheduler.SchedulerService
import ru.korpys667.telemetry.DetectionReporter
import ru.korpys667.utils.MessageUtil

class FlagSnapshotTest {

  @BeforeTest
  fun setUp() {
    MessageUtil.init(
      mockk<LocaleManager>(relaxed = true),
      mockk<BukkitAudiences>(relaxed = true),
      Logger.getLogger("test"),
    )
  }

  @Test
  fun `the buffer is read before handleFlag returns, not on the coroutine`() {
    var reads = 0
    val aiCheck =
      mockk<AiCheck>(relaxed = true) {
        every { buffer } answers
          {
            reads++
            62.4
          }
      }

    val pending = mutableListOf<Runnable>()
    val scheduler =
      mockk<SchedulerService>(relaxed = true) {
        every { runAsync(any<Runnable>()) } answers
          {
            pending += firstArg<Runnable>()
            mockk(relaxed = true)
          }
      }

    val foxacPlayer =
      mockk<FoxACPlayer>(relaxed = true) {
        every { mitigation } returns MitigationState()
        every { uuid } returns UUID.randomUUID()
        every { checkManager.getCheck(AiCheck::class.java) } returns aiCheck
        every { exemptManager.isExempt(any()) } returns false
        every { exemptManager.isDisabled(any()) } returns false
      }

    val manager =
      PunishmentManager(
        foxacPlayer = foxacPlayer,
        plugin = mockk<FoxAC>(relaxed = true),
        configManager = mockk<ConfigManager>(relaxed = true),
        databaseManager = mockk<DatabaseManager>(relaxed = true),
        alertManager = mockk(relaxed = true),
        adventure = mockk(relaxed = true),
        scheduler = scheduler,
        coroutines = FoxACCoroutines(scheduler, Logger.getLogger("test")),
        detectionReporter = mockk<DetectionReporter>(relaxed = true),
        animation = mockk(relaxed = true),
      )

    manager.handleFlag(mockk<ICheck>(relaxed = true), emptySet(), "debug")

    assertTrue(
      reads > 0,
      "handleFlag returned without reading the buffer, so the snapshot is taken later - by then " +
        "AiCheck has already reset it and the violation row stores the reset value",
    )
    assertTrue(pending.isEmpty() || reads > 0, "nothing else can explain the read")
  }

  @Test
  fun `flags are ignored while a punishment show is running`() {
    val pending = mutableListOf<Runnable>()
    val scheduler =
      mockk<SchedulerService>(relaxed = true) {
        every { runAsync(any<Runnable>()) } answers
          {
            pending += firstArg<Runnable>()
            mockk(relaxed = true)
          }
      }

    val foxacPlayer =
      mockk<FoxACPlayer>(relaxed = true) {
        every { mitigation } returns MitigationState()
        every { uuid } returns UUID.randomUUID()
        every { checkManager.getCheck(AiCheck::class.java) } returns mockk(relaxed = true)
        every { exemptManager.isExempt(any()) } returns false
        every { exemptManager.isDisabled(any()) } returns false
      }

    val animation =
      mockk<PunishmentAnimation>(relaxed = true) {
        every { isPlaying(any()) } returns true
      }

    val manager =
      PunishmentManager(
        foxacPlayer = foxacPlayer,
        plugin = mockk<FoxAC>(relaxed = true),
        configManager = mockk<ConfigManager>(relaxed = true),
        databaseManager = mockk<DatabaseManager>(relaxed = true),
        alertManager = mockk(relaxed = true),
        adventure = mockk(relaxed = true),
        scheduler = scheduler,
        coroutines = FoxACCoroutines(scheduler, Logger.getLogger("test")),
        detectionReporter = mockk<DetectionReporter>(relaxed = true),
        animation = animation,
      )

    manager.handleFlag(mockk<ICheck>(relaxed = true), emptySet(), "debug")

    assertTrue(
      pending.isEmpty(),
      "a flag that arrives during a show must not queue another punishment chain",
    )
  }
}
