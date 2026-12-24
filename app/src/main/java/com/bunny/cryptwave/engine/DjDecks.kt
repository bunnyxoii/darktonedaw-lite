package com.bunny.cryptwave.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * DJ decks (Bunny, Dec 19, StaticBlack DAW only): two digital
 * turntables she can load with stuff made in the DAW — songs,
 * vocals, exports, samples and recordings — then play both,
 * crossfade, cue, scratch, nudge/bend, tempo/pitch, EQ/filter
 * and sync them. Pure engine (no Android): the DJ tab draws it,
 * AudioPlayer mixes it in, and tests render it directly.
 *
 * Honest approximations: tempo is vinyl-style (speed and pitch
 * move together) and the separate Pitch knob is the granular
 * pitch shifter, so it colours the sound; BPM for a plain audio
 * file is estimated from its beat onsets and labelled as an
 * estimate; scratch follows her finger's platter movement.
 * A deck never changes the song, the recording or any file.
 */
enum class DjSourceKind(val label: String) {
    TRACK_PART("Individual track / part"),
    CURRENT_SONG("This song (made in StaticBlack DAW)"),
    SAVED_SONG("Saved song"),
    VOCAL("Vocal / recording"),
    EXPORT("Export"),
    SAMPLE("Sample"),
    CLIP("Clip / loop"),
    RECENT("Recent file you loaded")
}

enum class DjPartKind {
    GRID_ROW, VOCAL_TRACK, VOCAL_BLOCK, AUDIO_CLIP,
    ALL_VOCALS, ALL_CLIPS, SYNTH_SONG
}

/** One individual track/stem/part of the current song. */
data class DjPart(
    val kind: DjPartKind,
    /** Row/track/clip/synth index, -1 for all-vocals/clips. */
    val index: Int = -1,
    val name: String = ""
) {
    val label: String get() = when (kind) {
        DjPartKind.GRID_ROW -> "Grid track: $name"
        DjPartKind.VOCAL_TRACK -> "Vocal track: $name"
        DjPartKind.VOCAL_BLOCK -> "Vocal block: $name"
        DjPartKind.AUDIO_CLIP -> "Audio clip: $name"
        DjPartKind.ALL_VOCALS -> "All vocals together"
        DjPartKind.ALL_CLIPS -> "All audio clips together"
        DjPartKind.SYNTH_SONG -> "Synth part: $name"
    }
}

/** One thing she can put on a deck, before it is decoded. */
data class DjLibraryItem(
    val name: String,
    val kind: DjSourceKind,
    val detail: String = "",
    /** File path, content URI, or "" for the current song. */
    val locator: String = "",
    val bpm: Double? = null,
    val modifiedMs: Long = 0L,
    /** Set when this item is one individual track/part. */
    val part: DjPart? = null
) {
    val pickerLabel: String
        get() = (part?.label ?: "${kind.label}: $name") +
            if (detail.isNotBlank()) " — $detail" else ""
}

object DjLibrary {
    /** Picker order: this song, saved songs, vocals, exports,
     *  samples/clips, recent; newest first inside each kind. */
    fun ordered(items: List<DjLibraryItem>): List<DjLibraryItem> {
        val rank = DjSourceKind.values().withIndex()
            .associate { it.value to it.index }
        return items.sortedWith(
            compareBy<DjLibraryItem> { rank[it.kind] ?: 99 }
                .thenByDescending { it.modifiedMs }
                .thenBy { it.name.lowercase() }
        )
    }

    /** Which kind a file in one of her folders is, by folder. */
    fun kindForFolder(folderName: String, fileName: String): DjSourceKind {
        val lower = fileName.lowercase()
        return when {
            folderName == "projects" || lower.endsWith(".json") ->
                DjSourceKind.SAVED_SONG
            folderName == "vocals" -> DjSourceKind.VOCAL
            folderName == "exports" -> DjSourceKind.EXPORT
            folderName == "samples" -> DjSourceKind.SAMPLE
            folderName == "clips" -> DjSourceKind.CLIP
            else -> DjSourceKind.RECENT
        }
    }

    fun isDeckAudio(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return listOf(".wav", ".mp3", ".m4a", ".aac", ".ogg",
            ".flac").any { lower.endsWith(it) }
    }
}

/** Decoded audio ready for a deck. Never mutated by playback. */
class DjTrack(
    val name: String,
    val kind: DjSourceKind,
    /** Interleaved stereo at [SAMPLE_RATE]. */
    val stereo: FloatArray,
    val bpm: Double? = null,
    val bpmEstimated: Boolean = false,
    val sourceLabel: String = kind.label
) {
    val frames: Int get() = stereo.size / 2
    val durationSec: Double get() = frames.toDouble() / SAMPLE_RATE

    /** Musical key guess ("A minor"), null = no clear key.
     *  Always labelled a guess: it is a chroma estimate. */
    val keyGuess: String? by lazy { DjTracks.estimateKey(stereo) }

    private var cachedPeaks: FloatArray? = null
    /** Waveform overview: [buckets] peak values 0..1. */
    fun peaks(buckets: Int = 120): FloatArray {
        val n = buckets.coerceIn(8, 480)
        cachedPeaks?.let { if (it.size == n) return it }
        val out = FloatArray(n)
        if (frames > 0) {
            val per = maxOf(1, frames / n)
            for (b in 0 until n) {
                var peak = 0f
                val start = b * per
                val end = minOf(frames, start + per)
                var i = start
                while (i < end) {
                    val v = maxOf(abs(stereo[i * 2]),
                        abs(stereo[i * 2 + 1]))
                    if (v.isFinite() && v > peak) peak = v
                    i += maxOf(1, per / 64)
                }
                out[b] = peak.coerceIn(0f, 1f)
            }
        }
        cachedPeaks = out
        return out
    }

    fun describe(): String {
        val mins = (durationSec / 60).toInt()
        val secs = (durationSec % 60).toInt()
        val bpmWords = when {
            bpm == null || !bpm.isFinite() || bpm <= 0.0 ->
                "BPM unknown"
            bpmEstimated -> "about ${bpm.toInt()} BPM (estimated)"
            else -> "${bpm.toInt()} BPM"
        }
        val keyWords = keyGuess?.let { ", key guess $it" } ?: ""
        return "$name — $sourceLabel, $mins:%02d, $bpmWords$keyWords"
            .format(secs)
    }
}

object DjTracks {
    /** A deck holds decoded audio in memory; plain bound. */
    const val MAX_MINUTES = 8.0
    val MAX_FRAMES: Int = (SAMPLE_RATE * 60 * MAX_MINUTES).toInt()

    fun tooLongWords(name: String): String =
        "\"$name\" is longer than ${MAX_MINUTES.toInt()} minutes, " +
            "too long to hold on a deck. Nothing changed."

    private fun checked(track: DjTrack): DjTrack {
        require(track.frames >= 1) {
            "\"${track.name}\" has no sound in it, so it cannot " +
                "go on a deck. Nothing changed."
        }
        require(track.frames <= MAX_FRAMES) {
            tooLongWords(track.name)
        }
        return track
    }

    /** A song made in the DAW, rendered exactly as export hears it. */
    fun fromSong(
        project: Project,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap(),
        bundledSamples: Map<InstrumentId, Pair<FloatArray, Int>> =
            emptyMap(),
        kind: DjSourceKind = DjSourceKind.CURRENT_SONG
    ): DjTrack {
        val rendered = Engine.renderProject(
            project, vocalAudio, clipAudio, sampleAudio, bundledSamples)
        // An empty/silent song on a deck would just play
        // silence and confuse: plain refusal, nothing changed.
        var peak = 0f
        for (v in rendered) {
            val a = if (v.isFinite()) abs(v) else 0f
            if (a > peak) peak = a
        }
        require(peak > 0.0001f) {
            "\"${project.name.ifBlank { "This song" }}\" has " +
                "no sound in it yet, so it cannot go on a deck. " +
                "Put some blocks or vocals in first. " +
                "Nothing changed."
        }
        return checked(DjTrack(
        name = project.name.ifBlank { "Untitled song" },
        kind = kind,
        stereo = rendered,
        bpm = if (project.bpm.isFinite()) {
            project.bpm.coerceIn(30.0, 300.0)
        } else 120.0,
        sourceLabel = kind.label
        ))
    }

