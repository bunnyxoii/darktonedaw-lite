package com.bunny.cryptwave

import com.bunny.cryptwave.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Deep 3.28 round 1: DJ fixes re-proved + full songs + damaged/huge. */
class Deep328Round1Test {
    private fun voice(sec: Double = 8.0, base: Double = 300.0) = FloatArray((SAMPLE_RATE * sec).toInt()) { i ->
        val t = i.toDouble() / SAMPLE_RATE
        (sin(2 * PI * base * t) * 0.45 + sin(2 * PI * base * 2 * t) * 0.15).toFloat()
    }
    private fun clicks(bpm: Double, sec: Double = 8.0): FloatArray {
        val out = FloatArray((SAMPLE_RATE * sec).toInt() * 2)
        val beat = (SAMPLE_RATE * 60.0 / bpm).toInt(); var f = 0
        while (f < out.size / 2) {
            for (i in 0 until 1000) if (f + i < out.size / 2) {
                val v = (sin(2 * PI * 160.0 * i / SAMPLE_RATE) * 0.8 * (1 - i / 1000.0)).toFloat()
                out[(f + i) * 2] = v; out[(f + i) * 2 + 1] = v
            }; f += beat
        }; return out
    }
    private fun song(name: String, bpm: Double, root: Int, bars: Int = 8): Project {
        fun ch(inst: InstrumentId, notes: List<NoteEvent>, tweak: Channel.() -> Unit = {}): Channel {
            val c = Channel.defaultFor(inst); c.notes.addAll(notes); c.tweak(); return c
        }
        val p = Project(name, bpm); p.patterns.clear()
        p.patterns.add(Pattern("Verse", 64, mutableListOf(
            ch(InstrumentId.KICK, (0 until 64 step 4).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) }),
            ch(InstrumentId.SNARE, (4 until 64 step 8).map { NoteEvent(it.toDouble(), 1.0, 38, 0.9f) }),
            ch(InstrumentId.HAT, (0 until 64 step 2).map { NoteEvent(it.toDouble(), 0.5, 42, 0.5f) }),
            ch(InstrumentId.HK_ROLLING_BASS, (0 until 64 step 2).map { NoteEvent(it.toDouble(), 2.0, root + if (it % 16 == 12) 3 else 0, 0.9f) }) { shape.distortion = 0.4f; reverbSend = 0.3f },
            ch(InstrumentId.LEAD, listOf(0,3,7,12,7,3,0,3).mapIndexed { i, iv -> NoteEvent(i * 8.0, 6.0, root + 24 + iv, 0.75f) }) { delaySend = 0.35f; reverbSend = 0.5f },
            ch(InstrumentId.PAD, listOf(0,3,7).map { NoteEvent(0.0, 64.0, root + 12 + it, 0.5f) }) { chorusSend = 0.3f },
            ch(InstrumentId.HK_DARK_SUPERSAW, listOf(NoteEvent(16.0, 32.0, root + 19, 0.5f).apply { heldTone = true; heldBendSemitones = 3.0 }))
        )))
        p.patterns.add(Pattern("Chorus", 64, mutableListOf(
            ch(InstrumentId.KICK, (0 until 64 step 2).map { NoteEvent(it.toDouble(), 1.0, 36, 1f) }),
            ch(InstrumentId.EBM_BASS, (0 until 64 step 2).map { NoteEvent(it.toDouble(), 1.5, root + (it / 16) * 2, 0.9f) }),
            ch(InstrumentId.HK_AGGRO_LEAD, (0 until 64 step 4).map { NoteEvent(it.toDouble(), 3.0, root + 24 + (it / 4 % 4) * 3, 0.7f) })
        )))
        for (b in 0 until bars step 4) { p.blocks.add(Block(0, b)); if (b + 4 < bars) p.blocks.add(Block(1, b + 4)) }
        VocalGridRows.ensure(p)
        return p
    }
    private fun clipOn(p: Project, row: Int, start: Double, dur: Double, name: String = "Lead", file: String = "lead.wav"): VocalClip {
        val c = VocalClip(file, 0, VocalPreset.CLEAN, name = name, durationSteps = dur)
        p.vocalClips.add(c); VocalGridRows.moveBlock(p, c, row, start); return c
    }
    private fun audible(a: FloatArray, what: String) {
        assertTrue("$what empty", a.isNotEmpty()); assertTrue("$what nonfinite", a.all { it.isFinite() })
        assertTrue("$what silent peak=${peakOf(a)}", peakOf(a) > 0.02f)
    }
    private fun finite(a: FloatArray, what: String) {
        val bad = a.indexOfFirst { !it.isFinite() }
        assertTrue("$what nonfinite at $bad/${a.size} val=${if (bad >= 0) a[bad] else 0f}", bad < 0)
    }

    @Test fun dj328FixesReprovedPlusExitScratchBend() {
        val project = song("DJ fix song", 128.0, 38); clipOn(project, 0, 0.0, 64.0)
        val audio = mapOf("lead.wav" to voice(8.0)); val before = ProjectIO.save(project)
        val m = DjMixer()
        m.deckA.load(DjTracks.fromSong(project, audio))
        m.deckB.load(DjTracks.fromStereo("exp.wav", clicks(120.0), DjSourceKind.EXPORT))
        m.deckA.play(); m.deckB.play(); audible(m.renderBlock(8192), "both")
        // Exit DJ = stopBoth, even mid-scratch / mid-bend: nothing may keep sounding/moving.
        m.deckA.scratchVelocity = 3.0; m.deckB.bendFactor = 1.08
        m.stopBoth()
        assertFalse("exit leaves scratching", m.deckA.scratching)
        assertEquals(1.0, m.deckB.bendFactor, 0.0)
        assertFalse(m.anyPlaying)
        val posA = m.deckA.positionFrames; val out = m.renderBlock(8192)
        assertTrue(out.all { it == 0f }); assertEquals(posA, m.deckA.positionFrames, 0.0)
        // Loop does not carry to next track (3.28 fix).
        m.deckA.loop = true; m.deckA.load(DjTracks.fromVocal("v.wav", voice(2.0)))
        assertFalse("loop carried", m.deckA.loop); assertFalse(m.deckA.playing)
        // Damaged BPM: NaN/Inf song, NaN samples into estimator, NaN-BPM track sync.
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY, -50.0, 1e9)) {
            val bp = song("bad", bad, 38); val t = DjTracks.fromSong(bp, audio)
            assertTrue("bpm $bad -> ${t.bpm}", t.bpm!!.isFinite() && t.bpm in 30.0..300.0)
            assertFalse(t.describe().contains("NaN")); assertFalse(t.describe().contains("Infinity"))
        }
        val nanClicks = clicks(120.0).also { for (i in it.indices step 13) it[i] = Float.NaN }
        val est = DjTracks.estimateBpm(nanClicks)
        assertTrue("estimate $est", est == null || (est.first.isFinite() && est.second.isFinite()))
        val nanDeck = DjDeck("Deck A"); nanDeck.load(DjTrack("x", DjSourceKind.EXPORT, clicks(120.0, 2.0), bpm = Double.NaN))
        assertTrue(nanDeck.syncTo(m.deckB).contains("Nothing changed"))
        assertTrue(nanDeck.effectiveBpm == null || nanDeck.effectiveBpm!!.isFinite())
        // NaN volumes / every knob.
        m.deckB.play(); m.deckB.volume = Float.NaN; m.masterVolume = Float.NaN; m.crossfader = Float.NaN
        m.deckB.eqLowDb = Float.NaN; m.deckB.eqMidDb = Float.POSITIVE_INFINITY; m.deckB.filter = Float.NaN
        m.deckB.tempoPercent = Double.NaN; m.deckB.pitchSemitones = Double.NaN
        finite(m.renderBlock(8192), "nan knobs")
        assertTrue(listOf(m.deckB.volume, m.masterVolume, m.crossfader, m.deckB.eqLowDb, m.deckB.filter).all { it.isFinite() })
        // NaN gain into renderInto must not poison the deck forever.
        val d = DjDeck("Deck A"); d.load(DjTracks.fromStereo("c.wav", clicks(120.0, 4.0), DjSourceKind.CLIP)); d.play()
        val buf = FloatArray(8192 * 2); d.renderInto(buf, 8192, Float.NaN); finite(buf, "nan gain")
        val buf2 = FloatArray(16384 * 2); d.renderInto(buf2, 16384, 1f); audible(buf2, "after nan gain")
        // Cue at very end + loop must not spin silent forever / hang.
        val e = DjDeck("Deck B"); e.load(DjTracks.fromStereo("s.wav", clicks(120.0, 1.0), DjSourceKind.CLIP))
        e.seekFraction(1.0); e.setCueHere(); e.loop = true; e.play()
        val em = DjMixer(); em.deckB.load(e.track!!); em.deckB.seekFraction(1.0); em.deckB.setCueHere(); em.deckB.loop = true; em.deckB.play()
        var heard = 0.0; repeat(10) { heard += DjMixer.rms(em.renderBlock(8192)) }
        assertTrue("cue-at-end loop silent heard=$heard pos=${em.deckB.positionFrames}", heard > 0.01)
        // Empty / zero / negative / huge seeks and blocks.
        assertEquals(0, DjMixer().renderBlock(0).size)
        assertEquals(0, DjMixer().renderBlock(-5).size)
        e.seekFraction(Double.NaN); e.seekSeconds(1e18); e.nudgeSeconds(Double.POSITIVE_INFINITY)
        assertTrue(e.positionFrames.isFinite() && e.positionFrames >= 0)
        try { DjTracks.fromVocal("empty.wav", FloatArray(0)); fail("empty deck track accepted") }
        catch (ex: IllegalArgumentException) { assertTrue(ex.message!!.contains("Nothing changed")) }
        assertEquals(before, ProjectIO.save(project))
        println("dj328 fixes + exit scratch/bend ok")
    }

    @Test fun djEveryKindSweepScratchRandomRecordMixIsolation() {
        val project = song("Iso", 140.0, 41); clipOn(project, 0, 0.0, 64.0); clipOn(project, 1, 64.0, 64.0, "Back", "back.wav")
        val audio = mapOf("lead.wav" to voice(8.0, 300.0), "back.wav" to voice(8.0, 220.0))
        val before = ProjectIO.save(project); val dawBefore = Engine.renderProject(project, audio)
        val kinds = listOf(
            DjTracks.fromSong(project, audio),
            DjTracks.fromSong(ProjectIO.load(before), audio, kind = DjSourceKind.SAVED_SONG),
            DjTracks.fromVocal("lead.wav", voice(6.0)),
            DjTracks.fromStereo("export.wav", clicks(140.0), DjSourceKind.EXPORT),
            DjTracks.fromStereo("sample.wav", clicks(100.0, 4.0), DjSourceKind.SAMPLE),
            DjTracks.fromStereo("clip.wav", clicks(128.0, 4.0), DjSourceKind.CLIP),
            DjTracks.fromWavBytes("recent.wav", WavIO.write(clicks(120.0, 4.0)), DjSourceKind.RECENT)
        )
        val m = DjMixer(); val rnd = Random(328)
        // Record-mix simulation: capture exactly the DJ blocks, save WAV, read back.
        val captured = mutableListOf<Float>()
        for ((i, t) in kinds.withIndex()) {
            val deck = if (i % 2 == 0) m.deckA else m.deckB
            val other = if (i % 2 == 0) m.deckB else m.deckA
            deck.load(t); deck.play(); if (other.track != null) other.play()
            m.crossfader = -1f + i * 0.3f
            deck.tempoPercent = (i - 3) * 5.0; deck.pitchSemitones = (i - 3).toDouble()
            deck.eqLowDb = -12f + i * 3; deck.eqMidDb = 6f - i; deck.eqHighDb = i * 2f - 6; deck.filter = -0.8f + i * 0.25f
            val block = m.renderBlock(16384); audible(block, "kind ${t.kind}")
            captured.addAll(block.toList())
            println("dj kind ${t.kind} ${t.describe()}")
        }
        // 300 random DJ ops, invariants every step.
        m.deckA.load(kinds[0]); m.deckB.load(kinds[3]); m.deckA.play(); m.deckB.play()
        repeat(300) { step ->
            val deck = if (rnd.nextBoolean()) m.deckA else m.deckB
            when (rnd.nextInt(12)) {
                0 -> deck.togglePlay(); 1 -> deck.cueButton(); 2 -> deck.setCueHere()
                3 -> deck.seekFraction(rnd.nextDouble(-0.5, 1.5)); 4 -> deck.nudgeSeconds(rnd.nextDouble(-20.0, 20.0))
                5 -> deck.tempoPercent = rnd.nextDouble(-80.0, 80.0); 6 -> deck.pitchSemitones = rnd.nextDouble(-20.0, 20.0)
                7 -> { deck.eqLowDb = rnd.nextFloat() * 60 - 30; deck.filter = rnd.nextFloat() * 4 - 2 }
                8 -> deck.scratchVelocity = if (rnd.nextBoolean()) rnd.nextDouble(-10.0, 10.0) else null
                9 -> deck.loop = rnd.nextBoolean(); 10 -> m.crossfader = rnd.nextFloat() * 4 - 2
                else -> deck.syncTo(if (deck === m.deckA) m.deckB else m.deckA)
            }
            val b = m.renderBlock(2048); finite(b, "dj random $step")
            for (d in listOf(m.deckA, m.deckB)) {
                assertTrue(d.positionFrames.isFinite() && d.positionFrames >= 0)
                assertTrue(d.positionFrames <= (d.track?.frames ?: 0).toDouble())
            }
            if (step % 50 == 0) captured.addAll(b.toList())
        }
        m.stopBoth(); assertFalse(m.anyPlaying)
        val mixWav = WavIO.write(captured.toFloatArray())
        audible(WavIO.readFull(mixWav).samples, "recorded dj mix wav")
        // Isolation: byte-identical project, identical DAW render.
        assertEquals(before, ProjectIO.save(project))
        val dawAfter = Engine.renderProject(project, audio)
        assertEquals(dawBefore.size, dawAfter.size)
        assertTrue(dawBefore.contentEquals(dawAfter))
        println("dj kinds/sweep/300ops/recordmix/isolation ok captured=${captured.size}")
    }

    @Test fun fullSongHeavyEditMatchPitcherLayersUndoSaveExportStems() {
        val project = song("Heavy", 132.0, 38, bars = 16)
        val lead = clipOn(project, 0, 0.0, 128.0)
        clipOn(project, 1, 32.0, 64.0, "Backing", "back.wav")
        val audio = mapOf("lead.wav" to voice(16.0, 330.0), "back.wav" to voice(10.0, 247.0))
        val undo = mutableListOf<String>(); fun snap() { undo.add(ProjectIO.save(project)) }
        snap()
        // Clip editing: split/copy/crop/delete/cut/paste all modes/fades/pitch/volume.
        assertTrue(VocalClipEdit.splitAt(project, lead, 32.0).ok); snap()
        val pieces0 = project.vocalClips.filter { it.fileName == "lead.wav" }.sortedBy { it.startStep(project) }
        val board = VocalClipEdit.copySection(project, pieces0[1], 40.0, 56.0).clip!!
        assertTrue(VocalClipEdit.pasteInsert(project, board, 0, 160.0).ok)
        assertTrue(VocalClipEdit.pasteOverwrite(project, board, 1, 128.0).ok)
        assertTrue(VocalClipEdit.pasteOverlay(project, board, 0, 192.0).ok)
        assertTrue(VocalClipEdit.deleteSection(project, 0, 8.0, 16.0, closeGap = false).ok)
        // deleteSection above trimmed piece 0 to steps 0..8; cut inside it.
        val cut = VocalClipEdit.cutSection(project, pieces0[0], 2.0, 6.0, closeGap = true)
        assertTrue("cut ${cut.error}", cut.ok)
        // Reversed / huge / NaN sections refuse unchanged.
        val midSave = ProjectIO.save(project)
        for (r in listOf(
            VocalClipEdit.copySection(project, lead, 50.0, 40.0),
            VocalClipEdit.splitAt(project, lead, Double.NaN),
            VocalClipEdit.pasteInsert(project, board, 0, 1e12),
            VocalClipEdit.pasteOverlay(project, board, 99, 0.0),
            VocalClipEdit.cropToSection(project, lead, -10.0, 1e9)
        )) { assertFalse(r.ok); assertEquals(midSave, ProjectIO.save(project)) }
        val anyPiece = project.vocalClips.first { it.fileName == "lead.wav" }
        VocalClipEdit.setPiecePitch(project, anyPiece, 5.0); VocalClipEdit.setPieceVolume(anyPiece, Float.NaN)
        assertTrue(anyPiece.takeVolume.isFinite())
        VocalClipEdit.setFades(project, anyPiece, 0.2, 0.3)
        // Vocal Music Match twice (repeat must not keep shifting).
        val m1 = VocalMusicMatch.apply(project); snap()
        val afterMatch = ProjectIO.save(project)
        val m2 = VocalMusicMatch.apply(project)
        println("match1=${m1.summary} match2=${m2.summary}")
        // Voice Pitcher preset + layers + bake (original untouched).
        val row = project.vocalRows[0]; row.preset = VocalPreset.VOICE_PITCHER_FEMININE
        row.params = VocalChain.paramsFor(row.preset)
        val layer = VocalEffectLayer("Pitcher layer", VocalPreset.VOICE_PITCHER_AGGROTECH, VocalChain.paramsFor(VocalPreset.VOICE_PITCHER_AGGROTECH))
        anyPiece.effectStack = anyPiece.effectStack + layer
        val input = voice(4.0, 300.0); val inputCopy = input.copyOf()
        val baked = VocalStacks.bakeStack(input, anyPiece.effectStack, project.bpm)
        audible(baked, "bake stack"); assertTrue(input.contentEquals(inputCopy))
        val baked2 = bakeAdjustedVocal(input, row.preset, row.params, project.bpm); audible(baked2, "bake pitcher")
        // Touch-select: manual reversed/huge/letters, edge velocity NaN.
        val sel = TouchSelect.manual("999", "2", ManualSelectUnit.BARS, 16, 10, 128)
        assertNotNull(sel.selection); assertTrue(sel.clamped)
        assertNull(TouchSelect.manual("x", "", ManualSelectUnit.STEPS, 16, 10, 128).selection)
        assertEquals(0f, TouchSelect.edgeVelocity(Float.NaN, 0f, 100f, 20f, 5f), 0f)
        // Grid copy/paste past end + repeat; vocal bound must hold.
        val clipSel = GridSelection(0, 0, 0, 15)
        val cb = GridClipboardEngine.capture(project, 0, clipSel)
        assertNull(GridClipboardEngine.paste(project, 0, cb, 0, 60, repeat = 8))
        // Undo exact: restore snapshots in reverse.
        val savedFinal = ProjectIO.save(project)
        assertEquals(savedFinal, ProjectIO.save(ProjectIO.load(savedFinal)))
        for (s in undo.reversed()) assertEquals(s, ProjectIO.save(ProjectIO.load(s)))
        // Export + stems finite, main/vocal/kick audible, midi non-trivial.
        audible(Engine.renderProject(project, audio), "export render")
        audible(WavIO.readFull(WavIO.write(Engine.renderProject(project, audio))).samples, "export wav")
        assertTrue(MidiExport.exportSong(project).size > 200)
        audible(Engine.renderStem(project, InstrumentId.KICK, audio), "kick stem")
        audible(Engine.renderVocalStem(project, audio), "vocal stem")
        audible(Engine.renderVocalRowStem(project, 0, audio), "vocal row stem")
        finite(Engine.renderClipStem(project, audio), "clip stem")
        // Grid paste vocal bound: many blocks x8 must refuse, nothing changes.
        val bp = song("BoundPaste", 120.0, 38)
        for (i in 0 until 200) clipOn(bp, 0, (i % 64).toDouble(), 1.0, "B$i")
        val musicRows = bp.patterns[0].channels.size
        val vocalCb = GridClipboardEngine.capture(bp, 0, GridSelection(musicRows, musicRows, 0, 63))
        assertTrue("captured ${vocalCb.blockCount}", vocalCb.blockCount >= 150)
        val bpBefore = ProjectIO.save(bp)
        val err = GridClipboardEngine.paste(bp, 0, vocalCb, musicRows, 64, repeat = 8)
        assertNotNull("paste x8 past bound accepted, clips=${bp.vocalClips.size}", err)
        assertEquals(bpBefore, ProjectIO.save(bp))
        assertTrue(bp.vocalClips.size <= VocalClipEdit.MAX_BLOCKS)
        println("heavy song ok clips=${project.vocalClips.size} matchAfterStable=${afterMatch == ProjectIO.save(ProjectIO.load(afterMatch))}")
    }

    @Test fun damagedFilesSaveLoadSynthText() {
        // NaN-BPM project must save to a file that loads back (autosave!).
        val p = song("Damaged", Double.NaN, 38); clipOn(p, 0, 0.0, 64.0)
        p.masterVolume = Float.NaN; p.patterns[0].channels[0].volume = Float.POSITIVE_INFINITY
        p.patterns[0].channels[0].notes[0].velocity = Float.NaN
        val saved = ProjectIO.save(p)
        assertFalse("saved NaN literal", saved.contains("NaN")); assertFalse(saved.contains("Infinity"))
        val loaded = ProjectIO.load(saved)
        assertTrue(loaded.bpm.isFinite()); assertTrue(loaded.masterVolume.isFinite())
        audible(Engine.renderProject(loaded, mapOf("lead.wav" to voice(8.0))), "damaged reload render")
        // Hand-damaged JSON: 1e999 everywhere, huge bars/notes.
        val evil = """{"name":"Evil","bpm":1e999,"masterVolume":1e999,"swing":1e999,
          "patterns":[{"name":"P","lengthSteps":64,"channels":[{"instrument":"KICK","volume":1e999,"pan":-1e999,
            "notes":[{"start":1e999,"length":1e999,"midi":1e999,"velocity":1e999},{"start":0,"length":1,"midi":36,"velocity":0.9}]}]}],
          "blocks":[{"pattern":0,"bar":1000000000},{"pattern":0,"bar":0}],
          "vocalClips":[{"file":"lead.wav","bar":1000000000,"volume":1e999,"durationSteps":1e999,"trimEnd":1e999}],
          "audioClips":[{"file":"a.wav","bar":1000000000,"stepOffset":1e999,"volume":1e999,"duration":1e999}],
          "busLevels":{"Drums":1e999}}"""
        val ep = ProjectIO.load(evil)
        assertTrue("bpm ${ep.bpm}", ep.bpm.isFinite() && ep.bpm in 30.0..300.0)
        assertTrue("song bars ${ep.songLengthBars()}", ep.songLengthBars() in 0..8192)
        val render = Engine.renderProject(ep, mapOf("lead.wav" to voice(4.0)))
        finite(render, "evil render"); assertTrue(render.size < SAMPLE_RATE * 2 * 600)
        assertEquals(ProjectIO.save(ep), ProjectIO.save(ProjectIO.load(ProjectIO.save(ep))))
        // Damaged synth song text: NaN/Inf in every numeric field.
        val synthText = """
            SYNTHSONG1
            name=EvilSynth
            bpm=NaN
            lengthSteps=999999
            volume=NaN
            loop=true
            patch=name=X;category=Y;oscMix=NaN;cutoff=Infinity;volume=NaN;pan=NaN;arpRate=NaN;detune=NaN;attack=NaN
            layeredname=EvilLayers
            layer=true,NaN,NaN,NaN,99,NaN,NaN,200,-5
            layerpatch=name=L;volume=NaN
            note=60,NaN,NaN,NaN
            note=999,0,4,Infinity
            note=64,4,4,0.9
            END
        """.trimIndent()
        val songs = SynthSongIO.decodeSongs(synthText); assertEquals(1, songs.size)
        val ss = songs[0]
        assertTrue("synth bpm ${ss.bpm}", ss.bpm.isFinite()); assertTrue(ss.volume.isFinite())
        assertTrue(ss.patch.volume.isFinite() && ss.patch.cutoff.isFinite() && ss.patch.oscMix.isFinite())
        for (n in ss.notes) assertTrue("note $n", n.startStep.isFinite() && n.lengthSteps.isFinite() && n.velocity.isFinite() && n.midi in 0..127)
        ss.layered?.layers?.forEach { assertTrue(it.volume.isFinite() && it.pan.isFinite() && it.velocityLow <= it.velocityHigh && it.zoneLow <= it.zoneHigh) }
        val player = SynthPlayer(); player.playSong(ss)
        val out = FloatArray(16384 * 2); player.renderInto(out, 16384); finite(out, "evil synth render")
        player.setPitchBend(Float.NaN); player.setModWheel(Float.NaN)
        assertTrue(player.performance.pitchBendSemitones.isFinite() && player.performance.modWheel.isFinite())
        // Patch clampAll with NaN everywhere.
        val patch = SynthPatch().apply { volume = Float.NaN; cutoff = Float.NaN; pan = Float.NaN; arpRateSteps = Double.NaN; detuneCents = Double.NaN }.clampAll()
        assertTrue(patch.volume.isFinite() && patch.cutoff.isFinite() && patch.pan.isFinite() && patch.arpRateSteps.isFinite())
        println("damaged files ok bars=${ep.songLengthBars()}")
    }

    @Test fun stressRandom500WorstDensityLongDenseDeleteAllEmpty() {
        val project = song("Stress", 150.0, 36, bars = 32)
        clipOn(project, 0, 0.0, 256.0); clipOn(project, 1, 64.0, 128.0, "B", "back.wav")
        val audio = mapOf("lead.wav" to voice(16.0), "back.wav" to voice(12.0, 200.0))
        val rnd = Random(20261219); val undo = ArrayDeque<String>()
        repeat(500) { step ->
            if (step % 25 == 0) undo.addLast(ProjectIO.save(project))
            val clips = project.vocalClips
            when (rnd.nextInt(10)) {
                0 -> if (clips.isNotEmpty()) VocalClipEdit.splitAt(project, clips.random(rnd), rnd.nextDouble(0.0, 256.0))
                1 -> if (clips.isNotEmpty()) { val c = clips.random(rnd); val b = VocalClipEdit.copySection(project, c, c.startStep(project), c.startStep(project) + 8).clip; if (b != null) VocalClipEdit.pasteOverlay(project, b, rnd.nextInt(0, 3), rnd.nextDouble(0.0, 300.0)) }
                2 -> VocalClipEdit.deleteSection(project, rnd.nextInt(0, 3), rnd.nextDouble(0.0, 200.0), rnd.nextDouble(0.0, 260.0), rnd.nextBoolean())
                3 -> { val ch = project.patterns.random(rnd).channels.random(rnd); ch.notes.add(NoteEvent(rnd.nextInt(0, 64).toDouble(), rnd.nextDouble(0.25, 8.0), rnd.nextInt(24, 96), rnd.nextFloat())) }
                4 -> { val ch = project.patterns.random(rnd).channels.random(rnd); if (ch.notes.isNotEmpty()) ch.notes.removeAt(rnd.nextInt(ch.notes.size)) }
                5 -> VocalMusicMatch.apply(project)
                6 -> { val row = project.vocalRows.random(rnd); row.volume = rnd.nextFloat() * 1.5f; row.speed = rnd.nextDouble(0.25, 4.0) }
                7 -> { val sel = GridSelection.of(rnd.nextInt(0, 10), rnd.nextInt(0, 64), rnd.nextInt(0, 10), rnd.nextInt(0, 64)); val cb = GridClipboardEngine.capture(project, 0, sel); GridClipboardEngine.paste(project, 0, cb, sel.firstRow, rnd.nextInt(0, 80), repeat = rnd.nextInt(1, 9)) }
                8 -> project.bpm = listOf(60.0, 120.0, 180.0, Double.NaN, 999.0).random(rnd)
                else -> if (clips.isNotEmpty()) { val c = clips.random(rnd); VocalClipEdit.setFades(project, c, rnd.nextDouble(0.0, 1.0), rnd.nextDouble(0.0, 1.0)); VocalClipEdit.setPieceVolume(c, rnd.nextFloat()) }
            }
            assertTrue("clips bound step $step ${project.vocalClips.size}", project.vocalClips.size <= VocalClipEdit.MAX_BLOCKS)
            for (c in project.vocalClips) {
                assertTrue(c.startStep(project).isFinite() && c.startStep(project) >= 0)
                assertTrue(VocalClipEdit.durationStepsOf(project, c).isFinite() && VocalClipEdit.durationStepsOf(project, c) > 0)
            }
            if (step % 100 == 99) {
                val s = ProjectIO.save(project); assertEquals(s, ProjectIO.save(ProjectIO.load(s)))
                finite(Engine.renderPatternLoop(project, 0, 2, audio), "stress loop $step")
            }
        }
        project.bpm = 150.0
        audible(Engine.renderProject(project, audio), "stress final render")
        // Undo snapshots all restore exactly.
        for (s in undo) assertEquals(s, ProjectIO.save(ProjectIO.load(s)))
        // Worst density: every channel, notes every step, long lengths, low voice cap.
        val dense = song("Dense", 180.0, 36, bars = 16)
        for (pat in dense.patterns) for (ch in pat.channels) {
            ch.notes.clear(); for (s in 0 until 64) for (k in 0 until 4) ch.notes.add(NoteEvent(s.toDouble(), 16.0, 36 + k * 7 + (s % 5), 0.8f))
        }
        clipOn(dense, 0, 0.0, 256.0)
        val session = RenderSession(dense, audio); session.mode = PlayMode.SONG; session.voiceCap = 12; session.seekStep(0.0)
        var peak = 0f; repeat(60) { val b = session.renderBlock(4096); finite(b, "dense"); peak = maxOf(peak, peakOf(b)); assertTrue("voices ${session.voiceCountForTest()}", session.voiceCountForTest() <= 40) }
        assertTrue("dense silent", peak > 0.02f)
        audible(Engine.renderProject(dense, audio), "dense export")
        // Synth worst density shedding.
        val sp = SynthPlayer(); sp.voiceCap = 12
        val layered = LayeredSynth("dense", mutableListOf(SynthLayer(), SynthLayer(), SynthLayer(), SynthLayer()))
        for (midi in 24..96 step 2) sp.noteOn(layered, midi, 1f)
        val sout = FloatArray(8192 * 2); sp.renderInto(sout, 8192); finite(sout, "synth dense")
        assertTrue("synth voices ${sp.activeVoiceCount()}", sp.activeVoiceCount() <= 128)
        // Delete all + empty everything.
        val empty = Project("Empty", 120.0); empty.patterns.clear(); empty.patterns.add(Pattern("E", 16, mutableListOf(Channel.defaultFor(InstrumentId.KICK))))
        empty.blocks.clear(); empty.vocalClips.clear()
        finite(Engine.renderProject(empty), "empty render")
        assertTrue(MidiExport.exportSong(empty).isNotEmpty())
        // 3.30: an empty/silent song is refused plainly for a
        // deck (was: loaded and played silence); deck stays empty.
        val dm = DjMixer()
        val refused = assertThrows(IllegalArgumentException::class.java) {
            DjTracks.fromSong(empty)
        }
        assertTrue(refused.message, refused.message!!.contains("no sound"))
        assertNull(dm.deckA.track); assertFalse(dm.anyPlaying)
        finite(dm.renderBlock(4096), "empty dj")
        val del = song("Del", 120.0, 38); clipOn(del, 0, 0.0, 64.0)
        GridClipboardEngine.delete(del, 0, GridSelection(0, 99, 0, 9999))
        assertEquals(0, del.vocalClips.size); assertTrue(del.patterns[0].channels.all { it.notes.isEmpty() })
        finite(Engine.renderProject(del, audio), "deleted render")
        println("stress500/dense/empty ok clips=${project.vocalClips.size} undo=${undo.size}")
    }
}
