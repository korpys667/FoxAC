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
package ru.korpys667.punishment

import java.util.Locale
import java.util.NavigableMap
import java.util.TreeMap
import kotlin.coroutines.resume
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import net.kyori.adventure.platform.bukkit.BukkitAudiences
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.spongepowered.configurate.ConfigurationNode
import org.spongepowered.configurate.serialize.SerializationException
import ru.korpys667.FoxAC
import ru.korpys667.ai.label.LabelKey
import ru.korpys667.alert.AlertManager
import ru.korpys667.alert.AlertType
import ru.korpys667.api.event.PunishmentTriggeredEvent
import ru.korpys667.checks.ICheck
import ru.korpys667.config.ConfigManager
import ru.korpys667.coroutines.FoxACCoroutines
import ru.korpys667.database.AiFacts
import ru.korpys667.database.DatabaseManager
import ru.korpys667.database.ViolationDatabase
import ru.korpys667.player.FoxACPlayer
import ru.korpys667.scheduler.SchedulerService
import ru.korpys667.telemetry.DetectionReporter
import ru.korpys667.utils.Message
import ru.korpys667.utils.MessageUtil

@Suppress("LongParameterList")
class PunishmentManager(
  private val foxacPlayer: FoxACPlayer,
  private val plugin: FoxAC,
  private val configManager: ConfigManager,
  databaseManager: DatabaseManager,
  private val alertManager: AlertManager,
  private val adventure: BukkitAudiences,
  private val scheduler: SchedulerService,
  private val coroutines: FoxACCoroutines,
  private val detectionReporter: DetectionReporter,
  private val animation: PunishmentAnimation,
) {
  private val punishmentGroups = LinkedHashMap<String, PunishGroup>()
  private val database: ViolationDatabase = databaseManager.database

  init {
    reload()
  }

  fun interface Factory {
    fun create(foxacPlayer: FoxACPlayer): PunishmentManager
  }

  fun reload() {
    punishmentGroups.clear()

    val punishmentsSection = configManager.punishments.node("Punishments")
    if (punishmentsSection.empty()) {
      plugin.logger.warning("[Punish] punishments.yml has no Punishments section")
      return
    }

    for (groupEntry in punishmentsSection.childrenMap().entries) {
      val groupName = groupEntry.key.toString()
      val groupSection = groupEntry.value

      val checkNamesFilters = getStringList(groupSection.node("checks"))
      val labelFilters = getStringList(groupSection.node("labels"))
      val actionsSection = groupSection.node("actions")
      if (actionsSection.empty()) {
        continue
      }

      val parsedActions: NavigableMap<Int, List<String>> = TreeMap()
      for (actionEntry in actionsSection.childrenMap().entries) {
        val vlString = actionEntry.key.toString()
        try {
          val vl = vlString.toInt()
          val commands = getStringList(actionEntry.value)
          parsedActions[vl] = commands
        } catch (e: NumberFormatException) {
          plugin.logger.warning("Invalid VL $vlString in punishment group $groupName.")
        }
      }

      if (parsedActions.isNotEmpty()) {
        val punishGroup = PunishGroup(groupName, checkNamesFilters, labelFilters, parsedActions)
        punishmentGroups[groupName] = punishGroup
      }
    }
    onGroupsLoaded()
  }

  private fun onGroupsLoaded() {
    val signature =
      punishmentGroups.values.joinToString(";") {
        "${it.groupName}|${it.associatedCheckNames.sorted()}|${it.associatedLabels.sorted()}"
      }
    if (!loadedSignature.getAndSet(signature).let { it != signature }) return
    reportedUnmatched.clear()
    warnAboutChecksWithoutCatchAll()
  }

  private fun warnAboutChecksWithoutCatchAll() {
    val filtered = punishmentGroups.values.filter { it.associatedLabels.isNotEmpty() }
    if (filtered.isEmpty()) return
    val covered =
      punishmentGroups.values
        .filter { it.associatedLabels.isEmpty() }
        .flatMap { it.associatedCheckNames }
        .toSet()
    val uncovered = filtered.flatMap { it.associatedCheckNames }.toSet() - covered
    for (check in uncovered) {
      plugin.logger.severe(
        "[Punish] every group for check '$check' filters by labels, so a detection carrying a " +
          "label none of them lists goes unpunished. Add a group for '$check' with no labels: key."
      )
    }
  }

  private fun getStringList(node: ConfigurationNode): List<String> {
    return try {
      node.getList(String::class.java) ?: emptyList()
    } catch (_: SerializationException) {
      emptyList()
    }
  }

  /** True while a punishment show is running for [player]; shows move the player with velocity. */
  fun isAnimating(player: Player): Boolean = animation.isPlaying(player)

  @Suppress("ReturnCount")
  fun handleFlag(check: ICheck, labels: Set<String>, debug: String) {
    val playerName = foxacPlayer.player.name
    val checkName = check.checkName
    val facts = AiFacts.of(foxacPlayer)

    if (foxacPlayer.exemptManager.isDisabled(foxacPlayer.player)) {
      plugin.logger.info("[Punish] $checkName flag on $playerName ignored: checks disabled")
      return
    }
    if (foxacPlayer.exemptManager.isExempt(foxacPlayer.player)) {
      plugin.logger.info("[Punish] $checkName flag on $playerName ignored: player is exempt")
      return
    }
    if (isAnimating(foxacPlayer.player)) {
      plugin.logger.info("[Punish] $checkName flag on $playerName ignored: show is running")
      return
    }

    val matched = punishmentGroups.values.filter { it.matches(check, labels) }
    if (matched.isEmpty()) {
      reportUnmatchedFlag(checkName, playerName, labels)
      return
    }

    val labelText = joinForStorage(labels)
    coroutines.scope.launch(coroutines.async) {
      for (group in matched) {
        val newVl = database.incrementViolationLevel(foxacPlayer.uuid, group.groupName)
        val entry = group.actions.floorEntry(newVl)
        if (entry == null) {
          plugin.logger.warning(
            "[Punish] group ${group.groupName} has no action at or below vl $newVl for $playerName"
          )
          continue
        }
        try {
          executeCommands(group, newVl, debug, entry.value, playerName, checkName, labelText, facts)
        } catch (e: Exception) {
          plugin.logger.warning("Failed to execute punishment actions: ${e.message}")
        }
      }
    }
  }

  @Suppress("LongParameterList")
  private suspend fun executeCommands(
    group: PunishGroup,
    vl: Int,
    verbose: String,
    commands: List<String>,
    playerName: String,
    checkName: String,
    labels: String,
    facts: AiFacts,
  ) {
    val event =
      PunishmentTriggeredEvent(
        foxacPlayer.uuid,
        playerName,
        checkName,
        group.groupName,
        vl,
        commands.toImmutableList(),
        verbose,
        labelKeys(labels).toSet(),
      )
    foxacPlayer.eventBus.post(event)
    if (event.cancelled) {
      return
    }
    for (command in commands) {
      executeCommand(group, vl, verbose, command, playerName, checkName, labels, facts)
    }
  }

  @Suppress("LongParameterList", "ReturnCount")
  private suspend fun executeCommand(
    group: PunishGroup,
    vl: Int,
    verbose: String,
    command: String,
    playerName: String,
    checkName: String,
    labels: String,
    facts: AiFacts,
  ) {
    val trimmed = command.trim()
    val lower = trimmed.lowercase(Locale.ROOT)

    if (lower == "[alert]") {
      runSync { sendAlert(playerName, checkName, vl, verbose, labels) }
      return
    }
    if (lower == "[log]") {
      runAsync { database.logAlert(foxacPlayer, verbose, checkName, vl, labels, facts) }
      return
    }
    if (lower == "[reset]") {
      runAsync { database.resetViolationLevel(foxacPlayer.uuid, group.groupName) }
      return
    }
    if (lower.startsWith("[broadcast] ")) {
      val message = trimmed.substring("[broadcast] ".length)
      val component: Component =
        MessageUtil.format(
          message,
          "player",
          playerName,
          "uuid",
          foxacPlayer.uuid.toString(),
          "check_name",
          checkName,
          "vl",
          vl.toString(),
          "verbose",
          verbose,
          "labels",
          displayLabels(labels),
          "labels_line",
          labelsLine(labels),
        )
      runSync { adventure.players().sendMessage(component) }
      return
    }
    if (lower.startsWith("[wait]")) {
      val argument = extractArgument(trimmed, "[wait]".length)
      handleWait(argument)
      return
    }

    val formattedCmd =
      trimmed
        .replace("<player>", playerName)
        .replace("<uuid>", foxacPlayer.uuid.toString())
        .replace("<check_name>", checkName)
        .replace("<vl>", vl.toString())
        .replace("<verbose>", verbose)
        .replace("<labels>", displayLabels(labels))

    // The punishment animation is awaited, so whatever follows it in punishments.yml
    // (a kick, a ban) runs right after the show instead of racing it.
    val animated = animationTarget(formattedCmd)
    runSync { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), formattedCmd) }
    if (animated != null) {
      animation.awaitFinished(animated)
    }
  }

  private fun animationTarget(command: String): Player? =
    animationTargetName(command)?.let(Bukkit::getPlayerExact)

  private suspend fun handleWait(argument: String?) {
    if (argument.isNullOrBlank()) {
      return
    }
    val ticks = parseDurationTicks(argument.trim())
    if (ticks <= 0) {
      return
    }
    runLater(ticks)
  }

  private suspend fun runSync(block: () -> Unit) {
    withContext(coroutines.main) { block() }
  }

  private suspend fun runLater(ticks: Long) {
    suspendCancellableCoroutine { continuation ->
      scheduler.runLater(
        {
          if (continuation.isActive) {
            continuation.resume(Unit)
          }
        },
        ticks,
      )
    }
  }

  private suspend fun runAsync(block: () -> Unit) {
    withContext(coroutines.async) { block() }
  }

  private fun extractArgument(input: String, prefixLength: Int): String {
    if (input.length <= prefixLength) {
      return ""
    }
    var rest = input.substring(prefixLength).trim()
    if (rest.startsWith("]")) {
      rest = rest.substring(1).trim()
    }
    return rest
  }

  private fun parseDurationTicks(raw: String): Long {
    val value = raw.trim().lowercase(Locale.ROOT)
    return try {
      when {
        value.endsWith("ms") -> {
          val ms = value.substring(0, value.length - 2).toDouble()
          kotlin.math.max(0L, kotlin.math.ceil(ms / 50.0).toLong())
        }
        value.endsWith("s") -> {
          val seconds = value.substring(0, value.length - 1).toDouble()
          kotlin.math.max(0L, kotlin.math.round(seconds * 20.0).toLong())
        }
        value.endsWith("t") -> {
          val ticks = value.substring(0, value.length - 1).toDouble()
          kotlin.math.max(0L, kotlin.math.round(ticks).toLong())
        }
        else -> {
          val ticks = value.toDouble()
          kotlin.math.max(0L, kotlin.math.round(ticks).toLong())
        }
      }
    } catch (_: NumberFormatException) {
      0L
    }
  }

  private fun sendAlert(
    playerName: String,
    checkName: String,
    vl: Int,
    verbose: String,
    labels: String,
  ) {
    val message =
      MessageUtil.getMessage(
        Message.ALERTS_FORMAT,
        "player",
        playerName,
        "check_name",
        checkName,
        "check_label",
        configManager.labelCatalog.decorate(checkName, labelKeys(labels)),
        "vl",
        vl.toString(),
        "verbose",
        verbose,
        "labels",
        displayLabels(labels),
        "labels_line",
        labelsLine(labels),
      )

    alertManager.send(message, AlertType.REGULAR)
    detectionReporter.report(playerName, checkName, vl, labelKeys(labels))
  }

  private fun reportUnmatchedFlag(checkName: String, playerName: String, labels: Set<String>) {
    val message =
      "[Punish] $checkName flag on $playerName went unpunished: no group matches labels " +
        "$labels. Groups: ${punishmentGroups.keys}"
    if (!reportedUnmatched.add("$checkName|$playerName|${labels.sorted()}")) {
      plugin.logger.fine(message)
      return
    }
    plugin.logger.severe(message)
    alertManager.send(
      MessageUtil.getMessage(
        Message.PUNISH_NO_GROUP,
        "check_name",
        configManager.labelCatalog.decorate(checkName, labels),
        "player",
        playerName,
      ),
      AlertType.REGULAR,
    )
  }

  private fun joinForStorage(labels: Set<String>): String {
    val kept = StringBuilder()
    for (label in labels) {
      val addition = if (kept.isEmpty()) label else ",$label"
      if (kept.length + addition.length > LABELS_COLUMN_LENGTH) break
      kept.append(addition)
    }
    return kept.toString()
  }

  private fun labelKeys(labels: String): List<String> =
    labels.split(',').map(String::trim).filter { it.isNotBlank() && !LabelKey.isReserved(it) }

  private fun displayLabels(labels: String): String =
    configManager.labelCatalog.format(labelKeys(labels))

  private fun labelsLine(labels: String): String = MessageUtil.labelsLine(displayLabels(labels))

  private companion object {
    private const val LABELS_COLUMN_LENGTH = 255

    private val reportedUnmatched = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val loadedSignature = java.util.concurrent.atomic.AtomicReference("")
  }
}

private const val PUNISH_TOKENS = 3
private val COMMAND_WHITESPACE = Regex("\\s+")
private val ANIMATION_ROOTS = setOf("foxac", "foxac:foxac")

/**
 * Returns the player name when [command] is the punishment animation (`foxac punish <player>` with
 * an optional animation name after it), or null for anything else, including `foxac punish reset
 * <player>`.
 */
internal fun animationTargetName(command: String): String? {
  val tokens = command.trim().removePrefix("/").split(COMMAND_WHITESPACE)
  val animation =
    tokens.size >= PUNISH_TOKENS &&
      tokens[0].lowercase(Locale.ROOT) in ANIMATION_ROOTS &&
      tokens[1].equals("punish", ignoreCase = true) &&
      !tokens[2].equals("reset", ignoreCase = true)
  return if (animation) tokens[2] else null
}
