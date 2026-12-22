package com.ducmanh.ultra11x

import com.ducmanh.ultra11x.data.GifClockPosition
import com.ducmanh.ultra11x.data.GifScaleMode
import com.ducmanh.ultra11x.data.RearGifItem
import com.ducmanh.ultra11x.data.RearHubRepository
import com.ducmanh.ultra11x.display.GifLibraryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GifLibraryAndShuffleTest {

    private fun fakeItems(count: Int): List<RearGifItem> =
        (1..count).map { idx ->
            RearGifItem(
                id = "gif_$idx",
                name = "GIF $idx",
                filePath = "/tmp/gif_$idx.gif",
                enabled = true
            )
        }

    @Test
    fun shuffleBagCoversAllItemsBeforeRepeating() {
        val items = fakeItems(7)
        val cycleIds = mutableSetOf<String>()
        var lastId: String? = null
        val firstCycle = mutableListOf<String>()

        repeat(7) {
            val picked = RearHubRepository.selectNextGif(items, lastId, cycleIds)
            assertNotNull(picked)
            if (lastId != null) {
                assertNotEquals("Should not repeat back-to-back", lastId, picked!!.id)
            }
            firstCycle.add(picked!!.id)
            lastId = picked.id
        }

        assertEquals("All 7 GIFs should be played once in 1st cycle", 7, firstCycle.toSet().size)

        val nextCycleFirst = RearHubRepository.selectNextGif(items, lastId, cycleIds)
        assertNotNull(nextCycleFirst)
        assertNotEquals("Boundary between cycles must not repeat last GIF", lastId, nextCycleFirst!!.id)
    }

    @Test
    fun selectNextGifHandlesEmptyAndSingleItem() {
        val cycleIds = mutableSetOf<String>()
        assertNull(RearHubRepository.selectNextGif(emptyList(), null, cycleIds))

        val single = fakeItems(1)
        val first = RearHubRepository.selectNextGif(single, null, cycleIds)
        val second = RearHubRepository.selectNextGif(single, first?.id, cycleIds)
        assertEquals("gif_1", first?.id)
        assertEquals("gif_1", second?.id)
    }

    @Test
    fun parseRemoteManifestHandlesValidAndMalformedJson() {
        val validJson = """
            [
              {"id": "d1", "displayName": "Scene 1", "remoteFile": "s1.gif"},
              {"id": "", "displayName": "Invalid", "remoteFile": "bad.gif"},
              {"id": "d2", "displayName": "Scene 2", "remoteFile": "s2.gif"}
            ]
        """.trimIndent()
        val parsed = GifLibraryManager.parseRemoteManifest(validJson)
        assertNotNull(parsed)
        assertEquals(2, parsed!!.size)
        assertEquals("d1", parsed[0].id)
        assertEquals("s2.gif", parsed[1].remoteFile)

        assertNull(GifLibraryManager.parseRemoteManifest("not json"))
        assertNull(GifLibraryManager.parseRemoteManifest("[]"))
    }

    @Test
    fun enumOrdinalBoundsAreSafe() {
        assertTrue(GifScaleMode.entries.isNotEmpty())
        assertTrue(GifClockPosition.entries.isNotEmpty())
        assertEquals(GifScaleMode.CROP, GifScaleMode.entries[0])
        assertEquals(GifClockPosition.HIDDEN, GifClockPosition.entries[0])
    }
}
