/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.math

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BigIntTest {

    private val modulo = 998_244_353L

    private fun big(text: String): BigInt {
        val magnitude = text.removePrefix("-").chunked(9).fold(BigInt.ZERO) { high, digits ->
            high * BigInt.of(10L pow digits.length.toLong()) + BigInt.of(digits.toLong())
        }
        return if (text.startsWith('-')) BigInt.ZERO - magnitude else magnitude
    }

    private fun BigInt.residue(): Long {
        val residue = toString().removePrefix("-").fold(0L) { high, digit -> (high * 10 + digit.digitToInt()) % modulo }
        return if (sign < 0) -residue else residue
    }

    private fun assertDivides(dividend: BigInt, divisor: BigInt) {
        val (quotient, remainder) = dividend.divideAndRemainder(divisor)
        val difference = quotient.residue() * divisor.residue() + remainder.residue() - dividend.residue()

        assertEquals(0, difference % modulo)
        assertTrue(remainder.compareMagnitudeTo(divisor) < 0)
        assertTrue(remainder.sign == 0 || remainder.sign == dividend.sign)
        assertEquals(quotient, dividend / divisor)
    }

    private val edges: List<BigInt> = listOf(1, 15, 16, 30, 45, 52, 53, 54, 60, 62, 63, 75, 120).flatMap { exponent ->
        val power = BigInt.powerOfTwo(exponent)
        listOf(power, power - BigInt.of(1), power + BigInt.of(1), BigInt.ZERO - power)
    }

    private fun randomNumber(random: Random): BigInt {
        val digits = List(random.nextInt(1, 46)) { random.nextInt(10) }.joinToString("")
        return big(if (random.nextBoolean()) "-$digits" else digits)
    }

    @Test
    fun `BigInt gives known results`() {
        val a = big("123456789012345678901234567890")
        val b = big("-987654321098765432109")

        assertEquals("123456789012345678901234567890", a.toString())
        assertEquals("-121932631137021795226076817523485749121223746380010", (a * b).toString())
        assertEquals("123456789999999999999999999999", (a - b).toString())
        assertEquals("-124999998", (a / b).toString())
        assertEquals("850308642085140432108", a.divideAndRemainder(b).second.toString())
        assertEquals("9007199254740993", (BigInt.of(3) * BigInt.of(3_002_399_751_580_331)).toString())
        assertEquals("1237940039285380274899124224", BigInt.powerOfTwo(90).toString())
        assertEquals("-1000000000000000000000000000001", big("-1000000000000000000000000000001").toString())
    }

    @Test
    fun `BigInt subtracts multiplies and divides numbers of every size`() {
        val random = Random(78)
        val numbers = edges + List(30) { randomNumber(random) }
        for (a in numbers) {
            for (b in numbers) {
                val product = a * b

                assertEquals(0, (a.residue() * b.residue() - product.residue()) % modulo)
                assertEquals(0, (a.residue() - b.residue() - (a - b).residue()) % modulo)
                if (b.sign == 0) continue
                assertDivides(a, b)
                for (offset in -1..1) assertDivides(product - BigInt.of(offset), b)
            }
        }
    }

    @Test
    fun `BigInt is the same number whichever way it was computed`() {
        for (number in edges) {
            val other = big("1000000000000000000000")
            for (same in listOf(number - other + other, number * other / other)) {
                assertEquals(number, same)
                assertEquals(number.hashCode(), same.hashCode())
            }
            assertNotEquals(number, number - BigInt.of(1))
            assertNotEquals(number, BigInt.ZERO - number)
        }
        val zero = BigInt.ZERO / BigInt.of(-3)
        assertEquals(BigInt.ZERO, zero)
        assertEquals(BigInt.ZERO.hashCode(), zero.hashCode())
    }

    @Test
    fun `BigInt toLongOrNull is null beyond the limits of Long`() {
        for (value in listOf(0, -1, 1L shl 53, (1L shl 53) + 1, Long.MAX_VALUE, Long.MIN_VALUE)) {
            assertEquals(value, BigInt.of(value).toLongOrNull())
        }
        assertNull((BigInt.of(Long.MAX_VALUE) + BigInt.of(1)).toLongOrNull())
        assertNull((BigInt.of(Long.MIN_VALUE) - BigInt.of(1)).toLongOrNull())
        assertNull(BigInt.powerOfTwo(64).toLongOrNull())
    }

    @Test
    fun `BigInt bitLength counts the bits of the magnitude`() {
        assertEquals(0, BigInt.ZERO.bitLength)
        for (exponent in 1..130) {
            assertEquals(exponent + 1, BigInt.powerOfTwo(exponent).bitLength)
            assertEquals(exponent, (BigInt.of(1) - BigInt.powerOfTwo(exponent)).bitLength)
        }
    }
}
