package com.nuvio.app.features.streams

import kotlin.test.Test
import kotlin.test.assertEquals

class SmartPlayTest {
    private val television = DeviceStrength(screenHeight = 2160, maxHeight = 2160)
    private val phone = DeviceStrength()
    private val all = listOf(
        source("Film 2160p HEVC WEB-DL 18 GB"),
        source("Film 1080p WEB-DL x264 4 GB"),
        source("Film 720p WEB-DL x264 1.2 GB"),
        source("Film 480p WEB-DL x264 0.6 GB"),
        source("Film 2160p AV1 WEB-DL 9 GB"),
        source("Film 1080p HDCAM 2 GB"),
    )

    private fun source(text: String) = StreamItem(name = text, url = "https://example.com/${text.hashCode()}.mkv", addonName = "Test", addonId = "test")
    private fun pick(speed: Double?, device: DeviceStrength, arrangement: StreamArrangement = StreamArrangement()) =
        smartOrder(all.shuffled(), isEpisode = false, speedMbps = speed, device = device, arrangement = arrangement).first()

    @Test
    fun aFastLineOnAStrongTelevisionGets4K() = assertEquals(all[0], pick(100.0, television))

    @Test
    fun theSameTelevisionOnASlowerLineGetsLess() {
        assertEquals(all[1], pick(15.0, television))
        assertEquals(all[2], pick(4.0, television))
        assertEquals(all[3], pick(1.2, television))
    }

    @Test
    fun nothingLightEnoughGivesTheLightest() = assertEquals(all[3], pick(0.3, television))

    @Test
    fun aDeviceWithout4KNeverStartsWithIt() = assertEquals(all[1], pick(500.0, television.copy(maxHeight = 1440)))

    @Test
    fun aPhoneAndAnUnknownLineGet1080() {
        assertEquals(all[1], pick(500.0, phone))
        assertEquals(all[1], pick(null, phone))
    }

    @Test
    fun aStrongPhoneOnAFastLineGets4KOfAFittingSize() {
        val strong = phone.copy(maxHeight = 2160)
        assertEquals(all[0], pick(100.0, strong))
        assertEquals(all[1], pick(20.0, strong))
        assertEquals(all[1], pick(null, strong))
        val light = source("Film 2160p HEVC WEB-DL 11 GB")
        val heavy = source("Film 2160p HEVC REMUX 70 GB")
        assertEquals(light, smartOrder(listOf(heavy, all[0], light, all[1]), false, 60.0, strong, StreamArrangement()).first())
        assertEquals(all[0], smartOrder(listOf(heavy, light, all[0], all[1]), false, 60.0, television, StreamArrangement()).first())
    }

    @Test
    fun whatThePersonFilteredOutComesLast() =
        assertEquals(all[2], pick(100.0, television, StreamArrangement(clarity = setOf(StreamClarity.HD))))

    @Test
    fun aWholeSeasonsSizeIsNotTakenForAnEpisode() {
        val facts = source("Show S01 1080p WEB-DL x264 40 GB").readFacts()
        assertEquals(8.0, facts.neededMbps(isEpisode = true))
    }
}
