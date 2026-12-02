/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

package kodvent.collections

import kotlin.test.Test
import kotlin.test.assertEquals

class CountsTest {

    @Test
    fun `each element maps to the number of its occurrences in the order of its first occurrence`() {
        assertEquals(listOf(3 to 3, 1 to 1, 2 to 1), listOf(3, 1, 3, 2, 3).counts().toList())
    }

    @Test
    fun `null is an element like any other`() {
        assertEquals(listOf(7 to 2, null to 2, 0 to 1), listOf(7, null, 7, 0, null).counts().toList())
    }

    @Test
    fun `a character sequence counts its characters in the order of their first occurrence`() {
        assertEquals(listOf('m' to 1, 'i' to 4, 's' to 4, 'p' to 2), "mississippi".counts().toList())
    }
}
