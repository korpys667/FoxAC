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

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.util.Vector
import ru.korpys667.platform.scheduler.TaskHandle
import ru.korpys667.scheduler.SchedulerService

/**
 * Runs the cinematic punishment shows selected by `/foxac punish <player> <animation>`.
 *
 * Every show takes the player's items out of the inventory and drops them for real, drives the
 * player through its particle choreography, and restores gravity, flight permissions and velocity
 * on the landing tick. Flight is enabled for the duration of the show so the server does not kick
 * the player with "Flying is not enabled on this server" while the show moves them through the air,
 * and it is always switched off again afterwards unless the player was allowed to fly before. A
 * timeout and a cleanup guard make sure a broken show can never leave the player floating or a
 * punishments.yml chain waiting.
 *
 * One show runs per player at a time. [play] returns false when one is already running, and
 * [awaitFinished] suspends until the running show is over, which is what lets punishments.yml chain
 * an animation with a kick or a ban.
 */
@Suppress("TooManyFunctions")
class PunishmentAnimation(private val scheduler: SchedulerService) {
  private val running = ConcurrentHashMap<UUID, Animation>()
  private val random = Random.Default

  fun isPlaying(player: Player): Boolean = running.containsKey(player.uniqueId)

  /** Starts the default show for [player], or returns false when one is already running. */
  fun play(player: Player): Boolean = play(player, PunishmentAnimationType.DEFAULT)

  /** Starts [type] for [player], or returns false when one is already running. */
  fun play(player: Player, type: PunishmentAnimationType): Boolean {
    val animation = begin(player, type) ?: return false
    animation.task =
      scheduler.runTimer(
        player,
        Runnable { tick(player, animation) },
        INITIAL_DELAY_TICKS,
        PERIOD_TICKS,
      )
    animation.timeout = scheduler.runLater(Runnable { abandon(animation) }, TIMEOUT_TICKS)
    return true
  }

  /** Suspends until the show running for [player] is over, if there is one. */
  suspend fun awaitFinished(player: Player) {
    running[player.uniqueId]?.completion?.await()
  }

  private fun begin(player: Player, type: PunishmentAnimationType): Animation? {
    val animation = Animation(player, createShow(type), CompletableDeferred())
    return if (running.putIfAbsent(player.uniqueId, animation) == null) animation else null
  }

  private fun createShow(type: PunishmentAnimationType): PunishmentShow =
    when (type) {
      PunishmentAnimationType.PHOENIX -> PhoenixShow()
      PunishmentAnimationType.VORTEX -> VortexShow()
      PunishmentAnimationType.TEMPEST -> TempestShow()
    }

  @Suppress("TooGenericExceptionCaught")
  private fun tick(player: Player, animation: Animation) {
    if (animation.completion.isCompleted) {
      return
    }
    if (!player.isOnline || player.isDead) {
      end(player, animation)
      return
    }

    val tick = animation.ticks++
    try {
      val stage = animation.stage ?: startShow(player, animation)
      if (animation.show.tick(stage, tick)) {
        end(player, animation)
      }
    } catch (e: Throwable) {
      // Never leave the player floating or the punishments.yml chain waiting on a broken show.
      try {
        end(player, animation)
      } catch (restoreFailure: Throwable) {
        e.addSuppressed(restoreFailure)
      }
      throw e
    }
  }

  private fun startShow(player: Player, animation: Animation): ShowStage {
    animation.hadAllowFlight = player.allowFlight
    animation.wasFlying = player.isFlying
    animation.started = true
    player.setAllowFlight(true)
    player.setFlying(true)
    player.setGravity(false)
    val stage =
      ShowStage(
        player = player,
        origin = player.location.clone(),
        random = random,
        fx = Fx(player.world),
        itemDropper = { scatterItem(player) },
        itemBurst = { burstRemainingItems(player) },
      )
    animation.stage = stage
    return stage
  }

  private fun end(player: Player, animation: Animation) {
    try {
      restore(player, animation)
    } finally {
      finish(animation)
    }
  }

