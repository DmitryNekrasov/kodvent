/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package samples

import kodvent.input.ints
import kodvent.input.sections
import kotlin.test.Test
import kotlin.test.assertEquals

class SectionsSamples {

    @Test
    fun sectionsBasicUsage() {
        val input = listOf("3-5", "10-14", "", "1", "5", "8")

        val (ranges, ids) = input.sections()
        assertEquals(listOf("3-5", "10-14"), ranges)
        assertEquals(listOf("1", "5", "8"), ids)

        // Empty lines in a row, at the start or at the end give no empty section
        assertEquals(listOf(listOf("a"), listOf("b")), listOf("", "a", "", "", "b", "").sections())
    }

    @Test
    fun numbersOfEverySection() {
        val input = listOf("size 4x7", "at 12,-3", "", "size 2x9", "at -8,0")

        val boxes = input.sections().map { lines -> lines.flatMap { it.ints() } }

        assertEquals(listOf(listOf(4, 7, 12, -3), listOf(2, 9, -8, 0)), boxes)
    }
}
