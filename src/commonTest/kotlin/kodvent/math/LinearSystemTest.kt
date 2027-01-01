/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.math

import kodvent.graph.bfs
import kotlin.math.absoluteValue
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

class LinearSystemTest {

    private class Fraction(numerator: Long, denominator: Long) {
        private val divisor = gcd(numerator, denominator) * if (denominator < 0) -1 else 1
        val numerator = numerator / divisor
        val denominator = denominator / divisor

        operator fun minus(other: Fraction) =
            Fraction(numerator * other.denominator - other.numerator * denominator, denominator * other.denominator)

        operator fun times(other: Fraction) = Fraction(numerator * other.numerator, denominator * other.denominator)
        operator fun div(other: Fraction) = Fraction(numerator * other.denominator, denominator * other.numerator)
        override fun toString() = if (denominator == 1L) "$numerator" else "$numerator/$denominator"
    }

    private fun rowsByPivot(rows: List<List<Long>>, width: Int): Map<Int, List<Fraction>> {
        val open = rows.map { row -> row.map { Fraction(it, 1) } }.toMutableList()
        val result = mutableMapOf<Int, List<Fraction>>()
        for (pivot in 0..width) {
            val found = open.find { it[pivot].numerator != 0L } ?: continue
            open.remove(found)
            val row = found.map { it / found[pivot] }
            fun List<Fraction>.cleared() = zip(row) { value, other -> value - this[pivot] * other }
            open.indices.forEach { open[it] = open[it].cleared() }
            result.keys.forEach { result[it] = result.getValue(it).cleared() }
            result[pivot] = row
        }
        return result
    }

    private fun randomRows(random: Random, width: Int): List<List<Long>> {
        val rows = List(random.nextInt(1, 5)) { List(width + 1) { random.nextLong(-3, 4) * random.nextInt(2) } }
        return rows + List(random.nextInt(3)) { rows.random(random).zip(rows.random(random)) { a, b -> 2 * a - b } }
    }

    private fun equations(rows: List<List<Long>>, width: Int): List<LinearEquation<Int>> {
        val order = List(width) { 0L } + 0L
        return (listOf(order) + rows).map { row -> (0..<width).map { it to row[it] } to row[width] }
    }

    private fun solve(vararg equations: LinearEquation<String>): Map<String, LinearExpression<String>>? =
        solveLinearSystem(equations.asList())

    private fun number(numerator: Number, denominator: Number = 1): LinearExpression<String> =
        solve(listOf("x" to denominator) to numerator)!!.getValue("x")

    private fun timesPowerOfTwo(number: Long, exponent: Int): LinearExpression<Int> {
        val factors = List(exponent.absoluteValue / 62) { 1L shl 62 } + (1L shl exponent.absoluteValue % 62)
        val chain = factors.mapIndexed { i, factor ->
            (if (exponent > 0) listOf(i to factor, i + 1 to -1L) else listOf(i to 1L, i + 1 to -factor)) to 0L
        }
        return solveLinearSystem(listOf(listOf(0 to 1L) to number) + chain)!!.getValue(factors.size)
    }

    private fun texts(solution: Map<*, LinearExpression<*>>?): String = solution.toString()

    @Test
    fun `solveLinearSystem returns every unknown in the order of the first occurrence`() {
        val solution = solve(listOf("y" to 2, "x" to 3) to 7, listOf("x" to 1, "z" to 1) to 3, listOf("y" to 1) to 2)

        assertEquals("{y=2, x=1, z=2}", texts(solution))
    }

    @Test
    fun `solveLinearSystem gives the unknowns through free unknowns that occur after them`() {
        val solution = solve(listOf("a" to 2, "b" to 1, "c" to 4) to 5, listOf("c" to 3, "d" to 1, "e" to -6) to 0)

        assertEquals("{a=5/2 - 1/2*b + 2/3*d - 4*e, b=1*b, c=-1/3*d + 2*e, d=1*d, e=1*e}", texts(solution))
        assertEquals(
            listOf(setOf("b", "d", "e"), setOf("b"), setOf("d", "e"), setOf("d"), setOf("e")),
            solution!!.values.map { it.unknowns }
        )
    }

