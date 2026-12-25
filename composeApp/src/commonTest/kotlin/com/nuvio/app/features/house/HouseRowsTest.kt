package com.nuvio.app.features.house

import com.nuvio.app.features.collection.Collection
import com.nuvio.app.features.collection.CollectionFolder
import com.nuvio.app.features.home.components.waitBeforeTry
import com.nuvio.app.features.settings.AppLanguage
import kotlin.test.Test
import kotlin.test.assertEquals

class HouseRowsTest {
    private val ready = mapOf("twss-platforms" to "p2", "twss-tops" to "t", "twss-sagas" to "s")

    @Test
    fun theNestedRowGivesWayToRowsOfTheirOwn() {
        val given = mapOf("twss-platforms" to "p", "twss-shelves" to "x")
        assertEquals(mapOf("twss-platforms" to "p"), rowsAfterNested(given, isNestedHere = true, ready = ready))
    }

    @Test
    fun whoeverRemovedTheCollectionsDoesNotGetThemBack() {
        val given = mapOf("twss-platforms" to "p", "twss-shelves" to "x")
        assertEquals(
            mapOf("twss-platforms" to "p", "twss-tops" to "t", "twss-sagas" to "s"),
            rowsAfterNested(given, isNestedHere = false, ready = ready),
        )
        assertEquals(emptyMap(), rowsAfterNested(emptyMap(), isNestedHere = false, ready = ready))
    }

    @Test
    fun onlyTheReadyNamesFollowTheLanguage() {
        fun row(title: String, vararg names: String) =
            Collection(id = "r", title = title, folders = names.mapIndexed { at, name -> CollectionFolder(id = "$at", title = name) })
        val renamed = row("Directors", "Nolan", "Mine").renamed(row("Directors", "Nolan", "Scorsese"), row("المخرجين", "نولان", "سكورسيزي"))
        assertEquals(row("المخرجين", "نولان", "Mine"), renamed)
    }

    @Test
    fun theStoryFollowsTheAppUntilSomeoneChooses() {
        assertEquals(AppLanguage.ARABIC, storyLanguage(null, AppLanguage.ARABIC))
        assertEquals(AppLanguage.ENGLISH, storyLanguage(null, AppLanguage.ENGLISH))
        assertEquals(AppLanguage.ENGLISH, storyLanguage(AppLanguage.ENGLISH, AppLanguage.ARABIC))
        assertEquals(AppLanguage.ARABIC, storyLanguage(AppLanguage.ARABIC, AppLanguage.ENGLISH))
    }

    @Test
    fun aTileKnowsWhereItsPicturesAre() {
        val base = "https://s.example/addon"
        assertEquals("$base/en/pictures/tops/imdb-series.json", HouseAddon.picturesAddress("twss-tops-imdb-series", base))
        assertEquals("$base/en/pictures/sagas/Star%20Wars.json", HouseAddon.picturesAddress("twss-sagas-Star Wars", base))
        assertEquals(null, HouseAddon.picturesAddress("my own folder", base))
    }

    @Test
    fun theOwnPictureStandsFirstAndOnlyOnce() {
        val own = "https://s.example/addon/ar/cover/wide/0.svg"
        val ready = listOf("https://s.example/addon/en/cover/wide/0.svg", "https://s.example/addon/en/cover/wall/0.svg")
        assertEquals(listOf(own, ready[1]), tilePictures(own, null, ready))
        assertEquals(listOf(own, "https://a.example/mine.png", ready[1]), tilePictures(own, "https://a.example/mine.png", ready))
    }

    @Test
    fun plainNamesOnAColourAreGone() {
        fun row(look: String) = Collection(
            id = HouseAddon.PLATFORMS_ROW, title = "", folders = listOf(CollectionFolder(id = "0", title = "Netflix", coverImageUrl = "https://s.example/addon/ar/cover/$look/0.svg")),
        )
        assertEquals(listOf(true, true, false, false), listOf("colour", "line", "wide", "wall").map { HouseAddon.hasOldLook(row(it)) })
    }

    @Test
    fun aPictureIsAskedForLessAndLessOften() {
        assertEquals(listOf(1_500L, 3_000L, 6_000L, 12_000L, 24_000L, 30_000L), (0..5).map(::waitBeforeTry))
    }
}
