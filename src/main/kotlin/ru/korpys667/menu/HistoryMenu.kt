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

import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import ru.korpys667.FoxAC
import ru.korpys667.config.LocaleManager
import ru.korpys667.database.AiPrediction
import ru.korpys667.database.DatabaseManager
import ru.korpys667.scheduler.SchedulerService
import ru.korpys667.utils.Message
import ru.korpys667.utils.MessageUtil
import ru.korpys667.utils.TimeUtil

/**
 * The `/foxac history <player>` screen: a double chest of glass panes, one page per slot - the
 * newest [ENTRIES] AI detections in the first slot, the [ENTRIES] before them in the second and so
 * on. Every pane is colored by the average of its page and lists its detections, the probability
 * colored by its own value and how long ago it happened. Detections older than
 * [HISTORY_HOURS_LIMIT] hours are left out, and once every slot is full the oldest page falls off.
 */
class HistoryMenu(
  private val plugin: FoxAC,
  private val databaseManager: DatabaseManager,
  private val localeManager: LocaleManager,
  private val scheduler: SchedulerService,
) : Listener {
  private val legacy = LegacyComponentSerializer.legacySection()

  init {
    plugin.server.pluginManager.registerEvents(this, plugin)
  }

  fun open(viewer: Player, target: OfflinePlayer) {
    val targetId = target.uniqueId
    val targetName = target.name ?: targetId.toString()

    scheduler.runAsync {
      val predictions =
        runCatching {
            databaseManager.database.getAiPredictions(
              targetId,
              HISTORY_ENTRIES_PER_PAGE * HISTORY_MENU_SLOTS,
            )
          }
          .getOrDefault(emptyList())
      val recent = recentPredictions(predictions, Instant.now())
      scheduler.runSync(viewer, Runnable { show(viewer, targetName, recent) })
    }
  }

  private fun show(viewer: Player, targetName: String, predictions: List<AiPrediction>) {
    if (!viewer.isOnline) {
      return
    }

    val holder = HistoryHolder()
    val inventory =
      Bukkit.createInventory(
        holder,
        HISTORY_MENU_SLOTS,
        legacy.serialize(MessageUtil.getMessage(Message.HISTORY_MENU_TITLE, "player", targetName)),
      )
    holder.attach(inventory)

    // Slot 0 holds the newest ten detections, slot 1 the ten before them and so on. With every
    // slot full, the oldest page falls off the last slot as new detections arrive. With nothing
    // to show, the chest simply opens empty.
    historyPages(predictions).forEachIndexed { slot, page -> inventory.setItem(slot, pane(page)) }
    viewer.openInventory(inventory)
  }

  private fun pane(predictions: List<AiPrediction>): ItemStack {
    val percents = predictions.map(::percentOf)
    val average = averagePercent(percents)
    val item = ItemStack(menuGlassMaterial(average))
    val meta = item.itemMeta
    meta.setDisplayName(
      legacy.serialize(Component.text("AVG: $average%").color(menuPercentColor(average)))
    )
    meta.lore = loreLines(predictions).map { line -> legacy.serialize(line) }
    item.itemMeta = meta
    return item
  }

  private fun loreLines(predictions: List<AiPrediction>): List<Component> = buildList {
    add(MessageUtil.getMessage(Message.HISTORY_MENU_HEADER))
    predictions.forEach { prediction -> add(entryLine(prediction)) }
  }

  private fun entryLine(prediction: AiPrediction): Component =
    Component.empty()
      .append(percentComponent(percentOf(prediction)))
      .append(Component.text(" | ").color(NamedTextColor.DARK_GRAY))
      .append(
        Component.text(TimeUtil.formatTimeAgo(prediction.createdAt, localeManager))
          .color(NamedTextColor.GRAY)
      )

  private fun percentOf(prediction: AiPrediction): Int =
    (prediction.probability * PERCENT_SCALE).roundToInt()

  @EventHandler
  fun onClick(event: InventoryClickEvent) {
    if (event.inventory.holder is HistoryHolder) {
      event.isCancelled = true
    }
  }

  @EventHandler
  fun onDrag(event: InventoryDragEvent) {
    if (event.inventory.holder is HistoryHolder) {
      event.isCancelled = true
    }
  }

  private class HistoryHolder : InventoryHolder {
    private var menu: Inventory? = null

    fun attach(inventory: Inventory) {
      menu = inventory
    }

    override fun getInventory(): Inventory = checkNotNull(menu)
  }
}

internal const val HISTORY_HOURS_LIMIT = 99
internal const val HISTORY_ENTRIES_PER_PAGE = 10
internal const val HISTORY_MENU_SLOTS = 54

/** Keeps the detections that happened within the last [HISTORY_HOURS_LIMIT] hours. */
internal fun recentPredictions(predictions: List<AiPrediction>, now: Instant): List<AiPrediction> {
  val cutoff = now.minus(HISTORY_HOURS_LIMIT.toLong(), ChronoUnit.HOURS)
  return predictions.filter { prediction -> !prediction.createdAt.isBefore(cutoff) }
}

/**
 * Pages of [HISTORY_ENTRIES_PER_PAGE] detections, the newest page first, at most one page per menu
 * slot. Anything beyond the last slot is dropped.
 */
internal fun historyPages(predictions: List<AiPrediction>): List<List<AiPrediction>> =
  predictions
    .sortedByDescending { prediction -> prediction.createdAt }
    .chunked(HISTORY_ENTRIES_PER_PAGE)
    .take(HISTORY_MENU_SLOTS)
