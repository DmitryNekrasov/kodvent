/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

@file:Suppress("RedundantVisibilityModifier")

package kodvent.graph

import kodvent.datastructures.Heap

/**
 * [Breadth-first search](https://en.wikipedia.org/wiki/Breadth-first_search) from [start]: returns the
 * fewest steps from [start] to every state it reaches, with [start] at 0. A state that cannot be reached is
 * not in the map, and the order of the map is unspecified.
 *
 * [neighbors] returns the states one step away from a state and is called once for every reached state.
 * The search visits every reachable state, so in an endless space [neighbors] has to set a bound, unless the
 * overload with `maxDistance` is used. O(V + E) for V reached states and E steps out of them.
 *
 * A state is any value with stable `equals` and `hashCode`, such as a `Position`, a data class or a list,
 * but not an array, which compares by identity. A state that is itself a collection needs a named
 * argument, `bfs(start = listOf(0, 0))`.
 *
 * @sample samples.GraphSamples.shortestPathInMaze
 * @sample samples.GraphSamples.floodFill
 * @sample samples.GraphSamples.statesThatAreNotCells
 */
public fun <S> bfs(start: S, neighbors: (state: S) -> Iterable<S>): Map<S, Int> =
    bfs(start = start, maxDistance = Int.MAX_VALUE, neighbors = neighbors)

/**
 * [Breadth-first search](https://en.wikipedia.org/wiki/Breadth-first_search) from all of [starts] at once,
 * each at 0: like [bfs] from a single start, but the distance of a state is to the nearest of them. A
 * repeated start counts once, and no starts give an empty map. A collection of starts also fits the overload
 * with a single start, so name the argument: `bfs(starts = sources) { ... }`. O(V + E).
 *
 * @sample samples.GraphSamples.severalStarts
 */
public fun <S> bfs(starts: Iterable<S>, neighbors: (state: S) -> Iterable<S>): Map<S, Int> =
    bfs(starts = starts, maxDistance = Int.MAX_VALUE, neighbors = neighbors)

/**
 * [Breadth-first search](https://en.wikipedia.org/wiki/Breadth-first_search) from [start] up to [maxDistance]
 * steps: like [bfs] without a bound, but a state farther than [maxDistance] steps is not in the map, and
 * [neighbors] is called only for the states closer than that, so the search ends in an endless space too.
 * O(V + E).
 *
 * @throws IllegalArgumentException if [maxDistance] is negative
 *
 * @sample samples.GraphSamples.endlessStates
 */
public fun <S> bfs(start: S, maxDistance: Int, neighbors: (state: S) -> Iterable<S>): Map<S, Int> =
    bfs(starts = listOf(start), maxDistance = maxDistance, neighbors = neighbors)

/**
 * [Breadth-first search](https://en.wikipedia.org/wiki/Breadth-first_search) from all of [starts] at once,
 * each at 0, up to [maxDistance] steps: the starts are as in [bfs] without a bound, and [maxDistance] is as in
 * [bfs] from a single start. A collection of starts also fits the overload with a single start, so name the
 * argument: `bfs(starts = sources, maxDistance = 3) { ... }`. O(V + E).
 *
 * @throws IllegalArgumentException if [maxDistance] is negative
 *
 * @sample samples.GraphSamples.endlessStatesFromSeveralStarts
 */
public fun <S> bfs(starts: Iterable<S>, maxDistance: Int, neighbors: (state: S) -> Iterable<S>): Map<S, Int> {
    require(maxDistance >= 0) { "maxDistance must not be negative, but was $maxDistance" }
    // Unlike a HashMap, a LinkedHashMap iterates in the same order on every platform.
    val distances = LinkedHashMap<S, Int>()
    val queue = ArrayDeque<S>()
    for (start in starts) if (distances.put(start, 0) == null) queue.addLast(start)
    var distance = 0
    while (queue.isNotEmpty() && distance < maxDistance) {
        distance++
        repeat(queue.size) {
            for (next in neighbors(queue.removeFirst())) {
                if (next !in distances) {
                    distances[next] = distance
                    if (distance < maxDistance) queue.addLast(next)
                }
            }
        }
    }
    return distances
}

