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
package ru.korpys667.api.event.internal

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import ru.korpys667.api.event.FoxACCancellableEvent
import ru.korpys667.api.event.FoxACEvent
import ru.korpys667.api.event.FoxACEventListener

class FoxACEventBusImplTest {

  private lateinit var bus: FoxACEventBusImpl
  private val context = Any()

  @BeforeEach
  fun setUp() {
    bus = FoxACEventBusImpl()
  }

  // --- Test event types ---

  private class SimpleEvent : FoxACEvent

  private open class ParentEvent : FoxACEvent

  private class ChildEvent : ParentEvent()

  private class CancellableTestEvent : FoxACCancellableEvent {
    override var cancelled: Boolean = false
  }

  // --- Basic dispatch ---

  @Test
  fun `post delivers event to subscriber`() {
    val received = mutableListOf<FoxACEvent>()
    bus.subscribe(context, SimpleEvent::class.java, FoxACEventListener { received.add(it) })

    bus.post(SimpleEvent())
    assertEquals(1, received.size)
  }

  @Test
  fun `post with no subscribers does not throw`() {
    bus.post(SimpleEvent())
  }

  @Test
  fun `multiple subscribers all receive event`() {
    var count = 0
    bus.subscribe(context, SimpleEvent::class.java, FoxACEventListener { count++ })
    bus.subscribe(context, SimpleEvent::class.java, FoxACEventListener { count++ })
    bus.subscribe(context, SimpleEvent::class.java, FoxACEventListener { count++ })

    bus.post(SimpleEvent())
    assertEquals(3, count)
  }

  // --- Priority ordering ---

  @Test
  fun `higher priority listeners execute first`() {
    val order = mutableListOf<String>()

    bus.subscribe(
      context,
      SimpleEvent::class.java,
      FoxACEventListener { order.add("low") },
      priority = 1,
      ignoreCancelled = false,
    )
    bus.subscribe(
      context,
      SimpleEvent::class.java,
      FoxACEventListener { order.add("high") },
      priority = 10,
      ignoreCancelled = false,
    )
    bus.subscribe(
      context,
      SimpleEvent::class.java,
      FoxACEventListener { order.add("mid") },
      priority = 5,
      ignoreCancelled = false,
    )

    bus.post(SimpleEvent())
    assertEquals(listOf("high", "mid", "low"), order)
  }

  @Test
  fun `same priority listeners all execute`() {
    var count = 0
    bus.subscribe(
      context,
      SimpleEvent::class.java,
      FoxACEventListener { count++ },
      priority = 5,
      ignoreCancelled = false,
    )
    bus.subscribe(
      context,
      SimpleEvent::class.java,
      FoxACEventListener { count++ },
      priority = 5,
      ignoreCancelled = false,
    )

    bus.post(SimpleEvent())
    assertEquals(2, count)
  }

  // --- Cancellable events ---

  @Test
  fun `cancelled event skips non-ignoreCancelled listeners`() {
    val received = mutableListOf<String>()

    bus.subscribe(
      context,
      CancellableTestEvent::class.java,
      FoxACEventListener {
        it.cancelled = true
        received.add("canceller")
      },
      priority = 10,
      ignoreCancelled = false,
    )

    bus.subscribe(
      context,
      CancellableTestEvent::class.java,
      FoxACEventListener { received.add("skipped") },
      priority = 1,
      ignoreCancelled = false,
    )

    bus.post(CancellableTestEvent())
    assertEquals(listOf("canceller"), received)
  }

  @Test
  fun `ignoreCancelled listener still receives cancelled event`() {
    val received = mutableListOf<String>()

    bus.subscribe(
      context,
      CancellableTestEvent::class.java,
      FoxACEventListener {
        it.cancelled = true
        received.add("canceller")
      },
      priority = 10,
      ignoreCancelled = false,
    )

    bus.subscribe(
      context,
      CancellableTestEvent::class.java,
      FoxACEventListener { received.add("monitor") },
      priority = 1,
      ignoreCancelled = true,
    )

    bus.post(CancellableTestEvent())
    assertEquals(listOf("canceller", "monitor"), received)
  }

  // --- Hierarchy dispatch ---

  @Test
  fun `child event dispatched to parent subscriber`() {
    var parentReceived = false
    bus.subscribe(context, ParentEvent::class.java, FoxACEventListener { parentReceived = true })

    bus.post(ChildEvent())
    assertTrue(parentReceived)
  }

  @Test
  fun `child event dispatched to both child and parent subscribers`() {
    val received = mutableListOf<String>()
    bus.subscribe(context, ChildEvent::class.java, FoxACEventListener { received.add("child") })
    bus.subscribe(context, ParentEvent::class.java, FoxACEventListener { received.add("parent") })

    bus.post(ChildEvent())
    assertTrue(received.contains("child"))
    assertTrue(received.contains("parent"))
  }

  // --- Unregister ---

  @Test
  fun `unregisterListener removes specific listener`() {
    var count = 0
    val listener = FoxACEventListener<SimpleEvent> { count++ }
    bus.subscribe(context, SimpleEvent::class.java, listener)

    bus.post(SimpleEvent())
    assertEquals(1, count)

    bus.unregisterListener(context, listener)
    bus.post(SimpleEvent())
    assertEquals(1, count)
  }

  @Test
  fun `unregisterAll removes all listeners for context`() {
    var count = 0
    val ctx1 = Any()
    val ctx2 = Any()
    bus.subscribe(ctx1, SimpleEvent::class.java, FoxACEventListener { count++ })
    bus.subscribe(ctx2, SimpleEvent::class.java, FoxACEventListener { count++ })

    bus.post(SimpleEvent())
    assertEquals(2, count)

    bus.unregisterAll(ctx1)
    bus.post(SimpleEvent())
    assertEquals(3, count) // only ctx2 listener fires
  }

  @Test
  fun `unregisterAll with unknown context does not throw`() {
    bus.unregisterAll(Any())
  }

  // --- Error isolation ---

  @Test
  fun `listener exception does not prevent other listeners from running`() {
    val received = mutableListOf<String>()

    bus.subscribe(
      context,
      SimpleEvent::class.java,
      FoxACEventListener { received.add("before") },
      priority = 10,
      ignoreCancelled = false,
    )

    bus.subscribe(
      context,
      SimpleEvent::class.java,
      FoxACEventListener { throw IllegalStateException("boom") },
      priority = 5,
      ignoreCancelled = false,
    )

    bus.subscribe(
      context,
      SimpleEvent::class.java,
      FoxACEventListener { received.add("after") },
      priority = 1,
      ignoreCancelled = false,
    )

    bus.post(SimpleEvent())
    assertEquals(listOf("before", "after"), received)
  }
}
