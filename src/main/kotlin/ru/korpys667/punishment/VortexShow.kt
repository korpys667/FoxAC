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

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.bukkit.Location
import org.bukkit.Particle

/**
 * The Vortex show: a distortion rune opens below the player, tilted accretion rings appear and spin
 * up while three inward spiral arms feed them, the rings collapse into a singularity and detonate
 * in a supernova, then the player spirals back down inside a violet wake.
 */
@Suppress("MagicNumber", "TooManyFunctions")
internal class VortexShow : PunishmentShow {
  private var blast: Location? = null

  override fun tick(stage: ShowStage, tick: Int): Boolean {
    if (tick >= ITEM_START_TICK && tick < COLLAPSE_END && tick % ITEM_INTERVAL == 0) {
      stage.dropItem()
    }
    return when {
      tick < IGNITION_END -> {
        ignition(stage, tick)
        false
      }
      tick < ASCENT_END -> {
        ascent(stage, tick)
        false
      }
      tick < COLLAPSE_END -> {
        collapse(stage, tick)
        false
      }
      tick == COLLAPSE_END -> {
        detonate(stage)
        false
      }
      else -> descent(stage, tick)
    }
  }

  private fun ignition(stage: ShowStage, tick: Int) {
    stage.drive(IGNITION_LIFT)
    val fx = stage.fx
    val progress = smoothstep(tick / IGNITION_END.toDouble())
    drawDistortionRune(stage, tick, progress)
    drawInflow(stage, stage.center(GLOW_CENTER_HEIGHT), tick, 0.85, progress * 0.5)
    drawCore(stage, stage.center(BODY_HEIGHT), tick)
    if (tick % 8 == 0) {
      fx.sound(
        ShowEffects.portalAmbient,
        stage.center(BODY_HEIGHT),
        0.75f,
        0.6f + progress.toFloat() * 0.4f,
      )
    }
    if (tick % 12 == 0) {
      fx.sound(
        ShowEffects.beaconActivate,
        stage.center(BODY_HEIGHT),
        0.55f,
        0.5f + progress.toFloat() * 0.4f,
      )
    }
  }

  private fun drawDistortionRune(stage: ShowStage, tick: Int, progress: Double) {
    val fx = stage.fx
    val ground = stage.origin.clone().add(0.0, RUNE_HEIGHT, 0.0)
    val radius = RUNE_MIN_RADIUS + (RUNE_MAX_RADIUS - RUNE_MIN_RADIUS) * progress
    fx.dustRing(
      ground,
      HORIZONTAL_BASIS,
      radius,
      RUNE_OUTER_POINTS,
      ShowEffects.vortexViolet,
      tick * RUNE_SPIN,
    )
    fx.dustRing(
      ground,
      HORIZONTAL_BASIS,
      radius * RUNE_INNER_SCALE,
      RUNE_INNER_POINTS,
      ShowEffects.vortexCyan,
      -tick * RUNE_SPIN * RUNE_INNER_SPIN,
    )
    for (spoke in 0 until RUNE_SPOKES) {
      val angle = tick * RUNE_SPIN + spoke * TWO_PI / RUNE_SPOKES
      for (pointIndex in 0 until RUNE_SPOKE_POINTS) {
        val fraction = pointIndex / (RUNE_SPOKE_POINTS - 1.0)
        val pointRadius = radius * (RUNE_SPOKE_INNER + RUNE_SPOKE_SPAN * fraction)
        val point = HORIZONTAL_BASIS.point(ground, pointRadius, angle + fraction * RUNE_SPOKE_TWIST)
        fx.point(
          point,
          if (pointIndex == RUNE_SPOKE_POINTS - 1) {
            ShowEffects.vortexWhite
          } else {
            ShowEffects.vortexCyan
          },
        )
      }
    }
    if (tick % 3 == 0) {
      fx.burst(
        ShowEffects.portal,
        ground.clone().add(0.0, 0.35, 0.0),
        RUNE_PORTAL_COUNT,
        radius * 0.7,
        0.02,
      )
    }
  }

