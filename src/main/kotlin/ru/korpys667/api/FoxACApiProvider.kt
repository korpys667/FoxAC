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
package ru.korpys667.api

import java.util.Optional
import org.bukkit.Bukkit
import org.bukkit.plugin.RegisteredServiceProvider

/** Service loader for [FoxACApi] via Bukkit ServicesManager. */
object FoxACApiProvider {
  /**
   * Returns the FoxAC API instance if FoxAC is present and registered.
   *
   * @return optional FoxACApi
   */
  @JvmStatic
  fun get(): Optional<FoxACApi> {
    val provider: RegisteredServiceProvider<FoxACApi>? =
      Bukkit.getServicesManager().getRegistration(FoxACApi::class.java)
    return if (provider == null) {
      Optional.empty()
    } else {
      Optional.ofNullable(provider.provider)
    }
  }
}