    /** A vocal take / recording (mono in the app) on a deck. */
    fun fromVocal(
        name: String, mono: FloatArray,
        kind: DjSourceKind = DjSourceKind.VOCAL
    ): DjTrack {
        val stereo = FloatArray(mono.size * 2)
        for (i in mono.indices) {
            val v = if (mono[i].isFinite()) mono[i] else 0f
            stereo[i * 2] = v; stereo[i * 2 + 1] = v
        }
        return checked(DjTrack(name, kind, stereo,
            sourceLabel = kind.label))
    }

    /** An export / sample / clip / recent audio file, decoded. */
    fun fromStereo(
        name: String, stereo: FloatArray, kind: DjSourceKind,
        estimateBpm: Boolean = true
    ): DjTrack {
        val clean = FloatArray(stereo.size) {
            if (stereo[it].isFinite()) stereo[it] else 0f
        }
        val estimate = if (estimateBpm) estimateBpm(clean) else null
        return checked(DjTrack(
            name, kind, clean,
            bpm = estimate?.first,
            bpmEstimated = estimate != null,
            sourceLabel = kind.label
        ))
    }

    fun fromWavBytes(
        name: String, bytes: ByteArray, kind: DjSourceKind
    ): DjTrack = fromStereo(
        name, AudioTools.decodeWavToStereo48k(bytes), kind)


    /**
     * Every individual track/part of the current song she can
     * put on ONE deck (Bunny, Dec 20 15:33): each grid track
     * row, each vocal track, each vocal block, each audio
     * clip, all-vocals / all-clips stems, and each saved
     * synth part. Names are her names. Loading one never
     * changes the project (rendered from a copy).
     */
    fun partItems(
        project: Project,
        synthSongNames: List<String> = emptyList()
    ): List<DjLibraryItem> {
        val items = mutableListOf<DjLibraryItem>()
        val rowCount = project.patterns.maxOfOrNull {
            it.channels.size
        } ?: 0
        for (index in 0 until rowCount) {
            val channel = project.patterns.firstNotNullOfOrNull {
                it.channels.getOrNull(index)
            } ?: continue
            val notes = project.patterns.sumOf { pattern ->
                pattern.channels.getOrNull(index)?.notes?.size ?: 0
            }
            val name = channel.displayName()
            items.add(DjLibraryItem(
                name = name,
                kind = DjSourceKind.TRACK_PART,
                detail = "row ${index + 1}, $notes note(s) " +
                    "in the song, whole song length",
                bpm = project.bpm,
                part = DjPart(DjPartKind.GRID_ROW, index, name)
            ))
        }

        // Vocal tracks (rows), with their block counts.
        for ((index, row) in project.vocalRows.withIndex()) {
            val blocks = project.vocalClips.count {
                it.trackId == row.id
            }
            items.add(DjLibraryItem(
                name = row.name.ifBlank { "Vocal ${index + 1}" },
                kind = DjSourceKind.TRACK_PART,
                detail = "$blocks vocal block(s), " +
                    "whole song length",
                bpm = project.bpm,
                part = DjPart(DjPartKind.VOCAL_TRACK, index,
                    row.name.ifBlank { "Vocal ${index + 1}" })
            ))
        }

        for ((index, clip) in project.vocalClips.withIndex()) {
            val name = clip.name.ifBlank { clip.fileName }
            items.add(DjLibraryItem(
                name = name,
                kind = DjSourceKind.TRACK_PART,
                detail = "vocal block at bar ${clip.startBar + 1}, " +
                    "in place in the song",
                bpm = project.bpm,
                part = DjPart(DjPartKind.VOCAL_BLOCK, index, name)
            ))
        }
        for ((index, clip) in project.audioClips.withIndex()) {
            items.add(DjLibraryItem(
                name = clip.displayName,
                kind = DjSourceKind.TRACK_PART,
                detail = "audio clip at bar ${clip.startBar + 1}, " +
                    "in place in the song",
                bpm = project.bpm,
                part = DjPart(DjPartKind.AUDIO_CLIP, index,
                    clip.displayName)
            ))
        }
        if (project.vocalClips.isNotEmpty()) {
            items.add(DjLibraryItem(
                name = "All vocals together",
                kind = DjSourceKind.TRACK_PART,
                detail = "every vocal track, whole song length",
                bpm = project.bpm,
                part = DjPart(DjPartKind.ALL_VOCALS, -1,
                    "All vocals together")
            ))
        }
        if (project.audioClips.isNotEmpty()) {
            items.add(DjLibraryItem(
                name = "All audio clips together",
                kind = DjSourceKind.TRACK_PART,
                detail = "every imported clip, whole song length",
                bpm = project.bpm,
                part = DjPart(DjPartKind.ALL_CLIPS, -1,
                    "All audio clips together")
            ))
        }
        for ((index, name) in synthSongNames.withIndex()) {
            items.add(DjLibraryItem(
                name = name,
                kind = DjSourceKind.TRACK_PART,
                detail = "saved synth song/part",
                part = DjPart(DjPartKind.SYNTH_SONG, index, name)
            ))
        }
        return items
    }

    private fun requireAudible(name: String, stereo: FloatArray) {
        var peak = 0f
        for (v in stereo) {
            val a = if (v.isFinite()) abs(v) else 0f
            if (a > peak) peak = a
        }
        require(peak > 0.0001f) {
            "\"$name\" has no sound in it in this song, so " +
                "it cannot go on a deck. Put some notes or a " +
                "recording in that track first, or pick " +
                "another track. Nothing changed."
        }
    }

    /**
     * One individual track/part rendered alone, whole song
     * length and in place (so two decks loaded with two
     * tracks line up). Rendered from a COPY: the project,
     * its mutes/solos and every file are untouched. A silent
     * part is refused plainly.
     */
    fun fromPart(
        project: Project,
        part: DjPart,
        vocalAudio: Map<String, FloatArray> = emptyMap(),
        clipAudio: Map<String, FloatArray> = emptyMap(),
        sampleAudio: Map<String, FloatArray> = emptyMap(),
        bundledSamples: Map<InstrumentId, Pair<FloatArray, Int>> =
            emptyMap()
    ): DjTrack {
        val copy = try {
            ProjectIO.load(ProjectIO.save(project))
        } catch (e: Exception) {
            throw IllegalArgumentException(
                "That track could not be read from this song. " +
                    "Nothing changed.")
        }
        val rendered = when (part.kind) {
            DjPartKind.GRID_ROW -> {
                var found = false
                for (pattern in copy.patterns) {
                    pattern.channels.getOrNull(part.index)?.let {
                        it.mute = false; it.solo = false
                        found = true
                    }
                    for (channel in pattern.channels) {
                        channel.solo = false
                    }
                }
                if (!found) throw IllegalArgumentException(
                    "That grid track is not in this song any " +
                        "more. Nothing changed.")
                Engine.renderStemByIndex(
                    copy, part.index, vocalAudio, clipAudio,
                    sampleAudio, bundledSamples)
            }

            DjPartKind.VOCAL_TRACK -> {
                val row = copy.vocalRows.getOrNull(part.index)
                    ?: throw IllegalArgumentException(
                        "That vocal track is not in this song " +
                            "any more. Nothing changed.")
                row.mute = false; row.solo = false
                Engine.renderVocalRowStem(
                    copy, part.index, vocalAudio)
            }

            DjPartKind.VOCAL_BLOCK -> {
                val clip = copy.vocalClips.getOrNull(part.index)
                    ?: throw IllegalArgumentException(
                        "That vocal block is not in this song " +
                            "any more. Nothing changed.")
                clip.mute = false; clip.solo = false
                copy.vocalClips.retainAll(listOf(clip))
                Engine.renderVocalStem(
                    copy, vocalAudio, clipAudio, sampleAudio)
            }
            DjPartKind.AUDIO_CLIP -> {
                val clip = copy.audioClips.getOrNull(part.index)
                    ?: throw IllegalArgumentException(
                        "That audio clip is not in this song " +
                            "any more. Nothing changed.")
                copy.audioClips.retainAll(listOf(clip))
                Engine.renderClipStem(
                    copy, vocalAudio, clipAudio, sampleAudio)
            }
            DjPartKind.ALL_VOCALS -> Engine.renderVocalStem(
                copy, vocalAudio, clipAudio, sampleAudio)
            DjPartKind.ALL_CLIPS -> Engine.renderClipStem(
                copy, vocalAudio, clipAudio, sampleAudio)
            DjPartKind.SYNTH_SONG -> throw IllegalArgumentException(
                "A synth part loads from the synth list. " +
                    "Nothing changed.")
        }
        requireAudible(part.label, rendered)
        return checked(DjTrack(
            name = part.label,
            kind = DjSourceKind.TRACK_PART,
            stereo = rendered,
            bpm = if (copy.bpm.isFinite()) {
                copy.bpm.coerceIn(30.0, 300.0)
            } else 120.0,
            sourceLabel = "individual track from " +
                copy.name.ifBlank { "this song" }
        ))
    }

