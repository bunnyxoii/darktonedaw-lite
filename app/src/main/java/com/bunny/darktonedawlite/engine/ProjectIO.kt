package com.bunny.darktonedawlite.engine

/**
 * Project save/load as JSON (hand-written, no dependencies) and 16-bit PCM
 * WAV read/write. Vocal clips are referenced by file name only; the audio
 * files themselves live next to the project.
 */
object ProjectIO {

    fun save(project: Project): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"format\": \"darktonedaw-project\", \"version\": 2,\n")
        sb.append("  \"name\": ").append(jsonString(project.name)).append(",\n")
        sb.append("  \"bpm\": ").append(project.bpm).append(",\n")
        sb.append("  \"masterVolume\": ").append(project.masterVolume).append(",\n")
        sb.append("  \"patterns\": [\n")
        for ((pi, pattern) in project.patterns.withIndex()) {
            sb.append("    {\"name\": ").append(jsonString(pattern.name))
                .append(", \"lengthSteps\": ").append(pattern.lengthSteps)
                .append(", \"channels\": [\n")
            for ((ci, ch) in pattern.channels.withIndex()) {
                sb.append("      {\"instrument\": ").append(jsonString(ch.instrument.name))
                    .append(", \"volume\": ").append(ch.volume)
                    .append(", \"pan\": ").append(ch.pan)
                    .append(", \"mute\": ").append(ch.mute)
                    .append(", \"solo\": ").append(ch.solo)
                    .append(", \"drive\": ").append(ch.drive)
                    .append(", \"cutoff\": ").append(ch.cutoff)
                    .append(", \"delaySend\": ").append(ch.delaySend)
                    .append(", \"reverbSend\": ").append(ch.reverbSend)
                    .append(", \"chorusSend\": ").append(ch.chorusSend)
                    .append(", \"sampleFile\": ")
                    .append(if (ch.sampleFileName == null) "null" else jsonString(ch.sampleFileName!!))
                    .append(", \"sampleName\": ").append(jsonString(ch.sampleDisplayName))
                    .append(", \"sampleRoot\": ").append(ch.sampleRootMidi)
                    .append(", \"notes\": [")
                for ((ni, n) in ch.notes.withIndex()) {
                    if (ni > 0) sb.append(", ")
                    sb.append("{\"start\": ").append(n.startStep)
                        .append(", \"length\": ").append(n.lengthSteps)
                        .append(", \"midi\": ").append(n.midi)
                        .append(", \"velocity\": ").append(n.velocity)
                        .append(", \"sampleOffset\": ").append(n.sampleOffsetSec)
                        .append(", \"layer\": ").append(n.layerId).append("}")
                }
                sb.append("]}")
                if (ci < pattern.channels.size - 1) sb.append(",")
                sb.append("\n")
            }
            sb.append("    ]}")
            if (pi < project.patterns.size - 1) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ],\n  \"blocks\": [")
        for ((bi, b) in project.blocks.withIndex()) {
            if (bi > 0) sb.append(", ")
            sb.append("{\"pattern\": ").append(b.patternIndex)
                .append(", \"bar\": ").append(b.startBar).append("}")
        }
        sb.append("],\n  \"vocalClips\": [")
        for ((vi, v) in project.vocalClips.withIndex()) {
            if (vi > 0) sb.append(", ")
            sb.append("{\"file\": ").append(jsonString(v.fileName))
                .append(", \"bar\": ").append(v.startBar)
                .append(", \"preset\": ").append(jsonString(v.preset.name))
                .append(", \"volume\": ").append(v.volume)
                .append(", \"params\": ").append(paramsJson(v.params)).append("}")
        }
        sb.append("],\n  \"userVocalPresets\": [")
        for ((ui, u) in project.userVocalPresets.withIndex()) {
            if (ui > 0) sb.append(", ")
            sb.append("{\"name\": ").append(jsonString(u.name))
                .append(", \"basePreset\": ").append(jsonString(u.basePreset.name))
                .append(", \"params\": ").append(paramsJson(u.params)).append("}")
        }
        sb.append("],\n  \"audioClips\": [")
        for ((ai, a) in project.audioClips.withIndex()) {
            if (ai > 0) sb.append(", ")
            sb.append("{\"file\": ").append(jsonString(a.fileName))
                .append(", \"name\": ").append(jsonString(a.displayName))
                .append(", \"bar\": ").append(a.startBar)
                .append(", \"stepOffset\": ").append(a.startStepOffset)
                .append(", \"trimStart\": ").append(a.trimStartSec)
                .append(", \"trimEnd\": ").append(a.trimEndSec)
                .append(", \"loops\": ").append(a.loopCount)
                .append(", \"volume\": ").append(a.volume)
                .append(", \"pan\": ").append(a.pan)
                .append(", \"pitch\": ").append(a.pitchSemitones)
                .append(", \"speed\": ").append(a.speed)
                .append(", \"useVocalPreset\": ").append(a.useVocalPreset)
                .append(", \"preset\": ").append(jsonString(a.preset.name))
                .append(", \"params\": ").append(paramsJson(a.params))
                .append(", \"delaySend\": ").append(a.delaySend)
                .append(", \"reverbSend\": ").append(a.reverbSend)
                .append(", \"chorusSend\": ").append(a.chorusSend)
                .append(", \"duration\": ").append(a.durationSec).append("}")
        }
        sb.append("],\n  \"beatboxLayers\": [")
        for ((li, layer) in project.beatboxLayers.withIndex()) {
            if (li > 0) sb.append(", ")
            sb.append("{\"id\": ").append(layer.id)
                .append(", \"name\": ").append(jsonString(layer.name))
                .append(", \"mute\": ").append(layer.mute)
                .append(", \"solo\": ").append(layer.solo).append("}")
        }
        sb.append("]\n}\n")
        return sb.toString()
    }

    private fun paramsJson(p: VocalParams): String =
        "{\"cluster\": ${p.cluster}, \"grit\": ${p.grit}, \"metal\": ${p.metal}, " +
            "\"space\": ${p.space}, \"monster\": ${p.monster}, \"words\": ${p.words}}"

    private fun paramsFrom(map: Map<*, *>?, fallback: VocalParams): VocalParams {
        if (map == null) return fallback
        return VocalParams(
            cluster = map.dbl("cluster", fallback.cluster.toDouble()).toFloat(),
            grit = map.dbl("grit", fallback.grit.toDouble()).toFloat(),
            metal = map.dbl("metal", fallback.metal.toDouble()).toFloat(),
            space = map.dbl("space", fallback.space.toDouble()).toFloat(),
            monster = map.dbl("monster", fallback.monster.toDouble()).toFloat(),
            words = map.dbl("words", fallback.words.toDouble()).toFloat()
        )
    }

    fun toJson(project: Project): String = save(project)
    fun fromJson(json: String): Project = load(json)

    fun load(json: String): Project {
        val root = JsonParser(json).parse() as? Map<*, *>
            ?: throw IllegalArgumentException("Project file is not a JSON object")
        val project = Project(
            name = root.str("name", "Untitled"),
            bpm = root.dbl("bpm", 140.0),
            patterns = mutableListOf(),
            blocks = mutableListOf(),
            vocalClips = mutableListOf(),
            masterVolume = root.dbl("masterVolume", 0.9).toFloat()
        )
        for (pAny in root.list("patterns")) {
            val p = pAny as? Map<*, *> ?: continue
            val pattern = Pattern(
                name = p.str("name", "Pattern"),
                lengthSteps = p.dbl("lengthSteps", 16.0).toInt().coerceIn(1, 256),
                channels = mutableListOf()
            )
            for (cAny in p.list("channels")) {
                val c = cAny as? Map<*, *> ?: continue
                val instrument = try {
                    InstrumentId.valueOf(c.str("instrument", "KICK"))
                } catch (e: IllegalArgumentException) {
                    InstrumentId.KICK
                }
                val channel = Channel(
                    instrument = instrument,
                    notes = mutableListOf(),
                    volume = c.dbl("volume", 0.85).toFloat(),
                    pan = c.dbl("pan", 0.0).toFloat(),
                    mute = c.bool("mute", false),
                    solo = c.bool("solo", false),
                    drive = c.dbl("drive", 0.25).toFloat(),
                    cutoff = c.dbl("cutoff", 0.75).toFloat(),
                    delaySend = c.dbl("delaySend", 0.0).toFloat(),
                    reverbSend = c.dbl("reverbSend", 0.12).toFloat(),
                    chorusSend = c.dbl("chorusSend", 0.0).toFloat(),
                    sampleFileName = (c["sampleFile"] as? String)?.takeIf { it.isNotBlank() },
                    sampleDisplayName = c.str("sampleName", ""),
                    sampleRootMidi = c.dbl("sampleRoot", 60.0).toInt().coerceIn(0, 127)
                )
                for (nAny in c.list("notes")) {
                    val n = nAny as? Map<*, *> ?: continue
                    channel.notes.add(
                        NoteEvent(
                            startStep = n.dbl("start", 0.0),
                            lengthSteps = n.dbl("length", 1.0),
                            midi = n.dbl("midi", 36.0).toInt(),
                            velocity = n.dbl("velocity", 0.9).toFloat(),
                            sampleOffsetSec = n.dbl("sampleOffset", -1.0),
                            layerId = n.dbl("layer", 0.0).toInt()
                        )
                    )
                }
                pattern.channels.add(channel)
            }
            // Guarantee the fixed one-channel-per-instrument shape.
            if (pattern.channels.size != InstrumentId.values().size) {
                val fixed = Channel.defaultChannels()
                for (ch in pattern.channels) fixed[ch.instrument.ordinal] = ch
                pattern.channels.clear()
                pattern.channels.addAll(fixed)
            }
            project.patterns.add(pattern)
        }
        if (project.patterns.isEmpty()) project.patterns.add(Pattern())
        for (bAny in root.list("blocks")) {
            val b = bAny as? Map<*, *> ?: continue
            project.blocks.add(
                Block(b.dbl("pattern", 0.0).toInt(), b.dbl("bar", 0.0).toInt())
            )
        }
        for (vAny in root.list("vocalClips")) {
            val v = vAny as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(v.str("preset", "CLASSIC_HELLEKTRO"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLASSIC_HELLEKTRO
            }
            project.vocalClips.add(
                VocalClip(
                    fileName = v.str("file", ""),
                    startBar = v.dbl("bar", 0.0).toInt(),
                    preset = preset,
                    volume = v.dbl("volume", 0.9).toFloat(),
                    params = paramsFrom(v["params"] as? Map<*, *>, VocalChain.paramsFor(preset))
                )
            )
        }
        for (uAny in root.list("userVocalPresets")) {
            val u = uAny as? Map<*, *> ?: continue
            val base = try {
                VocalPreset.valueOf(u.str("basePreset", "CLASSIC_HELLEKTRO"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLASSIC_HELLEKTRO
            }
            project.userVocalPresets.add(
                UserVocalPreset(
                    name = u.str("name", "My Preset"),
                    basePreset = base,
                    params = paramsFrom(u["params"] as? Map<*, *>, VocalChain.paramsFor(base))
                )
            )
        }
        for (aAny in root.list("audioClips")) {
            val a = aAny as? Map<*, *> ?: continue
            val preset = try {
                VocalPreset.valueOf(a.str("preset", "CLEAN"))
            } catch (e: IllegalArgumentException) {
                VocalPreset.CLEAN
            }
            val fileName = a.str("file", "")
            if (fileName.isBlank()) continue
            project.audioClips.add(
                AudioClip(
                    fileName = fileName,
                    displayName = a.str("name", fileName),
                    startBar = a.dbl("bar", 0.0).toInt().coerceAtLeast(0),
                    startStepOffset = a.dbl("stepOffset", 0.0),
                    trimStartSec = a.dbl("trimStart", 0.0).coerceAtLeast(0.0),
                    trimEndSec = a.dbl("trimEnd", -1.0),
                    loopCount = a.dbl("loops", 1.0).toInt().coerceIn(1, 64),
                    volume = a.dbl("volume", 0.9).toFloat(),
                    pan = a.dbl("pan", 0.0).toFloat().coerceIn(-1f, 1f),
                    pitchSemitones = a.dbl("pitch", 0.0).coerceIn(-24.0, 24.0),
                    speed = a.dbl("speed", 1.0).coerceIn(0.25, 4.0),
                    useVocalPreset = a.bool("useVocalPreset", false),
                    preset = preset,
                    params = paramsFrom(a["params"] as? Map<*, *>, VocalChain.paramsFor(preset)),
                    delaySend = a.dbl("delaySend", 0.0).toFloat(),
                    reverbSend = a.dbl("reverbSend", 0.0).toFloat(),
                    chorusSend = a.dbl("chorusSend", 0.0).toFloat(),
                    durationSec = a.dbl("duration", 0.0).coerceAtLeast(0.0)
                )
            )
        }
        for (lAny in root.list("beatboxLayers")) {
            val l = lAny as? Map<*, *> ?: continue
            project.beatboxLayers.add(
                BeatboxLayer(
                    id = l.dbl("id", 0.0).toInt(),
                    name = l.str("name", "Beatbox take"),
                    mute = l.bool("mute", false),
                    solo = l.bool("solo", false)
                )
            )
        }
        return project
    }

    private fun Map<*, *>.str(key: String, default: String): String =
        (this[key] as? String) ?: default

    private fun Map<*, *>.dbl(key: String, default: Double): Double =
        (this[key] as? Number)?.toDouble() ?: default

    private fun Map<*, *>.bool(key: String, default: Boolean): Boolean =
        (this[key] as? Boolean) ?: default

    private fun Map<*, *>.list(key: String): List<*> =
        (this[key] as? List<*>) ?: emptyList<Any>()

    private fun jsonString(s: String): String {
        val sb = StringBuilder()
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) sb.append("\\u%04x".format(c.code)) else sb.append(c)
            }
        }
        sb.append('"')
        return sb.toString()
    }
}

