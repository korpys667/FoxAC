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
import org.bukkit.Location

/**
 * The Phoenix show: a burning rune wakes under the player, two huge particle wings unfold while the
 * player rises, the wings beat and gather motes into a solar flare at the apex, then the player
 * dives back through the shockwave and lands in a ring of embers.
 */
@Suppress("MagicNumber", "TooManyFunctions", "LongParameterList")
internal class PhoenixShow : PunishmentShow {
  private var blast: Location? = null

  override fun tick(stage: ShowStage, tick: Int): Boolean {
    if (tick >= ITEM_START_TICK && tick < FLARE_TICK && tick % ITEM_INTERVAL == 0) {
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
      tick < FLARE_TICK -> {
        apex(stage, tick)
        false
      }
      tick == FLARE_TICK -> {
        flare(stage)
        false
      }
      else -> descent(stage, tick)
    }
  }

  private fun ignition(stage: ShowStage, tick: Int) {
    stage.drive(IGNITION_LIFT)
    val fx = stage.fx
    val center = stage.center(BODY_HEIGHT)
    val progress = smoothstep(tick / IGNITION_END.toDouble())
    drawRune(stage, tick, progress)
    drawSpiralColumn(stage, center, tick, IGNITION_RADIUS, IGNITION_COLUMN_HEIGHT, 0.7)
    drawRisingSparks(stage, center, tick, 0.8)
    if (tick % 6 == 0) {
      fx.sound(
        ShowEffects.respawnCharge,
        center,
        0.65f,
        0.55f + progress.toFloat() * CHARGE_PITCH_RANGE,
      )
    }
    if (tick % 12 == 0) {
      fx.sound(ShowEffects.blazeShoot, center, 0.55f, 0.75f)
    }
  }

  private fun drawRune(stage: ShowStage, tick: Int, progress: Double) {
    val fx = stage.fx
    val ground = stage.origin.clone().add(0.0, RUNE_HEIGHT, 0.0)
    val radius = RUNE_MIN_RADIUS + (RUNE_MAX_RADIUS - RUNE_MIN_RADIUS) * progress
    fx.dustRing(
      ground,
      HORIZONTAL_BASIS,
      radius,
      RUNE_OUTER_POINTS,
      ShowEffects.phoenixOrange,
      tick * RUNE_SPIN,
    )
    fx.dustRing(
      ground,
      HORIZONTAL_BASIS,
      radius * RUNE_INNER_SCALE,
      RUNE_INNER_POINTS,
      ShowEffects.phoenixGold,
      -tick * RUNE_SPIN * RUNE_INNER_SPIN,
    )
    val spokeStep = TWO_PI / RUNE_SPOKES
    for (spoke in 0 until RUNE_SPOKES) {
      val angle = tick * RUNE_SPIN + spoke * spokeStep
      for (pointIndex in 0 until RUNE_SPOKE_POINTS) {
        val fraction = pointIndex / (RUNE_SPOKE_POINTS - 1.0)
        val pointRadius = radius * (RUNE_SPOKE_INNER + RUNE_SPOKE_SPAN * fraction)
        val point = HORIZONTAL_BASIS.point(ground, pointRadius, angle)
        val options =
          if (pointIndex == RUNE_SPOKE_POINTS - 1) {
            ShowEffects.phoenixWhite
          } else {
            ShowEffects.phoenixGold
          }
        fx.point(point, options)
      }
    }
    if (tick % 3 == 0) {
      fx.burst(
        ShowEffects.enchant,
        ground.clone().add(0.0, 0.4, 0.0),
        RUNE_ENCHANT_COUNT,
        radius * 0.6,
        0.02,
      )
    }
    if (tick % 4 == 0) {
      fx.burst(
        ShowEffects.flame,
        ground.clone().add(0.0, 0.15, 0.0),
        RUNE_FLAME_COUNT,
        radius * 0.55,
        0.01,
      )
    }
  }

