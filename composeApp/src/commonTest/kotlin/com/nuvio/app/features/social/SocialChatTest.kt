package com.nuvio.app.features.social

import kotlin.test.Test
import kotlin.test.assertEquals

class SocialChatTest {
    private fun line(friend: String, by: String, at: Long, unread: Int) = ChatLine(friend, ChatNote("$friend$at", by, "x", at), unread)

    @Test
    fun tellsOnceAboutWhatCameIn() {
        val lines = listOf(line("sara", "sara", 20, 1), line("ali", "me", 30, 0), line("omar", "omar", 10, 2))
        assertEquals(listOf("sara", "omar"), lines.toTell(emptyMap(), open = null).map { it.friend })
        assertEquals(listOf("omar"), lines.toTell(mapOf("sara" to 20L), open = null).map { it.friend })
        assertEquals(listOf("omar"), lines.toTell(emptyMap(), open = "sara").map { it.friend })
    }

    @Test
    fun countsWhatWaits() {
        val state = ChatState(lines = listOf(line("sara", "sara", 20, 1), line("omar", "omar", 10, 2)))
        assertEquals(3, state.unread)
        assertEquals(2, state.unreadFrom("omar"))
        assertEquals(0, state.unreadFrom("ali"))
    }
}
