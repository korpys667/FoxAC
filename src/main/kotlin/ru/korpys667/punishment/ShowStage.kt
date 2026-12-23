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

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.entity.Player
import org.bukkit.util.Vector

internal const val TWO_PI = 6.283185307179586
internal const val GOLDEN_ANGLE = 2.399963229728653
internal const val BODY_HEIGHT = 1.0

internal const val HORIZONTAL_PULL = 0.12
private const val MIN_ORBIT_DISTANCE = 0.05

/**
 * One show instance is created per run, so a show may keep small per-run state like its blast
 * point.
 */
internal interface PunishmentShow {
  /** Advances the show by one tick and returns true on the tick the player has landed. */
  fun tick(stage: ShowStage, tick: Int): Boolean
}

/** Per-run context shared by the show implementations. */
@Suppress("TooManyFunctions")
internal class ShowStage(
  val player: Player,
  val origin: Location,
  val random: Random,
  val fx: Fx,
  private val itemDropper: () -> Unit,
  private val itemBurst: () -> Unit,
) {
  fun height(): Double = player.location.y - origin.y

  fun center(verticalOffset: Double = BODY_HEIGHT): Location =
    player.location.clone().add(0.0, verticalOffset, 0.0)

  fun drive(vertical: Double, pull: Double = HORIZONTAL_PULL) {
    val location = player.location
    val dx = (origin.x - location.x) * pull
    val dz = (origin.z - location.z) * pull
    player.velocity = Vector(dx, vertical, dz)
  }

  fun driveOrbit(vertical: Double, tangentSpeed: Double, pull: Double) {
    val location = player.location
    val dx = location.x - origin.x
    val dz = location.z - origin.z
    val distance = sqrt(dx * dx + dz * dz)
    val tangentX: Double
    val tangentZ: Double
    if (distance > MIN_ORBIT_DISTANCE) {
      tangentX = -dz / distance
      tangentZ = dx / distance
    } else {
      tangentX = 1.0
      tangentZ = 0.0
    }
    player.velocity =
      Vector(tangentX * tangentSpeed - dx * pull, vertical, tangentZ * tangentSpeed - dz * pull)
  }

  fun dropItem() {
    itemDropper()
  }

  fun burstItems() {
    itemBurst()
  }

  fun land() {
    val destination = origin.clone()
    destination.yaw = player.location.yaw
    destination.pitch = player.location.pitch
    player.teleport(destination)
  }
}

/**
 * Two orthonormal vectors spanning a plane tilted by [tiltX] and [tiltZ] radians. Keeping the basis
 * precomputed makes drawing a ring just a pair of multiplications per point.
 */
internal class RingBasis(private val u: Vector, private val v: Vector) {
  fun point(center: Location, radius: Double, angle: Double): Location {
    val c = cos(angle) * radius
    val s = sin(angle) * radius
    return center.clone().add(u.x * c + v.x * s, u.y * c + v.y * s, u.z * c + v.z * s)
  }
}

internal fun ringBasis(tiltX: Double, tiltZ: Double): RingBasis {
  val u = Vector(cos(tiltZ), sin(tiltZ), 0.0)
  val v = Vector(sin(tiltX) * sin(tiltZ), -sin(tiltX) * cos(tiltZ), cos(tiltX))
  return RingBasis(u, v)
}

@Suppress("LongParameterList")
internal fun Fx.dustRing(
  center: Location,
  basis: RingBasis,
  radius: Double,
  points: Int,
  options: Particle.DustOptions,
  phase: Double = 0.0,
) {
  val step = TWO_PI / points
  repeat(points) { index ->
    val point = basis.point(center, radius, phase + index * step)
    dust(point, options)
  }
}

internal fun clamp01(value: Double): Double = value.coerceIn(0.0, 1.0)

@Suppress("MagicNumber")
internal fun smoothstep(value: Double): Double {
  val t = clamp01(value)
  return t * t * (3.0 - 2.0 * t)
}

internal fun easeOutCubic(value: Double): Double {
  val t = 1.0 - clamp01(value)
  return 1.0 - t * t * t
}
