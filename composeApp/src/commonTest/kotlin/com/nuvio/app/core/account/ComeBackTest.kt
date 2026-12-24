package com.nuvio.app.core.account

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ComeBackTest {
    @Test
    fun aShortAbsenceNeverOpensTheAppAgain() {
        assertFalse(opensAgainAfter(0L))
        assertFalse(opensAgainAfter(5L * 60L * 1000L))
        assertTrue(opensAgainAfter(45L * 60L * 1000L))
    }
}
