/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

@file:Suppress("RedundantVisibilityModifier")

package kodvent.math

/**
 * [Gaussian elimination](https://en.wikipedia.org/wiki/Gaussian_elimination): returns the value of every unknown of
 * [equations] as a [LinearExpression], in the order of their first occurrence, or `null` if the equations have no
 * solution.
 *
 * An equation `terms to constant` says that the sum of its terms `unknown to coefficient` equals the constant:
 * `listOf("x" to 3, "y" to 2) to 7` is 3x + 2y = 7. An unknown on the right side moves to the left with the opposite
 * sign, so x = y + 2 is `listOf("x" to 1, "y" to -1) to 2`. The coefficients of an unknown that occurs several times
 * add up, and a map from unknowns to coefficients becomes a list of terms with `toList()`.
 *
 * An unknown is any value with stable `equals` and `hashCode`, such as a name, a `Position` or a list, but not an
 * array, which compares by identity. Unknowns can have several types, so `"x"` and `'x'` are 2 unknowns.
 *
 * If there are several solutions, some unknowns are free, as late in the result as possible, and the others are
 * numbers or expressions in them. To make y free in equations with x, y and z, mention x and z before it: begin with
 * the equation `listOf("x" to 0, "z" to 0) to 0`.
 *
 * A coefficient or a constant is an [Int], a [Long] or another basic number, with a whole value that fits in a
 * [Long]. Multiply an equation with fractions by their common denominator.
 *
 * The elimination is exact and cannot overflow. O(n m r) for n equations with m unknowns and rank r, on numbers that
 * can grow with r. Equations with few unknowns each take far less, unless they form many cycles: a grid of 30 x 30
 * cells that depend on their neighbors can take from a second to half a minute, depending on the coefficients.
 *
 * @throws IllegalArgumentException if a coefficient or a constant is not whole, does not fit in a [Long] or is not of
 * a basic number type
 *
 * @sample samples.LinearSystemSamples.basicUsage
 * @sample samples.LinearSystemSamples.wholeSolution
 * @sample samples.LinearSystemSamples.freeUnknowns
 * @sample samples.LinearSystemSamples.smallestSolution
 */
public fun <K> solveLinearSystem(equations: Iterable<LinearEquation<K>>): Map<K, LinearExpression<K>>? {
    val columns = LinkedHashMap<K, Int>()
    val rows = equations.map { (terms, constant) ->
        val coefficients = mutableMapOf<Int, BigInt>()
        for ((unknown, coefficient) in terms) {
            val column = columns.getOrPut(unknown) { columns.size }
            coefficients[column] = (coefficients[column] ?: BigInt.ZERO) + BigInt.of(coefficient)
        }
        val row = coefficients.map { (column, value) -> Term(column, value) }.filter { it.value.sign != 0 }
        row.sortedBy { it.column } + Term(CONSTANT, BigInt.of(constant))
    }
    val reduced = reduce(rows, columns.size) ?: return null
    val unknowns = columns.keys.toList()
    return columns.mapValues { (unknown, column) ->
        val row = reduced[column]
        if (row == null) {
            LinearExpression(BigInt.ZERO, mapOf(unknown to BigInt.of(-1)), BigInt.of(1))
        } else {
            val coefficients = row.subList(1, row.lastIndex).associate { unknowns[it.column] to it.value }
            LinearExpression(row.last().value, coefficients, row.first().value)
        }
    }
}

/**
 * [Gaussian elimination](https://en.wikipedia.org/wiki/Gaussian_elimination) of a [matrix]: like [solveLinearSystem]
 * for equations with terms, but every inner list has the coefficients of one equation. The matrix
 * `listOf(listOf(2, 3), listOf(1, -1))` with the [constants] `listOf(12, 1)` is 2x + 3y = 12 and x - y = 1. For
 * several columns of constants, call the function once for each of them.
 *
 * An unknown is a column. If the input lists the numbers of one unknown together, such as the moves of one button
 * in x and y, these lists are the columns, and the matrix has to be transposed.
 *
 * The result is a list with the expression of every column at its index, or `null` if the equations have no
 * solution. There is exactly one solution if `solution.all { it.unknowns.isEmpty() }`. The
 * [unknowns][LinearExpression.unknowns] of an expression are column indices: `5 - 2*[1]` is 5 minus 2 times the
 * unknown of the column 1. O(n m r) for n rows, m columns and rank r, on numbers that can grow with r.
 *
 * @throws IllegalArgumentException if the inner lists have different sizes, if the number of [constants] is not the
 * number of inner lists, or if a coefficient or a constant is not whole, does not fit in a [Long] or is not of a basic
 * number type
 *
 * @sample samples.LinearSystemSamples.matrixOfCoefficients
 */
public fun solveLinearSystem(matrix: List<List<Number>>, constants: List<Number>): List<LinearExpression<Int>>? {
    require(matrix.size == constants.size) { "${matrix.size} rows need as many constants, but got ${constants.size}" }
    require(matrix.all { it.size == matrix[0].size }) { "The rows have different sizes: ${matrix.map { it.size }}" }
    val equations = matrix.zip(constants) { row, constant -> row.mapIndexed { j, value -> j to value } to constant }
    return solveLinearSystem(equations)?.values?.toList()
}

