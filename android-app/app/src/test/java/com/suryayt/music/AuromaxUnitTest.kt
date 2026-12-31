package com.suryayt.music

import org.junit.Assert.*
import org.junit.Test

class AuromaxUnitTest {

    @Test
    fun stationsHaveAtLeast20UniqueTracksAndNoKnownBlockedIds() {
        assertEquals(5, CURATED_STATIONS.size)
        val blocked = setOf("nZ6CBdquM1U")
        CURATED_STATIONS.forEach { st ->
            assertTrue("Station ${st.name} should have >= 20 songs", st.tracks.size >= 20)
            val ids = st.tracks.map { it.videoId }
            assertEquals("Station ${st.name} should have unique track IDs", ids.size, ids.toSet().size)
            ids.forEach { id ->
                assertFalse("Blocked ID $id must not exist in ${st.name}", blocked.contains(id))
                assertTrue("Valid 11-char ID expected: $id", Regex("^[a-zA-Z0-9_-]{11}$").matches(id))
            }
        }
    }

    @Test
    fun queueReorderingPreservesActiveTrackIndex() {
        PlaybackEngine.queue = listOf(
            Track("id000000001", "Song 1", "A", "", "3:00"),
            Track("id000000002", "Song 2", "B", "", "3:00"),
            Track("id000000003", "Song 3", "C", "", "3:00"),
            Track("id000000004", "Song 4", "D", "", "3:00")
        )
        PlaybackEngine.queueIndex = 1 // Song 2 active

        // Move Song 1 (idx 0) down past Song 2 to idx 2
        PlaybackEngine.moveQueueItem(0, 2)
        assertEquals("id000000002", PlaybackEngine.currentTrack?.videoId)
        assertEquals(0, PlaybackEngine.queueIndex)

        // Move active Song 2 (idx 0) to idx 3
        PlaybackEngine.moveQueueItem(0, 3)
        assertEquals("id000000002", PlaybackEngine.currentTrack?.videoId)
        assertEquals(3, PlaybackEngine.queueIndex)
    }

    @Test
    fun removeQueueAtAdjustsIndexSafely() {
        PlaybackEngine.queue = listOf(
            Track("id000000001", "Song 1", "A", "", "3:00"),
            Track("id000000002", "Song 2", "B", "", "3:00"),
            Track("id000000003", "Song 3", "C", "", "3:00")
        )
        PlaybackEngine.queueIndex = 2 // Song 3 active

        PlaybackEngine.removeQueueAt(0)
        assertEquals(1, PlaybackEngine.queueIndex)
        assertEquals("id000000003", PlaybackEngine.currentTrack?.videoId)
    }
}
