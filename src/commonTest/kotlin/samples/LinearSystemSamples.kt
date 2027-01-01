/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package samples

import kodvent.math.LinearExpression
import kodvent.math.solveLinearSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LinearSystemSamples {

    @Test
    fun basicUsage() {
        // The sum of a and b is 10, their difference is 3, and m is halfway between them
        val equations = listOf(
            listOf("a" to 1, "b" to 1) to 10,
            listOf("a" to 1, "b" to -1) to 3,
            listOf("m" to 2, "a" to -1, "b" to -1) to 0,
        )

        val solution = solveLinearSystem(equations)!!

        assertEquals(6.5, solution.getValue("a").toDouble())
        assertEquals(5, solution.getValue("m").toInt())
        assertEquals("{a=13/2, b=7/2, m=5}", solution.toString())

        assertNull(solveLinearSystem(equations + (listOf("m" to 1) to 6)))
    }

    @Test
    fun freeUnknowns() {
        val equations = listOf(
            listOf("x" to 1, "y" to 1, "z" to 1) to 10,
            listOf("y" to 1, "z" to -1) to 2,
        )

        val solution = solveLinearSystem(equations)!!

        assertEquals("{x=8 - 2*z, y=2 + 1*z, z=1*z}", solution.toString())
        assertEquals(listOf("z"), solution.values.flatMap { it.unknowns }.distinct())

        val x = solution.getValue("x")
        assertEquals(setOf("z"), x.unknowns)
        assertEquals(2, x.at { 3 }.toInt())

        val order = listOf("x" to 0, "z" to 0) to 0
        assertEquals("{x=12 - 2*y, z=-2 + 1*y, y=1*y}", solveLinearSystem(listOf(order) + equations).toString())
    }

    @Test
    fun matrixOfCoefficients() {
        val matrix = listOf(
            listOf(2, 3),
            listOf(1, -1),
        )

        val (x, y) = solveLinearSystem(matrix, constants = listOf(12, 1))!!

        assertEquals(3, x.toInt())
        assertEquals(2, y.toInt())

        // Button a moves a claw by 5 to the right and 2 up, button b by 3 to the right and 7 up
        val a = listOf(5, 2)
        val b = listOf(3, 7)
        val presses = solveLinearSystem(a.indices.map { listOf(a[it], b[it]) }, constants = listOf(38, 50))!!
        assertEquals("[4, 6]", presses.toString())

        val (first) = solveLinearSystem(listOf(listOf(1, 1, 1)), listOf(10))!!
        assertEquals(setOf(1, 2), first.unknowns)
        assertEquals(3, first.at { column -> if (column == 1) 5 else 2 }.toInt())
    }

    @Test
    fun wholeSolution() {
        // Button a moves a claw by 5 to the right and 2 up, button b by 3 to the right and 7 up
        fun presses(x: Long, y: Long): Map<String, LinearExpression<String>> =
            solveLinearSystem(listOf(listOf("a" to 5, "b" to 3) to x, listOf("a" to 2, "b" to 7) to y))!!

        val reached = presses(38_000_000_000_000, 50_000_000_000_000)
        assertTrue(reached.values.all { it.unknowns.isEmpty() })
        assertEquals(4_000_000_000_000, reached.getValue("a").toLong())
        assertEquals(6_000_000_000_000, reached.getValue("b").toLong())

        val missed = presses(39, 50)
        assertNull(missed.getValue("a").toLongOrNull())
        assertEquals("123/29", missed.getValue("a").toString())
    }

    @Test
    fun smallestSolution() {
        // A button increments some of the 3 counters. The fewest presses that bring every counter to its goal
        val buttons = listOf(setOf(0, 1), setOf(1, 2), setOf(0, 2), setOf(0, 1, 2), setOf(1))
        val goals = listOf(7, 9, 8)

        val presses = solveLinearSystem(goals.mapIndexed { counter, goal ->
            buttons.indices.map { it to if (counter in buttons[it]) 1 else 0 } to goal
        })!!

        val free = presses.values.flatMap { it.unknowns }.distinct()
        assertEquals(listOf(3, 4), free)
        val choices = free.fold(sequenceOf(emptyMap<Int, Int>())) { choices, button ->
            val limit = buttons[button].minOf { goals[it] }
            choices.flatMap { choice -> (0..limit).map { choice + (button to it) } }
        }

        fun total(choice: Map<Int, Int>): Long? = presses.values.sumOf { count ->
            count.at { choice.getValue(it) }.toLongOrNull()?.takeIf { it >= 0 } ?: return null
        }
        assertEquals(9, choices.mapNotNull(::total).min())
    }
}
