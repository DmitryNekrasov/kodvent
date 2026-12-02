/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

@file:Suppress("RedundantVisibilityModifier")

package kodvent.collections

import kodvent.datastructures.Heap

/**
 * Returns the [k] largest of these elements, the largest first. The result is the same list as
 * `sortedDescending().take(k)`, so of equal elements the earlier ones are kept and come first. O(n log k).
 *
 * @throws IllegalArgumentException if [k] is negative
 *
 * @sample samples.KLargestAndKSmallestSamples.kLargestAndKSmallestBasicUsage
 */
public fun <T : Comparable<T>> Iterable<T>.kLargest(k: Int): List<T> = kLargestWith(k, naturalOrder())

/**
 * Returns the [k] elements with the largest keys given by [selector], the largest first. The result is the
 * same list as `sortedByDescending(selector).take(k)`, so of equal keys the earlier elements are kept and come
 * first. O(n log k).
 *
 * @throws IllegalArgumentException if [k] is negative
 *
 * @sample samples.KLargestAndKSmallestSamples.mostAndLeastCommonIds
 */
public inline fun <T, R : Comparable<R>> Iterable<T>.kLargestBy(k: Int, crossinline selector: (T) -> R): List<T> =
    kLargestWith(k, compareBy(selector))

/**
 * Returns the [k] largest of these elements by [comparator], the largest first. The result is the same list
 * as `sortedWith(comparator.reversed()).take(k)`, so of equal elements the earlier ones are kept and come
 * first. O(n log k).
 *
 * @throws IllegalArgumentException if [k] is negative
 *
 * @sample samples.KLargestAndKSmallestSamples.bestAndWorstByComparator
 */
public fun <T> Iterable<T>.kLargestWith(k: Int, comparator: Comparator<in T>): List<T> {
    require(k >= 0) { "k must not be negative, but was $k" }
    if (k == 0) return emptyList()
    // The top is the first to go: the smallest kept element and, of equal ones, the latest. A new element comes
    // after all of them, so it gets in only if it is larger than the top.
    val kept = Heap<IndexedValue<T>> { a, b ->
        val order = comparator.compare(a.value, b.value)
        if (order != 0) order else b.index.compareTo(a.index)
    }
    forEachIndexed { index, element ->
        if (kept.size < k) {
            kept.push(IndexedValue(index, element))
        } else if (comparator.compare(element, kept.peek().value) > 0) {
            kept.replace(IndexedValue(index, element))
        }
    }
    return kept.toSortedList().asReversed().map { it.value }
}

/**
 * Returns the [k] smallest of these elements, the smallest first. The result is the same list as
 * `sorted().take(k)`, so of equal elements the earlier ones are kept and come first. O(n log k).
 *
 * @throws IllegalArgumentException if [k] is negative
 *
 * @sample samples.KLargestAndKSmallestSamples.kLargestAndKSmallestBasicUsage
 */
public fun <T : Comparable<T>> Iterable<T>.kSmallest(k: Int): List<T> = kSmallestWith(k, naturalOrder())

/**
 * Returns the [k] elements with the smallest keys given by [selector], the smallest first. The result is the
 * same list as `sortedBy(selector).take(k)`, so of equal keys the earlier elements are kept and come first.
 * O(n log k).
 *
 * @throws IllegalArgumentException if [k] is negative
 *
 * @sample samples.KLargestAndKSmallestSamples.mostAndLeastCommonIds
 */
public inline fun <T, R : Comparable<R>> Iterable<T>.kSmallestBy(k: Int, crossinline selector: (T) -> R): List<T> =
    kSmallestWith(k, compareBy(selector))

/**
 * Returns the [k] smallest of these elements by [comparator], the smallest first. The result is the same list
 * as `sortedWith(comparator).take(k)`, so of equal elements the earlier ones are kept and come first.
 * O(n log k).
 *
 * @throws IllegalArgumentException if [k] is negative
 *
 * @sample samples.KLargestAndKSmallestSamples.bestAndWorstByComparator
 */
public fun <T> Iterable<T>.kSmallestWith(k: Int, comparator: Comparator<in T>): List<T> =
    kLargestWith(k, comparator.reversed())
