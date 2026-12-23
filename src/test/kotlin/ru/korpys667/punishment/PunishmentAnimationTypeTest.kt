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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PunishmentAnimationTypeTest {

  @Test
  fun `phoenix is the default show`() {
    assertEquals(PunishmentAnimationType.PHOENIX, PunishmentAnimationType.DEFAULT)
  }

  @Test
  fun `ids, casing and aliases resolve to the three shows`() {
    assertEquals(PunishmentAnimationType.PHOENIX, PunishmentAnimationType.parse("phoenix"))
    assertEquals(PunishmentAnimationType.PHOENIX, PunishmentAnimationType.parse("  PHOENIX "))
    assertEquals(PunishmentAnimationType.PHOENIX, PunishmentAnimationType.parse("Феникс"))
    assertEquals(PunishmentAnimationType.PHOENIX, PunishmentAnimationType.parse("fire"))
    assertEquals(PunishmentAnimationType.VORTEX, PunishmentAnimationType.parse("vortex"))
    assertEquals(PunishmentAnimationType.VORTEX, PunishmentAnimationType.parse("Вихрь"))
    assertEquals(PunishmentAnimationType.VORTEX, PunishmentAnimationType.parse("blackhole"))
    assertEquals(PunishmentAnimationType.TEMPEST, PunishmentAnimationType.parse("tempest"))
    assertEquals(PunishmentAnimationType.TEMPEST, PunishmentAnimationType.parse("Шторм"))
    assertEquals(PunishmentAnimationType.TEMPEST, PunishmentAnimationType.parse("lightning"))
  }

  @Test
  fun `unknown animation names do not resolve`() {
    assertNull(PunishmentAnimationType.parse(""))
    assertNull(PunishmentAnimationType.parse("fireball"))
    assertNull(PunishmentAnimationType.parse("phoenix2"))
    assertNull(PunishmentAnimationType.parse("reset"))
  }

  @Test
  fun `options list every show in order`() {
    assertEquals("phoenix/vortex/tempest", PunishmentAnimationType.options)
    assertEquals(
      "phoenix/vortex/tempest",
      PunishmentAnimationType.entries.joinToString("/") { it.id },
    )
  }
}
