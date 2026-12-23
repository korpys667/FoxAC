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

import kotlin.test.Test
import kotlin.test.assertEquals
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Material

class PlayerMenuTrailColorTest {

  @Test
  fun `0 to 30 is green`() {
    assertEquals(NamedTextColor.GREEN, menuPercentColor(0))
    assertEquals(NamedTextColor.GREEN, menuPercentColor(15))
    assertEquals(NamedTextColor.GREEN, menuPercentColor(30))
    assertEquals(Material.LIME_WOOL, menuWoolMaterial(30))
    assertEquals(Material.LIME_STAINED_GLASS_PANE, menuGlassMaterial(30))
  }

  @Test
  fun `31 to 60 is yellow`() {
    assertEquals(NamedTextColor.YELLOW, menuPercentColor(31))
    assertEquals(NamedTextColor.YELLOW, menuPercentColor(45))
    assertEquals(NamedTextColor.YELLOW, menuPercentColor(60))
    assertEquals(Material.YELLOW_WOOL, menuWoolMaterial(31))
    assertEquals(Material.YELLOW_WOOL, menuWoolMaterial(60))
    assertEquals(Material.YELLOW_STAINED_GLASS_PANE, menuGlassMaterial(31))
    assertEquals(Material.YELLOW_STAINED_GLASS_PANE, menuGlassMaterial(60))
  }

  @Test
  fun `61 and above is red`() {
    assertEquals(NamedTextColor.RED, menuPercentColor(61))
    assertEquals(NamedTextColor.RED, menuPercentColor(80))
    assertEquals(NamedTextColor.RED, menuPercentColor(100))
    assertEquals(Material.RED_WOOL, menuWoolMaterial(61))
    assertEquals(Material.RED_STAINED_GLASS_PANE, menuGlassMaterial(61))
  }
}