    /** One saved synth song/part alone on a deck. */
    fun fromSynthSong(song: SynthSong): DjTrack {
        val rendered = SynthPlayer(SAMPLE_RATE)
            .renderSongOffline(song)
        requireAudible("Synth part: ${song.name}", rendered)
        return checked(DjTrack(
            name = "Synth part: ${song.name}",
            kind = DjSourceKind.TRACK_PART,
            stereo = rendered,
            bpm = if (song.bpm.isFinite()) {
                song.bpm.coerceIn(30.0, 300.0)
            } else null,
            sourceLabel = "saved synth part"
        ))
    }

    /**
     * Beat estimate from onset energy (autocorrelation over
     * 60..180 BPM). Returns BPM to confidence 0..1, or null when
     * there is no clear beat (a plain vocal, silence) — sync
     * then says so plainly instead of guessing.
     */
    fun estimateBpm(stereo: FloatArray): Pair<Double, Double>? {
        val hop = 1024
        val frames = stereo.size / 2
        val hops = frames / hop
        if (hops < 200) return null
        val onset = DoubleArray(hops)
        var prevEnergy = 0.0
        for (h in 0 until hops) {
            var energy = 0.0
            val base = h * hop * 2
            for (i in 0 until hop step 4) {
                val raw = (stereo[base + i * 2] +
                    stereo[base + i * 2 + 1]) * 0.5
                val v = if (raw.isFinite()) raw else 0.0
                energy += v.toDouble() * v
            }
            onset[h] = maxOf(0.0, energy - prevEnergy)
            prevEnergy = energy
        }
        val mean = onset.average()
        if (mean <= 0.0) return null
        for (h in onset.indices) onset[h] -= mean
        val hopsPerSec = SAMPLE_RATE.toDouble() / hop
        val minLag = (hopsPerSec * 60.0 / 180.0).toInt()
        val maxLag = (hopsPerSec * 60.0 / 60.0).toInt()
        var bestLag = -1
        var bestScore = 0.0
        var zeroScore = 0.0
        for (v in onset) zeroScore += v * v
        if (zeroScore <= 0.0) return null
        for (lag in minLag..maxLag) {
            var score = 0.0
            for (h in 0 until hops - lag) score += onset[h] * onset[h + lag]
            // Normalise by pairs compared, or the double-time
            // lag always wins on count alone (80 read as 160).
            val normalised = score / maxOf(1, hops - lag)
            // Prefer the beat itself over its double/half: a small
            // pull toward 120 BPM breaks octave ties musically.
            val bpm = 60.0 * hopsPerSec / lag
            val tieBreak = 1.0 - abs(bpm - 120.0) / 600.0
            if (normalised * tieBreak > bestScore) {
                bestScore = normalised * tieBreak
                bestLag = lag
            }
        }
        if (bestLag <= 0) return null
        var rawBest = 0.0
        for (h in 0 until hops - bestLag) {
            rawBest += onset[h] * onset[h + bestLag]
        }
        val confidence = (rawBest / zeroScore).coerceIn(0.0, 1.0)
        if (!confidence.isFinite() || confidence < 0.12) return null
        val bpm = 60.0 * hopsPerSec / bestLag
        return if (bpm.isFinite()) bpm to confidence else null
    }
    /**
     * Key guess from a chroma profile (FFT windows mapped to
     * pitch classes, Krumhansl major/minor correlation).
     * Returns e.g. "A minor", or null when nothing is clear
     * (drums only, silence, a plain vocal) — never a fake key.
     */
    fun estimateKey(stereo: FloatArray): String? {
        val frames = stereo.size / 2
        if (frames < SAMPLE_RATE * 2) return null
        val size = 4096
        val chroma = DoubleArray(12)
        val re = DoubleArray(size); val im = DoubleArray(size)
        val windows = minOf(40, frames / (SAMPLE_RATE / 2))
        if (windows < 2) return null
        var used = 0
        for (w in 0 until windows) {
            val start = (frames.toLong() * w / windows).toInt()
                .coerceAtMost(frames - size)
            if (start < 0) continue
            var energy = 0.0
            for (i in 0 until size) {
                val mono = (stereo[(start + i) * 2] +
                    stereo[(start + i) * 2 + 1]) * 0.5
                val v = if (mono.isFinite()) mono.toDouble() else 0.0
                val hann = 0.5 - 0.5 * cos(2 * PI * i / (size - 1))
                re[i] = v * hann; im[i] = 0.0
                energy += v * v
            }
            if (energy < 1e-6) continue
            used++
            fft(re, im)
            for (bin in 4 until size / 2) {
                val freq = bin.toDouble() * SAMPLE_RATE / size
                if (freq < 50.0 || freq > 4000.0) continue
                val mag = sqrt(re[bin] * re[bin] + im[bin] * im[bin])
                val midi = 69.0 + 12.0 * log2(freq / 440.0)
                val pc = ((midi.roundToInt() % 12) + 12) % 12
                chroma[pc] += mag
            }
        }
        if (used == 0) return null
        val total = chroma.sum()
        if (total <= 0.0) return null
        val major = doubleArrayOf(6.35,2.23,3.48,2.33,4.38,4.09,
            2.52,5.19,2.39,3.66,2.29,2.88)
        val minor = doubleArrayOf(6.33,2.68,3.52,5.38,2.60,3.53,
            2.54,4.75,3.98,2.69,3.34,3.17)
        fun corr(profile: DoubleArray, root: Int): Double {
            var num = 0.0; var denA = 0.0; var denB = 0.0
            val meanC = chroma.average(); val meanP = profile.average()
            for (i in 0 until 12) {
                val a = chroma[(root + i) % 12] - meanC
                val b = profile[i] - meanP
                num += a * b; denA += a * a; denB += b * b
            }
            return if (denA <= 0 || denB <= 0) 0.0
                else num / sqrt(denA * denB)
        }
        var best = 0.0; var bestName: String? = null
        val names = arrayOf("C","C#","D","D#","E","F","F#","G",
            "G#","A","A#","B")
        for (root in 0 until 12) {
            val maj = corr(major, root)
            if (maj > best) { best = maj; bestName = names[root] + " major" }
            val min = corr(minor, root)
            if (min > best) { best = min; bestName = names[root] + " minor" }
        }
        return if (best >= 0.55) bestName else null
    }

