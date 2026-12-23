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
 * The Tempest show: a storm rune charges under the player while a cloud crown gathers overhead, the
 * player rises through twin electric helices and flickering sky bolts, the crown collapses into a
 * lightning nova and the player falls back inside a crackling storm trail.
 */
@Suppress("MagicNumber", "TooManyFunctions", "LongParameterList", "LongMethod", "LargeClass")
internal class TempestShow : PunishmentShow {
  private var blast: Location? = null

  override fun tick(stage: ShowStage, tick: Int): Boolean {
    if (tick >= ITEM_START_TICK && tick < NOVA_TICK && tick % ITEM_INTERVAL == 0) {
      stage.dropItem()
    }
    return when {
      tick < GATHER_END -> {
        gather(stage, tick)
        false
      }
      tick < ASCENT_END -> {
        ascent(stage, tick)
        false
      }
      tick < NOVA_TICK -> {
        overcharge(stage, tick)
        false
      }
      tick == NOVA_TICK -> {
        nova(stage)
        false
      }
      else -> descent(stage, tick)
    }
  }

  private fun gather(stage: ShowStage, tick: Int) {
    stage.drive(GATHER_LIFT)
    val fx = stage.fx
    val progress = smoothstep(tick / GATHER_END.toDouble())
    val center = stage.center(BODY_HEIGHT)
    drawStormGlyph(stage, tick, progress)
    drawCloudCrown(
      stage,
      center,
      tick,
      CROWN_RADIUS_GATHER * (CROWN_GATHER_START + (1.0 - CROWN_GATHER_START) * progress),
      0.4 + 0.3 * progress,
    )
    drawHelix(stage, center, tick, HELIX_RADIUS, HELIX_HEIGHT, HELIX_TURN, 0.5 + 0.3 * progress)
    if (tick % BOLT_FLICKER_INTERVAL < BOLT_FLICKER_ON_TICKS) {
      drawArcs(stage, center, 1, CROWN_RADIUS_GATHER)
    }
    if (tick == GATHER_STRIKE_TICK) {
      strikeAround(stage, STRIKE_ANGLE_A)
    }
    if (tick % 8 == 0) {
      fx.sound(
        ShowEffects.respawnCharge,
        center,
        0.6f,
        0.55f + progress.toFloat() * 0.35f,
      )
    }
    if (tick % 12 == 0) {
      fx.sound(ShowEffects.beaconActivate, center, 0.5f, 0.55f + progress.toFloat() * 0.3f)
    }
  }

  private fun drawStormGlyph(stage: ShowStage, tick: Int, progress: Double) {
    val fx = stage.fx
    val ground = stage.origin.clone().add(0.0, RUNE_HEIGHT, 0.0)
    val radius = RUNE_MIN_RADIUS + (RUNE_MAX_RADIUS - RUNE_MIN_RADIUS) * progress
    fx.dustRing(
      ground,
      HORIZONTAL_BASIS,
      radius,
      RUNE_OUTER_POINTS,
      ShowEffects.stormCyan,
      tick * RUNE_SPIN,
    )
    fx.dustRing(
      ground,
      HORIZONTAL_BASIS,
      radius * RUNE_INNER_SCALE,
      RUNE_INNER_POINTS,
      ShowEffects.stormViolet,
      -tick * RUNE_SPIN * RUNE_INNER_SPIN,
    )
    for (spoke in 0 until RUNE_SPOKES) {
      val angle = tick * RUNE_SPIN + spoke * TWO_PI / RUNE_SPOKES
      for (pointIndex in 0 until RUNE_SPOKE_POINTS) {
        val fraction = pointIndex / (RUNE_SPOKE_POINTS - 1.0)
        val pointRadius = radius * (RUNE_SPOKE_INNER + RUNE_SPOKE_SPAN * fraction)
        val point = HORIZONTAL_BASIS.point(ground, pointRadius, angle)
        fx.point(
          point,
          if (pointIndex == RUNE_SPOKE_POINTS - 1) {
            ShowEffects.stormWhite
          } else {
            ShowEffects.stormBlue
          },
        )
      }
    }
    if (tick % 3 == 0) {
      fx.burst(
        ShowEffects.electricSpark,
        ground.clone().add(0.0, 0.25, 0.0),
        RUNE_SPARK_COUNT,
        radius * 0.7,
        0.02,
      )
    }
    if (tick % 4 == 0) {
      fx.burst(
        ShowEffects.cloud,
        ground.clone().add(0.0, 0.3, 0.0),
        RUNE_CLOUD_COUNT,
        radius * 0.6,
        0.01,
      )
    }
  }

