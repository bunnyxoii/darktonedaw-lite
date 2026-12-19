package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.FolderChoice
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.RecentItem
import com.bunny.darktonedawlite.engine.RecentKind
import com.bunny.darktonedawlite.engine.SaveKind
import com.bunny.darktonedawlite.engine.SaveLoadFolders
import com.bunny.darktonedawlite.engine.WavIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * 3.23: choose where songs/vocals/exports save and loads start —
 * each kind its own folder, remembered, recent files/folders,
 * plain defaults, and a safe fallback when a folder is gone.
 * The roundtrips write each kind into a chosen folder on disk
 * and load it back, exactly as the SAF side does with bytes.
 */
class SaveLoadFoldersTest {

    @Test
    fun eachKindHasItsOwnFolderChoice() {
        val store = SaveLoadFolders()
        store.setChoice(SaveKind.SONGS, FolderChoice("content://tree/songs", "Music/Songs"))
        store.setChoice(SaveKind.VOCALS, FolderChoice("content://tree/vocals", "Music/Vocals"))
        store.setChoice(SaveKind.EXPORTS, FolderChoice("content://tree/out", "Downloads/Out"))
        store.setChoice(SaveKind.LOAD_FROM, FolderChoice("content://tree/in", "Music/In"))
        assertEquals("Music/Songs", store.folderLabel(SaveKind.SONGS))
        assertEquals("Music/Vocals", store.folderLabel(SaveKind.VOCALS))
        assertEquals("Downloads/Out", store.folderLabel(SaveKind.EXPORTS))
        assertEquals("Music/In", store.folderLabel(SaveKind.LOAD_FROM))
        // Clearing one never touches the others.
        store.setChoice(SaveKind.VOCALS, null)
        assertEquals(SaveKind.VOCALS.plainDefault, store.folderLabel(SaveKind.VOCALS))
        assertEquals("Music/Songs", store.folderLabel(SaveKind.SONGS))
        assertEquals("Downloads/Out", store.folderLabel(SaveKind.EXPORTS))
    }

    @Test
    fun plainDefaultsWhenNothingChosen() {
        val store = SaveLoadFolders()
        for (kind in SaveKind.values()) {
            val decision = store.decide(kind, chosenUsable = false)
            assertFalse(decision.useChosenFolder)
            assertEquals(kind.plainDefault, decision.folderLabel)
            assertNull(decision.fallbackMessage)
        }
        assertTrue(SaveKind.EXPORTS.plainDefault.contains("Downloads"))
    }

    @Test
    fun goneFolderFallsBackWithPlainWords() {
        val store = SaveLoadFolders()
        store.setChoice(SaveKind.SONGS, FolderChoice("content://tree/gone", "Old Songs"))
        val ok = store.decide(SaveKind.SONGS, chosenUsable = true)
        assertTrue(ok.useChosenFolder)
        assertEquals("Old Songs", ok.folderLabel)
        assertNull(ok.fallbackMessage)

        val gone = store.decide(SaveKind.SONGS, chosenUsable = false)
        assertFalse(gone.useChosenFolder)
        assertEquals(SaveKind.SONGS.plainDefault, gone.folderLabel)
        assertNotNull(gone.fallbackMessage)
        assertTrue(gone.fallbackMessage!!.contains("Nothing is lost"))
        assertTrue(gone.fallbackMessage!!.contains("Old Songs"))
    }