    private fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j or bit
            if (i < j) {
                var t = re[i]; re[i] = re[j]; re[j] = t
                t = im[i]; im[i] = im[j]; im[j] = t
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len
            val wr = cos(ang); val wi = sin(ang)
            var i = 0
            while (i < n) {
                var cwr = 1.0; var cwi = 0.0
                for (k in 0 until len / 2) {
                    val ur = re[i + k]; val ui = im[i + k]
                    val vr = re[i + k + len / 2] * cwr -
                        im[i + k + len / 2] * cwi
                    val vi = re[i + k + len / 2] * cwi +
                        im[i + k + len / 2] * cwr
                    re[i + k] = ur + vr; im[i + k] = ui + vi
                    re[i + k + len / 2] = ur - vr
                    im[i + k + len / 2] = ui - vi
                    val nwr = cwr * wr - cwi * wi
                    cwi = cwr * wi + cwi * wr; cwr = nwr
                }
                i += len
            }
            len = len shl 1
        }
    }
}

enum class DjFx(val label: String) {
    NONE("FX off"), ECHO("Echo"), REVERB("Reverb"),
    FLANGER("Flanger")
}

class DjDeck(val deckName: String) {
    @Volatile var track: DjTrack? = null
        private set
    @Volatile var playing: Boolean = false
        private set
    @Volatile var positionFrames: Double = 0.0
        private set
    @Volatile var cueFrames: Double = 0.0
        private set
    /** Hot cues 1..4 (frames), null = not set yet. */
    private val hotCueFrames = arrayOfNulls<Double>(HOT_CUES)
    @Volatile var loop: Boolean = false
    /** Beat loop region (frames); active only when loopRegionOn. */
    @Volatile var loopInFrames: Double? = null
        private set
    @Volatile var loopOutFrames: Double? = null
        private set
    @Volatile var loopRegionOn: Boolean = false
        private set
    /** Memory cue: a saved place, separate from the main cue. */
    @Volatile var memoryCueFrames: Double? = null
        private set
    /** Snap cues/loops/jumps to the beat grid (BPM known). */
    @Volatile var quantize: Boolean = true
    /** Key lock: tempo moves, pitch stays (granular, colours). */
    @Volatile var keyLock: Boolean = false
    /** Reverse play, like the CDJ reverse switch. */
    @Volatile var reverse: Boolean = false
    /** Channel trim/gain before the fader, 0..2 (1 = unity). */
    @Volatile var trim: Float = 1f
        set(value) { field = finite(value, 1f).coerceIn(0f, 2f) }
    @Volatile var fx: DjFx = DjFx.NONE
    @Volatile var fxAmount: Float = 0.35f
        set(value) { field = finite(value, 0.35f).coerceIn(0f, 1f) }
    /** Echo time in beats (0.25/0.5/0.75/1). */
    @Volatile var fxBeats: Double = 0.75
        set(value) {
            field = if (value.isFinite()) value.coerceIn(0.05, 4.0)
            else 0.75
        }
    // Loop roll (slip): hold rolls a small loop, release lands
    // where the track would have got to anyway.
    @Volatile private var rollStart: Double? = null
    @Volatile private var rollEnd: Double = 0.0
    @Volatile private var slipFrames: Double = 0.0
    val rolling: Boolean get() = rollStart != null
    private var fxTailFrames: Int = 0
    private val echoFx = TempoDelay(SAMPLE_RATE)
    private val reverbFx = SchroederReverb(SAMPLE_RATE)
        .apply { roomSize = 0.8f; damping = 0.4f }
    private val flangerFx = Chorus(SAMPLE_RATE).apply {
        rateHz = 0.25; depthMs = 3.0; baseMs = 4.0
    }
    private var fxSend = FloatArray(0)
    private var fxWet = FloatArray(0)

    @Volatile var volume: Float = 0.9f
        set(value) { field = finite(value, 0.9f).coerceIn(0f, 1.25f) }
    /** Vinyl tempo: speed + pitch together, percent. */
    @Volatile var tempoPercent: Double = 0.0
        set(value) {
            field = if (value.isFinite()) value.coerceIn(-50.0, 50.0)
            else 0.0
        }
    /** Extra pitch shift (granular), semitones, tempo unchanged. */
    @Volatile var pitchSemitones: Double = 0.0
        set(value) {
            field = if (value.isFinite()) value.coerceIn(-12.0, 12.0)
            else 0.0
            pitchL.semitones = field
            pitchR.semitones = field
        }
    @Volatile var eqLowDb: Float = 0f
        set(value) { field = finite(value, 0f).coerceIn(-24f, 12f); eqDirty = true }
    @Volatile var eqMidDb: Float = 0f
        set(value) { field = finite(value, 0f).coerceIn(-24f, 12f); eqDirty = true }
    @Volatile var eqHighDb: Float = 0f
        set(value) { field = finite(value, 0f).coerceIn(-24f, 12f); eqDirty = true }
    /** -1 = lowpass closed, 0 = open, +1 = highpass closed. */
    @Volatile var filter: Float = 0f
        set(value) { field = finite(value, 0f).coerceIn(-1f, 1f); eqDirty = true }

    private fun finite(v: Float, fallback: Float): Float =
        if (v.isFinite()) v else fallback

    val rate: Double get() = 1.0 + tempoPercent / 100.0
    val effectiveBpm: Double?
        get() = track?.bpm?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { it * rate }?.takeIf { it.isFinite() }
    val positionSec: Double get() = positionFrames / SAMPLE_RATE
    val durationSec: Double get() = track?.durationSec ?: 0.0
    val progress: Double
        get() {
            val frames = track?.frames ?: return 0.0
            return if (frames <= 0) 0.0
            else (positionFrames / frames).coerceIn(0.0, 1.0)
        }
    /** Frames in one beat at the track's own BPM, or null. */
    val beatFrames: Double?
        get() = track?.bpm?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { SAMPLE_RATE * 60.0 / it }
    /** Which beat she is on (0-based from track start). */
    val currentBeat: Double?
        get() = beatFrames?.let { positionFrames / it }
    val remainingSec: Double
        get() = maxOf(0.0, durationSec - positionSec)
    /** Snap a frame position to the beat grid when quantize. */
    fun quantized(frames: Double): Double {
        val beat = beatFrames ?: return frames
        if (!quantize || beat <= 0.0) return frames
        return kotlin.math.round(frames / beat) * beat
    }
    fun loopBeatsNow(): Double? {
        val beat = beatFrames ?: return null
        val i = loopInFrames ?: return null
        val o = loopOutFrames ?: return null
        return (o - i) / beat
    }

    /** Platter angle for the turntable drawing, radians. */
    val platterAngle: Double
        get() = positionFrames / SAMPLE_RATE * 2.0 * PI * (33.333 / 60.0)

    private val pitchL = PitchShifter(0.0)
    private val pitchR = PitchShifter(0.0)
    private val lowL = Biquad(); private val lowR = Biquad()
    private val midL = Biquad(); private val midR = Biquad()
    private val highL = Biquad(); private val highR = Biquad()
    private val filterL = Biquad(); private val filterR = Biquad()
    @Volatile private var eqDirty = true
    private var smoothedGain = 0f

    /** Held bend (nudge buttons): temporary rate multiplier. */
    @Volatile var bendFactor: Double = 1.0
        set(value) {
            field = if (value.isFinite()) value.coerceIn(0.5, 1.5)
            else 1.0
        }
    /** While scratching: frames moved per output frame (signed). */
    @Volatile var scratchVelocity: Double? = null
        set(value) {
            // Scratching an empty platter does nothing: it must
            // not make the deck "playing" or record silence.
            field = if (track == null) null else value?.let {
                if (it.isFinite()) it.coerceIn(-8.0, 8.0) else 0.0
            }
        }
    val scratching: Boolean
        get() = scratchVelocity != null && track != null