    @Test
    fun `solveLinearSystem agrees with an elimination in fractions on random systems`() {
        for (seed in 0..<1000) {
            val random = Random(seed)
            val width = random.nextInt(1, 6)
            val rows = randomRows(random, width)
            val expected = rowsByPivot(rows, width)
            val solution = solveLinearSystem(equations(rows, width))

            assertEquals(width in expected, solution == null)
            if (solution == null) continue
            assertEquals((0..<width).toList(), solution.keys.toList())
            for ((unknown, expression) in solution) {
                val row = expected[unknown]
                val free =
                    if (row == null) listOf(unknown) else (unknown + 1..<width).filter { row[it].numerator != 0L }
                val values = List(width) { random.nextLong(-9, 10) }
                val value = row?.let {
                    free.fold(row[width]) { sum, column -> sum - row[column] * Fraction(values[column], 1) }
                } ?: values[unknown]

                assertEquals(free, expression.unknowns.toList())
                assertEquals(value.toString(), expression.at { values[it] }.toString())
            }
        }
    }

    @Test
    fun `solveLinearSystem does not depend on the order of the equations`() {
        for (seed in 0..<300) {
            val random = Random(seed)
            val width = random.nextInt(1, 6)
            val equations = equations(randomRows(random, width), width)
            val shuffled = equations.take(1) + equations.drop(1).shuffled(random)

            assertEquals(solveLinearSystem(equations), solveLinearSystem(shuffled))
        }
    }

    @Test
    fun `solveLinearSystem prefers the unknowns that occur later as free unknowns`() {
        val equations = listOf(listOf("x" to 1, "y" to 1, "z" to 1) to 10, listOf("y" to 1, "z" to -1) to 2)
        val order = listOf("x" to 0, "z" to 0, "y" to 0) to 0

        assertEquals("{x=8 - 2*z, y=2 + 1*z, z=1*z}", texts(solveLinearSystem(equations)))
        assertEquals("{y=6 - 1/2*x, z=4 - 1/2*x, x=1*x}", texts(solveLinearSystem(equations.reversed())))
        assertEquals("{x=12 - 2*y, z=-2 + 1*y, y=1*y}", texts(solveLinearSystem(listOf(order) + equations)))
    }

    @Test
    fun `solveLinearSystem adds up the coefficients of an unknown that occurs several times`() {
        val max = Long.MAX_VALUE

        assertEquals("{x=2}", texts(solve(listOf("x" to 1, "x" to 1) to 4)))
        assertEquals("{x=3 - 2*y, y=1*y}", texts(solve(listOf("x" to 3, "y" to 2, "x" to -2) to 3)))
        assertEquals("{x=1/$max}", texts(solve(listOf("x" to max, "x" to max, "x" to max) to 3)))
        assertEquals("{x=3}", texts(solve(listOf("x" to max, "x" to 1 - max) to 3)))
        assertEquals("{x=1*x, y=5}", texts(solve(listOf("x" to 1, "y" to 1, "x" to -1) to 5)))
        assertNull(solve(listOf("x" to 1, "x" to -1) to 5))
        assertFailsWith<IllegalArgumentException> { solve(listOf("x" to 0.5, "x" to 0.5) to 1) }
    }