  private fun ascent(stage: ShowStage, tick: Int) {
    val height = stage.height()
    val rising = height < TARGET_HEIGHT
    stage.drive(if (rising) RISE_SPEED else HOVER_SPEED)
    val progress = smoothstep((tick - GATHER_END).toDouble() / (ASCENT_END - GATHER_END))
    val center = stage.center(BODY_HEIGHT)
    val ease = easeOutCubic(progress)
    val intensity = 0.45 + 0.55 * ease
    drawCloudCrown(
      stage,
      center,
      tick,
      CROWN_RADIUS_FLIGHT * (CROWN_FLIGHT_START + (1.0 - CROWN_FLIGHT_START) * ease),
      intensity,
    )
    drawHelix(stage, center, tick, HELIX_RADIUS, HELIX_HEIGHT, HELIX_TURN, intensity)
    if (tick % BOLT_FLICKER_INTERVAL < BOLT_FLICKER_ON_TICKS) {
      drawArcs(stage, center, ARC_BASE_COUNT, CROWN_RADIUS_FLIGHT)
    }
    if (tick == ASCENT_STRIKE_TICK) {
      strikeAround(stage, STRIKE_ANGLE_B)
    }
    if (tick % 10 == 0) {
      stage.fx.sound(
        ShowEffects.thunder,
        center,
        0.4f,
        0.85f + progress.toFloat() * 0.25f,
      )
    }
    if (tick % 14 == 0) {
      stage.fx.sound(
        ShowEffects.beaconActivate,
        center,
        0.5f,
        0.7f + progress.toFloat() * 0.3f,
      )
    }
    if (tick % 6 == 0) {
      stage.fx.sound(
        ShowEffects.respawnCharge,
        center,
        0.45f,
        0.6f + progress.toFloat() * 0.5f,
      )
    }
  }

  private fun overcharge(stage: ShowStage, tick: Int) {
    stage.drive(HOVER_SPEED)
    val charge = clamp01((tick - ASCENT_END).toDouble() / (NOVA_TICK - ASCENT_END))
    val center = stage.center(BODY_HEIGHT)
    val crownRadius = CROWN_RADIUS_FLIGHT * (1.0 - OVERCHARGE_SHRINK * charge)
    val intensity = 1.0 + 0.6 * charge
    drawCloudCrown(stage, center, tick, crownRadius, intensity)
    drawHelix(
      stage,
      center,
      tick,
      HELIX_RADIUS * (1.0 - OVERCHARGE_HELIX_SHRINK * charge),
      HELIX_HEIGHT,
      HELIX_TURN + charge * HELIX_TURN_BOOST,
      intensity,
    )
    val dense = charge > OVERCHARGE_DENSE_THRESHOLD
    if (dense || tick % BOLT_FLICKER_INTERVAL < BOLT_FLICKER_ON_TICKS) {
      val arcs = ARC_BASE_COUNT + (charge * ARC_CHARGE_EXTRA).toInt()
      drawArcs(stage, center, arcs, crownRadius)
    }
    if (tick == OVERCHARGE_STRIKE_TICK) {
      strikeAround(stage, STRIKE_ANGLE_C)
    }
    if (tick % 3 == 0) {
      stage.fx.sound(
        ShowEffects.respawnCharge,
        center,
        0.9f,
        0.8f + charge.toFloat() * CHARGE_PITCH_RANGE,
      )
    }
    if (tick % 9 == 0) {
      stage.fx.sound(
        ShowEffects.thunder,
        center,
        0.6f,
        1.1f + charge.toFloat() * 0.3f,
      )
    }
  }