    companion object { const val HOT_CUES = 4 }

    fun load(newTrack: DjTrack) {
        track = newTrack
        playing = false
        positionFrames = 0.0
        cueFrames = 0.0
        // A new record does not inherit the last one's loop:
        // it would never end and she did not ask for that.
        loop = false
        loopInFrames = null; loopOutFrames = null
        loopRegionOn = false; memoryCueFrames = null
        rollStart = null; reverse = false
        scratchVelocity = null
        bendFactor = 1.0
        clearHotCues()
        resetDsp()
    }

    fun eject() {
        track = null
        playing = false
        positionFrames = 0.0
        cueFrames = 0.0
        loop = false
        loopInFrames = null; loopOutFrames = null
        loopRegionOn = false; memoryCueFrames = null
        rollStart = null; reverse = false
        scratchVelocity = null
        bendFactor = 1.0
        clearHotCues()
        resetDsp()
    }

    private fun resetDsp() {
        pitchL.reset(); pitchR.reset()
        listOf(lowL, lowR, midL, midR, highL, highR, filterL, filterR)
            .forEach { it.reset() }
        eqDirty = true
        smoothedGain = 0f
        echoFx.reset(); reverbFx.reset(); flangerFx.reset()
        fxTailFrames = 0
    }

    fun play(): Boolean {
        if (track == null) return false
        if (positionFrames >= (track?.frames ?: 0) - 1) {
            positionFrames = cueFrames
        }
        playing = true
        return true
    }

    fun pause() { playing = false }

    fun togglePlay(): Boolean =
        if (playing) { pause(); true } else play()

    /** Stop = pause and back to the cue point. */
    fun stop() {
        playing = false
        // Exit/stop must end a held scratch or bend too, or the
        // deck keeps sounding/moving after she leaves the tab.
        scratchVelocity = null
        rollStart = null
        bendFactor = 1.0
        positionFrames = cueFrames
        resetDsp()
    }

    fun setCueHere() {
        val frames = track?.frames ?: 0
        // A cue on the very last frame can never play (and a
        // loop there spins silent forever): cue from the top.
        cueFrames = if (frames > 1 && positionFrames >= frames - 1) 0.0
            else positionFrames.coerceAtLeast(0.0) // cue exact; quantize is for loops/jumps
    }

    /** Cue button: playing -> back to cue and pause; paused -> play from cue. */
    fun cueButton(): Boolean {
        if (track == null) return false
        return if (playing) {
            positionFrames = cueFrames
            playing = false
            resetDsp()
            true
        } else {
            positionFrames = cueFrames
            play()
        }
    }

    fun hotCue(index: Int): Double? =
        hotCueFrames.getOrNull(index)

    fun clearHotCues() {
        for (i in hotCueFrames.indices) hotCueFrames[i] = null
    }

    /** Long-press a hot cue button: clear just that one. */
    fun clearHotCue(index: Int): String {
        if (index !in hotCueFrames.indices) {
            return "There are $HOT_CUES hot cues. Nothing changed."
        }
        if (hotCueFrames[index] == null) {
            return "$deckName hot cue ${index + 1} is already " +
                "empty. Tap it to set it here."
        }
        hotCueFrames[index] = null
        return "$deckName hot cue ${index + 1} cleared. " +
            "Tap it to set a new one here."
    }

    /** Set hot cue [index] (0-based) where the deck is now. */
    fun setHotCue(index: Int): String {
        if (index !in hotCueFrames.indices) {
            return "There are $HOT_CUES hot cues. Nothing changed."
        }
        if (track == null) {
            return "$deckName is empty. Load a track first, " +
                "then set hot cues. Nothing changed."
        }
        val frames = track?.frames ?: 0
        hotCueFrames[index] =
            if (frames > 1 && positionFrames >= frames - 1) 0.0
            else positionFrames.coerceAtLeast(0.0)
        return "$deckName hot cue ${index + 1} set at " +
            "${(hotCueFrames[index]!! / SAMPLE_RATE).toInt()}s. " +
            "Tap it to jump there and play; hold it to clear it."
    }

    /**
     * Hot cue button: empty -> set it here; set -> jump there
     * and play (the DJ way). Plain words either way.
     */
    fun hotCueButton(index: Int): String {
        if (index !in hotCueFrames.indices) {
            return "There are $HOT_CUES hot cues. Nothing changed."
        }
        val at = hotCueFrames[index]
            ?: return setHotCue(index)
        if (track == null) {
            return "$deckName is empty. Load a track first. " +
                "Nothing changed."
        }
        positionFrames = at
        resetDsp()
        play()
        return "$deckName jumped to hot cue ${index + 1} " +
            "(${(at / SAMPLE_RATE).toInt()}s) and is playing."
    }

    fun seekFraction(fraction: Double) {
        val frames = track?.frames ?: return
        if (!fraction.isFinite()) return
        positionFrames = (fraction.coerceIn(0.0, 1.0) * frames)
            .coerceIn(0.0, maxOf(0.0, frames - 1.0))
    }

    fun seekSeconds(seconds: Double) {
        if (!seconds.isFinite()) return
        seekFraction(
            if (durationSec > 0) seconds / durationSec else 0.0)
    }

    /** Jump by seconds (nudge / skip buttons), clamped. */
    fun nudgeSeconds(seconds: Double) {
        if (!seconds.isFinite()) return
        val frames = track?.frames ?: return
        positionFrames = (positionFrames + seconds * SAMPLE_RATE)
            .coerceIn(0.0, maxOf(0.0, frames - 1.0))
    }

    /** Memory cue: save this place / call it back and play. */
    fun saveMemoryCue(): String {
        if (track == null) return "$deckName is empty. " +
            "Load a track first. Nothing changed."
        memoryCueFrames = positionFrames
            .coerceAtLeast(0.0)
        return "$deckName memory cue saved at " +
            "${(memoryCueFrames!! / SAMPLE_RATE).toInt()}s. " +
            "Tap Memory Cue to jump back there."
    }

    fun callMemoryCue(): String {
        val at = memoryCueFrames ?: return saveMemoryCue()
        if (track == null) return "$deckName is empty. " +
            "Nothing changed."
        positionFrames = at; resetDsp(); play()
        return "$deckName jumped to its memory cue " +
            "(${(at / SAMPLE_RATE).toInt()}s) and is playing."
    }

    private fun noBeatWords(what: String): String =
        "$what needs a BPM on $deckName. Load a song (its BPM " +
            "is known) or a track with a clear beat. " +
            "Nothing changed."

    /** Beat jump: skip forwards/backwards by whole beats. */
    fun beatJump(beats: Double): String {
        if (track == null) return "$deckName is empty. " +
            "Load a track first. Nothing changed."
        val beat = beatFrames ?: return noBeatWords("Beat jump")
        if (!beats.isFinite() || beats == 0.0) {
            return "Beat jump needs a number of beats. " +
                "Nothing changed."
        }
        val frames = track?.frames ?: 0
        positionFrames = quantized(positionFrames + beats * beat)
            .coerceIn(0.0, maxOf(0.0, frames - 1.0))
        return "$deckName jumped ${if (beats > 0) "forward" else "back"} " +
            "${abs(beats).toInt()} beat(s), now at " +
            "${positionSec.toInt()}s."
    }

