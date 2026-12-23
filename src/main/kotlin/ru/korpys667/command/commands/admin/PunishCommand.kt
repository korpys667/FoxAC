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
package ru.korpys667.command.commands.admin

import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.incendo.cloud.CommandManager
import org.incendo.cloud.bukkit.parser.OfflinePlayerParser
import org.incendo.cloud.bukkit.parser.PlayerParser
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.kotlin.extension.buildAndRegister
import org.incendo.cloud.kotlin.extension.suggestionProvider
import org.incendo.cloud.parser.standard.StringParser
import org.incendo.cloud.suggestion.Suggestion
import org.incendo.cloud.suggestion.SuggestionProvider
import ru.korpys667.command.FoxACCommand
import ru.korpys667.database.DatabaseManager
import ru.korpys667.punishment.PunishmentAnimation
import ru.korpys667.punishment.PunishmentAnimationType
import ru.korpys667.sender.Sender
import ru.korpys667.utils.Message
import ru.korpys667.utils.MessageUtil

class PunishCommand(
  private val databaseManager: DatabaseManager,
  private val animation: PunishmentAnimation,
) : FoxACCommand {
  private val animationSuggestions =
    SuggestionProvider.suggesting<Sender>(
      PunishmentAnimationType.entries.map { Suggestion.suggestion(it.id) }
    )

  override fun register(manager: CommandManager<Sender>) {
    manager.buildAndRegister("foxac") {
      literal("punish")
        .permission("foxac.punish.manage")
        .literal("reset")
        .required("target", OfflinePlayerParser.offlinePlayerParser())
        .handler(this@PunishCommand::reset)
    }
    manager.buildAndRegister("foxac") {
      literal("punish")
        .permission("foxac.punish.manage")
        .required("target", PlayerParser.playerParser())
        .handler { context -> punish(context, null) }
    }
    manager.buildAndRegister("foxac") {
      literal("punish")
        .permission("foxac.punish.manage")
        .required("target", PlayerParser.playerParser())
        .required("animation", StringParser.stringParser()) {
          suggestionProvider = animationSuggestions
        }
        .handler { context ->
          val requested: String = context["animation"]
          punish(context, requested)
        }
    }
  }

  private fun punish(context: CommandContext<Sender>, requestedAnimation: String?) {
    val sender = context.sender()
    val target: Player = context["target"]
    val type =
      if (requestedAnimation == null) {
        PunishmentAnimationType.DEFAULT
      } else {
        PunishmentAnimationType.parse(requestedAnimation)
      }
    if (type == null) {
      MessageUtil.sendMessage(
        sender.nativeSender,
        Message.PUNISH_UNKNOWN_ANIMATION,
        "animation",
        requestedAnimation.orEmpty(),
        "options",
        PunishmentAnimationType.options,
      )
      return
    }

    val started = animation.play(target, type)
    val message =
      if (started) Message.PUNISH_ANIMATION_STARTED else Message.PUNISH_ANIMATION_RUNNING
    MessageUtil.sendMessage(
      sender.nativeSender,
      message,
      "player",
      target.name,
      "animation",
      type.id,
    )
  }

  private fun reset(context: CommandContext<Sender>) {
    val sender = context.sender()
    val target: OfflinePlayer = context["target"]

    if (!databaseManager.isAvailable) {
      MessageUtil.sendMessage(sender.nativeSender, Message.STORAGE_DEGRADED)
    }

    databaseManager.database.resetAllViolationLevels(target.uniqueId)

    MessageUtil.sendMessage(
      sender.nativeSender,
      Message.PUNISH_RESET_SUCCESS,
      "player",
      target.name ?: target.uniqueId.toString(),
    )
  }
}