/** Minimal JSON parser: objects, arrays, strings, numbers, booleans, null. */
private class JsonParser(private val text: String) {
    private var pos = 0

    fun parse(): Any? {
        val value = readValue()
        skipWhitespace()
        return value
    }

    private fun skipWhitespace() {
        while (pos < text.length && text[pos].isWhitespace()) pos++
    }

    private fun readValue(): Any? {
        skipWhitespace()
        if (pos >= text.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (text[pos]) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> readString()
            't' -> { expect("true"); true }
            'f' -> { expect("false"); false }
            'n' -> { expect("null"); null }
            else -> readNumber()
        }
    }

    private fun expect(word: String) {
        if (!text.startsWith(word, pos)) throw IllegalArgumentException("Bad JSON at $pos")
        pos += word.length
    }

    private fun readObject(): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        pos++ // {
        skipWhitespace()
        if (pos < text.length && text[pos] == '}') { pos++; return map }
        while (true) {
            skipWhitespace()
            val key = readString()
            skipWhitespace()
            if (pos >= text.length || text[pos] != ':') throw IllegalArgumentException("Expected ':' at $pos")
            pos++
            map[key] = readValue()
            skipWhitespace()
            if (pos < text.length && text[pos] == ',') { pos++; continue }
            if (pos < text.length && text[pos] == '}') { pos++; return map }
            throw IllegalArgumentException("Expected ',' or '}' at $pos")
        }
    }

    private fun readArray(): List<Any?> {
        val list = ArrayList<Any?>()
        pos++ // [
        skipWhitespace()
        if (pos < text.length && text[pos] == ']') { pos++; return list }
        while (true) {
            list.add(readValue())
            skipWhitespace()
            if (pos < text.length && text[pos] == ',') { pos++; continue }
            if (pos < text.length && text[pos] == ']') { pos++; return list }
            throw IllegalArgumentException("Expected ',' or ']' at $pos")
        }
    }

    private fun readString(): String {
        if (text[pos] != '"') throw IllegalArgumentException("Expected string at $pos")
        pos++
        val sb = StringBuilder()
        while (pos < text.length) {
            val c = text[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= text.length) break
                    when (val e = text[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('')
                        'u' -> {
                            val hex = text.substring(pos, minOf(pos + 4, text.length))
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(e)
                    }
                }
                else -> sb.append(c)
            }
        }
        throw IllegalArgumentException("Unterminated JSON string")
    }

    private fun readNumber(): Double {
        val start = pos
        while (pos < text.length && text[pos] in "-+0123456789.eE") pos++
        if (start == pos) throw IllegalArgumentException("Bad JSON value at $pos")
        return text.substring(start, pos).toDouble()
    }
}