    /** Auto beat loop of [beats] beats from here. */
    fun loopBeats(beats: Double): String {
        if (track == null) return "$deckName is empty. " +
            "Load a track first. Nothing changed."
        val beat = beatFrames ?: return noBeatWords("Beat loop")
        if (!beats.isFinite() || beats <= 0.0) {
            return "A loop needs a positive number of beats. " +
                "Nothing changed."
        }
        val frames = (track?.frames ?: 0).toDouble()
        var start = quantized(positionFrames)
        if (start + beats * beat >= frames) {
            start = maxOf(0.0, frames - beats * beat - 1.0)
        }
        loopInFrames = start
        loopOutFrames = minOf(frames - 1.0, start + beats * beat)
        if (loopOutFrames!! <= loopInFrames!!) {
            loopRegionOn = false
            return "That loop does not fit in this track. " +
                "Nothing changed."
        }
        loopRegionOn = true
        positionFrames = start
        return "$deckName looping ${beats.toInt()} beat(s) " +
            "from ${positionSec.toInt()}s. Tap Exit Loop to " +
            "play on, Reloop to come back."
    }

    fun loopInHere(): String {
        if (track == null) return "$deckName is empty. " +
            "Nothing changed."
        loopInFrames = quantized(positionFrames)
            .coerceAtLeast(0.0)
        val out = loopOutFrames
        loopRegionOn = out != null && out > loopInFrames!!
        return "$deckName loop-in set at ${positionSec.toInt()}s." +
            if (loopRegionOn) " Looping." else
                " Now tap Loop Out where it should repeat."
    }

    fun loopOutHere(): String {
        if (track == null) return "$deckName is empty. " +
            "Nothing changed."
        val here = quantized(positionFrames)
        val start = loopInFrames
        if (start == null || here <= start) {
            return "Set Loop In first, play a bit, then tap " +
                "Loop Out after it. Nothing changed."
        }
        loopOutFrames = here
        loopRegionOn = true
        return "$deckName looping from " +
            "${(start / SAMPLE_RATE).toInt()}s to " +
            "${positionSec.toInt()}s."
    }

    fun exitLoop(): String {
        if (!loopRegionOn && !loop) {
            return "$deckName is not looping. Nothing changed."
        }
        loopRegionOn = false; loop = false
        return "$deckName loop off — playing on. Reloop " +
            "brings the loop back."
    }

    fun reloop(): String {
        val start = loopInFrames; val end = loopOutFrames
        if (track == null || start == null || end == null ||
            end <= start) {
            return "No loop saved on $deckName yet. Tap a " +
                "beat loop (1/2/4/8) first. Nothing changed."
        }
        loopRegionOn = true
        positionFrames = start
        play()
        return "$deckName back in its loop at " +
            "${(start / SAMPLE_RATE).toInt()}s."
    }

    /** Halve (0.5) or double (2.0) the loop, same start. */
    fun resizeLoop(factor: Double): String {
        val start = loopInFrames; val end = loopOutFrames
        if (start == null || end == null || end <= start ||
            !factor.isFinite() || factor <= 0.0) {
            return "No loop to resize on $deckName. " +
                "Nothing changed."
        }
        val frames = (track?.frames ?: 0).toDouble()
        val newEnd = start + (end - start) * factor
        if (newEnd >= frames || newEnd - start < 256.0) {
            return "That loop size does not fit here. " +
                "Nothing changed."
        }
        loopOutFrames = newEnd
        loopRegionOn = true
        if (positionFrames >= newEnd) positionFrames = start
        val beats = loopBeatsNow()
        return "$deckName loop now " +
            (if (beats != null) "${if (beats == beats.toLong().toDouble()) beats.toLong().toString() else "%.2g".format(beats)} beat(s)."
             else "${((newEnd - start) / SAMPLE_RATE)}s.")
    }

    /** Move the whole loop by beats, keeping its size. */
    fun moveLoop(beats: Double): String {
        val start = loopInFrames; val end = loopOutFrames
        val beat = beatFrames ?: return noBeatWords("Loop move")
        if (start == null || end == null || !beats.isFinite()) {
            return "No loop to move on $deckName. " +
                "Nothing changed."
        }
        val frames = (track?.frames ?: 0).toDouble()
        val size = end - start
        val newStart = (start + beats * beat)
            .coerceIn(0.0, maxOf(0.0, frames - size - 1.0))
        loopInFrames = newStart
        loopOutFrames = newStart + size
        positionFrames = newStart
        loopRegionOn = true
        return "$deckName loop moved to " +
            "${(newStart / SAMPLE_RATE).toInt()}s."
    }

    /** Hold: loop roll. Release: land where it would be. */
    fun startRoll(beats: Double): String {
        if (track == null) return "$deckName is empty. " +
            "Nothing changed."
        val beat = beatFrames ?: return noBeatWords("Loop roll")
        val start = quantized(positionFrames)
        rollStart = start
        rollEnd = start + beats.coerceIn(0.25, 8.0) * beat
        slipFrames = positionFrames
        positionFrames = start
        return "$deckName rolling ${beats} beat(s) — let go " +
            "and it lands where the track would have got to."
    }

    fun endRoll(): String {
        if (rollStart == null) return "$deckName is not rolling."
        rollStart = null
        val frames = (track?.frames ?: 0).toDouble()
        positionFrames = slipFrames
            .coerceIn(0.0, maxOf(0.0, frames - 1.0))
        return "$deckName roll done, playing on at " +
            "${positionSec.toInt()}s."
    }

    /**
     * Sync this deck's tempo to the other deck. Plain result
     * words; nothing moves when either BPM is unknown.
     */
    fun syncTo(other: DjDeck): String {
        val mine = track?.bpm
        val theirs = other.effectiveBpm
        if (mine == null || theirs == null ||
            !mine.isFinite() || !theirs.isFinite() ||
            mine <= 0.0 || theirs <= 0.0) {
            return "Sync needs a BPM on both decks. Load a song " +
                "(its BPM is known) or a track with a clear beat. " +
                "Nothing changed."
        }
        val wanted = (theirs / mine - 1.0) * 100.0
        tempoPercent = wanted
        // Phase align too (quantize on): shift to the nearest
        // beat so the two grids land together, not just the BPM.
        if (quantize) {
            val beat = beatFrames
            val otherBeat = other.beatFrames
            if (beat != null && otherBeat != null &&
                playing && other.playing) {
                val myPhase = positionFrames % beat
                val theirPhase =
                    (other.positionFrames % otherBeat) /
                        otherBeat * beat
                var shift = theirPhase - myPhase
                if (shift > beat / 2) shift -= beat
                if (shift < -beat / 2) shift += beat
                val frames = (track?.frames ?: 0).toDouble()
                positionFrames = (positionFrames + shift)
                    .coerceIn(0.0, maxOf(0.0, frames - 1.0))
            }
        }
        val estimateWords = if (
            track?.bpmEstimated == true ||
            other.track?.bpmEstimated == true
        ) " (a BPM here is estimated, so listen and nudge " +
            "if it drifts)" else ""
        return if (abs(wanted) > 50.0) {
            "$deckName tempo moved as far as it goes " +
                "(${tempoPercent.toInt()}%) toward " +
                "${theirs.toInt()} BPM — the tracks are too far " +
                "apart to match fully.$estimateWords"
        } else {
            "$deckName synced to ${theirs.toInt()} BPM " +
                "(tempo ${"%+.1f".format(tempoPercent)}%)." +
                estimateWords
        }
    }

    private fun refreshEq() {
        if (!eqDirty) return
        eqDirty = false
        lowL.setLowShelf(200.0, eqLowDb.toDouble())
        lowR.setLowShelf(200.0, eqLowDb.toDouble())
        midL.setPeaking(1000.0, 0.8, eqMidDb.toDouble())
        midR.setPeaking(1000.0, 0.8, eqMidDb.toDouble())
        highL.setHighShelf(6000.0, eqHighDb.toDouble())
        highR.setHighShelf(6000.0, eqHighDb.toDouble())
        when {
            filter < -0.01f -> {
                // 18 kHz open -> 180 Hz closed, exponential.
                val freq = 18000.0 * (180.0 / 18000.0).pow(-filter.toDouble())
                filterL.setLowpass(freq, 0.9)
                filterR.setLowpass(freq, 0.9)
            }
            filter > 0.01f -> {
                val freq = 20.0 * (8000.0 / 20.0).pow(filter.toDouble())
                filterL.setHighpass(freq, 0.9)
                filterR.setHighpass(freq, 0.9)
            }
            else -> {
                filterL.setLowpass(19000.0, 0.707)
                filterR.setLowpass(19000.0, 0.707)
            }
        }
    }