  private fun ascent(stage: ShowStage, tick: Int) {
    val height = stage.height()
    val rising = height < TARGET_HEIGHT
    stage.drive(if (rising) RISE_SPEED else HOVER_SPEED)
    val progress = smoothstep((tick - IGNITION_END).toDouble() / (ASCENT_END - IGNITION_END))
    val center = stage.center(BODY_HEIGHT)
    val scale = ACCRETION_MIN_SCALE + (1.0 - ACCRETION_MIN_SCALE) * easeOutCubic(progress)
    val speedMultiplier = ACCRETION_BASE_SPEED + progress * ACCRETION_SPEED_GAIN
    drawAccretion(stage, center, tick, scale, speedMultiplier)
    drawInflow(stage, center, tick, scale, progress)
    drawCore(stage, center, tick)
    if (tick % 16 == 0) {
      stage.fx.sound(
        ShowEffects.portalAmbient,
        center,
        0.7f,
        0.7f + progress.toFloat() * 0.45f,
      )
    }
    if (tick % 20 == 0) {
      stage.fx.sound(
        ShowEffects.beaconPower,
        center,
        0.65f,
        0.7f + progress.toFloat() * 0.4f,
      )
    }
    if (tick % 8 == 0) {
      stage.fx.sound(
        ShowEffects.respawnCharge,
        center,
        0.6f,
        0.65f + progress.toFloat() * 0.5f,
      )
    }
  }

  private fun collapse(stage: ShowStage, tick: Int) {
    stage.drive(HOVER_SPEED)
    val charge = clamp01((tick - ASCENT_END).toDouble() / (COLLAPSE_END - ASCENT_END))
    val center = stage.center(BODY_HEIGHT)
    val scale = 1.0 - COLLAPSE_SHRINK * charge * charge
    val speedMultiplier = COLLAPSE_BASE_SPEED + charge * COLLAPSE_SPEED_BOOST
    drawAccretion(stage, center, tick, scale, speedMultiplier)
    drawInflow(stage, center, tick, 1.0 - COLLAPSE_INFLOW_SHRINK * charge, charge)
    drawCore(stage, center, tick)
    if (tick % COLLAPSE_PULSE_INTERVAL == 0) {
      stage.fx.dustRing(
        center,
        HORIZONTAL_BASIS,
        COLLAPSE_PULSE_RADIUS * (1.0 - charge) + COLLAPSE_PULSE_MIN,
        COLLAPSE_PULSE_POINTS,
        ShowEffects.vortexWhite,
        tick * COLLAPSE_PULSE_SPIN,
      )
    }
    if (tick % 3 == 0) {
      stage.fx.sound(
        ShowEffects.respawnCharge,
        center,
        0.95f,
        0.8f + charge.toFloat() * CHARGE_PITCH_RANGE,
      )
    }
    if (tick % 9 == 0) {
      stage.fx.sound(
        ShowEffects.portalAmbient,
        center,
        0.8f,
        1.2f + charge.toFloat() * 0.5f,
      )
    }
  }

  private fun drawAccretion(
    stage: ShowStage,
    center: Location,
    tick: Int,
    scale: Double,
    speedMultiplier: Double,
  ) {
    val fx = stage.fx
    for (ring in RINGS) {
      val radius = ring.radius * scale
      val phase = ring.phase + tick * ring.speed * speedMultiplier
      fx.dustRing(center, ring.basis, radius, ring.points, ring.options, phase)
      val step = TWO_PI / ring.points
      for (index in 0 until ring.points) {
        if (index % ACCRETION_SPARK_STEP == 0) {
          fx.particle(
            ShowEffects.endRod,
            ring.basis.point(center, radius, phase + index * step),
          )
        }
      }
    }
  }

  private fun drawInflow(
    stage: ShowStage,
    center: Location,
    tick: Int,
    radiusScale: Double,
    intensity: Double,
  ) {
    val fx = stage.fx
    for (arm in 0 until INFLOW_ARMS) {
      val armOffset = arm * TWO_PI / INFLOW_ARMS + tick * INFLOW_ARM_SPIN
      for (index in 0 until INFLOW_POINTS) {
        val fraction = (index / INFLOW_POINTS.toDouble() + tick * INFLOW_FLOW) % 1.0
        val radius = (INFLOW_MAX_RADIUS * (1.0 - fraction) + INFLOW_MIN_RADIUS) * radiusScale
        val angle = armOffset + fraction * INFLOW_TWIST
        val point = INFLOW_BASIS.point(center, radius, angle)
        point.y += sin(angle * INFLOW_WOBBLE + arm) * INFLOW_Y_WAVE
        val options =
          when {
            fraction < INFLOW_FAR_END -> ShowEffects.vortexMagenta
            fraction < INFLOW_MID_END -> ShowEffects.vortexViolet
            fraction < INFLOW_NEAR_END -> ShowEffects.vortexCyan
            else -> ShowEffects.vortexWhite
          }
        fx.point(point, options)
        if (index % INFLOW_PORTAL_STEP == 0 && intensity > 0.15) {
          fx.particle(ShowEffects.reversePortal, point)
        }
      }
    }
  }

