/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

@file:Suppress("RedundantVisibilityModifier")

package kodvent.input

/**
 * Returns every integer written in this character sequence, in the order they appear. A number is a run of
 * the digits `0`-`9`, and any other character separates numbers. A `-` right before the digits is the sign,
 * unless an ASCII letter or a digit stands before the `-`, as in `3-5`. O(n).
 *
 * @throws NumberFormatException if a number does not fit in an [Int]
 *
 * @sample samples.IntsAndLongsSamples.intsBasicUsage
 *
 * @see longs
 */
public fun CharSequence.ints(): List<Int> = numbers("an Int", String::toIntOrNull)

/**
 * Returns every integer written in this character sequence as a [Long], by the rules of [ints]. O(n).
 *
 * @throws NumberFormatException if a number does not fit in a [Long]
 *
 * @sample samples.IntsAndLongsSamples.longsBasicUsage
 */
public fun CharSequence.longs(): List<Long> = numbers("a Long", String::toLongOrNull)

private inline fun <T : Any> CharSequence.numbers(type: String, parse: (String) -> T?): List<T> {
    val result = mutableListOf<T>()
    var index = 0
    while (index < length) {
        if (!this[index].isAsciiDigit()) {
            index++
            continue
        }
        val digits = index
        while (index < length && this[index].isAsciiDigit()) index++
        val start = if (hasSignBefore(digits)) digits - 1 else digits
        // Not substring: a CharSequence may return a subSequence whose toString is not its characters
        val number = CharArray(index - start) { this[start + it] }.concatToString()
        result += parse(number) ?: throw NumberFormatException("${number.shortened()} does not fit in $type")
    }
    return result
}

private fun CharSequence.hasSignBefore(digits: Int): Boolean {
    if (getOrNull(digits - 1) != '-') return false
    val beforeMinus = getOrNull(digits - 2) ?: return true
    return !beforeMinus.isAsciiDigit() && !beforeMinus.isAsciiLetter()
}

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

// Not Char.isLetter: it follows the Unicode tables of the platform, and on the JVM those of the running JDK
private fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

private const val LONGEST_LONG = 20 // the length of "-9223372036854775808"

private fun String.shortened(): String =
    if (length <= LONGEST_LONG) this else "A number of ${count { it.isAsciiDigit() }} digits"