  private fun ascent(stage: ShowStage, tick: Int) {
    val height = stage.height()
    val rising = height < TARGET_HEIGHT
    stage.drive(if (rising) RISE_SPEED else HOVER_SPEED)
    val progress = smoothstep((tick - IGNITION_END).toDouble() / (ASCENT_END - IGNITION_END))
    val center = stage.center(BODY_HEIGHT)
    val wingScale = WING_MIN_SCALE + (1.0 - WING_MIN_SCALE) * easeOutCubic(progress)
    drawWings(stage, center, tick * WING_FLAP_SPEED, wingScale)
    drawSpiralColumn(stage, center, tick, FLIGHT_RADIUS, FLIGHT_COLUMN_HEIGHT, 0.7 + 0.3 * progress)
    drawRisingSparks(stage, center, tick, 1.0 + progress * 0.7)
    if (tick % 8 == 0) {
      stage.fx.sound(
        ShowEffects.dragonFlap,
        center,
        0.75f,
        0.8f + progress.toFloat() * 0.3f,
      )
    }
    if (tick % 12 == 0) {
      stage.fx.sound(
        ShowEffects.blazeShoot,
        center,
        0.55f,
        0.7f + progress.toFloat() * 0.35f,
      )
    }
  }

  private fun apex(stage: ShowStage, tick: Int) {
    stage.drive(HOVER_SPEED)
    val charge = clamp01((tick - ASCENT_END).toDouble() / (FLARE_TICK - ASCENT_END))
    val center = stage.center(BODY_HEIGHT)
    val wingScale = 1.0 + 0.06 * sin(tick * WING_BREATH_SPEED)
    val flapPhase = tick * (WING_FLAP_SPEED + charge * WING_FLAP_BOOST)
    drawWings(stage, center, flapPhase, wingScale)
    drawSpiralColumn(
      stage,
      center,
      tick,
      FLIGHT_RADIUS * (1.0 - CHARGE_INFLOW_SHRINK * charge),
      FLIGHT_COLUMN_HEIGHT,
      1.0,
    )
    drawChargeMotes(stage, center, tick, charge)
    if (tick % 4 == 0) {
      stage.fx.sound(
        ShowEffects.respawnCharge,
        center,
        0.9f,
        0.8f + charge.toFloat() * CHARGE_APEX_PITCH,
      )
    }
    if (tick % 10 == 0) {
      stage.fx.sound(ShowEffects.dragonFlap, center, 0.85f, 1.1f)
    }
  }

  private fun drawWings(stage: ShowStage, center: Location, flapPhase: Double, scale: Double) {
    val fx = stage.fx
    val yaw = Math.toRadians(stage.player.location.yaw.toDouble())
    val rightX = -cos(yaw)
    val rightZ = -sin(yaw)
    val backX = sin(yaw)
    val backZ = -cos(yaw)
    val flap = sin(flapPhase)
    for (side in SIDES) {
      drawWingBone(fx, center, side, flap, scale, rightX, rightZ, backX, backZ)
      drawWingFeathers(fx, center, side, flap, scale, rightX, rightZ, backX, backZ)
    }
  }

  @Suppress("LongParameterList")
  private fun drawWingBone(
    fx: Fx,
    center: Location,
    side: Int,
    flap: Double,
    scale: Double,
    rightX: Double,
    rightZ: Double,
    backX: Double,
    backZ: Double,
  ) {
    for (index in 0..WING_BONE_POINTS) {
      val t = index / WING_BONE_POINTS.toDouble()
      val localX = side * (WING_ROOT_X + WING_SPAN * t) * scale
      val localY =
        (WING_ROOT_Y + WING_LIFT * sin(t * PI * WING_ARCH) - WING_DROOP * t * t) * scale +
          flap * WING_FLAP_LIFT * t
      val localZ = (-WING_ROOT_BACK - WING_BACK * t) * scale
      val point = wingPoint(center, localX, localY, localZ, rightX, rightZ, backX, backZ)
      fx.point(point, if (t < WING_WHITE_END) ShowEffects.phoenixWhite else ShowEffects.phoenixGold)
      if (index % WING_FLAME_STEP == 0) {
        fx.particle(ShowEffects.flame, point)
      }
      if (index == WING_BONE_POINTS) {
        fx.burst(ShowEffects.firework, point, 3, 0.08, 0.01)
      }
    }
  }

