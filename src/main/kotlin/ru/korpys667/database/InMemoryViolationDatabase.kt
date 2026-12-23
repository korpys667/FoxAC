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
package ru.korpys667.database

import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import ru.korpys667.config.ConfigManager
import ru.korpys667.monitor.core.MonitorSettings
import ru.korpys667.player.FoxACPlayer

private const val MAX_IN_MEMORY_VIOLATIONS = 5000
private const val MAX_IN_MEMORY_MITIGATIONS = 500
private const val MAX_IN_MEMORY_PREDICTIONS = 5000

@Suppress("TooManyFunctions")
internal class InMemoryViolationDatabase(private val configManager: ConfigManager) :
  ViolationDatabase {
  private val monitorSettings = ConcurrentHashMap<UUID, MonitorSettings>()
  private val punishmentLevels = ConcurrentHashMap<PunishmentKey, Int>()
  private val playerLogins = ConcurrentHashMap<UUID, Long>()
  private val playerAttacks = ConcurrentHashMap<UUID, Long>()
  private val aiBuffers = ConcurrentHashMap<UUID, AiBufferState>()
  private val aiLabelBuffers = ConcurrentHashMap<UUID, ConcurrentHashMap<String, AiBufferState>>()
  private val mitigationScores = ConcurrentHashMap<UUID, StoredScore>()
  private val aiSnapshots = ConcurrentHashMap<UUID, AiSnapshot>()
  private val mitigationLog = ArrayDeque<Pair<UUID, MitigationLogEntry>>()
  private val mitigationLogLock = Any()
  private val violations = ArrayDeque<Violation>()
  private val violationsLock = Any()
  private val aiPredictions = ArrayDeque<Pair<UUID, AiPrediction>>()
  private val aiPredictionsLock = Any()

  override fun logAlert(
    player: FoxACPlayer,
    verbose: String,
    checkName: String,
    vls: Int,
    labels: String,
    facts: AiFacts,
  ) {
    val entry =
      Violation(
        serverName = configManager.config.getString("history.server-name", "server"),
        playerUUID = player.uuid,
        playerName = player.player.name,
        checkName = checkName,
        verbose = verbose,
        vl = vls,
        createdAt = Instant.now(),
        labels = labels,
        aiBuffer = facts.buffer,
        mitigationScore = facts.score,
        windows = facts.windows,
        highWindows = facts.highWindows,
        trail = facts.trail,
      )

    synchronized(violationsLock) {
      violations.addFirst(entry)
      while (violations.size > MAX_IN_MEMORY_VIOLATIONS) {
        violations.removeLast()
      }
    }
  }

  override fun getLogCount(player: UUID): Int {
    return snapshotViolations().count { violation -> violation.playerUUID == player }
  }

  override fun getViolations(player: UUID, page: Int, limit: Int): List<Violation> {
    return snapshotViolations()
      .asSequence()
      .filter { violation -> violation.playerUUID == player }
      .page(page, limit)
  }

  override fun logAiPrediction(playerUUID: UUID, probability: Double, timestamp: Long) {
    synchronized(aiPredictionsLock) {
      aiPredictions.addFirst(
        playerUUID to AiPrediction(probability, Instant.ofEpochMilli(timestamp))
      )
      while (aiPredictions.size > MAX_IN_MEMORY_PREDICTIONS) {
        aiPredictions.removeLast()
      }
    }
  }

  override fun getAiPredictions(playerUUID: UUID, limit: Int): List<AiPrediction> {
    synchronized(aiPredictionsLock) {
      return aiPredictions
        .asSequence()
        .filter { (uuid, _) -> uuid == playerUUID }
        .map { (_, prediction) -> prediction }
        .take(limit)
        .toList()
    }
  }

  override fun pruneAiPredictions(before: Long): Int {
    synchronized(aiPredictionsLock) {
      var removed = 0
      val iterator = aiPredictions.iterator()
      while (iterator.hasNext()) {
        if (iterator.next().second.createdAt.toEpochMilli() < before) {
          iterator.remove()
          removed++
        }
      }
      return removed
    }
  }

  override fun getUniqueViolatorsSince(since: Long): Int {
    return snapshotViolations()
      .asSequence()
      .filter { violation -> violation.createdAt.toEpochMilli() >= since }
      .map(Violation::playerUUID)
      .distinct()
      .count()
  }

  override fun recordLogin(playerUUID: UUID, timestamp: Long) {
    playerLogins[playerUUID] = timestamp
  }

  override fun countUniquePlayersSince(since: Long): Int {
    return playerLogins.values.count { it >= since }
  }

  override fun recordAttack(playerUUID: UUID, timestamp: Long) {
    playerLogins[playerUUID] = timestamp
    playerAttacks[playerUUID] = timestamp
  }

  override fun countAttackersSince(since: Long): Int = playerAttacks.values.count { it >= since }

  override fun saveAiBuffer(playerUUID: UUID, buffer: Double, updatedAt: Long) {
    aiBuffers[playerUUID] = AiBufferState(buffer, updatedAt)
  }

  override fun loadAiBuffer(playerUUID: UUID): AiBufferState? = aiBuffers[playerUUID]

  override fun saveAiLabelBuffers(
    playerUUID: UUID,
    buffers: Map<String, Double>,
    updatedAt: Long,
  ) {
    if (buffers.isEmpty()) {
      aiLabelBuffers.remove(playerUUID)
      return
    }
    val stored = aiLabelBuffers.getOrPut(playerUUID) { ConcurrentHashMap() }
    stored.keys.retainAll(buffers.keys)
    for ((label, value) in buffers) {
      stored[label] = AiBufferState(value, updatedAt)
    }
  }

  override fun loadAiLabelBuffers(playerUUID: UUID): Map<String, AiBufferState> =
    aiLabelBuffers[playerUUID]?.toMap() ?: emptyMap()

  override fun saveMitigationScore(playerUUID: UUID, state: StoredScore) {
    mitigationScores[playerUUID] = state
  }

  override fun loadMitigationScore(playerUUID: UUID): StoredScore? = mitigationScores[playerUUID]

  override fun saveAiSnapshot(playerUUID: UUID, snapshot: AiSnapshot) {
    aiSnapshots[playerUUID] = snapshot
  }

  override fun loadAiSnapshot(playerUUID: UUID): AiSnapshot? = aiSnapshots[playerUUID]

  override fun recordMitigation(playerUUID: UUID, entry: MitigationLogEntry) {
    synchronized(mitigationLogLock) {
      mitigationLog.addFirst(playerUUID to entry)
      while (mitigationLog.size > MAX_IN_MEMORY_MITIGATIONS) {
        mitigationLog.removeLast()
      }
    }
  }

  override fun getMitigationLog(playerUUID: UUID, limit: Int): List<MitigationLogEntry> =
    snapshotMitigationLog()
      .asSequence()
      .filter { (uuid, _) -> uuid == playerUUID }
      .map { (_, entry) -> entry }
      .sortedByDescending { it.endedAt }
      .take(limit)
      .toList()

  override fun getMitigationLog(limit: Int): List<MitigationLogEntry> =
    snapshotMitigationLog()
      .map { (_, entry) -> entry }
      .sortedByDescending { it.endedAt }
      .take(limit)

  private fun snapshotMitigationLog(): List<Pair<UUID, MitigationLogEntry>> =
    synchronized(mitigationLogLock) { mitigationLog.toList() }

  override fun getLogCount(since: Long): Int {
    return snapshotViolations().count { violation -> violation.createdAt.toEpochMilli() >= since }
  }

  override fun getLogCounts(playerUUIDs: Collection<UUID>): Map<UUID, Int> {
    if (playerUUIDs.isEmpty()) {
      return emptyMap()
    }

    val requestedPlayers = playerUUIDs.toSet()
    return snapshotViolations()
      .asSequence()
      .filter { violation -> violation.playerUUID in requestedPlayers }
      .groupingBy(Violation::playerUUID)
      .eachCount()
  }

  override fun getViolations(page: Int, limit: Int, since: Long): List<Violation> {
    return snapshotViolations()
      .asSequence()
      .filter { violation -> violation.createdAt.toEpochMilli() >= since }
      .page(page, limit)
  }

  override fun getViolationLevel(playerUUID: UUID, punishGroupName: String): Int {
    return punishmentLevels[PunishmentKey(playerUUID, punishGroupName)] ?: 0
  }

  override fun incrementViolationLevel(playerUUID: UUID, punishGroupName: String): Int {
    val key = PunishmentKey(playerUUID, punishGroupName)
    return punishmentLevels.compute(key) { _, currentLevel -> (currentLevel ?: 0) + 1 } ?: 0
  }

  override fun resetViolationLevel(playerUUID: UUID, punishGroupName: String) {
    punishmentLevels.remove(PunishmentKey(playerUUID, punishGroupName))
  }

  override fun resetAllViolationLevels(playerUUID: UUID) {
    punishmentLevels.keys.removeIf { key -> key.playerUUID == playerUUID }
  }

  override fun loadMonitorSettings(playerUUID: UUID): MonitorSettings? {
    return monitorSettings[playerUUID]
  }

  override fun saveMonitorSettings(playerUUID: UUID, settings: MonitorSettings) {
    monitorSettings[playerUUID] = settings
  }

  private fun snapshotViolations(): List<Violation> {
    synchronized(violationsLock) {
      return violations.toList()
    }
  }

  private fun Sequence<Violation>.page(page: Int, limit: Int): List<Violation> {
    val safePage = page.coerceAtLeast(1)
    val safeLimit = limit.coerceAtLeast(1)
    return drop((safePage - 1) * safeLimit).take(safeLimit).toList()
  }

  private data class PunishmentKey(val playerUUID: UUID, val punishGroupName: String)
}
