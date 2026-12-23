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

import kotlin.math.roundToInt
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Material
import ru.korpys667.checks.impl.ai.ProbabilityTrail

internal const val GREEN_MAX_PERCENT = 30
internal const val YELLOW_MAX_PERCENT = 60
internal const val PERCENT_SCALE = 100.0

internal fun menuPercentColor(percent: Int): NamedTextColor =
  when {
    percent <= GREEN_MAX_PERCENT -> NamedTextColor.GREEN
    percent <= YELLOW_MAX_PERCENT -> NamedTextColor.YELLOW
    else -> NamedTextColor.RED
  }

internal fun menuWoolMaterial(percent: Int): Material =
  when {
    percent <= GREEN_MAX_PERCENT -> Material.LIME_WOOL
    percent <= YELLOW_MAX_PERCENT -> Material.YELLOW_WOOL
    else -> Material.RED_WOOL
  }

internal fun menuGlassMaterial(percent: Int): Material =
  when {
    percent <= GREEN_MAX_PERCENT -> Material.LIME_STAINED_GLASS_PANE
    percent <= YELLOW_MAX_PERCENT -> Material.YELLOW_STAINED_GLASS_PANE
    else -> Material.RED_STAINED_GLASS_PANE
  }

internal fun percentComponent(percent: Int): Component =
  Component.text("$percent%").color(menuPercentColor(percent))

internal fun trailPointPercent(point: Byte): Int =
  (ProbabilityTrail.probabilityOf(point) * PERCENT_SCALE).roundToInt()

internal fun averagePercent(percents: List<Int>): Int =
  if (percents.isEmpty()) 0 else percents.average().roundToInt()
