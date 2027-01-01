/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.math

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.truncate

/**
 * Below 2^53 in magnitude the number is [small], an exact [Double]. Beyond that [small] is NaN, which fails every
 * comparison, and [large] has the base 2^15 digits, lowest first. With digits only, a search over the free unknowns
 * was 2 to 4 times slower. With a [Long] as [small] it was 1.3 times slower on Kotlin/JS, where a Long is an object,
 * and as fast on the JVM.
 */
internal class BigInt private constructor(
    private val small: Double,
    private val largeSign: Int = 0,
    private val large: IntArray? = null
) {
    val sign: Int
        get() = if (large != null) largeSign else if (small > 0) 1 else if (small < 0) -1 else 0

    private val digits: IntArray
        get() = large ?: digitsOf(small.toLong())

    val isUnit: Boolean
        get() = abs(small) == 1.0

    val bitLength: Int
        get() = digits.let { if (it.isEmpty()) 0 else it.size * BITS - it.last().countLeadingZeroBits() + 32 - BITS }

    fun compareMagnitudeTo(other: BigInt): Int {
        val a = digits
        val b = other.digits
        for (i in maxOf(a.size, b.size) - 1 downTo 0) if (a.digit(i) != b.digit(i)) return a.digit(i) - b.digit(i)
        return 0
    }

    fun magnitudeToLong(): Long = digits.foldRight(0L) { digit, high -> (high shl BITS) + digit }

    fun toLongOrNull(): Long? =
        if (large == null) small.toLong() else (sign * magnitudeToLong()).takeIf { of(it) == this }

    operator fun plus(other: BigInt): BigInt = this - (ZERO - other)

    operator fun minus(other: BigInt): BigInt {
        val difference = small - other.small
        if (abs(difference) < SMALL_LIMIT) return BigInt(difference)
        val resultSign = if (compareMagnitudeTo(other) >= 0) sign else -other.sign
        val a = digits
        val b = other.digits
        var carry = 0
        val result = IntArray(maxOf(a.size, b.size) + 1) { i ->
            carry += resultSign * (sign * a.digit(i) - other.sign * b.digit(i))
            (carry and MASK).also { carry = carry shr BITS }
        }
        return of(resultSign, result)
    }

    operator fun times(other: BigInt): BigInt {
        val product = small * other.small
        if (abs(product) < SMALL_LIMIT) return BigInt(product)
        val a = digits
        val b = other.digits
        val result = IntArray(a.size + b.size)
        for (i in a.indices) {
            var carry = 0
            for (j in b.indices) {
                carry += result[i + j] + a[i] * b[j]
                result[i + j] = carry and MASK
                carry = carry shr BITS
            }
            result[i + b.size] = carry
        }
        return of(sign * other.sign, result)
    }

    operator fun div(divisor: BigInt): BigInt = divideAndRemainder(divisor).first

    fun divideAndRemainder(divisor: BigInt): Pair<BigInt, BigInt> {
        // The quotient of 2 numbers below 2^53 never rounds up to the next whole number.
        val smallQuotient = truncate(small / divisor.small)
        if (!smallQuotient.isNaN()) return BigInt(smallQuotient) to BigInt(small - smallQuotient * divisor.small)
        val b = divisor.digits
        val rest = digits.let { it.copyOf(it.size + 1) }
        val quotient = IntArray(maxOf(rest.size - b.size, 0))
        val divisorTop = valueOf4Digits(b, b.lastIndex)

        fun subtract(shift: Int, factor: Int): Int {
            var carry = 0
            for (j in 0..b.size) {
                carry += rest[shift + j] - factor * b.digit(j)
                rest[shift + j] = carry and MASK
                carry = carry shr BITS
            }
            return carry
        }

        for (shift in quotient.indices.reversed()) {
            // The error of the estimate is below 2^-29, so with 1e-6 added it is the right digit or 1 more.
            var digit = floor(valueOf4Digits(rest, shift + b.size) * (1 shl BITS) / divisorTop + 1e-6).toInt()
            if (subtract(shift, digit) < 0) {
                digit--
                val _ = subtract(shift, -1)
            }
            quotient[shift] = digit
        }
        return of(sign * divisor.sign, quotient) to of(sign, rest)
    }

    override fun equals(other: Any?): Boolean = other is BigInt && sign == other.sign &&
        if (large == null) small == other.small else large.contentEquals(other.large)

    override fun hashCode(): Int = sign * digits.contentHashCode()

    override fun toString(): String {
        if (large == null) return small.toLong().toString()
        val (high, low) = divideAndRemainder(of(1_000_000_000_000_000))
        return "$high${low.toString().removePrefix("-").padStart(15, '0')}"
    }

    companion object {
        // A product of 2 digits plus a digit and a carry still fits in an Int.
        private const val BITS = 15
        private const val MASK = (1 shl BITS) - 1
        private const val SMALL_LIMIT = 9007199254740992.0

        val ZERO: BigInt = BigInt(0.0)

        fun of(number: Number): BigInt {
            val isValid = when (number) {
                is Long -> true
                // The Double 2^63 becomes Long.MAX_VALUE, and that converts back to 2^63.
                is Byte, is Short, is Int, is Float, is Double ->
                    number.toLong().let { it.toDouble() == number.toDouble() && it != Long.MAX_VALUE }
                else -> false
            }
            require(isValid) { "Expected a whole number of a basic type that fits in a Long, but was $number" }
            val nearest = number.toDouble()
            if (abs(nearest) < SMALL_LIMIT) return BigInt(nearest)
            return of(nearest.compareTo(0.0), digitsOf(number.toLong()))
        }

        fun powerOfTwo(exponent: Int): BigInt {
            val digits = IntArray(exponent / BITS + 1)
            digits[exponent / BITS] = 1 shl exponent % BITS
            return of(1, digits)
        }

        private fun of(sign: Int, digits: IntArray): BigInt {
            val size = digits.indexOfLast { it != 0 } + 1
            val magnitude = if (size <= 4) valueOf4Digits(digits, 3) else Double.NaN
            if (magnitude < SMALL_LIMIT) return BigInt(sign * magnitude)
            return BigInt(Double.NaN, sign, digits.copyOf(size))
        }

        private fun digitsOf(value: Long): IntArray {
            var rest = value
            val digits = IntArray(5) { abs((rest % (1 shl BITS)).toInt()).also { rest /= 1 shl BITS } }
            return digits.copyOf(digits.indexOfLast { it != 0 } + 1)
        }

        private fun IntArray.digit(index: Int): Int = if (index in indices) this[index] else 0

        private fun valueOf4Digits(digits: IntArray, highest: Int): Double {
            var result = 0.0
            for (i in highest downTo highest - 3) result = result * (1 shl BITS) + digits.digit(i)
            return result
        }
    }
}
