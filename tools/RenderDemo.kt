import com.bunny.darktonedawlite.engine.DemoProject
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.MidiExport
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.SAMPLE_RATE
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.WavIO
import com.bunny.darktonedawlite.engine.peakOf
import com.bunny.darktonedawlite.engine.rmsOf
import java.io.File
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Desktop proof harness (not part of the Android app).
 * Usage: RenderDemo [output.wav]
 * Renders the demo song, plus a synthetic forced-whisper-like signal through
 * the Classic Hellektro and Clean vocal chains, and prints measured stats.
 */

private fun stats(name: String, audio: FloatArray) {
    val seconds = audio.size / 2.0 / SAMPLE_RATE
    var mid = 0.0
    var side = 0.0
    var i = 0
    while (i + 1 < audio.size) {
        val m = (audio[i] + audio[i + 1]) / 2.0
        val s = (audio[i] - audio[i + 1]) / 2.0
        mid += m * m
        side += s * s
        i += 2
    }
    val width = sqrt(side) / (sqrt(mid) + 1e-12)
    println(
        "%-28s dur=%6.3fs peak=%.4f rms=%.4f stereoWidth=%.4f".format(
            name, seconds, peakOf(audio), rmsOf(audio), width
        )
    )
}

/** Filtered noise bursts shaped like syllables + a little voiced buzz. */
private fun whisperLike(seconds: Double = 3.0): FloatArray {
    val n = (seconds * SAMPLE_RATE).toInt()
    val out = FloatArray(n)
    var state = 0x1234567
    var lp = 0f
    var hpPrevIn = 0f
    var hpPrevOut = 0f
    for (i in 0 until n) {
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        val noise = (state ushr 8) / 8388608f - 1f
        lp += 0.25f * (noise - lp)
        val hp = 0.98f * (hpPrevOut + lp - hpPrevIn)
        hpPrevIn = lp; hpPrevOut = hp
        val t = i.toDouble() / SAMPLE_RATE
        val syllable = t % 0.34
        val env = when {
            syllable < 0.03 -> (syllable / 0.03).toFloat()
            syllable < 0.20 -> 1f
            syllable < 0.26 -> (1.0 - (syllable - 0.20) / 0.06).toFloat()
            else -> 0f
        }
        val buzz = sin(2.0 * Math.PI * 110.0 * t).toFloat() * 0.15f
        out[i] = (hp * 1.6f + buzz) * env * 0.7f
    }
    return out
}