  @Suppress("LongParameterList")
  private fun drawWingFeathers(
    fx: Fx,
    center: Location,
    side: Int,
    flap: Double,
    scale: Double,
    rightX: Double,
    rightZ: Double,
    backX: Double,
    backZ: Double,
  ) {
    for (feather in 0 until FEATHER_COUNT) {
      val attach = FEATHER_START + feather * (FEATHER_SPAN / (FEATHER_COUNT - 1))
      val baseY =
        WING_ROOT_Y + WING_LIFT * sin(attach * PI * WING_ARCH) - WING_DROOP * attach * attach
      val baseZ = -WING_ROOT_BACK - WING_BACK * attach
      val length = (FEATHER_LENGTH - FEATHER_TAPER * attach) * scale
      for (pointIndex in 1..FEATHER_POINTS) {
        val fraction = pointIndex / FEATHER_POINTS.toDouble()
        val localX = side * (WING_ROOT_X + WING_SPAN * attach + FEATHER_SWEEP * fraction) * scale
        val localY =
          (baseY - length * fraction - FEATHER_CURL * fraction * fraction +
            flap * WING_FLAP_LIFT * attach) * scale
        val localZ = (baseZ - FEATHER_BACK * fraction) * scale
        val point = wingPoint(center, localX, localY, localZ, rightX, rightZ, backX, backZ)
        val options =
          when {
            fraction < FEATHER_GOLD_END -> ShowEffects.phoenixGold
            fraction < FEATHER_ORANGE_END -> ShowEffects.phoenixOrange
            else -> ShowEffects.phoenixRed
          }
        fx.point(point, options)
        if (pointIndex == FEATHER_POINTS && feather % WING_FLAME_FEATHER_STEP == 0) {
          fx.particle(ShowEffects.flame, point)
        }
      }
    }
  }

  private fun wingPoint(
    center: Location,
    localX: Double,
    localY: Double,
    localZ: Double,
    rightX: Double,
    rightZ: Double,
    backX: Double,
    backZ: Double,
  ): Location =
    center
      .clone()
      .add(
        rightX * localX + backX * localZ,
        localY,
        rightZ * localX + backZ * localZ,
      )

  private fun drawSpiralColumn(
    stage: ShowStage,
    center: Location,
    tick: Int,
    radius: Double,
    height: Double,
    intensity: Double,
  ) {
    val fx = stage.fx
    for (strand in 0 until SPIRAL_STRANDS) {
      for (index in 0 until SPIRAL_POINTS) {
        val fraction = index / (SPIRAL_POINTS - 1.0)
        val angle = tick * SPIRAL_TURN + strand * PI + fraction * SPIRAL_TWIST
        val pointRadius = radius * (1.0 - SPIRAL_TAPER * fraction) * (0.75 + 0.25 * intensity)
        val point =
          center
            .clone()
            .add(
              cos(angle) * pointRadius,
              fraction * height - SPIRAL_BASE_OFFSET,
              sin(angle) * pointRadius,
            )
        val options =
          when {
            fraction < SPIRAL_WHITE_END -> ShowEffects.phoenixWhite
            fraction < SPIRAL_GOLD_END -> ShowEffects.phoenixGold
            else -> ShowEffects.phoenixOrange
          }
        fx.point(point, options)
        if (index % SPIRAL_FLAME_STEP == 0) {
          fx.particle(ShowEffects.flame, point)
        }
      }
    }
  }

  private fun drawRisingSparks(stage: ShowStage, center: Location, tick: Int, intensity: Double) {
    val fx = stage.fx
    for (index in 0 until SPARK_COUNT) {
      val fraction = (index / SPARK_COUNT.toDouble() + tick * SPARK_RISE_SPEED) % 1.0
      val angle = index * GOLDEN_ANGLE + tick * SPARK_SPIN
      val radius = (SPARK_MIN_RADIUS + SPARK_RADIUS_SPAN * fraction) * intensity
      val point =
        center
          .clone()
          .add(
            cos(angle) * radius,
            -SPARK_BASE_OFFSET + fraction * SPARK_HEIGHT,
            sin(angle) * radius,
          )
      fx.point(point, if (index % 2 == 0) ShowEffects.phoenixGold else ShowEffects.phoenixOrange)
    }
  }

