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

import org.incendo.cloud.CommandManager
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.kotlin.extension.buildAndRegister
import ru.korpys667.command.FoxACCommand
import ru.korpys667.hologram.StatusHologramService
import ru.korpys667.sender.Sender
import ru.korpys667.utils.Message
import ru.korpys667.utils.MessageUtil

class StatusCommand(private val holograms: StatusHologramService) : FoxACCommand {
  override fun register(manager: CommandManager<Sender>) {
    manager.buildAndRegister("foxac") {
      literal("status").permission("foxac.status").handler(this@StatusCommand::status)
    }
  }

  private fun status(context: CommandContext<Sender>) {
    val sender = context.sender()
    val player = sender.player
    if (player == null) {
      MessageUtil.sendMessage(sender.nativeSender, Message.RUN_AS_PLAYER)
      return
    }
    val enabled = holograms.toggle(player)
    val message = if (enabled) Message.STATUS_ENABLED else Message.STATUS_DISABLED
    MessageUtil.sendMessage(sender.nativeSender, message)
  }
}
