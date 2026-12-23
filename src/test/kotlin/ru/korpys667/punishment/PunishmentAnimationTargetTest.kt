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

class PunishmentAnimationTargetTest {

  @Test
  fun `the animation command resolves to the player name`() {
    assertEquals("Steve", animationTargetName("foxac punish Steve"))
  }

  @Test
  fun `spacing, a leading slash and casing do not matter`() {
    assertEquals("Steve", animationTargetName("  /FoxAC   Punish   Steve  "))
  }

  @Test
  fun `the namespaced command is recognised too`() {
    assertEquals("Steve", animationTargetName("foxac:foxac punish Steve"))
  }

  @Test
  fun `the animation argument does not change the resolved target`() {
    assertEquals("Steve", animationTargetName("foxac punish Steve phoenix"))
    assertEquals("Steve", animationTargetName("foxac punish Steve vortex"))
    assertEquals("Steve", animationTargetName("foxac punish Steve tempest"))
    assertEquals("Steve", animationTargetName("  /FoxAC punish Steve VORTEX  "))
  }

  @Test
  fun `the reset subcommand is not an animation`() {
    assertNull(animationTargetName("foxac punish reset Steve"))
    assertNull(animationTargetName("foxac punish RESET Steve"))
  }

  @Test
  fun `other commands are left alone`() {
    assertNull(animationTargetName("kick Steve Enough."))
    assertNull(animationTargetName("foxac punish"))
    assertNull(animationTargetName("foxac"))
    assertNull(animationTargetName(""))
    assertNull(animationTargetName("foxac exempt Steve"))
  }
}
