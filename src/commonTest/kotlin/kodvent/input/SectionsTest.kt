/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.input

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SectionsTest {

    @Test
    fun `an empty line separates sections`() {
        assertEquals(listOf(listOf("a", "b"), listOf("c")), listOf("a", "b", "", "c").sections())
        assertEquals(listOf(listOf("a"), listOf("b"), listOf("c", "d")), listOf("a", "", "b", "", "c", "d").sections())
    }

    @Test
    fun `lines without an empty one are one section`() {
        assertEquals(listOf(listOf("a", "b", "c")), listOf("a", "b", "c").sections())
        assertEquals(listOf(listOf("a")), listOf("a").sections())
    }

    @Test
    fun `no lines and only empty lines have no sections`() {
        assertEquals(emptyList(), emptyList<String>().sections())
        assertEquals(emptyList(), listOf("").sections())
        assertEquals(emptyList(), listOf("", "", "").sections())
    }

    @Test
    fun `several empty lines in a row separate like one`() {
        assertEquals(listOf(listOf("a"), listOf("b")), listOf("a", "", "", "", "b").sections())
    }

    @Test
    fun `empty lines at the start and at the end are skipped`() {
        assertEquals(listOf(listOf("a"), listOf("b")), listOf("", "a", "", "b", "").sections())
        assertEquals(listOf(listOf("a", "b")), listOf("", "", "a", "b", "", "").sections())
    }

    @Test
    fun `a line of spaces or tabs is not empty`() {
        assertEquals(listOf(listOf("a", " ", "b")), listOf("a", " ", "b").sections())
        assertEquals(listOf(listOf("a", "\t"), listOf("  ")), listOf("a", "\t", "", "  ").sections())
    }

    @Test
    fun `the lines of a section are kept as they are`() {
        assertEquals(listOf(listOf("  a b ", "#.#"), listOf("0")), listOf("  a b ", "#.#", "", "0").sections())
    }

    @Test
    fun `sections do not change when the lines change afterwards`() {
        val lines = mutableListOf("a", "b", "", "c")
        val sections = lines.sections()

        lines[0] = "x"
        lines.removeAt(lines.lastIndex)

        assertEquals(listOf(listOf("a", "b"), listOf("c")), sections)
    }

    @Test
    fun `every way to place empty lines among 9 lines gives the runs of the other lines`() {
        val size = 9
        for (mask in 0..<(1 shl size)) {
            // A line that is not empty holds its own index
            val lines = List(size) { if (mask shr it and 1 == 1) "$it" else "" }
            val sections = lines.sections().map { section -> section.map(String::toInt) }

            assertEquals(lines.indices.filter { lines[it].isNotEmpty() }, sections.flatten())
            assertTrue(sections.all { it == (it.first()..it.last()).toList() })
            assertTrue(sections.zipWithNext().all { (previous, next) -> next.first() > previous.last() + 1 })
        }
    }
}
