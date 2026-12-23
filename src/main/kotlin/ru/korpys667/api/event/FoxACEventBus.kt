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
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package ru.korpys667.api.event

/** Functional listener for [FoxACEventBus] subscriptions. */
fun interface FoxACEventListener<T : FoxACEvent> {
  fun handle(event: T)
}

/**
 * Lightweight event bus for FoxAC events.
 *
 * Events are dispatched on the thread that calls [post].
 */
interface FoxACEventBus {
  /** Post an event to all registered listeners. */
  fun post(event: FoxACEvent)

  /** Subscribe with default priority (0) and ignoreCancelled=false. */
  fun <T : FoxACEvent> subscribe(
    pluginContext: Any,
    eventType: Class<T>,
    listener: FoxACEventListener<T>,
  )

  /** Subscribe with explicit priority and ignoreCancelled. */
  fun <T : FoxACEvent> subscribe(
    pluginContext: Any,
    eventType: Class<T>,
    listener: FoxACEventListener<T>,
    priority: Int,
    ignoreCancelled: Boolean,
  )

  /** Unregister a specific listener for a context. */
  fun unregisterListener(pluginContext: Any, listener: FoxACEventListener<*>)

  /** Unregister all listeners for a context. */
  fun unregisterAll(pluginContext: Any)
}