    /**
     * Add this deck into interleaved stereo [out] at [gain].
     * Silent (and position held) when paused/empty, unless she
     * is scratching the platter — then her hand moves it.
     */
    fun renderInto(out: FloatArray, framesIn: Int, gain: Float) {
        val current = track ?: return
        val frames = framesIn.coerceIn(0, out.size / 2)
        val scratch = scratchVelocity
        val fxOn = fx != DjFx.NONE && fxAmount > 0.001f
        if (!playing && scratch == null && fxTailFrames <= 0) {
            smoothedGain = 0f
            return
        }
        refreshEq()
        val safeGain = if (gain.isFinite()) gain.coerceIn(0f, 2f) else 0f
        val targetGain = volume * trim * safeGain
        if (!smoothedGain.isFinite()) smoothedGain = 0f
        // Key lock cancels the vinyl pitch change; the Pitch /
        // key-shift knob still adds on top.
        val keyLockShift = if (keyLock && rate > 0.0) {
            -12.0 * log2(rate)
        } else 0.0
        val totalPitch = (pitchSemitones + keyLockShift)
            .coerceIn(-24.0, 24.0)
        pitchL.semitones = totalPitch
        pitchR.semitones = totalPitch
        val usePitch = abs(totalPitch) > 0.01
        if (fxOn) {
            if (fxSend.size < frames * 2) {
                fxSend = FloatArray(frames * 2)
                fxWet = FloatArray(frames * 2)
            }
            fxSend.fill(0f, 0, frames * 2)
            fxWet.fill(0f, 0, frames * 2)
            echoFx.bpm = effectiveBpm ?: track?.bpm ?: 120.0
            echoFx.beats = fxBeats
            echoFx.feedback = 0.25f + fxAmount * 0.45f
        }
        val sounding = playing || scratch != null
        for (i in 0 until frames) {
            // Short gain ramp: crossfader/volume moves don't click.
            smoothedGain += (targetGain - smoothedGain) * 0.01f
            if (!smoothedGain.isFinite()) smoothedGain = targetGain
            var left = 0f
            var right = 0f
            if (sounding) {
                val pos = positionFrames
                if (pos >= 0.0 && pos < current.frames - 1) {
                    val index = pos.toInt()
                    val frac = (pos - index).toFloat()
                    val base = index * 2
                    left = current.stereo[base] * (1f - frac) +
                        current.stereo[base + 2] * frac
                    right = current.stereo[base + 1] * (1f - frac) +
                        current.stereo[base + 3] * frac
                    if (!left.isFinite()) left = 0f
                    if (!right.isFinite()) right = 0f
                }
                if (usePitch) {
                    left = pitchL.process(left)
                    right = pitchR.process(right)
                }
                left = highL.process(midL.process(lowL.process(left)))
                right = highR.process(midR.process(lowR.process(right)))
                left = filterL.process(left)
                right = filterR.process(right)
                left *= smoothedGain
                right *= smoothedGain
            }
            out[i * 2] += left
            out[i * 2 + 1] += right
            if (fxOn) {
                fxSend[i * 2] = left
                fxSend[i * 2 + 1] = right
            }
            if (!sounding) {
                if (fxTailFrames > 0) fxTailFrames--
                continue
            }
            val step = scratch ?:
                (rate * bendFactor * if (reverse) -1.0 else 1.0)
            positionFrames += step
            if (rollStart != null) {
                slipFrames += step
                if (positionFrames >= rollEnd) {
                    positionFrames = rollStart!! +
                        (positionFrames - rollEnd)
                }
                if (positionFrames < rollStart!!) {
                    positionFrames = rollStart!!
                }
            } else if (loopRegionOn && scratch == null) {
                val start = loopInFrames ?: 0.0
                val end = loopOutFrames ?: current.frames.toDouble()
                if (positionFrames >= end) {
                    positionFrames = start +
                        (positionFrames - end) % maxOf(1.0, end - start)
                }
                if (positionFrames < start && reverse) {
                    positionFrames = end - (start - positionFrames)
                }
            }
            if (positionFrames >= current.frames - 1) {
                if (loop && scratch == null && !loopRegionOn) {
                    positionFrames =
                        if (cueFrames >= current.frames - 1) 0.0
                        else cueFrames
                } else if (scratch == null) {
                    positionFrames =
                        maxOf(0.0, current.frames - 1.0)
                    playing = false
                    if (fxOn) fxTailFrames = SAMPLE_RATE * 2
                } else {
                    positionFrames =
                        maxOf(0.0, current.frames - 1.0)
                }
            }
            if (positionFrames < 0.0) {
                positionFrames = 0.0
                if (reverse && scratch == null) {
                    playing = false
                    if (fxOn) fxTailFrames = SAMPLE_RATE * 2
                }
            }
        }
        if (fxOn) {
            // Existing studio effects as the deck FX send:
            // echo = tempo delay, reverb = Schroeder,
            // flanger = modulated chorus at flanger settings.
            val wet = fxAmount * 0.55f
            when (fx) {
                DjFx.ECHO -> echoFx.processSend(
                    fxSend, fxWet, 0, frames, wet)
                DjFx.REVERB -> reverbFx.processSend(
                    fxSend, fxWet, 0, frames, wet * 1.6f)
                DjFx.FLANGER -> flangerFx.processSend(
                    fxSend, fxWet, 0, frames, wet)
                DjFx.NONE -> Unit
            }
            // Dry ducks as FX rises (real send behaviour):
            // dry + full wet was ~2x per deck and squashed
            // into the limiter — the distorted decks.
            val dryGain = 1f - fxAmount * 0.45f
            for (i in 0 until frames * 2) {
                val v = fxWet[i]
                out[i] = out[i] * dryGain +
                    if (v.isFinite()) v else 0f
            }
            if (!playing && scratch == null && fxTailFrames <= 0) {
                fxTailFrames = 0
            } else if (playing || scratch != null) {
                fxTailFrames = SAMPLE_RATE * 2
            }
        }
    }
}

/** One sampler pad: a clip/sample she can fire over the mix. */
class DjSamplerPad(val padName: String) {
    @Volatile var track: DjTrack? = null
        private set
    @Volatile var playing: Boolean = false
        private set
    @Volatile private var pos: Double = 0.0
    fun load(newTrack: DjTrack) {
        track = newTrack; playing = false; pos = 0.0
    }
    fun eject() { track = null; playing = false; pos = 0.0 }
    /** Tap: empty = plain words; loaded = play from top;
     *  playing = stop. Returns plain words. */
    fun tap(): String {
        val current = track ?: return "$padName is empty. " +
            "Hold it to load a clip or sample onto it."
        return if (playing) {
            playing = false; pos = 0.0
            "$padName stopped."
        } else {
            pos = 0.0; playing = true
            "$padName playing \"${current.name}\". Tap again to stop."
        }
    }
    fun stop() { playing = false; pos = 0.0 }
    fun renderInto(out: FloatArray, frames: Int, gain: Float) {
        val current = track ?: return
        if (!playing) return
        val safe = if (gain.isFinite()) gain.coerceIn(0f, 2f) else 0f
        for (i in 0 until frames) {
            val index = pos.toInt()
            if (index >= current.frames) { playing = false; pos = 0.0; break }
            val l = current.stereo[index * 2]
            val r = current.stereo[index * 2 + 1]
            out[i * 2] += (if (l.isFinite()) l else 0f) * safe
            out[i * 2 + 1] += (if (r.isFinite()) r else 0f) * safe
            pos += 1.0
        }
    }
}