    @Test
    fun `solveLinearSystem takes equations without unknowns or with zero coefficients only`() {
        val nothing = emptyList<Pair<String, Int>>()

        assertEquals("{}", texts(solve()))
        assertEquals("{}", texts(solve(nothing to 0, nothing to 0)))
        assertNull(solve(nothing to 5))
        assertNull(solve(listOf("x" to 1, "y" to 1) to 3, nothing to 1))
        assertNull(solve(listOf("x" to 0) to 5))
        assertEquals("{x=1*x, y=1*y}", texts(solve(listOf("x" to 0, "y" to 0) to 0, listOf("x" to 0) to 0)))
        assertEquals(
            "{x=5, z=1*z, y=2}",
            texts(solve(listOf("x" to 1, "z" to 0) to 5, listOf("x" to 1, "y" to 1) to 7))
        )
        assertEquals("{x=3, y=2}", texts(solve(listOf("x" to 0, "y" to 1) to 2, listOf("x" to 1, "y" to 0) to 3)))
    }

    @Test
    fun `solveLinearSystem solves one equation with one unknown`() {
        assertEquals("3", number(12, 4).toString())
        assertEquals("3/2", number(6, 4).toString())
        assertEquals("-7/3", number(7, -3).toString())
        assertEquals("0", number(0, -3).toString())
        assertEquals("-1", number(Long.MAX_VALUE, -Long.MAX_VALUE).toString())
        assertEquals("1", number(Long.MIN_VALUE, Long.MIN_VALUE).toString())
    }

    @Test
    fun `solveLinearSystem takes equations whose constants are all 0`() {
        assertEquals("{x=0, y=0}", texts(solve(listOf("x" to 1, "y" to 1) to 0, listOf("x" to 1, "y" to -1) to 0)))
        assertEquals("{x=-1*y, y=1*y}", texts(solve(listOf("x" to 1, "y" to 1) to 0)))
    }

    @Test
    fun `solveLinearSystem determines an unknown although others stay free`() {
        val solution = solve(listOf("x" to 1, "y" to 1, "z" to 1) to 6, listOf("y" to 1, "z" to 1) to 5)

        assertEquals("{x=1, y=5 - 1*z, z=1*z}", texts(solution))
    }

    @Test
    fun `solveLinearSystem ignores an equation that follows from the others but not a contradiction`() {
        val equations = arrayOf(listOf("x" to 1, "y" to 1) to 3, listOf("x" to 1, "y" to -1) to 1)

        assertEquals("{x=2, y=1}", texts(solve(*equations, equations[0], listOf("x" to 3, "y" to 1) to 7)))
        assertNull(solve(*equations, listOf("x" to 3, "y" to 1) to 8))
        assertNull(solve(listOf("x" to 1, "y" to 1) to 3, listOf("x" to 2, "y" to 2) to 7))
        assertEquals(
            "{x=3 - 2*y, y=1*y}",
            texts(solve(listOf("x" to 1, "y" to 2) to 3, listOf("x" to -3, "y" to -6) to -9))
        )
    }

    @Test
    fun `solveLinearSystem takes whole numbers of every type`() {
        for (three in listOf<Number>(3.toByte(), 3.toShort(), 3, 3L, 3f, 3.0)) {
            assertEquals("{x=2}", texts(solve(listOf("x" to three) to 6)))
            assertEquals("{x=1/2}", texts(solve(listOf("x" to 6) to three)))
        }
        assertEquals("{x=1*x, y=0}", texts(solve(listOf("x" to -0.0, "y" to 1) to -0.0)))
    }

    @Test
    fun `solveLinearSystem takes numbers up to the limits of Long exactly`() {
        assertEquals(Long.MAX_VALUE, number(Long.MAX_VALUE).toLong())
        assertEquals(Long.MIN_VALUE, number(Long.MIN_VALUE).toLong())
        assertEquals(Long.MIN_VALUE, number(-9223372036854775808.0).toLong())
        assertEquals(9223372036854774784, number(9223372036854774784.0).toLong())
        assertEquals("1/9223372036854775808", number(-1, Long.MIN_VALUE).toString())
        assertFailsWith<IllegalArgumentException> { number(9223372036854775808.0) }
        assertFailsWith<IllegalArgumentException> { number(-9223372036854777856.0) }
    }

