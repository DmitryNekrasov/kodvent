/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package samples

import kodvent.collections.counts
import kodvent.collections.kLargest
import kodvent.collections.kLargestBy
import kodvent.collections.kLargestWith
import kodvent.collections.kSmallest
import kodvent.collections.kSmallestBy
import kodvent.collections.kSmallestWith
import kotlin.test.Test
import kotlin.test.assertEquals

class KLargestAndKSmallestSamples {

    @Test
    fun kLargestAndKSmallestBasicUsage() {
        val numbers = listOf(5, 1, 9, 4, 8)

        assertEquals(listOf(9, 8), numbers.kLargest(2))
        assertEquals(listOf(1, 4, 5), numbers.kSmallest(3))
        assertEquals(listOf(9, 8, 5, 4, 1), numbers.kLargest(10)) // fewer than 10 numbers: all of them

        val (max, secondMax) = listOf(7, 3, 7).kLargest(2)
        assertEquals(7, max)
        assertEquals(7, secondMax) // the largest number occurs twice
    }

    @Test
    fun mostAndLeastCommonIds() {
        val ids = listOf(7, 3, 7, 5, 3, 9, 7, 5, 9, 2)
        val occurrences = ids.counts().entries

        val most = occurrences.kLargestBy(3) { it.value }.map { it.key }
        val least = occurrences.kSmallestBy(3) { it.value }.map { it.key }

        assertEquals(listOf(7, 3, 5), most) // 9 also occurs twice, but 3 and 5 come before it
        assertEquals(listOf(2, 3, 5), least)
    }

    @Test
    fun bestAndWorstByComparator() {
        data class Player(val name: String, val stars: Int, val minutes: Int)

        val players = listOf(
            Player("Ada", 34, 512),
            Player("Bo", 38, 731),
            Player("Cy", 34, 467),
            Player("Di", 29, 305),
        )
        val bestFirst = compareByDescending<Player> { it.stars }.thenBy { it.minutes }

        assertEquals(listOf("Bo", "Cy"), players.kSmallestWith(2, bestFirst).map { it.name })
        // The largest by a comparator are the last ones in its order, so these are the 2 worst players
        assertEquals(listOf("Di", "Ada"), players.kLargestWith(2, bestFirst).map { it.name })
    }
}
