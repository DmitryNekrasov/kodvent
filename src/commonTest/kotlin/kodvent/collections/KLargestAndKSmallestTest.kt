/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.collections

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class KLargestAndKSmallestTest {

    private fun <T> List<T>.notACollection(): Iterable<T> = asSequence().asIterable()

    @Test
    fun `kLargest and kSmallest return the k largest and the k smallest elements in order`() {
        val numbers = listOf(5, 1, 9, 4, 8)

        assertEquals(listOf(9, 8), numbers.kLargest(2))
        assertEquals(listOf(1, 4, 5), numbers.kSmallest(3))
    }

    @Test
    fun `of equal elements the earlier ones are kept and come first`() {
        val scores = listOf("a" to 2, "b" to 2, "c" to 1, "d" to 5, "e" to 1, "f" to 2)
        val tiedLargest = listOf("a" to 0, "b" to 1, "c" to 2, "d" to 5, "e" to 5)

        assertEquals(listOf("d", "a"), scores.kLargestBy(2) { it.second }.map { it.first })
        assertEquals(listOf("c", "e", "a"), scores.kSmallestBy(3) { it.second }.map { it.first })
        assertEquals(listOf("d", "e", "c"), tiedLargest.kLargestBy(3) { it.second }.map { it.first })
    }

    @Test
    fun `by a comparator the largest elements are the last ones in its order`() {
        val numbers = listOf(3, null, 1, 2)

        assertEquals(listOf(3, 2), numbers.kLargestWith(2, nullsFirst<Int>()))
        assertEquals(listOf(null), numbers.kSmallestWith(1, nullsFirst<Int>()))
    }

    @Test
    fun `with k at least the number of elements the result has all of them`() {
        val scores = listOf("a" to 2, "b" to 5, "c" to 2)
        val all = scores.notACollection().kSmallestBy(Int.MAX_VALUE) { it.second }

        assertEquals(listOf("b", "a", "c"), scores.kLargestBy(4) { it.second }.map { it.first })
        assertEquals(listOf("a", "c", "b"), all.map { it.first })
        assertEquals(emptyList(), emptyList<Int>().kLargest(1))
    }

    @Test
    fun `a k of 0 returns an empty list`() {
        assertEquals(emptyList(), listOf(5, 1, 9).kLargest(0))
    }

    @Test
    fun `a negative k throws IllegalArgumentException`() {
        assertFailsWith<IllegalArgumentException> { listOf(5, 1, 9).kLargest(-1) }
        assertFailsWith<IllegalArgumentException> { emptyList<Int>().kSmallest(-1) }
    }

    @Test
    fun `kSmallestWith takes a linear number of comparisons for a small k`() {
        val n = 4096
        var comparisons = 0

        // Sorting 4096 shuffled numbers takes over 40,000 comparisons, while a heap of 3 compares most of them
        // only with its top: few numbers are smaller than the 3 smallest before them
        val smallest = (0..<n).shuffled(Random(n)).kSmallestWith(3) { a, b ->
            comparisons++
            a.compareTo(b)
        }

        assertTrue(comparisons < 2 * n)
        assertEquals(listOf(0, 1, 2), smallest)
    }
}