    @Test
    fun `solveLinearSystem and at throw IllegalArgumentException for other numbers`() {
        val otherNumber = object : Number() {
            override fun toByte(): Byte = 1
            override fun toShort(): Short = 1
            override fun toInt(): Int = 1
            override fun toLong(): Long = 1
            override fun toFloat(): Float = 1f
            override fun toDouble(): Double = 1.0
        }
        val free = solve(listOf("x" to 1, "y" to 1) to 3)!!.getValue("x")
        val contradiction = listOf("x" to 0) to 1

        val notFinite = listOf(Double.NaN, Float.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)
        for (bad in listOf(0.5, 0.1f, 1e300, otherNumber) + notFinite) {
            assertFailsWith<IllegalArgumentException> { solve(listOf("x" to bad) to 1) }
            assertFailsWith<IllegalArgumentException> { solve(listOf("x" to 1) to bad) }
            assertFailsWith<IllegalArgumentException> { solve(contradiction, listOf("x" to bad) to 1) }
            assertFailsWith<IllegalArgumentException> { free.at { bad } }
        }
    }

    @Test
    fun `solveLinearSystem is exact for numbers of every size`() {
        val chain = (1..4).map { i -> listOf(i to 1L, i - 1 to -Long.MAX_VALUE) to 0L }
        val solution = solveLinearSystem(chain + (listOf(0 to 1L) to Long.MAX_VALUE))!!

        assertEquals(
            "66749594872528440038659400431137192519314960677663778810642210898138927029830146832929608695807",
            solution.getValue(4).toString()
        )
        for (seed in 0..<50) {
            val random = Random(seed)
            val factors = List(20) { random.nextLong() shr random.nextInt(60) or 1L }
            val there = factors.mapIndexed { i, factor -> listOf(i + 1 to 1L, i to -factor) to 0L }
            val back = factors.shuffled(random)
                .mapIndexed { i, factor -> listOf(i + 21 to factor, i + 20 to -1L) to 0L }
            val equations = (there + back + (listOf(0 to 1L) to Long.MIN_VALUE)).shuffled(random)

            assertEquals(Long.MIN_VALUE, solveLinearSystem(equations)!!.getValue(40).toLong())
        }
    }

    @Test
    fun `solveLinearSystem is fast when the equations form many cycles`() {
        val n = 14
        val equations = (0..<n * n).map { cell ->
            val x = cell % n
            val y = cell / n
            if (x == 0 || y == 0 || x == n - 1 || y == n - 1) listOf(cell to 1) to x + y
            else listOf(cell to 4, cell - 1 to -1, cell + 1 to -1, cell - n to -1, cell + n to -1) to 0
        }

        val solution = solveLinearSystem(equations)!!

        assertEquals(List(n * n) { it % n + it / n }, (0..<n * n).map { solution.getValue(it).toInt() })
    }

    @Test
    fun `solveLinearSystem takes thousands of unknowns`() {
        val n = 2000
        val steps = (1..<n).map { listOf(it to 1, it - 1 to -1) to 1 }

        val solution = solveLinearSystem(steps + (listOf(0 to 1) to 5))!!

        assertEquals(List(n) { it + 5L }, List(n) { solution.getValue(it).toLong() })
    }

    @Test
    fun `solveLinearSystem is fast when one equation has all unknowns and the others are short`() {
        val n = 400
        val sum = (0..n).map { it to 1 } to n * (n + 1) / 2
        val differences = (1..n).map { listOf(0 to 1, it to -1) to -it }
        // The same from both ends, so that the last equation is as slow a pivot row as the first one.
        // x0 = 0 makes the right choice 9 times faster on Native.
        val equations = listOf(sum) + differences + (listOf(0 to 1) to 0) + differences.reversed() + sum

        // With the first, the last or the longest equation as the pivot row, this takes 1 to 3 seconds on the JVM
        // and 7 to 80 seconds on the other targets, instead of at most 0.1 seconds.
        val (solution, elapsed) = measureTimedValue { solveLinearSystem(equations)!! }

        assertEquals(List(n + 1) { it.toLong() }, List(n + 1) { solution.getValue(it).toLong() })
        assertTrue(elapsed < 1.seconds)
    }

