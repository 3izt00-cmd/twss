package com.nuvio.app.core.time

import kotlin.test.Test
import kotlin.test.assertEquals

class DateDigitsTest {
    @Test
    fun aDateInArabicDigitsIsReadAsAnyOther() {
        assertEquals("2026-12-24", parseEpisodeReleaseLocalDate("٢٠٢٦-١٢-٢٤"))
        assertEquals("2026-12-24", parseEpisodeReleaseLocalDate("2026-12-24"))
        assertEquals("2026-12-24", parseEpisodeReleaseLocalDate("۲۰۲۶-۱۲-۲۴"))
        assertEquals(null, parseEpisodeReleaseLocalDate("٢٠٢٦-١٣-٢٤"))
    }
}
