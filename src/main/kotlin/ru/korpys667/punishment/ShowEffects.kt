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

import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.SoundCategory
import org.bukkit.World

/**
 * Particle, sound and color constants resolved by name at runtime.
 *
 * Several particles and sounds were renamed after 1.16, so every lookup accepts the modern name
 * first and falls back to the legacy one that the user's paper-1.16.5 server knows. Missing effects
 * resolve to null and are skipped, which keeps the show running on any server version.
 */
@Suppress("TooManyFunctions", "MagicNumber")
internal object ShowEffects {
  val endRod = particle("END_ROD")
  val flame = particle("FLAME")
  val soulFlame = particle("SOUL_FIRE_FLAME", "FLAME")
  val firework = particle("FIREWORK", "FIREWORKS_SPARK")
  val crit = particle("CRIT")
  val enchant = particle("ENCHANT", "ENCHANTMENT_TABLE")
  val witch = particle("SPELL_WITCH", "WITCH")
  val portal = particle("PORTAL")
  val reversePortal = particle("REVERSE_PORTAL", "PORTAL")
  val dragonBreath = particle("DRAGON_BREATH")
  val cloud = particle("CLOUD")
  val largeSmoke = particle("LARGE_SMOKE", "SMOKE_LARGE")
  val explosionEmitter = particle("EXPLOSION_EMITTER", "EXPLOSION_HUGE")
  val flash = particle("FLASH", "EXPLOSION_LARGE")
  val explosion = particle("EXPLOSION", "EXPLOSION_NORMAL")
  val lava = particle("LAVA")
  val dust = particle("DUST", "REDSTONE")
  val electricSpark = particle("ELECTRIC_SPARK", "CRIT_MAGIC", "END_ROD")

  val beaconActivate = sound("BLOCK_BEACON_ACTIVATE")
  val beaconPower = sound("BLOCK_BEACON_POWER_SELECT")
  val respawnCharge = sound("BLOCK_RESPAWN_ANCHOR_CHARGE", "BLOCK_BEACON_ACTIVATE")
  val blazeShoot = sound("ENTITY_BLAZE_SHOOT")
  val blazeHurt = sound("ENTITY_BLAZE_HURT")
  val fireworkBlast = sound("ENTITY_FIREWORK_ROCKET_BLAST")
  val fireworkTwinkle = sound("ENTITY_FIREWORK_ROCKET_TWINKLE")
  val explode = sound("ENTITY_GENERIC_EXPLODE")
  val dragonGrowl = sound("ENTITY_ENDER_DRAGON_GROWL")
  val dragonFlap = sound("ENTITY_ENDER_DRAGON_FLAP")
  val thunder = sound("ENTITY_LIGHTNING_BOLT_THUNDER", "AMBIENT_WEATHER_THUNDER")
  val lightningImpact = sound("ENTITY_LIGHTNING_BOLT_IMPACT")
  val endermanTeleport = sound("ENTITY_ENDERMAN_TELEPORT")
  val portalAmbient = sound("BLOCK_PORTAL_AMBIENT")
  val portalTrigger = sound("BLOCK_PORTAL_TRIGGER")
  val tridentThunder = sound("ITEM_TRIDENT_THUNDER")
  val itemBreak = sound("ENTITY_ITEM_BREAK")

  val phoenixWhite = dust(0xFFF4C2, 1.0f)
  val phoenixGold = dust(0xFFC24A, 1.4f)
  val phoenixOrange = dust(0xFF7A1A, 1.5f)
  val phoenixRed = dust(0xD92B1E, 1.5f)
  val phoenixEmber = dust(0xFF4A0F, 1.2f)

  val vortexWhite = dust(0xF4ECFF, 1.1f)
  val vortexCyan = dust(0x31E6FF, 1.3f)
  val vortexViolet = dust(0x7A4DFF, 1.4f)
  val vortexMagenta = dust(0xFF4FD8, 1.4f)

  val stormWhite = dust(0xF2FBFF, 1.0f)
  val stormCyan = dust(0x35C8FF, 1.3f)
  val stormBlue = dust(0x4D7CFF, 1.4f)
  val stormViolet = dust(0xA45CFF, 1.4f)

  private fun particle(vararg names: String): Particle? = names.firstNotNullOfOrNull { name ->
    runCatching { Particle::class.java.getField(name).get(null) as Particle }.getOrNull()
  }

  private fun sound(vararg names: String): Sound? = names.firstNotNullOfOrNull { name ->
    runCatching { Sound::class.java.getField(name).get(null) as Sound }.getOrNull()
  }

  private fun dust(rgb: Int, size: Float): Particle.DustOptions =
    Particle.DustOptions(Color.fromRGB(rgb), size)
}

/** Thin, null-safe wrapper around the world effects used by the punishment shows. */
@Suppress("LongParameterList")
internal class Fx(private val world: World) {
  fun particle(
    particle: Particle?,
    location: Location,
    count: Int = 1,
    dx: Double = 0.0,
    dy: Double = 0.0,
    dz: Double = 0.0,
    speed: Double = 0.0,
  ) {
    if (particle == null) {
      return
    }
    val noOffset = dx == 0.0 && dy == 0.0 && dz == 0.0
    if (noOffset && speed == 0.0) {
      world.spawnParticle(particle, location, count)
    } else {
      world.spawnParticle(particle, location, count, dx, dy, dz, speed)
    }
  }

  fun burst(
    particle: Particle?,
    location: Location,
    count: Int,
    spread: Double,
    speed: Double = 0.0,
  ) {
    particle(particle, location, count, spread, spread, spread, speed)
  }

  fun point(location: Location, options: Particle.DustOptions) {
    dust(location, options, 1, 0.0)
  }

  fun dust(
    location: Location,
    options: Particle.DustOptions,
    count: Int = 1,
    spread: Double = 0.0,
  ) {
    val particle = ShowEffects.dust ?: return
    world.spawnParticle(particle, location, count, spread, spread, spread, 0.0, options)
  }

  fun sound(sound: Sound?, location: Location, volume: Float, pitch: Float) {
    if (sound != null) {
      world.playSound(location, sound, SoundCategory.MASTER, volume, pitch)
    }
  }

  fun lightning(location: Location) {
    world.strikeLightningEffect(location)
  }
}