    @Test
    fun `solveLinearSystem iterates over the equations once`() {
        val equations = sequenceOf(listOf("x" to 1, "y" to 1) to 3, listOf("y" to 1) to 1).constrainOnce()

        assertEquals("{x=2, y=1}", texts(solveLinearSystem(equations.asIterable())))
    }

    @Test
    fun `solveLinearSystem does not change the equations`() {
        fun equations() = listOf(mutableListOf("x" to 2, "y" to 0) to 4, mutableListOf("y" to 3, "x" to 1) to 5)
        val equations = equations()

        assertEquals("{x=2, y=1}", texts(solveLinearSystem(equations)))
        assertEquals(equations(), equations)
    }

    @Test
    fun `solveLinearSystem takes unknowns of any type`() {
        val equations = listOf(listOf(null to 1, listOf(1, 2) to 1) to 5, listOf(listOf(1, 2) to 1) to 3)

        assertEquals(mapOf(null to 2, listOf(1, 2) to 3), solveLinearSystem(equations)!!.mapValues { it.value.toInt() })
        assertEquals(
            "{x=3, x=4, 7=5}",
            texts(solveLinearSystem(listOf(listOf("x" to 1) to 3, listOf('x' to 1) to 4, listOf(7 to 1) to 5)))
        )
    }

    @Test
    fun `solveLinearSystem returns an expression for every column of a matrix`() {
        val matrix = listOf(listOf(0, 2, 0, 1, 0), listOf(0, 0, 0, 3, -6))

        assertEquals("[1*[0], 5/2 - 1*[4], 1*[2], 2*[4], 1*[4]]", solveLinearSystem(matrix, listOf(5, 0)).toString())
        assertNull(solveLinearSystem(matrix + listOf(List(5) { 0 }), listOf(5, 0, 1)))
    }

    @Test
    fun `solveLinearSystem gives the same for a matrix and for equations with the columns as unknowns`() {
        for (seed in 0..<300) {
            val random = Random(seed)
            val width = random.nextInt(1, 6)
            val rows = randomRows(random, width)

            val solution = solveLinearSystem(rows.map { it.dropLast(1) }, rows.map { it.last() })

            val expected = solveLinearSystem(equations(rows, width))
            assertEquals(expected, solution?.let { it.indices.zip(it).toMap() })
        }
    }

    @Test
    fun `solveLinearSystem takes a matrix without rows or without columns`() {
        assertEquals(emptyList(), solveLinearSystem(emptyList(), emptyList()))
        assertEquals(emptyList(), solveLinearSystem(listOf(emptyList(), emptyList()), listOf(0, 0)))
        assertNull(solveLinearSystem(listOf(emptyList(), emptyList()), listOf(0, 5)))
    }

    @Test
    fun `solveLinearSystem throws IllegalArgumentException for a matrix of another shape or with other numbers`() {
        val rows = listOf(listOf(1, 1), listOf(1, -1))

        val constants = assertFailsWith<IllegalArgumentException> { solveLinearSystem(rows, listOf(1)) }
        assertEquals("2 rows need as many constants, but got 1", constants.message)
        assertFailsWith<IllegalArgumentException> { solveLinearSystem(rows, listOf(1, 2, 3)) }
        assertFailsWith<IllegalArgumentException> { solveLinearSystem(emptyList(), listOf(0)) }
        assertFailsWith<IllegalArgumentException> { solveLinearSystem(listOf(listOf(1, 1), listOf(1)), listOf(1, 2)) }
        val sizes = assertFailsWith<IllegalArgumentException> {
            solveLinearSystem(listOf(listOf(1), listOf(1), listOf(1, 1)), listOf(1, 2, 3))
        }
        assertEquals("The rows have different sizes: [1, 1, 2]", sizes.message)
        assertFailsWith<IllegalArgumentException> { solveLinearSystem(listOf(listOf(0.5)), listOf(1)) }
        assertFailsWith<IllegalArgumentException> { solveLinearSystem(listOf(listOf(1)), listOf(Double.NaN)) }
    }

