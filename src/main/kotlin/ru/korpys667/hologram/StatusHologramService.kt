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
package ru.korpys667.hologram

import com.github.retrooper.packetevents.PacketEvents
import com.github.retrooper.packetevents.protocol.entity.data.EntityData
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes
import com.github.retrooper.packetevents.protocol.player.ClientVersion
import com.github.retrooper.packetevents.util.Vector3d
import com.github.retrooper.packetevents.wrapper.PacketWrapper
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnLivingEntity
import java.util.Locale
import java.util.Optional
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.server.PluginDisableEvent
import ru.korpys667.FoxAC
import ru.korpys667.checks.impl.ai.AiCheck
import ru.korpys667.menu.averagePercent
import ru.korpys667.menu.menuPercentColor
import ru.korpys667.menu.percentComponent
import ru.korpys667.menu.trailPointPercent
import ru.korpys667.player.PlayerDataManager
import ru.korpys667.scheduler.SchedulerService

/**
 * `/foxac status`: a two-line hologram above every other player, shown only to the player who ran
 * the command. The first line carries their last [LAST_VALUES] AI probabilities, the second the
 * average, each number colored by its own value.
 *
 * The holograms are fake armor stands sent as packets to the viewer alone, so no real entities
 * exist in the world. Their position is refreshed every tick and again on every movement update.
 */