  private fun drawCore(stage: ShowStage, center: Location, tick: Int) {
    val fx = stage.fx
    fx.particle(ShowEffects.reversePortal, center, 3, 0.45, 0.7, 0.45, 0.02)
    fx.particle(ShowEffects.witch, center, 2, 0.5, 0.6, 0.5, 0.0)
    if (tick % 2 == 0) {
      fx.burst(ShowEffects.endRod, center, 1, 0.25, 0.01)
    }
  }

  private fun detonate(stage: ShowStage) {
    val fx = stage.fx
    val center = stage.center(BODY_HEIGHT)
    blast = center.clone()
    fx.burst(ShowEffects.explosionEmitter, center, 1, 0.0)
    fx.burst(ShowEffects.flash, center, 2, 0.0)
    fx.burst(ShowEffects.explosion, center, 16, 2.0)
    fx.burst(ShowEffects.firework, center, 80, 2.6, 0.28)
    fx.burst(ShowEffects.reversePortal, center, 70, 1.7, 0.35)
    fx.burst(ShowEffects.portal, center, 50, 1.4, 0.25)
    fx.burst(ShowEffects.endRod, center, 35, 2.0, 0.08)
    fx.burst(ShowEffects.dragonBreath, center, 25, 1.2, 0.1)
    fx.burst(ShowEffects.crit, center, 40, 2.0, 0.25)
    drawSupernova(fx, center)
    fx.sound(ShowEffects.explode, center, 2.0f, 0.65f)
    fx.sound(ShowEffects.thunder, center, 1.1f, 1.2f)
    fx.sound(ShowEffects.dragonGrowl, center, 1.1f, 0.9f)
    fx.sound(ShowEffects.portalTrigger, center, 1.4f, 0.7f)
    stage.burstItems()
  }

  private fun drawSupernova(fx: Fx, center: Location) {
    val rings =
      listOf(
        NovaRing(1.6, ShowEffects.vortexWhite, 32),
        NovaRing(2.5, ShowEffects.vortexCyan, 38),
        NovaRing(3.6, ShowEffects.vortexViolet, 44),
        NovaRing(4.8, ShowEffects.vortexMagenta, 50),
      )
    rings.forEachIndexed { index, ring ->
      fx.dustRing(
        center,
        HORIZONTAL_BASIS,
        ring.radius,
        ring.points,
        ring.options,
        index * NOVA_RING_PHASE,
      )
    }
    fx.dustRing(center, VERTICAL_X_BASIS, NOVA_VERTICAL_RADIUS, 32, ShowEffects.vortexCyan)
    fx.dustRing(center, VERTICAL_Z_BASIS, NOVA_VERTICAL_RADIUS, 32, ShowEffects.vortexViolet)
    for (index in 0 until NOVA_SPHERE_POINTS) {
      val fraction = index / NOVA_SPHERE_POINTS.toDouble()
      val radius = NOVA_MIN_RADIUS + fraction * NOVA_RADIUS_SPAN
      val angle = index * GOLDEN_ANGLE
      val vertical = 1.0 - 2.0 * ((index + 0.5) / NOVA_SPHERE_POINTS)
      val horizontal = sqrt(1.0 - vertical * vertical)
      val point =
        center
          .clone()
          .add(
            cos(angle) * horizontal * radius,
            vertical * radius,
            sin(angle) * horizontal * radius,
          )
      val options =
        when (index % NOVA_COLOR_CYCLE) {
          0 -> ShowEffects.vortexWhite
          1 -> ShowEffects.vortexCyan
          2 -> ShowEffects.vortexViolet
          else -> ShowEffects.vortexMagenta
        }
      fx.point(point, options)
    }
  }

  private fun descent(stage: ShowStage, tick: Int): Boolean {
    val fx = stage.fx
    val age = tick - COLLAPSE_END
    val burstLocation = blast
    if (burstLocation != null && age <= SHOCKWAVE_TICKS) {
      drawShockwave(fx, burstLocation, age)
    }
    if (stage.height() <= LAND_EPSILON || tick >= DESCENT_END) {
      stage.land()
      landing(stage)
      return true
    }
    stage.driveOrbit(-DESCENT_SPEED, ORBIT_SPEED, ORBIT_PULL)
    val center = stage.center(BODY_HEIGHT)
    drawSpiralTrail(stage, center, tick, age)
    if (age % TRAIL_SOUND_INTERVAL == 0) {
      fx.sound(ShowEffects.portalAmbient, center, 0.55f, 1.35f)
    }
    if (age % TRAIL_TELEPORT_INTERVAL == 0) {
      fx.sound(ShowEffects.endermanTeleport, center, 0.45f, 1.0f)
    }
    return false
  }