    @Test
    fun choicesAndRecentsAreRemembered() {
        val store = SaveLoadFolders()
        store.setChoice(SaveKind.SONGS, FolderChoice("content://tree/a%3AB", "Music/My Songs"))
        store.setChoice(SaveKind.EXPORTS, FolderChoice("content://tree/c", "Out"))
        store.addRecent(RecentItem(RecentKind.FILE, SaveKind.SONGS, "content://doc/1", "song one.json", 100))
        store.addRecent(RecentItem(RecentKind.FOLDER, SaveKind.SONGS, "content://tree/a%3AB", "Music/My Songs", 200))
        store.addRecent(RecentItem(RecentKind.FILE, SaveKind.EXPORTS, "content://doc/2", "mix.wav", 300))

        val restored = SaveLoadFolders.decode(store.encode())
        assertEquals("Music/My Songs", restored.folderLabel(SaveKind.SONGS))
        assertEquals("Out", restored.folderLabel(SaveKind.EXPORTS))
        assertEquals(SaveKind.VOCALS.plainDefault, restored.folderLabel(SaveKind.VOCALS))
        assertEquals(2, restored.recentsFor(SaveKind.SONGS).size)
        // Newest first, order kept across the roundtrip.
        assertEquals("Music/My Songs", restored.recentsFor(SaveKind.SONGS)[0].label)
        assertEquals("song one.json", restored.recentsFor(SaveKind.SONGS)[1].label)
        assertEquals(1, restored.recentsFor(SaveKind.EXPORTS).size)
        // Broken/empty saved text never crashes, just defaults.
        assertEquals(
            SaveKind.SONGS.plainDefault,
            SaveLoadFolders.decode("garbage\nC\tNOPE\tx\ty").folderLabel(SaveKind.SONGS)
        )
        assertEquals(
            SaveKind.SONGS.plainDefault,
            SaveLoadFolders.decode(null).folderLabel(SaveKind.SONGS)
        )
    }

    @Test
    fun recentsDedupCapAndStayPerKind() {
        val store = SaveLoadFolders()
        repeat(12) { i ->
            store.addRecent(
                RecentItem(RecentKind.FILE, SaveKind.VOCALS, "content://doc/$i", "take$i.wav", i.toLong())
            )
        }
        assertEquals(
            SaveLoadFolders.MAX_RECENT_PER_KIND,
            store.recentsFor(SaveKind.VOCALS).size
        )
        assertEquals("take11.wav", store.recentsFor(SaveKind.VOCALS)[0].label)
        // Same file again: moves to front, no duplicate.
        store.addRecent(
            RecentItem(RecentKind.FILE, SaveKind.VOCALS, "content://doc/5", "take5.wav", 99)
        )
        assertEquals("take5.wav", store.recentsFor(SaveKind.VOCALS)[0].label)
        assertEquals(
            1, store.recentsFor(SaveKind.VOCALS).count { it.uri == "content://doc/5" }
        )
        // Other kinds untouched; clear is per kind.
        store.addRecent(
            RecentItem(RecentKind.FILE, SaveKind.SONGS, "content://doc/s", "s.json", 1)
        )
        store.clearRecents(SaveKind.VOCALS)
        assertTrue(store.recentsFor(SaveKind.VOCALS).isEmpty())
        assertEquals(1, store.recentsFor(SaveKind.SONGS).size)
    }

    @Test
    fun folderLabelsAndFileKindsArePlain() {
        assertEquals(
            "Music/DarkTone",
            SaveLoadFolders.prettyFolderLabel(
                "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FDarkTone",
                "Chosen folder"
            )
        )
        assertEquals(
            "Phone storage",
            SaveLoadFolders.prettyFolderLabel(
                "content://com.android.externalstorage.documents/tree/primary%3A",
                "Chosen folder"
            )
        )
        assertTrue(SaveLoadFolders.isSongFile("My Song.json"))
        assertTrue(SaveLoadFolders.isSongFile("My Song.darktone.zip"))
        assertFalse(SaveLoadFolders.isSongFile("take.wav"))
        assertTrue(SaveLoadFolders.isVocalFile("take.WAV"))
        assertTrue(SaveLoadFolders.isExportFile("mix.m4a"))
        assertEquals("audio/wav", SaveLoadFolders.mimeFor("mix.wav"))
        assertEquals("application/json", SaveLoadFolders.mimeFor("song.json"))
        assertEquals(
            "take (2).wav",
            SaveLoadFolders.uniqueName(listOf("take.wav"), "take.wav")
        )
        assertEquals(
            "take (3).wav",
            SaveLoadFolders.uniqueName(listOf("take.wav", "take (2).wav"), "take.wav")
        )
        assertEquals(
            "new.wav",
            SaveLoadFolders.uniqueName(listOf("take.wav"), "new.wav")
        )
    }