    @Test
    fun `toInt and toLong reach the limits of their types and throw ArithmeticException beyond them`() {
        assertEquals(Int.MAX_VALUE, number(Int.MAX_VALUE).toInt())
        assertEquals(Int.MIN_VALUE, number(Int.MIN_VALUE).toInt())
        assertFailsWith<ArithmeticException> { number(Int.MAX_VALUE + 1L).toInt() }
        assertFailsWith<ArithmeticException> { number(Int.MIN_VALUE - 1L).toInt() }
        assertEquals(Long.MIN_VALUE, timesPowerOfTwo(-1, 63).toLong())
        assertFailsWith<ArithmeticException> { timesPowerOfTwo(1, 63).toLong() }
        assertNull(timesPowerOfTwo(1, 63).toLongOrNull())
        assertNull(timesPowerOfTwo(1, 64).toLongOrNull())
        assertFailsWith<ArithmeticException> { timesPowerOfTwo(1, 64).toInt() }
    }

    @Test
    fun `reads of a fraction as a whole number fail`() {
        val fraction = number(-7, 3)

        val toInt = assertFailsWith<ArithmeticException> { fraction.toInt() }
        assertEquals("-7/3 is not a whole number that fits in an Int", toInt.message)
        val toLong = assertFailsWith<ArithmeticException> { fraction.toLong() }
        assertEquals("-7/3 is not a whole number that fits in a Long", toLong.message)
        assertNull(fraction.toLongOrNull())
    }

    @Test
    fun `reads of an expression with unknowns fail`() {
        val expression = solve(listOf("x" to 1, "y" to 1) to 3)!!.getValue("x")

        assertFailsWith<NoSuchElementException> { expression.toInt() }
        assertFailsWith<NoSuchElementException> { expression.toLong() }
        assertFailsWith<NoSuchElementException> { expression.toDouble() }
        val toLongOrNull = assertFailsWith<NoSuchElementException> { expression.toLongOrNull() }
        assertEquals("The value is 3 - 1*y, which depends on [y]", toLongOrNull.message)
    }

    @Test
    fun `toLongOrNull returns null only for a number`() {
        val solution = solve(listOf("x" to 2) to 1, listOf("y" to 2, "z" to 1) to 1)!!

        assertNull(solution.getValue("x").toLongOrNull())
        assertFailsWith<NoSuchElementException> { solution.getValue("y").toLongOrNull() }
        assertFailsWith<NoSuchElementException> { solution.getValue("z").toLongOrNull() }
        assertNull(solution.getValue("y").at { 2 }.toLongOrNull())
        assertEquals(-1, solution.getValue("y").at { 3 }.toLongOrNull())
    }

    @Test
    fun `toDouble returns the nearest Double and a tie goes to the even one`() {
        val limit = 1L shl 53

        assertEquals(-7.0 / 3, number(-7, 3).toDouble())
        assertEquals(limit.toDouble(), number(limit + 1).toDouble())
        assertEquals(1.0, number(limit + 2, limit + 1).toDouble())
        assertEquals(limit + 4.0, number(limit + 3).toDouble())
        assertEquals(-(limit + 4.0), number(-(4 * limit + 13), 4).toDouble())
        assertEquals(0L, number(0, -5).toDouble().toRawBits())
    }

    @Test
    fun `toDouble agrees with the division of whole Doubles`() {
        val random = Random(78)
        repeat(1000) {
            val numerator = random.nextLong(1L shl 53) shr random.nextInt(50)
            val denominator = (random.nextLong(1L shl 53) shr random.nextInt(50)) + 1

            assertEquals(numerator.toDouble() / denominator, number(numerator, denominator).toDouble())
        }
    }