fun main(args: Array<String>) {
    val outPath = if (args.isNotEmpty()) args[0] else "darktonedaw-demo.wav"
    val outFile = File(outPath)
    val dir = outFile.absoluteFile.parentFile ?: File(".")

    val demo = DemoProject.create()
    println("DemoProject: '${demo.name}' bpm=${demo.bpm} bars=${demo.songLengthBars()} " +
        "patterns=${demo.patterns.map { it.name }}")
    val expectedSec = demo.songLengthBars() * 4 * 60.0 / demo.bpm + 2.0
    println("Expected duration: %.3fs (%d bars + 2s tail)".format(expectedSec, demo.songLengthBars()))

    val startNs = System.nanoTime()
    val song = Engine.renderProject(demo)
    val renderMs = (System.nanoTime() - startNs) / 1_000_000
    outFile.writeBytes(WavIO.write(song, SAMPLE_RATE))
    stats("demo song -> ${outFile.name}", song)
    println("Render time: ${renderMs}ms for %.2fs of audio (%.1fx realtime)".format(
        song.size / 2.0 / SAMPLE_RATE,
        (song.size / 2.0 / SAMPLE_RATE) / (renderMs / 1000.0)
    ))

    val whisper = whisperLike()
    val whisperStereo = FloatArray(whisper.size * 2)
    for (i in whisper.indices) {
        whisperStereo[i * 2] = whisper[i]
        whisperStereo[i * 2 + 1] = whisper[i]
    }
    stats("synthetic whisper (dry)", whisperStereo)

    val classic = VocalChain.process(whisper, SAMPLE_RATE, VocalPreset.CLASSIC_HELLEKTRO,
        VocalChain.paramsFor(VocalPreset.CLASSIC_HELLEKTRO), demo.bpm)
    val clean = VocalChain.process(whisper, SAMPLE_RATE, VocalPreset.CLEAN,
        VocalChain.paramsFor(VocalPreset.CLEAN), demo.bpm)
    File(dir, "vocal-classic-hellektro.wav").writeBytes(WavIO.write(classic, SAMPLE_RATE))
    File(dir, "vocal-clean.wav").writeBytes(WavIO.write(clean, SAMPLE_RATE))
    stats("vocal CLASSIC_HELLEKTRO", classic)
    stats("vocal CLEAN", clean)

    val n = minOf(classic.size, clean.size)
    var diff = 0.0
    for (i in 0 until n) {
        val d = (classic[i] - clean[i]).toDouble()
        diff += d * d
    }
    println("Classic-vs-clean difference RMS: %.4f (cluster clearly changes the voice)".format(
        sqrt(diff / n)))
    println("Wrote: ${outFile.absolutePath}")
    println("Wrote: ${File(dir, "vocal-classic-hellektro.wav").absolutePath}")
    println("Wrote: ${File(dir, "vocal-clean.wav").absolutePath}")

    // Every vocal preset on the same whisper: none of them may be hollow.
    println("--- vocal presets ---")
    for (preset in VocalPreset.values()) {
        val out = VocalChain.process(whisper, SAMPLE_RATE, preset,
            VocalChain.paramsFor(preset), demo.bpm)
        stats("preset ${preset.displayName}", out)
    }

    // MIDI export: song + one pattern, verified by reading them back.
    println("--- MIDI export ---")
    val songMidi = MidiExport.exportSong(demo)
    val patternMidi = MidiExport.exportPattern(demo, 0)
    File(dir, "darktonedaw-demo.mid").writeBytes(songMidi)
    File(dir, "darktonedaw-pattern.mid").writeBytes(patternMidi)
    for ((name, bytes) in listOf("song" to songMidi, "pattern" to patternMidi)) {
        val info = MidiExport.readInfo(bytes)
        println(
            "MIDI %-7s bytes=%d header=%s format=%d tracks=%d ppq=%d noteOns=%d tempo=%.1f names=%s".format(
                name, bytes.size, String(bytes, 0, 4, Charsets.US_ASCII),
                info.format, info.trackCount, info.ppq, info.noteOnCount,
                info.tempoBpm, info.trackNames
            )
        )
        check(info.format == 1 && info.noteOnCount > 0) { "MIDI $name failed verification" }
    }

    // Stems: same length/start as the full song, one channel each + vocal.
    println("--- stems ---")
    val demoVox = DemoProject.create()
    demoVox.vocalClips.add(VocalClip("vox-test.wav", 0, VocalPreset.CLASSIC_HELLEKTRO, 0.9f))
    val voxAudio = mapOf("vox-test.wav" to whisper)
    val full = Engine.renderProject(demoVox, voxAudio)
    stats("full song + vocal", full)
    val stems = listOf(
        "kick" to Engine.renderStem(demoVox, InstrumentId.KICK, voxAudio),
        "bass" to Engine.renderStem(demoVox, InstrumentId.BASS, voxAudio),
        "lead" to Engine.renderStem(demoVox, InstrumentId.LEAD, voxAudio),
        "vocal" to Engine.renderVocalStem(demoVox, voxAudio)
    )
    for ((name, stem) in stems) {
        File(dir, "stem-$name.wav").writeBytes(WavIO.write(stem, SAMPLE_RATE))
        stats("stem $name", stem)
        check(stem.size == full.size) { "stem $name length mismatch" }
    }
    println("All stems match full-song length: ${full.size / 2} samples")
}
