package com.bunny.cryptwave

import com.bunny.cryptwave.engine.RecentLoad
import com.bunny.cryptwave.engine.RecentLoads
import com.bunny.cryptwave.engine.SaveFolderChoice
import com.bunny.cryptwave.engine.SaveFolders
import com.bunny.cryptwave.engine.SaveKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Save/load control (3.23): each kind (song/project/vocals/exports)
 * has its own chosen folder, choices and recent loads round-trip
 * through storage exactly, and a folder that cannot be used falls
 * back to the usual place in plain words.
 */
class SaveFoldersTest {

    @Test
    fun everyKindHasItsOwnChoiceAndRoundTrips() {
        val choices = mapOf(
            SaveKind.SONG to SaveFolderChoice(
                "content://com.android.externalstorage.documents/tree/primary%3AMy%20Songs",
                "My Songs"
            ),
            SaveKind.PROJECT to SaveFolderChoice(
                "content://x/tree/primary%3AProjects", "Projects"
            ),
            SaveKind.VOCALS to SaveFolderChoice(
                "content://x/tree/1234-5678%3AVocals", "Vocals"
            ),
            SaveKind.EXPORTS to SaveFolderChoice()
        )
        val back = SaveFolders.decodeChoices(SaveFolders.encodeChoices(choices))
        for (kind in SaveKind.values()) {
            assertEquals(kind.name, choices[kind], back[kind])
        }
        assertTrue(back.getValue(SaveKind.SONG).isChosen)
        assertFalse(back.getValue(SaveKind.EXPORTS).isChosen)
        // Each kind is separate: changing one never touches another.
        assertEquals("My Songs", back.getValue(SaveKind.SONG).displayName)
        assertEquals("Vocals", back.getValue(SaveKind.VOCALS).displayName)
    }

    @Test
    fun choiceRoundTripSurvivesTabsNewlinesAndBackslashes() {
        val weird = SaveFolderChoice(
            "content://x/tree/a\tb\nc\\d", "Folder\tWith\nWeird\\Name"
        )
        assertEquals(weird, SaveFolders.decodeChoice(SaveFolders.encodeChoice(weird)))
        assertEquals(SaveFolderChoice(), SaveFolders.decodeChoice(null))
        assertEquals(SaveFolderChoice(), SaveFolders.decodeChoice(""))
        assertEquals(
            SaveKind.values().size,
            SaveFolders.decodeChoices(null).size
        )
    }

    @Test
    fun plainWordsSayWhereAndFallback() {
        val chosen = SaveFolderChoice("content://x/tree/primary%3AMy%20Songs", "My Songs")
        assertEquals(
            "Songs save to: My Songs ▾",
            SaveFolders.buttonWords(SaveKind.SONG, chosen)
        )
        assertEquals(
            "Exports save to: usual place ▾",
            SaveFolders.buttonWords(SaveKind.EXPORTS, SaveFolderChoice())
        )
        assertTrue(
            SaveFolders.whereWords(SaveKind.VOCALS, chosen)
                .contains("My Vocals")
        )
        val fallback = SaveFolders.fallbackWords(SaveKind.SONG, chosen)
        assertTrue(fallback.contains("could not be used"))
        assertTrue(fallback.contains("usual way"))
        assertTrue(fallback.contains("Nothing is lost"))
        assertTrue(fallback.contains("Where things save"))
        // No technical words leak into her face.
        assertFalse(fallback.contains("URI"))
        assertFalse(fallback.contains("permission denied", ignoreCase = true))
    }

    @Test
    fun decideFallsBackOnlyWhenChosenFolderFails() {
        val chosen = SaveFolderChoice("content://x/tree/a", "A")
        assertEquals(
            SaveFolders.Decision.USUAL_PLACE,
            SaveFolders.decide(SaveFolderChoice(), false, false)
        )
        assertEquals(
            SaveFolders.Decision.CHOSEN_FOLDER,
            SaveFolders.decide(chosen, true, true)
        )
        assertEquals(
            SaveFolders.Decision.FALLBACK_USUAL,
            SaveFolders.decide(chosen, false, true)
        )
        assertEquals(
            SaveFolders.Decision.FALLBACK_USUAL,
            SaveFolders.decide(chosen, true, false)
        )
    }