/**
 * A linear equation for [solveLinearSystem]: a list of terms `unknown to coefficient`, paired with the constant that
 * their sum is equal to.
 */
public typealias LinearEquation<K> = Pair<List<Pair<K, Number>>, Number>

/**
 * The value of an unknown in the solutions of a system of linear equations, as [solveLinearSystem] returns it: an
 * exact number, or an exact number plus multiples of free unknowns.
 *
 * [toInt], [toLong], [toLongOrNull] and [toDouble] read the number. They throw [NoSuchElementException] if the
 * expression has [unknowns], and [at] puts numbers in place of them. The system has exactly one solution if
 * `solution.values.all { it.unknowns.isEmpty() }`.
 *
 * Two expressions are equal if they have the same number and the same multiples of the same unknowns. The text is
 * `3` or `-7/3` for a number, `1*z` for a free unknown `z`, and `5 - 2*z + 1/2*w` for an expression with 2 free
 * unknowns. An unknown that is a [Number] is in brackets, as in `5 - 2*[1]`. Only the text shows every fraction
 * exactly.
 *
 * @sample samples.LinearSystemSamples.basicUsage
 * @sample samples.LinearSystemSamples.freeUnknowns
 */
public class LinearExpression<K> internal constructor(
    // The value is (constant - the sum of coefficient * unknown) / denominator.
    private val constant: BigInt,
    private val coefficients: Map<K, BigInt>,
    private val denominator: BigInt
) {
    /**
     * The free unknowns that the value depends on, in the order of their first occurrence in the equations. The set
     * is empty for a number. A free unknown depends on itself, so `solution.values.flatMap { it.unknowns }.distinct()`
     * are all free unknowns of a system. The rank of the system is the number of all unknowns minus the number of
     * free ones.
     *
     * @sample samples.LinearSystemSamples.freeUnknowns
     */
    public val unknowns: Set<K>
        get() = coefficients.keys

    /**
     * Returns the number that the expression is for chosen values of its [unknowns]. [values] is called once for
     * each of them and returns a number of the kind that [solveLinearSystem] takes. The result is exact, and it can
     * be a fraction. An expression without unknowns stays as it is. O(u) for u unknowns.
     *
     * @throws IllegalArgumentException if [values] returns a number that is not whole, does not fit in a [Long] or
     * is not of a basic number type
     *
     * @sample samples.LinearSystemSamples.freeUnknowns
     * @sample samples.LinearSystemSamples.smallestSolution
     */
    public fun at(values: (unknown: K) -> Number): LinearExpression<K> {
        var sum = constant
        for ((unknown, coefficient) in coefficients) sum -= coefficient * BigInt.of(values(unknown))
        return LinearExpression(sum, emptyMap(), denominator)
    }

    /**
     * Returns the value as an [Int].
     *
     * @throws NoSuchElementException if the value depends on free unknowns
     * @throws ArithmeticException if the value is not a whole number or does not fit in an [Int]
     *
     * @sample samples.LinearSystemSamples.basicUsage
     */
    public fun toInt(): Int {
        val value = toLongOrNull()?.takeIf { it == it.toInt().toLong() }
        return value?.toInt() ?: throw ArithmeticException("$this is not a whole number that fits in an Int")
    }

    /**
     * Returns the value as a [Long].
     *
     * @throws NoSuchElementException if the value depends on free unknowns
     * @throws ArithmeticException if the value is not a whole number or does not fit in a [Long]
     *
     * @sample samples.LinearSystemSamples.wholeSolution
     */
    public fun toLong(): Long =
        toLongOrNull() ?: throw ArithmeticException("$this is not a whole number that fits in a Long")

    /**
     * Returns the value as a [Long], or `null` if it is not a whole number or does not fit in a [Long]. It
     * throws for a value that depends on free unknowns, because such a value can still be whole.
     *
     * @throws NoSuchElementException if the value depends on free unknowns
     *
     * @sample samples.LinearSystemSamples.wholeSolution
     */
    public fun toLongOrNull(): Long? {
        requireNumber()
        val (quotient, remainder) = constant.divideAndRemainder(denominator)
        return if (remainder.sign == 0) quotient.toLongOrNull() else null
    }

    /**
     * Returns the [Double] nearest to the value, which is infinite if the value is too large for a [Double]. A
     * fraction can round to a whole [Double], but [toLongOrNull] returns `null` for it.
     *
     * @throws NoSuchElementException if the value depends on free unknowns
     *
     * @sample samples.LinearSystemSamples.basicUsage
     */
    public fun toDouble(): Double {
        requireNumber()
        return nearestDouble(constant, denominator)
    }

    private fun requireNumber() {
        if (unknowns.isNotEmpty()) throw NoSuchElementException("The value is $this, which depends on $unknowns")
    }

    override fun equals(other: Any?): Boolean = other is LinearExpression<*> && content() == other.content()

    override fun hashCode(): Int = content().hashCode()

    override fun toString(): String {
        if (unknowns.isEmpty()) {
            return with(lowestTerms()) { if (denominator.isUnit) "$constant" else "$constant/$denominator" }
        }
        fun fraction(numerator: BigInt) = LinearExpression<K>(numerator, emptyMap(), denominator).toString()
        fun name(unknown: K) = if (unknown is Number) "[$unknown]" else "$unknown"
        val terms = coefficients.map { (unknown, value) -> "${fraction(BigInt.ZERO - value)}*${name(unknown)}" }
        return (if (constant.sign == 0) terms else listOf(fraction(constant)) + terms)
            .reduce { text, term -> if (term.startsWith('-')) "$text - ${term.drop(1)}" else "$text + $term" }
    }

    private fun content(): List<Any> = with(lowestTerms()) { listOf(constant, coefficients, denominator) }

    private fun lowestTerms(): LinearExpression<K> {
        val gcd = coefficients.values.fold(gcd(constant, denominator), ::gcd)
        val divisor = if (gcd.sign == denominator.sign) gcd else BigInt.ZERO - gcd
        val reduced = coefficients.mapValues { it.value / divisor }
        return LinearExpression(constant / divisor, reduced, denominator / divisor)
    }
}