  private fun drawCloudCrown(
    stage: ShowStage,
    center: Location,
    tick: Int,
    radius: Double,
    intensity: Double,
  ) {
    val fx = stage.fx
    val crown = center.clone().add(0.0, CROWN_OFFSET, 0.0)
    val spin = tick * CROWN_SPIN * (0.85 + 0.15 * intensity)
    fx.dustRing(
      crown,
      CROWN_BASIS,
      radius,
      CROWN_RING_POINTS,
      ShowEffects.stormCyan,
      spin,
    )
    fx.dustRing(
      crown,
      CROWN_BASIS_B,
      radius * CROWN_INNER_SCALE,
      CROWN_INNER_POINTS,
      ShowEffects.stormViolet,
      -spin * CROWN_INNER_SPIN,
    )
    val step = TWO_PI / CROWN_RING_POINTS
    for (index in 0 until CROWN_RING_POINTS) {
      if (index % CROWN_CLOUD_STEP != 0) {
        continue
      }
      val point = CROWN_BASIS.point(crown, radius, spin + index * step)
      fx.particle(ShowEffects.cloud, point, 2, CLOUD_SPREAD, CLOUD_SPREAD_Y, CLOUD_SPREAD, 0.01)
      if (index % (CROWN_CLOUD_STEP * 2) == 0) {
        fx.particle(
          ShowEffects.largeSmoke,
          point,
          1,
          CLOUD_SPREAD,
          CLOUD_SPREAD_Y,
          CLOUD_SPREAD,
          0.0,
        )
      }
    }
    if (tick % CROWN_SPARK_INTERVAL == 0) {
      fx.burst(
        ShowEffects.electricSpark,
        crown,
        CROWN_SPARK_COUNT,
        radius * CROWN_SPARK_SPREAD,
        0.02,
      )
    }
  }

  @Suppress("LongParameterList")
  private fun drawHelix(
    stage: ShowStage,
    center: Location,
    tick: Int,
    radius: Double,
    height: Double,
    turn: Double,
    intensity: Double,
  ) {
    val fx = stage.fx
    for (strand in 0 until HELIX_STRANDS) {
      for (index in 0 until HELIX_POINTS) {
        val fraction = index / (HELIX_POINTS - 1.0)
        val angle = tick * turn + strand * PI + fraction * HELIX_TWIST
        val pointRadius = radius * (1.0 - HELIX_TAPER * fraction) * (0.85 + 0.15 * intensity)
        val point =
          center
            .clone()
            .add(
              cos(angle) * pointRadius,
              fraction * height - HELIX_BASE_OFFSET,
              sin(angle) * pointRadius,
            )
        val options =
          when {
            fraction < HELIX_WHITE_END -> ShowEffects.stormWhite
            fraction < HELIX_CYAN_END -> ShowEffects.stormCyan
            fraction < HELIX_BLUE_END -> ShowEffects.stormBlue
            else -> ShowEffects.stormViolet
          }
        fx.point(point, options)
        if (index % HELIX_SPARK_STEP == 0) {
          fx.particle(ShowEffects.electricSpark, point)
        }
      }
    }
  }

  private fun drawArcs(stage: ShowStage, center: Location, count: Int, radius: Double) {
    val fx = stage.fx
    for (index in 0 until count) {
      val fromAngle = stage.random.nextDouble(0.0, TWO_PI)
      val toAngle = fromAngle + stage.random.nextDouble(-ARC_ANGLE_SPREAD, ARC_ANGLE_SPREAD)
      val from =
        center
          .clone()
          .add(
            cos(fromAngle) * radius,
            ARC_FROM_HEIGHT,
            sin(fromAngle) * radius,
          )
      val to =
        center
          .clone()
          .add(
            cos(toAngle) * ARC_TO_RADIUS,
            stage.random.nextDouble(ARC_TO_MIN_Y, ARC_TO_MAX_Y),
            sin(toAngle) * ARC_TO_RADIUS,
          )
      val primary = if (index % 2 == 0) ShowEffects.stormWhite else ShowEffects.stormCyan
      drawBolt(stage, from, to, ARC_SEGMENTS, primary, ShowEffects.stormBlue, false)
    }
  }