  private fun drawChargeMotes(stage: ShowStage, center: Location, tick: Int, charge: Double) {
    val fx = stage.fx
    for (index in 0 until CHARGE_MOTES) {
      val angle = tick * MOTE_SPIN + index * GOLDEN_ANGLE
      val fraction = (index / CHARGE_MOTES.toDouble() + tick * MOTE_INFLOW) % 1.0
      val radius =
        MOTE_MAX_RADIUS * (1.0 - fraction) * (1.0 - MOTE_CHARGE_SHRINK * charge) + MOTE_MIN_RADIUS
      val point =
        center
          .clone()
          .add(
            cos(angle) * radius,
            sin(angle * MOTE_WOBBLE + index) * MOTE_HEIGHT * (1.0 - fraction) + MOTE_Y_OFFSET,
            sin(angle) * radius,
          )
      val options =
        when (index % MOTE_COLOR_CYCLE) {
          0 -> ShowEffects.phoenixWhite
          1 -> ShowEffects.phoenixGold
          else -> ShowEffects.phoenixOrange
        }
      fx.point(point, options)
    }
    if (tick % MOTE_RING_INTERVAL == 0) {
      val radius = MOTE_MAX_RADIUS * (1.0 - charge * 0.5)
      fx.dustRing(
        center,
        HORIZONTAL_BASIS,
        radius,
        MOTE_RING_POINTS,
        ShowEffects.phoenixWhite,
        tick * MOTE_RING_SPIN,
      )
    }
    if (tick % MOTE_BURST_INTERVAL == 0) {
      fx.burst(ShowEffects.reversePortal, center, 2, 0.45, 0.02)
    }
  }

  private fun flare(stage: ShowStage) {
    val fx = stage.fx
    val center = stage.center(BODY_HEIGHT)
    blast = center.clone()
    fx.burst(ShowEffects.explosionEmitter, center, 1, 0.0)
    fx.burst(ShowEffects.flash, center, 2, 0.0)
    fx.burst(ShowEffects.explosion, center, 18, 2.4)
    fx.burst(ShowEffects.firework, center, 90, 2.4, 0.25)
    fx.burst(ShowEffects.flame, center, 70, 1.9, 0.08)
    fx.burst(ShowEffects.soulFlame, center, 35, 1.5, 0.05)
    fx.burst(ShowEffects.lava, center, 18, 1.2)
    fx.burst(ShowEffects.crit, center, 40, 2.2, 0.2)
    drawFlareRings(fx, center)
    fx.sound(ShowEffects.explode, center, 2.0f, 0.75f)
    fx.sound(ShowEffects.dragonGrowl, center, 1.2f, 1.1f)
    fx.sound(ShowEffects.fireworkBlast, center, 1.4f, 0.9f)
    fx.sound(ShowEffects.blazeHurt, center, 1.3f, 0.8f)
    stage.burstItems()
  }

  private fun drawFlareRings(fx: Fx, center: Location) {
    val rings =
      listOf(
        FlareRing(1.7, ShowEffects.phoenixWhite, 30),
        FlareRing(2.6, ShowEffects.phoenixGold, 36),
        FlareRing(3.5, ShowEffects.phoenixOrange, 40),
        FlareRing(4.4, ShowEffects.phoenixRed, 44),
      )
    rings.forEachIndexed { index, ring ->
      fx.dustRing(
        center,
        HORIZONTAL_BASIS,
        ring.radius,
        ring.points,
        ring.options,
        index * FLARE_RING_PHASE,
      )
    }
    fx.dustRing(center, VERTICAL_X_BASIS, FLARE_VERTICAL_RADIUS, 30, ShowEffects.phoenixGold)
    fx.dustRing(center, VERTICAL_Z_BASIS, FLARE_VERTICAL_RADIUS, 30, ShowEffects.phoenixOrange)
    for (ray in 0 until FLARE_RAYS) {
      val angle = ray * TWO_PI / FLARE_RAYS
      val cosAngle = cos(angle)
      val sinAngle = sin(angle)
      for (index in 1..FLARE_RAY_POINTS) {
        val fraction = index / FLARE_RAY_POINTS.toDouble()
        val radius = FLARE_RAY_MIN_RADIUS + fraction * FLARE_RAY_SPAN
        val point =
          center
            .clone()
            .add(
              cosAngle * radius,
              sin(angle * FLARE_RAY_WOBBLE + fraction * TWO_PI) * FLARE_RAY_WAVE,
              sinAngle * radius,
            )
        val options =
          when {
            fraction < FLARE_RAY_WHITE_END -> ShowEffects.phoenixWhite
            fraction < FLARE_RAY_GOLD_END -> ShowEffects.phoenixGold
            else -> ShowEffects.phoenixOrange
          }
        fx.point(point, options)
      }
    }
  }