  private fun drawShockwave(fx: Fx, center: Location, age: Int) {
    val progress = age / SHOCKWAVE_TICKS.toDouble()
    val radius = SHOCKWAVE_MIN_RADIUS + age * SHOCKWAVE_STEP
    val first =
      when {
        progress < SHOCKWAVE_WHITE_END -> ShowEffects.vortexWhite
        progress < SHOCKWAVE_CYAN_END -> ShowEffects.vortexCyan
        else -> ShowEffects.vortexViolet
      }
    val second =
      when {
        progress < SHOCKWAVE_WHITE_END -> ShowEffects.vortexCyan
        progress < SHOCKWAVE_CYAN_END -> ShowEffects.vortexViolet
        else -> ShowEffects.vortexMagenta
      }
    val third =
      if (progress < SHOCKWAVE_CYAN_END) ShowEffects.vortexWhite else ShowEffects.vortexCyan
    fx.dustRing(center, HORIZONTAL_BASIS, radius, 38, first, age * SHOCKWAVE_PHASE)
    fx.dustRing(
      center,
      HORIZONTAL_BASIS,
      radius * SHOCKWAVE_INNER_SCALE,
      32,
      second,
      -age * SHOCKWAVE_PHASE,
    )
    fx.dustRing(
      center,
      VERTICAL_X_BASIS,
      radius * SHOCKWAVE_TILT_SCALE,
      32,
      third,
      age * SHOCKWAVE_PHASE,
    )
  }

  private fun drawSpiralTrail(stage: ShowStage, center: Location, tick: Int, age: Int) {
    val fx = stage.fx
    for (strand in 0 until TRAIL_STRANDS) {
      for (index in 0 until TRAIL_POINTS) {
        val fraction = index / (TRAIL_POINTS - 1.0)
        val angle = tick * TRAIL_TURN + strand * PI + fraction * TRAIL_TWIST
        val radius = TRAIL_RADIUS * (TRAIL_NEAR_SCALE + TRAIL_WIDEN * fraction)
        val point =
          center
            .clone()
            .add(
              cos(angle) * radius,
              TRAIL_BASE_OFFSET + fraction * TRAIL_HEIGHT,
              sin(angle) * radius,
            )
        val options =
          when {
            fraction < TRAIL_WHITE_END -> ShowEffects.vortexWhite
            fraction < TRAIL_CYAN_END -> ShowEffects.vortexCyan
            fraction < TRAIL_VIOLET_END -> ShowEffects.vortexViolet
            else -> ShowEffects.vortexMagenta
          }
        fx.point(point, options)
        if (index % TRAIL_PORTAL_STEP == 0) {
          fx.particle(ShowEffects.reversePortal, point)
        }
      }
    }
    for (index in 0 until TRAIL_SPARKS) {
      val angle = index * GOLDEN_ANGLE + tick * TRAIL_SPARK_SPIN
      val fraction = (index / TRAIL_SPARKS.toDouble() + age * TRAIL_SPARK_RISE) % 1.0
      val radius = TRAIL_SPARK_MIN_RADIUS + fraction * TRAIL_SPARK_SPAN
      val point =
        center
          .clone()
          .add(
            cos(angle) * radius,
            TRAIL_BASE_OFFSET + fraction * TRAIL_HEIGHT,
            sin(angle) * radius,
          )
      fx.point(point, if (index % 2 == 0) ShowEffects.vortexCyan else ShowEffects.vortexViolet)
    }
  }