  @Suppress("LongParameterList")
  private fun drawBolt(
    stage: ShowStage,
    from: Location,
    to: Location,
    segments: Int,
    primary: Particle.DustOptions,
    secondary: Particle.DustOptions,
    fork: Boolean,
  ) {
    val fx = stage.fx
    val random = stage.random
    val dx = to.x - from.x
    val dy = to.y - from.y
    val dz = to.z - from.z
    val horizontal = sqrt(dx * dx + dz * dz)
    val perpendicularX: Double
    val perpendicularZ: Double
    if (horizontal > BOLT_EPSILON) {
      perpendicularX = -dz / horizontal
      perpendicularZ = dx / horizontal
    } else {
      perpendicularX = 1.0
      perpendicularZ = 0.0
    }
    for (index in 0..segments) {
      val fraction = index / segments.toDouble()
      val endpoint = index == 0 || index == segments
      val offset = if (endpoint) 0.0 else random.nextDouble(-BOLT_JITTER, BOLT_JITTER)
      val vertical =
        if (endpoint) 0.0 else random.nextDouble(-BOLT_VERTICAL_JITTER, BOLT_VERTICAL_JITTER)
      val point =
        from
          .clone()
          .add(
            dx * fraction + perpendicularX * offset,
            dy * fraction + vertical,
            dz * fraction + perpendicularZ * offset,
          )
      fx.point(point, if (index % 2 == 0) primary else secondary)
      if (index == segments) {
        fx.particle(ShowEffects.endRod, point)
      }
    }
    if (!fork) {
      return
    }
    val forkFraction = BOLT_FORK_POINT / segments.toDouble()
    val forkBase = from.clone().add(dx * forkFraction, dy * forkFraction, dz * forkFraction)
    val forkEnd =
      forkBase
        .clone()
        .add(
          perpendicularX * BOLT_FORK_LENGTH,
          BOLT_FORK_RISE,
          perpendicularZ * BOLT_FORK_LENGTH,
        )
    for (index in 0..BOLT_FORK_SEGMENTS) {
      val fraction = index / BOLT_FORK_SEGMENTS.toDouble()
      val point =
        forkBase
          .clone()
          .add(
            (forkEnd.x - forkBase.x) * fraction,
            (forkEnd.y - forkBase.y) * fraction,
            (forkEnd.z - forkBase.z) * fraction,
          )
      fx.point(point, secondary)
    }
  }

  private fun strikeAround(stage: ShowStage, angle: Double) {
    val location =
      stage.origin.clone().add(cos(angle) * STRIKE_RADIUS, 0.0, sin(angle) * STRIKE_RADIUS)
    stage.fx.lightning(location)
  }

  private fun nova(stage: ShowStage) {
    val fx = stage.fx
    val center = stage.center(BODY_HEIGHT)
    blast = center.clone()
    fx.burst(ShowEffects.explosionEmitter, center, 1, 0.0)
    fx.burst(ShowEffects.flash, center, 2, 0.0)
    fx.burst(ShowEffects.explosion, center, 18, 2.2)
    fx.burst(ShowEffects.firework, center, 85, 2.5, 0.28)
    fx.burst(ShowEffects.endRod, center, 40, 1.8, 0.1)
    fx.burst(ShowEffects.cloud, center, 30, 2.0, 0.02)
    fx.burst(ShowEffects.electricSpark, center, 50, 2.2, 0.15)
    fx.burst(ShowEffects.crit, center, 35, 2.0, 0.2)
    drawNova(stage, center)
    fx.sound(ShowEffects.explode, center, 2.0f, 0.8f)
    fx.sound(ShowEffects.lightningImpact, center, 1.4f, 0.9f)
    fx.sound(ShowEffects.tridentThunder, center, 1.3f, 0.8f)
    stage.burstItems()
    for (angle in NOVA_STRIKE_ANGLES) {
      strikeAround(stage, angle)
    }
  }