/** Two decks + crossfader + master. The whole DJ mixer. */
class DjMixer {
    val deckA = DjDeck("Deck A")
    val deckB = DjDeck("Deck B")
    /** -1 = all A, 0 = both, +1 = all B (equal-power). */
    @Volatile var crossfader: Float = 0f
        set(value) {
            field = if (value.isFinite()) value.coerceIn(-1f, 1f)
            else 0f
        }
    @Volatile var masterVolume: Float = 0.9f
        set(value) {
            field = if (value.isFinite()) value.coerceIn(0f, 1.25f)
            else 0.9f
        }
    /** Crossfader curve: 0 = smooth blend, 1 = sharp cut. */
    @Volatile var crossfaderCurve: Float = 0f
        set(value) {
            field = if (value.isFinite()) value.coerceIn(0f, 1f)
            else 0f
        }
    /**
     * Headphone/preview cue, honest on a phone: one output, so
     * preview solos that deck to the output (crossfader and
     * sampler muted) and is labelled that way. Null = normal mix.
     */
    @Volatile var previewDeck: DjDeck? = null
    val samplerPads: List<DjSamplerPad> =
        (1..4).map { DjSamplerPad("Sampler pad $it") }
    @Volatile var samplerVolume: Float = 0.9f
        set(value) {
            field = if (value.isFinite()) value.coerceIn(0f, 1.25f)
            else 0.9f
        }

    fun togglePreview(deck: DjDeck): String {
        return if (previewDeck === deck) {
            previewDeck = null
            "Preview off — back to the normal mix " +
                "(crossfader works again)."
        } else {
            previewDeck = deck
            "Previewing ${deck.deckName} only. A phone has " +
                "one output, so this solos ${deck.deckName} " +
                "to the speaker/headphones and mutes the " +
                "crossfader mix until you tap Preview off."
        }
    }

    fun crossfadeGains(): Pair<Float, Float> {
        val angle = (crossfader + 1f) * (PI / 4).toFloat()
        val smoothA = cos(angle.toDouble()).toFloat()
        val smoothB = sin(angle.toDouble()).toFloat()
        if (crossfaderCurve <= 0.001f) return smoothA to smoothB
        // Sharp cut: each side stays near full until the
        // fader is almost across, then drops fast.
        val x = crossfader
        val sharpA = ((1f - x) / 2f).coerceIn(0f, 1f)
            .let { if (x < 0.85f) 1f else it / 0.075f }
            .coerceIn(0f, 1f)
        val sharpB = ((1f + x) / 2f).coerceIn(0f, 1f)
            .let { if (x > -0.85f) 1f else it / 0.075f }
            .coerceIn(0f, 1f)
        val c = crossfaderCurve
        return (smoothA * (1f - c) + sharpA * c) to
            (smoothB * (1f - c) + sharpB * c)
    }

    val anyPlaying: Boolean
        get() = (deckA.track != null &&
                (deckA.playing || deckA.scratching)) ||
            (deckB.track != null &&
                (deckB.playing || deckB.scratching)) ||
            samplerPads.any { it.playing }

    /** Add the DJ mix into [out] (AudioPlayer's block). */
    fun renderInto(out: FloatArray, frames: Int) {
        val preview = previewDeck
        if (preview != null) {
            preview.renderInto(out, frames, masterVolume)
            return
        }
        if (!anyPlaying) return
        val (gainA, gainB) = crossfadeGains()
        deckA.renderInto(out, frames, gainA * masterVolume)
        deckB.renderInto(out, frames, gainB * masterVolume)
        for (pad in samplerPads) {
            pad.renderInto(out, frames, samplerVolume * masterVolume)
        }
    }

    /**
     * Fresh stereo block of ONLY the decks (no song, no synth):
     * AudioPlayer adds this to the output and, for Record DJ
     * Mix, captures exactly this block — so a DJ recording can
     * never leak the project, and the whole-mix recording
     * (captured before the decks are added) never leaks decks.
     * Finite samples, unclamped like the rest of the mix bus;
     * the output stage clamps what she hears.
     */
    fun renderDeckBlock(framesIn: Int): FloatArray {
        val frames = framesIn.coerceIn(0, SAMPLE_RATE * 60)
        if (frames <= 0) return FloatArray(0)
        val out = FloatArray(frames * 2)
        renderInto(out, frames)
        OutputStage.softLimitInPlace(out)
        return out
    }

    /** Fresh stereo block of just the DJ mix (tests / preview). */
    fun renderBlock(framesIn: Int): FloatArray {
        // Bounded: a nonsense count must not allocate gigabytes.
        val frames = framesIn.coerceIn(0, SAMPLE_RATE * 60)
        if (frames <= 0) return FloatArray(0)
        val out = FloatArray(frames * 2)
        renderInto(out, frames)
        OutputStage.softLimitInPlace(out)
        return out
    }

    fun stopBoth() {
        deckA.stop(); deckB.stop()
        samplerPads.forEach { it.stop() }
        previewDeck = null
    }

    companion object {
        /** Every DJ control, pinned so none quietly drops off. */
        val CONTROLS: List<String> = listOf(
            "exitDj", "loadDeckA", "loadDeckB", "ejectA", "ejectB",
            "playPauseA", "playPauseB", "cueA", "cueB",
            "setCueA", "setCueB", "stopA", "stopB",
            "tempoA", "tempoB", "pitchA", "pitchB",
            "syncA", "syncB", "nudgeBackA", "nudgeForwardA",
            "nudgeBackB", "nudgeForwardB",
            "bendSlowA", "bendFastA", "bendSlowB", "bendFastB",
            "scratchPlatterA", "scratchPlatterB",
            "volumeA", "volumeB",
            "eqLowA", "eqMidA", "eqHighA",
            "eqLowB", "eqMidB", "eqHighB",
            "filterA", "filterB", "loopA", "loopB",
            "seekA", "seekB", "crossfader", "masterVolume",
            "hotCueA1", "hotCueA2", "hotCueA3", "hotCueA4",
            "hotCueB1", "hotCueB2", "hotCueB3", "hotCueB4",
            "stopBoth", "recordDjMix",
            "browseCategoriesA", "browseCategoriesB",
            "loadPartA", "loadPartB", "saveDeckA", "saveDeckB",
            "filePickerA", "filePickerB", "waveformA", "waveformB",
            "trimA", "trimB", "keyLockA", "keyLockB",
            "quantizeA", "quantizeB", "reverseA", "reverseB",
            "previewA", "previewB", "memoryCueSaveA",
            "memoryCueCallA", "memoryCueSaveB", "memoryCueCallB",
            "beatJumpBackA", "beatJumpForwardA",
            "beatJumpBackB", "beatJumpForwardB",
            "loopInA", "loopOutA", "loopExitA", "reloopA",
            "loop1A", "loop2A", "loop4A", "loop8A",
            "loopInB", "loopOutB", "loopExitB", "reloopB",
            "loop1B", "loop2B", "loop4B", "loop8B",
            "loopHalveA", "loopDoubleA", "loopMoveA",
            "loopHalveB", "loopDoubleB", "loopMoveB",
            "loopRollA", "loopRollB",
            "fxTypeA", "fxAmountA", "fxBeatsA",
            "fxTypeB", "fxAmountB", "fxBeatsB",
            "crossfaderCurve", "samplerPad1", "samplerPad2",
            "samplerPad3", "samplerPad4", "samplerVolume"
        )

        /** RMS of a rendered block, for meters/tests. */
        fun rms(audio: FloatArray): Double {
            if (audio.isEmpty()) return 0.0
            var sum = 0.0
            for (v in audio) if (v.isFinite()) sum += v.toDouble() * v
            return sqrt(sum / audio.size)
        }
    }
}
