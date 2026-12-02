/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package samples

import kodvent.collections.decrement
import kodvent.collections.increment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IncrementAndDecrementSamples {

    @Test
    fun distinctWindow() {
        // The first 4 characters in a row that are all different
        val signal = "abcabdefa"
        val window = mutableMapOf<Char, Int>()
        val end = signal.indices.first { i ->
            window.increment(signal[i])
            if (i >= 4) window.decrement(signal[i - 4])
            window.size == 4
        }

        assertEquals("cabd", signal.substring(end - 3, end + 1))
    }

    @Test
    fun decrementBasicUsage() {
        val inventory = mutableMapOf("apple" to 2, "banana" to 1)

        inventory.decrement("apple") // 2 becomes 1
        assertTrue(inventory.decrement("banana")) // 1 becomes 0, so the key is removed
        assertFalse(inventory.decrement("orange")) // absent: nothing changes

        assertEquals(mapOf("apple" to 1), inventory)
    }
}
