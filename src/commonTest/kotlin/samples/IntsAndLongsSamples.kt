/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package samples

import kodvent.input.ints
import kodvent.input.longs
import kotlin.test.Test
import kotlin.test.assertEquals

class IntsAndLongsSamples {

    @Test
    fun intsBasicUsage() {
        assertEquals(listOf(2, 7, -3, 5), "p=2,7 v=-3,5".ints())

        val (count, from, to) = "move 3 from 1 to 2".ints()
        assertEquals(listOf(3, 1, 2), listOf(count, from, to))

        // A minus after a digit or an ASCII letter is not a sign
        assertEquals(listOf(3, 5, 10, 14), "3-5,10-14".ints())
        assertEquals(listOf(2026, 12, 1), "2026-12-01".ints())
    }

    @Test
    fun longsBasicUsage() {
        assertEquals(listOf(812L, -45_000_000_000L), "812 -45000000000".longs())

        // A destructuring declaration takes at most 5 elements of a list, so 6 numbers go in 2 groups of 3
        val (position, velocity) = "40000000000, 9, 20 @ -1, 3, -2".longs().chunked(3)
        assertEquals(listOf(40_000_000_000L, 9L, 20L), position)
        assertEquals(listOf(-1L, 3L, -2L), velocity)
    }
}
