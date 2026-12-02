/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package samples

import kodvent.collections.counts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CountsSamples {

    @Test
    fun countsBasicUsage() {
        val occurrences = listOf(3, 1, 3, 2, 3).counts()

        assertEquals(mapOf(3 to 3, 1 to 1, 2 to 1), occurrences)
        assertEquals(listOf(3, 1, 2), occurrences.keys.toList()) // the order of the first occurrence
        assertNull(occurrences[7]) // an element that does not occur is not a key

        assertEquals(mapOf('m' to 1, 'i' to 4, 's' to 4, 'p' to 2), "mississippi".counts())
    }

    @Test
    fun similarityScore() {
        val left = listOf(5, 2, 7, 2, 9)
        val right = listOf(2, 7, 2, 4, 2)

        // Each number of the left list times the number of its occurrences in the right one
        val occurrences = right.counts()
        val similarity = left.sumOf { it * (occurrences[it] ?: 0) }

        assertEquals(19, similarity) // 2 * 3 + 7 * 1 + 2 * 3
    }

    @Test
    fun typesOfHands() {
        // The type of a hand of cards is the counts of its cards, the largest first
        fun type(hand: String): List<Int> = hand.counts().values.sortedDescending()

        assertEquals(listOf(2, 1, 1, 1), type("Q2Q9A")) // one pair
        assertEquals(listOf(2, 2, 1), type("8J8J4")) // two pairs
        assertEquals(listOf(3, 2), type("77K7K")) // full house
    }
}