  private fun restore(player: Player, animation: Animation) {
    if (animation.restored) {
      return
    }
    // Restore even when the player is dead: the death screen keeps the client flight state,
    // so skipping it here left respawned players flying with air friction.
    if (!animation.started || !player.isOnline) {
      animation.restored = true
      return
    }
    player.setGravity(true)
    player.fallDistance = 0.0f
    // Flight is only restored for players who were allowed to fly; everyone else always ends
    // grounded, otherwise one leaked flight state would be carried into every later show.
    player.setAllowFlight(animation.hadAllowFlight)
    player.setFlying(animation.hadAllowFlight && animation.wasFlying)
    player.velocity = Vector()
    // Marked last, so an exception above lets the caller's retry restore the rest.
    animation.restored = true
  }

  private fun scatterItem(player: Player) {
    val stack = takeItem(player) ?: return
    drop(player, stack)
    ShowEffects.itemBreak?.let { sound ->
      player.world.playSound(player.location, sound, ITEM_VOLUME, ITEM_PITCH)
    }
  }

  /** Drops the stack under the player with a small spread, so the loot piles up where they rose. */
  private fun drop(player: Player, stack: ItemStack) {
    val location = player.location.clone().add(0.0, DROP_HEIGHT_OFFSET, 0.0)
    val direction =
      Vector(
        random.nextDouble(-DROP_SPREAD, DROP_SPREAD),
        random.nextDouble(DROP_UP_MIN, DROP_UP_MAX),
        random.nextDouble(-DROP_SPREAD, DROP_SPREAD),
      )

    val item = player.world.dropItem(location, stack)
    item.pickupDelay = PICKUP_DELAY_TICKS
    item.isGlowing = true
    item.velocity = direction
  }

  private fun burstRemainingItems(player: Player) {
    generateSequence { takeItem(player) }.take(BURST_DROPS).forEach { stack -> drop(player, stack) }
  }

  /**
   * Takes one random non-empty stack out of the player's inventory, armor and offhand included. The
   * stack leaves the inventory only when it is about to be dropped, so a broken show can never
   * delete it.
   */
  private fun takeItem(player: Player): ItemStack? {
    val inventory = player.inventory
    val slots =
      inventory.contents.indices.filter { slot ->
        val stack = inventory.getItem(slot)
        stack != null && !stack.type.isAir
      }
    val slot = slots.randomOrNull(random)
    val stack = slot?.let { inventory.getItem(it) }
    if (slot != null && stack != null) {
      inventory.setItem(slot, null)
    }
    return stack
  }

  private fun abandon(animation: Animation) {
    if (animation.completion.isCompleted) {
      return
    }
    end(animation.player, animation)
  }

  private fun finish(animation: Animation) {
    animation.task?.cancel()
    animation.timeout?.cancel()
    animation.completion.complete(Unit)
    running.remove(animation.playerId, animation)
  }

  private class Animation(
    val player: Player,
    val show: PunishmentShow,
    val completion: CompletableDeferred<Unit>,
  ) {
    val playerId: UUID = player.uniqueId
    var ticks = 0
    var task: TaskHandle? = null
    var timeout: TaskHandle? = null
    var stage: ShowStage? = null
    var hadAllowFlight = false
    var wasFlying = false
    var started = false
    var restored = false
  }

  private companion object {
    private const val INITIAL_DELAY_TICKS = 1L
    private const val PERIOD_TICKS = 1L
    private const val TIMEOUT_TICKS = 300L

    private const val DROP_SPREAD = 0.12
    private const val DROP_UP_MIN = 0.05
    private const val DROP_UP_MAX = 0.2
    private const val DROP_HEIGHT_OFFSET = 0.15
    private const val BURST_DROPS = 8
    private const val PICKUP_DELAY_TICKS = 100
    private const val ITEM_VOLUME = 0.35f
    private const val ITEM_PITCH = 1.4f
  }
}
