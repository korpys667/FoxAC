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

import java.util.Locale

/** The cinematic shows available through `/foxac punish <player> <animation>`. */
enum class PunishmentAnimationType(val id: String, private val aliases: Set<String>) {
  PHOENIX("phoenix", setOf("феникс", "fire", "firebird")),
  VORTEX("vortex", setOf("вихрь", "singularity", "blackhole", "космос")),
  TEMPEST("tempest", setOf("шторм", "storm", "lightning", "гроза"));

  fun matches(raw: String): Boolean {
    val normalized = raw.trim().lowercase(Locale.ROOT)
    return normalized == id || normalized in aliases
  }

  companion object {
    val DEFAULT: PunishmentAnimationType = PHOENIX

    val options: String
      get() = entries.joinToString("/") { it.id }

    fun parse(raw: String): PunishmentAnimationType? = entries.firstOrNull { animation ->
      animation.matches(raw)
    }
  }
}
