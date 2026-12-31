/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package samples

import kodvent.graph.aStar
import kodvent.graph.bfs
import kodvent.graph.dijkstra
import kodvent.graph.dijkstraLong
import kodvent.grid.Direction
import kodvent.grid.Position
import kodvent.grid.neighbors
import kodvent.grid.toGrid
import kotlin.test.Test
import kotlin.test.assertEquals

class GraphSamples {

    @Test
    fun shortestPathInMaze() {
        val maze = listOf(
            ".#...",
            ".#.#.",
            "...#.",
            "####.",
            "#..#.",
        ).toGrid()

        val steps = bfs(Position(0, 0)) { p -> maze.neighbors(p).filter { maze[it] == '.' } }

        assertEquals(12, steps[Position(4, 4)])
        assertEquals(-1, steps[Position(1, 4)] ?: -1)
    }

    @Test
    fun floodFill() {
        val garden = listOf(
            "AAB",
            "ABB",
            "CCB",
        ).toGrid()

        val seen = mutableSetOf<Position>()
        val areas = mutableListOf<Int>()
        for (position in garden.positions) {
            if (position in seen) continue
            val region = bfs(position) { p -> garden.neighbors(p).filter { garden[it] == garden[p] } }.keys
            seen += region
            areas += region.size
        }

        assertEquals(listOf(3, 4, 2), areas)
    }

    @Test
    fun statesThatAreNotCells() {
        // Jugs of 3 and 5 liters: fill one, empty one, or pour one into the other
        val steps = bfs(0 to 0) { (small, big) ->
            val toBig = minOf(small, 5 - big)
            val toSmall = minOf(big, 3 - small)
            listOf(
                3 to big, small to 5, 0 to big, small to 0,
                small - toBig to big + toBig, small + toSmall to big - toSmall,
            )
        }

        assertEquals(6, steps.filterKeys { (_, big) -> big == 4 }.values.min())
    }

    @Test
    fun endlessStates() {
        // Double the number or add 1 to it. There is no largest number, so only maxDistance stops the search
        val reached = bfs(1, maxDistance = 3) { n -> listOf(2 * n, n + 1) }

        assertEquals(listOf(1, 2, 3, 4, 5, 6, 8), reached.keys.sorted())
    }

    @Test
    fun endlessStatesFromSeveralStarts() {
        // Step 1 down or 1 up from 0 and from 10. The integers have no end, so only maxDistance stops the search
        val reached = bfs(starts = listOf(0, 10), maxDistance = 2) { n -> listOf(n - 1, n + 1) }

        assertEquals(listOf(-2, -1, 0, 1, 2, 8, 9, 10, 11, 12), reached.keys.sorted())
    }

    @Test
    fun severalStarts() {
        val map = listOf(
            "S...",
            "....",
            "...S",
        ).toGrid()

        val toNearest = bfs(starts = map.positionsOf('S')) { p -> map.neighbors(p) }

        assertEquals(0, toNearest[Position(3, 2)])
        assertEquals(2, toNearest[Position(3, 0)])
        assertEquals(2, toNearest.values.max())
    }

    @Test
    fun dijkstraOnGraph() {
        val edges = listOf(
            listOf(1 to 7, 2 to 9, 5 to 14),
            listOf(0 to 7, 2 to 10, 3 to 15),
            listOf(0 to 9, 1 to 10, 3 to 11, 5 to 2),
            listOf(1 to 15, 2 to 11, 4 to 6),
            listOf(3 to 6, 5 to 9),
            listOf(0 to 14, 2 to 2, 4 to 9),
        )

        val costs = dijkstra(0) { vertex -> edges[vertex] }

        assertEquals(listOf(0, 7, 9, 20, 20, 11), edges.indices.map { costs.getValue(it) })
    }

    @Test
    fun dijkstraOverStates() {
        // The cheapest route to the bottom-right cell with at most two steps in a row in one direction
        data class Cart(val position: Position, val direction: Direction, val run: Int)

        val grid = listOf(
            "1111",
            "9951",
            "9991",
        ).toGrid { it.digitToInt() }

        val origin = Position(0, 0)
        val starts = listOf(Cart(origin, Direction.RIGHT, 0), Cart(origin, Direction.DOWN, 0))
        val costs = dijkstra(starts = starts) { (position, direction, run) ->
            listOf(direction, direction.turnLeft(), direction.turnRight())
                .map { Cart(position + it, it, if (it == direction) run + 1 else 1) }
                .filter { it.position in grid && it.run <= 2 }
                .map { it to grid[it.position] }
        }

        // Three steps to the right in a row are not allowed, so the route goes through the 5
        assertEquals(9, costs.filterKeys { it.position == grid.positions.last() }.values.min())
    }

    @Test
    fun costsBeyondInt() {
        // Every level is a corridor of 5 rooms, and a step costs the cheapest walk through the level below
        val walk = (1..16).fold(1L) { step, _ ->
            dijkstraLong(0) { room -> listOf(room - 1, room + 1).filter { it in 0..4 }.map { it to step } }.getValue(4)
        }

        assertEquals(4_294_967_296, walk)
    }

    @Test
    fun costsBeyondIntFromSeveralStarts() {
        // The declared type makes the literals Long
        val edges: List<List<Pair<Int, Long>>> = listOf(
            listOf(1 to 2_000_000_000),
            listOf(2 to 2_000_000_000),
            emptyList(),
            listOf(1 to 1_000_000_000),
        )

        val costs = dijkstraLong(starts = listOf(0, 3)) { vertex -> edges[vertex] }

        assertEquals(3_000_000_000, costs[2])
    }

    @Test
    fun aStarOverStates() {
        // The fewest instructions that bring every robot to a shelter. One instruction moves all the robots
        val maze = listOf(
            "#########",
            "#@..#@..#",
            "###.#.###",
            "###S#S###",
            "#########",
        ).toGrid()

        // An instruction moves a robot by 1 cell at most, so the largest distance to a shelter is a lower bound
        val toShelter = bfs(starts = maze.positionsOf('S')) { p -> maze.neighbors(p).filter { maze[it] != '#' } }
        fun estimate(robots: List<Position>) = robots.maxOf { toShelter.getValue(it) }

        val instructions = aStar(
            start = maze.positionsOf('@'),
            isGoal = { estimate(it) == 0 },
            estimate = ::estimate,
        ) { robots ->
            Direction.entries.map { direction ->
                robots.map { robot -> (robot + direction).takeIf { maze[it] != '#' } ?: robot } to 1
            }
        }

        assertEquals(5, instructions)
    }

    @Test
    fun aStarFromSeveralStarts() {
        val maze = listOf(
            ".S#E.",
            "..#..",
            "....S",
        ).toGrid()
        val end = maze.positionOf('E')

        // The S nearer to E is behind a wall, so the path comes from the other one
        val steps = aStar(
            starts = maze.positionsOf('S'),
            isGoal = { it == end },
            estimate = { it.manhattanDistanceTo(end) },
        ) { p -> maze.neighbors(p).filter { maze[it] != '#' }.map { it to 1 } }

        assertEquals(3, steps)
    }
}