/** 16-bit PCM WAV write; read handles 16/24-bit PCM and 32-bit float, mono or stereo. */
object WavIO {

    data class WavData(val samples: FloatArray, val sampleRate: Int, val channels: Int)

    /** Interleaved stereo -> WAV bytes. */
    fun write(stereo: FloatArray, sampleRate: Int = SAMPLE_RATE): ByteArray =
        writeInterleaved(stereo, sampleRate, 2)

    fun writeMono(mono: FloatArray, sampleRate: Int = SAMPLE_RATE): ByteArray =
        writeInterleaved(mono, sampleRate, 1)

    fun writeInterleaved(samples: FloatArray, sampleRate: Int, channels: Int): ByteArray {
        val dataSize = samples.size * 2
        val out = ByteArray(44 + dataSize)
        fun putAscii(offset: Int, s: String) {
            for (i in s.indices) out[offset + i] = s[i].code.toByte()
        }
        fun putInt(offset: Int, v: Int) {
            out[offset] = (v and 0xFF).toByte()
            out[offset + 1] = ((v shr 8) and 0xFF).toByte()
            out[offset + 2] = ((v shr 16) and 0xFF).toByte()
            out[offset + 3] = ((v shr 24) and 0xFF).toByte()
        }
        fun putShort(offset: Int, v: Int) {
            out[offset] = (v and 0xFF).toByte()
            out[offset + 1] = ((v shr 8) and 0xFF).toByte()
        }
        putAscii(0, "RIFF"); putInt(4, 36 + dataSize); putAscii(8, "WAVE")
        putAscii(12, "fmt "); putInt(16, 16)
        putShort(20, 1)                       // PCM
        putShort(22, channels)
        putInt(24, sampleRate)
        putInt(28, sampleRate * channels * 2) // byte rate
        putShort(32, channels * 2)            // block align
        putShort(34, 16)                      // bits per sample
        putAscii(36, "data"); putInt(40, dataSize)
        var o = 44
        for (s in samples) {
            val clamped = s.coerceIn(-1f, 1f)
            val v = (clamped * 32767f).toInt()
            out[o] = (v and 0xFF).toByte()
            out[o + 1] = ((v shr 8) and 0xFF).toByte()
            o += 2
        }
        return out
    }