@Suppress("TooManyFunctions")
class StatusHologramService(
  private val plugin: FoxAC,
  private val playerDataManager: PlayerDataManager,
  private val scheduler: SchedulerService,
) : Listener {
  private val sessions = ConcurrentHashMap<UUID, Session>()
  private val nextEntityId = AtomicInteger(FIRST_FAKE_ENTITY_ID)

  init {
    plugin.server.pluginManager.registerEvents(this, plugin)
  }

  /** Turns the holograms for [player] on or off and returns their new state. */
  fun toggle(player: Player): Boolean {
    return if (sessions.containsKey(player.uniqueId)) {
      stop(player.uniqueId)
      false
    } else {
      start(player)
      true
    }
  }

  @EventHandler
  fun onMove(event: PlayerMoveEvent) {
    if (sessions.isEmpty()) {
      return
    }
    val moved = event.player
    sessions.forEach { (viewerId, session) ->
      val viewer = Bukkit.getPlayer(viewerId)
      if (viewer != null && viewer.isOnline && viewer.uniqueId != moved.uniqueId) {
        synchronized(session) { follow(viewer, session, moved) }
      }
    }
  }

  @EventHandler
  fun onQuit(event: PlayerQuitEvent) {
    sessions.remove(event.player.uniqueId)?.task?.cancel()
  }

  @EventHandler
  fun onPluginDisable(event: PluginDisableEvent) {
    if (event.plugin !== plugin) {
      return
    }
    sessions.values.forEach { session -> session.task?.cancel() }
    sessions.clear()
  }

  private fun start(viewer: Player) {
    val session = Session()
    if (sessions.putIfAbsent(viewer.uniqueId, session) != null) {
      return
    }
    session.task =
      scheduler.runTimer(
        viewer,
        Runnable { update(viewer, session) },
        INITIAL_DELAY_TICKS,
        PERIOD_TICKS,
      )
  }

  @Suppress("SpreadOperator")
  private fun stop(viewerId: UUID) {
    val session = sessions.remove(viewerId) ?: return
    session.task?.cancel()
    val viewer = Bukkit.getPlayer(viewerId)
    synchronized(session) {
      if (viewer != null && viewer.isOnline) {
        val ids = session.stands.values.flatten().toIntArray()
        if (ids.isNotEmpty()) {
          send(viewer, WrapperPlayServerDestroyEntities(*ids))
        }
      }
      session.stands.clear()
      session.positions.clear()
      session.texts.clear()
    }
  }

  private fun update(viewer: Player, session: Session) {
    if (!viewer.isOnline || viewer.isDead) {
      stop(viewer.uniqueId)
      return
    }
    synchronized(session) {
      val targets = plugin.server.onlinePlayers.filter { it.uniqueId != viewer.uniqueId }
      val seen = targets.mapTo(HashSet()) { it.uniqueId }
      session.stands.keys
        .filterNot { targetId -> targetId in seen }
        .forEach { targetId -> destroy(viewer, session, targetId) }
      targets.forEach { target -> follow(viewer, session, target) }
    }
  }

  private fun follow(viewer: Player, session: Session, target: Player) {
    val ids = session.stands.getOrPut(target.uniqueId) { spawn(viewer, target) }
    val texts = render(target)
    if (texts != session.texts[target.uniqueId]) {
      session.texts[target.uniqueId] = texts
      ids.forEachIndexed { index, id -> send(viewer, metadata(viewer, id, texts[index])) }
    }

    val base = target.location
    ids.forEachIndexed { index, id ->
      val position = Vector3d(base.x, base.y + BASE_OFFSET - index * LINE_SPACING, base.z)
      if (position != session.positions[id]) {
        session.positions[id] = position
        send(viewer, WrapperPlayServerEntityTeleport(id, position, 0f, 0f, false))
      }
    }
  }

  private fun spawn(viewer: Player, target: Player): List<Int> {
    val base = target.location
    return (0 until LINES).map { index ->
      val id = nextEntityId.getAndDecrement()
      val position = Vector3d(base.x, base.y + BASE_OFFSET - index * LINE_SPACING, base.z)
      send(viewer, spawnPacket(viewer, id, position))
      id
    }
  }

  @Suppress("SpreadOperator")
  private fun destroy(viewer: Player, session: Session, targetId: UUID) {
    val ids = session.stands.remove(targetId) ?: return
    session.texts.remove(targetId)
    ids.forEach { id -> session.positions.remove(id) }
    send(viewer, WrapperPlayServerDestroyEntities(*ids.toIntArray()))
  }

  private fun render(target: Player): List<Component> {
    val aiCheck = playerDataManager.getPlayer(target)?.checkManager?.getCheck(AiCheck::class.java)
    val percents = aiCheck?.trail?.tail(LAST_VALUES)?.map(::trailPointPercent)?.reversed().orEmpty()
    return listOf(valuesLine(percents), averageLine(percents))
  }

  private fun valuesLine(percents: List<Int>): Component {
    if (percents.isEmpty()) {
      return Component.text("-").color(NamedTextColor.GRAY)
    }
    val line = Component.text()
    percents.forEachIndexed { index, percent ->
      if (index > 0) {
        line.append(Component.text(" "))
      }
      line.append(percentComponent(percent))
    }
    return line.build()
  }

  private fun averageLine(percents: List<Int>): Component {
    if (percents.isEmpty()) {
      return Component.text("AVG: -").color(NamedTextColor.GRAY)
    }
    val average = percents.average()
    return Component.text("AVG: ")
      .color(NamedTextColor.GRAY)
      .append(
        Component.text(String.format(Locale.US, "%.1f%%", average))
          .color(menuPercentColor(averagePercent(percents)))
      )
  }

  private fun spawnPacket(viewer: Player, id: Int, position: Vector3d): PacketWrapper<*> {
    return if (clientVersion(viewer).isNewerThanOrEquals(ClientVersion.V_1_20_2)) {
      WrapperPlayServerSpawnEntity(
        id,
        Optional.of(UUID.randomUUID()),
        EntityTypes.ARMOR_STAND,
        position,
        0f,
        0f,
        0f,
        NO_DATA,
        Optional.empty(),
      )
    } else {
      WrapperPlayServerSpawnLivingEntity(
        id,
        UUID.randomUUID(),
        EntityTypes.ARMOR_STAND,
        position,
        0f,
        0f,
        0f,
        Vector3d(0.0, 0.0, 0.0),
        emptyList(),
      )
    }
  }

  private fun metadata(viewer: Player, id: Int, text: Component): WrapperPlayServerEntityMetadata {
    val entries = mutableListOf<EntityData<*>>()
    entries.add(EntityData(FLAGS_INDEX, EntityDataTypes.BYTE, INVISIBLE_FLAG.toByte()))
    if (clientVersion(viewer).isNewerThanOrEquals(ClientVersion.V_1_19_3)) {
      entries.add(EntityData(NAME_INDEX, EntityDataTypes.OPTIONAL_ADV_COMPONENT, Optional.of(text)))
    } else {
      entries.add(EntityData(NAME_INDEX, EntityDataTypes.ADV_COMPONENT, text))
    }
    entries.add(EntityData(NAME_VISIBLE_INDEX, EntityDataTypes.BOOLEAN, true))
    return WrapperPlayServerEntityMetadata(id, entries)
  }

  private fun clientVersion(viewer: Player): ClientVersion =
    PacketEvents.getAPI().playerManager.getClientVersion(viewer)

  private fun send(viewer: Player, packet: PacketWrapper<*>) {
    PacketEvents.getAPI().playerManager.sendPacket(viewer, packet)
  }

  private class Session {
    val stands = HashMap<UUID, List<Int>>()
    val positions = HashMap<Int, Vector3d>()
    val texts = HashMap<UUID, List<Component>>()
    var task: ru.korpys667.platform.scheduler.TaskHandle? = null
  }

  private companion object {
    private const val INITIAL_DELAY_TICKS = 1L
    private const val PERIOD_TICKS = 1L
    private const val BASE_OFFSET = 0.7
    private const val LINE_SPACING = 0.3
    private const val LINES = 2
    private const val LAST_VALUES = 5
    private const val FIRST_FAKE_ENTITY_ID = 1_000_000_000
    private const val FLAGS_INDEX = 0
    private const val NAME_INDEX = 2
    private const val NAME_VISIBLE_INDEX = 3
    private const val INVISIBLE_FLAG = 0x20
    private const val NO_DATA = 0
  }
}
