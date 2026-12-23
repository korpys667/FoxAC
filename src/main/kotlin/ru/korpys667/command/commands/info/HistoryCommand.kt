/*
 * This file is part of FoxAC - https://github.com/korpys667/FoxAC
 * Copyright 2026 korpys667, Harmovskiy, Licensed under GPLv3.
 *
 * This file contains code derived from GrimAC.
 * The original authors of GrimAC are credited below.
 *
 * Copyright (c) 2021-2026 GrimAC, DefineOutside and contributors.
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

import java.util.Locale
import net.kyori.adventure.text.Component
import org.bukkit.OfflinePlayer
import org.incendo.cloud.CommandManager
import org.incendo.cloud.bukkit.parser.OfflinePlayerParser
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.description.Description
import org.incendo.cloud.kotlin.extension.buildAndRegister
import org.incendo.cloud.parser.standard.IntegerParser
import ru.korpys667.command.FoxACCommand
import ru.korpys667.config.ConfigManager
import ru.korpys667.config.LocaleManager
import ru.korpys667.database.DatabaseManager
import ru.korpys667.database.Violation
import ru.korpys667.menu.HistoryMenu
import ru.korpys667.scheduler.SchedulerService
import ru.korpys667.sender.Sender
import ru.korpys667.utils.Message
import ru.korpys667.utils.MessageUtil
import ru.korpys667.utils.Sparkline
import ru.korpys667.utils.TimeUtil

private const val SPARKLINE_WIDTH = 20
private const val DEFAULT_SERVER_NAME = "server"

class HistoryCommand(
  private val databaseManager: DatabaseManager,
  private val configManager: ConfigManager,
  private val localeManager: LocaleManager,
  private val scheduler: SchedulerService,
  private val historyMenu: HistoryMenu,
) : FoxACCommand {
  override fun register(manager: CommandManager<Sender>) {
    manager.buildAndRegister("foxac") {
      literal("history", Description.empty(), "hist")
        .permission("foxac.history")
        .required("target", OfflinePlayerParser.offlinePlayerParser())
        .optional("page", IntegerParser.integerParser(1))
        .handler(this@HistoryCommand::handleHistory)
    }
  }

  private fun handleHistory(context: CommandContext<Sender>) {
    val sender = context.sender()
    val target: OfflinePlayer = context["target"]
    val page: Int = context.getOrDefault("page", 1)

    if (!configManager.config.getBoolean("history.enabled", false)) {
      MessageUtil.sendMessage(sender.nativeSender, Message.HISTORY_DISABLED)
      return
    }
    if (!target.hasPlayedBefore() && !target.isOnline) {
      MessageUtil.sendMessage(sender.nativeSender, Message.PLAYER_NOT_FOUND)
      return
    }
    warnIfStorageDegraded(sender)

    // Players get the history menu; the console keeps the chat output.
    val viewer = sender.player
    if (viewer != null) {
      historyMenu.open(viewer, target)
    } else {
      showInChat(sender, target, page)
    }
  }

  private fun showInChat(sender: Sender, target: OfflinePlayer, page: Int) {
    val targetId = target.uniqueId

    scheduler.runAsync {
      val entriesPerPage = 10
      val violations: List<Violation> =
        databaseManager.database.getViolations(targetId, page, entriesPerPage)
      val totalLogs = databaseManager.database.getLogCount(targetId)
      val maxPages =
        kotlin.math.max(1, kotlin.math.ceil(totalLogs.toDouble() / entriesPerPage).toInt())

      val header =
        MessageUtil.getMessage(
          Message.HISTORY_HEADER,
          "player",
          displayName(target),
          "page",
          page.toString(),
          "max_pages",
          maxPages.toString(),
        )

      val here =
        configManager.config.getString("history.server-name", DEFAULT_SERVER_NAME).orEmpty()
      val named = here.isNotBlank() && here != DEFAULT_SERVER_NAME
      val elsewhere = violations.any { it.serverName.isNotBlank() && it.serverName != here }
      val entries = violations.map { violation -> entryLine(violation, named || elsewhere) }

      scheduler.runSync {
        sender.sendMessage(header)

        if (entries.isEmpty()) {
          MessageUtil.sendMessage(sender.nativeSender, Message.HISTORY_NO_VIOLATIONS)
          return@runSync
        }

        for (entry in entries) {
          sender.sendMessage(entry)
        }
      }
    }
  }

  private fun entryLine(violation: Violation, showServer: Boolean): Component {
    val shown =
      configManager.labelCatalog.format(
        violation.labels.split(',').map(String::trim).filter(String::isNotEmpty)
      )
    return MessageUtil.getMessage(
      Message.HISTORY_ENTRY,
      "server",
      serverTag(violation.serverName, showServer),
      "check",
      violation.checkName,
      "vl",
      violation.vl.toString(),
      "verbose",
      violation.verbose,
      "timeago",
      TimeUtil.formatTimeAgo(violation.createdAt, localeManager),
      "buffer",
      violation.aiBuffer?.let { String.format(Locale.US, "%.2f", it) } ?: "-",
      "score",
      violation.mitigationScore?.let { String.format(Locale.US, "%.1f", it) } ?: "-",
      "windows",
      violation.windows?.toString() ?: "-",
      "high",
      violation.highWindows?.toString() ?: "-",
      "trail",
      Sparkline.of(violation.trail, SPARKLINE_WIDTH).ifEmpty { "-" },
      "labels",
      shown,
      "labels_line",
      MessageUtil.labelsLine(shown),
    )
  }

  private fun serverTag(name: String, show: Boolean): String =
    if (!show || name.isBlank()) {
      ""
    } else {
      "<dark_gray>[<white>${MessageUtil.escape(name)}</white>]</dark_gray> "
    }

  private fun warnIfStorageDegraded(sender: Sender) {
    if (!databaseManager.isAvailable) {
      MessageUtil.sendMessage(sender.nativeSender, Message.STORAGE_DEGRADED)
    }
  }

  private fun displayName(target: OfflinePlayer): String {
    return target.name ?: target.uniqueId.toString()
  }
}