/**
 * [Dijkstra's algorithm](https://en.wikipedia.org/wiki/Dijkstra%27s_algorithm) from [start]: returns the
 * cost of a cheapest path from [start] to every state it reaches, with [start] at 0. A state that cannot be
 * reached is not in the map.
 *
 * [neighbors] returns the steps out of a state as `next to cost` pairs, with costs of zero or more. It is
 * called once for every reached state, when its cost is final. States and the order of the map are as in
 * [bfs], and in an endless space [neighbors] has to set a bound. O((V + E) log(V + E)) for V reached states
 * and E steps out of them.
 *
 * @throws IllegalArgumentException if a step has a negative cost
 * @throws ArithmeticException if the cheapest cost of a reachable state exceeds [Int.MAX_VALUE]
 *
 * @sample samples.GraphSamples.dijkstraOnGraph
 *
 * @see dijkstraLong
 * @see aStar
 */
public fun <S> dijkstra(start: S, neighbors: (state: S) -> Iterable<Pair<S, Int>>): Map<S, Int> =
    dijkstra(starts = listOf(start), neighbors = neighbors)

/**
 * [Dijkstra's algorithm](https://en.wikipedia.org/wiki/Dijkstra%27s_algorithm) from all of [starts] at once,
 * each at 0: like [dijkstra] from a single start, but the cost of a state is the cheapest from any of them.
 * A repeated start counts once, and no starts give an empty map. A collection of starts fits both overloads,
 * so name the argument: `dijkstra(starts = sources) { ... }`. O((V + E) log(V + E)).
 *
 * @throws IllegalArgumentException if a step has a negative cost
 * @throws ArithmeticException if the cheapest cost of a reachable state exceeds [Int.MAX_VALUE]
 *
 * @sample samples.GraphSamples.dijkstraOverStates
 *
 * @see dijkstraLong
 * @see aStar
 */
@Suppress("DuplicatedCode")
public fun <S> dijkstra(starts: Iterable<S>, neighbors: (state: S) -> Iterable<Pair<S, Int>>): Map<S, Int> {
    val costs = LinkedHashMap<S, Int>()
    val heap = Heap<Entry<S>>(byCost)
    var overflowed: MutableSet<S>? = null
    for (start in starts) if (costs.put(start, 0) == null) heap.push(Entry(0, start))
    while (heap.isNotEmpty()) {
        val entry = heap.pop()
        val state = entry.state
        val cost = entry.cost
        if (cost > costs.getValue(state)) continue
        for ((next, step) in neighbors(state)) {
            require(step >= 0) { "The step from $state to $next has a negative cost: $step" }
            val candidate = cost + step
            val known = costs[next]
            // A negative sum of non-negative terms is an overflow. It is an error only if no other path reaches next.
            if (candidate < 0) {
                if (known == null) overflowed = (overflowed ?: mutableSetOf()).apply { add(next) }
            } else if (known == null || candidate < known) {
                costs[next] = candidate
                heap.push(Entry(candidate, next))
            }
        }
    }
    overflowed?.forEach {
        if (it !in costs) {
            throw ArithmeticException("The cost of $it exceeds Int.MAX_VALUE: use dijkstraLong with Long costs")
        }
    }
    return costs
}

/**
 * [Dijkstra's algorithm](https://en.wikipedia.org/wiki/Dijkstra%27s_algorithm) from [start] with [Long] costs:
 * like [dijkstra], for costs or sums of costs that do not fit in an [Int]. An [Int] cost is not converted, so
 * write `cost.toLong()`. A literal needs the suffix `L` in a receiver, as in `listOf(next to 1L).filter { ... }`,
 * and in a variable or a function without a declared type. O((V + E) log(V + E)).
 *
 * @throws IllegalArgumentException if a step has a negative cost
 * @throws ArithmeticException if the cheapest cost of a reachable state exceeds [Long.MAX_VALUE]
 *
 * @sample samples.GraphSamples.costsBeyondInt
 */
public fun <S> dijkstraLong(start: S, neighbors: (state: S) -> Iterable<Pair<S, Long>>): Map<S, Long> =
    dijkstraLong(starts = listOf(start), neighbors = neighbors)