  private fun drawNova(stage: ShowStage, center: Location) {
    val fx = stage.fx
    val rings =
      listOf(
        NovaRing(1.8, ShowEffects.stormWhite, 34),
        NovaRing(2.7, ShowEffects.stormCyan, 40),
        NovaRing(3.6, ShowEffects.stormBlue, 44),
        NovaRing(4.7, ShowEffects.stormViolet, 50),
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
    fx.dustRing(center, VERTICAL_X_BASIS, NOVA_VERTICAL_RADIUS, 28, ShowEffects.stormCyan)
    fx.dustRing(center, VERTICAL_Z_BASIS, NOVA_VERTICAL_RADIUS, 28, ShowEffects.stormViolet)
    for (ray in 0 until NOVA_RAYS) {
      val angle = ray * TWO_PI / NOVA_RAYS
      val from =
        center
          .clone()
          .add(
            cos(angle) * NOVA_BOLT_START,
            sin(angle * NOVA_RAYS_WOBBLE) * NOVA_BOLT_START_Y,
            sin(angle) * NOVA_BOLT_START,
          )
      val to =
        center
          .clone()
          .add(
            cos(angle) * NOVA_BOLT_END,
            sin(angle * NOVA_RAYS_WOBBLE + TWO_PI) * NOVA_BOLT_WAVE,
            sin(angle) * NOVA_BOLT_END,
          )
      val primary = if (ray % 2 == 0) ShowEffects.stormWhite else ShowEffects.stormCyan
      drawBolt(stage, from, to, NOVA_BOLT_SEGMENTS, primary, ShowEffects.stormBlue, true)
    }
  }

  private fun descent(stage: ShowStage, tick: Int): Boolean {
    val fx = stage.fx
    val age = tick - NOVA_TICK
    val burstLocation = blast
    if (burstLocation != null && age <= SHOCKWAVE_TICKS) {
      drawShockwave(stage, burstLocation, age)
    }
    if (stage.height() <= LAND_EPSILON || tick >= DESCENT_END) {
      stage.land()
      landing(stage)
      return true
    }
    stage.drive(-DESCENT_SPEED)
    val center = stage.center(BODY_HEIGHT)
    drawStormTrail(stage, center, tick, age)
    if (age % TRAIL_ARC_INTERVAL == 0) {
      drawArcs(stage, center, 1, TRAIL_ARC_RADIUS)
    }
    if (age % TRAIL_SOUND_INTERVAL == 0) {
      fx.sound(ShowEffects.tridentThunder, center, 0.45f, 1.3f)
    }
    return false
  }

  private fun drawShockwave(stage: ShowStage, center: Location, age: Int) {
    val fx = stage.fx
    val progress = age / SHOCKWAVE_TICKS.toDouble()
    val radius = SHOCKWAVE_MIN_RADIUS + age * SHOCKWAVE_STEP
    val first =
      when {
        progress < SHOCKWAVE_WHITE_END -> ShowEffects.stormWhite
        progress < SHOCKWAVE_CYAN_END -> ShowEffects.stormCyan
        else -> ShowEffects.stormBlue
      }
    val second =
      when {
        progress < SHOCKWAVE_WHITE_END -> ShowEffects.stormCyan
        progress < SHOCKWAVE_CYAN_END -> ShowEffects.stormBlue
        else -> ShowEffects.stormViolet
      }
    val third = if (progress < SHOCKWAVE_CYAN_END) ShowEffects.stormWhite else ShowEffects.stormCyan
    fx.dustRing(center, HORIZONTAL_BASIS, radius, 36, first, age * SHOCKWAVE_PHASE)
    fx.dustRing(
      center,
      HORIZONTAL_BASIS,
      radius * SHOCKWAVE_INNER_SCALE,
      30,
      second,
      -age * SHOCKWAVE_PHASE,
    )
    fx.dustRing(
      center,
      VERTICAL_X_BASIS,
      radius * SHOCKWAVE_TILT_SCALE,
      30,
      third,
      age * SHOCKWAVE_PHASE,
    )
    if (age <= SHOCKWAVE_BOLT_TICKS) {
      for (index in 0 until SHOCKWAVE_BOLTS) {
        val angle = index * TWO_PI / SHOCKWAVE_BOLTS + age * SHOCKWAVE_BOLT_SPIN
        val from =
          center
            .clone()
            .add(
              cos(angle) * radius * SHOCKWAVE_BOLT_START_SCALE,
              sin(angle * SHOCKWAVE_BOLT_WOBBLE) * SHOCKWAVE_BOLT_Y,
              sin(angle) * radius * SHOCKWAVE_BOLT_START_SCALE,
            )
        val to =
          center
            .clone()
            .add(
              cos(angle) * (radius + SHOCKWAVE_BOLT_EXTRA),
              sin(angle * SHOCKWAVE_BOLT_WOBBLE + TWO_PI) * SHOCKWAVE_BOLT_Y,
              sin(angle) * (radius + SHOCKWAVE_BOLT_EXTRA),
            )
        drawBolt(
          stage,
          from,
          to,
          SHOCKWAVE_BOLT_SEGMENTS,
          ShowEffects.stormWhite,
          ShowEffects.stormCyan,
          false,
        )
      }
    }
  }

  private fun drawStormTrail(stage: ShowStage, center: Location, tick: Int, age: Int) {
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
            fraction < TRAIL_WHITE_END -> ShowEffects.stormWhite
            fraction < TRAIL_CYAN_END -> ShowEffects.stormCyan
            fraction < TRAIL_BLUE_END -> ShowEffects.stormBlue
            else -> ShowEffects.stormViolet
          }
        fx.point(point, options)
        if (index % TRAIL_SPARK_STEP == 0) {
          fx.particle(ShowEffects.electricSpark, point)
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
      fx.point(point, if (index % 2 == 0) ShowEffects.stormCyan else ShowEffects.stormWhite)
    }
    for (index in 0 until TRAIL_CLOUDS) {
      val fraction = (index / TRAIL_CLOUDS.toDouble() + age * TRAIL_CLOUD_RISE) % 1.0
      val angle = index * GOLDEN_ANGLE + tick * TRAIL_CLOUD_SPIN
      val radius = TRAIL_CLOUD_MIN_RADIUS + fraction * TRAIL_CLOUD_SPAN
      val point =
        center
          .clone()
          .add(
            cos(angle) * radius,
            TRAIL_BASE_OFFSET + fraction * TRAIL_HEIGHT,
            sin(angle) * radius,
          )
      fx.particle(ShowEffects.cloud, point)
    }
  }