  private fun landing(stage: ShowStage) {
    val fx = stage.fx
    val center = stage.origin.clone().add(0.0, RUNE_HEIGHT, 0.0)
    fx.dustRing(center, HORIZONTAL_BASIS, 1.2, 26, ShowEffects.vortexWhite)
    fx.dustRing(center, HORIZONTAL_BASIS, 2.1, 34, ShowEffects.vortexCyan, LANDING_PHASE)
    fx.dustRing(center, HORIZONTAL_BASIS, 3.0, 42, ShowEffects.vortexViolet, LANDING_PHASE * 2)
    fx.dustRing(
      center,
      HORIZONTAL_BASIS,
      3.8,
      48,
      ShowEffects.vortexMagenta,
      LANDING_PHASE * 3,
    )
    for (strand in 0 until LANDING_PILLAR_STRANDS) {
      for (index in 0 until LANDING_PILLAR_POINTS) {
        val fraction = index / (LANDING_PILLAR_POINTS - 1.0)
        val angle = strand * PI + fraction * LANDING_PILLAR_TWIST
        val radius = LANDING_PILLAR_RADIUS * (1.0 - LANDING_PILLAR_TAPER * fraction)
        val point =
          center
            .clone()
            .add(
              cos(angle) * radius,
              fraction * LANDING_PILLAR_HEIGHT,
              sin(angle) * radius,
            )
        val options =
          when {
            fraction < LANDING_PILLAR_WHITE_END -> ShowEffects.vortexWhite
            fraction < LANDING_PILLAR_CYAN_END -> ShowEffects.vortexCyan
            else -> ShowEffects.vortexViolet
          }
        fx.point(point, options)
        if (index % LANDING_PILLAR_SPARK_STEP == 0) {
          fx.particle(ShowEffects.endRod, point)
        }
      }
    }
    fx.burst(ShowEffects.flash, center, 1, 0.0)
    fx.burst(ShowEffects.reversePortal, center, 30, 1.8, 0.2)
    fx.burst(ShowEffects.endRod, center, 30, 1.6, 0.08)
    fx.burst(ShowEffects.firework, center, 30, 1.8, 0.12)
    fx.sound(ShowEffects.endermanTeleport, center, 1.0f, 0.7f)
    fx.sound(ShowEffects.explode, center, 0.9f, 1.25f)
    fx.sound(ShowEffects.fireworkTwinkle, center, 0.9f, 0.8f)
  }

  private data class AccretionRing(
    val radius: Double,
    val basis: RingBasis,
    val speed: Double,
    val phase: Double,
    val options: Particle.DustOptions,
    val points: Int,
  )

  private data class NovaRing(
    val radius: Double,
    val options: Particle.DustOptions,
    val points: Int,
  )

