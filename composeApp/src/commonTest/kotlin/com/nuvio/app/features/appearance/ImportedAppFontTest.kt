package com.nuvio.app.features.appearance

import kotlin.test.Test
import kotlin.test.assertEquals

class ImportedAppFontTest {
    @Test
    fun weightsOfOneFamilyAreOneFont() {
        for ((file, weight) in listOf("Thing Sans-Regular" to 400, "Thing Sans-Bold" to 700, "Thing Sans Semi Bold" to 600, "Thing Sans_Light" to 300)) {
            assertEquals("Thing Sans", fontFamilyName(file))
            assertEquals(weight, fontWeightOf(file))
        }
    }

    @Test
    fun aNameThatOnlyLooksLikeAWeightStays() {
        assertEquals("Moonlight", fontFamilyName("Moonlight"))
        assertEquals(400, fontWeightOf("Moonlight"))
    }
}
