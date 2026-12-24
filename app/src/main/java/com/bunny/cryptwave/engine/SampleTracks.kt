package com.bunny.cryptwave.engine

/**
 * Sample Track rows (Bunny, Dec 20 15:35): a whole-song
 * sample track in the grid, like a vocal row — a deck track
 * or DJ mix put into the song as its own row with blocks she
 * can move, copy, trim, remove, volume/pan/mute/solo and
 * effects, saved/loaded/exported with the song. The grid
 * pattern itself is never changed by adding/editing a sample
 * track (pattern only changes by her hand), and old songs
 * (no sampleTracks in the file) load exactly as before.
 */
object SampleTracks {

    fun rowFor(project: Project, clip: AudioClip): SampleTrackRow? =
        if (clip.sampleTrackId < 0) null
        else project.sampleTracks.firstOrNull {
            it.id == clip.sampleTrackId
        }

    fun blocks(project: Project, row: SampleTrackRow):
        List<AudioClip> = project.audioClips.filter {
            it.sampleTrackId == row.id
        }.sortedBy { it.startBar * 32 + it.startStepOffset }

    /** Row mute/solo honoured; playlist clips (no row) always. */
    fun audible(project: Project, clip: AudioClip): Boolean {
        val row = rowFor(project, clip) ?: return true
        if (row.mute) return false
        val anySolo = project.sampleTracks.any { it.solo }
        return !anySolo || row.solo
    }

    /**
     * Add a new sample track row with one whole-song block.
     * [fileName] is the WAV already written by the UI (clips
     * folder); the project only references it, like vocals.
     */
    fun addTrack(
        project: Project, name: String, fileName: String,
        durationSec: Double, startBar: Int = 0
    ): SampleTrackRow {
        val id = (project.sampleTracks.maxOfOrNull { it.id }
            ?: 0) + 1
        val cleanName = name.ifBlank { "Sample track $id" }
        val row = SampleTrackRow(id, cleanName)
        project.sampleTracks.add(row)
        project.audioClips.add(AudioClip(
            fileName = fileName,
            displayName = cleanName,
            startBar = startBar.coerceAtLeast(0),
            durationSec = if (durationSec.isFinite()) {
                durationSec.coerceAtLeast(0.0)
            } else 0.0,
            sampleTrackId = id
        ))
        return row
    }

    fun rename(row: SampleTrackRow, name: String): String {
        val clean = name.trim()
        if (clean.isBlank()) {
            return "A sample track needs a name. Nothing changed."
        }
        row.name = clean
        return "Sample track renamed to \"$clean\"."
    }

    fun removeRow(project: Project, row: SampleTrackRow): String {
        val count = blocks(project, row).size
        project.audioClips.removeAll { it.sampleTrackId == row.id }
        project.sampleTracks.remove(row)
        return "Sample track \"${row.name}\" removed " +
            "($count block(s)). The grid pattern is untouched; " +
            "Undo brings it back."
    }

    /** Move a block by whole bars (never before bar 1). */
    fun moveBlock(clip: AudioClip, deltaBars: Int): String {
        clip.startBar = (clip.startBar + deltaBars)
            .coerceIn(0, 4096)
        return "\"${clip.displayName}\" block now starts at " +
            "bar ${clip.startBar + 1}."
    }

    fun copyBlock(project: Project, clip: AudioClip): String {
        val copy = clip.copy()
        val lengthBars = maxOf(1,
            (clip.playLengthSec() * project.bpm / 60.0 /
                (project.stepsPerBar.coerceIn(4, 32) / 4.0))
                .toInt())
        copy.startBar = (clip.startBar + lengthBars)
            .coerceIn(0, 4096)
        project.audioClips.add(copy)
        return "\"${clip.displayName}\" block copied to bar " +
            "${copy.startBar + 1}. Move or trim either copy."
    }

    fun removeBlock(project: Project, clip: AudioClip): String {
        project.audioClips.remove(clip)
        return "\"${clip.displayName}\" block removed. " +
            "Undo brings it back."
    }

    /** Trim the start later/earlier by seconds. */
    fun trimStart(clip: AudioClip, deltaSec: Double): String {
        if (!deltaSec.isFinite()) return "Nothing changed."
        val end = if (clip.trimEndSec > 0) clip.trimEndSec
            else clip.durationSec
        clip.trimStartSec = (clip.trimStartSec + deltaSec)
            .coerceIn(0.0, maxOf(0.0, end - 0.05))
        return "\"${clip.displayName}\" now starts " +
            "${"%.1f".format(clip.trimStartSec)}s into the " +
            "recording."
    }

    /** Trim the end earlier/later by seconds (-1 = whole). */
    fun trimEnd(clip: AudioClip, deltaSec: Double): String {
        if (!deltaSec.isFinite()) return "Nothing changed."
        val currentEnd = if (clip.trimEndSec > 0) {
            clip.trimEndSec
        } else clip.durationSec
        val newEnd = currentEnd + deltaSec
        clip.trimEndSec = when {
            newEnd >= clip.durationSec -> -1.0
            else -> newEnd.coerceAtLeast(clip.trimStartSec + 0.05)
        }
        return if (clip.trimEndSec < 0) {
            "\"${clip.displayName}\" plays to its end again."
        } else {
            "\"${clip.displayName}\" now ends at " +
                "${"%.1f".format(clip.trimEndSec)}s."
        }
    }

    /** Row effects: preset chain on every block in the row. */
    fun setPreset(row: SampleTrackRow, preset: VocalPreset): String {
        row.preset = preset
        row.params = VocalChain.paramsFor(preset)
        row.useEffects = preset != VocalPreset.CLEAN
        return if (row.useEffects) {
            "Sample track \"${row.name}\" effect: " +
                "${preset.displayName}."
        } else {
            "Sample track \"${row.name}\" effects off (clean)."
        }
    }
}
