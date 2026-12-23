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
import io.mockk.verify
import io.mockk.verifyOrder
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.entity.Player
import ru.korpys667.platform.scheduler.TaskHandle
import ru.korpys667.scheduler.SchedulerService

class PunishmentAnimationTest {
  @Test
  fun `one show per player and the timeout always releases it`() = runBlocking {
    val timeoutTasks = mutableListOf<Runnable>()
    val timeoutHandle = mockk<TaskHandle>(relaxed = true)
    val scheduler =
      mockk<SchedulerService>(relaxed = true) {
        every { runTimer(any<Player>(), any(), any<Long>(), any<Long>()) } returns
          mockk(relaxed = true)
        every { runLater(capture(timeoutTasks), any<Long>()) } returns timeoutHandle
      }
    val player =
      mockk<Player>(relaxed = true) {
        every { uniqueId } returns UUID.randomUUID()
      }
    val animation = PunishmentAnimation(scheduler)

    assertTrue(animation.play(player))
    assertTrue(animation.isPlaying(player))
    assertFalse(animation.play(player), "a second show must not start for the same player")

    // The entity task never runs (the player left on Folia); the timeout has to end the show.
    timeoutTasks.single().run()

    withTimeout(THOUSAND_MILLIS) { animation.awaitFinished(player) }
    assertFalse(animation.isPlaying(player))
    verify { timeoutHandle.cancel() }
  }

  @Test
  fun `every animation type can start and blocks another show for the same player`() = runBlocking {
    val timeoutTasks = mutableListOf<Runnable>()
    val scheduler =
      mockk<SchedulerService>(relaxed = true) {
        every { runTimer(any<Player>(), any(), any<Long>(), any<Long>()) } returns
          mockk(relaxed = true)
        every { runLater(capture(timeoutTasks), any<Long>()) } returns mockk(relaxed = true)
      }
    val animation = PunishmentAnimation(scheduler)

    for (type in PunishmentAnimationType.entries) {
      val player =
        mockk<Player>(relaxed = true) {
          every { uniqueId } returns UUID.randomUUID()
        }
      assertTrue(animation.play(player, type), "$type must start")
      assertTrue(animation.isPlaying(player))
      assertFalse(animation.play(player), "a second show must not start for the same player")

      timeoutTasks.removeAt(timeoutTasks.lastIndex).run()
      withTimeout(THOUSAND_MILLIS) { animation.awaitFinished(player) }
      assertFalse(animation.isPlaying(player))
    }
  }

  @Test
  fun `the show enables flight while running and restores the previous state`() = runBlocking {
    val timerTasks = mutableListOf<Runnable>()
    val timeoutTasks = mutableListOf<Runnable>()
    val scheduler =
      mockk<SchedulerService>(relaxed = true) {
        every { runTimer(any<Player>(), capture(timerTasks), any<Long>(), any<Long>()) } returns
          mockk(relaxed = true)
        every { runLater(capture(timeoutTasks), any<Long>()) } returns mockk(relaxed = true)
      }
    val mockWorld = mockk<World>(relaxed = true)
    val player =
      mockk<Player>(relaxed = true) {
        every { uniqueId } returns UUID.randomUUID()
        every { location } returns Location(mockWorld, 0.0, 64.0, 0.0)
        every { world } returns mockWorld
        every { allowFlight } returns false
        every { isFlying } returns false
        every { isOnline } returns true
        every { isDead } returns false
      }
    val animation = PunishmentAnimation(scheduler)

    assertTrue(animation.play(player, PunishmentAnimationType.PHOENIX))
    timerTasks.single().run()

    verify(exactly = 1) { player.setAllowFlight(true) }
    verify(exactly = 1) { player.setFlying(true) }
    verify(exactly = 1) { player.setGravity(false) }

    timeoutTasks.single().run()

    verify(exactly = 1) { player.setFlying(false) }
    verify(exactly = 1) { player.setAllowFlight(false) }
    verify(exactly = 1) { player.setGravity(true) }
    // The client must end on the real state: flight off before the last abilities packet.
    verifyOrder {
      player.setAllowFlight(false)
      player.setFlying(false)
    }
  }

  @Test
  fun `a show that ends while the player is dead still restores flight and gravity`() =
    runBlocking {
      val timerTasks = mutableListOf<Runnable>()
      val timeoutTasks = mutableListOf<Runnable>()
      val scheduler =
        mockk<SchedulerService>(relaxed = true) {
          every { runTimer(any<Player>(), capture(timerTasks), any<Long>(), any<Long>()) } returns
            mockk(relaxed = true)
          every { runLater(capture(timeoutTasks), any<Long>()) } returns mockk(relaxed = true)
        }
      var dead = false
      val mockWorld = mockk<World>(relaxed = true)
      val player =
        mockk<Player>(relaxed = true) {
          every { uniqueId } returns UUID.randomUUID()
          every { location } returns Location(mockWorld, 0.0, 64.0, 0.0)
          every { world } returns mockWorld
          every { allowFlight } returns false
          every { isFlying } returns false
          every { isOnline } returns true
          every { isDead } answers { dead }
        }
      val animation = PunishmentAnimation(scheduler)

      assertTrue(animation.play(player, PunishmentAnimationType.PHOENIX))
      timerTasks.single().run()
      dead = true
      timeoutTasks.single().run()

      verify(exactly = 1) { player.setFlying(false) }
      verify(exactly = 1) { player.setAllowFlight(false) }
      verify(exactly = 1) { player.setGravity(true) }
      withTimeout(THOUSAND_MILLIS) { animation.awaitFinished(player) }
      assertFalse(animation.isPlaying(player))
    }

  private companion object {
    private const val THOUSAND_MILLIS = 1000L
  }
}
