package com.nuvio.app.features.pick

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TasteTest {
    @Test
    fun `the first kinds of a title count more`() {
        val counted = countTastes(listOf(listOf(Taste.Drama, Taste.Crime), listOf(Taste.Drama), listOf(Taste.Comedy, Taste.Drama)))
        assertEquals(mapOf(Taste.Drama to 8, Taste.Crime to 2, Taste.Comedy to 3), counted)
    }

    @Test
    fun `what is watched more comes up more`() {
        val weights = linkedMapOf(Taste.Drama to 3, Taste.Horror to 1)
        assertEquals(listOf(Taste.Drama, Taste.Drama, Taste.Drama, Taste.Horror, Taste.Drama), (0..4).map { drawTaste(weights, it) })
        assertNull(drawTaste(emptyMap(), 5))
    }

    @Test
    fun `names of films and series lead to the same kinds`() {
        assertEquals(Taste.Action, Taste.of("Action & adventure"))
        assertEquals(Taste.ScienceFiction, Taste.of("Sci-fi & fantasy"))
        assertNull(Taste.of("Music"))
    }
}
