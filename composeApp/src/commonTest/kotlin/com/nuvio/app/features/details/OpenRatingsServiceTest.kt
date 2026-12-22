package com.nuvio.app.features.details

import com.nuvio.app.features.mdblist.MdbListMetadataService
import kotlin.test.Test
import kotlin.test.assertEquals

class OpenRatingsServiceTest {
    @Test
    fun `keeps the newest percentage and the score out of a hundred`() {
        val ratings = parseCriticRatings(
            listOf(
                "Metacritic" to "8.9/10",
                "Rotten Tomatoes" to "8.2/10",
                "Rotten Tomatoes" to "91%",
                "Rotten Tomatoes" to "89%",
                "Metacritic" to "82/100",
            ),
        )
        assertEquals(
            listOf(
                MetaExternalRating(MdbListMetadataService.PROVIDER_TOMATOES, 91.0),
                MetaExternalRating(MdbListMetadataService.PROVIDER_METACRITIC, 82.0),
            ),
            ratings,
        )
    }

    @Test
    fun `ignores scores it cannot read`() {
        assertEquals(emptyList(), parseCriticRatings(listOf("Rotten Tomatoes" to "fresh", "Metacritic" to "820/100")))
    }
}