  private fun descent(stage: ShowStage, tick: Int): Boolean {
    val fx = stage.fx
    val age = tick - FLARE_TICK
    val burstLocation = blast
    if (burstLocation != null && age <= SHOCKWAVE_TICKS) {
      drawShockwave(fx, burstLocation, age)
    }
    if (stage.height() <= LAND_EPSILON || tick >= DESCENT_END) {
      stage.land()
      landing(stage)
      return true
    }
    stage.drive(-DESCENT_SPEED)
    val center = stage.center(BODY_HEIGHT)
    drawWake(stage, center, tick, age)
    if (age % WAKE_SOUND_INTERVAL == 0) {
      fx.sound(ShowEffects.fireworkTwinkle, center, 0.55f, 1.3f)
    }
    return false
  }

  private fun drawShockwave(fx: Fx, center: Location, age: Int) {
    val progress = age / SHOCKWAVE_TICKS.toDouble()
    val radius = SHOCKWAVE_MIN_RADIUS + age * SHOCKWAVE_STEP
    val horizontal =
      when {
        progress < SHOCKWAVE_WHITE_END -> ShowEffects.phoenixWhite
        progress < SHOCKWAVE_GOLD_END -> ShowEffects.phoenixGold
        else -> ShowEffects.phoenixOrange
      }
    fx.dustRing(center, HORIZONTAL_BASIS, radius, 36, horizontal, age * SHOCKWAVE_PHASE)
    fx.dustRing(
      center,
      VERTICAL_X_BASIS,
      radius * SHOCKWAVE_VERTICAL_SCALE,
      30,
      if (progress < SHOCKWAVE_GOLD_END) ShowEffects.phoenixGold else ShowEffects.phoenixRed,
      age * SHOCKWAVE_PHASE,
    )
  }

  private fun drawWake(stage: ShowStage, center: Location, tick: Int, age: Int) {
    val fx = stage.fx
    for (strand in 0 until WAKE_STRANDS) {
      for (index in 0 until WAKE_POINTS) {
        val fraction = index / (WAKE_POINTS - 1.0)
        val angle = tick * WAKE_TURN + strand * PI + fraction * WAKE_TWIST
        val radius = WAKE_RADIUS * (WAKE_NEAR_SCALE + WAKE_WIDEN * fraction)
        val point =
          center
            .clone()
            .add(
              cos(angle) * radius,
              WAKE_BASE_OFFSET + fraction * WAKE_HEIGHT,
              sin(angle) * radius,
            )
        val options =
          when {
            fraction < WAKE_WHITE_END -> ShowEffects.phoenixWhite
            fraction < WAKE_GOLD_END -> ShowEffects.phoenixGold
            fraction < WAKE_ORANGE_END -> ShowEffects.phoenixOrange
            else -> ShowEffects.phoenixRed
          }
        fx.point(point, options)
        if (index % WAKE_FLAME_STEP == 0) {
          fx.particle(ShowEffects.flame, point)
        }
      }
    }
    for (index in 0 until WAKE_SPARKS) {
      val angle = index * GOLDEN_ANGLE + tick * WAKE_SPARK_SPIN
      val fraction = (index / WAKE_SPARKS.toDouble() + age * WAKE_SPARK_RISE) % 1.0
      val radius = WAKE_SPARK_MIN_RADIUS + fraction * WAKE_SPARK_SPAN
      val point =
        center
          .clone()
          .add(
            cos(angle) * radius,
            WAKE_BASE_OFFSET + fraction * WAKE_HEIGHT,
            sin(angle) * radius,
          )
      fx.point(
        point,
        if (index % 2 == 0) ShowEffects.phoenixEmber else ShowEffects.phoenixOrange,
      )
    }
  }