    @Test
    fun `toDouble rounds beyond the smallest and the largest Double`() {
        assertEquals(Double.MIN_VALUE, timesPowerOfTwo(1, -1074).toDouble())
        assertEquals(0L, timesPowerOfTwo(-1, -1075).toDouble().toRawBits())
        assertEquals(2 * Double.MIN_VALUE, timesPowerOfTwo(3, -1075).toDouble())
        assertEquals(Double.MAX_VALUE, timesPowerOfTwo((1L shl 55) - 3, 969).toDouble())
        assertEquals(Double.POSITIVE_INFINITY, timesPowerOfTwo((1L shl 55) - 2, 969).toDouble())
        assertEquals(Double.POSITIVE_INFINITY, timesPowerOfTwo(3, 1023).toDouble())
        assertEquals(Double.NEGATIVE_INFINITY, timesPowerOfTwo(-1, 5000).toDouble())
    }

    @Test
    fun `at asks once for each unknown and returns an exact number`() {
        val solution = solve(listOf("x" to 2, "y" to -Long.MAX_VALUE, "z" to 1) to 1)!!
        val asked = mutableListOf<String>()

        val value = solution.getValue("x").at {
            asked += it
            if (it == "y") Long.MAX_VALUE else 4
        }

        assertEquals(listOf("y", "z"), asked)
        assertEquals("42535295865117307923698453892116250623", value.toString())
        assertEquals(emptySet(), value.unknowns)
        assertEquals(value, value.at { error("There is no unknown") })
    }

    @Test
    fun `equals and hashCode compare the exact value`() {
        val expression = solve(listOf("x" to 2, "y" to 4, "z" to 6) to 8)!!.getValue("x")
        val scaled = solve(listOf("x" to -3, "y" to -6, "z" to -9) to -12)!!.getValue("x")
        val half = number(1, 2)

        assertEquals(expression, scaled)
        assertEquals(expression.hashCode(), scaled.hashCode())
        assertEquals(number(-5), expression.at { if (it == "y") 3 else 1 })
        assertEquals(half, solve(listOf("x" to 4, "y" to 2) to 0)!!.getValue("x").at { -1 })
        assertEquals(half.hashCode(), solve(listOf("x" to 4, "y" to 2) to 0)!!.getValue("x").at { -1 }.hashCode())
        assertNotEquals(half, number(1, 3))
        assertNotEquals(number(1L shl 53), number((1L shl 53) + 1))
        assertNotEquals(number(1L shl 60), number(-(1L shl 60)))
        assertNotEquals(expression, solve(listOf("x" to 1, "y" to 2, "z" to 3) to 5)!!.getValue("x"))
        assertNotEquals(expression, solve(listOf("x" to 1, "y" to 2, "z" to 4) to 4)!!.getValue("x"))
    }

    @Test
    fun `toString shows the number and the multiples of the unknowns`() {
        assertEquals("0", number(0).toString())
        assertEquals("-7/3", number(14, -6).toString())
        assertEquals("1000000000000000000000000", solve(
            listOf("x" to 1) to 1_000_000_000_000, listOf("y" to 1, "x" to -1_000_000_000_000) to 0
        )!!.getValue("y").toString())
        assertEquals("{x=-2*y + 1/3*z, y=1*y, z=1*z}", texts(solve(listOf("x" to 3, "y" to 6, "z" to -1) to 0)))
    }

    @Test
    fun `toString shows an unknown that is a number in brackets`() {
        val equation = listOf("3" to 1, 3 to 2, -4L to -5) to 7

        assertEquals("{3=7 - 2*[3] + 5*[-4], 3=1*[3], -4=1*[-4]}", texts(solveLinearSystem(listOf(equation))))
        assertEquals("{3=7 - 1*4, 4=1*4}", texts(solve(listOf("3" to 1, "4" to 1) to 7)))
    }