  private fun landing(stage: ShowStage) {
    val fx = stage.fx
    val center = stage.origin.clone().add(0.0, RUNE_HEIGHT, 0.0)
    fx.dustRing(center, HORIZONTAL_BASIS, 1.2, 26, ShowEffects.stormWhite)
    fx.dustRing(center, HORIZONTAL_BASIS, 2.2, 34, ShowEffects.stormCyan, LANDING_PHASE)
    fx.dustRing(center, HORIZONTAL_BASIS, 3.2, 42, ShowEffects.stormBlue, LANDING_PHASE * 2)
    fx.dustRing(center, HORIZONTAL_BASIS, 4.2, 48, ShowEffects.stormViolet, LANDING_PHASE * 3)
    for (ray in 0 until LANDING_RAYS) {
      val angle = ray * TWO_PI / LANDING_RAYS + LANDING_RAY_PHASE
      val from =
        center
          .clone()
          .add(
            cos(angle) * LANDING_RAY_START,
            LANDING_RAY_HEIGHT,
            sin(angle) * LANDING_RAY_START,
          )
      val to =
        center
          .clone()
          .add(
            cos(angle + LANDING_RAY_TWIST) * LANDING_RAY_END,
            LANDING_RAY_HEIGHT,
            sin(angle + LANDING_RAY_TWIST) * LANDING_RAY_END,
          )
      drawBolt(
        stage,
        from,
        to,
        LANDING_RAY_SEGMENTS,
        ShowEffects.stormWhite,
        ShowEffects.stormCyan,
        false,
      )
    }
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
            fraction < LANDING_PILLAR_WHITE_END -> ShowEffects.stormWhite
            fraction < LANDING_PILLAR_CYAN_END -> ShowEffects.stormCyan
            fraction < LANDING_PILLAR_BLUE_END -> ShowEffects.stormBlue
            else -> ShowEffects.stormViolet
          }
        fx.point(point, options)
        if (index % LANDING_PILLAR_SPARK_STEP == 0) {
          fx.particle(ShowEffects.electricSpark, point)
        }
      }
    }
    fx.burst(ShowEffects.flash, center, 1, 0.0)
    fx.burst(ShowEffects.cloud, center, 20, 1.8, 0.02)
    fx.burst(ShowEffects.endRod, center, 35, 1.8, 0.12)
    fx.burst(ShowEffects.firework, center, 35, 2.0, 0.14)
    fx.burst(ShowEffects.electricSpark, center, 30, 2.0, 0.1)
    fx.sound(ShowEffects.explode, center, 1.0f, 1.1f)
    fx.sound(ShowEffects.lightningImpact, center, 0.8f, 1.2f)
    strikeAround(stage, STRIKE_ANGLE_LANDING)
  }

  private data class NovaRing(
    val radius: Double,
    val options: Particle.DustOptions,
    val points: Int,
  )

  private companion object {
    private const val GATHER_END = 24
    private const val ASCENT_END = 72
    private const val NOVA_TICK = 96
    private const val DESCENT_END = 146

    private const val TARGET_HEIGHT = 8.5
    private const val GATHER_LIFT = 0.03
    private const val RISE_SPEED = 0.32
    private const val HOVER_SPEED = 0.0
    private const val DESCENT_SPEED = 0.38
    private const val LAND_EPSILON = 0.3

    private const val ITEM_START_TICK = 8
    private const val ITEM_INTERVAL = 3
    private const val CHARGE_PITCH_RANGE = 1.0f

    private const val RUNE_HEIGHT = 0.08
    private const val RUNE_MIN_RADIUS = 0.8
    private const val RUNE_MAX_RADIUS = 1.8
    private const val RUNE_OUTER_POINTS = 32
    private const val RUNE_INNER_POINTS = 24
    private const val RUNE_INNER_SCALE = 0.62
    private const val RUNE_SPIN = 0.024
    private const val RUNE_INNER_SPIN = 1.4
    private const val RUNE_SPOKES = 6
    private const val RUNE_SPOKE_POINTS = 5
    private const val RUNE_SPOKE_INNER = 0.68
    private const val RUNE_SPOKE_SPAN = 0.27
    private const val RUNE_SPARK_COUNT = 4
    private const val RUNE_CLOUD_COUNT = 2

    private const val CROWN_OFFSET = 3.2
    private const val CROWN_RADIUS_GATHER = 2.6
    private const val CROWN_GATHER_START = 0.78
    private const val CROWN_RADIUS_FLIGHT = 2.7
    private const val CROWN_FLIGHT_START = 0.55
    private const val CROWN_RING_POINTS = 20
    private const val CROWN_INNER_POINTS = 14
    private const val CROWN_INNER_SCALE = 0.78
    private const val CROWN_INNER_SPIN = 1.3
    private const val CROWN_SPIN = 0.075
    private const val CROWN_CLOUD_STEP = 4
    private const val CLOUD_SPREAD = 0.15
    private const val CLOUD_SPREAD_Y = 0.08
    private const val CROWN_SPARK_INTERVAL = 4
    private const val CROWN_SPARK_COUNT = 3
    private const val CROWN_SPARK_SPREAD = 0.7

    private const val HELIX_STRANDS = 2
    private const val HELIX_POINTS = 16
    private const val HELIX_RADIUS = 1.7
    private const val HELIX_HEIGHT = 3.2
    private const val HELIX_TURN = 0.45
    private const val HELIX_TURN_BOOST = 0.7
    private const val HELIX_TWIST = 4.8
    private const val HELIX_TAPER = 0.35
    private const val HELIX_BASE_OFFSET = 0.8
    private const val HELIX_WHITE_END = 0.25
    private const val HELIX_CYAN_END = 0.55
    private const val HELIX_BLUE_END = 0.8
    private const val HELIX_SPARK_STEP = 4

    private const val BOLT_FLICKER_INTERVAL = 4
    private const val BOLT_FLICKER_ON_TICKS = 2
    private const val BOLT_EPSILON = 0.0001
    private const val BOLT_JITTER = 0.45
    private const val BOLT_VERTICAL_JITTER = 0.25
    private const val BOLT_FORK_POINT = 3
    private const val BOLT_FORK_LENGTH = 0.65
    private const val BOLT_FORK_RISE = 0.3
    private const val BOLT_FORK_SEGMENTS = 2

    private const val ARC_BASE_COUNT = 2
    private const val ARC_CHARGE_EXTRA = 3
    private const val ARC_ANGLE_SPREAD = 1.1
    private const val ARC_FROM_HEIGHT = 3.0
    private const val ARC_TO_RADIUS = 0.55
    private const val ARC_TO_MIN_Y = -0.4
    private const val ARC_TO_MAX_Y = 1.2
    private const val ARC_SEGMENTS = 6

    private const val OVERCHARGE_SHRINK = 0.42
    private const val OVERCHARGE_HELIX_SHRINK = 0.35
    private const val OVERCHARGE_DENSE_THRESHOLD = 0.65

    private const val STRIKE_RADIUS = 2.8
    private const val STRIKE_ANGLE_A = 0.8
    private const val STRIKE_ANGLE_B = 2.7
    private const val STRIKE_ANGLE_C = 4.4
    private const val STRIKE_ANGLE_LANDING = 5.7
    private const val GATHER_STRIKE_TICK = 12
    private const val ASCENT_STRIKE_TICK = 48
    private const val OVERCHARGE_STRIKE_TICK = 86

    private const val NOVA_RING_PHASE = 0.25
    private const val NOVA_VERTICAL_RADIUS = 2.4
    private const val NOVA_RAYS = 12
    private const val NOVA_BOLT_START = 0.6
    private const val NOVA_BOLT_END = 4.8
    private const val NOVA_BOLT_START_Y = 0.4
    private const val NOVA_BOLT_WAVE = 0.5
    private const val NOVA_RAYS_WOBBLE = 3.0
    private const val NOVA_BOLT_SEGMENTS = 6

    private const val SHOCKWAVE_TICKS = 18
    private const val SHOCKWAVE_MIN_RADIUS = 0.9
    private const val SHOCKWAVE_STEP = 0.52
    private const val SHOCKWAVE_PHASE = 0.05
    private const val SHOCKWAVE_INNER_SCALE = 0.8
    private const val SHOCKWAVE_TILT_SCALE = 0.9
    private const val SHOCKWAVE_WHITE_END = 0.33
    private const val SHOCKWAVE_CYAN_END = 0.66
    private const val SHOCKWAVE_BOLT_TICKS = 7
    private const val SHOCKWAVE_BOLTS = 4
    private const val SHOCKWAVE_BOLT_SPIN = 0.12
    private const val SHOCKWAVE_BOLT_START_SCALE = 0.85
    private const val SHOCKWAVE_BOLT_EXTRA = 1.0
    private const val SHOCKWAVE_BOLT_Y = 0.4
    private const val SHOCKWAVE_BOLT_WOBBLE = 3.0
    private const val SHOCKWAVE_BOLT_SEGMENTS = 5

    private const val TRAIL_ARC_INTERVAL = 4
    private const val TRAIL_ARC_RADIUS = 1.4
    private const val TRAIL_SOUND_INTERVAL = 6
    private const val TRAIL_STRANDS = 2
    private const val TRAIL_POINTS = 15
    private const val TRAIL_TURN = 0.48
    private const val TRAIL_TWIST = 4.8
    private const val TRAIL_RADIUS = 0.95
    private const val TRAIL_NEAR_SCALE = 0.35
    private const val TRAIL_WIDEN = 0.85
    private const val TRAIL_BASE_OFFSET = 0.2
    private const val TRAIL_HEIGHT = 4.2
    private const val TRAIL_SPARK_STEP = 4
    private const val TRAIL_WHITE_END = 0.2
    private const val TRAIL_CYAN_END = 0.45
    private const val TRAIL_BLUE_END = 0.72
    private const val TRAIL_SPARKS = 10
    private const val TRAIL_SPARK_SPIN = 0.23
    private const val TRAIL_SPARK_RISE = 0.05
    private const val TRAIL_SPARK_MIN_RADIUS = 0.4
    private const val TRAIL_SPARK_SPAN = 1.8
    private const val TRAIL_CLOUDS = 6
    private const val TRAIL_CLOUD_RISE = 0.04
    private const val TRAIL_CLOUD_SPIN = 0.15
    private const val TRAIL_CLOUD_MIN_RADIUS = 0.5
    private const val TRAIL_CLOUD_SPAN = 1.2

    private const val LANDING_PHASE = 0.2
    private const val LANDING_RAYS = 8
    private const val LANDING_RAY_PHASE = 0.3
    private const val LANDING_RAY_START = 0.7
    private const val LANDING_RAY_END = 3.6
    private const val LANDING_RAY_HEIGHT = 0.15
    private const val LANDING_RAY_TWIST = 0.25
    private const val LANDING_RAY_SEGMENTS = 5
    private const val LANDING_PILLAR_STRANDS = 2
    private const val LANDING_PILLAR_POINTS = 16
    private const val LANDING_PILLAR_TWIST = 5.5
    private const val LANDING_PILLAR_RADIUS = 0.85
    private const val LANDING_PILLAR_TAPER = 0.5
    private const val LANDING_PILLAR_HEIGHT = 4.5
    private const val LANDING_PILLAR_WHITE_END = 0.25
    private const val LANDING_PILLAR_CYAN_END = 0.5
    private const val LANDING_PILLAR_BLUE_END = 0.75
    private const val LANDING_PILLAR_SPARK_STEP = 5

    private val NOVA_STRIKE_ANGLES = doubleArrayOf(0.9, 4.0)
    private val HORIZONTAL_BASIS = ringBasis(0.0, 0.0)
    private val VERTICAL_X_BASIS = ringBasis(PI / 2.0, 0.0)
    private val VERTICAL_Z_BASIS = ringBasis(PI / 2.0, PI / 2.0)
    private val CROWN_BASIS = ringBasis(0.25, 0.0)
    private val CROWN_BASIS_B = ringBasis(0.35, 0.6)
  }
}