/**
 * [Dijkstra's algorithm](https://en.wikipedia.org/wiki/Dijkstra%27s_algorithm) from all of [starts] at once,
 * each at 0: like [dijkstraLong] from a single start, but the cost of a state is the cheapest from any of them.
 * A repeated start counts once, and no starts give an empty map. A collection of starts fits both overloads,
 * so name the argument: `dijkstraLong(starts = sources) { ... }`. O((V + E) log(V + E)).
 *
 * @throws IllegalArgumentException if a step has a negative cost
 * @throws ArithmeticException if the cheapest cost of a reachable state exceeds [Long.MAX_VALUE]
 *
 * @sample samples.GraphSamples.costsBeyondIntFromSeveralStarts
 */
@Suppress("DuplicatedCode")
public fun <S> dijkstraLong(starts: Iterable<S>, neighbors: (state: S) -> Iterable<Pair<S, Long>>): Map<S, Long> {
    // Not one loop for both cost types: dijkstra on this Long loop was two to three times slower on Kotlin/JS,
    // where a Long is an object.
    val costs = LinkedHashMap<S, Long>()
    val heap = Heap<LongEntry<S>>(byLongCost)
    var overflowed: MutableSet<S>? = null
    for (start in starts) if (costs.put(start, 0L) == null) heap.push(LongEntry(0L, start))
    while (heap.isNotEmpty()) {
        val entry = heap.pop()
        val state = entry.state
        val cost = entry.cost
        if (cost > costs.getValue(state)) continue
        for ((next, step) in neighbors(state)) {
            require(step >= 0) { "The step from $state to $next has a negative cost: $step" }
            val candidate = cost + step
            val known = costs[next]
            // A negative sum of non-negative terms is an overflow. It is an error only if no other path reaches next.
            if (candidate < 0) {
                if (known == null) overflowed = (overflowed ?: mutableSetOf()).apply { add(next) }
            } else if (known == null || candidate < known) {
                costs[next] = candidate
                heap.push(LongEntry(candidate, next))
            }
        }
    }
    overflowed?.forEach { if (it !in costs) throw ArithmeticException("The cost of $it exceeds Long.MAX_VALUE") }
    return costs
}

/**
 * [A* search](https://en.wikipedia.org/wiki/A%2A_search_algorithm) from [start]: returns the cost of a
 * cheapest path from [start] to a goal, or `null` if no goal can be reached. To return `null` the search
 * visits every reachable state. In an endless space [neighbors] has to set a bound, unless a goal can be
 * reached and every step costs at least 1.
 *
 * [estimate] returns a number of zero or more that is not greater than the cost of a cheapest path from the
 * state to a goal. A higher number is not detected, and the result may then be greater than the cheapest
 * cost. For a state from which no goal can be reached, any number from 0 to [Int.MAX_VALUE] is correct. With
 * `estimate = { 0 }` the search is [dijkstra] that stops at a goal.
 *
 * [neighbors] returns the steps out of a state as `next to cost` pairs, with costs of zero or more. States
 * are as in [bfs], so a state that is itself a collection needs a named argument, `aStar(start = robots, ...)`.
 *
 * [estimate] is called once for every reached state. If no step lowers the estimate by more than the cost of
 * the step, [isGoal] and [neighbors] are called at most once for a state, and the search is
 * O((V + E) log(V + E)) for V reached states and E steps out of them. Otherwise [isGoal] and [neighbors] may be
 * called many times for a state, and the bound does not hold.
 *
 * @throws IllegalArgumentException if [neighbors] returns a negative cost or [estimate] returns a negative number
 * @throws ArithmeticException if no goal is found and the cheapest cost of a reachable state exceeds [Int.MAX_VALUE]
 *
 * @sample samples.GraphSamples.aStarOverStates
 *
 * @see dijkstra
 */
public fun <S> aStar(
    start: S,
    isGoal: (state: S) -> Boolean,
    estimate: (state: S) -> Int,
    neighbors: (state: S) -> Iterable<Pair<S, Int>>
): Int? = aStar(starts = listOf(start), isGoal = isGoal, estimate = estimate, neighbors = neighbors)