    @Test
    fun `solveLinearSystem finds points that are given through each other`() {
        val points = solve(
            listOf("m" to 2, "p" to -1, "q" to -1) to 0,
            listOf("p" to 1, "m" to -1) to 4,
            listOf("q" to 1, "b" to -1) to 3,
            listOf("n" to 2, "p" to -1, "r" to -1) to 0,
            listOf("b" to 1, "a" to -1) to 7,
            listOf("a" to 1) to 10
        )!!

        assertEquals("{m=24, p=28, q=20, b=17, n=14 + 1/2*r, r=1*r, a=10}", texts(points))
    }

    @Test
    fun `solveLinearSystem finds the presses of 2 buttons for a distant prize`() {
        fun presses(x: Long, y: Long) = solve(listOf("a" to 17, "b" to 41) to x, listOf("a" to 53, "b" to 23) to y)!!

        assertEquals(
            mapOf("a" to 172_413_793_103L, "b" to 172_413_793_104L),
            presses(10_000_000_000_015, 13_103_448_275_851).mapValues { it.value.toLong() }
        )
        assertNull(presses(10_000_000_000_000, 10_000_000_000_000).getValue("a").toLongOrNull())
    }

    @Test
    fun `solveLinearSystem finds a line through 3 moving points with coordinates of 15 digits`() {
        val position = listOf(271_828_182_845_904, 314_159_265_358_979, 161_803_398_874_989)
        val velocity = listOf(53L, -117L, 208L)
        val velocities = listOf(listOf(-24L, 131L, 17L), listOf(86L, -65L, -140L), listOf(12L, 240L, -33L))
        val times = listOf(412_345_678_901, 598_765_432_109, 703_111_222_333)
        val positions = times.zip(velocities) { time, v -> List(3) { position[it] + time * (velocity[it] - v[it]) } }

        val equations = listOf(0 to 1, 0 to 2, 1 to 2).flatMap { (a, b) ->
            listOf(1, 2).map { i ->
                val (p, q) = positions[0] to positions[i]
                val (v, w) = velocities[0] to velocities[i]
                listOf("p$a" to v[b] - w[b], "p$b" to w[a] - v[a], "v$a" to q[b] - p[b], "v$b" to p[a] - q[a]) to
                    p[a] * v[b] - p[b] * v[a] - q[a] * w[b] + q[b] * w[a]
            }
        }
        val line = solveLinearSystem(equations)!!

        assertEquals(position, List(3) { line.getValue("p$it").toLong() })
        assertEquals(velocity, List(3) { line.getValue("v$it").toLong() })
    }

    @Test
    fun `solveLinearSystem leads to the fewest presses of buttons that increment counters`() {
        val buttons = listOf(setOf(0, 1), setOf(1, 2), setOf(0, 2), setOf(0, 1, 2), setOf(1))
        for (goals in listOf(listOf(6, 9, 7), listOf(3, 8, 2), listOf(7, 4, 5))) {
            val presses = solveLinearSystem(goals.mapIndexed { counter, goal ->
                buttons.indices.map { it to if (counter in buttons[it]) 1 else 0 } to goal
            })!!
            val (first, second) = presses.values.flatMap { it.unknowns }.distinct()
            val counts = (0..goals.max()).flatMap { a -> (0..goals.max()).map { b -> mapOf(first to a, second to b) } }
                .map { chosen -> presses.values.map { it.at(chosen::getValue).toLongOrNull() ?: -1 } }
            val steps = bfs(start = goals.map { 0 }) { state ->
                buttons.map { button -> state.mapIndexed { i, count -> if (i in button) count + 1 else count } }
                    .filter { next -> goals.indices.all { next[it] <= goals[it] } }
            }

            assertEquals(steps[goals]?.toLong(), counts.filter { row -> row.all { it >= 0 } }.minOfOrNull { it.sum() })
        }
    }
}