private class Term(val column: Int, val value: BigInt)

/** Sorted by column. The constant is always the last term, even if it is 0. */
private typealias Row = List<Term>

private const val CONSTANT = Int.MAX_VALUE

private fun reduce(rows: List<Row>, columns: Int): Map<Int, Row>? {
    val open = rows.groupByTo(mutableMapOf()) { it.first().column }
    val echelon = mutableListOf<Row>()
    for (column in 0..<columns) {
        val candidates = open.remove(column) ?: continue
        // A long row fills up the others: with the first row, a system of 803 equations took about 800 times longer.
        val row = candidates.minBy { it.size }
        for (other in candidates) {
            if (other === row) continue
            val rest = other.eliminate(row)
            open.getOrPut(rest.first().column) { mutableListOf() } += rest
        }
        echelon += row
    }
    if (open[CONSTANT].orEmpty().any { it.last().value.sign != 0 }) return null
    val reduced = mutableMapOf<Int, Row>()
    for (row in echelon.asReversed()) {
        // The rows in reduced hold only free unknowns besides their pivot, so none brings back the pivot of another.
        reduced[row.first().column] = row.mapNotNull { reduced[it.column] }.fold(row, Row::eliminate)
    }
    return reduced
}

private fun Row.eliminate(pivotRow: Row): Row {
    val pivot = pivotRow.first()
    val factor = first { it.column == pivot.column }.value
    val result = mutableListOf<Term>()
    var i = 0
    for (term in pivotRow) {
        while (this[i].column < term.column) result += this[i++].let { Term(it.column, it.value * pivot.value) }
        val own = if (this[i].column == term.column) this[i++].value else BigInt.ZERO
        val value = own * pivot.value - term.value * factor
        if (value.sign != 0 || term.column == CONSTANT) result += Term(term.column, value)
    }
    // Otherwise the numbers grow with every step: a grid of 14 x 14 cells did not finish in 20 s.
    return result.dividedByGcd()
}

private fun Row.dividedByGcd(): Row {
    var divisor = BigInt.ZERO
    for (term in this) {
        divisor = gcd(term.value, divisor)
        if (divisor.isUnit) return this
    }
    return if (divisor.sign == 0) this else map { Term(it.column, it.value / divisor) }
}

private tailrec fun gcd(a: BigInt, b: BigInt): BigInt = if (b.sign == 0) a else gcd(b, a.divideAndRemainder(b).second)

private fun nearestDouble(p: BigInt, q: BigInt): Double {
    if (p.sign == 0) return 0.0
    // In units of 2^exponent the quotient has 53 or 54 bits, or fewer at -1074. Double.MIN_VALUE is 2^-1074.
    val magnitude = nearestMagnitude(p, q, maxOf(p.bitLength - q.bitLength - 53, -1074))
    return if (p.sign == q.sign) magnitude else 0.0 - magnitude
}

private fun nearestMagnitude(p: BigInt, q: BigInt, exponent: Int): Double {
    val dividend = p * BigInt.powerOfTwo(maxOf(-exponent, 0))
    val divisor = q * BigInt.powerOfTwo(maxOf(exponent, 0))
    val (quotient, remainder) = dividend.divideAndRemainder(divisor)
    if (quotient.bitLength > 53) return nearestMagnitude(p, q, exponent + 1)
    // Double.MAX_VALUE is 2^53 - 1 in units of 2^971.
    if (exponent > 971) return Double.POSITIVE_INFINITY
    val mantissa = quotient.magnitudeToLong()
    val comparedToHalf = (remainder * BigInt.of(2)).compareMagnitudeTo(divisor)
    val rounded = if (comparedToHalf > 0 || comparedToHalf == 0 && mantissa % 2 == 1L) mantissa + 1 else mantissa
    // The leading bit of a 53-bit mantissa adds 1 to the exponent field, and a subnormal number has no such bit.
    return Double.fromBits(((exponent + 1074L) shl 52) + rounded)
}
