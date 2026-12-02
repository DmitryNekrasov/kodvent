/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

@file:Suppress("RedundantVisibilityModifier")

package kodvent.collections

/**
 * Returns the number of occurrences of each element, with the keys in the order of their first occurrence.
 * O(n) on average.
 *
 * An element is any value with stable `equals` and `hashCode`, but not an array, which compares by identity.
 *
 * @sample samples.CountsSamples.countsBasicUsage
 * @sample samples.CountsSamples.similarityScore
 */
public fun <T> Iterable<T>.counts(): Map<T, Int> {
    val result = LinkedHashMap<T, Int>()
    for (element in this) result.increment(element)
    return result
}

/**
 * Returns the number of occurrences of each character, with the keys in the order of their first occurrence.
 * O(n) on average.
 *
 * @sample samples.CountsSamples.countsBasicUsage
 * @sample samples.CountsSamples.typesOfHands
 */
public fun CharSequence.counts(): Map<Char, Int> = asIterable().counts()