    /**
     * Save/load roundtrip for every kind into its OWN chosen
     * folder: song JSON, vocal WAV, export WAV/MIDI bytes, and
     * loading back from the load-from folder.
     */
    @Test
    fun roundtripEachKindToItsChosenFolder() {
        val root = Files.createTempDirectory("darktone-folders").toFile()
        try {
            val store = SaveLoadFolders()
            val dirs = SaveKind.values().associateWith { kind ->
                val dir = File(root, kind.name.lowercase()).apply { mkdirs() }
                store.setChoice(kind, FolderChoice(dir.toURI().toString(), dir.name))
                dir
            }
            // Remembered choices still point at the same folders.
            val restored = SaveLoadFolders.decode(store.encode())
            for (kind in SaveKind.values()) {
                assertTrue(restored.decide(kind, chosenUsable = true).useChosenFolder)
            }

            // SONGS: project data out and back in.
            val project = Project(name = "Folder Test Song")
            val songFile = File(dirs.getValue(SaveKind.SONGS), "Folder Test Song.json")
            songFile.writeText(ProjectIO.save(project))
            val loadedSong = ProjectIO.load(songFile.readText())
            assertEquals("Folder Test Song", loadedSong.name)
            store.addRecent(
                RecentItem(RecentKind.FILE, SaveKind.SONGS, songFile.toURI().toString(), songFile.name, 1)
            )

            // VOCALS: a take out and back in, never overwriting.
            val take = FloatArray(4800) { (it % 100) / 200f }
            val vocalName = SaveLoadFolders.uniqueName(
                dirs.getValue(SaveKind.VOCALS).list()?.toList() ?: emptyList(),
                "take.wav"
            )
            val vocalFile = File(dirs.getValue(SaveKind.VOCALS), vocalName)
            vocalFile.writeBytes(WavIO.writeMono(take))
            val loadedTake = WavIO.read(vocalFile.readBytes())
            assertEquals(take.size, loadedTake.size)
            val secondName = SaveLoadFolders.uniqueName(
                dirs.getValue(SaveKind.VOCALS).list()?.toList() ?: emptyList(),
                "take.wav"
            )
            assertEquals("take (2).wav", secondName)

            // EXPORTS: finished mix bytes out and back in.
            val mix = FloatArray(9600) { (it % 50) / 100f }
            val exportFile = File(dirs.getValue(SaveKind.EXPORTS), "Folder Test Song.wav")
            exportFile.writeBytes(WavIO.write(mix))
            assertEquals(mix.size, WavIO.readStereo(exportFile.readBytes()).size)

            // LOAD_FROM: a song sitting there loads back.
            val incoming = File(dirs.getValue(SaveKind.LOAD_FROM), "incoming.json")
            incoming.writeText(ProjectIO.save(Project(name = "Incoming Song")))
            val listed = dirs.getValue(SaveKind.LOAD_FROM).listFiles()!!
                .filter { SaveLoadFolders.isSongFile(it.name) }
            assertEquals(1, listed.size)
            assertEquals("Incoming Song", ProjectIO.load(listed[0].readText()).name)

            // Folder gone: decision falls back, files elsewhere safe.
            dirs.getValue(SaveKind.SONGS).deleteRecursively()
            val decision = store.decide(SaveKind.SONGS, chosenUsable = false)
            assertFalse(decision.useChosenFolder)
            assertTrue(vocalFile.exists() && exportFile.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
