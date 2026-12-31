/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.graph

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SearchTest {

    private class Graph(val size: Int, val edges: List<List<Pair<Int, Int>>>) {
        fun steps(vertex: Int): List<Int> = edges[vertex].map { it.first }

        override fun toString(): String = edges.withIndex().joinToString("; ") { (from, out) -> "$from -> $out" }
    }

    private fun randomGraph(random: Random, maxCost: Int): Graph {
        val size = random.nextInt(1, 9)
        val edgeCount = random.nextInt(0, 2 * size * size + 1)
        val edges = List(size) { mutableListOf<Pair<Int, Int>>() }
        repeat(edgeCount) {
            edges[random.nextInt(size)] += random.nextInt(size) to random.nextInt(maxCost + 1)
        }
        return Graph(size, edges)
    }

    private fun floydWarshall(graph: Graph, starts: List<Int>, unitCosts: Boolean): Map<Int, Int> {
        val infinity = Int.MAX_VALUE / 2
        val cost = Array(graph.size) { from -> IntArray(graph.size) { to -> if (from == to) 0 else infinity } }
        for ((from, out) in graph.edges.withIndex()) {
            for ((to, step) in out) cost[from][to] = minOf(cost[from][to], if (unitCosts) 1 else step)
        }
        for (k in 0..<graph.size) for (i in 0..<graph.size) for (j in 0..<graph.size) {
            cost[i][j] = minOf(cost[i][j], cost[i][k] + cost[k][j])
        }
        return (0..<graph.size)
            .associateWith { to -> starts.minOfOrNull { cost[it][to] } ?: infinity }
            .filterValues { it < infinity }
    }

    private fun cheapest(graph: Graph, starts: List<Int>, goals: Set<Int>): Int? =
        floydWarshall(graph, starts, unitCosts = false).filterKeys { it in goals }.values.minOrNull()

    private fun costAndCalls(
        edges: List<List<Pair<Int, Int>>>,
        estimates: List<Int>,
        goal: Int?
    ): Pair<Int?, List<Int>> {
        val calls = mutableListOf<Int>()
        val cost = aStar(0, isGoal = { it == goal }, estimate = { estimates[it] }) { vertex ->
            calls += vertex
            edges[vertex]
        }
        return cost to calls
    }

    @Test
    fun `bfs puts the start at 0 and leaves out what it cannot reach`() {
        val edges = mapOf("a" to listOf("b"), "b" to listOf("c"), "c" to listOf("a"), "d" to listOf("a"))

        val steps = bfs("a") { edges.getValue(it) }

        assertEquals(mapOf("a" to 0, "b" to 1, "c" to 2), steps)
    }

    @Test
    fun `bfs agrees with Floyd-Warshall on random graphs`() {
        for (seed in 0..<300) {
            val random = Random(seed)
            val graph = randomGraph(random, maxCost = 0)
            val starts = List(random.nextInt(0, 4)) { random.nextInt(graph.size) }
            val maxDistance = random.nextInt(0, graph.size)
            val steps = bfs(starts = starts) { graph.steps(it) }
            val near = bfs(starts = starts, maxDistance = maxDistance) { graph.steps(it) }

            assertEquals(floydWarshall(graph, starts, unitCosts = true), steps)
            assertEquals(steps.filterValues { it <= maxDistance }, near)
            if (starts.size == 1) {
                assertEquals(steps, bfs(starts.single()) { graph.steps(it) })
                assertEquals(near, bfs(starts.single(), maxDistance) { graph.steps(it) })
            }
        }
    }

    @Test
    fun `bfs counts a repeated start once`() {
        val calls = mutableMapOf<Int, Int>()

        val steps = bfs(starts = listOf(1, 1, 2)) { state ->
            calls[state] = (calls[state] ?: 0) + 1
            listOf(state + 1).filter { it <= 3 }
        }

        assertEquals(mapOf(1 to 0, 2 to 0, 3 to 1), steps)
        assertEquals(mapOf(1 to 1, 2 to 1, 3 to 1), calls)
    }

    @Test
    fun `bfs calls neighbors once for every reached state`() {
        val calls = mutableMapOf<Int, Int>()

        val steps = bfs(0) { state ->
            calls[state] = (calls[state] ?: 0) + 1
            listOf((state + 1) % 10, (state + 3) % 10, state, (state + 7) % 10)
        }

        assertEquals((0..<10).toSet(), steps.keys)
        assertEquals((0..<10).associateWith { 1 }, calls)
    }

    @Test
    fun `bfs takes a list as a single state when the argument is named start`() {
        val steps = bfs(start = listOf(0, 0)) { (x, y) ->
            listOf(listOf(x + 1, y), listOf(x, y + 1)).filter { it.max() <= 2 }
        }

        assertEquals(4, steps[listOf(2, 2)])
        assertEquals(9, steps.size)
    }

    @Test
    fun `bfs walks a long chain`() {
        val length = 100_000

        val steps = bfs(0) { if (it < length) listOf(it + 1) else emptyList() }

        assertEquals(length, steps[length])
        assertEquals(length + 1, steps.size)
    }

    @Test
    fun `bfs stops at maxDistance in an endless space and does not call neighbors there`() {
        val calls = mutableListOf<Int>()

        val steps = bfs(0, maxDistance = 3) { state ->
            calls += state
            listOf(state + 1)
        }

        assertEquals(mapOf(0 to 0, 1 to 1, 2 to 2, 3 to 3), steps)
        assertEquals(listOf(0, 1, 2), calls)
    }

    @Test
    fun `bfs from several starts does not call neighbors at maxDistance`() {
        val calls = mutableListOf<Int>()

        val steps = bfs(starts = listOf(0, 10, 0), maxDistance = 1) { state ->
            calls += state
            listOf(state - 1, state + 1)
        }

        assertEquals(mapOf(0 to 0, 10 to 0, -1 to 1, 1 to 1, 9 to 1, 11 to 1), steps)
        assertEquals(listOf(0, 10), calls)
    }

    @Test
    fun `bfs with maxDistance 0 returns the starts and does not call neighbors`() {
        assertEquals(mapOf(7 to 0), bfs(7, maxDistance = 0) { error("neighbors of $it") })
        assertEquals(mapOf(1 to 0, 5 to 0), bfs(starts = listOf(1, 5), maxDistance = 0) { error("neighbors of $it") })
    }

    @Test
    fun `bfs rejects a negative maxDistance`() {
        assertFailsWith<IllegalArgumentException> { bfs(0, maxDistance = -1) { listOf(it + 1) } }
    }

    @Test
    fun `dijkstra puts the start at 0 and leaves out what it cannot reach`() {
        val edges = mapOf(
            "a" to listOf("b" to 5, "c" to 1),
            "b" to listOf("d" to 1),
            "c" to listOf("b" to 1),
            "d" to emptyList(),
            "e" to listOf("a" to 1),
        )

        val costs = dijkstra("a") { edges.getValue(it) }

        assertEquals(mapOf("a" to 0, "b" to 2, "c" to 1, "d" to 3), costs)
    }

    @Test
    fun `dijkstra and dijkstraLong agree with Floyd-Warshall on random graphs`() {
        // Every sum is at most 8 steps of 9, 7 on a cheapest path to a state and 1 out of it, so none overflows.
        val factor = Long.MAX_VALUE / 72
        for (seed in 0..<300) {
            val random = Random(seed)
            val graph = randomGraph(random, maxCost = 9)
            val starts = List(random.nextInt(0, 4)) { random.nextInt(graph.size) }
            val costs = dijkstra(starts = starts) { graph.edges[it] }
            val longEdges = graph.edges.map { out -> out.map { (next, step) -> next to step * factor } }
            val longCosts = dijkstraLong(starts = starts) { longEdges[it] }

            assertEquals(floydWarshall(graph, starts, unitCosts = false), costs)
            assertEquals(costs.mapValues { it.value * factor }, longCosts)
            if (starts.size == 1) {
                assertEquals(costs, dijkstra(starts.single()) { graph.edges[it] })
                assertEquals(longCosts, dijkstraLong(starts.single()) { longEdges[it] })
            }
        }
    }

    @Test
    fun `dijkstra calls neighbors once for every reached state even when a cost is lowered`() {
        val edges = listOf(listOf(1 to 10, 2 to 1), listOf(3 to 1), listOf(1 to 1, 3 to 20), listOf(1 to 0))
        val calls = mutableMapOf<Int, Int>()

        val costs = dijkstra(0) { vertex ->
            calls[vertex] = (calls[vertex] ?: 0) + 1
            edges[vertex]
        }

        assertEquals(mapOf(0 to 0, 1 to 2, 2 to 1, 3 to 3), costs)
        assertEquals(mapOf(0 to 1, 1 to 1, 2 to 1, 3 to 1), calls)
    }

    @Test
    fun `dijkstra counts a repeated start once`() {
        val calls = mutableMapOf<Int, Int>()

        val costs = dijkstra(starts = listOf(0, 0, 1)) { vertex ->
            calls[vertex] = (calls[vertex] ?: 0) + 1
            listOf(vertex + 1 to 5).filter { it.first <= 2 }
        }

        assertEquals(mapOf(0 to 0, 1 to 0, 2 to 5), costs)
        assertEquals(mapOf(0 to 1, 1 to 1, 2 to 1), calls)
    }

    @Test
    fun `dijkstra rejects a negative cost`() {
        assertFailsWith<IllegalArgumentException> { dijkstra(0) { listOf(1 to -1) } }
    }

    @Test
    fun `dijkstra reaches the largest Int and throws beyond it`() {
        val farthest = listOf(listOf(1 to Int.MAX_VALUE), emptyList())
        val beyond = listOf(listOf(1 to Int.MAX_VALUE), listOf(2 to 1), emptyList())

        assertEquals(Int.MAX_VALUE, dijkstra(0) { farthest[it] }[1])
        val failure = assertFailsWith<ArithmeticException> { dijkstra(0) { beyond[it] } }
        assertEquals("The cost of 2 exceeds Int.MAX_VALUE: use dijkstraLong with Long costs", failure.message)
    }

    @Test
    fun `dijkstra throws when the state beyond the largest Int is null`() {
        assertFailsWith<ArithmeticException> {
            dijkstra<Int?>(0) { if (it == 0) listOf(1 to Int.MAX_VALUE) else listOf(null to 1) }
        }
    }

    @Test
    fun `dijkstra rejects a negative step back into a finished state`() {
        assertFailsWith<IllegalArgumentException> { dijkstra(0) { if (it == 0) listOf(1 to 1) else listOf(0 to -1) } }
    }

    @Test
    fun `dijkstra ignores an overflowing step to a state that already costs less`() {
        assertEquals(mapOf(0 to 0, 1 to 2_000_000_000), dijkstra(0) { listOf(1 - it to 2_000_000_000) })
    }

    @Test
    fun `dijkstra ignores an overflowing step to a state that a cheaper path reaches later`() {
        val edges = listOf(listOf(1 to 1, 2 to 2), listOf(3 to Int.MAX_VALUE), listOf(3 to 1), emptyList())

        assertEquals(mapOf(0 to 0, 1 to 1, 2 to 2, 3 to 3), dijkstra(0) { edges[it] })
    }

    @Test
    fun `dijkstra ignores an overflowing step to a null state that a cheaper path reaches later`() {
        val edges: Map<Int?, List<Pair<Int?, Int>>> = mapOf(
            0 to listOf(1 to 1, 2 to 2),
            1 to listOf(null to Int.MAX_VALUE),
            2 to listOf(null to 1),
            null to emptyList(),
        )

        assertEquals(mapOf(0 to 0, 1 to 1, 2 to 2, null to 3), dijkstra<Int?>(0) { edges.getValue(it) })
    }

    @Test
    fun `bfs and dijkstra take null as a state`() {
        assertEquals(mapOf(null to 0, 1 to 1), bfs<Int?>(null) { if (it == null) listOf(1) else listOf(null) })
        assertEquals(mapOf(0 to 0, null to 1, 2 to 2), bfs<Int?>(0) { if (it == 0) listOf(null) else listOf(2) })
        assertEquals(mapOf(null to 0, 1 to 4), dijkstra<Int?>(null) { if (it == null) listOf(1 to 4) else emptyList() })
    }

    @Test
    fun `dijkstra takes a list as a single state when the argument is named start`() {
        val costs = dijkstra(start = listOf(0, 0)) { (x, y) ->
            listOf(listOf(x + 1, y) to 2, listOf(x, y + 1) to 3).filter { (next, _) -> next.max() <= 2 }
        }

        assertEquals(10, costs[listOf(2, 2)])
        assertEquals(9, costs.size)
    }

    @Test
    fun `dijkstra walks a long chain`() {
        val length = 100_000

        val costs = dijkstra(0) { if (it < length) listOf(it + 1 to 2) else emptyList() }

        assertEquals(2 * length, costs[length])
        assertEquals(length + 1, costs.size)
    }

    @Test
    fun `dijkstraLong takes integer literals as costs`() {
        assertEquals(mapOf(0 to 0L, 1 to 5L), dijkstraLong(0) { if (it == 0) listOf(1 to 5) else emptyList() })
    }

    @Test
    fun `dijkstraLong calls neighbors once for every reached state even when a cost is lowered`() {
        // 4_294_967_296 is 0 as an Int, so a comparator that narrowed costs to Int would pop vertex 1 too early.
        val edges = listOf(
            listOf(1 to 4_294_967_296L, 2 to 1L),
            listOf(3 to 1L),
            listOf(1 to 1L, 3 to 20L),
            listOf(1 to 0L),
        )
        val calls = mutableMapOf<Int, Int>()

        val costs = dijkstraLong(0) { vertex ->
            calls[vertex] = (calls[vertex] ?: 0) + 1
            edges[vertex]
        }

        assertEquals(mapOf(0 to 0L, 1 to 2L, 2 to 1L, 3 to 3L), costs)
        assertEquals(mapOf(0 to 1, 1 to 1, 2 to 1, 3 to 1), calls)
    }

    @Test
    fun `dijkstraLong counts a repeated start once`() {
        val calls = mutableMapOf<Int, Int>()

        val costs = dijkstraLong(starts = listOf(0, 0, 1)) { vertex ->
            calls[vertex] = (calls[vertex] ?: 0) + 1
            listOf(vertex + 1 to 5_000_000_000L).filter { it.first <= 2 }
        }

        assertEquals(mapOf(0 to 0L, 1 to 0L, 2 to 5_000_000_000L), costs)
        assertEquals(mapOf(0 to 1, 1 to 1, 2 to 1), calls)
    }

    @Test
    fun `dijkstraLong rejects a negative cost`() {
        assertFailsWith<IllegalArgumentException> { dijkstraLong(0) { listOf(1 to -1L) } }
    }

    @Test
    fun `dijkstraLong reaches the largest Long and throws beyond it`() {
        val farthest = listOf(listOf(1 to Long.MAX_VALUE), emptyList())
        val beyond = listOf(listOf(1 to Long.MAX_VALUE), listOf(2 to 1L), emptyList())

        assertEquals(Long.MAX_VALUE, dijkstraLong(0) { farthest[it] }[1])
        val failure = assertFailsWith<ArithmeticException> { dijkstraLong(0) { beyond[it] } }
        assertEquals("The cost of 2 exceeds Long.MAX_VALUE", failure.message)
    }

    @Test
    fun `dijkstraLong throws when the state beyond the largest Long is null`() {
        assertFailsWith<ArithmeticException> {
            dijkstraLong<Int?>(0) { if (it == 0) listOf(1 to Long.MAX_VALUE) else listOf(null to 1L) }
        }
    }

    @Test
    fun `dijkstraLong rejects a negative step back into a finished state`() {
        assertFailsWith<IllegalArgumentException> {
            dijkstraLong(0) { if (it == 0) listOf(1 to 1L) else listOf(0 to -1L) }
        }
    }

    @Test
    fun `dijkstraLong ignores an overflowing step to a state that a cheaper path reaches later`() {
        val edges = listOf(listOf(1 to 1L, 2 to 2L), listOf(3 to Long.MAX_VALUE), listOf(3 to 1L), emptyList())

        assertEquals(mapOf(0 to 0L, 1 to 1L, 2 to 2L, 3 to 3L), dijkstraLong(0) { edges[it] })
    }

    @Test
    fun `dijkstraLong takes a list as a single state when the argument is named start`() {
        val costs = dijkstraLong(start = listOf(0, 0)) { (x, y) ->
            listOf(listOf(x + 1, y) to 2L, listOf(x, y + 1) to 3L).filter { (next, _) -> next.max() <= 2 }
        }

        assertEquals(10L, costs[listOf(2, 2)])
        assertEquals(9, costs.size)
    }

    @Test
    fun `aStar agrees with Floyd-Warshall on random graphs`() {
        for (seed in 0..<300) {
            val random = Random(seed)
            val graph = randomGraph(random, maxCost = 9)
            val starts = List(random.nextInt(0, 4)) { random.nextInt(graph.size) }
            val goals = List(random.nextInt(0, 3)) { random.nextInt(graph.size) }.toSet()
            val exact = List(graph.size) { cheapest(graph, listOf(it), goals) ?: Int.MAX_VALUE }

            // All 3 estimates are consistent, so no state is taken twice.
            for (estimates in listOf(exact.map { 0 }, exact, exact.map { it / 2 })) {
                val calls = mutableListOf<Int>()
                val cost = aStar(starts = starts, isGoal = goals::contains, estimate = estimates::get) { vertex ->
                    calls += vertex
                    graph.edges[vertex]
                }

                assertEquals(cheapest(graph, starts, goals), cost)
                assertEquals(calls.distinct(), calls)
                if (starts.size == 1) {
                    assertEquals(cost, aStar(starts.single(), goals::contains, estimates::get) { graph.edges[it] })
                }
            }
        }
    }

    @Test
    fun `aStar agrees with Floyd-Warshall when the estimate is a lower bound but not consistent`() {
        for (seed in 0..<300) {
            val random = Random(seed)
            // Most long steps cost more than a path of shorter steps to the same vertex, so costs are often lowered.
            val edges = List(9) { from -> (from + 1..8).map { it to (it - from) * (it - from) + random.nextInt(4) } }
            val graph = Graph(9, edges)
            val exact = List(9) { floydWarshall(graph, listOf(it), unitCosts = false).getValue(8) }
            val estimates = exact.map { if (random.nextBoolean()) it else 0 }

            assertEquals(exact[0], aStar(0, isGoal = { it == 8 }, estimate = estimates::get) { graph.edges[it] })
        }
    }

    @Test
    fun `aStar takes the larger cost first among equal sums and does not take a state again at the same cost`() {
        // The sums of 1 and 2 are 5 + 0 and 3 + 2. The step from 2 reaches 1 at the cost 5 again.
        for (steps in listOf(listOf(2 to 3, 1 to 5), listOf(1 to 5, 2 to 3))) {
            val edges = listOf(steps, emptyList(), listOf(1 to 2))

            assertEquals(null to listOf(0, 1, 2), costAndCalls(edges, estimates = listOf(0, 0, 2), goal = null))
            // With the sum 5 at the start too, 1 and 2 are compared before they reach the heap.
            assertEquals(null to listOf(0, 1, 2), costAndCalls(edges, estimates = listOf(5, 0, 2), goal = null))
        }
    }

    @Test
    fun `aStar takes the states in the order of cost plus estimate when a step lowers the sum`() {
        // The sums of 1, 2 and 3 are 5, 7 and 9, all below the 10 of the start.
        for (steps in listOf(listOf(1 to 1, 2 to 1, 3 to 1), listOf(3 to 1, 2 to 1, 1 to 1))) {
            val edges = listOf(steps, emptyList(), emptyList(), listOf(4 to 9))

            assertEquals(10 to listOf(0, 1, 2, 3), costAndCalls(edges, estimates = listOf(10, 4, 6, 8, 0), goal = 4))
        }
    }

    @Test
    fun `aStar takes a state once when neighbors returns it twice with the cheaper step second`() {
        // The sums of 1 are 5 and 3, both below the 13 of the start.
        val edges = listOf(listOf(1 to 5, 1 to 3), listOf(2 to 10))

        assertEquals(13 to listOf(0, 1), costAndCalls(edges, estimates = listOf(13, 0, 0), goal = 2))
    }

    @Test
    fun `aStar with estimate 0 calls its functions once for every reached state even when a cost is lowered`() {
        val edges = listOf(listOf(1 to 10, 2 to 1), listOf(3 to 1), listOf(1 to 1, 3 to 20), listOf(1 to 0))
        val tested = mutableListOf<Int>()
        val estimated = mutableListOf<Int>()
        val expanded = mutableListOf<Int>()

        val cost = aStar(
            start = 0,
            isGoal = { state -> false.also { tested += state } },
            estimate = { state -> 0.also { estimated += state } },
        ) { state ->
            expanded += state
            edges[state]
        }

        assertNull(cost)
        assertEquals(listOf(0, 2, 1, 3), tested)
        assertEquals(listOf(0, 1, 2, 3), estimated)
        assertEquals(listOf(0, 2, 1, 3), expanded)
    }

    @Test
    fun `aStar counts a repeated start once and takes the starts by their estimates`() {
        val estimated = mutableListOf<Int>()
        val calls = mutableListOf<Int>()

        val cost = aStar(
            starts = listOf(0, 10, 10, 5),
            isGoal = { it == 12 },
            estimate = { state -> (12 - state).also { estimated += state } },
        ) { state ->
            calls += state
            listOf(state + 1 to 2)
        }

        assertEquals(4, cost)
        assertEquals(listOf(0, 10, 5, 11, 12), estimated)
        assertEquals(listOf(10, 11), calls)
    }

    @Test
    fun `aStar does not detect an estimate above the real cost`() {
        // The cheapest path costs 8 and goes through 1, but the sum of 1 is 3 + 9, and the sum of the goal is 10 + 1.
        val edges = listOf(listOf(2 to 10, 1 to 3), listOf(2 to 5))
        val estimates = listOf(0, 9, 1)

        assertEquals(10, aStar(0, isGoal = { it == 2 }, estimate = estimates::get) { edges[it] })
    }

    @Test
    fun `aStar rejects a negative step out of the start and back into a finished state`() {
        val first = assertFailsWith<IllegalArgumentException> {
            aStar(0, isGoal = { false }, estimate = { 0 }) { listOf(1 to -1) }
        }
        val back = assertFailsWith<IllegalArgumentException> {
            aStar(0, isGoal = { false }, estimate = { 0 }) { if (it == 0) listOf(1 to 1) else listOf(0 to -1) }
        }

        assertEquals("The step from 0 to 1 has a negative cost: -1", first.message)
        assertEquals("The step from 1 to 0 has a negative cost: -1", back.message)
    }

    @Test
    fun `aStar rejects a negative estimate of a start and of a state that is never taken`() {
        val ofStart = assertFailsWith<IllegalArgumentException> {
            aStar(0, isGoal = { false }, estimate = { -1 }) { emptyList() }
        }
        val neverTaken = assertFailsWith<IllegalArgumentException> {
            aStar(0, isGoal = { it == 1 }, estimate = { if (it == 2) -1 else 0 }) { listOf(2 to 5, 1 to 1) }
        }

        assertEquals("The estimate of 0 is negative: -1", ofStart.message)
        assertEquals("The estimate of 2 is negative: -1", neverTaken.message)
    }

    @Test
    fun `aStar reaches the largest Int and throws beyond it`() {
        val edges = listOf(listOf(1 to Int.MAX_VALUE), listOf(2 to 1))

        assertEquals(Int.MAX_VALUE, aStar(0, isGoal = { it == 1 }, estimate = { 0 }) { edges[it] })
        val failure = assertFailsWith<ArithmeticException> {
            aStar(0, isGoal = { it == 2 }, estimate = { 0 }) { edges[it] }
        }
        assertEquals("The cost of 2 exceeds Int.MAX_VALUE", failure.message)
    }

    @Test
    fun `aStar throws when the state beyond the largest Int is null`() {
        assertFailsWith<ArithmeticException> {
            aStar<Int?>(0, isGoal = { false }, estimate = { 0 }) {
                if (it == 0) listOf(1 to Int.MAX_VALUE) else listOf(null to 1)
            }
        }
    }

    @Test
    fun `aStar ignores an overflowing step to a state that already costs less`() {
        val edges = listOf(listOf(1 to 2_000_000_000), listOf(0 to 2_000_000_000))

        assertEquals(null to listOf(0, 1), costAndCalls(edges, estimates = listOf(0, 0), goal = null))
    }

    @Test
    fun `aStar throws when only some of the states beyond the largest Int are reached later`() {
        val edges = mapOf(
            0 to listOf(1 to 1, 2 to 2),
            1 to listOf(3 to Int.MAX_VALUE, 4 to Int.MAX_VALUE, 5 to Int.MAX_VALUE),
            2 to listOf(3 to 1, 5 to 1),
        )

        val failure = assertFailsWith<ArithmeticException> {
            aStar(0, isGoal = { false }, estimate = { 0 }) { edges[it].orEmpty() }
        }
        assertEquals("The cost of 4 exceeds Int.MAX_VALUE", failure.message)
    }

    @Test
    fun `aStar returns the cost of a goal when the cost of another state is beyond the largest Int`() {
        val edges = listOf(listOf(1 to 1, 3 to 5), listOf(2 to Int.MAX_VALUE))

        assertEquals(5, aStar(0, isGoal = { it == 3 }, estimate = { 0 }) { edges[it] })
    }

    @Test
    fun `aStar compares sums beyond the largest Int exactly`() {
        // If the sums of 1, 2 and 3 all counted as the largest Int, 2 would be taken at 10 before 1 lowers it to 2.
        // With 4 listed first, a comparison by subtraction would overflow for 0 and 2, and 1 would be taken before 4.
        val edges = listOf(listOf(4 to 5, 2 to 10, 1 to 1), listOf(2 to 1), listOf(3 to 1), emptyList(), emptyList())
        val estimates = listOf(0, Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE, 0)

        assertEquals(null to listOf(0, 4, 1, 2, 3), costAndCalls(edges, estimates, goal = null))
    }

    @Test
    fun `aStar takes null as a state`() {
        assertEquals(4, aStar<Int?>(null, isGoal = { it == 1 }, estimate = { 0 }) { listOf(1 to 4) })
        assertEquals(3, aStar<Int?>(0, isGoal = { it == null }, estimate = { 0 }) { listOf(null to 3) })
    }

    @Test
    fun `aStar takes a list as a single state when the argument is named start`() {
        var calls = 0

        val cost = aStar(start = listOf(0, 0), isGoal = { it == listOf(2, 2) }, estimate = { 0 }) { (x, y) ->
            calls++
            listOf(listOf(x + 1, y) to 2, listOf(x, y + 1) to 3).filter { (next, _) -> next.max() <= 2 }
        }

        assertEquals(10, cost)
        assertEquals(8, calls)
    }
}