  private companion object {
    private const val IGNITION_END = 24
    private const val ASCENT_END = 72
    private const val COLLAPSE_END = 98
    private const val DESCENT_END = 144

    private const val TARGET_HEIGHT = 8.0
    private const val IGNITION_LIFT = 0.03
    private const val RISE_SPEED = 0.30
    private const val HOVER_SPEED = 0.0
    private const val DESCENT_SPEED = 0.36
    private const val ORBIT_SPEED = 0.16
    private const val ORBIT_PULL = 0.10
    private const val LAND_EPSILON = 0.3

    private const val ITEM_START_TICK = 8
    private const val ITEM_INTERVAL = 3
    private const val GLOW_CENTER_HEIGHT = 0.9

    private const val RUNE_HEIGHT = 0.08
    private const val RUNE_MIN_RADIUS = 0.8
    private const val RUNE_MAX_RADIUS = 1.8
    private const val RUNE_OUTER_POINTS = 32
    private const val RUNE_INNER_POINTS = 24
    private const val RUNE_INNER_SCALE = 0.62
    private const val RUNE_SPIN = 0.022
    private const val RUNE_INNER_SPIN = 1.4
    private const val RUNE_SPOKES = 6
    private const val RUNE_SPOKE_POINTS = 5
    private const val RUNE_SPOKE_INNER = 0.68
    private const val RUNE_SPOKE_SPAN = 0.27
    private const val RUNE_SPOKE_TWIST = 0.5
    private const val RUNE_PORTAL_COUNT = 4

    private const val ACCRETION_MIN_SCALE = 0.25
    private const val ACCRETION_BASE_SPEED = 0.55
    private const val ACCRETION_SPEED_GAIN = 0.75
    private const val ACCRETION_SPARK_STEP = 8

    private const val COLLAPSE_SHRINK = 0.78
    private const val COLLAPSE_BASE_SPEED = 1.3
    private const val COLLAPSE_SPEED_BOOST = 4.0
    private const val COLLAPSE_INFLOW_SHRINK = 0.4
    private const val COLLAPSE_PULSE_INTERVAL = 2
    private const val COLLAPSE_PULSE_RADIUS = 3.5
    private const val COLLAPSE_PULSE_MIN = 0.2
    private const val COLLAPSE_PULSE_POINTS = 36
    private const val COLLAPSE_PULSE_SPIN = 0.3
    private const val CHARGE_PITCH_RANGE = 1.0f

    private const val INFLOW_ARMS = 3
    private const val INFLOW_POINTS = 11
    private const val INFLOW_ARM_SPIN = 0.06
    private const val INFLOW_FLOW = 0.018
    private const val INFLOW_MAX_RADIUS = 3.5
    private const val INFLOW_MIN_RADIUS = 0.15
    private const val INFLOW_TWIST = 5.0
    private const val INFLOW_WOBBLE = 1.4
    private const val INFLOW_Y_WAVE = 0.22
    private const val INFLOW_PORTAL_STEP = 6
    private const val INFLOW_FAR_END = 0.3
    private const val INFLOW_MID_END = 0.6
    private const val INFLOW_NEAR_END = 0.82

    private const val NOVA_RING_PHASE = 0.25
    private const val NOVA_VERTICAL_RADIUS = 2.5
    private const val NOVA_SPHERE_POINTS = 120
    private const val NOVA_MIN_RADIUS = 2.8
    private const val NOVA_RADIUS_SPAN = 2.4
    private const val NOVA_COLOR_CYCLE = 4

    private const val SHOCKWAVE_TICKS = 18
    private const val SHOCKWAVE_MIN_RADIUS = 0.8
    private const val SHOCKWAVE_STEP = 0.48
    private const val SHOCKWAVE_PHASE = 0.05
    private const val SHOCKWAVE_INNER_SCALE = 0.8
    private const val SHOCKWAVE_TILT_SCALE = 0.9
    private const val SHOCKWAVE_WHITE_END = 0.33
    private const val SHOCKWAVE_CYAN_END = 0.66

    private const val TRAIL_SOUND_INTERVAL = 6
    private const val TRAIL_TELEPORT_INTERVAL = 9
    private const val TRAIL_STRANDS = 2
    private const val TRAIL_POINTS = 15
    private const val TRAIL_TURN = 0.45
    private const val TRAIL_TWIST = 4.8
    private const val TRAIL_RADIUS = 0.95
    private const val TRAIL_NEAR_SCALE = 0.35
    private const val TRAIL_WIDEN = 0.85
    private const val TRAIL_BASE_OFFSET = 0.2
    private const val TRAIL_HEIGHT = 4.2
    private const val TRAIL_PORTAL_STEP = 5
    private const val TRAIL_WHITE_END = 0.25
    private const val TRAIL_CYAN_END = 0.5
    private const val TRAIL_VIOLET_END = 0.78
    private const val TRAIL_SPARKS = 10
    private const val TRAIL_SPARK_SPIN = 0.23
    private const val TRAIL_SPARK_RISE = 0.05
    private const val TRAIL_SPARK_MIN_RADIUS = 0.4
    private const val TRAIL_SPARK_SPAN = 1.8

    private const val LANDING_PHASE = 0.2
    private const val LANDING_PILLAR_STRANDS = 2
    private const val LANDING_PILLAR_POINTS = 16
    private const val LANDING_PILLAR_TWIST = 5.5
    private const val LANDING_PILLAR_RADIUS = 0.8
    private const val LANDING_PILLAR_TAPER = 0.55
    private const val LANDING_PILLAR_HEIGHT = 4.5
    private const val LANDING_PILLAR_WHITE_END = 0.3
    private const val LANDING_PILLAR_CYAN_END = 0.68
    private const val LANDING_PILLAR_SPARK_STEP = 5

    private val HORIZONTAL_BASIS = ringBasis(0.0, 0.0)
    private val VERTICAL_X_BASIS = ringBasis(PI / 2.0, 0.0)
    private val VERTICAL_Z_BASIS = ringBasis(PI / 2.0, PI / 2.0)
    private val INFLOW_BASIS = ringBasis(0.35, 0.0)
    private val RINGS =
      listOf(
        AccretionRing(
          1.35,
          ringBasis(0.35, 0.0),
          0.11,
          0.0,
          ShowEffects.vortexViolet,
          20,
        ),
        AccretionRing(
          2.2,
          ringBasis(1.15, 0.35),
          0.075,
          1.7,
          ShowEffects.vortexCyan,
          30,
        ),
        AccretionRing(
          3.0,
          ringBasis(-1.0, 0.8),
          -0.055,
          3.4,
          ShowEffects.vortexMagenta,
          40,
        ),
        AccretionRing(
          1.85,
          ringBasis(0.65, -0.95),
          0.09,
          5.0,
          ShowEffects.vortexWhite,
          26,
        ),
      )
  }
}
