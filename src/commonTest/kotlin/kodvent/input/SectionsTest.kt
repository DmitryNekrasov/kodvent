/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.input

import kotlin.test.Test
import kotlin.test.assertEquals

class SectionsTest {

    @Test
    fun `an empty line separates sections`() {
        assertEquals(listOf(listOf("a", "b"), listOf("c")), listOf("a", "b", "", "c").sections())
        assertEquals(listOf(listOf("a"), listOf("b"), listOf("c", "d")), listOf("a", "", "b", "", "c", "d").sections())
    }

    @Test
    fun `lines without an empty one are one section`() {
        assertEquals(listOf(listOf("a", "b", "c")), listOf("a", "b", "c").sections())
    }

    @Test
    fun `empty lines in a row and at the edges give no empty section`() {
        assertEquals(listOf(listOf("a"), listOf("b")), listOf("a", "", "", "", "b").sections())
        assertEquals(listOf(listOf("a"), listOf("b")), listOf("", "a", "", "b", "").sections())
        assertEquals(emptyList(), listOf("", "").sections())
        assertEquals(emptyList(), emptyList<String>().sections())
    }

    @Test
    fun `a line of spaces or tabs is not empty`() {
        assertEquals(listOf(listOf("a", " ", "b")), listOf("a", " ", "b").sections())
        assertEquals(listOf(listOf("a", "\t"), listOf("  ")), listOf("a", "\t", "", "  ").sections())
    }

    @Test
    fun `sections do not change when the lines change afterwards`() {
        val lines = mutableListOf("a", "b", "", "c")
        val sections = lines.sections()

        lines[0] = "x"
        lines.removeAt(lines.lastIndex)

        assertEquals(listOf(listOf("a", "b"), listOf("c")), sections)
    }
}
