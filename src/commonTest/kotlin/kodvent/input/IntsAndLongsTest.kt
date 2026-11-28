/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.input

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class IntsAndLongsTest {

    private fun assertNumbers(expected: List<Int>, text: CharSequence) {
        assertEquals(expected, text.ints())
        assertEquals(expected.map(Int::toLong), text.longs())
    }

    @Test
    fun `any character that is not a digit separates numbers`() {
        assertNumbers(listOf(42), "42")
        assertNumbers(listOf(1, 22, 333), "1 22 333")
        assertNumbers(listOf(1, 22, 333), "1,22;333")
        assertNumbers(listOf(1, 22, 333), "a1b22c333d")
        assertNumbers(listOf(1, -2, 3, -4), "1\n-2\r\n3\t-4")
    }

    @Test
    fun `a text without digits has no numbers`() {
        for (text in listOf("", " ", "abc", "-", "--", "- -")) assertNumbers(emptyList(), text)
    }

    @Test
    fun `a minus right before the digits is the sign`() {
        assertNumbers(listOf(-5), "-5")
        assertNumbers(listOf(-5), " -5")
        assertNumbers(listOf(-5), "x=-5")
        assertNumbers(listOf(3, -3), "3,-3")
        assertNumbers(listOf(1, -2), "1 -2")
        assertNumbers(listOf(-3, -4), "<-3,-4>")
        assertNumbers(listOf(-10, -5), "-10..-5")
        assertNumbers(listOf(-5), "--5")
        assertNumbers(listOf(5, -3), "5--3")
        // Also when the minus is a symbol of a schematic: no neighbor tells it from the second one of "-10..-5"
        assertNumbers(listOf(467, -733), "467..-733..")
    }

    @Test
    fun `a minus after a digit or an ASCII letter separates numbers`() {
        assertNumbers(listOf(3, 5), "3-5")
        assertNumbers(listOf(1, 2, 3), "1-2-3")
        assertNumbers(listOf(-1, 5), "-1-5")
        assertNumbers(listOf(2026, 12, 1), "2026-12-01")
        assertNumbers(listOf(5), "a-5")
        assertNumbers(listOf(123), "abc-def-123")
    }

    @Test
    fun `only ASCII letters and digits before a minus cancel the sign`() {
        for (letter in "azAZ") assertNumbers(listOf(5), "$letter-5")
        for (digit in "09") assertNumbers(listOf(digit.digitToInt(), 5), "$digit-5")
        // The neighbors of the 3 ranges in ASCII, and the underscore
        for (other in "`{@[/:_") assertNumbers(listOf(-5), "$other-5")
    }

    @Test
    fun `characters outside ASCII are not digits and not signs and not letters`() {
        assertNumbers(emptyList(), "٣٤") // Arabic-Indic digits
        assertNumbers(listOf(5), "−5") // the minus sign of Unicode
        assertNumbers(listOf(5), "–5") // an en dash
        assertNumbers(listOf(-5), "é-5") // a letter
        assertNumbers(listOf(-5), "٣-5") // an Arabic-Indic digit
    }

    @Test
    fun `a minus that does not touch the digits is not a sign`() {
        assertNumbers(listOf(5), "- 5")
        assertNumbers(listOf(5, 3), "5 - 3")
        assertNumbers(listOf(5), "5-")
        assertNumbers(listOf(5), "-x5")
    }

    @Test
    fun `leading zeros do not change the value`() {
        assertNumbers(listOf(7), "007")
        assertNumbers(listOf(-7), "-007")
        assertNumbers(listOf(0, 0, 0), "0 00 -0")
        assertNumbers(listOf(7), "0".repeat(25) + "7")
    }

    @Test
    fun `ints reads the smallest and the largest Int`() {
        assertEquals(listOf(Int.MAX_VALUE, Int.MIN_VALUE), "2147483647 -2147483648".ints())
    }

    @Test
    fun `ints throws when a number does not fit in an Int`() {
        val texts = listOf("2147483648", "-2147483649", "1 99999999999 2", "a-2147483648", "9".repeat(30))
        for (text in texts) assertFailsWith<NumberFormatException> { text.ints() }
    }

    @Test
    fun `longs reads the numbers beyond Int and the smallest and the largest Long`() {
        assertEquals(listOf(2147483648L, -2147483649L), "2147483648 -2147483649".longs())
        assertEquals(listOf(Long.MAX_VALUE, Long.MIN_VALUE), "9223372036854775807 -9223372036854775808".longs())
    }

    @Test
    fun `longs throws when a number does not fit in a Long`() {
        val texts = listOf("9223372036854775808", "-9223372036854775809", "1 99999999999999999999 2", "9".repeat(30))
        for (text in texts) assertFailsWith<NumberFormatException> { text.longs() }
    }

    @Test
    fun `the exception names the number or the length of a long run of digits`() {
        val short = assertFailsWith<NumberFormatException> { "x=-99999999999".ints() }
        assertEquals("-99999999999 does not fit in an Int", short.message)

        val longest = assertFailsWith<NumberFormatException> { "-9223372036854775809".longs() }
        assertEquals("-9223372036854775809 does not fit in a Long", longest.message)

        val long = assertFailsWith<NumberFormatException> { ("-" + "7".repeat(20_000)).longs() }
        assertEquals("A number of 20000 digits does not fit in a Long", long.message)
    }

    private class View(private val text: String, private val from: Int, private val to: Int) : CharSequence {
        override val length: Int get() = to - from

        override fun get(index: Int): Char = text[from + index]

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            View(text, from + startIndex, from + endIndex)

        override fun toString(): String = "View"
    }

    @Test
    fun `the characters are read through get and not through subSequence or toString`() {
        assertNumbers(listOf(12, -3), View("99a12,-3z", 2, 8))
        assertNumbers(listOf(12, -3), StringBuilder("a12,-3"))
    }
}