  private fun landing(stage: ShowStage) {
    val fx = stage.fx
    val center = stage.origin.clone().add(0.0, RUNE_HEIGHT, 0.0)
    fx.dustRing(center, HORIZONTAL_BASIS, 1.2, 26, ShowEffects.phoenixWhite)
    fx.dustRing(center, HORIZONTAL_BASIS, 2.1, 34, ShowEffects.phoenixGold, LANDING_PHASE)
    fx.dustRing(center, HORIZONTAL_BASIS, 3.0, 42, ShowEffects.phoenixOrange, LANDING_PHASE * 2)
    fx.dustRing(center, HORIZONTAL_BASIS, 3.8, 48, ShowEffects.phoenixRed, LANDING_PHASE * 3)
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
            fraction < LANDING_PILLAR_GOLD_END -> ShowEffects.phoenixWhite
            fraction < LANDING_PILLAR_ORANGE_END -> ShowEffects.phoenixGold
            else -> ShowEffects.phoenixOrange
          }
        fx.point(point, options)
        if (index % LANDING_PILLAR_FLAME_STEP == 0) {
          fx.particle(ShowEffects.flame, point)
        }
      }
    }
    fx.burst(ShowEffects.flash, center, 1, 0.0)
    fx.burst(ShowEffects.firework, center, 40, 2.0, 0.15)
    fx.burst(ShowEffects.flame, center, 30, 1.2, 0.06)
    fx.burst(ShowEffects.crit, center, 20, 1.8, 0.12)
    fx.sound(ShowEffects.explode, center, 1.0f, 1.15f)
    fx.sound(ShowEffects.fireworkTwinkle, center, 1.0f, 0.9f)
    fx.sound(ShowEffects.beaconPower, center, 0.8f, 1.3f)
  }

  private data class FlareRing(
    val radius: Double,
    val options: org.bukkit.Particle.DustOptions,
    val points: Int,
  )

  private companion object {
    private const val IGNITION_END = 24
    private const val ASCENT_END = 70
    private const val FLARE_TICK = 96
    private const val DESCENT_END = 140

    private const val TARGET_HEIGHT = 8.0
    private const val IGNITION_LIFT = 0.035
    private const val RISE_SPEED = 0.30
    private const val HOVER_SPEED = 0.0
    private const val DESCENT_SPEED = 0.34
    private const val LAND_EPSILON = 0.3

    private const val ITEM_START_TICK = 8
    private const val ITEM_INTERVAL = 3

    private const val CHARGE_PITCH_RANGE = 0.35f
    private const val CHARGE_APEX_PITCH = 0.9f

    private const val RUNE_HEIGHT = 0.08
    private const val RUNE_MIN_RADIUS = 1.2
    private const val RUNE_MAX_RADIUS = 1.7
    private const val RUNE_OUTER_POINTS = 30
    private const val RUNE_INNER_POINTS = 22
    private const val RUNE_INNER_SCALE = 0.62
    private const val RUNE_SPIN = 0.025
    private const val RUNE_INNER_SPIN = 1.4
    private const val RUNE_SPOKES = 8
    private const val RUNE_SPOKE_POINTS = 5
    private const val RUNE_SPOKE_INNER = 0.68
    private const val RUNE_SPOKE_SPAN = 0.27
    private const val RUNE_ENCHANT_COUNT = 4
    private const val RUNE_FLAME_COUNT = 3

    private const val WING_MIN_SCALE = 0.12
    private const val WING_SPAN = 4.7
    private const val WING_LIFT = 2.15
    private const val WING_ARCH = 0.68
    private const val WING_DROOP = 0.3
    private const val WING_ROOT_X = 0.25
    private const val WING_ROOT_Y = 0.35
    private const val WING_ROOT_BACK = 0.2
    private const val WING_BACK = 0.55
    private const val WING_FLAP_LIFT = 0.55
    private const val WING_FLAP_SPEED = 0.24
    private const val WING_FLAP_BOOST = 0.25
    private const val WING_BREATH_SPEED = 0.35
    private const val WING_BONE_POINTS = 26
    private const val WING_WHITE_END = 0.55
    private const val WING_FLAME_STEP = 5
    private const val FEATHER_COUNT = 6
    private const val FEATHER_POINTS = 8
    private const val FEATHER_START = 0.26
    private const val FEATHER_SPAN = 0.66
    private const val FEATHER_LENGTH = 1.9
    private const val FEATHER_TAPER = 0.7
    private const val FEATHER_SWEEP = 0.2
    private const val FEATHER_BACK = 1.15
    private const val FEATHER_CURL = 0.3
    private const val FEATHER_GOLD_END = 0.42
    private const val FEATHER_ORANGE_END = 0.76
    private const val WING_FLAME_FEATHER_STEP = 2

    private const val SPIRAL_STRANDS = 2
    private const val SPIRAL_POINTS = 15
    private const val SPIRAL_TURN = 0.34
    private const val SPIRAL_TWIST = 5.2
    private const val SPIRAL_TAPER = 0.35
    private const val SPIRAL_BASE_OFFSET = 0.75
    private const val SPIRAL_WHITE_END = 0.3
    private const val SPIRAL_GOLD_END = 0.65
    private const val SPIRAL_FLAME_STEP = 5

    private const val IGNITION_RADIUS = 0.7
    private const val IGNITION_COLUMN_HEIGHT = 1.6
    private const val FLIGHT_RADIUS = 0.9
    private const val FLIGHT_COLUMN_HEIGHT = 2.6
    private const val CHARGE_INFLOW_SHRINK = 0.3

    private const val SPARK_COUNT = 12
    private const val SPARK_RISE_SPEED = 0.03
    private const val SPARK_SPIN = 0.11
    private const val SPARK_MIN_RADIUS = 0.8
    private const val SPARK_RADIUS_SPAN = 1.2
    private const val SPARK_BASE_OFFSET = 0.8
    private const val SPARK_HEIGHT = 3.2

    private const val CHARGE_MOTES = 24
    private const val MOTE_SPIN = 0.15
    private const val MOTE_INFLOW = 0.018
    private const val MOTE_MAX_RADIUS = 4.4
    private const val MOTE_MIN_RADIUS = 0.15
    private const val MOTE_CHARGE_SHRINK = 0.65
    private const val MOTE_WOBBLE = 1.7
    private const val MOTE_HEIGHT = 1.6
    private const val MOTE_Y_OFFSET = 0.8
    private const val MOTE_COLOR_CYCLE = 3
    private const val MOTE_RING_INTERVAL = 6
    private const val MOTE_RING_POINTS = 28
    private const val MOTE_RING_SPIN = 0.08
    private const val MOTE_BURST_INTERVAL = 5

    private const val FLARE_RING_PHASE = 0.25
    private const val FLARE_VERTICAL_RADIUS = 2.4
    private const val FLARE_RAYS = 16
    private const val FLARE_RAY_POINTS = 7
    private const val FLARE_RAY_MIN_RADIUS = 0.7
    private const val FLARE_RAY_SPAN = 4.2
    private const val FLARE_RAY_WOBBLE = 3.0
    private const val FLARE_RAY_WAVE = 0.45
    private const val FLARE_RAY_WHITE_END = 0.35
    private const val FLARE_RAY_GOLD_END = 0.7

    private const val SHOCKWAVE_TICKS = 14
    private const val SHOCKWAVE_MIN_RADIUS = 0.9
    private const val SHOCKWAVE_STEP = 0.55
    private const val SHOCKWAVE_PHASE = 0.06
    private const val SHOCKWAVE_VERTICAL_SCALE = 0.85
    private const val SHOCKWAVE_WHITE_END = 0.35
    private const val SHOCKWAVE_GOLD_END = 0.7

    private const val WAKE_SOUND_INTERVAL = 6
    private const val WAKE_STRANDS = 2
    private const val WAKE_POINTS = 15
    private const val WAKE_TURN = 0.42
    private const val WAKE_TWIST = 4.8
    private const val WAKE_RADIUS = 0.95
    private const val WAKE_NEAR_SCALE = 0.35
    private const val WAKE_WIDEN = 0.85
    private const val WAKE_BASE_OFFSET = 0.2
    private const val WAKE_HEIGHT = 4.4
    private const val WAKE_FLAME_STEP = 5
    private const val WAKE_WHITE_END = 0.25
    private const val WAKE_GOLD_END = 0.55
    private const val WAKE_ORANGE_END = 0.8
    private const val WAKE_SPARKS = 10
    private const val WAKE_SPARK_SPIN = 0.21
    private const val WAKE_SPARK_RISE = 0.045
    private const val WAKE_SPARK_MIN_RADIUS = 0.5
    private const val WAKE_SPARK_SPAN = 2.0

    private const val LANDING_PHASE = 0.2
    private const val LANDING_PILLAR_STRANDS = 2
    private const val LANDING_PILLAR_POINTS = 16
    private const val LANDING_PILLAR_TWIST = 5.5
    private const val LANDING_PILLAR_RADIUS = 0.7
    private const val LANDING_PILLAR_TAPER = 0.5
    private const val LANDING_PILLAR_HEIGHT = 4.5
    private const val LANDING_PILLAR_GOLD_END = 0.35
    private const val LANDING_PILLAR_ORANGE_END = 0.7
    private const val LANDING_PILLAR_FLAME_STEP = 5

    private val SIDES = intArrayOf(-1, 1)
    private val HORIZONTAL_BASIS = ringBasis(0.0, 0.0)
    private val VERTICAL_X_BASIS = ringBasis(PI / 2.0, 0.0)
    private val VERTICAL_Z_BASIS = ringBasis(PI / 2.0, PI / 2.0)
  }
}
