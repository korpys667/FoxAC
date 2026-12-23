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
package ru.korpys667.menu

import java.util.UUID
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import ru.korpys667.FoxAC
import ru.korpys667.checks.impl.ai.AiCheck
import ru.korpys667.player.FoxACPlayer
import ru.korpys667.player.PlayerDataManager
import ru.korpys667.utils.Message
import ru.korpys667.utils.MessageUtil

/**
 * The `/foxac menu` screen: a double chest with one wool block per tracked player, the wool colored
 * by the player's average AI detection - green up to [GREEN_MAX_PERCENT], yellow up to
 * [YELLOW_MAX_PERCENT], red above. The lore lists the last [TRAIL_POINTS] detection percentages,
 * [PERCENTS_PER_LINE] per line, each one colored by its own value, and the average. Clicking a wool
 * starts monitoring the player, replacing whoever was watched before.
 */
@Suppress("TooManyFunctions")
class PlayerMenu(
  private val plugin: FoxAC,
  private val playerDataManager: PlayerDataManager,
) : Listener {
  private val legacy = LegacyComponentSerializer.legacySection()

  init {
    plugin.server.pluginManager.registerEvents(this, plugin)
  }

  fun open(viewer: Player) {
    val entries = players().take(MENU_SIZE)
    val holder = MenuHolder(entries.map { it.uuid })
    val inventory =
      Bukkit.createInventory(
        holder,
        MENU_SIZE,
        legacy.serialize(MessageUtil.getMessage(Message.MENU_TITLE)),
      )
    holder.attach(inventory)

    entries.forEachIndexed { slot, foxacPlayer ->
      inventory.setItem(slot, icon(foxacPlayer))
    }
    viewer.openInventory(inventory)
  }

  @EventHandler
  fun onClick(event: InventoryClickEvent) {
    val holder = event.inventory.holder as? MenuHolder ?: return
    event.isCancelled = true

    val viewer = event.whoClicked as? Player
    val target = holder.targets.getOrNull(event.rawSlot)?.let(Bukkit::getPlayer)
    if (viewer != null && target != null) {
      viewer.closeInventory()
      // The plain monitor command replaces the current target instead of adding to it.
      viewer.performCommand("foxac monitor ${target.name}")
    }
  }

  @EventHandler
  fun onDrag(event: InventoryDragEvent) {
    if (event.inventory.holder is MenuHolder) {
      event.isCancelled = true
    }
  }

  private fun players(): List<FoxACPlayer> =
    playerDataManager
      .getPlayers()
      .filter { foxacPlayer -> aiCheck(foxacPlayer)?.trail?.tail(1)?.isNotEmpty() == true }
      .sortedWith(compareByDescending<FoxACPlayer> { aiBuffer(it) }.thenBy { it.name.lowercase() })

  private fun aiCheck(foxacPlayer: FoxACPlayer): AiCheck? =
    foxacPlayer.checkManager.getCheck(AiCheck::class.java)

  private fun aiBuffer(foxacPlayer: FoxACPlayer): Double = aiCheck(foxacPlayer)?.buffer ?: 0.0

  private fun icon(foxacPlayer: FoxACPlayer): ItemStack {
    val percents = lastPercents(foxacPlayer)
    val item = ItemStack(menuWoolMaterial(averagePercent(percents)))
    val meta = item.itemMeta
    meta.setDisplayName(
      legacy.serialize(MessageUtil.getMessage(Message.MENU_ITEM_NAME, "player", foxacPlayer.name))
    )
    meta.lore = loreLines(percents).map { line -> legacy.serialize(line) }
    item.itemMeta = meta
    return item
  }

  private fun lastPercents(foxacPlayer: FoxACPlayer): List<Int> =
    aiCheck(foxacPlayer)?.trail?.tail(TRAIL_POINTS)?.map(::trailPointPercent)?.reversed().orEmpty()

  private fun loreLines(percents: List<Int>): List<Component> = buildList {
    add(MessageUtil.getMessage(Message.MENU_LAST_CHECKS))
    if (percents.isEmpty()) {
      add(MessageUtil.getMessage(Message.MENU_NO_DATA))
    } else {
      percents.chunked(PERCENTS_PER_LINE).forEach { chunk -> add(checksLine(chunk)) }
    }
    add(Component.empty())
    add(MessageUtil.getMessage(Message.MENU_AVERAGE_RISK))
    add(averageLine(percents))
    add(Component.empty())
    add(MessageUtil.getMessage(Message.MENU_CLICK_HINT))
  }

  private fun checksLine(chunk: List<Int>): Component {
    val line = Component.text()
    chunk.forEachIndexed { index, percent ->
      if (index > 0) {
        line.append(Component.text(", ").color(NamedTextColor.GRAY))
      }
      line.append(percentComponent(percent))
    }
    return line.build()
  }

  private fun averageLine(percents: List<Int>): Component =
    Component.text("AVG ")
      .color(NamedTextColor.GRAY)
      .append(percentComponent(averagePercent(percents)))

  private class MenuHolder(val targets: List<UUID>) : InventoryHolder {
    private var menu: Inventory? = null

    fun attach(inventory: Inventory) {
      menu = inventory
    }

    override fun getInventory(): Inventory = checkNotNull(menu)
  }

  private companion object {
    private const val MENU_SIZE = 54
    private const val TRAIL_POINTS = 10
    private const val PERCENTS_PER_LINE = 5
  }
}