    @Test
    fun mimeAndNextFreeName() {
        assertEquals("audio/wav", SaveFolders.mimeFor("take.wav"))
        assertEquals("application/json", SaveFolders.mimeFor("Song.json"))
        assertEquals("application/zip", SaveFolders.mimeFor("Song.cryptwave.zip"))
        assertEquals("audio/midi", SaveFolders.mimeFor("Song.mid"))
        assertEquals("audio/mp4", SaveFolders.mimeFor("Song.m4a"))
        assertEquals("audio/mpeg", SaveFolders.mimeFor("Song.mp3"))
        assertEquals("song.wav", SaveFolders.nextFreeName("song.wav", emptySet()))
        assertEquals(
            "song (2).wav",
            SaveFolders.nextFreeName("song.wav", setOf("song.wav"))
        )
        assertEquals(
            "song (3).wav",
            SaveFolders.nextFreeName(
                "song.wav", setOf("song.wav", "song (2).wav")
            )
        )
        assertEquals(
            "notes (2)",
            SaveFolders.nextFreeName("notes", setOf("notes"))
        )
    }

    @Test
    fun displayNameFromTreeUri() {
        assertEquals(
            "My Songs",
            SaveFolders.displayNameFromTreeUri(
                "content://com.android.externalstorage.documents/tree/" +
                    "primary%3AMusic%2FMy%20Songs"
            )
        )
        assertEquals(
            "Vocals",
            SaveFolders.displayNameFromTreeUri(
                "content://x/tree/1234-5678%3AVocals"
            )
        )
        assertEquals(
            "chosen folder",
            SaveFolders.displayNameFromTreeUri("")
        )
    }

    @Test
    fun recentLoadsRoundTripDedupeCapAndDefault() {
        var list = emptyList<RecentLoad>()
        list = RecentLoads.add(
            list, RecentLoad("content://a/1", "loop.wav", "AUDIO_CLIP", 100)
        )
        list = RecentLoads.add(
            list, RecentLoad("content://a/2", "song.cryptwave.zip", "PROJECT_OR_ZIP", 200)
        )
        // Same file again: moves to front, no duplicate.
        list = RecentLoads.add(
            list, RecentLoad("content://a/1", "loop.wav", "AUDIO_CLIP", 300)
        )
        assertEquals(2, list.size)
        assertEquals("content://a/1", list[0].uri)
        assertEquals(300L, list[0].atMs)

        // Round-trip through storage, weird names included.
        val weird = RecentLoads.add(
            list, RecentLoad("content://a/3", "my\tweird\nname.wav", "VOCAL_AUDIO", 400)
        )
        assertEquals(weird, RecentLoads.decode(RecentLoads.encode(weird)))
        assertEquals(emptyList<RecentLoad>(), RecentLoads.decode(null))
        assertEquals(emptyList<RecentLoad>(), RecentLoads.decode("junk"))

        // Cap.
        var many = emptyList<RecentLoad>()
        for (i in 1..15) {
            many = RecentLoads.add(many, RecentLoad("content://a/$i", "f$i", "ANY", i.toLong()))
        }
        assertEquals(RecentLoads.MAX, many.size)
        assertEquals("content://a/15", many[0].uri)

        // Picker default: same purpose first, else most recent, else none.
        assertEquals(
            "content://a/2",
            RecentLoads.initialUriFor(list, "PROJECT_OR_ZIP")
        )
        assertEquals(
            "content://a/1",
            RecentLoads.initialUriFor(list, "SAMPLE")
        )
        assertNull(RecentLoads.initialUriFor(emptyList(), "ANY"))
    }
}