/**
 * [A* search](https://en.wikipedia.org/wiki/A%2A_search_algorithm) from all of [starts] at once, each at 0:
 * like [aStar] from a single start, but the cost is the cheapest from any of them. A repeated start counts
 * once, and no starts give `null`. A collection of starts fits both overloads, so name the argument:
 * `aStar(starts = sources, ...)`. O((V + E) log(V + E)) under the same condition.
 *
 * @throws IllegalArgumentException if [neighbors] returns a negative cost or [estimate] returns a negative number
 * @throws ArithmeticException if no goal is found and the cheapest cost of a reachable state exceeds [Int.MAX_VALUE]
 *
 * @sample samples.GraphSamples.aStarFromSeveralStarts
 *
 * @see dijkstra
 */
public fun <S> aStar(
    starts: Iterable<S>,
    isGoal: (state: S) -> Boolean,
    estimate: (state: S) -> Int,
    neighbors: (state: S) -> Iterable<Pair<S, Int>>
): Int? {
    // Not a map of costs as in dijkstra: a node is the value of the map and the entry of the heap, so estimate
    // is called once for a state and a replaced entry is known without a lookup.
    val nodes = HashMap<S, Node<S>>()
    val heap = Heap<Node<S>>(byPriority)
    var overflowed: MutableSet<S>? = null
    for (start in starts) {
        if (start !in nodes) {
            val node = Node(start, 0, estimate(start))
            nodes[start] = node
            heap.push(node)
        }
    }
    // The node to take next, when it is known without the heap. Taking it without a push and a pop made searches
    // about 10% faster on the JVM. No node of the heap is before front ?: node. A new node is pushed only if it is
    // after front ?: node. Otherwise it becomes front, and the old front, which is not before it, is pushed.
    var front: Node<S>? = null
    while (true) {
        val node = front ?: heap.popOrNull() ?: break
        front = null
        if (node.replaced) continue
        val state = node.state
        val cost = node.cost
        if (isGoal(state)) return cost
        for ((next, step) in neighbors(state)) {
            require(step >= 0) { "The step from $state to $next has a negative cost: $step" }
            val candidate = cost + step
            val known = nodes[next]
            // A negative sum of non-negative terms is an overflow. It is an error only if no other path reaches next
            // and no goal is found.
            if (candidate < 0) {
                if (known == null) overflowed = (overflowed ?: mutableSetOf()).apply { add(next) }
            } else if (known == null || candidate < known.cost) {
                known?.replaced = true
                val improved = Node(next, candidate, known?.estimate ?: estimate(next))
                nodes[next] = improved
                if (byPriority.compare(improved, front ?: node) > 0) {
                    heap.push(improved)
                } else {
                    front?.let { heap.push(it) }
                    front = improved
                }
            }
        }
    }
    overflowed?.forEach { if (it !in nodes) throw ArithmeticException("The cost of $it exceeds Int.MAX_VALUE") }
    return null
}

private class Entry<S>(val cost: Int, val state: S)

private val byCost = Comparator<Entry<*>> { a, b -> a.cost.compareTo(b.cost) }

private class LongEntry<S>(val cost: Long, val state: S)

private val byLongCost = Comparator<LongEntry<*>> { a, b -> a.cost.compareTo(b.cost) }

private class Node<S>(val state: S, val cost: Int, val estimate: Int) {
    init {
        require(estimate >= 0) { "The estimate of $state is negative: $estimate" }
    }

    // Shifted by Int.MIN_VALUE, a sum of two non-negative Ints cannot overflow and keeps the order of the true sums.
    val priority = Int.MIN_VALUE + cost + estimate
    var replaced = false
}

// Of two nodes with the same priority, the one with the larger cost goes first, because it has the smaller estimate.
// With the Manhattan distance on an open grid many cells have the same priority, and the search then follows one path.
private val byPriority = Comparator<Node<*>> { a, b ->
    if (a.priority != b.priority) a.priority.compareTo(b.priority) else b.cost.compareTo(a.cost)
}