    /** Read a WAV and mix down to mono. */
    fun read(bytes: ByteArray): FloatArray {
        val data = readFull(bytes)
        if (data.channels == 1) return data.samples
        val frames = data.samples.size / data.channels
        val mono = FloatArray(frames)
        for (i in 0 until frames) {
            var sum = 0f
            for (c in 0 until data.channels) sum += data.samples[i * data.channels + c]
            mono[i] = sum / data.channels
        }
        return mono
    }

    fun readStereo(bytes: ByteArray): FloatArray {
        val data = readFull(bytes)
        if (data.channels == 2) return data.samples
        if (data.channels == 1) {
            val stereo = FloatArray(data.samples.size * 2)
            for (i in data.samples.indices) {
                stereo[i * 2] = data.samples[i]
                stereo[i * 2 + 1] = data.samples[i]
            }
            return stereo
        }
        throw IllegalArgumentException("Unsupported channel count: ${data.channels}")
    }

    fun readFull(bytes: ByteArray): WavData {
        require(bytes.size >= 44) { "File too small to be a WAV" }
        fun ascii(offset: Int, len: Int): String =
            String(bytes, offset, len, Charsets.US_ASCII)
        fun intAt(offset: Int): Int =
            (bytes[offset].toInt() and 0xFF) or
                ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 3].toInt() and 0xFF) shl 24)
        fun shortAt(offset: Int): Int =
            (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
        require(ascii(0, 4) == "RIFF" && ascii(8, 4) == "WAVE") { "Not a WAV file" }

        var audioFormat = 1
        var channels = 1
        var sampleRate = SAMPLE_RATE
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        var pos = 12
        while (pos + 8 <= bytes.size) {
            val chunkId = ascii(pos, 4)
            val chunkSize = intAt(pos + 4)
            val body = pos + 8
            when (chunkId) {
                "fmt " -> {
                    require(body + 16 <= bytes.size) { "WAV format chunk is damaged" }
                    audioFormat = shortAt(body)
                    channels = shortAt(body + 2)
                    sampleRate = intAt(body + 4)
                    bitsPerSample = shortAt(body + 14)
                    // WAVE_FORMAT_EXTENSIBLE (0xFFFE): real format is the
                    // first two bytes of the SubFormat GUID at offset 24.
                    if (audioFormat == 0xFFFE && chunkSize >= 40 && body + 26 <= bytes.size) {
                        audioFormat = shortAt(body + 24)
                    }
                }
                "data" -> {
                    dataOffset = body
                    dataSize = minOf(chunkSize, bytes.size - body)
                }
            }
            if (chunkSize < 0) break
            pos = body + chunkSize + (chunkSize % 2)
        }
        require(dataOffset >= 0) { "WAV has no data chunk" }
        require(channels in 1..2) { "Only mono/stereo WAV supported" }

        val bytesPerSample = bitsPerSample / 8
        require(bytesPerSample > 0) { "Bad bits per sample: $bitsPerSample" }
        val count = dataSize / bytesPerSample
        val samples = FloatArray(count)
        for (i in 0 until count) {
            val o = dataOffset + i * bytesPerSample
            samples[i] = when {
                audioFormat == 3 && bitsPerSample == 32 ->
                    Float.fromBits(intAt(o))
                bitsPerSample == 16 -> {
                    val v = (bytes[o].toInt() and 0xFF) or (bytes[o + 1].toInt() shl 8)
                    v / 32768f
                }
                bitsPerSample == 24 -> {
                    val v = (bytes[o].toInt() and 0xFF) or
                        ((bytes[o + 1].toInt() and 0xFF) shl 8) or
                        (bytes[o + 2].toInt() shl 16)
                    v / 8388608f
                }
                bitsPerSample == 32 && audioFormat == 1 -> intAt(o) / 2147483648f
                bitsPerSample == 64 && audioFormat == 3 ->
                    Double.fromBits(
                        (intAt(o).toLong() and 0xFFFFFFFFL) or (intAt(o + 4).toLong() shl 32)
                    ).toFloat().coerceIn(-1f, 1f)
                bitsPerSample == 8 -> ((bytes[o].toInt() and 0xFF) - 128) / 128f
                else -> throw IllegalArgumentException(
                    "Unsupported WAV format: format=$audioFormat bits=$bitsPerSample")
            }
        }
        return WavData(samples, sampleRate, channels)
    }
}
