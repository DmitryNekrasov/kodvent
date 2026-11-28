/*
 * Copyright 2025-2026 Dmitry Nekrasov and kodvent library contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
 */

@file:Suppress("RedundantVisibilityModifier")

package kodvent.input

/**
 * Splits these lines into sections at the empty lines. A section is a run of lines that are not empty, so
 * several empty lines in a row, or empty lines at the start or at the end, give no empty section. A line of
 * spaces is not empty. O(n).
 *
 * @sample samples.SectionsSamples.sectionsBasicUsage
 * @sample samples.SectionsSamples.numbersOfEverySection
 */
public fun List<String>.sections(): List<List<String>> {
    val result = mutableListOf<List<String>>()
    var section = mutableListOf<String>()
    for (line in this) {
        if (line.isNotEmpty()) {
            section += line
        } else if (section.isNotEmpty()) {
            result += section
            section = mutableListOf()
        }
    }
    if (section.isNotEmpty()) result += section
    return result
}
