package com.bunny.darktonedawlite

import com.bunny.darktonedawlite.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/**
 * 3.30 regression: DJ Decks were removed from the free edition
 * (Bunny, Dec 20 2026). The engine classes are gone, Record Whole
 * Mix has no DJ mode, no main source carries a DJ feature (the one
 * honest removal note in About is allowed), and old songs — even
 * hand-edited ones carrying DJ fields — still load, render, save
 * and reload exactly.
 */
class NoDjDecks330Test {

    private fun mono(seconds: Double, hz: Double = 220.0) =
        FloatArray((seconds * SAMPLE_RATE).toInt()) { i ->
            (sin(2 * PI * hz * i / SAMPLE_RATE) * 0.4).toFloat()
        }

    @Test
    fun djEngineClassesAreGone() {
        for (name in listOf(
            "com.bunny.darktonedawlite.engine.DjDecks",
            "com.bunny.darktonedawlite.engine.DjDeck",
            "com.bunny.darktonedawlite.engine.DjLibrary",
            "com.bunny.darktonedawlite.engine.DjLibraryEntry",
            "com.bunny.darktonedawlite.engine.DjSourceKind"
        )) {
            try {
                Class.forName(name)
                fail("$name should not exist in the free edition")
            } catch (expected: ClassNotFoundException) {
                // Gone, as ordered.
            }
        }
    }

    @Test
    fun mixCaptureHasNoDjModeAndOnlyTapsWhilePlaying() {
        val fields = MixCapture::class.java.declaredFields.map { it.name }
        val methods = MixCapture::class.java.declaredMethods.map { it.name }
        assertTrue("no DJ field: $fields",
            fields.none { it.contains("dj", ignoreCase = true) })
        assertTrue("no DJ method: $methods",
            methods.none { it.contains("dj", ignoreCase = true) })
        val capture = MixCapture(SAMPLE_RATE)
        assertFalse(capture.accepts(projectPlaying = true))
        capture.start()
        assertTrue(capture.accepts(projectPlaying = true))
        assertFalse(capture.accepts(projectPlaying = false))
        capture.addBlock(ShortArray(2048) { 6000 })
        assertEquals(2048, capture.stopToStereoFloat().size)
        assertFalse(capture.capturing)
    }

    @Test
    fun mainSourcesHaveNoDjFeature() {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        var mainDir: File? = null
        while (dir != null && mainDir == null) {
            val candidate = File(dir, "app/src/main")
            if (candidate.isDirectory) mainDir = candidate
            dir = dir.parentFile
        }
        if (mainDir == null) {
            val home = File(System.getProperty("user.home"),
                "workspace/darktonedaw-lite/app/src/main")
            if (home.isDirectory) mainDir = home
        }
        assertNotNull("main source tree must be findable for this check",
            mainDir)
        assertFalse("DjDecks.kt must be deleted",
            File(mainDir, "java/com/bunny/darktonedawlite/engine/DjDecks.kt")
                .exists())
        val forbidden = Regex(
            "(?i)\\bDJ\\b|DjDeck|DjLibrary|DjSourceKind|turntable|" +
                "crossfader|platter|Tab\\.DJ|DJ_A|DJ_B|djDecks|setDjActive")
        val hits = mutableListOf<String>()
        mainDir!!.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" ||
                it.extension == "xml") }
            .forEach { file ->
                file.readLines().forEachIndexed { index, line ->
                    if (line.contains("DJ Decks were removed")) return@forEachIndexed
                    if (forbidden.containsMatchIn(line)) {
                        hits.add("${file.name}:${index + 1}: ${line.trim()}")
                    }
                }
            }
        assertTrue("DJ feature remnants in main sources:\n" +
            hits.joinToString("\n"), hits.isEmpty())
    }

    @Test
    fun oldSongWithDjFieldsStillLoadsRendersAndSaves() {
        val project = Project(name = "Old Song", bpm = 138.0)
        val pattern = project.patterns[0]
        for (s in 0 until 32 step 4)
            pattern.channel(InstrumentId.KICK).notes.add(
                NoteEvent(s.toDouble(), 1.0, 36, 0.95f))
        for (s in 0 until 32 step 2)
            pattern.channel(InstrumentId.BASS).notes.add(
                NoteEvent(s.toDouble(), 1.5, 38, 0.9f))
        project.blocks.addAll(listOf(Block(0, 0), Block(0, 2)))
        VocalGridRows.ensureDefaultRows(project)
        val audio = mutableMapOf("take.wav" to mono(8.0))
        val track = project.vocalTracks[0]
        val clip = VocalClip("take.wav", 0, track.preset, 0.85f,
            track.params.copy(), trackId = track.id,
            durationSteps = 32.0, trimStartSec = 0.0, trimEndSec = 4.0)
        VocalGridRows.setBlockStartStep(project, clip, 0.0)
        project.vocalClips.add(clip)
        val json = ProjectIO.save(project)
        val trimmed = json.trimEnd()
        assertTrue(trimmed.endsWith("}"))
        val withDj = trimmed.dropLast(1) +
            ",\"djDecks\":{\"crossfader\":0.5,\"deckA\":{\"track\":\"x\"}}," +
            "\"djCrossfader\":-0.25,\"turntables\":[1,2]," +
            "\"djActive\":true}"
        val loaded = ProjectIO.load(withDj)
        assertEquals("Old Song", loaded.name)
        assertEquals(138.0, loaded.bpm, 0.001)
        assertEquals(project.vocalClips.size, loaded.vocalClips.size)
        val rendered = Engine.renderProject(loaded, audio)
        assertTrue(rendered.isNotEmpty())
        assertTrue(rendered.all { it.isFinite() })
        assertTrue(rmsOf(rendered) > 0.003)
        val resaved = ProjectIO.save(loaded)
        assertFalse("DJ fields must not be written back",
            resaved.contains("djDecks") || resaved.contains("turntables"))
        assertEquals(resaved, ProjectIO.save(ProjectIO.load(resaved)))
        assertEquals(json, resaved)
    }
}
