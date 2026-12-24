package com.bunny.cryptwave

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.animation.ValueAnimator
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.bunny.cryptwave.engine.AudioClip
import com.bunny.cryptwave.engine.AudioTools
import com.bunny.cryptwave.engine.Beatbox
import com.bunny.cryptwave.engine.BeatboxKind
import com.bunny.cryptwave.engine.Block
import com.bunny.cryptwave.engine.Channel
import com.bunny.cryptwave.engine.DemoProject
import com.bunny.cryptwave.engine.Engine
import com.bunny.cryptwave.engine.DistortionType
import com.bunny.cryptwave.engine.InstrumentCategory
import com.bunny.cryptwave.engine.InstrumentId
import com.bunny.cryptwave.engine.ChannelRows
import com.bunny.cryptwave.engine.SoundPresets
import com.bunny.cryptwave.engine.SoundShape
import com.bunny.cryptwave.engine.UserSoundPreset
import com.bunny.cryptwave.engine.ImportDetect
import com.bunny.cryptwave.engine.ImportKind
import com.bunny.cryptwave.engine.ImportLimits
import com.bunny.cryptwave.engine.Loops
import com.bunny.cryptwave.engine.MidiExport
import com.bunny.cryptwave.engine.MidiImport
import com.bunny.cryptwave.engine.MidiImportResult
import com.bunny.cryptwave.engine.MidiKeyboardCallbacks
import com.bunny.cryptwave.engine.MidiKeyboardParser
import com.bunny.cryptwave.engine.MidiKeyboardRouter
import com.bunny.cryptwave.engine.MidiKeyboardTarget
import com.bunny.cryptwave.engine.NoteEvent
import com.bunny.cryptwave.engine.AutomationLane
import com.bunny.cryptwave.engine.Overdub
import com.bunny.cryptwave.engine.SectionLabel
import com.bunny.cryptwave.engine.StudioTools
import com.bunny.cryptwave.engine.AppliedTake
import com.bunny.cryptwave.engine.CapturedKey
import com.bunny.cryptwave.engine.QuantizeStrength
import com.bunny.cryptwave.engine.RecordMyKeys
import com.bunny.cryptwave.engine.RecordMyKeysMode
import com.bunny.cryptwave.engine.SynthGridRecord
import com.bunny.cryptwave.engine.SynthGridTake
import com.bunny.cryptwave.engine.SynthRecordingNames
import com.bunny.cryptwave.engine.VocalRecordMode
import com.bunny.cryptwave.engine.VocalRecordModes
import com.bunny.cryptwave.engine.GridViewState
import com.bunny.cryptwave.engine.ManualSelectUnit
import com.bunny.cryptwave.engine.TouchSelect
import com.bunny.cryptwave.engine.GridVocalPanel
import com.bunny.cryptwave.engine.VoicePitcher
import com.bunny.cryptwave.engine.VocalMusicMatch
import com.bunny.cryptwave.engine.VocalClipEdit
import com.bunny.cryptwave.engine.DjDeck
import com.bunny.cryptwave.engine.DjFx
import com.bunny.cryptwave.engine.DjPartKind
import com.bunny.cryptwave.engine.SampleTracks
import com.bunny.cryptwave.engine.DjLibrary
import com.bunny.cryptwave.engine.DjLibraryItem
import com.bunny.cryptwave.engine.DjMixer
import com.bunny.cryptwave.engine.DjSourceKind
import com.bunny.cryptwave.engine.DjTrack
import com.bunny.cryptwave.engine.DjTracks
import com.bunny.cryptwave.engine.GridBlockDrag
import com.bunny.cryptwave.engine.LayeredPresets
import com.bunny.cryptwave.engine.LayeredSynth
import com.bunny.cryptwave.engine.SynthArpMode
import com.bunny.cryptwave.engine.SynthArpPattern
import com.bunny.cryptwave.engine.SynthChord
import com.bunny.cryptwave.engine.SynthFilterType
import com.bunny.cryptwave.engine.SynthLfoTarget
import com.bunny.cryptwave.engine.SynthLayer
import com.bunny.cryptwave.engine.SynthNote
import com.bunny.cryptwave.engine.SynthPerform
import com.bunny.cryptwave.engine.SynthPortamento
import com.bunny.cryptwave.engine.SynthPatch
import com.bunny.cryptwave.engine.SynthPlayer
import com.bunny.cryptwave.engine.SynthPresets
import com.bunny.cryptwave.engine.SynthBrowser
import com.bunny.cryptwave.engine.SynthRecorder
import com.bunny.cryptwave.engine.SynthSong
import com.bunny.cryptwave.engine.SynthSongIO
import com.bunny.cryptwave.engine.SynthVelocityCurve
import com.bunny.cryptwave.engine.SynthWave
import com.bunny.cryptwave.engine.ProjectNormalize
import com.bunny.cryptwave.engine.VocalTakeGuard
import com.bunny.cryptwave.engine.VocalTracks
import com.bunny.cryptwave.engine.VocalRow
import com.bunny.cryptwave.engine.VocalGridRows
import com.bunny.cryptwave.engine.GridSelection
import com.bunny.cryptwave.engine.GridClipboard
import com.bunny.cryptwave.engine.GridClipboardEngine
import com.bunny.cryptwave.engine.StepInputMode
import com.bunny.cryptwave.engine.StepInputState
import com.bunny.cryptwave.engine.Pattern
import com.bunny.cryptwave.engine.PatternLengths
import com.bunny.cryptwave.engine.Project
import com.bunny.cryptwave.engine.LiveMonitor
import com.bunny.cryptwave.engine.LiveMonitorProcessor
import com.bunny.cryptwave.engine.LiveMonitorState
import com.bunny.cryptwave.engine.LiveMonitorTap
import com.bunny.cryptwave.engine.LiveVocalProcessor
import com.bunny.cryptwave.engine.LiveVocalStackProcessor
import com.bunny.cryptwave.engine.VocalEffectLayer
import com.bunny.cryptwave.engine.VocalStacks
import com.bunny.cryptwave.engine.CorrectionScale
import com.bunny.cryptwave.engine.bakeAdjustedVocal
import com.bunny.cryptwave.engine.ProjectIO
import com.bunny.cryptwave.engine.RecentLoad
import com.bunny.cryptwave.engine.RecentLoads
import com.bunny.cryptwave.engine.SaveFolderChoice
import com.bunny.cryptwave.engine.SaveFolders
import com.bunny.cryptwave.engine.SaveKind
import com.bunny.cryptwave.engine.UserVocalPreset
import com.bunny.cryptwave.engine.VocalChain
import com.bunny.cryptwave.engine.VocalClip
import com.bunny.cryptwave.engine.VocalParams
import com.bunny.cryptwave.engine.VocalPreset
import com.bunny.cryptwave.engine.WavIO
import com.bunny.cryptwave.engine.ZipImport
import com.bunny.cryptwave.engine.ZipImportResult
import com.bunny.cryptwave.engine.referencedMedia
import com.bunny.cryptwave.ui.AudioDecoder
import com.bunny.cryptwave.ui.AudioPlayer
import com.bunny.cryptwave.ui.CryptColors
import com.bunny.cryptwave.ui.ExportEncoders
import com.bunny.cryptwave.ui.KeyboardLayout
import com.bunny.cryptwave.ui.KeyboardSeparation
import com.bunny.cryptwave.ui.KeyboardView
import com.bunny.cryptwave.ui.DjPlatterView
import com.bunny.cryptwave.ui.DjWaveformView
import com.bunny.cryptwave.ui.Names
import com.bunny.cryptwave.ui.PianoRollView
import com.bunny.cryptwave.engine.GridLength
import com.bunny.cryptwave.engine.HeldTone
import com.bunny.cryptwave.engine.HeldBendShape
import com.bunny.cryptwave.ui.BlockDrag
import com.bunny.cryptwave.ui.DragFeedback
import com.bunny.cryptwave.ui.StepGridView
import com.bunny.cryptwave.ui.VocalBlockView
import com.bunny.cryptwave.ui.ProjectFactory
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.roundToInt

/**
 * StaticBlack DAW — a music maker for goth / industrial / hellektro.
 *
 * Plain Activity + programmatic Views, zero external dependencies.
 * Dark goth theme (black / purple / red), big readable text, big touch
 * targets, and every choice (instrument, loop, vocal preset, scale, root,
 * pattern, saved project...) is a visible button opening a big plain-word
 * drop-down list. No core action needs a hidden gesture.
 *
 * Engine API is used exactly as written in SPEC.md; engine calls are gathered
 * in [EngineBridge] (and AudioPlayer for RenderSession).
 */
object EngineBridge {
    // ProjectIO save/load JSON to String; WavIO writeInterleaved / read;
    // Engine.renderProject; VocalChain.paramsFor / process.
    fun saveProject(project: Project): String = ProjectIO.save(project)
    fun loadProject(json: String): Project = ProjectIO.load(json)
    fun renderSong(
        project: Project,
        vocals: Map<String, FloatArray>,
        clips: Map<String, FloatArray> = emptyMap(),
        samples: Map<String, FloatArray> = emptyMap(),
        bundled: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()
    ): FloatArray = Engine.renderProject(project, vocals, clips, samples, bundled)
    fun writeWav(samples: FloatArray, channels: Int): ByteArray =
        WavIO.writeInterleaved(samples, AudioPlayer.SAMPLE_RATE, channels)
    fun readWav(bytes: ByteArray): FloatArray = WavIO.read(bytes)
    fun vocalParams(preset: VocalPreset): VocalParams = VocalChain.paramsFor(preset)
    // ---- Expanded vocal presets / user presets / export (SPEC extension) ----
    // Engine API: VocalParams.words, UserVocalPreset(name, basePreset, params),
    // Project.userVocalPresets, VocalClip.params, MidiExport.exportSong /
    // exportPattern, Engine.renderStem / renderVocalStem.
    data class UserPresetData(
        val name: String,
        val preset: VocalPreset,
        val params: VocalParams
    )

    fun userPresets(project: Project): List<UserPresetData> =
        project.userVocalPresets.map { UserPresetData(it.name, it.basePreset, it.params.copy()) }

    fun saveUserPreset(
        project: Project,
        name: String,
        preset: VocalPreset,
        params: VocalParams
    ) {
        val existing = project.userVocalPresets.firstOrNull { it.name == name }
        if (existing != null) {
            existing.basePreset = preset
            existing.params = params.copy()
        } else {
            project.userVocalPresets.add(UserVocalPreset(name, preset, params.copy()))
        }
    }

    fun deleteUserPreset(project: Project, name: String) {
        project.userVocalPresets.removeAll { it.name == name }
    }

    fun getWords(params: VocalParams): Float = params.words
    fun setWords(params: VocalParams, value: Float) {
        params.words = value
    }

    fun clipParams(clip: VocalClip): VocalParams = clip.params
    fun setClipParams(clip: VocalClip, params: VocalParams) {
        clip.params = params
    }

    fun midiSong(project: Project): ByteArray = MidiExport.exportSong(project)
    fun midiPattern(project: Project, patternIndex: Int): ByteArray =
        MidiExport.exportPattern(project, patternIndex)
    /**
     * One stem per instrument that actually plays in the song, plus a
     * vocals stem when there are vocal clips. Track name -> stereo PCM.
     */
    fun renderStems(
        project: Project,
        vocals: Map<String, FloatArray>,
        clips: Map<String, FloatArray> = emptyMap(),
        samples: Map<String, FloatArray> = emptyMap(),
        bundled: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()
    ): Map<String, FloatArray> {
        val usedPatterns = if (project.blocks.isEmpty()) {
            project.patterns
        } else {
            project.blocks.mapNotNull { project.patterns.getOrNull(it.patternIndex) }
        }
        val rowCount = usedPatterns.maxOfOrNull { it.channels.size } ?: 0
        val stems = linkedMapOf<String, FloatArray>()
        for (row in 0 until rowCount) {
            val hasNotes = usedPatterns.any { pattern ->
                pattern.channels.getOrNull(row)?.notes?.isNotEmpty() == true
            }
            if (!hasNotes) continue
            val rep = usedPatterns.firstNotNullOfOrNull { it.channels.getOrNull(row) }
            val name = "${row + 1}. ${rep?.displayName() ?: "Channel"}"
            stems[name] = Engine.renderStemByIndex(
                project, row, vocals, clips, samples, bundled)
        }
        // One stem per vocal ROW: every block on that row through
        // the row's own adjustment boxes.
        VocalGridRows.ensure(project)
        for ((rowIndex, row) in project.vocalRows.withIndex()) {
            if (VocalGridRows.clipsOnRow(project, row).isEmpty()) continue
            stems["Vocal - " + row.name] =
                Engine.renderVocalRowStem(project, rowIndex, vocals)
        }
        if (project.audioClips.isNotEmpty()) {
            stems["Imported Audio"] = Engine.renderClipStem(project, vocals, clips, samples)
        }
        return stems
    }

    fun processVocal(
        input: FloatArray,
        preset: VocalPreset,
        params: VocalParams,
        bpm: Double
    ): FloatArray =
        VocalChain.process(input, AudioPlayer.SAMPLE_RATE, preset, params, bpm)
}

/**
 * Tiny content provider so exported WAVs can go through the share sheet
 * without AndroidX FileProvider. Serves only files in filesDir/exports.
 */
class ExportFileProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    private fun fileFor(uri: Uri): File? {
        val ctx = context ?: return null
        val name = uri.lastPathSegment ?: return null
        // Plain file name only — no folders, no "..".
        if (name.contains("/") || name.contains("\\") || name.contains("..")) return null
        return File(File(ctx.filesDir, "exports"), name)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val cursor = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
        val file = fileFor(uri)
        if (file != null && file.exists()) {
            cursor.addRow(arrayOf<Any>(file.name, file.length()))
        }
        return cursor
    }

    override fun getType(uri: Uri): String {
        val name = uri.lastPathSegment?.lowercase() ?: return "application/octet-stream"
        return when {
            name.endsWith(".wav") -> "audio/wav"
            name.endsWith(".m4a") -> "audio/mp4"
            name.endsWith(".mp3") -> "audio/mpeg"
            name.endsWith(".mid") || name.endsWith(".midi") -> "audio/midi"
            name.endsWith(".zip") -> "application/zip"
            name.endsWith(".json") -> "application/json"
            else -> "application/octet-stream"
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val file = fileFor(uri) ?: return null
        if (!file.exists()) return null
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }
}

class MainActivity : Activity() {

    companion object {
        private const val VERSION = "3.39x"
        private const val REQUEST_RECORD_AUDIO = 41
        private const val REQUEST_IMPORT_FILE = 42
        private const val REQUEST_DJ_FILE = 45
        private const val REQUEST_DJ_SAVE_FILE = 46
        private const val REQUEST_CHOOSE_FOLDER = 43
        private const val SONG_BARS = 32
    }

    private enum class Tab(val label: String) {
        PATTERN("Pattern"),
        KEYS("Keys"),
        SYNTH("Synth"),
        PIANO("Piano Roll"),
        SONG("Playlist"),
        INSTRUMENTS("Instruments"),
        EFFECTS("Effects"),
        VOCAL("Vocals"),
        LOOPS("Loops"),
        MIXER("Mixer"),
        DJ("DJ Decks"),
        MENU("Project")
    }

    // ---- Project / UI state ----
    private enum class ImportPurpose { ANY, AUDIO_CLIP, VOCAL_AUDIO, SAMPLE, MIDI, PROJECT_OR_ZIP }

    private lateinit var project: Project
    private lateinit var player: AudioPlayer
    private val vocalAudio = mutableMapOf<String, FloatArray>()
    private val clipAudio = mutableMapOf<String, FloatArray>()
    private val sampleAudio = mutableMapOf<String, FloatArray>()
    private var pendingImportPurpose = ImportPurpose.ANY
    // Where things save (3.23): her chosen folder per kind, plus
    // recent loads so the picker opens where she last loaded from.
    private val saveFolders = mutableMapOf<SaveKind, SaveFolderChoice>()
    private var pendingFolderKind: SaveKind? = null
    private var recentLoads: List<RecentLoad> = emptyList()
    private var pendingSampleChannelIndex: Int? = null
    private var pendingMicAction: (() -> Unit)? = null
    private var beatboxBars = 1
    private var beatboxStrength = 1f
    private var beatboxSwing = 0f
    private var beatboxMetronome = true
    private var beatboxKeepClip = true
    /** Beatbox over the playing music + vocal tracks. */
    private var beatboxOverMusic = true
    @Volatile private var beatboxRecording = false
    private var lastBeatboxLayerId: Int? = null
    private var shapeClipboard: UserSoundPreset? = null
    private var blockClipboard: NoteEvent? = null
    /** Carry-a-sound mode: tap blocks to paint these settings onto them. */
    private var carryBlock: NoteEvent? = null
    /** Which setting carry paints: whole block, or one setting only. */
    private var carrySetting: String = "Whole block sound"
    // Step input (select block/row/column, play keys, blocks fill in).
    private var stepInputOn = false
    private val stepInput = StepInputState()
    private val heldKeys = mutableSetOf<Int>()
    private var stepInputChordPending = false
    // Record My Keys: tap Record, play keys, tap Done, chart fills.
    // Tidy timing (quantize) is Light by default; Off is an option.
    private var quantizeStrength = RecordMyKeys.DEFAULT_QUANTIZE
    private var recordCountIn = true
    private var recordMode = RecordMyKeysMode.LAYER
    private var overdubMetronome = false
    private var passCount = 0
    private var lastBeatHeard = -1
    /** A take is being captured (count-in counts as capturing). */
    private var recordMyKeysActive = false
    /** Count-in clicks are still going; keys sound but are not kept. */
    private var recordCountingIn = false
    /** Bumped on start/cancel/done so stale count-in clicks die. */
    private var recordGeneration = 0
    /** When capturing really started (after count-in), elapsedRealtime. */
    private var recordStartedAtMs = 0L
    /** Pattern the take belongs to (locked at Record, even if she looks around). */
    private var recordPatternIndex = 0
    /** Take was played over the song (vocals included): Done replays
     *  the song so chart + vocals are heard together, not pattern alone. */
    private var recordWasSongMode = false
    /** Start the song (music + vocals) when capture starts. */
    private var recordStartSongBar: Int? = null
    private val capturedKeys = mutableListOf<CapturedKey>()
    /** Last finished take, for Undo Last Take (exact, incl. Replace). */
    private var lastTake: AppliedTake? = null
    private var lastTakePatternIndex = 0
    // Undo/redo history (project snapshots).
    private val undoStack = mutableListOf<String>()
    private val redoStack = mutableListOf<String>()
    private var lastUndoSnapshotAt = 0L
    private var restoringUndo = false
    /** Last text written to the autosave file (skip identical writes). */
    private var lastAutosaveText: String? = null
    private val mySounds = mutableListOf<UserSoundPreset>()
    private var bundledSamples: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()
    private var cpuWarnedAt = 0L
    private val beatboxRowInstruments = mutableMapOf<BeatboxKind, InstrumentId>()
    private var currentTab: Tab = Tab.PATTERN
    /** Tab to return to when she exits the DJ decks. */
    private var tabBeforeDj: Tab = Tab.PATTERN
    // DJ tab live labels/platters (updated by the poll, no rebuild).
    private var djStatusText: TextView? = null
    private val djDeckTitleTexts = mutableMapOf<DjDeck, TextView>()
    private val djDeckTimeTexts = mutableMapOf<DjDeck, TextView>()
    private val djPlayButtons = mutableMapOf<DjDeck, Button>()
    private val djLoopButtons = mutableMapOf<DjDeck, Button>()
    private val djHotCueButtons =
        mutableMapOf<DjDeck, List<Button>>()
    private val djSeekBars = mutableMapOf<DjDeck, SeekBar>()
    private val djSeekTracking = mutableSetOf<DjDeck>()
    private val djPlatters = mutableMapOf<DjDeck, DjPlatterView>()
    private val djWaveforms = mutableMapOf<DjDeck, DjWaveformView>()
    private val djSamplerButtons = mutableListOf<Button>()
    /** Deck/pad waiting on the phone file picker (3.31). */
    private var pendingDjDeck: DjDeck? = null
    private var pendingDjPad: Int? = null
    private var pendingDjSaveBytes: ByteArray? = null
    private var pendingDjSaveName: String = ""
    private var currentPatternIndex = 0
    private var selectedChannelIndex = 5 // Hellektro Bass by default
    private var modeSong = false
    private var stepPage = 0

    // Keys state
    private var keyboardOctave = 4 // left edge C4
    private var visibleOctaves = 1.5
    private var scaleLock = false
    private var rootPc = 0
    private var scaleIndex = 0
    private var sustainOn = false
    private var keyboardPanelOpen = false
    private var keyboardSizeFraction = 1.0 / 3.0 // 1/3, 1/2 or 1.0 (full)
    private var keyWidthScale = 1.0f
    private var showKeyLabels = true
    private val sustainedNotes = mutableSetOf<Int>()
    private data class RecordingNote(
        val channelIndex: Int,
        val startStepFloat: Double,
        val velocity: Float,
        /** When the key went down (elapsedRealtime), for held length. */
        val downAtMs: Long
    )
    private val recordingNotes = mutableMapOf<Int, RecordingNote>()

    // Piano roll state
    private var pianoPage = 0
    private var pianoVisibleSteps = 16
    private var pianoTopMidi = 83
    private var pianoNoteLength = 2.0

    // Vocal state (volatile: monitor/preview threads read these
    // every block while the UI thread tweaks them live).
    @Volatile private var vocalPreset: VocalPreset =
        VocalPreset.CLASSIC_HELLEKTRO
    @Volatile private lateinit var vocalParams: VocalParams
    private var lastVocalFile: String? = null
    private var currentUserPresetName: String? = null
    /**
     * When set, the Adjust panel / Vocal Rack sliders shape THIS
     * stack layer only (Dec 18), never the row or other layers.
     */
    private var layerAdjustClip: VocalClip? = null
    private var layerAdjustLayer: VocalEffectLayer? = null
    private var vocalStartBar = 0
    /** Count-in for Record Over Music (on by default, as before). */
    private var vocalCountIn = true
    /**
     * Record Vocals Alone choices: BOTH off by default, so alone is
     * silent — no music, no other vocals, no clicks — unless she
     * turns a click on herself. Remembered between visits.
     */
    private var vocalAloneCountIn = false
    private var vocalAloneMetronome = false
    private var vocalCountingIn = false
    private var vocalRecordGeneration = 0
    /** Which way the current/last vocal take is being recorded. */
    private var vocalRecordMode = VocalRecordMode.ALONE
    /** Last metronome beat clicked during an alone take (-1 = none). */
    private var vocalMetronomeBeat = -1
    /** This mic recording becomes a new named vocal track when it stops. */
    private var pendingVocalTrackAdd = false
    /** The pending take was recorded alone: keep it, play nothing after. */
    private var pendingVocalAlone = false
    /**
     * Bunny's law: recording vocals must never change the pattern/
     * song she returns to. Snapshot at take start, restored exactly
     * at Done/cancel — view, mode and her mute settings included.
     */
    private var vocalTakeGuard: VocalTakeGuard? = null
    /** Every big Stop Vocals button on screen, for plain state styling. */
    private val stopVocalsButtons = mutableListOf<Button>()

    // Synth Studio state
    private var synthPatch: SynthPatch =
        SynthPresets.byName("Cathedral Scream Lead")
    private val synthSongs = mutableListOf<SynthSong>()
    private val synthUserPatches = mutableListOf<SynthPatch>()
    private val synthSelectedSongs = mutableSetOf<String>()
    private var synthOctave = 4
    private var synthQuantize = 0.5
    private var synthRecording = false
    private var synthRecordOverGrid = false
    private var synthRecordEverything = false
    private var synthRecordStartedAtMs = 0L
    private val synthRecordedNotes = mutableListOf<SynthNote>()
    private data class SynthHeldNote(
        val startStep: Double, val velocity: Float, val downAtMs: Long
    )
    private val synthHeld = mutableMapOf<Int, SynthHeldNote>()
    // Record Keys to Grid: synth take -> editable grid blocks.
    private var synthGridRecording = false
    private var synthGridStartedAtMs = 0L
    private var synthGridPatternIndex = 0
    private var synthGridPatchEncoded: String? = null
    private var synthGridLayeredEncoded: String? = null
    private var synthGridRowName = ""
    private val synthGridCaptured = mutableListOf<CapturedKey>()
    private val synthGridHeld = mutableMapOf<Int, SynthHeldNote>()
    private var lastSynthGridTake: SynthGridTake? = null
    private var lastSynthGridPatternIndex = 0
    private var synthKeyboardView: KeyboardView? = null
    private var synthSongsButton: Button? = null
    // V3.8 layered synth + performance + key sizes (all remembered).
    private var synthLayersOn = false
    private var synthLayered: LayeredSynth =
        LayeredPresets.byName("Piano + Strings")
    private val synthUserLayered = mutableListOf<LayeredSynth>()
    private var synthSelectedLayer = 0
    private var synthSustainPedal = false
    private val synthSustainedNotes = mutableSetOf<Int>()
    private var synthPitchBend = 0f
    private var synthModWheel = 0f
    private var synthMorphFrom: SynthPatch? = null
    private var synthMorphTarget: SynthPatch? = null
    private var synthKeyHeightPortraitDp = 280
    private var synthKeyHeightLandscapeDp = 140
    // 3.38: Key Height toggle — false = Full (the fitted height
    // as before), true = 2/3 of it. Remembered across restarts.
    private var synthKeyHeightTwoThirds = false
    private var synthKeyWidthScale = 1.0f
    private var synthWhiteKeyCount = 11
    // V3.9/1.10: Synth keyboard is TOTALLY separate from Keys.
    // Own labels/scale/root/panel size; changing one never touches
    // the other. The pop-up keyboard has an explicit Keys/Synth
    // switch and only the selected side can sound.
    private var synthShowLabels = true
    private var synthScaleLock = false
    private var synthRootPc = 0
    private var synthScaleIndex = 0
    private var synthPanelSizeFraction = 1.0 / 3.0
    private enum class PanelTarget { KEYS, SYNTH }
    private var panelTarget = PanelTarget.KEYS
    private var panelTargetExplicit = false

    // Physical MIDI keyboard/controller (USB or Bluetooth). Optional:
    // phones without MIDI simply show "none found" and work as before.
    private var midiManager: MidiManager? = null
    private var midiDeviceCallback: MidiManager.DeviceCallback? = null
    private var midiDevice: MidiDevice? = null
    private var midiPorts = mutableListOf<MidiOutputPort>()
    private var midiConnectedInfo: MidiDeviceInfo? = null
    private var midiAvailableInfos = listOf<MidiDeviceInfo>()
    private var midiEnabled = true
    private var midiInputSuspended = false
    private var midiLearnedCc = -1
    private var midiSelectedDeviceName: String? = null
    private var midiKeysSustain = false
    private var midiSynthSustain = false
    private var midiStatusMessage = "MIDI keyboard: looking…"
    private val midiButtons = mutableListOf<Button>()
    private var midiDialog: Dialog? = null
    private var midiDialogColumn: LinearLayout? = null
    private val midiRouter = MidiKeyboardRouter(object : MidiKeyboardCallbacks {
        override fun noteOn(target: MidiKeyboardTarget, note: Int, velocity: Float) {
            if (target == MidiKeyboardTarget.SYNTH) synthNoteOn(note, velocity)
            else keysNoteOn(note, velocity)
        }
        override fun noteOff(target: MidiKeyboardTarget, note: Int) {
            if (target == MidiKeyboardTarget.SYNTH) synthNoteOff(note)
            else keysNoteOff(note)
        }
        override fun sustain(target: MidiKeyboardTarget, on: Boolean) {
            setMidiSustain(target, on)
        }
        override fun pitchBend(value: Float) {
            synthPitchBend = value.coerceIn(-1f, 1f) * 2f
            player.synthPitchBend(synthPitchBend)
        }
        override fun modWheel(value: Float) {
            synthModWheel = value.coerceIn(0f, 1f)
            player.synthModWheel(synthModWheel)
        }
        override fun masterVolume(value: Float) {
            if (::project.isInitialized) {
                project.masterVolume = value.coerceIn(0f, 1f)
                scheduleAutosave()
            }
        }
        override fun learnCaptured(controller: Int) {
            midiLearnedCc = controller
            savePreferences()
            setMidiStatus(
                "MIDI Learn done: knob CC $controller now controls " +
                    "master volume. It is remembered."
            )
        }
    })

    // Recording (mic)
    @Volatile private var recording = false
    private var audioRecord: AudioRecord? = null
    private var recordThread: Thread? = null
    private val recordedChunks = mutableListOf<ShortArray>()
    @Volatile private var recordedSamples = 0
    private var recordStartedAt = 0L

    // Hear Myself Live (3.34 TEST): mic -> all vocal settings ->
    // headphones, sharing the one mic with vocal recording.
    private val liveMonitorState = LiveMonitorState()
    @Volatile private var hearMyselfOn = false
    @Volatile private var hearMyselfVolume = LiveMonitor.DEFAULT_VOLUME
    private var monitorThread: Thread? = null
    private var monitorTrack: AudioTrack? = null
    private var monitorRecord: AudioRecord? = null
    private val monitorTap = LiveMonitorTap()
    @Volatile private var monitorGeneration = 0
    /** Recording is tapping the monitor's mic stream. */
    @Volatile private var recordingViaMonitor = false
    /** Leaving the app: do not reopen the mic for the monitor. */
    private var monitorRestartSuppressed = false

    // Vocal preview playback (live: sliders are heard while it plays)
    @Volatile private var previewPlaying = false
    @Volatile private var previewFileName: String? = null
    @Volatile private var vocalLoopPreview = true
    @Volatile private var vocalBypass = false
    private var voiceUndoPreset: VocalPreset? = null
    private var voiceUndoParams: VocalParams? = null
    private var previewTrack: AudioTrack? = null
    private var previewThread: Thread? = null
    /** Bumped on every preview start/stop: a thread from an
     *  earlier Play can never wake up inside a later Play and
     *  double the vocal (the second-play static, 3.37). */
    @Volatile private var previewGeneration = 0

    private var lastExportFile: File? = null
    private var lastExportMime: String = "audio/wav"

    // ---- Views kept for live updates ----
    private lateinit var contentFrame: FrameLayout
    private lateinit var statusText: TextView
    private var statusDismissButton: Button? = null
    // Scroll positions remembered per tab, so menus/dialogs/adjustments/
    // rotation never throw Bunny back to the top. Manual scroll only.
    private val tabScrollPositions = mutableMapOf<Tab, Map<String, Pair<Int, Int>>>()
    private lateinit var savedText: TextView
    private lateinit var playButton: Button
    private lateinit var modeButton: Button
    private lateinit var bpmButton: Button
    private lateinit var patternButton: Button
    private val tabButtons = mutableMapOf<Tab, Button>()
    private var stepGridView: StepGridView? = null
    private var stepChannelButtons: Array<Button?> = emptyArray()
    private var lastPlayheadColumn = -2
    private var songCellButtons: List<List<Button>> = emptyList()
    private var songVocalButtons: List<Button> = emptyList()
    private var lastSongBar = -2
    private var pianoView: PianoRollView? = null
    private var keyboardView: KeyboardView? = null
    private var recordStatusText: TextView? = null
    private lateinit var bpmRowView: LinearLayout
    private var menuBarView: View? = null
    private var transportRowView: View? = null
    private var tabsScrollView: View? = null
    private lateinit var statusRowView: LinearLayout
    private lateinit var keyboardPanel: LinearLayout
    private lateinit var keysToggleButton: Button
    private var panelKeyboard: KeyboardView? = null
    private var panelPlayButton: Button? = null
    /** Big Play/Stop + Play Vocals buttons sitting with the Pattern grid. */
    private var gridPlayButton: Button? = null
    private var gridVocalsButton: Button? = null
    /** Vocal tracks switched on to play with the pattern grid. */
    private val gridVocalOn = mutableSetOf<Int>()
    /** Vocal grid row recordings land on / Adjust opens. */
    private var selectedVocalRowIndex = 0
    /** Highlight/copy/paste on the grid. */
    private var gridSelectMode = false
    private var gridSelection: GridSelection? = null
    /** Manual highlight numbers (Dec 18): type start/end, tap Select. */
    private var manualSelStart = ""
    private var manualSelEnd = ""
    private var manualSelBars = false
    private var gridClipboard: GridClipboard? = null
    /** Copied voice part for clip editing (Dec 19). */
    private var vocalSectionClipboard: VocalClip? = null
    private var gridPasteArmed = false
    private var gridPasteRepeat = 1
    /** Drag-and-drop blocks on the grid (hold a vocal block, or this). */
    private var gridDragMode = false
    private var gridDragCopy = false
    /** Where the current vocal take lands when it finishes. */
    private var pendingRecordRowIndex = 0
    private var pendingRecordStep = 0.0
    private var gridVocalTrackButtons: List<Button> = emptyList()
    private var mixRecordButton: Button? = null
    /** Recording the whole mix (bounce) right now. */
    private var recordingMix = false
    private var recordingDjMix = false
    private var panelRecordButton: Button? = null
    /** Every row-picker chip on screen, so picking a row can
     *  re-highlight in place without rebuilding (scroll/keys stay). */
    private val tabRowChips = mutableListOf<Pair<Int, Button>>()
    private val panelRowChips = mutableListOf<Pair<Int, Button>>()
    private val panelTabButtons = mutableMapOf<Tab, Button>()

    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            // A playhead/UI hiccup while playing must never crash
            // the app (Dec 17 2026 crash fix).
            try {
                pollPlayhead()
            } catch (t: Throwable) {
                // Keep polling; the music keeps playing.
            }
            handler.postDelayed(this, 50)
        }
    }

    private val autosaveRunnable = Runnable {
        autosave()
        savePreferences()
    }

    private val pattern: Pattern
        get() = project.patterns[currentPatternIndex.coerceIn(0, project.patterns.size - 1)]

    private val channel: Channel
        get() = pattern.channels[selectedChannelIndex.coerceIn(0, pattern.channels.size - 1)]

    // =====================================================================
    // Lifecycle
    // =====================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restorePreferences()
        project = loadInitialProject()
        normalizeProject(project)
        loadMediaCache()
        loadMySounds()
        loadSynthLibrary()
        bundledSamples = loadBundledSamples()
        player = AudioPlayer(project, vocalAudio, clipAudio, sampleAudio)
        player.setBundledSamples(bundledSamples)
        player.syncLivePattern(pattern)
        player.setPattern(currentPatternIndex)
        player.setMode(modeSong, currentPatternIndex)
        buildRootLayout()
        startMidiInput()
        // Restore exactly where she left off: same tab, same pattern,
        // same step page (preferences + autosave). Nothing defaults
        // her back to Pattern 1 / page 1.
        showTab(currentTab)
        setStatus("Welcome to StaticBlack DAW. Press Play to hear \"${project.name}\".")
        handleImportIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotation mid-song: activity is NOT recreated (manifest
        // configChanges), so project, tab, playhead, playback and any
        // vocal recording carry on. Just relayout for the new shape.
        rebuildUi()
    }

    override fun onResume() {
        super.onResume()
        monitorRestartSuppressed = false
        midiInputSuspended = false
        refreshMidiDevices(autoConnect = midiEnabled)
        player.startThread()
        handler.removeCallbacks(pollRunnable)
        handler.post(pollRunnable)
        updateTransport()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(pollRunnable)
        if (recordMyKeysActive) cancelRecordMyKeys()
        // A pending vocal count-in must never start recording (or
        // music) after she has left the app.
        vocalRecordGeneration++
        vocalCountingIn = false
        monitorRestartSuppressed = true
        if (recording) stopRecording(save = true)
        stopHearMyself(announce = false)
        stopPreview()
        keyboardView?.releaseAll()
        synthKeyboardView?.releaseAll()
        panelKeyboard?.releaseAll()
        midiInputSuspended = true
        midiRouter.releaseAll()
        player.stopTransport()
        player.stopThread()
        autosave()
        savePreferences()
        updateTransport()
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app: save everything exactly as it is.
        autosave()
        savePreferences()
    }

    /** Hardware keyboard shortcuts (desktop feel). */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        // DJ tab is its own room: DAW keyboard shortcuts (space =
        // song play, undo, tab numbers) do not reach through it.
        // Back / the exit button leaves, restoring everything.
        if (currentTab == Tab.DJ) return super.dispatchKeyEvent(event)
        if (event.action == android.view.KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                android.view.KeyEvent.KEYCODE_SPACE -> {
                    togglePlay()
                    return true
                }
                android.view.KeyEvent.KEYCODE_Z -> {
                    if (event.isCtrlPressed) { undoEdit(); return true }
                }
                android.view.KeyEvent.KEYCODE_Y -> {
                    if (event.isCtrlPressed) { redoEdit(); return true }
                }
                android.view.KeyEvent.KEYCODE_S -> {
                    if (event.isCtrlPressed) { saveProjectToFile(); return true }
                }
                android.view.KeyEvent.KEYCODE_1 -> { showTab(Tab.PATTERN); return true }
                android.view.KeyEvent.KEYCODE_2 -> { showTab(Tab.PIANO); return true }
                android.view.KeyEvent.KEYCODE_3 -> { showTab(Tab.SONG); return true }
                android.view.KeyEvent.KEYCODE_4 -> { showTab(Tab.MIXER); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        stopMidiInput()
        handler.removeCallbacks(pollRunnable)
        vocalRecordGeneration++
        vocalCountingIn = false
        monitorRestartSuppressed = true
        if (recording) stopRecording(save = false)
        stopHearMyself(announce = false)
        stopPreview()
        player.stopThread()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Back closes the pop-up keyboard first, then returns to the
        // Pattern tab; only exits from there.
        if (currentTab == Tab.DJ) {
            showTab(tabBeforeDj)
        } else if (keyboardPanelOpen) {
            closeKeyboardPanel()
        } else if (currentTab != Tab.PATTERN) {
            showTab(Tab.PATTERN)
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    // =====================================================================
    // Small UI building helpers (big text, big targets, goth colours)
    // =====================================================================

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun lighten(color: Int, amount: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * amount).toInt()
        val g = (Color.green(color) + (255 - Color.green(color)) * amount).toInt()
        val b = (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt()
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    private fun darken(color: Int, amount: Float): Int {
        val r = (Color.red(color) * (1f - amount)).toInt()
        val g = (Color.green(color) * (1f - amount)).toInt()
        val b = (Color.blue(color) * (1f - amount)).toInt()
        return Color.rgb(r, g, b)
    }

    /**
     * Aero glass: translucent-feeling layered gradient, bright gloss
     * band across the top half, soft white rim — the shiny bubbly
     * desktop look Bunny asked for, distinct from the free edition.
     */
    private fun buttonBackground(fill: Int, stroke: Int): android.graphics.drawable.Drawable {
        fun gradient(f: Int, st: Int, width: Int): GradientDrawable {
            val drawable = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(lighten(f, 0.16f), f, darken(f, 0.18f))
            )
            drawable.cornerRadius = dp(18).toFloat()
            drawable.setStroke(width, st)
            return drawable
        }
        fun glass(f: Int, st: Int, width: Int): android.graphics.drawable.Drawable {
            val base = gradient(f, st, width)
            val gloss = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.argb(120, 255, 255, 255),
                    Color.argb(28, 255, 255, 255),
                    Color.argb(0, 255, 255, 255)
                )
            )
            gloss.cornerRadius = dp(18).toFloat()
            val layers = android.graphics.drawable.LayerDrawable(
                arrayOf(base, gloss)
            )
            layers.setLayerInset(1, dp(2), dp(2), dp(2), dp(16))
            return layers
        }
        val states = android.graphics.drawable.StateListDrawable()
        states.addState(
            intArrayOf(android.R.attr.state_pressed),
            glass(darken(fill, 0.22f), lighten(stroke, 0.5f), dp(3))
        )
        states.addState(
            intArrayOf(android.R.attr.state_focused),
            glass(fill, lighten(stroke, 0.4f), dp(3))
        )
        states.addState(intArrayOf(), glass(fill, stroke, dp(2)))
        return states
    }

    /** Aero backdrop: diagonal glass-tinted gradient, lit from above. */
    private fun screenBackground(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(
            lighten(CryptColors.BG_TOP, 0.12f), CryptColors.BG_TOP,
            CryptColors.BG, darken(CryptColors.BG, 0.45f)
        )
    )

    private fun styleButton(button: Button, fill: Int, stroke: Int, textColor: Int = CryptColors.TEXT) {
        button.background = buttonBackground(fill, stroke)
        button.setTextColor(textColor)
        button.isAllCaps = false
        // Never shrink a deliberately big button (Stop Vocals, record).
        button.minHeight = maxOf(button.minHeight, dp(56))
        button.minimumHeight = maxOf(button.minimumHeight, dp(56))
        button.setPadding(dp(12), dp(8), dp(12), dp(8))
    }

    private fun btn(
        text: String,
        textSizeSp: Float = 17f,
        onClick: (Button) -> Unit
    ): Button {
        val button = Button(this)
        button.text = text
        button.textSize = textSizeSp
        styleButton(button, CryptColors.PANEL, CryptColors.PURPLE)
        button.setOnClickListener { onClick(button) }
        return button
    }

    private fun setButtonActive(button: Button, active: Boolean, danger: Boolean = false) {
        when {
            active && danger -> styleButton(button, CryptColors.RED, CryptColors.RED)
            active -> styleButton(button, CryptColors.PURPLE, CryptColors.PURPLE_BRIGHT)
            else -> styleButton(button, CryptColors.PANEL, CryptColors.PURPLE)
        }
    }

    private fun label(text: String, textSizeSp: Float = 17f, bold: Boolean = false): TextView {
        val view = TextView(this)
        view.text = text
        view.textSize = textSizeSp
        view.setTextColor(CryptColors.TEXT)
        if (bold) view.setTypeface(view.typeface, Typeface.BOLD)
        view.setPadding(dp(6), dp(8), dp(6), dp(8))
        return view
    }

    private fun hint(text: String): TextView {
        val view = label(text, 16f)
        view.setTextColor(CryptColors.MUTED)
        return view
    }

    private fun row(vararg views: View): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.HORIZONTAL
        layout.gravity = Gravity.CENTER_VERTICAL
        for (view in views) {
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(dp(3), dp(3), dp(3), dp(3))
            layout.addView(view, params)
        }
        return layout
    }

    /** Row where the first view stretches to fill the width. */
    private fun stretchRow(first: View, vararg rest: View): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.HORIZONTAL
        layout.gravity = Gravity.CENTER_VERTICAL
        val firstParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        firstParams.setMargins(dp(3), dp(3), dp(3), dp(3))
        layout.addView(first, firstParams)
        for (view in rest) {
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(dp(3), dp(3), dp(3), dp(3))
            layout.addView(view, params)
        }
        return layout
    }

    private fun scrollColumn(vararg views: View): ScrollView {
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(dp(8), dp(8), dp(8), dp(24))
        for (view in views) {
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, dp(3), 0, dp(3))
            column.addView(view, params)
        }
        val scroll = ScrollView(this)
        scroll.background = screenBackground()
        scroll.addView(
            column,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        return scroll
    }

    /**
     * A big plain-word drop-down: a dialog with one large button per choice
     * and a clear Close button. Used for instrument, loop, preset, scale,
     * root, pattern and saved-project picking.
     */
    private fun showChoice(title: String, options: List<String>, onPick: (Int) -> Unit) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label(title, 20f, bold = true))
        val optionsColumn = LinearLayout(this)
        optionsColumn.orientation = LinearLayout.VERTICAL
        for ((index, option) in options.withIndex()) {
            val optionButton = btn(option, 18f) {
                dialog.dismiss()
                onPick(index)
            }
            optionButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(64)
            )
            params.setMargins(0, dp(4), 0, dp(4))
            optionsColumn.addView(optionButton, params)
        }
        val optionsScroll = ScrollView(this)
        optionsScroll.addView(optionsColumn)
        column.addView(
            optionsScroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        val closeButton = btn("Close", 18f) { dialog.dismiss() }
        val closeParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(60)
        )
        closeParams.setMargins(0, dp(10), 0, 0)
        column.addView(closeButton, closeParams)
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

// ---- Synth sound browser pop-up (260+ sounds, easy to go through) ----
    private var synthBrowserCategory: String = "All"
    private var synthBrowserQuery: String = ""
    private var synthBrowserScrollY: Int = 0

    /**
     * One friendly pop-up for every synth sound: search at the top,
     * category buttons (no nested pop-ups), big rows, the current
     * sound highlighted, and a thick scrollbar thumb on the right
     * that is always visible and can be dragged to jump through
     * the list. Tap a sound to hear a short preview; tap
     * "Use This Sound" to keep it, Close to change nothing.
     * EVERY open starts fresh: All categories, empty search, top
     * of the list, showing every sound — an old search or
     * category can never hide the library. A big Show All button
     * clears search + category again at any time.
     */
    private fun showSynthSoundBrowser(
        title: String,
        currentName: String,
        onPick: (SynthPatch) -> Unit
    ) {
        // Start fresh every open: every sound visible, no old
        // search/category hiding most of the library.
        synthBrowserCategory = "All"
        synthBrowserQuery = ""
        synthBrowserScrollY = 0
        val all = SynthPresets.ALL + synthUserPatches
        var tentative: SynthPatch =
            all.firstOrNull { it.name == currentName }?.copy()
                ?: synthPatch.copy()
        val landscape = resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(10), dp(14), dp(10))
        val nowLabel = label("Now: ${tentative.name} (${tentative.category})", 17f, bold = true)
        if (landscape) {
            // Compact header: title + current sound share a row,
            // no hint paragraph, so the list keeps real height
            // and Use/Close can never be pushed off-screen.
            val titleRow = LinearLayout(this)
            titleRow.orientation = LinearLayout.HORIZONTAL
            titleRow.gravity = Gravity.CENTER_VERTICAL
            titleRow.addView(
                label("$title (${all.size} sounds)", 20f, bold = true),
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            titleRow.addView(nowLabel, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            column.addView(titleRow)
        } else {
            column.addView(label("$title (${all.size} sounds)", 21f, bold = true))
            column.addView(nowLabel)
            column.addView(hint(
                "Every sound is listed below. Tap one to hear it. " +
                    "Search or tap a category to narrow the list; " +
                    "Show All brings every sound back. Drag the thick " +
                    "bar on the right to jump through the list."
            ))
        }
        val search = EditText(this)
        search.hint = "Search sounds — bell, horror, bass, pad… (optional)"
        search.setText(synthBrowserQuery)
        search.setSelection(search.text.length)
        search.textSize = 19f
        search.setTextColor(CryptColors.TEXT)
        search.setHintTextColor(CryptColors.MUTED)
        search.minHeight = dp(56)
        // One obvious way back to the whole library, always visible.
        // Its click is wired below, once the list builders exist.
        val showAllButton = btn(
            "⭐ Show All ${all.size} Sounds — clear search", 19f
        ) {}
        showAllButton.setTypeface(showAllButton.typeface, Typeface.BOLD)
        styleButton(showAllButton, CryptColors.ACCENT_SOFT, CryptColors.ACCENT)
        if (landscape) {
            val searchRow = LinearLayout(this)
            searchRow.orientation = LinearLayout.HORIZONTAL
            searchRow.gravity = Gravity.CENTER_VERTICAL
            searchRow.addView(search, LinearLayout.LayoutParams(
                0, dp(58), 1f).apply { setMargins(0, dp(4), dp(6), dp(4)) })
            searchRow.addView(showAllButton, LinearLayout.LayoutParams(
                0, dp(58), 1f).apply { setMargins(0, dp(4), 0, dp(4)) })
            column.addView(searchRow)
        } else {
            column.addView(search, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)))
            column.addView(showAllButton, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(62)).apply {
                setMargins(0, dp(6), 0, dp(2))
            })
            column.addView(label(
                "Categories — tap one, or All Sounds for everything:",
                16f, bold = true
            ))
        }
        // Category buttons, sideways scroll, no nested pop-up.
        val chipRow = LinearLayout(this)
        chipRow.orientation = LinearLayout.HORIZONTAL
        val chipScroll = HorizontalScrollView(this)
        chipScroll.isHorizontalScrollBarEnabled = true
        chipScroll.addView(chipRow)
        column.addView(chipScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(66)))
        val countLabel = label("", 16f)
        column.addView(countLabel)
        // List + always-visible thick fast-scroll thumb.
        val frame = FrameLayout(this)
        val listScroll = ScrollView(this)
        listScroll.isVerticalScrollBarEnabled = false
        val listColumn = LinearLayout(this)
        listColumn.orientation = LinearLayout.VERTICAL
        listScroll.addView(listColumn)
        frame.addView(listScroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT).apply {
            rightMargin = dp(34)
        })
        val thumb = View(this)
        thumb.background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(CryptColors.ACCENT)
        }
        val thumbParams = FrameLayout.LayoutParams(dp(28), dp(110)).apply {
            gravity = Gravity.END or Gravity.TOP
        }
        frame.addView(thumb, thumbParams)
        column.addView(frame, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        var filtered: List<SynthPatch> = emptyList()
        // Filled in below; the empty-list button calls it too.
        var clearFilter: () -> Unit = {}
        fun preview(patch: SynthPatch) {
            player.synthAllNotesOff()
            player.synthNoteOn(patch.copy(), 60, 0.85f)
            Handler(Looper.getMainLooper()).postDelayed({
                player.synthNoteOff(60)
            }, 850)
        }
        fun moveThumb() {
            val contentH = listColumn.height
            val viewH = listScroll.height
            if (contentH <= viewH || viewH <= 0) {
                thumb.visibility = View.GONE
                return
            }
            thumb.visibility = View.VISIBLE
            val frac = listScroll.scrollY.toFloat() /
                (contentH - viewH).coerceAtLeast(1)
            thumbParams.topMargin =
                (frac * (viewH - dp(110)).coerceAtLeast(0)).toInt()
            thumb.layoutParams = thumbParams
        }
        listScroll.viewTreeObserver.addOnScrollChangedListener {
            synthBrowserScrollY = listScroll.scrollY
            moveThumb()
        }
        thumb.setOnTouchListener { _, event ->
            val viewH = listScroll.height
            val contentH = listColumn.height
            if (viewH > 0 && contentH > viewH) {
                val frac = (event.y + thumbParams.topMargin) / viewH
                val target = (frac.coerceIn(0f, 1f) * (contentH - viewH)).toInt()
                listScroll.scrollTo(0, target)
            }
            true
        }
        fun rebuildList(keepScroll: Boolean) {
            filtered = SynthBrowser.filter(
                all, synthBrowserQuery, synthBrowserCategory)
            countLabel.text = if (filtered.size == all.size) {
                "Showing ${all.size} of ${all.size} sounds — " +
                    "that is every sound there is."
            } else {
                "Showing ${filtered.size} of ${all.size} sounds — " +
                    "search/category is hiding the rest. " +
                    "Tap ⭐ Show All to see everything."
            }
            listColumn.removeAllViews()
            if (filtered.isEmpty()) {
                val noneButton = btn(
                    "No sound matches that search.\n" +
                        "⭐ Tap here to Show All ${all.size} Sounds", 19f
                ) { clearFilter() }
                styleButton(noneButton, CryptColors.ACCENT_SOFT, CryptColors.ACCENT)
                listColumn.addView(noneButton, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(84)).apply {
                    setMargins(0, dp(6), 0, dp(6))
                })
            }
            for (patch in filtered) {
                val isNow = patch.name == tentative.name &&
                    patch.category == tentative.category
                val rowButton = btn(
                    (if (isNow) "▶ " else "") +
                        "${patch.name}\n${patch.category}", 18f
                ) {
                    tentative = patch.copy()
                    nowLabel.text = "Now: ${patch.name} (${patch.category})"
                    preview(patch)
                    rebuildList(keepScroll = true)
                }
                rowButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                if (isNow) {
                    styleButton(rowButton, CryptColors.ACCENT_SOFT, CryptColors.ACCENT)
                }
                val params = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(68))
                params.setMargins(0, dp(3), 0, dp(3))
                listColumn.addView(rowButton, params)
            }
            listScroll.post {
                if (keepScroll) {
                    listScroll.scrollTo(0, synthBrowserScrollY)
                } else if (synthBrowserScrollY > 0) {
                    listScroll.scrollTo(0, synthBrowserScrollY)
                } else {
                    val idx = filtered.indexOfFirst {
                        it.name == tentative.name
                    }
                    if (idx > 0) listScroll.scrollTo(0, idx * dp(74))
                }
                moveThumb()
            }
        }
        fun rebuildChips() {
            chipRow.removeAllViews()
            val cats = listOf("All") + SynthPresets.CATEGORIES +
                listOf("My Sounds")
            for (cat in cats) {
                val count = SynthBrowser.filter(all, "", cat).size
                val chip = btn(
                    if (cat == "All") "⭐ All Sounds ($count)"
                    else "$cat ($count)", 17f
                ) {
                    synthBrowserCategory = cat
                    synthBrowserScrollY = 0
                    rebuildChips()
                    rebuildList(keepScroll = false)
                }
                if (cat == synthBrowserCategory) {
                    styleButton(chip, CryptColors.ACCENT_SOFT, CryptColors.ACCENT)
                }
                val params = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(60))
                params.setMargins(dp(3), dp(3), dp(3), dp(3))
                chipRow.addView(chip, params)
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                synthBrowserQuery = s?.toString() ?: ""
                synthBrowserScrollY = 0
                rebuildList(keepScroll = false)
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        clearFilter = {
            synthBrowserCategory = "All"
            synthBrowserScrollY = 0
            // Clearing the text fires the watcher, which rebuilds
            // the list; set the query first so it rebuilds once
            // with everything. Then refresh the category chips.
            synthBrowserQuery = ""
            if (search.text.isNotEmpty()) search.setText("")
            rebuildChips()
            rebuildList(keepScroll = false)
            setStatus("Showing all ${all.size} synth sounds.")
        }
        showAllButton.setOnClickListener { clearFilter() }
        // Previous / Next + Use / Close, always visible, no trap.
        val navRow = LinearLayout(this)
        navRow.orientation = LinearLayout.HORIZONTAL
        fun stepSound(dir: Int) {
            if (filtered.isEmpty()) return
            val idx = filtered.indexOfFirst { it.name == tentative.name }
            val next = filtered[
                ((idx + dir) % filtered.size + filtered.size) % filtered.size]
            tentative = next.copy()
            nowLabel.text = "Now: ${next.name} (${next.category})"
            preview(next)
            val pos = filtered.indexOfFirst { it.name == next.name }
            synthBrowserScrollY =
                (pos * dp(74) - dp(150)).coerceAtLeast(0)
            rebuildList(keepScroll = true)
        }
        val useButton = btn("✓ Use This Sound", 19f) {
            player.synthAllNotesOff()
            dialog.dismiss()
            onPick(tentative.copy())
        }
        styleButton(useButton, CryptColors.ACCENT_SOFT, CryptColors.ACCENT)
        val closeButton = btn("Close — change nothing", 18f) {
            player.synthAllNotesOff()
            dialog.dismiss()
        }
        if (landscape) {
            navRow.addView(btn("◀ Previous", 17f) { stepSound(-1) },
                LinearLayout.LayoutParams(0, dp(58), 1f))
            navRow.addView(btn("Next ▶", 17f) { stepSound(1) },
                LinearLayout.LayoutParams(0, dp(58), 1f))
            navRow.addView(useButton,
                LinearLayout.LayoutParams(0, dp(58), 1f))
            navRow.addView(closeButton,
                LinearLayout.LayoutParams(0, dp(58), 1f))
            column.addView(navRow)
        } else {
            navRow.addView(btn("◀ Previous", 17f) { stepSound(-1) },
                LinearLayout.LayoutParams(0, dp(60), 1f))
            navRow.addView(btn("Next ▶", 17f) { stepSound(1) },
                LinearLayout.LayoutParams(0, dp(60), 1f))
            column.addView(navRow)
            column.addView(useButton, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)).apply {
                setMargins(0, dp(8), 0, dp(6))
            })
            column.addView(closeButton, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60)))
        }
        rebuildChips()
        rebuildList(keepScroll = false)
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    /** Previous/next synth sound in the whole library. */
    private fun stepSynthSound(dir: Int) {
        val all = SynthPresets.ALL + synthUserPatches
        val next = SynthBrowser.neighbor(all, synthPatch.name, dir)
        synthPatch = next.copy()
        refreshContent()
        setStatus("Synth sound: ${next.name} (${next.category}). Play the keys.")
    }

    /** Aero glass colour changer: presets + Bunny's own RGB sliders. */
    private fun showGlassTint() {
        val names = CryptColors.GLASS_TINTS.map { it.first } +
            "My own colour (sliders)…"
        showChoice("Glass colour", names) { index ->
            if (index < CryptColors.GLASS_TINTS.size) {
                CryptColors.applyCustomTint(CryptColors.GLASS_TINTS[index].second)
                savePreferences()
                rebuildUi()
                setStatus("Glass colour: ${CryptColors.GLASS_TINTS[index].first}.")
            } else {
                showCustomGlassTint()
            }
        }
    }

    private fun showCustomGlassTint() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label("My own glass colour", 20f, bold = true))
        column.addView(hint("Slide red, green and blue. The glass changes when you tap Use This Colour, and is remembered."))
        var red = Color.red(CryptColors.customTint)
        var green = Color.green(CryptColors.customTint)
        var blue = Color.blue(CryptColors.customTint)
        column.addView(sliderRow("Red", red * 100 / 255, { "$it%" }) {
            red = it * 255 / 100
        })
        column.addView(sliderRow("Green", green * 100 / 255, { "$it%" }) {
            green = it * 255 / 100
        })
        column.addView(sliderRow("Blue", blue * 100 / 255, { "$it%" }) {
            blue = it * 255 / 100
        })
        val useButton = btn("Use This Colour", 18f) {
            CryptColors.applyCustomTint(Color.rgb(red, green, blue))
            savePreferences()
            dialog.dismiss()
            rebuildUi()
            setStatus("Your own glass colour is on.")
        }
        column.addView(useButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(64)).apply {
            setMargins(0, dp(10), 0, dp(6))
        })
        column.addView(btn("Cancel", 18f) { dialog.dismiss() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)))
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun showConfirm(
        title: String,
        message: String,
        confirmText: String,
        onConfirm: () -> Unit
    ) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label(title, 20f, bold = true))
        column.addView(label(message, 17f))
        val confirmButton = btn(confirmText, 18f) {
            dialog.dismiss()
            onConfirm()
        }
        styleButton(confirmButton, CryptColors.RED_DARK, CryptColors.RED)
        column.addView(
            confirmButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, dp(6))
            }
        )
        val cancelButton = btn("Cancel", 18f) { dialog.dismiss() }
        column.addView(
            cancelButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun showTextInput(title: String, initial: String, numeric: Boolean, onOk: (String) -> Unit) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label(title, 20f, bold = true))
        val input = EditText(this)
        input.setText(initial)
        input.setSelection(input.text.length)
        input.textSize = 19f
        input.setTextColor(CryptColors.TEXT)
        input.setHintTextColor(CryptColors.MUTED)
        input.minHeight = dp(60)
        if (numeric) input.inputType = InputType.TYPE_CLASS_NUMBER
        column.addView(
            input,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64))
        )
        val okButton = btn("Save", 18f) {
            val value = input.text.toString().trim()
            dialog.dismiss()
            if (value.isNotEmpty()) onOk(value)
        }
        column.addView(
            okButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, dp(6))
            }
        )
        val cancelButton = btn("Cancel", 18f) { dialog.dismiss() }
        column.addView(
            cancelButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    /** Slider row: plain label, big slider, value. Values are 0..100. */
    private fun sliderRow(
        name: String,
        initialPercent: Int,
        formatValue: (Int) -> String,
        onRelease: (() -> Unit)? = null,
        onChange: (Int) -> Unit
    ): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.HORIZONTAL
        layout.gravity = Gravity.CENTER_VERTICAL
        val nameLabel = label(name, 17f)
        layout.addView(
            nameLabel,
            LinearLayout.LayoutParams(dp(118), ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        val valueLabel = label(formatValue(initialPercent.coerceIn(0, 100)), 16f)
        valueLabel.gravity = Gravity.END
        val seek = SeekBar(this)
        seek.max = 100
        seek.progress = initialPercent.coerceIn(0, 100)
        seek.minHeight = dp(56)
        seek.progressTintList = ColorStateList.valueOf(CryptColors.ACCENT)
        seek.thumbTintList = ColorStateList.valueOf(CryptColors.PURPLE_BRIGHT)
        seek.progressBackgroundTintList =
            ColorStateList.valueOf(CryptColors.ACCENT_SOFT)
        seek.setPadding(dp(16), dp(16), dp(16), dp(16))
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                valueLabel.text = formatValue(progress)
                if (fromUser) {
                    onChange(progress)
                    scheduleAutosave()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) { onRelease?.invoke() }
        })
        layout.addView(
            seek,
            LinearLayout.LayoutParams(0, dp(56), 1f)
        )
        layout.addView(
            valueLabel,
            LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        return layout
    }

    private fun setStatus(message: String) {
        if (::statusText.isInitialized) {
            statusText.text = message
            // A dismissed status bar comes back for the next message
            // — except in the DJ tab, where everything else is gone
            // and the DJ status line at the top says it instead.
            if (currentTab == Tab.DJ) {
                djStatusText?.text = message
            } else if (
                resources.configuration.orientation !=
                    Configuration.ORIENTATION_LANDSCAPE &&
                !keyboardPanelOpen
            ) {
                // Landscape keeps the status row hidden (the short
                // screen belongs to the working area / keys); the
                // message text is still stored for portrait.
                if (::statusRowView.isInitialized) statusRowView.visibility = View.VISIBLE
                statusDismissButton?.visibility = View.VISIBLE
            }
        }
    }

    /**
     * DJ tab (Bunny, Dec 19): in that tab everything else goes
     * away — menu, transport, tab bar, status, pop-up keys — and
     * the exit at the top of the DJ screen is the way back.
     */
    private fun applyDjChrome() {
        val inDj = currentTab == Tab.DJ
        // Synth tab (3.31, Bunny A16): menu bar + BPM row hide so
        // picker + record buttons + keys fit the first screen.
        // Transport, tabs and (portrait) status stay; menu/BPM
        // come back on every other tab. Landscape never shows
        // the status row — it ate the keys' room.
        val inSynth = currentTab == Tab.SYNTH
        val landscape = resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
        val visibility = if (inDj) View.GONE else View.VISIBLE
        menuBarView?.visibility =
            if (inDj || inSynth) View.GONE else View.VISIBLE
        transportRowView?.visibility = visibility
        tabsScrollView?.visibility = visibility
        if (::bpmRowView.isInitialized) {
            bpmRowView.visibility =
                if (inDj || inSynth) View.GONE else View.VISIBLE
        }
        if (::statusRowView.isInitialized) {
            statusRowView.visibility =
                if (inDj || landscape) View.GONE else View.VISIBLE
        }
        if (inDj && ::keyboardPanel.isInitialized) {
            keyboardPanel.visibility = View.GONE
        }
    }

    // ---- Scroll preservation: stay exactly where Bunny is working ----
    // Every rebuild (menu choice, dialog close, adjustment, rotation)
    // captures the scroll position of every scrollable area by its
    // place in the view tree and restores it, clamped only if the new
    // content is genuinely shorter. Nothing auto-scrolls to the top.

    private fun captureScrollPositions(root: View?): Map<String, Pair<Int, Int>> {
        val found = mutableMapOf<String, Pair<Int, Int>>()
        fun walk(view: View, path: String) {
            if (view is ScrollView || view is HorizontalScrollView) {
                found[path] = view.scrollX to view.scrollY
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) walk(view.getChildAt(i), "$path/$i")
            }
        }
        if (root != null) walk(root, "")
        return found
    }

    private fun restoreScrollPositions(root: View?, saved: Map<String, Pair<Int, Int>>) {
        if (root == null || saved.isEmpty()) return
        fun walk(view: View, path: String) {
            val pos = saved[path]
            if (pos != null && (view is ScrollView || view is HorizontalScrollView)) {
                view.post {
                    val child = (view as? ViewGroup)?.getChildAt(0)
                    val maxX = if (child != null) {
                        child.width - view.width + view.paddingLeft + view.paddingRight
                    } else 0
                    val maxY = if (child != null) {
                        child.height - view.height + view.paddingTop + view.paddingBottom
                    } else 0
                    view.scrollTo(
                        KeyboardLayout.clampScroll(pos.first, maxX),
                        KeyboardLayout.clampScroll(pos.second, maxY)
                    )
                }
            }
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) walk(view.getChildAt(i), "$path/$i")
            }
        }
        walk(root, "")
    }

    // =====================================================================
    // Root layout: transport (always visible) + tabs + content + status
    // =====================================================================

    /** Rebuild the whole interface (theme change). Song and playback stay. */
    private fun rebuildUi() {
        val tab = currentTab
        if (::contentFrame.isInitialized && contentFrame.childCount > 0) {
            tabScrollPositions[tab] =
                captureScrollPositions(contentFrame.getChildAt(0))
        }
        buildRootLayout()
        showTab(tab)
        if (keyboardPanelOpen) {
            refreshKeyboardPanel()
            applyKeyboardPanelHeight(animate = false)
            keyboardPanel.visibility = View.VISIBLE
            bpmRowView.visibility = View.GONE
            statusRowView.visibility = View.GONE
        }
        updateTransport()
    }

    private fun buildRootLayout() {
        // Landscape phones are short: slim/hide the fixed bars so the
        // working screen (and the piano keys) actually fit. Portrait
        // keeps the full desktop-DAW bars.
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = screenBackground()

        // Desktop-DAW menu bar: File / Edit / View / Tools / Help.
        val menuBar = LinearLayout(this)
        menuBar.orientation = LinearLayout.HORIZONTAL
        menuBar.setBackgroundColor(CryptColors.PANEL_DARK)
        menuBar.setPadding(dp(4), dp(2), dp(4), dp(2))
        val titleLabel = label("StaticBlack DAW V$VERSION", 16f, bold = true)
        titleLabel.setTextColor(CryptColors.ACCENT)
        menuBar.addView(titleLabel)
        for (menuName in listOf("File", "Edit", "View", "Tools", "Help")) {
            val menuButton = btn("$menuName ▾", 16f) { showDesktopMenu(menuName) }
            menuBar.addView(
                menuButton,
                LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
            )
        }
        menuBarView = menuBar
        if (!landscape) root.addView(menuBar)

        // Transport row 1: Play/Stop, Pattern/Song mode. Recording keys
        // is the big Record My Keys button on Keys, Pattern and the
        // pop-up keyboard — right where the keys/chart are.
        playButton = btn("Play", 20f) { togglePlay() }
        playButton.setTypeface(playButton.typeface, Typeface.BOLD)
        modeButton = btn("Mode: Pattern ▾", 17f) { showModeChoice() }
        // Stop Vocals is ALWAYS on screen, big and plain: vocals stop
        // right away, the music keeps playing. No hunting, ever.
        val transportStopVocals = btn("■ Stop Vocals", 18f) { stopAllVocals() }
        // Synth Songs in the transport: reachable from EVERY tab/menu.
        val transportSynth = btn("▶ Synth Songs", 18f) { toggleSynthSongs() }
        transportSynth.setTypeface(transportSynth.typeface, Typeface.BOLD)
        synthSongsButton = transportSynth
        transportStopVocals.setTypeface(transportStopVocals.typeface, Typeface.BOLD)
        stopVocalsButtons.add(transportStopVocals)
        val transportRow = LinearLayout(this)
        transportRow.orientation = LinearLayout.HORIZONTAL
        transportRow.gravity = Gravity.CENTER_VERTICAL
        transportRow.setPadding(dp(6), dp(6), dp(6), dp(2))
        transportRow.addView(
            playButton,
            LinearLayout.LayoutParams(0, dp(if (landscape) 48 else 64), 1.2f).apply { setMargins(dp(3), 0, dp(3), 0) }
        )
        transportRow.addView(
            modeButton,
            LinearLayout.LayoutParams(0, dp(if (landscape) 48 else 64), 1.2f).apply { setMargins(dp(3), 0, dp(3), 0) }
        )
        transportRow.addView(
            transportStopVocals,
            LinearLayout.LayoutParams(0, dp(if (landscape) 48 else 64), 1.2f).apply { setMargins(dp(3), 0, dp(3), 0) }
        )
        transportRow.addView(
            transportSynth,
            LinearLayout.LayoutParams(0, dp(if (landscape) 48 else 64), 1.2f).apply { setMargins(dp(3), 0, dp(3), 0) }
        )
        transportRowView = transportRow
        root.addView(transportRow)

        // Transport row 2: BPM and pattern picker, reachable from everywhere.
        val bpmDown = btn("BPM −", 17f) { changeBpm(-1) }
        bpmDown.setOnLongClickListener { changeBpm(-5); true }
        bpmButton = btn("140 BPM", 18f) {
            showTextInput("Tempo in BPM (40 to 240)", project.bpm.roundToInt().toString(), true) { text ->
                val value = text.toIntOrNull()
                if (value != null) {
                    project.bpm = value.coerceIn(40, 240).toDouble()
                    updateTransport()
                    scheduleAutosave()
                    setStatus("Tempo is now ${project.bpm.roundToInt()} BPM.")
                }
            }
        }
        val bpmUp = btn("BPM +", 17f) { changeBpm(1) }
        bpmUp.setOnLongClickListener { changeBpm(5); true }
        patternButton = btn("Pattern ▾", 17f) { showPatternChoice() }
        keysToggleButton = btn("Keys ▲", 17f) { toggleKeyboardPanel() }
        val bpmRow = LinearLayout(this)
        bpmRow.orientation = LinearLayout.HORIZONTAL
        bpmRow.gravity = Gravity.CENTER_VERTICAL
        bpmRow.setPadding(dp(6), dp(2), dp(6), dp(4))
        bpmRow.addView(bpmDown, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
        bpmRow.addView(bpmButton, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
        bpmRow.addView(bpmUp, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
        bpmRow.addView(patternButton, LinearLayout.LayoutParams(0, dp(56), 1.6f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
        bpmRow.addView(keysToggleButton, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
        bpmRowView = bpmRow
        if (!landscape) root.addView(bpmRow) else {
            // Keys toggle must stay reachable in landscape too.
            transportRow.addView(
                keysToggleButton,
                LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    setMargins(dp(3), 0, dp(3), 0)
                }
            )
        }

        // Tab bar: one tap to every main area, including Loops.
        val tabsRow = LinearLayout(this)
        tabsRow.orientation = LinearLayout.HORIZONTAL
        tabsRow.setPadding(dp(6), dp(2), dp(6), dp(4))
        for (tab in Tab.values()) {
            val tabButton = btn(tab.label, 17f) { showTab(tab) }
            tabButtons[tab] = tabButton
            tabsRow.addView(
                tabButton,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(if (landscape) 48 else 60)).apply {
                    setMargins(dp(3), 0, dp(3), 0)
                    // min width via padding; keep targets wide
                }
            )
            tabButton.minWidth = dp(104)
            tabButton.minimumWidth = dp(104)
        }
        val tabsScroll = HorizontalScrollView(this)
        tabsScroll.isHorizontalScrollBarEnabled = false
        tabsScroll.addView(tabsRow)
        tabsScrollView = tabsScroll
        root.addView(tabsScroll)

        contentFrame = FrameLayout(this)
        contentFrame.background = screenBackground()
        root.addView(
            contentFrame,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        statusText = label("", 16f)
        statusText.setTextColor(CryptColors.MUTED)
        statusText.minHeight = dp(52)
        // Never a wall of text at the bottom that looks like a stuck menu:
        // two lines at most, cut off with ..., and an X to dismiss it.
        statusText.maxLines = 2
        statusText.ellipsize = TextUtils.TruncateAt.END
        savedText = label("", 15f, bold = true)
        savedText.setTextColor(CryptColors.PURPLE_BRIGHT)
        savedText.gravity = Gravity.CENTER
        val statusRow = LinearLayout(this)
        statusRow.orientation = LinearLayout.HORIZONTAL
        statusRow.gravity = Gravity.CENTER_VERTICAL
        statusRow.setBackgroundColor(CryptColors.PANEL_DARK)
        statusRow.addView(
            statusText,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        statusRow.addView(
            savedText,
            LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        val dismissButton = btn("✕", 18f) {
            statusRowView.visibility = View.GONE
        }
        statusDismissButton = dismissButton
        statusRow.addView(
            dismissButton,
            LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                setMargins(dp(2), dp(2), dp(6), dp(2))
            }
        )
        statusRowView = statusRow
        if (landscape) statusRow.visibility = View.GONE
        root.addView(
            statusRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        // Pop-up keyboard panel lives IN the layout stack, below the
        // working screen: opening it shrinks the working screen (which
        // stays visible and usable above it), like the Android typing
        // keyboard. It is not a floating overlay.
        keyboardPanel = LinearLayout(this)
        keyboardPanel.orientation = LinearLayout.VERTICAL
        keyboardPanel.setBackgroundColor(CryptColors.PANEL_DARK)
        keyboardPanel.visibility = View.GONE
        root.addView(
            keyboardPanel,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0)
        )

        setContentView(root)
        updateTransport()
    }

    /** Where she is on the grid right now, for the pattern law guard. */
    private fun gridViewState(): GridViewState = GridViewState(
        patternIndex = currentPatternIndex,
        stepPage = stepPage,
        selectedChannelIndex = selectedChannelIndex,
        modeSong = modeSong
    )

    private fun applyGridViewState(state: GridViewState) {
        currentPatternIndex = state.patternIndex
            .coerceIn(0, maxOf(0, project.patterns.size - 1))
        stepPage = state.stepPage
        selectedChannelIndex = state.selectedChannelIndex
        modeSong = state.modeSong
    }

    private fun showTab(tab: Tab) {
        // Bunny's law: navigation NEVER changes the grid pattern,
        // step page, chosen row, mode or her mute settings. Capture
        // before building the tab and put it back exactly after —
        // builders only draw; they do not decide where she is.
        val viewBefore = if (::project.isInitialized) gridViewState() else null
        val musicMutedBefore = if (::project.isInitialized) project.musicMuted else null
        val vocalsMutedBefore = if (::project.isInitialized) project.vocalsMuted else null
        // Remember where Bunny was scrolled on the tab she is leaving
        // (or rebuilding), and put her back exactly there.
        if (::contentFrame.isInitialized && contentFrame.childCount > 0) {
            tabScrollPositions[currentTab] =
                captureScrollPositions(contentFrame.getChildAt(0))
        }
        // Totally separate keyboards: leaving a tab releases BOTH
        // inline keyboards and the pop-up, so no held note from
        // Keys can sound on Synth or the other way round.
        if (tab != currentTab) {
            keyboardView?.releaseAll()
            synthKeyboardView?.releaseAll()
            panelKeyboard?.releaseAll()
            // Pop-up follows the tab she is on: Synth tab (or a
            // synth take in progress) = synth keys, else Keys.
            panelTarget = if (KeyboardSeparation.opensAsSynth(tab == Tab.SYNTH, synthRecording)) {
                PanelTarget.SYNTH
            } else PanelTarget.KEYS
            syncMidiTargetFromPanel()
        }
        if (tab == Tab.DJ && currentTab != Tab.DJ) {
            tabBeforeDj = currentTab
            keyboardPanelOpen = false
        }
        if (currentTab == Tab.DJ && tab != Tab.DJ) {
            // Leaving the decks (exit button or Back) stops
            // them: they must not keep playing over the song
            // with no visible stop. Tracks stay loaded for
            // when she comes back.
            player.djMixer.stopBoth()
        }
        val finishDjRecording = currentTab == Tab.DJ &&
            tab != Tab.DJ && recordingDjMix
        currentTab = tab
        for ((eachTab, button) in tabButtons) {
            setButtonActive(button, eachTab == tab)
        }
        stepGridView = null
        stepChannelButtons = emptyArray()
        songCellButtons = emptyList()
        songVocalButtons = emptyList()
        pianoView = null
        keyboardView = null
        synthKeyboardView = null
        recordStatusText = null
        tabRowChips.clear()
        lastPlayheadColumn = -2
        lastSongBar = -2
        val view: View = when (tab) {
            Tab.PATTERN -> buildPatternTab()
            Tab.KEYS -> buildKeysTab()
            Tab.SYNTH -> buildSynthTab()
            Tab.PIANO -> buildPianoTab()
            Tab.SONG -> buildSongTab()
            Tab.INSTRUMENTS -> buildInstrumentsTab()
            Tab.EFFECTS -> buildEffectsTab()
            Tab.LOOPS -> buildLoopsTab()
            Tab.VOCAL -> buildVocalTab()
            Tab.MIXER -> buildMixerTab()
            Tab.DJ -> buildDjTab()
            Tab.MENU -> buildMenuTab()
        }
        contentFrame.removeAllViews()
        contentFrame.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        tabScrollPositions[tab]?.let { restoreScrollPositions(view, it) }
        if (viewBefore != null) {
            // Step page may only clamp if it is past this pattern's
            // end (she shortened it herself); everything else exact.
            applyGridViewState(
                viewBefore.navigation()
                    .clampedToPattern(pattern.lengthSteps)
            )
            if (musicMutedBefore != null) project.musicMuted = musicMutedBefore
            if (vocalsMutedBefore != null) project.vocalsMuted = vocalsMutedBefore
        }
        updateTransport()
        applyDjChrome()
        if (keyboardPanelOpen && tab != Tab.DJ) {
            refreshKeyboardPanel()
            applyKeyboardPanelHeight(animate = false)
            keyboardPanel.visibility = View.VISIBLE
        }
        // Autosave on every navigation: unsaved work is never lost
        // by moving around, rotating or leaving.
        scheduleAutosave()
        // Leaving the decks ends a DJ mix recording with the
        // save prompt, never a silent capture running on.
        if (finishDjRecording) finishRecordWholeMix()
    }

    private fun refreshContent() {
        showTab(currentTab)
    }

    // =====================================================================
    // Transport actions
    // =====================================================================

    private fun updateTransport() {
        if (!::playButton.isInitialized) return
        if (player.playing) {
            playButton.text = "■ Stop"
            styleButton(playButton, CryptColors.RED, CryptColors.RED)
        } else {
            playButton.text = "▶ Play"
            styleButton(playButton, CryptColors.PURPLE, CryptColors.PURPLE_BRIGHT)
        }
        // The big buttons with the grid say the same thing, plainly:
        // whichever is playing shows ■ Stop, the other shows ▶ Play.
        gridPlayButton?.let { button ->
            val playingPattern = player.playing && !modeSong
            button.text = if (playingPattern) "■ Stop Pattern" else "▶ Play Pattern"
            if (playingPattern) {
                styleButton(button, CryptColors.RED, CryptColors.RED)
            } else {
                styleButton(button, CryptColors.PURPLE, CryptColors.PURPLE_BRIGHT)
            }
        }
        gridVocalsButton?.let { button ->
            val playingVocals = player.playing &&
                (modeSong || gridVocalOn.isNotEmpty())
            // Plain words: this one stops BOTH. Stop Vocals (its own
            // big button) stops only the vocals, music keeps playing.
            button.text = if (playingVocals) {
                "■ Stop Vocals + Music"
            } else "▶ Play Vocals + Music"
            if (playingVocals) {
                styleButton(button, CryptColors.RED, CryptColors.RED)
            } else {
                styleButton(button, CryptColors.RED_DARK, CryptColors.RED)
            }
        }
        modeButton.text = if (modeSong) "Mode: Song ▾" else "Mode: Pattern ▾"
        bpmButton.text = "${project.bpm.roundToInt()} BPM"
        patternButton.text = "Pattern: ${pattern.name} ▾"
        if (::keysToggleButton.isInitialized) {
            keysToggleButton.text = when {
                keyboardPanelOpen && panelTarget == PanelTarget.SYNTH -> "Synth Keys ▼"
                keyboardPanelOpen -> "Keys ▼"
                currentTab == Tab.SYNTH || synthRecording -> "Synth Keys ▲"
                else -> "Keys ▲"
            }
            setButtonActive(keysToggleButton, keyboardPanelOpen)
        }
        panelPlayButton?.let { button ->
            button.text = if (player.playing) "■ Stop" else "▶ Play"
            if (player.playing) {
                styleButton(button, CryptColors.RED, CryptColors.RED)
            } else {
                styleButton(button, CryptColors.PURPLE, CryptColors.PURPLE_BRIGHT)
            }
        }
        for ((index, button) in gridVocalTrackButtons.withIndex()) {
            if (index !in project.vocalClips.indices) continue
            button.text = gridVocalButtonText(index)
            val on = index in gridVocalOn
            if (on && player.playing) {
                styleButton(button, CryptColors.RED, CryptColors.RED)
            } else if (on) {
                styleButton(button, CryptColors.PURPLE, CryptColors.PURPLE_BRIGHT)
            } else {
                styleButton(button, CryptColors.RED_DARK, CryptColors.RED)
            }
        }
        mixRecordButton?.let { button ->
            button.text = if (recordingMix) {
                "■ Done — Save Whole Mix"
            } else {
                "● Record Whole Mix — grid + vocals + synth together"
            }
            if (recordingMix) {
                styleButton(button, CryptColors.RED, CryptColors.RED)
            } else {
                styleButton(button, CryptColors.RED_DARK, CryptColors.RED)
            }
        }
        panelRecordButton?.let { button ->
            button.text = recordMyKeysButtonText()
            setButtonActive(button, recordMyKeysActive, danger = true)
        }
        synthSongsButton?.let { button ->
            if (::player.isInitialized && player.synthSongPlaying) {
                button.text = "■ Stop Synth"
                styleButton(button, CryptColors.RED, CryptColors.RED)
            } else {
                button.text = "▶ Synth Songs"
                styleButton(button, CryptColors.PANEL, CryptColors.PURPLE)
            }
        }
        // Stop Vocals buttons: bright red while vocals are sounding,
        // dark red when there is nothing to stop. Always tappable,
        // always the same plain words.
        val vocalsSounding = previewPlaying ||
            (player.playing && project.vocalClips.isNotEmpty() &&
                (modeSong || gridVocalOn.isNotEmpty()))
        stopVocalsButtons.retainAll { it.parent != null }
        for (button in stopVocalsButtons) {
            button.text = "■ Stop Vocals"
            if (vocalsSounding) {
                styleButton(button, CryptColors.RED, CryptColors.RED)
            } else {
                styleButton(button, CryptColors.RED_DARK, CryptColors.RED)
            }
        }
    }

    /**
     * The big obvious Stop Vocals button used everywhere vocals can
     * play: grid, Vocals tab, My Vocals, Adjust panel, Vocal Rack,
     * Playlist. Tapping stops ALL vocal playback immediately —
     * preview and song/grid tracks — and the music keeps playing.
     */
    private fun bigStopVocalsButton(): Button {
        val button = btn("■ Stop Vocals", 20f) { stopAllVocals() }
        button.setTypeface(button.typeface, Typeface.BOLD)
        button.minHeight = dp(72)
        button.minimumHeight = dp(72)
        styleButton(button, CryptColors.RED_DARK, CryptColors.RED)
        stopVocalsButtons.add(button)
        return button
    }

    /** Big Stop Vocals, full width, inside a dialog column. */
    private fun addBigStopVocals(parent: LinearLayout) {
        parent.addView(
            bigStopVocalsButton(),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(72)
            ).apply { setMargins(0, dp(6), 0, dp(6)) }
        )
    }

    /**
     * Stop every vocal sound right now: live preview, grid vocal
     * tracks and song vocal tracks. Music is NOT stopped. Her
     * saved mute/solo settings are not changed — press Play Vocals
     * (or a track's Play button) to hear them again.
     */
    private fun stopAllVocals() {
        val wasPreview = previewPlaying
        val wasGrid = gridVocalOn.isNotEmpty()
        val wasSongVocals = player.playing && modeSong &&
            project.vocalClips.isNotEmpty()
        stopPreview()
        player.stopVocalsOnly()
        gridVocalOn.clear()
        player.setPatternVocals(gridVocalOn)
        updateTransport()
        // Vocal surfaces show per-track Play/Stop words; refresh the
        // tab she is on so they tell the truth (scroll stays put).
        if (currentTab == Tab.VOCAL || currentTab == Tab.PATTERN) {
            refreshContent()
        }
        setStatus(
            when {
                wasPreview && !player.playing ->
                    "Vocals stopped."
                (wasGrid || wasSongVocals || wasPreview) && player.playing ->
                    "Vocals stopped. The music keeps playing. " +
                        "Press Play Vocals + Music to hear them again."
                player.playing ->
                    "Vocals stopped. The music keeps playing."
                else -> "Vocals are already stopped."
            }
        )
    }

    /**
     * True while a Record Vocals Alone take is counting in or
     * recording: NO music (or vocal preview) may start until she
     * taps Done. This is the whole point of alone mode.
     */
    private fun vocalAloneActive(): Boolean =
        vocalRecordMode == VocalRecordMode.ALONE &&
            (vocalCountingIn || recording)

    private fun togglePlay() {
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — the music stays off until " +
                    "you tap Done — keep this take."
            )
            return
        }
        if (player.playing) {
            player.stopTransport()
            setStatus("Stopped.")
        } else {
            player.play(modeSong, currentPatternIndex)
            setStatus(
                if (modeSong) "Playing the whole song."
                else "Playing pattern \"${pattern.name}\" over and over."
            )
        }
        updateTransport()
    }

    /** Big ▶ Play Pattern / ■ Stop Pattern button with the grid. */
    private fun togglePatternPlay() {
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — the music stays off until " +
                    "you tap Done — keep this take."
            )
            return
        }
        if (player.playing && !modeSong) {
            player.stopTransport()
            setStatus("Stopped.")
        } else {
            modeSong = false
            player.setPatternVocals(gridVocalOn)
            player.play(false, currentPatternIndex)
            setStatus(
                "Playing pattern \"${pattern.name}\" " +
                    "(${pattern.lengthSteps} steps) over and over. " +
                    "Tap squares while it plays — they join in."
            )
        }
        updateTransport()
    }

    /**
     * Big ▶ Play Vocals + Music / ■ Stop Vocals button with the grid,
     * so the vocal tracks can be heard while tapping blocks — no
     * trip to the Vocals tab. Plays the song from the vocal bar.
     */
    private fun togglePlayVocals() {
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — nothing plays until you tap Done."
            )
            return
        }
        if (player.playing && (modeSong || gridVocalOn.isNotEmpty())) {
            // This button stops BOTH, and says so. Stop Vocals alone
            // is its own big button right beside it.
            player.stopTransport()
            gridVocalOn.clear()
            player.setPatternVocals(gridVocalOn)
            setStatus("Vocals and music stopped.")
            updateTransport()
            if (currentTab == Tab.PATTERN) refreshContent()
            return
        }
        playAllVocalsWithMusic()
    }

    /**
     * Play every vocal track with the music, without changing the
     * pattern, the song, or her saved mute settings. With song
     * blocks: the song from the vocal bar. Without blocks: THIS
     * grid pattern cycles with all the tracks on (their buttons
     * show ■ Stop) — the music never just disappears.
     */
    private fun playAllVocalsWithMusic() {
        if (project.vocalClips.isEmpty()) {
            setStatus(
                "No vocal tracks yet. Record one on the Vocals tab — " +
                    "Record Vocals Alone (no music) or Record Over Music — " +
                    "then Play Vocals here plays it with the music."
            )
            return
        }
        stopPreview()
        if (project.blocks.isNotEmpty()) {
            modeSong = true
            player.playSongWithVocals(vocalStartBar, project.stepsPerBar)
            setStatus(
                "Playing vocals + music from bar ${vocalStartBar + 1}. " +
                    "Tap ■ Stop Vocals any time — the music keeps playing."
            )
        } else {
            modeSong = false
            gridVocalOn.clear()
            gridVocalOn.addAll(project.vocalClips.indices)
            player.setPatternVocals(gridVocalOn)
            player.play(false, currentPatternIndex)
            setStatus(
                "Playing vocals + pattern \"${pattern.name}\" on the grid. " +
                    "Tap ■ Stop Vocals any time — the pattern keeps playing."
            )
        }
        updateTransport()
        if (currentTab == Tab.PATTERN || currentTab == Tab.VOCAL) {
            refreshContent()
        }
    }

    /** Button words for one vocal track under the grid. */
    private fun gridVocalButtonText(index: Int): String {
        val clip = project.vocalClips.getOrNull(index) ?: return ""
        val name = VocalTracks.displayName(clip, index)
        return when {
            index in gridVocalOn && player.playing ->
                "■ Stop Vocal Track ${index + 1}: $name"
            index in gridVocalOn ->
                "▶ Play Vocal Track ${index + 1}: $name (on)"
            else -> "▶ Play Vocal Track ${index + 1}: $name"
        }
    }

    /**
     * Play Vocal Track 1/2/3... under the grid: each track plays or
     * stops on its own, with the grid cycling underneath. Several
     * tracks can be on together. Turning one on starts the grid and
     * the chosen tracks together from the top of the cycle, so they
     * land in time; turning one off stops just that track.
     */
    private fun toggleGridVocalTrack(index: Int) {
        val clip = project.vocalClips.getOrNull(index) ?: return
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — nothing plays until you tap Done."
            )
            return
        }
        val name = VocalTracks.displayName(clip, index)
        if (index in gridVocalOn && player.playing) {
            // Per-track Stop: just this track, right now. The grid
            // (and any other vocal tracks) keep playing. Her saved
            // mute setting for the track is not changed.
            gridVocalOn.remove(index)
            player.setPatternVocals(gridVocalOn)
            player.stopPatternVocal(index)
            setStatus(
                "Vocal Track ${index + 1} ($name) stopped." +
                    if (player.playing) " The grid keeps playing." else ""
            )
        } else {
            gridVocalOn.add(index)
            modeSong = false
            player.setPatternVocals(gridVocalOn)
            // Start together from the top of the cycle, in time.
            player.play(false, currentPatternIndex)
            scheduleAutosave()
            setStatus(
                "Playing Vocal Track ${index + 1} ($name) with the " +
                    "grid — it plays again as the grid cycles. " +
                    "Tap it again to stop just that track."
            )
        }
        updateTransport()
    }

    /**
     * Record Whole Mix: grid + every switched-on vocal track play
     * together from the top and the whole mix is recorded exactly
     * as heard (bounce). Tap Done, name it, Save — it lands in
     * My Vocals and in Downloads as a WAV.
     */
    private fun toggleRecordWholeMix() {
        if (recordingMix) {
            finishRecordWholeMix()
            return
        }
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — finish that take first, " +
                    "then record the whole mix."
            )
            return
        }
        if (gridVocalOn.isEmpty() && project.vocalClips.isNotEmpty()) {
            // "All playing together": switch every track on (their
            // buttons show ■ Stop). Saved mutes are not changed.
            gridVocalOn.addAll(project.vocalClips.indices)
        }
        modeSong = false
        recordingMix = true
        // Record multiple tracks together: selected synth songs
        // join grid + vocals in the bounce.
        val synthTogether = synthSongs.filter { it.name in synthSelectedSongs }
        if (synthTogether.isNotEmpty()) player.playSynthSongs(synthTogether)
        player.beginMixCapture(currentPatternIndex, gridVocalOn)
        updateTransport()
        setStatus(
            "Recording the whole mix — grid + " +
                "${gridVocalOn.size} vocal track(s) playing together. " +
                "Tap blocks or keys if you like, it all goes in. " +
                "Tap ■ Done — Save Whole Mix when finished, or " +
                    "■ Stop Vocals to stop just the vocals."
        )
    }

    /** Record the DJ mix (both decks + crossfader) as heard. */
    private fun toggleRecordDjMix() {
        if (recordingDjMix) {
            finishRecordWholeMix()
            refreshContent()
            return
        }
        if (recordingMix) {
            djStatusText?.text =
                "A whole-mix recording is already running. " +
                    "Finish that first. Nothing changed."
            return
        }
        if (player.djMixer.deckA.track == null &&
            player.djMixer.deckB.track == null) {
            djStatusText?.text =
                "Load a track onto a deck first, then record " +
                    "the DJ mix. Nothing changed."
            return
        }
        recordingMix = true
        recordingDjMix = true
        player.beginDjMixCapture()
        refreshContent()
        djStatusText?.text =
            "Recording the DJ mix — play the decks and move " +
                "the crossfader. Tap ■ Done — Save DJ Mix when " +
                "finished. Your song is not changed."
    }

    private fun finishRecordWholeMix() {
        if (!recordingMix) return
        val wasDjMix = recordingDjMix
        recordingMix = false
        recordingDjMix = false
        val wasFull = player.mixCaptureFull
        val pcm = player.finishMixCapture()
        updateTransport()
        if (pcm.isEmpty()) {
            setStatus("Nothing was recorded — the mix was too short.")
            return
        }
        val seconds = pcm.size / 2 / AudioPlayer.SAMPLE_RATE
        if (wasDjMix) {
            val stereo = FloatArray(pcm.size) { pcm[it] / 32768f }
            setStatus(
                "DJ mix recorded: $seconds seconds. Name it, " +
                    "then choose where it goes — into the " +
                    "grid as a sample track, a folder you " +
                    "pick, or app Exports.")
            showSaveDeckAudio("DJ mix", stereo, "DJ mix")
            return
        }
        showTextInput(
            "Name this whole-mix recording — Save",
            "Whole mix bounce",
            false
        ) { name ->
            saveWholeMix(name, pcm)
        }
        setStatus(
            "Whole mix recorded ($seconds seconds" +
                (if (wasFull) ", stopped at the 3-minute limit" else "") +
                "). Name it and tap Save — or Cancel to throw it away. " +
                "The music keeps playing; ■ Stop Vocals stops just " +
                    "the vocals, ■ Stop Pattern stops everything."
        )
    }

    /**
     * Save a deck track / DJ mix where she chooses (3.31):
     * name first, then destination — into the grid as a
     * whole-song Sample Track row, a folder+name she picks
     * on the phone, or the app Exports folder.
     */
    private fun showSaveDeckAudio(
        what: String, stereo: FloatArray, defaultName: String
    ) {
        showTextInput("Name this $what, then Save", defaultName,
            false) { name ->
            val clean = name.ifBlank { defaultName }
            showChoice(
                "Where should \"$clean\" go?",
                listOf(
                    "🎚 Put into the grid as a Sample Track row " +
                        "(plays with the song, blocks you can " +
                        "move/trim/edit)",
                    "📁 Save WAV where I choose (pick folder + name)",
                    "Save WAV in app Exports (and My Vocals)"
                )
            ) { index ->
                when (index) {
                    0 -> putDeckAudioIntoGrid(clean, stereo)
                    1 -> saveDeckAudioWhereChosen(clean, stereo)
                    else -> saveMixBounce(clean, stereo)
                }
            }
        }
    }

    /** Folder+name picker (SAF create document), WAV bytes. */
    private fun saveDeckAudioWhereChosen(
        name: String, stereo: FloatArray
    ) {
        val clean = safeFileName(name)
        pendingDjSaveName = clean
        Thread({
            try {
                pendingDjSaveBytes =
                    EngineBridge.writeWav(stereo, 2)
                handler.post {
                    val intent = Intent(
                        Intent.ACTION_CREATE_DOCUMENT)
                    intent.addCategory(Intent.CATEGORY_OPENABLE)
                    intent.type = "audio/wav"
                    intent.putExtra(
                        Intent.EXTRA_TITLE, "$clean.wav")
                    try {
                        @Suppress("DEPRECATION")
                        startActivityForResult(
                            intent, REQUEST_DJ_SAVE_FILE)
                        setStatus(
                            "Pick the folder and name for " +
                                "\"$clean.wav\", then tap Save.")
                    } catch (e: Exception) {
                        setStatus(
                            "No folder picker opened on this " +
                                "phone: ${e.message}. Nothing " +
                                "was saved.")
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    setStatus(
                        "That could not be saved: ${e.message}")
                }
            }
        }, "dj-save-wav").apply { isDaemon = true }.start()
    }

    /**
     * Put deck audio into the grid as a whole-song Sample
     * Track row. Pattern/notes are NOT touched; Undo removes
     * it. The WAV lives in the clips folder like other clips.
     */
    private fun putDeckAudioIntoGrid(
        name: String, stereo: FloatArray
    ) {
        val clean = safeFileName(name)
        sampleEditBefore()
        Thread({
            try {
                val fileName = uniqueMediaName(
                    clipsDir(), "$clean.wav")
                File(clipsDir(), fileName).writeBytes(
                    EngineBridge.writeWav(stereo, 2))
                handler.post {
                    clipAudio[fileName] = stereo
                    val row = SampleTracks.addTrack(
                        project, clean, fileName,
                        stereo.size / 2.0 /
                            AudioPlayer.SAMPLE_RATE)
                    sampleEditAfter()
                    setStatus(
                        "Sample track \"${row.name}\" is in " +
                            "the grid as its own row, playing " +
                            "with the whole song. Move, trim, " +
                            "volume and effects are on the " +
                            "Grid page under Sample Tracks. " +
                            "Your pattern was not changed; " +
                            "Undo removes the row.")
                    if (currentTab == Tab.DJ) {
                        djStatusText?.text =
                            "Put into the grid as sample " +
                                "track \"${row.name}\". Exit " +
                                "the decks to see its row."
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    setStatus(
                        "That could not go into the grid: " +
                            "${e.message}. Nothing changed.")
                }
            }
        }, "dj-to-grid").apply { isDaemon = true }.start()
    }

    private fun saveMixBounce(name: String, stereo: FloatArray) {
        val pcm = ShortArray(stereo.size) {
            (com.bunny.cryptwave.engine.OutputStage.softLimitSample(stereo[it]) * 32767f).toInt().toShort()
        }
        saveWholeMix(name, pcm)
    }

    /** Save a bounce: My Vocals + exports + Downloads, one WAV. */
    private fun saveWholeMix(name: String, pcm: ShortArray) {
        try {
            val samples = FloatArray(pcm.size) { pcm[it] / 32768f }
            val fileName = uniqueMediaName(
                vocalsDir(), safeFileName(name) + ".wav"
            )
            val bytes = EngineBridge.writeWav(samples, 2)
            File(vocalsDir(), fileName).writeBytes(bytes)
            val exportFile = File(exportsDir(), fileName)
            exportFile.writeBytes(bytes)
            lastExportFile = exportFile
            lastExportMime = "audio/wav"
            val folderWords = copyToChosenFolder(
                SaveKind.VOCALS, File(vocalsDir(), fileName)
            )
            val inFolder = folderWords.startsWith("also saved")
            val inDownloads = if (inFolder) false
                else copyToDownloads(exportFile, "audio/wav")
            setStatus(
                "Whole mix saved as \"$fileName\" in My Vocals" +
                    when {
                        inFolder -> ", $folderWords."
                        inDownloads -> " and in Downloads/StaticBlackDAW." +
                            if (folderWords.isEmpty()) "" else " $folderWords"
                        else -> "." +
                            if (folderWords.isEmpty()) "" else " $folderWords"
                    } +
                    " Rename or export it any time from My Vocals."
            )
        } catch (e: Exception) {
            setStatus("Saving the whole mix failed: ${e.message}")
        }
    }

    private fun showModeChoice() {
        showChoice(
            "What should Play play?",
            listOf(
                "Pattern — repeat the current pattern",
                "Song — play the whole song from the Song tab"
            )
        ) { index ->
            modeSong = index == 1
            player.setMode(modeSong, currentPatternIndex)
            updateTransport()
            scheduleAutosave()
            savePreferences()
            setStatus(if (modeSong) "Play will play the whole song." else "Play will repeat the current pattern.")
        }
    }

    // =====================================================================
    // Record My Keys: pick a row, tap Record, play keys, tap Done.
    // The chart fills in and then plays from the chart. Works with the
    // music playing (place = playhead) and with nothing playing
    // (place = tempo timing from when recording started).
    // =====================================================================

    private fun recordMyKeysButtonText(): String = when {
        recordCountingIn -> "Counting in... (tap to cancel)"
        recordMyKeysActive -> "■ Done — put it in the chart"
        else -> "● Record My Keys"
    }

    /**
     * The Record My Keys bar used on Keys and Pattern: the big button,
     * the row picker (obvious chips, picked row highlighted), and the
     * plain options. [compact] drops the options row (pop-up strip has
     * its own options button; space there belongs to the keys).
     */
    private fun buildRecordMyKeysBar(compact: Boolean = false, panel: Boolean = false): View {
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        val recordButton = btn(recordMyKeysButtonText(), 19f) {
            onRecordMyKeysButton()
        }
        recordButton.setTypeface(recordButton.typeface, Typeface.BOLD)
        val recordHeight = if (compact) 56 else 64
        recordButton.minHeight = dp(recordHeight)
        recordButton.minimumHeight = dp(recordHeight)
        if (recordMyKeysActive) {
            styleButton(recordButton, CryptColors.RED, CryptColors.RED)
        } else {
            styleButton(recordButton, CryptColors.RED_DARK, CryptColors.RED)
        }
        if (recordMyKeysActive && !recordCountingIn) {
            val cancelButton = btn("Cancel take", 17f) { cancelRecordMyKeys() }
            column.addView(stretchRow(recordButton, cancelButton))
        } else {
            column.addView(
                recordButton,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(recordHeight)
                ).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
            )
        }
        if (!compact) column.addView(
            label(
                if (recordMyKeysActive) {
                    "Recording into row ${selectedChannelIndex + 1} " +
                        "(${channel.displayName()}). Play the keys — " +
                        "tap another row any time to play that row's sound."
                } else {
                    "1. Pick a row  2. Tap Record My Keys  3. Play keys  " +
                        "4. Tap Done — it fills the chart and plays it back."
                },
                16f, bold = true
            )
        )
        column.addView(buildRowPicker(panel))
        if (!compact) {
            val optionsRow = LinearLayout(this)
            optionsRow.orientation = LinearLayout.HORIZONTAL
            optionsRow.gravity = Gravity.CENTER_VERTICAL
            val countInButton = btn(
                "Count-in: ${if (recordCountIn) "On" else "Off"}", 16f
            ) {
                recordCountIn = !recordCountIn
                savePreferences()
                refreshRecordSurfaces()
                setStatus(
                    if (recordCountIn) {
                        "Count-in on: 4 clicks before recording starts, so you can get ready."
                    } else {
                        "Count-in off: recording starts the moment you tap Record My Keys."
                    }
                )
            }
            setButtonActive(countInButton, recordCountIn)
            val tidyButton = btn("Tidy timing: ${tidyTimingName()} ▾", 16f) {
                showTidyTimingChoice()
            }
            val modeButton = btn("${recordMode.displayName} ▾", 16f) {
                showRecordModeChoice()
            }
            optionsRow.addView(countInButton)
            optionsRow.addView(tidyButton)
            optionsRow.addView(modeButton)
            if (lastTake != null && !recordMyKeysActive) {
                optionsRow.addView(btn("Undo Last Take", 16f) { undoLastTake() })
            }
            val optionsScroll = HorizontalScrollView(this)
            optionsScroll.isHorizontalScrollBarEnabled = false
            optionsScroll.addView(optionsRow)
            column.addView(optionsScroll)
            column.addView(
                hint(
                    "${recordMode.plainWords}. Tidy timing Light gently " +
                        "nudges notes toward the blocks; Off keeps them " +
                        "exactly as played. Works playing or not playing."
                )
            )
        }
        return column
    }

    /**
     * Obvious row picker: one chip per chart row, picked row lit up.
     * Tapping a row picks it and plays its instrument, so she hears
     * the sound the keys will make. Re-highlights in place — no
     * rebuild, so scroll and any held keys stay exactly as they are.
     */
    private fun buildRowPicker(panel: Boolean = false): View {
        val chipsRow = LinearLayout(this)
        chipsRow.orientation = LinearLayout.HORIZONTAL
        chipsRow.gravity = Gravity.CENTER_VERTICAL
        for ((index, eachChannel) in pattern.channels.withIndex()) {
            val chip = btn(rowChipText(index), 16f) { pickRow(index) }
            chip.minWidth = dp(104)
            chip.minimumWidth = dp(104)
            styleRowChip(chip, index)
            (if (panel) panelRowChips else tabRowChips).add(index to chip)
            chipsRow.addView(
                chip,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(60)
                ).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
            )
        }
        val scroll = HorizontalScrollView(this)
        scroll.isHorizontalScrollBarEnabled = false
        scroll.addView(chipsRow)
        return scroll
    }

    private fun rowChipText(index: Int): String {
        val eachChannel = pattern.channels.getOrNull(index)
        val name = eachChannel?.displayName() ?: "Row ${index + 1}"
        return if (index == selectedChannelIndex) "▶ ${index + 1}. $name"
        else "${index + 1}. $name"
    }

    private fun styleRowChip(chip: Button, index: Int) {
        if (index == selectedChannelIndex) {
            styleButton(chip, CryptColors.RED, CryptColors.RED)
            chip.setTypeface(chip.typeface, Typeface.BOLD)
        } else {
            styleButton(chip, CryptColors.PANEL, CryptColors.channelColor(index))
            chip.setTypeface(chip.typeface, Typeface.NORMAL)
        }
    }

    /** Re-highlight every picker chip and Pattern row name in place. */
    private fun highlightPickedRow() {
        for ((chipIndex, chip) in tabRowChips + panelRowChips) {
            chip.text = rowChipText(chipIndex)
            styleRowChip(chip, chipIndex)
        }
        for ((rowIndex, nameButton) in stepChannelButtons.withIndex()) {
            if (nameButton != null) {
                nameButton.text =
                    (if (rowIndex == selectedChannelIndex) "▶ " else "") +
                        "${rowIndex + 1}. " +
                        (pattern.channels.getOrNull(rowIndex)?.displayName() ?: "")
                setButtonActive(nameButton, rowIndex == selectedChannelIndex)
            }
        }
    }

    /** Pick the row the keys play (and record into). Heard right away. */
    private fun pickRow(index: Int) {
        selectedChannelIndex = RecordMyKeys.clampRow(index, pattern.channels.size)
        if (stepInputOn) stepInput.channelIndex = selectedChannelIndex
        highlightPickedRow()
        savePreferences()
        // The row's own instrument sounds, playing or not, so the pick
        // is heard before a single key is pressed. This preview is
        // never captured into a take.
        val picked = channel
        previewNote(picked.instrument, picked.instrument.defaultMidi, selectedChannelIndex)
        setStatus(
            "Row ${selectedChannelIndex + 1} (${picked.displayName()}) picked. " +
                if (recordMyKeysActive) {
                    "Keys now play and record this row's sound."
                } else {
                    "Tap Record My Keys and play — it fills this row."
                }
        )
    }

    private fun tidyTimingName(): String = when (quantizeStrength) {
        QuantizeStrength.LIGHT -> "Light"
        QuantizeStrength.OFF -> "Off"
        QuantizeStrength.FULL -> "Full"
    }

    private fun showTidyTimingChoice() {
        showChoice(
            "Tidy timing — how exactly should played notes land on blocks?",
            listOf(
                "Light — gentle tidy toward the blocks (normal)",
                "Off — exactly as played, no tidying",
                "Full — snap right onto the blocks"
            )
        ) { index ->
            quantizeStrength = listOf(
                QuantizeStrength.LIGHT, QuantizeStrength.OFF, QuantizeStrength.FULL
            )[index]
            savePreferences()
            refreshRecordSurfaces()
            setStatus("Tidy timing: ${tidyTimingName()}.")
        }
    }

    private fun showRecordModeChoice() {
        showChoice(
            "When you tap Done, what happens to notes already in the row?",
            RecordMyKeysMode.values().map { it.plainWords }
        ) { index ->
            recordMode = RecordMyKeysMode.values()[index]
            savePreferences()
            refreshRecordSurfaces()
            setStatus(recordMode.plainWords + ".")
        }
    }

    /** Rebuild the tab + pop-up so every Record surface agrees. Scroll stays. */
    private fun refreshRecordSurfaces() {
        refreshContent()
        if (keyboardPanelOpen) {
            refreshKeyboardPanel()
            applyKeyboardPanelHeight(animate = false)
        }
        updateTransport()
    }

    private fun onRecordMyKeysButton() {
        when {
            recordCountingIn -> cancelRecordMyKeys()
            recordMyKeysActive -> finishRecordMyKeys()
            else -> startRecordMyKeys()
        }
    }

    private fun startRecordMyKeys(overSongBar: Int? = null) {
        if (synthGridRecording) {
            setStatus(
                "Recording synth keys to the grid — tap ■ Stop " +
                    "on the Synth tab first."
            )
            return
        }
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone right now — tap Done on the " +
                    "Vocals tab first, then record keys."
            )
            return
        }
        if (stepInputOn) {
            stepInputOn = false
            setStatus("Step Input turned off — Record My Keys is doing the filling now.")
        }
        recordGeneration++
        val generation = recordGeneration
        recordMyKeysActive = true
        capturedKeys.clear()
        recordingNotes.clear()
        recordPatternIndex = currentPatternIndex
        recordWasSongMode = overSongBar != null || (player.playing && modeSong)
        recordStartSongBar = overSongBar
        lastBeatHeard = -1
        // From the Pattern chart there are no keys on screen: pop the
        // keyboard up over the chart so she can just play.
        if (currentTab == Tab.PATTERN && !keyboardPanelOpen) {
            openKeyboardPanel()
        }
        if (recordCountIn) {
            recordCountingIn = true
            val beatMs = (60000.0 / project.bpm.coerceIn(40.0, 240.0)).toLong()
            setStatus("Count-in... get ready to play!")
            for (beat in 0 until 4) {
                handler.postDelayed({
                    if (generation != recordGeneration || !recordCountingIn) {
                        return@postDelayed
                    }
                    previewNote(InstrumentId.RIM, if (beat == 0) 84 else 72)
                    setStatus("Count-in: ${beat + 1} of 4...")
                }, beat * beatMs)
            }
            handler.postDelayed({
                if (generation != recordGeneration || !recordMyKeysActive) {
                    return@postDelayed
                }
                recordCountingIn = false
                startSongForRecordIfAsked()
                recordStartedAtMs = SystemClock.elapsedRealtime()
                refreshRecordSurfaces()
                setStatus(
                    "Go! Play the keys — row ${selectedChannelIndex + 1} " +
                        "(${channel.displayName()}). Tap Done when finished."
                )
            }, 4 * beatMs)
        } else {
            recordCountingIn = false
            startSongForRecordIfAsked()
            recordStartedAtMs = SystemClock.elapsedRealtime()
            setStatus(
                "Recording — play the keys! Row ${selectedChannelIndex + 1} " +
                    "(${channel.displayName()}), pattern \"${pattern.name}\". " +
                    "Tap Done when finished."
            )
        }
        refreshRecordSurfaces()
    }

    /** Music + vocal tracks start together with key capture. */
    private fun startSongForRecordIfAsked() {
        val bar = recordStartSongBar ?: return
        recordStartSongBar = null
        // Music + vocals sound for the take whatever her saved
        // mutes say — playback only, settings untouched.
        if (project.blocks.isEmpty()) {
            player.setPatternVocals(project.vocalClips.indices.toSet())
        }
        player.playForRecordingOver(
            bar, project.stepsPerBar,
            songMode = project.blocks.isNotEmpty(),
            patternIdx = currentPatternIndex
        )
        updateTransport()
    }

    /**
     * Bidirectional: play keys over the vocals + music. Goes to Keys,
     * count-in if on, then song and capture start together.
     */
    private fun recordKeysOverVocals() {
        if (recordMyKeysActive) {
            setStatus("Already recording keys — tap Done when finished.")
            return
        }
        showTab(Tab.KEYS)
        startRecordMyKeys(overSongBar = vocalStartBar)
        setStatus(
            "Recording keys over the music and vocal tracks. " +
                "Pick a row, play, tap Done — chart fills, song replays with vocals."
        )
    }

    private fun cancelRecordMyKeys() {
        recordGeneration++
        recordMyKeysActive = false
        recordCountingIn = false
        capturedKeys.clear()
        recordingNotes.clear()
        refreshRecordSurfaces()
        setStatus("Take cancelled. The chart is exactly as it was.")
    }

    /**
     * Done: fill the chart from the take, then play it back from the
     * chart (pattern from the start), so what she hears is what got
     * written down — not her live fingers.
     */
    private fun finishRecordMyKeys() {
        // Keys still held down count, up to now.
        val nowMs = SystemClock.elapsedRealtime()
        for ((midi, held) in recordingNotes.toList()) {
            captureHeldNote(midi, held, nowMs)
            val heldChannel = pattern.channels.getOrNull(held.channelIndex)
            player.liveNoteOff(heldChannel?.instrument ?: channel.instrument, midi)
        }
        recordingNotes.clear()
        recordGeneration++
        recordMyKeysActive = false
        recordCountingIn = false
        val targetPattern = project.patterns.getOrNull(recordPatternIndex) ?: pattern
        val take = RecordMyKeys.applyTake(
            project, targetPattern, capturedKeys.toList(), recordMode,
            quantizeStrength,
            "My Keys take ${passCount + 1} — ${channelLabel(selectedChannelIndex)}"
        )
        capturedKeys.clear()
        if (take == null) {
            refreshRecordSurfaces()
            setStatus(
                "No keys were played, so nothing changed. " +
                    "Tap Record My Keys and play some keys first."
            )
            return
        }
        passCount++
        lastTake = take
        lastTakePatternIndex = recordPatternIndex
        scheduleAutosave()
        // Play from the chart. If the take was played over the song,
        // replay the song so the new chart notes and the vocal tracks
        // are heard together; otherwise repeat just this pattern.
        currentPatternIndex = recordPatternIndex
            .coerceIn(0, project.patterns.size - 1)
        player.syncLivePattern(pattern)
        if (recordWasSongMode && project.blocks.isNotEmpty()) {
            modeSong = true
            player.play(true, currentPatternIndex)
        } else {
            modeSong = false
            player.setMode(false, currentPatternIndex)
            player.play(false, currentPatternIndex)
        }
        // Show the filled chart. Scroll positions are remembered per
        // tab, so nothing jumps; the pop-up keys stay up if they were up.
        if (currentTab != Tab.PATTERN) {
            showTab(Tab.PATTERN)
        } else {
            refreshContent()
        }
        if (keyboardPanelOpen) {
            refreshKeyboardPanel()
            applyKeyboardPanelHeight(animate = false)
        }
        updateTransport()
        setStatus(
            "Done! ${take.addedCount} notes put into the chart " +
                "(\"${targetPattern.name}\", ${recordMode.displayName.lowercase()}). " +
                if (recordWasSongMode && project.blocks.isNotEmpty()) {
                    "Now playing the song from the chart, vocals and all. "
                } else {
                    "Now playing it from the chart. "
                } +
                "Undo Last Take is there if you don't like it."
        )
    }

    private fun undoLastTake() {
        val take = lastTake ?: run {
            setStatus("No take to undo yet. Record My Keys first.")
            return
        }
        val targetPattern = project.patterns.getOrNull(lastTakePatternIndex) ?: pattern
        val gridTake = lastSynthGridTake
        if (gridTake != null && gridTake.applied === take &&
            lastSynthGridPatternIndex == lastTakePatternIndex
        ) {
            // Synth-to-grid take: blocks out, and its new row too
            // when left empty.
            if (SynthGridRecord.undoSynthTake(project, targetPattern, gridTake)) {
                selectedChannelIndex = RecordMyKeys.clampRow(
                    selectedChannelIndex, targetPattern.channels.size
                )
            }
            lastSynthGridTake = null
        } else {
            RecordMyKeys.undoTake(project, targetPattern, take)
        }
        lastTake = null
        scheduleAutosave()
        refreshRecordSurfaces()
        setStatus(
            "Undid \"${take.name}\". " +
                if (take.removedByChannel.isNotEmpty()) {
                    "The old notes are back in the row."
                } else {
                    "Earlier notes are untouched."
                }
        )
    }

    /** Keep one finished key press for the take. */
    private fun captureHeldNote(midi: Int, held: RecordingNote, upAtMs: Long) {
        val targetPattern = project.patterns.getOrNull(recordPatternIndex) ?: pattern
        capturedKeys.add(
            CapturedKey(
                channelIndex = held.channelIndex,
                midi = midi,
                velocity = held.velocity,
                startStep = held.startStepFloat,
                lengthSteps = RecordMyKeys.heldSteps(
                    upAtMs - held.downAtMs, project.bpm, targetPattern.lengthSteps
                )
            )
        )
    }

    private fun changeBpm(delta: Int) {
        project.bpm = (project.bpm + delta).coerceIn(40.0, 240.0)
        updateTransport()
        scheduleAutosave()
    }

    // =====================================================================
    // Shared drop-downs and selection helpers
    // =====================================================================

    private fun showPatternChoice() {
        val options = project.patterns.mapIndexed { index, eachPattern ->
            "${index + 1}. ${eachPattern.name} (${eachPattern.lengthSteps} steps)"
        }
        showChoice("Choose a pattern", options) { index ->
            selectPattern(index)
            if (currentTab == Tab.PATTERN || currentTab == Tab.PIANO || currentTab == Tab.SONG) {
                refreshContent()
            }
        }
    }

    /**
     * The grid pattern changes ONLY here, and only from her own
     * tap on a pattern name / Add / Duplicate / Load loop — never
     * from recording, navigation, rotation or restore.
     */
    private fun selectPattern(index: Int) {
        applyGridViewState(
            gridViewState().manualSelect(index, project.patterns.size)
        )
        pianoPage = 0
        player.setPattern(currentPatternIndex)
        updateTransport()
        autosave()
        savePreferences()
        setStatus("Pattern \"${pattern.name}\" chosen.")
    }

    private fun showChannelChoice(onPicked: (() -> Unit)? = null) {
        val options = pattern.channels.mapIndexed { index, eachChannel ->
            "${index + 1}. ${eachChannel.displayName()}" +
                if (index == selectedChannelIndex) "  (chosen now)" else ""
        }
        showChoice("Choose a channel", options) { index ->
            selectedChannelIndex = index
            if (stepInputOn) stepInput.channelIndex = index
            setStatus(
                "${channelLabel(selectedChannelIndex)} chosen. " +
                    "Keys, Piano Roll and Mixer now work on this channel."
            )
            if (onPicked != null) onPicked() else refreshContent()
        }
    }

    /**
     * Instrument picker: plain categories, tap a sound to hear it and use it.
     * The picker stays open so Bunny can try sounds; Close when happy.
     * [onPick] runs on every tap (apply + preview handled by caller or here).
     */
    private fun showInstrumentPicker(
        title: String,
        current: InstrumentId,
        previewChannelIndex: Int = -1,
        onClose: (() -> Unit)? = null,
        onPick: (InstrumentId) -> Unit
    ) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label(title, 20f, bold = true))
        column.addView(hint("Tap a sound to hear it and use it. Close when you like it."))
        val searchInput = EditText(this)
        searchInput.hint = "Search sounds (try: kick, dark, choir, guitar)"
        searchInput.textSize = 18f
        searchInput.setTextColor(CryptColors.TEXT)
        searchInput.setHintTextColor(CryptColors.MUTED)
        searchInput.minHeight = dp(60)
        column.addView(searchInput)
        val listColumn = LinearLayout(this)
        listColumn.orientation = LinearLayout.VERTICAL
        val listScroll = ScrollView(this)
        listScroll.addView(listColumn)
        var chosen = current
        var currentCategory: InstrumentCategory? = null
        fun fillList(category: InstrumentCategory?) {
            currentCategory = category
            listColumn.removeAllViews()
            val query = searchInput.text.toString().trim().lowercase()
            val instruments = InstrumentId.values().filter {
                (category == null || it.category == category) &&
                    (query.isEmpty() ||
                        it.displayName.lowercase().contains(query) ||
                        it.category.displayName.lowercase().contains(query))
            }
            if (instruments.isEmpty()) {
                listColumn.addView(
                    hint("No sounds match \"$query\". Try a shorter word, like \"kick\" or \"dark\".")
                )
            }
            var lastCategory: InstrumentCategory? = null
            for (inst in instruments) {
                if (category == null && inst.category != lastCategory) {
                    lastCategory = inst.category
                    listColumn.addView(label(inst.category.displayName, 18f, bold = true))
                }
                val button = btn(
                    Names.instrument(inst) + if (inst == chosen) "  (sound now)" else "",
                    18f
                ) {
                    chosen = inst
                    onPick(inst)
                    fillList(category)
                    val midi = if (previewChannelIndex >= 0 &&
                        pattern.channels.getOrNull(previewChannelIndex)?.sampleFileName != null
                    ) {
                        pattern.channels[previewChannelIndex].sampleRootMidi
                    } else {
                        inst.defaultMidi
                    }
                    previewNote(inst, midi, previewChannelIndex)
                }
                button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setButtonActive(button, inst == chosen)
                listColumn.addView(
                    button,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(60)
                    ).apply { setMargins(0, dp(3), 0, dp(3)) }
                )
            }
        }
        val categoryRow = LinearLayout(this)
        categoryRow.orientation = LinearLayout.HORIZONTAL
        val categoryButtons = mutableListOf<Button>()
        val categories: List<InstrumentCategory?> =
            listOf(null) + InstrumentCategory.values().toList()
        for (cat in categories) {
            val button = btn(cat?.displayName ?: "All", 16f) {
                for (b in categoryButtons) setButtonActive(b, b == it)
                fillList(cat)
            }
            button.minWidth = dp(110)
            button.minimumWidth = dp(110)
            categoryButtons.add(button)
            categoryRow.addView(
                button,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(56)
                ).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
            )
        }
        setButtonActive(categoryButtons[0], true)
        searchInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                fillList(currentCategory)
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        val categoryScroll = HorizontalScrollView(this)
        categoryScroll.isHorizontalScrollBarEnabled = false
        categoryScroll.addView(categoryRow)
        column.addView(categoryScroll)
        fillList(null)
        column.addView(
            listScroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val closeButton = btn("Close — keep this sound", 18f) {
            dialog.dismiss()
            if (onClose != null) onClose() else refreshContent()
        }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, 0)
            }
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    /** Visible instrument drop-down — swapping a channel's sound, notes stay. */
    private fun showInstrumentChoice(channelIndex: Int) {
        val target = pattern.channels[channelIndex]
        showInstrumentPicker(
            "Choose the sound for channel ${channelIndex + 1} (notes stay the same)",
            target.instrument,
            previewChannelIndex = channelIndex
        ) { inst ->
            val fresh = Channel.defaultFor(inst)
            target.instrument = inst
            target.shape = fresh.shape.copy()
            target.drive = fresh.drive; target.cutoff = fresh.cutoff
            target.delaySend = fresh.delaySend; target.reverbSend = fresh.reverbSend
            target.chorusSend = fresh.chorusSend
            selectedChannelIndex = channelIndex
            setStatus(
                "Channel ${channelIndex + 1} now sounds like " +
                    "${Names.instrument(inst)}, with its main sound as designed. " +
                    "Notes did not change. Tweak it in Shape Sound."
            )
            scheduleAutosave()
        }
    }

    // ---- Channel rows: add / duplicate / remove / rename (song-wide) ----

    // Rows are UNCAPPED (Bunny, Dec 16 2026): add, duplicate and remove
    // as many channel rows as she wants. No limit, no count label.
    private fun addChannel(instrument: InstrumentId, copyFromIndex: Int = -1) {
        selectedChannelIndex = if (copyFromIndex >= 0) {
            ChannelRows.duplicate(project, copyFromIndex, currentPatternIndex)
        } else {
            ChannelRows.add(project, instrument)
        }
        if (selectedChannelIndex < 0) {
            selectedChannelIndex = 0
            return
        }
        player.syncLivePattern(pattern)
        scheduleAutosave()
        refreshContent()
        setStatus(
            "Channel ${selectedChannelIndex + 1} added: " +
                "${channelLabel(selectedChannelIndex)}. " +
                "It is in every pattern, ready for blocks. " +
                "Add as many channels as you want."
        )
        previewNote(channel.instrument, channel.instrument.defaultMidi, selectedChannelIndex)
    }

    private fun uniqueChannelName(base: String): String {
        val existing = pattern.channels.map { it.displayName() }.toSet()
        if (base !in existing) return base
        var n = 2
        while ("$base $n" in existing) n++
        return "$base $n"
    }

    private fun showAddChannel() {
        var addedIndex = -1
        showInstrumentPicker(
            "Add a channel — tap a sound to add it. Add as many as you want.",
            InstrumentId.BASS,
            onClose = {
                if (addedIndex >= 0) {
                    selectedChannelIndex = addedIndex
                    scheduleAutosave()
                    refreshContent()
                    setStatus(
                        "Channel ${addedIndex + 1} added: " +
                            "${channelLabel(addedIndex)}. It is in every pattern."
                    )
                } else {
                    refreshContent()
                }
            }
        ) { inst ->
            if (addedIndex < 0) {
                addedIndex = ChannelRows.add(project, inst)
                selectedChannelIndex = addedIndex
                player.syncLivePattern(pattern)
            } else {
                for (eachPattern in project.patterns) {
                    eachPattern.channels.getOrNull(addedIndex)?.instrument = inst
                }
                player.syncLivePattern(pattern)
            }
            previewNote(inst, inst.defaultMidi, addedIndex)
        }
    }

    private fun duplicateChannel(index: Int) {
        if (index !in pattern.channels.indices) return
        addChannel(pattern.channels[index].instrument, copyFromIndex = index)
    }

    private fun removeChannel(index: Int) {
        if (index !in pattern.channels.indices) return
        if (!ChannelRows.canRemove(project, index)) {
            setStatus(
                "This is the last channel row, so it cannot be removed. " +
                    "A song needs at least one channel. " +
                    "Tap \uFF0B Add Channel to add more rows."
            )
            return
        }
        val labelText = channelLabel(index)
        val noteCount = ChannelRows.noteCount(project, index)
        val noteWords = when (noteCount) {
            0 -> "It has no notes in it."
            1 -> "It has 1 note in the song, and that note will go too."
            else -> "It has $noteCount notes in the song, and those notes will go too."
        }
        showConfirm(
            "Remove this channel row?",
            "Remove \"$labelText\" from every pattern? $noteWords " +
                "This cannot be undone.",
            "Yes, remove it"
        ) {
            if (!ChannelRows.remove(project, index)) return@showConfirm
            // Keep her place: rows below move up one, so the chosen row
            // follows its sound instead of jumping somewhere else.
            if (selectedChannelIndex > index) selectedChannelIndex--
            selectedChannelIndex = selectedChannelIndex.coerceIn(
                0, pattern.channels.size - 1)
            if (stepInput.channelIndex > index) stepInput.channelIndex--
            stepInput.channelIndex = stepInput.channelIndex.coerceIn(
                0, pattern.channels.size - 1)
            player.syncLivePattern(pattern)
            scheduleAutosave()
            refreshContent()
            setStatus(
                "\"$labelText\" removed. ${pattern.channels.size} " +
                    if (pattern.channels.size == 1) "channel row left."
                    else "channel rows left."
            )
        }
    }

    private fun renameChannel(index: Int) {
        val target = pattern.channels[index]
        showTextInput(
            "Name for channel ${index + 1}",
            target.displayName(), false
        ) { name ->
            for (eachPattern in project.patterns) {
                eachPattern.channels.getOrNull(index)?.name = name
            }
            scheduleAutosave()
            refreshContent()
            setStatus("Channel ${index + 1} is now called \"$name\".")
        }
    }

    // ---- My Sounds (saved sound presets, reusable across songs) ----

    private fun mySoundsFile(): File = File(filesDir, "my_sounds.json")

    private fun loadMySounds() {
        try {
            val file = mySoundsFile()
            if (file.exists()) {
                mySounds.clear()
                mySounds.addAll(ProjectIO.loadUserSoundPresets(file.readText()))
            }
        } catch (e: Exception) {
            // Broken My Sounds file: start empty, song still works.
        }
    }

    private fun saveMySounds() {
        try {
            mySoundsFile().writeText(ProjectIO.saveUserSoundPresets(mySounds))
        } catch (e: Exception) {
            // ignore
        }
    }

    /** Our own bundled rendered sounds from assets (licence-clean, ours). */
    private fun loadBundledSamples(): Map<InstrumentId, Pair<FloatArray, Int>> {
        val result = mutableMapOf<InstrumentId, Pair<FloatArray, Int>>()
        try {
            val names = assets.list("bundled") ?: return result
            for (name in names) {
                // File names look like DARK_PIANO_60.wav (instrument_rootMidi).
                val base = name.removeSuffix(".wav")
                val split = base.lastIndexOf('_')
                if (split <= 0) continue
                val inst = try {
                    InstrumentId.valueOf(base.substring(0, split))
                } catch (e: IllegalArgumentException) {
                    continue
                }
                val root = base.substring(split + 1).toIntOrNull() ?: continue
                val bytes = assets.open("bundled/$name").use { it.readBytes() }
                val mono = AudioTools.decodeWavToMono48k(bytes)
                if (mono.isNotEmpty()) result[inst] = mono to root
            }
        } catch (e: Exception) {
            // No bundled sounds: synth voices play instead.
        }
        return result
    }

    // ---- Shape Sound: per-channel distortion / pitch / tone / more ----

    /** One sound's own volume: big slider, heard live, saved with the song. */
    private fun showChannelVolume(channelIndex: Int) {
        selectedChannelIndex = channelIndex
        val target = pattern.channels[channelIndex]
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label("Volume — ${channelLabel(channelIndex)}", 20f, bold = true))
        column.addView(
            hint(
                "Every sound has its own volume. This changes only this row, " +
                    "is heard while the pattern plays, and is saved with the song. " +
                    "For one single hit, hold its block and use Volume there."
            )
        )
        fun hear() {
            if (!player.playing) {
                previewNote(
                    target.instrument,
                    if (target.sampleFileName != null) target.sampleRootMidi
                    else target.instrument.defaultMidi,
                    channelIndex
                )
            }
        }
        column.addView(btn("▶ Hear This Sound", 18f) { hear() })
        column.addView(sliderRow(
            "Volume — ${target.displayName()}",
            KeyboardLayout.volumeGainToPercent(target.volume).coerceAtMost(100),
            { "$it%" },
            onRelease = { hear() }
        ) { percent -> target.volume = KeyboardLayout.volumePercentToGain(percent) })
        column.addView(btn("Close", 18f) {
            dialog.dismiss()
            scheduleAutosave()
            refreshContent()
        })
        dialog.setContentView(column)
        dialog.show()
    }

    private fun showShapeSound(channelIndex: Int) {
        selectedChannelIndex = channelIndex
        val target = pattern.channels[channelIndex]
        val shape = target.shape
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label("Main Sound — ${channelLabel(channelIndex)}", 20f, bold = true))
        column.addView(
            hint(
                "Main sound = how every new block on this row starts. " +
                    "Move a slider and hear it change while the pattern plays. " +
                    "Blocks with their own tweak (★) keep their tweak on top."
            )
        )
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        fun hear() {
            if (!player.playing) {
                previewNote(
                    target.instrument,
                    if (target.sampleFileName != null) target.sampleRootMidi
                    else target.instrument.defaultMidi,
                    channelIndex
                )
            }
        }
        val hearButton = btn("▶ Hear This Sound", 18f) { hear() }
        controls.addView(hearButton)
        // V3.3 paid tools: one-tap shaping macros (more adjustments, fast).
        controls.addView(label("One-tap shaping — StaticBlack DAW tools", 17f, bold = true))
        controls.addView(
            hint("Tap a shaping style and hear it straight away. " +
                "Every slider below still works on top of it.")
        )
        for (macro in com.bunny.cryptwave.engine.PaidTools.MACROS) {
            controls.addView(btn("✦ ${macro.name} — ${macro.blurb}", 16f) {
                macro.apply(target)
                scheduleAutosave()
                setStatus("${macro.name} shaping applied to ${channelLabel(channelIndex)}.")
                hear()
            })
        }

        // This sound's own volume first, where Bunny can always see it.
        // Heard live while the pattern plays; previewed on slider release.
        controls.addView(sliderRow(
            "Volume — this sound only",
            KeyboardLayout.volumeGainToPercent(target.volume).coerceAtMost(100),
            { "$it%" },
            onRelease = { hear() }
        ) { percent -> target.volume = KeyboardLayout.volumePercentToGain(percent) })
        controls.addView(
            hint("Every sound has its own volume. This one changes only " +
                "${channelLabel(channelIndex)} and is saved with the song.")
        )
        // Main shaping controls.
        controls.addView(label("Main shaping", 18f, bold = true))
        val distTypeButton = btn(
            "Distortion kind: ${shape.distortionType.displayName} ▾", 17f
        ) { button ->
            showChoice(
                "What kind of distortion?",
                DistortionType.values().map { it.displayName }
            ) { index ->
                shape.distortionType = DistortionType.values()[index]
                (button as? Button)?.text =
                    "Distortion kind: ${shape.distortionType.displayName} ▾"
                scheduleAutosave()
                hear()
            }
        }
        controls.addView(distTypeButton)
        controls.addView(sliderRow(
            "Distortion", (shape.distortion * 100).roundToInt(), { "$it%" }
        ) { shape.distortion = it / 100f })
        controls.addView(sliderRow(
            "Pitch",
            ((shape.pitchSemitones + 24.0) / 48.0 * 100).roundToInt(),
            { percent ->
                val semis = (percent / 100.0 * 48.0 - 24.0).roundToInt()
                if (semis == 0) "Normal" else "%+d notes".format(semis)
            }
        ) { percent ->
            shape.pitchSemitones = (percent / 100.0 * 48.0 - 24.0).roundToInt().toDouble()
        })
        controls.addView(sliderRow(
            "Tone",
            ((shape.tone + 1f) * 50f).roundToInt(),
            { percent ->
                when {
                    percent < 45 -> "Darker ${50 - percent}"
                    percent > 55 -> "Brighter ${percent - 50}"
                    else -> "Original"
                }
            }
        ) { percent -> shape.tone = (percent / 50f - 1f).coerceIn(-1f, 1f) })
        controls.addView(sliderRow(
            "Length",
            ((kotlin.math.ln(shape.lengthScale.toDouble()) /
                kotlin.math.ln(5.0)) * 50 + 50).roundToInt(),
            { percent ->
                val scale = Math.pow(5.0, (percent - 50) / 50.0)
                if (kotlin.math.abs(scale - 1.0) < 0.06) "Normal"
                else "%.0f%%".format(scale * 100)
            }
        ) { percent ->
            shape.lengthScale = Math.pow(5.0, (percent - 50) / 50.0).toFloat()
                .coerceIn(0.08f, 5f)
        })
        controls.addView(sliderRow(
            "Pan",
            ((target.pan + 1f) * 50f).roundToInt(),
            { percent ->
                when {
                    percent < 45 -> "Left ${50 - percent}"
                    percent > 55 -> "Right ${percent - 50}"
                    else -> "Centre"
                }
            }
        ) { percent -> target.pan = (percent / 50f - 1f).coerceIn(-1f, 1f) })

        // Every shaping control open by default (Bunny, Dec 17:
        // as much ability to change things as possible — nothing
        // hidden behind a fold). The button can still fold it away.
        val moreBox = LinearLayout(this)
        moreBox.orientation = LinearLayout.VERTICAL
        moreBox.visibility = View.VISIBLE
        val moreButton = btn("All shaping ▲", 17f) { button ->
            val show = moreBox.visibility != View.VISIBLE
            moreBox.visibility = if (show) View.VISIBLE else View.GONE
            (button as? Button)?.text = if (show) "All shaping ▲" else "All shaping ▾"
        }
        controls.addView(moreButton)
        moreBox.addView(sliderRow(
            "Fine pitch",
            ((shape.fineCents + 100.0) / 2.0).roundToInt(),
            { percent ->
                val cents = percent * 2 - 100
                if (cents == 0) "In tune" else "%+d cents".format(cents)
            }
        ) { percent -> shape.fineCents = (percent * 2 - 100).toDouble() })
        val octaveButton = btn("Octave: ${shape.octave} ▾", 17f) { button ->
            showChoice(
                "Octave shift for this channel",
                listOf("-2 octaves", "-1 octave", "Normal", "+1 octave", "+2 octaves")
            ) { index ->
                shape.octave = index - 2
                (button as? Button)?.text = "Octave: ${shape.octave} ▾"
                scheduleAutosave()
                hear()
            }
        }
        moreBox.addView(octaveButton)
        moreBox.addView(sliderRow(
            "Attack",
            ((kotlin.math.ln(shape.attackScale.toDouble()) /
                kotlin.math.ln(6.0)) * 50 + 50).roundToInt(),
            { percent ->
                val scale = Math.pow(6.0, (percent - 50) / 50.0)
                when {
                    scale < 0.7 -> "Sharper"
                    scale > 1.6 -> "Softer"
                    else -> "Normal"
                }
            }
        ) { percent ->
            shape.attackScale = Math.pow(6.0, (percent - 50) / 50.0).toFloat()
                .coerceIn(0.1f, 6f)
        })
        moreBox.addView(sliderRow(
            "Warmth", (shape.warmth * 100).roundToInt(), { "$it%" }
        ) { shape.warmth = it / 100f })
        moreBox.addView(sliderRow(
            "Drive", (target.drive * 100).roundToInt(), { "$it%" }
        ) { target.drive = it / 100f })
        moreBox.addView(sliderRow(
            "Filter cutoff", (target.cutoff * 100).roundToInt(), { "$it%" }
        ) { target.cutoff = it / 100f })
        moreBox.addView(sliderRow(
            "Resonance", (shape.resonance * 100).roundToInt(), { "$it%" }
        ) { shape.resonance = it / 100f })
        moreBox.addView(sliderRow(
            "Glide", (shape.glide * 100).roundToInt(), { "$it%" }
        ) { shape.glide = it / 100f })
        moreBox.addView(hint("Glide: notes slide into each other (melodic sounds)."))
        moreBox.addView(sliderRow(
            "Detune width", (shape.detuneWidth / 2.5f * 100).roundToInt(), { "$it%" }
        ) { shape.detuneWidth = it / 100f * 2.5f })
        moreBox.addView(sliderRow(
            "Sidechain", (shape.sidechain * 100).roundToInt(), { "$it%" }
        ) { shape.sidechain = it / 100f })
        moreBox.addView(hint("Sidechain: how much the kick pushes this bass down (pumping)."))
        moreBox.addView(sliderRow(
            "Sustain",
            if (shape.sustain < 0f) 50 else (shape.sustain * 100).roundToInt(),
            { percent -> if (shape.sustain < 0f) "Instrument's" else "$percent%" }
        ) { percent -> shape.sustain = percent / 100f })
        moreBox.addView(sliderRow(
            "LFO wobble", (shape.lfoAmount * 100).roundToInt(), { "$it%" }
        ) { shape.lfoAmount = it / 100f })
        moreBox.addView(sliderRow(
            "LFO speed", (shape.lfoRate * 100).roundToInt(), { "$it%" }
        ) { shape.lfoRate = it / 100f })
        moreBox.addView(sliderRow(
            "Trance gate", (shape.gateAmount * 100).roundToInt(), { "$it%" }
        ) { shape.gateAmount = it / 100f })
        moreBox.addView(sliderRow(
            "Stutter", (shape.stutterAmount * 100).roundToInt(), { "$it%" }
        ) { shape.stutterAmount = it / 100f })
        moreBox.addView(sliderRow(
            "Chorus", (target.chorusSend * 100).roundToInt(), { "$it%" }
        ) { target.chorusSend = it / 100f })
        moreBox.addView(sliderRow(
            "Delay echo", (target.delaySend * 100).roundToInt(), { "$it%" }
        ) { target.delaySend = it / 100f })
        moreBox.addView(sliderRow(
            "Reverb", (target.reverbSend * 100).roundToInt(), { "$it%" }
        ) { target.reverbSend = it / 100f })
        // This sound's own 3-band EQ + compressor, right here too
        // (same boxes as the mixer — change either, heard live).
        fun eqSlider(name: String, get: () -> Float, set: (Float) -> Unit) {
            moreBox.addView(sliderRow(
                name, ((get() + 1f) * 50f).roundToInt(),
                { percent ->
                    val v = percent * 2 - 100
                    when {
                        v == 0 -> "Flat"
                        v > 0 -> "+$v"
                        else -> "$v"
                    }
                }
            ) { percent -> set(percent / 50f - 1f) })
        }
        eqSlider("EQ Low (weight)", { target.eqLow }) { target.eqLow = it }
        eqSlider("EQ Mid (body)", { target.eqMid }) { target.eqMid = it }
        eqSlider("EQ High (air)", { target.eqHigh }) { target.eqHigh = it }
        moreBox.addView(sliderRow(
            "Compressor", (target.compAmount * 100).roundToInt(),
            { "$it%" }
        ) { target.compAmount = it / 100f })
        controls.addView(moreBox)

        // Presets: built-in starting points + My Sounds.
        controls.addView(label("Sound presets", 18f, bold = true))
        val presetButton = btn("Starting-point presets ▾", 17f) {
            val presets = SoundPresets.forInstrument(target.instrument)
            showChoice(
                "Presets for ${Names.instrument(target.instrument)}",
                presets.map { it.name }
            ) { index ->
                presets[index].applyTo(target)
                dialog.dismiss()
                scheduleAutosave()
                setStatus("Preset \"${presets[index].name}\" on ${channelLabel(channelIndex)}.")
                showShapeSound(channelIndex)
                hear()
            }
        }
        controls.addView(presetButton)
        val mySoundsButton = btn("My Sounds ▾", 17f) {
            val all = (mySounds + project.userSoundPresets)
                .distinctBy { it.name }
            if (all.isEmpty()) {
                setStatus("No saved sounds yet. Shape a sound you love, then tap Save This Sound.")
            } else {
                showChoice(
                    "My Sounds (tap to use)",
                    all.map { "${it.name} — ${Names.instrument(it.instrument)}" }
                ) { index ->
                    all[index].applyTo(target)
                    dialog.dismiss()
                    scheduleAutosave()
                    setStatus("Your sound \"${all[index].name}\" is on ${channelLabel(channelIndex)}.")
                    showShapeSound(channelIndex)
                    hear()
                }
            }
        }
        controls.addView(mySoundsButton)
        val saveSoundButton = btn("Save This Sound (My Sounds)", 17f) {
            showTextInput(
                "Name this sound",
                uniqueChannelName(target.displayName() + " sound"), false
            ) { name ->
                val preset = UserSoundPreset.fromChannel(name, target)
                mySounds.removeAll { it.name == name }
                mySounds.add(preset)
                saveMySounds()
                project.userSoundPresets.removeAll { it.name == name }
                project.userSoundPresets.add(preset.copy())
                scheduleAutosave()
                setStatus("Saved \"$name\" in My Sounds. Use it in any song.")
            }
        }
        controls.addView(saveSoundButton)

        // Copy / paste / reset / use everywhere / freeze.
        controls.addView(label("Copy, reset, freeze", 18f, bold = true))
        val copyButton = btn("Copy This Sound", 17f) {
            shapeClipboard = UserSoundPreset.fromChannel("copied", target)
            setStatus("Sound copied. Open Shape Sound on another channel and tap Paste.")
        }
        val pasteButton = btn("Paste Copied Sound", 17f) {
            val clip = shapeClipboard
            if (clip == null) {
                setStatus("Nothing copied yet. Tap Copy This Sound on a channel first.")
            } else {
                val keepInstrument = target.instrument
                clip.applyTo(target)
                target.instrument = keepInstrument
                dialog.dismiss()
                scheduleAutosave()
                setStatus("Copied sound pasted onto ${channelLabel(channelIndex)}.")
                showShapeSound(channelIndex)
                hear()
            }
        }
        controls.addView(row(copyButton, pasteButton))
        val everywhereButton = btn("Use This Sound In Every Pattern", 17f) {
            for (eachPattern in project.patterns) {
                val ch = eachPattern.channels.getOrNull(channelIndex) ?: continue
                if (ch === target) continue
                ch.instrument = target.instrument
                ch.shape = target.shape.copy()
                ch.volume = target.volume; ch.pan = target.pan
                ch.drive = target.drive; ch.cutoff = target.cutoff
                ch.delaySend = target.delaySend; ch.reverbSend = target.reverbSend
                ch.chorusSend = target.chorusSend
                ch.sampleFileName = target.sampleFileName
                ch.sampleDisplayName = target.sampleDisplayName
                ch.sampleRootMidi = target.sampleRootMidi
            }
            scheduleAutosave()
            setStatus("${channelLabel(channelIndex)} now sounds the same in every pattern.")
        }
        controls.addView(everywhereButton)
        val resetButton = btn("Reset To Original Sound", 17f) {
            val fresh = Channel.defaultFor(target.instrument)
            target.shape = SoundShape()
            target.volume = fresh.volume; target.pan = fresh.pan
            target.drive = fresh.drive; target.cutoff = fresh.cutoff
            target.delaySend = fresh.delaySend; target.reverbSend = fresh.reverbSend
            target.chorusSend = fresh.chorusSend
            dialog.dismiss()
            scheduleAutosave()
            setStatus("${channelLabel(channelIndex)} is back to its original sound.")
            showShapeSound(channelIndex)
            hear()
        }
        controls.addView(resetButton)
        val applyAllButton = btn("Apply Main Sound To All Blocks (clears ★ tweaks)", 17f) {
            val adjusted = project.patterns.sumOf { eachPattern ->
                eachPattern.channels.getOrNull(channelIndex)?.notes
                    ?.count { it.hasBlockAdjustments() } ?: 0
            }
            showConfirm(
                "Clear block tweaks?",
                "This row has $adjusted blocks with their own tweak (★) in the song. " +
                    "Clear them all so every block follows the main sound exactly?",
                "Yes, clear tweaks"
            ) {
                for (eachPattern in project.patterns) {
                    eachPattern.channels.getOrNull(channelIndex)?.notes
                        ?.forEach { it.clearBlockAdjustments() }
                }
                dialog.dismiss()
                scheduleAutosave()
                refreshContent()
                setStatus("Every block on ${channelLabel(channelIndex)} now follows the main sound.")
            }
        }
        controls.addView(applyAllButton)
        val freezeButton = btn("Freeze This Channel To Audio (saves phone power)", 17f) {
            dialog.dismiss()
            freezeChannel(channelIndex)
        }
        controls.addView(freezeButton)
        controls.addView(
            hint(
                "Freeze renders this channel's whole song part to an audio clip " +
                    "and mutes the channel, so the phone does less work. " +
                    "Unmute the channel and delete the clip to go back."
            )
        )
        controls.addView(hint(cpuHintText()))

        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val closeButton = btn("Close", 18f) {
            dialog.dismiss()
            scheduleAutosave()
            refreshContent()
        }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, 0)
            }
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    /** Render one channel row's song part to a clip and mute the row. */
    private fun freezeChannel(channelIndex: Int) {
        if (project.blocks.isEmpty()) {
            setStatus("Put some pattern blocks in the Playlist first, then freeze.")
            return
        }
        setStatus("Freezing ${channelLabel(channelIndex)} to audio...")
        val labelText = channelLabel(channelIndex)
        val thread = Thread({
            try {
                val stereo = Engine.renderStemByIndex(
                    project, channelIndex, vocalAudio, clipAudio, sampleAudio,
                    bundledSamples
                )
                handler.post {
                    val fileName = uniqueMediaName(
                        clipsDir(), "frozen-" + safeFileName(labelText))
                    File(clipsDir(), fileName).writeBytes(
                        EngineBridge.writeWav(stereo, 2))
                    clipAudio[fileName] = stereo
                    val songSec = project.songLengthBars() * 4.0 * 60.0 / project.bpm
                    project.audioClips.add(
                        AudioClip(
                            fileName = fileName,
                            displayName = "Frozen: $labelText",
                            startBar = 0,
                            trimEndSec = songSec,
                            durationSec = stereo.size / 2.0 / AudioPlayer.SAMPLE_RATE
                        )
                    )
                    for (eachPattern in project.patterns) {
                        eachPattern.channels.getOrNull(channelIndex)?.mute = true
                    }
                    refreshPlayerMedia()
                    scheduleAutosave()
                    refreshContent()
                    setStatus(
                        "\"$labelText\" frozen to audio and muted. " +
                            "The frozen clip is on the Playlist."
                    )
                }
            } catch (e: Exception) {
                handler.post {
                    setStatus("Freeze failed: ${e.message}")
                }
            }
        }, "cryptwave-freeze")
        thread.isDaemon = true
        thread.start()
    }

    // ---- Per-block adjustments: this hit only ----

    private fun showBlockAdjust(channelIndex: Int, note: NoteEvent) {
        selectedChannelIndex = channelIndex
        val target = pattern.channels[channelIndex]
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(
            label(
                "This Block Only — ${channelLabel(channelIndex)}, " +
                    "step ${note.startStep.roundToInt() + 1}",
                20f, bold = true
            )
        )
        column.addView(
            hint(
                "Block tweak = just this one hit, on top of the main sound. " +
                    "The main sound and other blocks do not change. " +
                    "Adjusted blocks get a ★ marker."
            )
        )
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        fun hear() {
            if (!player.playing) {
                // Preview through a temporary note copy is not possible live;
                // the channel preview still shows pitch direction honestly.
                previewNote(
                    target.instrument,
                    (note.midi + note.blockPitch.roundToInt()).coerceIn(0, 127),
                    channelIndex,
                    note.velocity.coerceIn(0.01f, 1.5f)
                )
            }
        }
        controls.addView(btn("▶ Hear This Block", 18f) { hear() })
        // ---- Held Tone / Long Tone (Bunny, Dec 17) ----
        controls.addView(label("〰 Held Tone — one constant sound", 18f, bold = true))
        controls.addView(hint(
            "ANY sound can be held — this block keeps this row's " +
                "own sound. Held Tone stretches it over as many " +
                "blocks as you choose. The sound stays constant " +
                "the whole way (it does not restart on every " +
                "block) and the pitch can bend up or down while " +
                "it holds — industrial and witch house drones " +
                "and sirens. Presets below only set the bend and " +
                "length; they never change your sound. Changes " +
                "are heard live while it plays."
        ))
        val heldToggle = btn(
            if (note.heldTone) "〰 Held Tone: ON (${HeldTone.describe(note)})"
            else "〰 Make This a Held Tone", 18f
        ) { button ->
            if (note.heldTone) {
                HeldTone.makeNormal(note)
                setStatus("Held Tone off — back to a normal block.")
            } else {
                HeldTone.makeHeld(
                    note, maxOf(8, note.lengthSteps.roundToInt())
                )
                setStatus(
                    "Held Tone on: ${HeldTone.describe(note)}. " +
                        "Drag it like any block; hold it to adjust."
                )
            }
            (button as? Button)?.text =
                if (note.heldTone) "〰 Held Tone: ON (${HeldTone.describe(note)})"
                else "〰 Make This a Held Tone"
            scheduleAutosave()
            refreshStepColors(lastPlayheadColumn)
            hear()
        }
        styleButton(heldToggle, CryptColors.PANEL, CryptColors.ACCENT)
        controls.addView(heldToggle)
        controls.addView(btn(
            "Bend presets — starting points, your sound stays ▾", 17f
        ) {
            showChoice(
                "Bend presets (your sound and start pitch stay yours)",
                HeldTone.PRESETS.map { "${it.name} — ${it.plain}" }
            ) { index ->
                HeldTone.applyPreset(note, HeldTone.PRESETS[index])
                dialog.dismiss()
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "${HeldTone.PRESETS[index].name}: " +
                        "${HeldTone.describe(note)}. Hold the block " +
                        "to tweak every knob."
                )
                hear()
            }
        })
        // Length in blocks: 1..64 on the slider (presets/numbers go further).
        controls.addView(sliderRow(
            "Held length",
            ((note.lengthSteps.coerceIn(1.0, 64.0) - 1.0) / 63.0 * 100)
                .roundToInt(),
            { percent ->
                val blocks = 1 + (percent / 100.0 * 63).roundToInt()
                "$blocks blocks"
            },
            onRelease = { hear() }
        ) { percent ->
            note.lengthSteps = (1 + (percent / 100.0 * 63).roundToInt())
                .toDouble()
            if (note.lengthSteps > 1.0) note.heldTone = true
            refreshStepColors(lastPlayheadColumn)
        })
        controls.addView(row(
            btn("Length: 4", 16f) {
                HeldTone.makeHeld(note, 4); scheduleAutosave()
                refreshStepColors(lastPlayheadColumn); hear()
            },
            btn("Length: 8", 16f) {
                HeldTone.makeHeld(note, 8); scheduleAutosave()
                refreshStepColors(lastPlayheadColumn); hear()
            },
            btn("Length: 16 (1 bar)", 16f) {
                HeldTone.makeHeld(note, 16); scheduleAutosave()
                refreshStepColors(lastPlayheadColumn); hear()
            },
            btn("Length: 32 (2 bars)", 16f) {
                HeldTone.makeHeld(note, 32); scheduleAutosave()
                refreshStepColors(lastPlayheadColumn); hear()
            }
        ))
        // Start pitch and end pitch (bend amount).
        controls.addView(sliderRow(
            "Start pitch",
            ((note.midi.coerceIn(24, 96) - 24) / 72.0 * 100).roundToInt(),
            { percent ->
                Names.noteName(24 + (percent / 100.0 * 72).roundToInt())
            },
            onRelease = { hear() }
        ) { percent ->
            note.midi = 24 + (percent / 100.0 * 72).roundToInt()
        })
        controls.addView(sliderRow(
            "End pitch / bend",
            ((note.heldBendSemitones + 24.0) / 48.0 * 100).roundToInt(),
            { percent ->
                val semis = (percent / 100.0 * 48.0 - 24.0)
                val rounded = (semis * 2).roundToInt() / 2.0
                if (rounded == 0.0) "Same pitch"
                else "%+.1f notes → %s".format(
                    rounded,
                    Names.noteName(
                        (note.midi + rounded).roundToInt().coerceIn(0, 127)
                    )
                )
            },
            onRelease = { hear() }
        ) { percent ->
            note.heldBendSemitones =
                ((percent / 100.0 * 48.0 - 24.0) * 2).roundToInt() / 2.0
            if (note.heldBendSemitones != 0.0) note.heldTone = true
        })
        val bendShapeButton = btn(
            "Bend shape: ${note.heldBendShape.displayName} ▾", 17f
        ) { button ->
            showChoice(
                "How the pitch bends during the hold",
                HeldBendShape.values().map {
                    "${it.displayName} — ${it.plain}"
                }
            ) { index ->
                note.heldBendShape = HeldBendShape.values()[index]
                note.heldTone = true
                (button as? Button)?.text =
                    "Bend shape: ${note.heldBendShape.displayName} ▾"
                scheduleAutosave()
                hear()
            }
        }
        controls.addView(bendShapeButton)
        controls.addView(sliderRow(
            "Fade in",
            (note.heldFadeInSec.coerceIn(0.0, 4.0) / 4.0 * 100).roundToInt(),
            { percent -> "%.1f sec".format(percent / 100.0 * 4.0) }
        ) { percent -> note.heldFadeInSec = percent / 100.0 * 4.0 })
        controls.addView(sliderRow(
            "Fade out",
            (note.heldFadeOutSec.coerceIn(0.0, 4.0) / 4.0 * 100).roundToInt(),
            { percent -> "%.1f sec".format(percent / 100.0 * 4.0) }
        ) { percent -> note.heldFadeOutSec = percent / 100.0 * 4.0 })
        controls.addView(hint(
            "Volume for the held sound is the Volume slider just " +
                "below. Every knob here can be moved while it plays " +
                "and is heard right away."
        ))
        // This block's own volume first — just this one hit, saved with it.
        controls.addView(sliderRow(
            "Volume — this block only",
            (note.velocity / 1.5f * 100).roundToInt(),
            { percent -> "${(percent * 1.5).roundToInt()}%" },
            onRelease = { hear() }
        ) { percent -> note.velocity = (percent / 100f * 1.5f).coerceIn(0.01f, 1.5f) })
        controls.addView(sliderRow(
            "Pitch",
            ((note.blockPitch + 24.0) / 48.0 * 100).roundToInt(),
            { percent ->
                val semis = (percent / 100.0 * 48.0 - 24.0).roundToInt()
                if (semis == 0) "Normal" else "%+d notes".format(semis)
            }
        ) { percent ->
            note.blockPitch = (percent / 100.0 * 48.0 - 24.0).roundToInt().toDouble()
        })
        controls.addView(sliderRow(
            "Tone",
            ((note.blockTone + 1f) * 50f).roundToInt(),
            { percent ->
                when {
                    percent < 45 -> "Darker ${50 - percent}"
                    percent > 55 -> "Brighter ${percent - 50}"
                    else -> "Normal"
                }
            }
        ) { percent -> note.blockTone = (percent / 50f - 1f).coerceIn(-1f, 1f) })
        controls.addView(sliderRow(
            "Distortion",
            if (note.blockDistortion < 0f) 0
            else (note.blockDistortion * 100).roundToInt(),
            { percent ->
                if (percent == 0 && note.blockDistortion < 0f) "Channel's"
                else "$percent%"
            }
        ) { percent ->
            note.blockDistortion = if (percent == 0) -1f else percent / 100f
        })
        controls.addView(hint("Distortion at 0 means: use the channel's distortion."))
        val blockDistTypeButton = btn(
            "Distortion kind for this block: " +
                (note.blockDistortionType?.displayName ?: "Channel's") + " ▾", 17f
        ) { button ->
            showChoice(
                "Distortion kind for this block only",
                listOf("Channel's kind") + DistortionType.values().map { it.displayName }
            ) { index ->
                note.blockDistortionType =
                    if (index == 0) null else DistortionType.values()[index - 1]
                if (note.blockDistortionType != null && note.blockDistortion < 0f) {
                    note.blockDistortion = target.shape.distortion
                        .takeIf { it > 0f } ?: 0.55f
                }
                (button as? Button)?.text =
                    "Distortion kind for this block: " +
                        (note.blockDistortionType?.displayName ?: "Channel's") + " ▾"
                scheduleAutosave()
                hear()
            }
        }
        controls.addView(blockDistTypeButton)
        controls.addView(
            hint("Grit, Crunch, Fuzz, Bitcrush, Wavefold, Tube Warmth or Harsh Clip — just for this block.")
        )
        controls.addView(sliderRow(
            "Length",
            ((kotlin.math.ln(note.blockLength) / kotlin.math.ln(5.0)) * 50 + 50)
                .roundToInt(),
            { percent ->
                val scale = Math.pow(5.0, (percent - 50) / 50.0)
                if (kotlin.math.abs(scale - 1.0) < 0.06) "Normal"
                else "%.0f%%".format(scale * 100)
            }
        ) { percent ->
            note.blockLength = Math.pow(5.0, (percent - 50) / 50.0).coerceIn(0.08, 5.0)
        })
        controls.addView(sliderRow(
            "Pan",
            ((note.blockPan + 1f) * 50f).roundToInt(),
            { percent ->
                when {
                    percent < 45 -> "Left ${50 - percent}"
                    percent > 55 -> "Right ${percent - 50}"
                    else -> "Normal"
                }
            }
        ) { percent -> note.blockPan = (percent / 50f - 1f).coerceIn(-1f, 1f) })

        val copyButton = btn("Copy Block Settings", 17f) {
            blockClipboard = note.copy()
            setStatus("Block settings copied. Open another block and tap Paste.")
        }
        val pasteButton = btn("Paste Block Settings", 17f) {
            val clip = blockClipboard
            if (clip == null) {
                setStatus("Nothing copied yet. Tap Copy Block Settings on a block first.")
            } else {
                note.blockPitch = clip.blockPitch
                note.blockTone = clip.blockTone
                note.blockDistortion = clip.blockDistortion
                note.blockDistortionType = clip.blockDistortionType
                note.blockLength = clip.blockLength
                note.blockPan = clip.blockPan
                note.velocity = clip.velocity
                note.heldTone = clip.heldTone
                note.heldBendSemitones = clip.heldBendSemitones
                note.heldBendShape = clip.heldBendShape
                note.heldFadeInSec = clip.heldFadeInSec
                note.heldFadeOutSec = clip.heldFadeOutSec
                if (clip.heldTone) note.lengthSteps = clip.lengthSteps
                dialog.dismiss()
                scheduleAutosave()
                refreshContent()
                setStatus("Block settings pasted onto this block.")
            }
        }
        controls.addView(row(copyButton, pasteButton))
        val carryButton = btn("Carry This Sound — paint it onto other blocks ▾", 17f) {
            showChoice(
                "Carry what, exactly?",
                listOf(
                    "Whole block sound (everything)",
                    "Pitch only", "Tone only", "Distortion only",
                    "Volume only", "Length only", "Pan only"
                )
            ) { index ->
                carrySetting = listOf(
                    "Whole block sound", "Pitch", "Tone", "Distortion",
                    "Volume", "Length", "Pan"
                )[index]
                carryBlock = note.copy()
                blockClipboard = note.copy()
                dialog.dismiss()
                refreshContent()
                setStatus(
                    "Carrying: $carrySetting. Tap blocks on the Pattern tab " +
                        "to paint it onto them. Tap Done Carrying when finished."
                )
            }
        }
        styleButton(carryButton, CryptColors.PANEL, CryptColors.ACCENT)
        controls.addView(carryButton)
        controls.addView(
            hint(
                "Carry: tap other blocks and they get this block's exact tweak. " +
                    "Blocks you do not tap keep following the main sound."
            )
        )
        val clearButton = btn("Clear Block Adjustments", 17f) {
            note.clearBlockAdjustments()
            dialog.dismiss()
            scheduleAutosave()
            refreshContent()
            setStatus("This block is back to the channel's normal sound.")
        }
        controls.addView(clearButton)
        val deleteButton = btn("Delete This Block", 17f) {
            target.notes.remove(note)
            dialog.dismiss()
            scheduleAutosave()
            refreshContent()
            setStatus("Block deleted.")
        }
        styleButton(deleteButton, CryptColors.RED_DARK, CryptColors.RED)
        controls.addView(deleteButton)

        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val closeButton = btn("Close", 18f) {
            dialog.dismiss()
            scheduleAutosave()
            refreshContent()
        }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, 0)
            }
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }


    // ---- Step input: select block/row/column, play keys, blocks fill in ----

    private fun stepInputStatus(): String {
        val where = when (stepInput.mode) {
            StepInputMode.BLOCK ->
                "block: ${channelLabel(stepInput.channelIndex)}, step ${stepInput.step + 1}"
            StepInputMode.ROW ->
                "row: ${channelLabel(stepInput.channelIndex)}, at step ${stepInput.step + 1}"
            StepInputMode.COLUMN ->
                "column: step ${stepInput.step + 1}, at ${channelLabel(stepInput.channelIndex)}"
        }
        return "Step Input ON ($where). Play the keys — each key fills the " +
            "selected ${stepInput.mode.displayName.lowercase()} and moves on. " +
            "Hold several keys for a chord."
    }

    private fun toggleStepInput() {
        stepInputOn = !stepInputOn
        if (stepInputOn) {
            stepInput.channelIndex = selectedChannelIndex
            openKeyboardPanel()
            setStatus(stepInputStatus())
        } else {
            setStatus("Step Input off. Tapping blocks turns notes on and off again.")
        }
        refreshContent()
    }

    private fun showStepInputMenu() {
        val options = listOf(
            "Mode: Block (one block, then next block)",
            "Mode: Row (fill along one channel)",
            "Mode: Column (fill down one step, chord stack)",
            "Move on after each key: ${if (stepInput.advance) "Yes" else "No"}",
            "Direction: ${if (stepInput.direction > 0) "Forward" else "Backward"}",
            "At the end: ${if (stepInput.wrap) "Wrap to start" else "Stop at end"}",
            "Rest / skip one",
            "Back one",
            "Erase selected block",
            "Erase selected row",
            "Erase selected column",
            "Fill row with one note (last key played)",
            "Fill column with one note (last key played)",
            "Hear selected block"
        )
        showChoice("Step Input — how keys fill blocks", options) { index ->
            when (index) {
                0 -> stepInput.mode = StepInputMode.BLOCK
                1 -> stepInput.mode = StepInputMode.ROW
                2 -> stepInput.mode = StepInputMode.COLUMN
                3 -> stepInput.advance = !stepInput.advance
                4 -> stepInput.direction = -stepInput.direction
                5 -> stepInput.wrap = !stepInput.wrap
                6 -> stepInput.rest(pattern)
                7 -> stepInput.back(pattern)
                8 -> setStatus("Erased ${stepInput.eraseSelected(pattern)} notes from the selected block.")
                9 -> setStatus("Erased the row (${stepInput.eraseRow(pattern)} notes).")
                10 -> setStatus("Erased the column (${stepInput.eraseColumn(pattern)} notes).")
                11 -> setStatus("Row filled with ${stepInput.fillRow(pattern, lastStepInputMidi)} blocks.")
                12 -> setStatus("Column filled with ${stepInput.fillColumn(pattern, lastStepInputMidi)} blocks.")
                13 -> {
                    val ch = pattern.channels.getOrNull(stepInput.channelIndex)
                    val note = ch?.notes?.firstOrNull {
                        floor(it.startStep).toInt() == stepInput.step
                    }
                    if (ch != null && note != null) {
                        previewNote(ch.instrument, note.midi, stepInput.channelIndex)
                    } else {
                        setStatus("That block is empty. Play a key to fill it.")
                    }
                }
            }
            selectedChannelIndex = stepInput.channelIndex
                .coerceIn(0, pattern.channels.size - 1)
            scheduleAutosave()
            refreshContent()
            if (index <= 7) setStatus(stepInputStatus())
        }
    }

    private var lastStepInputMidi: Int = 60

    /** A key was played while Step Input is on: fill the selected place. */
    private fun stepInputKey(midi: Int, velocity: Float) {
        lastStepInputMidi = midi
        val chord = heldKeys.size > 1
        val wrote = stepInput.writeKey(pattern, midi, velocity, chord = chord)
        if (wrote) {
            stepInputChordPending = chord
            selectedChannelIndex = stepInput.channelIndex
                .coerceIn(0, pattern.channels.size - 1)
            scheduleAutosave()
            refreshStepColors(lastPlayheadColumn)
            setStatus(stepInputStatus())
        }
    }

    // ---- Layers (takes from Record My Keys / Beatbox It) ----

    private fun showLayersDialog() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label("Layers — play over it, layer upon layer", 20f, bold = true))
        column.addView(
            hint(
                "Record My Keys (Keys, Pattern or pop-up keyboard): pick a row, " +
                    "tap Record, play, tap Done. Add on top keeps old notes and " +
                    "each take is a layer here. It works playing or not playing."
            )
        )
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        controls.addView(btn("Tidy timing: ${tidyTimingName()} ▾", 17f) { button ->
            showChoice(
                "Tidy timing — how exactly should played notes land on blocks?",
                listOf(
                    "Light — gentle tidy toward the blocks (normal)",
                    "Off — exactly as played, no tidying",
                    "Full — snap right onto the blocks"
                )
            ) { index ->
                quantizeStrength = listOf(
                    QuantizeStrength.LIGHT, QuantizeStrength.OFF,
                    QuantizeStrength.FULL
                )[index]
                savePreferences()
                (button as? Button)?.text = "Tidy timing: ${tidyTimingName()} ▾"
            }
        })
        controls.addView(btn("Count-in before recording: ${if (recordCountIn) "Yes" else "No"} ▾", 17f) { button ->
            showChoice("Count-in (4 clicks before recording starts)?",
                listOf("Yes — count me in", "No — start straight away")) { index ->
                recordCountIn = index == 0
                savePreferences()
                (button as? Button)?.text =
                    "Count-in before recording: ${if (recordCountIn) "Yes" else "No"} ▾"
            }
        })
        controls.addView(btn("Metronome clicks while recording: ${if (overdubMetronome) "On" else "Off"} ▾", 17f) { button ->
            showChoice("Metronome clicks while the loop plays?",
                listOf("On", "Off")) { index ->
                overdubMetronome = index == 0
                (button as? Button)?.text =
                    "Metronome clicks while recording: ${if (overdubMetronome) "On" else "Off"} ▾"
            }
        })
        controls.addView(btn("Undo Last Take", 17f) {
            if (lastTake != null) {
                dialog.dismiss()
                undoLastTake()
            } else {
                val name = Overdub.undoLastPass(project)
                if (name == null) {
                    setStatus("No takes to undo yet.")
                } else {
                    scheduleAutosave()
                    dialog.dismiss()
                    refreshContent()
                    setStatus("Undid \"$name\". Earlier layers are untouched.")
                }
            }
        })
        if (project.beatboxLayers.isEmpty()) {
            controls.addView(hint("No layers yet. Record My Keys and the take will show here."))
        }
        for (layer in project.beatboxLayers.toList()) {
            val count = Overdub.layerNoteCount(project, layer.id)
            controls.addView(label("${layer.name} — $count notes", 17f, bold = true))
            val muteButton = btn(if (layer.mute) "Muted" else "Mute", 16f) { button ->
                layer.mute = !layer.mute
                (button as? Button)?.text = if (layer.mute) "Muted" else "Mute"
                scheduleAutosave()
            }
            val soloButton = btn(if (layer.solo) "Solo ON" else "Solo", 16f) { button ->
                layer.solo = !layer.solo
                (button as? Button)?.text = if (layer.solo) "Solo ON" else "Solo"
                scheduleAutosave()
            }
            val deleteButton = btn("Delete layer", 16f) {
                showConfirm(
                    "Delete layer?",
                    "Delete \"${layer.name}\" and its $count notes?",
                    "Yes, delete it"
                ) {
                    Overdub.removeLayer(project, layer.id)
                    scheduleAutosave()
                    dialog.dismiss()
                    refreshContent()
                    setStatus("\"${layer.name}\" deleted.")
                }
            }
            controls.addView(row(muteButton, soloButton, deleteButton))
        }
        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        column.addView(
            btn("Close", 18f) { dialog.dismiss(); refreshContent() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, 0)
            }
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }


    /**
     * Undo/redo snapshots are whole-project JSON strings. Cap by
     * total size as well as count, so a long session of edits +
     * tweaks cannot retain tens of MB of snapshots on a basic
     * phone (Dec 18 2026 resource guard).
     */
    private fun trimHistory() =
        com.bunny.cryptwave.engine.ResourceGuard
            .trimHistory(undoStack, redoStack)

    private fun undoEdit() {
        if (undoStack.size < 2) {
            setStatus("Nothing to undo yet.")
            return
        }
        val current = undoStack.removeAt(undoStack.size - 1)
        redoStack.add(current)
        trimHistory()
        restoringUndo = true
        try {
            val restored = EngineBridge.loadProject(undoStack.last())
            project = restored
            lastTake = null
            normalizeProject(project)
            loadMediaCache()
            player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
            player.syncLivePattern(pattern)
            autosaveFile().writeText(undoStack.last())
            lastAutosaveText = undoStack.last()
            refreshContent()
            setStatus("Undone. Redo is in the Edit menu.")
        } catch (e: Exception) {
            setStatus("Undo failed: ${e.message}")
        } finally {
            restoringUndo = false
        }
    }

    private fun redoEdit() {
        val snapshot = redoStack.removeLastOrNull() ?: run {
            setStatus("Nothing to redo.")
            return
        }
        undoStack.add(snapshot)
        trimHistory()
        restoringUndo = true
        try {
            project = EngineBridge.loadProject(snapshot)
            lastTake = null
            normalizeProject(project)
            loadMediaCache()
            player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
            player.syncLivePattern(pattern)
            autosaveFile().writeText(snapshot)
            lastAutosaveText = snapshot
            refreshContent()
            setStatus("Redone.")
        } catch (e: Exception) {
            setStatus("Redo failed: ${e.message}")
        } finally {
            restoringUndo = false
        }
    }

    /** Desktop-style menu bar menus, plain words. */
    private fun showDesktopMenu(menuName: String) {
        when (menuName) {
            "File" -> showChoice("File", listOf(
                "Save Song", "Load a Saved Song", "New Empty Song",
                "New Demo Song", "Templates (starter songs)",
                "Load From Other Places", "Synth tab — play/record synth",
                "Export WAV / M4A / MP3",
                "Export MIDI / Stems / Project",
                "Where Things Save (folders)",
                "Recent Files You Loaded",
                "Project tab (all file things)"
            )) { index ->
                when (index) {
                    0 -> saveProjectToFile()
                    1 -> showLoadChoice()
                    2 -> showConfirm(
                        "Start a new empty song?",
                        "Your current song is kept as a recovery copy " +
                            "in Load a Saved Song, so nothing is lost.",
                        "Yes, new empty song"
                    ) {
                        replaceProject(
                            ProjectFactory.emptyProject(),
                            "New empty song. Tap squares on the Pattern tab, or load a loop."
                        )
                    }
                    3 -> showConfirm(
                        "Start a new demo song?",
                        "Your current song is kept as a recovery copy " +
                            "in Load a Saved Song, so nothing is lost.",
                        "Yes, new demo song"
                    ) {
                        replaceProject(
                            try { DemoProject.create() } catch (e: Exception) {
                                ProjectFactory.emptyProject()
                            },
                            "Demo song loaded. Press Play to hear it, pull it apart to learn."
                        )
                    }
                    4 -> showTemplates()
                    5 -> showLoadFromMenu()
                    6 -> showTab(Tab.SYNTH)
                    7, 8, 9, 11 -> showTab(Tab.MENU)
                    10 -> showRecentLoads()
                }
            }
            "Edit" -> showChoice("Edit", listOf(
                "Undo", "Redo", "Step Input — keys fill blocks",
                "Carry a block sound (hold a block first)",
                "Layers / Takes", "Groove: swing + humanize",
                "Automation lanes (draw curves)", "Chord stamp / arpeggiator",
                "Fill / roll / velocity paint",
                "Synth — record / play synth songs together"
            )) { index ->
                when (index) {
                    0 -> undoEdit()
                    1 -> redoEdit()
                    2 -> if (stepInputOn) showStepInputMenu() else toggleStepInput()
                    3 -> setStatus(
                        "Hold any block on the Pattern tab, tap Carry This Sound, " +
                            "then tap other blocks to paint it on."
                    )
                    4 -> showLayersDialog()
                    5 -> showGrooveDialog()
                    6 -> showAutomationDialog()
                    7 -> showChordArpDialog()
                    8 -> showFillDialog()
                    9 -> showTab(Tab.SYNTH)
                }
            }
            "View" -> showChoice("View", listOf(
                "Pattern (channel rack)", "Keys", "Synth", "Piano Roll", "Playlist",
                "Instruments", "Effects", "Vocals", "Loops", "Mixer",
                "DJ Decks", "Project",
                "Theme: ${CryptColors.themeName}", "Pop-up keyboard on/off"
            )) { index ->
                when (index) {
                    12 -> showChoice("Choose the look", CryptColors.THEMES) { themeIndex ->
                        CryptColors.applyTheme(CryptColors.THEMES[themeIndex])
                        savePreferences()
                        rebuildUi()
                        setStatus("Look changed to ${CryptColors.themeName}.")
                    }
                    13 -> toggleKeyboardPanel()
                    else -> showTab(Tab.values()[index])
                }
            }
            "Tools" -> showChoice("Tools", listOf(
                "Beatbox It — mouth beat to blocks",
                "Shape Sound (main sound for chosen channel)",
                "Add Channel", "Automation lanes (draw curves)",
                "Groove: swing + humanize", "Mastering + loudness",
                "Sections + time signature", "Vocal rack (all voice effects)",
                "Pitch Correction + cleanup", "Performance pads (launch patterns)",
                "Synth Studio — synthesizer, record, play together"
            )) { index ->
                when (index) {
                    0 -> showBeatboxDialog()
                    1 -> showShapeSound(selectedChannelIndex)
                    2 -> showAddChannel()
                    3 -> showAutomationDialog()
                    4 -> showGrooveDialog()
                    5 -> showMasteringDialog()
                    6 -> showSectionsDialog()
                    7 -> showVocalRackDialog()
                    8 -> showVocalRackDialog()
                    9 -> showPerformancePads()
                    10 -> showTab(Tab.SYNTH)
                }
            }
            else -> showChoice("Help", listOf(
                "What's new in 3.39x — new name, same app",
                "Guided tour (5 quick steps)", "About and Licences",
                "Email / report a problem: zoeflapjacks@gmail.com",
                "Voice safety (read before screaming)"
            )) { index ->
                when (index) {
                    0 -> showChoice("What's new in 3.39x", listOf(
                        "New name: this app is now StaticBlack DAW. "
                            + "It is the same app with a new name — "
                            + "your songs and vocals are kept, and "
                            + "the synth and DJ decks are included "
                            + "free. DarkFamiliar is the sold "
                            + "edition with the assistant.",
                        "Music and voice together: a plain " +
                            "recorded voice playing with the " +
                            "music (and maxed-out voice effects " +
                            "too) stays clean instead of " +
                            "distorted or choppy. The app now " +
                            "budgets the music and the voice " +
                            "together, turns the combined sum " +
                            "down smoothly before it can clip, " +
                            "and renders more cheaply inside " +
                            "when everything piles up — without " +
                            "dropping any sound, live or in the " +
                            "export.",
                        "Key Height button on the Synth tab, " +
                            "next to the record buttons: tap it " +
                            "to make the synth keys 2/3 size, " +
                            "tap again for Full. It is " +
                            "remembered, and the pop-up synth " +
                            "keys follow the same size.",
                        "Voice fix: playing the grid vocals " +
                            "again sounds the same clean way " +
                            "as the first play — no staticky " +
                            "second play, no leftover echo or " +
                            "gain from the last play, and the " +
                            "voice effects render more cheaply " +
                            "inside when a lot piles up, " +
                            "without dropping any sound. " +
                            "Exports match live playback.",
                        "Every sound gets through: hammering " +
                            "or sliding lots of synth keys and " +
                            "dense grids stay clean with Hear " +
                            "Myself Live off or on, and no " +
                            "notes are dropped to do it. When " +
                            "a lot of notes pile up the app " +
                            "renders each one a little more " +
                            "cheaply inside, shares effects, " +
                            "and turns the sum down smoothly. " +
                            "Exports keep every note too, " +
                            "sounding like live playback. " +
                            "Normal playing sounds as before.",
                        "Hear Myself Live: sing into the mic " +
                            "with headphones on and hear " +
                            "yourself through all your vocal " +
                            "settings, live, while the music " +
                            "plays.",
                        "DJ decks are now full real decks: " +
                            "browse by category (whole song, " +
                            "ONE individual track/part — " +
                            "grid row, vocal track/block, " +
                            "clip or synth part — on each " +
                            "deck separately, " +
                            "saved songs, vocals, exports, " +
                            "samples, clips, recent) or pick " +
                            "a file from this phone, waveform " +
                            "you can tap to jump, beat loops " +
                            "1/2/4/8, loop in/out, reloop, " +
                            "loop roll, beat jump, memory cue.",
                        "Trim/gain, key lock, quantize, " +
                            "reverse, echo/reverb/flanger FX, " +
                            "crossfader curve, sampler pads " +
                            "(hold a pad to load a clip) and " +
                            "Preview solo (a phone has one " +
                            "output, so preview solos that " +
                            "deck — it says so plainly).",
                        "Save a deck track or the DJ mix where " +
                            "you choose (pick folder + name), " +
                            "or put it into the grid as a " +
                            "whole-song Sample Track row — " +
                            "blocks you can move, copy, trim " +
                            "and remove, with volume, mute, " +
                            "solo and effects. Your pattern " +
                            "is never changed by it; Undo " +
                            "removes it.",
                        "Grid playback fix: louder, denser " +
                            "songs no longer distort or " +
                            "crackle — bigger audio buffer, " +
                            "soft output stage instead of hard " +
                            "clipping, stolen voices fade " +
                            "instead of clicking off.",
                        "DJ Decks: hot cues 1-4 on each deck — " +
                            "tap an empty one to set it here, " +
                            "tap a set one to jump there and " +
                            "play, hold it to clear it.",
                        "Eject sits beside Load on each deck.",
                        "Record DJ Mix contains only the decks " +
                            "and crossfader — your song never " +
                            "leaks into it, and the decks never " +
                            "leak into a whole-mix recording.",
                        "BPM from a song is exact; BPM from a " +
                            "plain audio file is estimated and " +
                            "says (est.), and Sync says so too.",
                        "An empty or silent song is refused " +
                            "plainly instead of playing silence " +
                            "on a deck, and scratching an empty " +
                            "platter does nothing.",
                        "Close"
                    )) { }
                    1 -> showGuidedTour(0)
                    2 -> showAbout()
                    3 -> reportProblem()
                    4 -> showVoiceSafety()
                }
            }
        }
    }

    private fun showVoiceSafety() {
        showChoice(
            "Voice safety — plain words",
            listOf(
                "Forced/loud whispering and screaming can strain your voice.",
                "Warm up, drink water, short takes with rests.",
                "Stop if it hurts or you go hoarse.",
                "Let the effect be loud instead of you — record quieter, turn the rack up.",
                "That is literally how the classic hellektro sound is made.",
                "Pain or hoarseness that does not clear: see a doctor.",
                "General information, not medical advice. Tap Close."
            )
        ) { }
    }

    private fun showGuidedTour(step: Int) {
        val steps = listOf(
            "1 of 5: Press Play (top) to hear the pattern. Tap squares to change the beat, or pick a row and tap Record My Keys, play keys, tap Done — it fills the chart.",
            "2 of 5: Tap Sound on a row to pick from 90 sounds. Dark Industrial / Hellektro is first. Tap Shape to change distortion, pitch and tone.",
            "3 of 5: Hold a block to tweak just that block. Carry paints that sound onto other blocks.",
            "4 of 5: Beatbox It turns your mouth beat into blocks. Vocals tab has the hellektro voice presets.",
            "5 of 5: Project tab exports WAV to play anywhere, and MIDI/stems for other music makers. Donate link is at the very bottom."
        )
        if (step >= steps.size) {
            setStatus("Tour done. Make something dark and loud.")
            return
        }
        showChoice("Guided tour", listOf(steps[step], if (step < 4) "Next" else "Finish")) { index ->
            if (index == 1) showGuidedTour(step + 1)
        }
    }

    private fun showTemplates() {
        showChoice("Starter songs", listOf(
            "Hellektro Club starter (140 BPM, stomping rows ready)",
            "Goth Rock starter (110 BPM, choir + piano rows)",
            "Emo starter (3/4 waltz, clean rows)",
            "Dark Electro starter (128 BPM, whisper-ready)"
        )) { index ->
            val template = ProjectFactory.template(index)
            showConfirm(
                "Load starter song \"${template.name}\"?",
                "Your current song is kept as a recovery copy in " +
                    "Load a Saved Song, so nothing is lost.",
                "Yes, load it"
            ) {
                replaceProject(template, "Starter song loaded: ${template.name}. Press Play, then make it yours.")
            }
        }
    }

    private fun showPerformancePads() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label("Performance pads — tap a pattern to launch it", 20f, bold = true))
        column.addView(hint("Patterns launch straight away. Play/Stop is in the top bar."))
        val grid = LinearLayout(this)
        grid.orientation = LinearLayout.VERTICAL
        var rowLayout: LinearLayout? = null
        for ((index, eachPattern) in project.patterns.withIndex()) {
            if (index % 2 == 0) {
                rowLayout = LinearLayout(this)
                rowLayout.orientation = LinearLayout.HORIZONTAL
                grid.addView(rowLayout)
            }
            val pad = btn("${index + 1}\\n${eachPattern.name}", 17f) {
                selectPattern(index)
                modeSong = false
                player.play(false, index)
                updateTransport()
                setStatus("Launched \"${eachPattern.name}\".")
            }
            styleButton(pad, CryptColors.PANEL, CryptColors.channelColor(index))
            rowLayout?.addView(
                pad,
                LinearLayout.LayoutParams(0, dp(96), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
            )
        }
        val scroll = ScrollView(this)
        scroll.addView(grid)
        column.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        column.addView(btn("Close", 18f) { dialog.dismiss() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)))
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.show()
    }


    private fun simpleDialog(
        title: String, hintText: String,
        onClose: (() -> Unit)? = null,
        build: (LinearLayout, Dialog) -> Unit
    ) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label(title, 20f, bold = true))
        if (hintText.isNotEmpty()) column.addView(hint(hintText))
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        build(controls, dialog)
        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        column.addView(btn("Close", 18f) {
            dialog.dismiss(); scheduleAutosave()
            if (onClose != null) onClose() else refreshContent()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
            setMargins(0, dp(10), 0, 0)
        })
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.show()
    }

    private fun showGrooveDialog() {
        simpleDialog(
            "Groove — swing + humanize",
            "Swing delays the off-beat blocks (shuffle). Humanize adds tiny " +
                "human timing and loudness differences. Both play live and export."
        ) { controls, _ ->
            controls.addView(sliderRow(
                "Swing", (project.swing / 0.6f * 100).roundToInt(), { "$it%" }
            ) { project.swing = it / 100f * 0.6f })
            controls.addView(sliderRow(
                "Humanize", (project.humanize * 100).roundToInt(), { "$it%" }
            ) { project.humanize = it / 100f })
            controls.addView(btn("Groove preset ▾", 17f) {
                showChoice("Groove presets", listOf(
                    "Straight (no swing)", "MPC Swing", "Industrial March",
                    "Loose Emo", "Heavy Shuffle"
                )) { index ->
                    when (index) {
                        0 -> { project.swing = 0f; project.humanize = 0f }
                        1 -> { project.swing = 0.32f; project.humanize = 0.25f }
                        2 -> { project.swing = 0.08f; project.humanize = 0.05f }
                        3 -> { project.swing = 0.18f; project.humanize = 0.65f }
                        4 -> { project.swing = 0.5f; project.humanize = 0.35f }
                    }
                    scheduleAutosave()
                    setStatus("Groove set. Press Play to feel it.")
                }
            })
            controls.addView(btn("Tap Tempo", 17f) {
                val now = System.currentTimeMillis()
                val last = lastTapTempoAt
                lastTapTempoAt = now
                if (last > 0 && now - last in 250..2000) {
                    project.bpm = (60000.0 / (now - last)).coerceIn(40.0, 240.0)
                    updateTransport()
                    scheduleAutosave()
                    setStatus("Tempo tapped: ${project.bpm.roundToInt()} BPM.")
                } else {
                    setStatus("Tap Tap Tempo in time with the beat, a few times.")
                }
            })
        }
    }

    private var lastTapTempoAt = 0L

    private fun showAutomationDialog() {
        var param = "volume"
        simpleDialog(
            "Automation — draw curves",
            "Pick a channel and what moves, then drag on the lane to draw " +
                "how it changes over the song. Verse quiet, chorus bright — that kind of thing."
        ) { controls, dialog ->
            val laneView = com.bunny.cryptwave.ui.AutomationView(this)
            laneView.songSteps = maxOf(64.0,
                project.songLengthBars() * project.stepsPerBar.toDouble())
            fun currentLane(): AutomationLane {
                return project.automation.firstOrNull {
                    it.channelIndex == selectedChannelIndex && it.param == param
                } ?: AutomationLane(selectedChannelIndex, param).also {
                    project.automation.add(it)
                }
            }
            fun refreshLane() {
                val lane = currentLane()
                laneView.lane = lane
                when (param) {
                    "tone" -> { laneView.minValue = -1f; laneView.maxValue = 1f }
                    "volume" -> { laneView.minValue = 0f; laneView.maxValue = 1.2f }
                    else -> { laneView.minValue = 0f; laneView.maxValue = 1f }
                }
                laneView.invalidate()
            }
            controls.addView(btn("Channel: ${channelLabel(selectedChannelIndex)} ▾", 17f) { button ->
                showChannelChoice {
                    (button as? Button)?.text =
                        "Channel: ${channelLabel(selectedChannelIndex)} ▾"
                    refreshLane()
                }
            })
            controls.addView(btn("What moves: Volume ▾", 17f) { button ->
                showChoice("What should the curve move?", listOf(
                    "Volume", "Tone (dark to bright)", "Distortion",
                    "Reverb send", "Delay send"
                )) { index ->
                    param = listOf("volume", "tone", "distortion", "reverb", "delay")[index]
                    (button as? Button)?.text = "What moves: ${
                        listOf("Volume", "Tone", "Distortion", "Reverb", "Delay")[index]
                    } ▾"
                    refreshLane()
                }
            })
            laneView.onChanged = { scheduleAutosave() }
            controls.addView(laneView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(240)))
            controls.addView(btn("Clear This Curve", 17f) {
                currentLane().points.clear()
                refreshLane()
                scheduleAutosave()
                setStatus("Automation curve cleared for ${channelLabel(selectedChannelIndex)}.")
            })
            refreshLane()
        }
    }

    private fun showMasteringDialog() {
        simpleDialog(
            "Mastering — finishing loudness",
            "Master preset shapes the exported song: compression, limiter, " +
                "loudness. Raw Demo leaves it mostly alone."
        ) { controls, _ ->
            controls.addView(btn("Master preset: ${project.masterPreset} ▾", 17f) { button ->
                showChoice("Mastering preset", listOf(
                    "Raw Demo (gentle)", "Streaming (balanced loud)",
                    "Club Loud (maximum punch)"
                )) { index ->
                    project.masterPreset =
                        listOf("Raw Demo", "Streaming", "Club Loud")[index]
                    (button as? Button)?.text = "Master preset: ${project.masterPreset} ▾"
                    scheduleAutosave()
                }
            })
            controls.addView(btn(
                "Normalize on export: ${if (project.exportNormalize) "Yes" else "No"} ▾", 17f
            ) { button ->
                showChoice("Normalize (bring peak up to the ceiling)?",
                    listOf("Yes", "No")) { index ->
                    project.exportNormalize = index == 0
                    (button as? Button)?.text =
                        "Normalize on export: ${if (project.exportNormalize) "Yes" else "No"} ▾"
                    scheduleAutosave()
                }
            })
            controls.addView(btn(
                "Fade out at song end: ${if (project.exportFadeOut) "Yes" else "No"} ▾", 17f
            ) { button ->
                showChoice("Fade out the last 2 seconds on export?",
                    listOf("Yes", "No")) { index ->
                    project.exportFadeOut = index == 0
                    (button as? Button)?.text =
                        "Fade out at song end: ${if (project.exportFadeOut) "Yes" else "No"} ▾"
                    scheduleAutosave()
                }
            })
            controls.addView(btn("Check Loudness Now", 17f) {
                setStatus("Rendering to measure loudness...")
                Thread({
                    try {
                        val stereo = renderSongPcm()
                        val result = StudioTools.master(
                            stereo, AudioPlayer.SAMPLE_RATE, project.masterPreset,
                            project.exportNormalize, project.exportFadeOut
                        )
                        handler.post {
                            setStatus(
                                "Master check (${project.masterPreset}): peak " +
                                    "%.1f dB, average %.1f dB. ".format(
                                        result.peakDb, result.rmsDb) +
                                    when {
                                        result.rmsDb > -9 -> "Very loud, club territory."
                                        result.rmsDb > -14 -> "Loud like streaming songs."
                                        result.rmsDb > -20 -> "Comfortable, room to breathe."
                                        else -> "Quiet — normalize or raise master volume."
                                    }
                            )
                        }
                    } catch (e: Exception) {
                        handler.post { setStatus("Loudness check failed: ${e.message}") }
                    }
                }, "cryptwave-master-check").apply { isDaemon = true }.start()
            })
            controls.addView(hint(cpuHintText()))
        }
    }

    private fun showSectionsDialog() {
        simpleDialog(
            "Sections + time signature",
            "Label parts of the song (Intro, Verse, Chorus, Drop) and jump " +
                "to them. Time signature: 4/4 normal, 3/4 goth waltz, 6/8 emo sway."
        ) { controls, dialog ->
            controls.addView(btn(
                "Time signature: ${when (project.stepsPerBar) {
                    12 -> "3/4 (waltz)"; 24 -> "6/8 (sway)"; else -> "4/4"
                }} ▾", 17f
            ) { button ->
                showChoice("Time signature", listOf(
                    "4/4 — normal", "3/4 — goth waltz", "6/8 — emo sway"
                )) { index ->
                    project.stepsPerBar = listOf(16, 12, 24)[index]
                    (button as? Button)?.text =
                        "Time signature: ${listOf("4/4", "3/4 (waltz)", "6/8 (sway)")[index]} ▾"
                    scheduleAutosave()
                    setStatus("Time signature set. Playlist bars follow it.")
                }
            })
            controls.addView(btn("Add Section Label ▾", 17f) {
                showChoice("Label which bar?", (1..16).map { "Bar $it" }) { barIndex ->
                    showChoice("Section name", listOf(
                        "Intro", "Verse", "Pre-Chorus", "Chorus", "Drop",
                        "Breakdown", "Bridge", "Outro"
                    )) { nameIndex ->
                        val name = listOf(
                            "Intro", "Verse", "Pre-Chorus", "Chorus", "Drop",
                            "Breakdown", "Bridge", "Outro"
                        )[nameIndex]
                        project.sections.removeAll { it.bar == barIndex }
                        project.sections.add(SectionLabel(barIndex, name))
                        project.sections.sortBy { it.bar }
                        scheduleAutosave()
                        dialog.dismiss()
                        refreshContent()
                        setStatus("Section \"$name\" at bar ${barIndex + 1}.")
                    }
                }
            })
            for (section in project.sections.toList()) {
                controls.addView(btn(
                    "${section.name} — bar ${section.bar + 1} (tap to jump, hold to delete)",
                    17f
                ) {
                    modeSong = true
                    player.playFromBar(section.bar, project.stepsPerBar)
                    updateTransport()
                    setStatus("Jumped to ${section.name}, bar ${section.bar + 1}.")
                }.apply {
                    setOnLongClickListener {
                        project.sections.remove(section)
                        scheduleAutosave()
                        dialog.dismiss()
                        refreshContent()
                        setStatus("Section \"${section.name}\" removed.")
                        true
                    }
                })
            }
            if (project.sections.isEmpty()) {
                controls.addView(hint("No sections yet. Add Intro / Verse / Chorus labels."))
            }
        }
    }

    private fun showChordArpDialog() {
        simpleDialog(
            "Chord stamp + arpeggiator",
            "Chord stamp writes a whole chord into the selected block. " +
                "Arpeggiator turns a chord into a running pattern on this row."
        ) { controls, dialog ->
            controls.addView(hint(
                "Row: ${channelLabel(selectedChannelIndex)}, step ${stepInput.step + 1}, " +
                    "root ${Names.noteName(lastStepInputMidi)} (play a key to change root)."
            ))
            for ((name, intervals) in StudioTools.CHORDS) {
                controls.addView(btn("Stamp $name chord", 17f) {
                    val written = StudioTools.chordStamp(
                        pattern, selectedChannelIndex, stepInput.step,
                        lastStepInputMidi, intervals
                    )
                    scheduleAutosave()
                    dialog.dismiss()
                    refreshContent()
                    setStatus("$name chord stamped ($written notes) at step ${stepInput.step + 1}.")
                })
            }
            controls.addView(label("Arpeggiator", 18f, bold = true))
            for (mode in listOf("Up", "Down", "Up-Down", "Random")) {
                controls.addView(btn("Arp $mode (minor chord, whole pattern)", 17f) {
                    val chord = listOf(0, 3, 7).map { lastStepInputMidi + it }
                    val written = StudioTools.arpeggiate(
                        pattern, selectedChannelIndex, chord, mode, 1.0, 2
                    )
                    scheduleAutosave()
                    dialog.dismiss()
                    refreshContent()
                    setStatus("Arpeggiator wrote $written notes ($mode) on ${channelLabel(selectedChannelIndex)}.")
                })
            }
        }
    }

    private fun showFillDialog() {
        simpleDialog(
            "Fills, rolls, velocity paint",
            "Fill adds fast hits at the end of the pattern. Roll turns one " +
                "block into fast repeats. Velocity paint makes a row swell or fade."
        ) { controls, dialog ->
            controls.addView(hint("Row: ${channelLabel(selectedChannelIndex)}"))
            controls.addView(btn("Add Fill (last bar, this row)", 17f) {
                val added = StudioTools.addFill(pattern, selectedChannelIndex, 2)
                scheduleAutosave(); dialog.dismiss(); refreshContent()
                setStatus("Fill added: $added hits at the end of ${channelLabel(selectedChannelIndex)}.")
            })
            controls.addView(btn("Add Fast Fill (double speed)", 17f) {
                val added = StudioTools.addFill(pattern, selectedChannelIndex, 4)
                scheduleAutosave(); dialog.dismiss(); refreshContent()
                setStatus("Fast fill added: $added hits.")
            })
            controls.addView(btn("Make Roll at selected step (4 hits)", 17f) {
                val hits = StudioTools.makeRoll(
                    pattern, selectedChannelIndex, stepInput.step, 4)
                scheduleAutosave(); dialog.dismiss(); refreshContent()
                setStatus(
                    if (hits > 0) "Roll made: $hits fast hits at step ${stepInput.step + 1}."
                    else "No block at step ${stepInput.step + 1} on this row to roll."
                )
            })
            controls.addView(btn("Velocity Paint: quiet → loud (this row)", 17f) {
                val painted = StudioTools.velocityPaint(
                    pattern, selectedChannelIndex, 0, pattern.lengthSteps - 1,
                    0.35f, 1.1f)
                scheduleAutosave(); dialog.dismiss(); refreshContent()
                setStatus("Velocity painted on $painted notes, quiet to loud.")
            })
            controls.addView(btn("Velocity Paint: loud → quiet (this row)", 17f) {
                val painted = StudioTools.velocityPaint(
                    pattern, selectedChannelIndex, 0, pattern.lengthSteps - 1,
                    1.1f, 0.35f)
                scheduleAutosave(); dialog.dismiss(); refreshContent()
                setStatus("Velocity painted on $painted notes, loud to quiet.")
            })
            controls.addView(btn("Duplicate Pattern (make unique copy)", 17f) {
                val copy = pattern.copy(pattern.name + " copy")
                player.withAudioLock { project.patterns.add(copy) }
                selectPattern(project.patterns.size - 1)
                scheduleAutosave(); dialog.dismiss(); refreshContent()
                setStatus("Pattern duplicated as \"${copy.name}\" — edit it without changing the original.")
            })
        }
    }


    /** Full vocal rack: every knob adjustable, plain words. */
    private fun showVocalRackDialog(
        layerClip: VocalClip? = null,
        layer: VocalEffectLayer? = null
    ) {
        layerAdjustClip = layerClip
        layerAdjustLayer = layer
        captureVoiceUndo()
        val params = vocalParams
        simpleDialog(
            if (layer != null) {
                "All effects: layer \"${layer.name}\""
            } else "Vocal Rack — every voice effect",
            "Preset: ${Names.vocalPreset(vocalPreset)}. Macros Cluster / Monster / " +
                "Grit / Metal / Space / Words are on the Vocals tab; everything " +
                "else lives here. Every knob is heard live while the vocal plays." +
                if (layer != null) {
                    " These knobs change ONLY this layer."
                } else "",
            onClose = if (layerClip != null) {
                {
                    layerAdjustClip = null
                    layerAdjustLayer = null
                    showVocalStackPanel(layerClip)
                }
            } else null
        ) { controls, _ ->
            addBigStopVocals(controls)
            fun pct(name: String, get: () -> Float, set: (Float) -> Unit) {
                controls.addView(sliderRow(
                    name, (get() * 100).roundToInt(), { "$it%" }
                ) { set(it / 100f); applyVocalTweaksToClip() })
            }
            controls.addView(btn(
                "🎙 Voice Pitcher — pitch, size, breath + full chain ▾",
                18f
            ) { showVoicePitcherPanel(layerClip, layer) })
            controls.addView(label("Pitch + Tone (heard live)", 18f, bold = true))
            controls.addView(vocalPitchSlider())
            controls.addView(hint(
                "Pitch: whole voice higher or lower, in notes (-12..+12)."
            ))
            controls.addView(vocalToneSlider())
            controls.addView(hint("Tone: darker to brighter."))
            addPitchCorrectionControls(
                add = { controls.addView(it) },
                params = params,
                onChange = { applyVocalTweaksToClip() }
            )
            controls.addView(label("Cleanup", 18f, bold = true))
            pct("Noise gate", { params.gateAmount }) { params.gateAmount = it }
            pct("De-esser (tame harsh S sounds)", { params.deEss }) { params.deEss = it }
            pct("Breath reducer", { params.breathReduce }) { params.breathReduce = it }
            pct("Hum remover (50/60 Hz)", { params.humRemove }) { params.humRemove = it }
            pct("Mouth-click reducer", { params.clickReduce }) { params.clickReduce = it }
            controls.addView(btn("Cleanup EQ preset ▾", 17f) {
                showChoice("Vocal EQ preset", listOf(
                    "Clean Vocal", "Bright Pop", "Warm", "Podcast-ish"
                )) { index ->
                    params.toneEq = listOf(0.1f, 0.45f, -0.3f, 0.25f)[index]
                    applyVocalTweaksToClip()
                    setStatus("EQ preset applied as tone shaping.")
                }
            })
            controls.addView(btn(
                "Loudness normalize: ${if (params.normalize) "Yes" else "No"} ▾", 17f
            ) { button ->
                showChoice("Normalize vocal loudness?", listOf("Yes", "No")) { index ->
                    params.normalize = index == 0
                    (button as? Button)?.text =
                        "Loudness normalize: ${if (params.normalize) "Yes" else "No"} ▾"
                    applyVocalTweaksToClip()
                }
            })
            controls.addView(label("Shape the voice more", 18f, bold = true))
            controls.addView(hint(
                "Pitch and Tone are at the top of this rack, so they are " +
                    "never buried."
            ))
            controls.addView(sliderRow(
                "Formant (voice size)",
                ((params.formantShift + 6) / 10 * 100).roundToInt(),
                { percent ->
                    val semis = (percent / 100.0 * 10 - 6).roundToInt()
                    if (semis == 0) "Normal" else "%+d".format(semis)
                }
            ) { percent ->
                params.formantShift = (percent / 100.0 * 10 - 6).roundToInt().toDouble()
                applyVocalTweaksToClip()
            })
            controls.addView(hint("Formant is approximated with tone shaping in this version."))
            pct("Extra distortion", { params.distortionAmount }) {
                params.distortionAmount = it
            }
            controls.addView(btn(
                "Distortion kind: ${params.distortionType.displayName} ▾", 17f
            ) { button ->
                showChoice("Vocal distortion kind",
                    DistortionType.values().map { it.displayName }) { index ->
                    params.distortionType = DistortionType.values()[index]
                    (button as? Button)?.text =
                        "Distortion kind: ${params.distortionType.displayName} ▾"
                    applyVocalTweaksToClip()
                }
            })
            controls.addView(label("Effects", 18f, bold = true))
            controls.addView(label(
                "Chorus, echo, reverb, ring, crush — each its own",
                17f, bold = true
            ))
            addVocalEffectAmountSliders { controls.addView(it) }
            controls.addView(hint(
                "Each starts where the preset puts it; move one and " +
                    "only that effect is yours. Heard live."
            ))
            pct("Harmonizer (third/fifth/octave copies)", { params.harmonizer }) {
                params.harmonizer = it
            }
            pct("Vocoder (true filterbank)", { params.vocoderAmount }) {
                params.vocoderAmount = it
            }
            pct("Flanger", { params.flanger }) { params.flanger = it }
            pct("Phaser", { params.phaser }) { params.phaser = it }
            pct("Telephone", { params.telephone }) { params.telephone = it }
            pct("Megaphone", { params.megaphone }) { params.megaphone = it }
            pct("Whisper enhancer (air)", { params.whisperEnhance }) {
                params.whisperEnhance = it
            }
            pct("Growl enhancer (low weight)", { params.growlEnhance }) {
                params.growlEnhance = it
            }
            pct("Stutter", { params.stutter }) { params.stutter = it }
            controls.addView(btn(
                "Reverse vocal: ${if (params.reverse) "Yes" else "No"} ▾", 17f
            ) { button ->
                showChoice("Play the vocal backwards?", listOf("Yes", "No")) { index ->
                    params.reverse = index == 0
                    (button as? Button)?.text =
                        "Reverse vocal: ${if (params.reverse) "Yes" else "No"} ▾"
                    applyVocalTweaksToClip()
                }
            })
            controls.addView(btn("Voice safety — read before screaming", 17f) {
                showVoiceSafety()
            })
            controls.addView(hint(
                "Takes: record again to keep another take; punch-in by recording " +
                    "over one section from the Playlist vocal row. Input meter and " +
                    "latency calibration are on the Vocals tab."
            ))
        }
    }

    private fun showRootChoice() {
        showChoice("Choose the root note of the scale", Names.ROOT_NAMES) { index ->
            rootPc = index
            setStatus("Scale root is ${Names.ROOT_NAMES[rootPc]} ${Names.SCALES[scaleIndex].first}.")
            refreshContent()
        }
    }

    private fun showScaleChoice() {
        showChoice("Choose a scale", Names.SCALES.map { it.first }) { index ->
            scaleIndex = index
            setStatus("Scale is ${Names.ROOT_NAMES[rootPc]} ${Names.SCALES[scaleIndex].first}.")
            refreshContent()
        }
    }

    /** Hear one note briefly (step taps, piano-roll adds, sound swaps). */
    private fun previewNote(
        instrument: InstrumentId, midi: Int, channelIndex: Int = -1,
        velocity: Float = 0.9f
    ) {
        player.syncLivePattern(pattern)
        player.liveNoteOn(instrument, midi, velocity, channelIndex)
        handler.postDelayed({ player.liveNoteOff(instrument, midi) }, 450)
    }

    private fun channelLabel(index: Int): String {
        val ch = pattern.channels.getOrNull(index) ?: return "Channel ${index + 1}"
        val loaded = if (ch.sampleFileName != null) " — loaded: ${ch.sampleDisplayName}" else ""
        return "${index + 1}. ${ch.displayName()}$loaded"
    }

    private fun cpuHintText(): String {
        val cpu = player.cpuPercent
        return when {
            cpu > 85f -> "Phone load: ${cpu.roundToInt()}% — struggling. " +
                "Mute some channels, or freeze a heavy channel to audio " +
                "(Shape Sound → Freeze) to save power."
            cpu > 65f -> "Phone load: ${cpu.roundToInt()}% — working hard. " +
                "If it crackles, mute a channel or freeze one to audio."
            else -> "Phone load: ${cpu.roundToInt()}% — comfortable."
        }
    }

    // =====================================================================
    // Project helpers: normalise, autosave, preferences, vocal cache
    // =====================================================================

    private fun normalizeProject(target: Project) {
        // Engine core (GridGuard.kt), unit-tested: lengths/notes/rows
        // preserved exactly; index/row clamped only if out of range,
        // never reset to a default pattern.
        val (patternIndex, channelIndex) = ProjectNormalize.normalize(
            target, currentPatternIndex, selectedChannelIndex
        )
        currentPatternIndex = patternIndex
        selectedChannelIndex = channelIndex
        VocalGridRows.ensure(target)
        selectedVocalRowIndex = selectedVocalRowIndex
            .coerceIn(0, maxOf(0, target.vocalRows.size - 1))
    }

    /**
     * Make a pattern (e.g. a loaded loop) the same width as the song.
     * Rows are uncapped, so a wider pattern grows the song's rows
     * instead of losing its extra rows/notes; a narrower one is padded
     * with empty copies of the song's own rows.
     */
    private fun padPatternToSongRows(target: Pattern) {
        val rowCount = maxOf(pattern.channels.size, target.channels.size, 1)
        while (target.channels.size < rowCount) {
            val idx = target.channels.size
            val copy = pattern.channels.getOrNull(idx)?.copy()
                ?: Channel.defaultFor(InstrumentId.CORE[idx % InstrumentId.CORE.size])
            copy.notes.clear()
            target.channels.add(copy)
        }
        for (eachPattern in project.patterns) {
            if (eachPattern === target) continue
            while (eachPattern.channels.size < rowCount) {
                val idx = eachPattern.channels.size
                val copy = target.channels.getOrNull(idx)?.copy()
                    ?: Channel.defaultFor(
                        InstrumentId.CORE[idx % InstrumentId.CORE.size])
                copy.notes.clear()
                eachPattern.channels.add(copy)
            }
        }
        target.lengthSteps = PatternLengths.preserved(target.lengthSteps)
    }

    private fun autosaveFile(): File = File(filesDir, "autosave.json")

    private fun loadInitialProject(): Project {
        val file = autosaveFile()
        if (file.exists()) {
            try {
                val loaded = EngineBridge.loadProject(file.readText())
                return loaded
            } catch (e: Exception) {
                // Broken autosave: fall through to the demo song.
            }
        }
        return try {
            DemoProject.create()
        } catch (e: Exception) {
            ProjectFactory.emptyProject()
        }
    }

    /**
     * Autosave the whole song + where she is. Called after every
     * manual edit (debounced via [scheduleAutosave]), on every
     * navigation, and immediately at take Done / leaving the app,
     * so unsaved work is never lost. [forceUndoSnapshot] is for
     * just before a destructive manual action (clear/delete/
     * replace), so Undo can always bring the exact song back.
     */
    private fun autosave(forceUndoSnapshot: Boolean = false) {
        try {
            // Serialise ONCE and reuse for undo snapshot + file.
            // This used to saveProject() twice on the UI thread
            // after every tweak, doubling the main-thread cost as
            // the project grew (Dec 18 2026 resource guard).
            val snapshot = EngineBridge.saveProject(project)
            if (!restoringUndo) {
                val now = System.currentTimeMillis()
                if (forceUndoSnapshot || now - lastUndoSnapshotAt > 2500) {
                    if (undoStack.lastOrNull() != snapshot) {
                        undoStack.add(snapshot)
                        trimHistory()
                        redoStack.clear()
                    }
                    lastUndoSnapshotAt = now
                }
            }
            if (snapshot != lastAutosaveText) {
                autosaveFile().writeText(snapshot)
                lastAutosaveText = snapshot
            }
            if (::savedText.isInitialized) savedText.text = "Saved ✓"
        } catch (t: Throwable) {
            // Autosave must never crash the app on the way out —
            // Throwable, so an OutOfMemoryError cannot kill it.
            if (::savedText.isInitialized) savedText.text = "Not saved"
        }
    }

    /**
     * Debounced autosave after edits: tempo, patterns, arrangement, mixer,
     * channel effects and vocal settings all land in the autosave file and
     * preferences, so leaving and coming back restores everything exactly.
     * Shows plain "Saving..." / "Saved ✓" feedback in the bottom bar.
     */
    private fun scheduleAutosave() {
        if (::savedText.isInitialized) savedText.text = "Saving..."
        handler.removeCallbacks(autosaveRunnable)
        handler.postDelayed(autosaveRunnable, 300)
    }

    private fun replaceProject(newProject: Project, message: String) {
        if (recordMyKeysActive) cancelRecordMyKeys()
        lastTake = null
        if (player.playing) player.stopTransport()
        stopPreview()
        // Unsaved work is NEVER lost by loading/new/template: the
        // song she was working on is autosaved and kept as a
        // recovery copy in her saved songs before anything replaces
        // it. (Before V3.6 the autosave was overwritten by the new
        // song, so unsaved work vanished.)
        try {
            autosave(forceUndoSnapshot = true)
            val recovery = File(
                projectsDir(),
                safeFileName(project.name) + " (recovery " +
                    java.text.SimpleDateFormat(
                        "yyyy-MM-dd HH-mm", java.util.Locale.US
                    ).format(java.util.Date()) + ").json"
            )
            recovery.writeText(EngineBridge.saveProject(project))
        } catch (e: Exception) {
            // Recovery is a safety net; loading still goes ahead.
        }
        project = newProject
        currentPatternIndex = 0
        stepPage = 0
        pianoPage = 0
        normalizeProject(project)
        loadMediaCache()
        player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
        player.syncLivePattern(pattern)
        player.setPattern(0)
        autosave()
        savePreferences()
        showTab(Tab.PATTERN)
        setStatus(
            message + " Your previous song was kept as a recovery " +
                "copy in Load a Saved Song."
        )
    }

    private fun vocalsDir(): File {
        val dir = File(filesDir, "vocals")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Load vocal WAVs referenced by the song (plus the newest recording). */
    private fun loadVocalCache() {
        for (clip in project.vocalClips) {
            if (!vocalAudio.containsKey(clip.fileName)) {
                val file = File(vocalsDir(), clip.fileName)
                if (file.exists()) {
                    try {
                        vocalAudio[clip.fileName] = EngineBridge.readWav(file.readBytes())
                    } catch (e: Exception) {
                        // Missing/broken vocal file: song still plays without it.
                    }
                }
            }
        }
        if (lastVocalFile == null) {
            val newest = vocalsDir().listFiles { file -> file.name.endsWith(".wav") }
                ?.maxByOrNull { it.lastModified() }
            if (newest != null) {
                lastVocalFile = newest.name
                if (!vocalAudio.containsKey(newest.name)) {
                    try {
                        vocalAudio[newest.name] = EngineBridge.readWav(newest.readBytes())
                    } catch (e: Exception) {
                        // ignore
                    }
                }
            }
        }
    }

    private fun restorePreferences() {
        val prefs = getSharedPreferences("cryptwave", Context.MODE_PRIVATE)
        val presetName = prefs.getString("vocalPreset", null)
        vocalPreset = VocalPreset.values().firstOrNull { it.name == presetName }
            ?: VocalPreset.CLASSIC_HELLEKTRO
        vocalParams = try {
            EngineBridge.vocalParams(vocalPreset)
        } catch (e: Exception) {
            VocalParams()
        }
        if (prefs.contains("macroCluster")) {
            vocalParams.cluster = prefs.getFloat("macroCluster", vocalParams.cluster)
            vocalParams.grit = prefs.getFloat("macroGrit", vocalParams.grit)
            vocalParams.metal = prefs.getFloat("macroMetal", vocalParams.metal)
            vocalParams.space = prefs.getFloat("macroSpace", vocalParams.space)
            vocalParams.monster = prefs.getFloat("macroMonster", vocalParams.monster)
        }
        keyboardOctave = prefs.getInt("keyboardOctave", 4).coerceIn(1, 6)
        // Wide finger-friendly keys by default: about 10-11 white keys in
        // landscape (1.5 octaves), fewer/wider in portrait (1 octave).
        val defaultOctaves =
            if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                1.5f
            } else {
                1.0f
            }
        visibleOctaves = prefs.getFloat("visibleOctaves", defaultOctaves).toDouble()
        keyboardSizeFraction =
            prefs.getFloat("keyboardSizeFraction", (1.0 / 3.0).toFloat()).toDouble()
        keyWidthScale = prefs.getFloat("keyWidthScale", 1.0f).coerceIn(0.6f, 1.8f)
        showKeyLabels = prefs.getBoolean("showKeyLabels", true)
        sustainOn = prefs.getBoolean("sustainOn", false)
        scaleLock = prefs.getBoolean("scaleLock", false)
        rootPc = prefs.getInt("rootPc", 0).coerceIn(0, 11)
        scaleIndex = prefs.getInt("scaleIndex", 0).coerceIn(0, Names.SCALES.size - 1)
        synthOctave = prefs.getInt("synthOctave", 4).coerceIn(1, 6)
        synthShowLabels = prefs.getBoolean("synthShowLabels", showKeyLabels)
        // 3.31: Bunny asked for note letters on the keys. Turn
        // labels on once (her saved setting had them off); the
        // Labels toggles still work afterwards.
        if (!prefs.contains("keyLabelsV331")) {
            showKeyLabels = true
            synthShowLabels = true
            prefs.edit().putBoolean("keyLabelsV331", true)
                .putBoolean("showKeyLabels", true)
                .putBoolean("synthShowLabels", true).apply()
        }
        synthScaleLock = prefs.getBoolean("synthScaleLock", false)
        synthRootPc = prefs.getInt("synthRootPc", 0).coerceIn(0, 11)
        synthScaleIndex = prefs.getInt("synthScaleIndex", 0).coerceIn(0, Names.SCALES.size - 1)
        synthPanelSizeFraction = prefs.getFloat("synthPanelSizeFraction", (1.0 / 3.0).toFloat()).toDouble()
        synthLayersOn = prefs.getBoolean("synthLayersOn", false)
        synthKeyHeightPortraitDp = KeyboardLayout.clampSynthKeyHeightDp(
            prefs.getInt("synthKeyHeightPortraitDp", 280), false
        )
        synthKeyHeightLandscapeDp = KeyboardLayout.clampSynthKeyHeightDp(
            prefs.getInt("synthKeyHeightLandscapeDp", 140), true
        )
        synthKeyHeightTwoThirds =
            KeyboardLayout.synthKeyHeightTwoThirdsFromSaved(
                if (prefs.contains("synthKeyHeightTwoThirds")) {
                    prefs.getBoolean("synthKeyHeightTwoThirds", false)
                } else null
            )
        synthKeyWidthScale = KeyboardLayout.clampSynthKeyWidthScale(
            prefs.getFloat("synthKeyWidthScale", 1.0f)
        )
        synthWhiteKeyCount = KeyboardLayout.clampSynthWhiteKeyCount(
            prefs.getInt("synthWhiteKeyCount", 11)
        )
        selectedChannelIndex = prefs.getInt("selectedChannel", 5).coerceAtLeast(0)
        if (prefs.getString("theme", null) == "Custom Glass") {
            CryptColors.applyCustomTint(prefs.getInt("customTint", CryptColors.customTint))
        } else {
            CryptColors.applyTheme(prefs.getString("theme", "Violet Crypt") ?: "Violet Crypt")
        }
        currentPatternIndex = prefs.getInt("currentPattern", 0).coerceAtLeast(0)
        stepPage = prefs.getInt("stepPage", 0).coerceAtLeast(0)
        currentTab = Tab.values().firstOrNull {
            it.name == prefs.getString("currentTab", null)
        } ?: Tab.PATTERN
        quantizeStrength = QuantizeStrength.values().firstOrNull {
            it.name == prefs.getString("tidyTiming", null)
        } ?: RecordMyKeys.DEFAULT_QUANTIZE
        recordCountIn = prefs.getBoolean("recordCountIn", true)
        recordMode = RecordMyKeysMode.values().firstOrNull {
            it.name == prefs.getString("recordMode", null)
        } ?: RecordMyKeysMode.LAYER
        modeSong = prefs.getBoolean("modeSong", false)
        vocalStartBar = prefs.getInt("vocalStartBar", 0).coerceIn(0, 31)
        vocalCountIn = prefs.getBoolean("vocalCountIn", true)
        // Alone defaults silent: no count-in, no metronome.
        vocalAloneCountIn = prefs.getBoolean("vocalAloneCountIn", false)
        vocalAloneMetronome = prefs.getBoolean("vocalAloneMetronome", false)
        hearMyselfVolume = prefs.getFloat(
            "hearMyselfVolume", LiveMonitor.DEFAULT_VOLUME
        ).coerceIn(0f, 1.5f)
        currentUserPresetName = prefs.getString("currentUserPresetName", null)
        saveFolders.clear()
        saveFolders.putAll(
            SaveFolders.decodeChoices(prefs.getString("saveFolders", null))
        )
        recentLoads = RecentLoads.decode(prefs.getString("recentLoads", null))
        midiLearnedCc = prefs.getInt("midiLearnedCc", -1).coerceIn(-1, 127)
        midiRouter.restoreLearnedMasterVolume(midiLearnedCc)
        midiEnabled = prefs.getBoolean("midiEnabled", true)
        midiSelectedDeviceName = prefs.getString("midiSelectedDeviceName", null)
        if (prefs.contains("macroWords")) {
            try {
                EngineBridge.setWords(
                    vocalParams,
                    prefs.getFloat("macroWords", EngineBridge.getWords(vocalParams))
                )
            } catch (e: Exception) {
                // ignore
            }
        }
    }

    private fun savePreferences() {
        try {
            getSharedPreferences("cryptwave", Context.MODE_PRIVATE).edit()
                .putString("vocalPreset", vocalPreset.name)
                .putFloat("macroCluster", vocalParams.cluster)
                .putFloat("macroGrit", vocalParams.grit)
                .putFloat("macroMetal", vocalParams.metal)
                .putFloat("macroSpace", vocalParams.space)
                .putFloat("macroMonster", vocalParams.monster)
                .putInt("keyboardOctave", keyboardOctave)
                .putFloat("visibleOctaves", visibleOctaves.toFloat())
                .putFloat("keyboardSizeFraction", keyboardSizeFraction.toFloat())
                .putFloat("keyWidthScale", keyWidthScale)
                .putBoolean("showKeyLabels", showKeyLabels)
                .putBoolean("sustainOn", sustainOn)
                .putBoolean("scaleLock", scaleLock)
                .putInt("rootPc", rootPc)
                .putInt("scaleIndex", scaleIndex)
                .putInt("synthOctave", synthOctave)
                .putBoolean("synthShowLabels", synthShowLabels)
                .putBoolean("synthScaleLock", synthScaleLock)
                .putInt("synthRootPc", synthRootPc)
                .putInt("synthScaleIndex", synthScaleIndex)
                .putFloat("synthPanelSizeFraction", synthPanelSizeFraction.toFloat())
                .putBoolean("synthLayersOn", synthLayersOn)
                .putInt("synthKeyHeightPortraitDp", synthKeyHeightPortraitDp)
                .putInt("synthKeyHeightLandscapeDp", synthKeyHeightLandscapeDp)
                .putBoolean("synthKeyHeightTwoThirds", synthKeyHeightTwoThirds)
                .putFloat("synthKeyWidthScale", synthKeyWidthScale)
                .putInt("synthWhiteKeyCount", synthWhiteKeyCount)
                .putInt("selectedChannel", selectedChannelIndex)
                .putInt("currentPattern", currentPatternIndex)
                .putInt("stepPage", stepPage)
                .putString("currentTab", currentTab.name)
                .putString("tidyTiming", quantizeStrength.name)
                .putBoolean("recordCountIn", recordCountIn)
                .putString("recordMode", recordMode.name)
                .putBoolean("modeSong", modeSong)
                .putInt("vocalStartBar", vocalStartBar)
                .putBoolean("vocalCountIn", vocalCountIn)
                .putBoolean("vocalAloneCountIn", vocalAloneCountIn)
                .putBoolean("vocalAloneMetronome", vocalAloneMetronome)
                .putFloat("hearMyselfVolume", hearMyselfVolume)
                .putString("currentUserPresetName", currentUserPresetName)
                .putString("saveFolders", SaveFolders.encodeChoices(saveFolders))
                .putString("recentLoads", RecentLoads.encode(recentLoads))
                .putInt("midiLearnedCc", midiLearnedCc)
                .putBoolean("midiEnabled", midiEnabled)
                .putString("midiSelectedDeviceName", midiSelectedDeviceName)
                .putString("theme", CryptColors.themeName)
                .putInt("customTint", CryptColors.customTint)
                .putFloat(
                    "macroWords",
                    try {
                        EngineBridge.getWords(vocalParams)
                    } catch (e: Exception) {
                        0.5f
                    }
                )
                .apply()
        } catch (e: Exception) {
            // ignore
        }
    }

    // =====================================================================
    // Playhead polling (50 ms): step grid, piano roll, song grid, recording
    // =====================================================================

    private fun pollPlayhead() {
        if (currentTab == Tab.DJ) refreshDjLabels()
        if (recordingMix && player.mixCaptureFull) {
            finishRecordWholeMix()
        }
        if (recording) {
            val seconds = (System.currentTimeMillis() - recordStartedAt) / 1000
            val peak = synchronized(recordedChunks) {
                recordedChunks.lastOrNull()?.maxOfOrNull {
                    kotlin.math.abs(it.toInt())
                } ?: 0
            } / 32768f
            val bars = (peak * 20).roundToInt().coerceIn(0, 20)
            val meter = "█".repeat(bars) + "░".repeat(20 - bars)
            val guidance = when {
                peak > 0.92f -> "TOO LOUD — move back a little."
                peak > 0.35f -> "Good level."
                peak > 0.08f -> "A bit quiet — closer or louder."
                else -> "Very quiet — check the mic."
            }
            recordStatusText?.text =
                "Recording... $seconds s  [$meter] $guidance"
            // Optional metronome for an alone take: click each beat
            // at the song tempo. Off by default; only if she turned
            // it on. (Headphones, or the mic hears the clicks.)
            if (vocalRecordMode == VocalRecordMode.ALONE &&
                vocalAloneMetronome
            ) {
                val beat = VocalRecordModes.metronomeBeat(
                    System.currentTimeMillis() - recordStartedAt,
                    project.bpm
                )
                if (beat >= 0 && beat != vocalMetronomeBeat) {
                    vocalMetronomeBeat = beat
                    previewNote(
                        InstrumentId.RIM,
                        if (VocalRecordModes.isAccentBeat(beat)) 84 else 72
                    )
                }
            }
        }
        if (!player.playing) {
            if (overdubMetronome && recordMyKeysActive && !recordCountingIn) {
                val beat = floor(
                    RecordMyKeys.stepsForElapsed(
                        SystemClock.elapsedRealtime() - recordStartedAtMs,
                        project.bpm
                    ) / 4.0
                ).toInt()
                if (beat != lastBeatHeard) {
                    lastBeatHeard = beat
                    previewNote(InstrumentId.RIM, if (beat % 4 == 0) 84 else 72)
                }
            }
            if (lastPlayheadColumn != -1) {
                lastPlayheadColumn = -1
                refreshStepColors(-1)
            }
            pianoView?.let {
                if (it.playheadStep != -1.0) {
                    it.playheadStep = -1.0
                    it.invalidate()
                }
            }
            return
        }
        if (overdubMetronome && recordMyKeysActive && !recordCountingIn) {
            val beat = floor(player.currentStep / 4.0).toInt()
            if (beat != lastBeatHeard) {
                lastBeatHeard = beat
                previewNote(InstrumentId.RIM, if (beat % 4 == 0) 84 else 72)
            }
        }
        // CPU guard: plain words, at most once a minute, never a pop-up.
        val now = System.currentTimeMillis()
        if (player.cpuPercent > 85f && now - cpuWarnedAt > 60_000) {
            cpuWarnedAt = now
            setStatus(
                "The phone is working very hard (${player.cpuPercent.roundToInt()}%). " +
                    "If the sound crackles, mute a channel, or freeze one to audio " +
                    "(Shape Sound → Freeze This Channel)."
            )
        }
        val step = player.currentStep
        if (currentTab == Tab.PATTERN && stepGridView != null) {
            val stepInPattern = floor(step).toInt()
                .coerceIn(0, maxOf(0, pattern.lengthSteps - 1))
            val column = stepInPattern // every step is drawn
            if (column != lastPlayheadColumn) {
                lastPlayheadColumn = column
                refreshStepColors(column)
            }
        }
        if (currentTab == Tab.PIANO) {
            pianoView?.let { view ->
                val viewStep = if (modeSong) -1.0
                else step.mod(maxOf(1, pattern.lengthSteps).toDouble())
                if (kotlin.math.abs(viewStep - view.playheadStep) > 0.2) {
                    view.playheadStep = viewStep
                    view.invalidate()
                }
            }
        }
        if (currentTab == Tab.SONG && songCellButtons.isNotEmpty()) {
            val bar = if (modeSong) floor(step / 16.0).toInt() else -1
            if (bar != lastSongBar) {
                lastSongBar = bar
                refreshSongCells(bar)
            }
        }
    }

    // =====================================================================
    // Pattern tab: step sequencer
    // =====================================================================

    // =====================================================================
    // Vocal grid rows + highlight/copy/paste (Dec 17)
    // =====================================================================

    /** Pick the vocal row recordings land on; voice boxes follow it. */
    private fun selectVocalRow(index: Int, announce: Boolean = true) {
        VocalGridRows.ensure(project)
        selectedVocalRowIndex = index.coerceIn(0, project.vocalRows.size - 1)
        val row = project.vocalRows[selectedVocalRowIndex]
        vocalPreset = row.preset
        // Same object: pitch/tone sliders shape the row live.
        vocalParams = row.params
        currentUserPresetName = null
        stepGridView?.let {
            it.selectedVocalRow = selectedVocalRowIndex
            it.invalidate()
        }
        if (announce) {
            setStatus(
                "Vocal row \"${row.name}\" chosen. New vocal recordings " +
                    "land on this row. Tap the row name or Adjust for the " +
                    "full Vocals panel for this row."
            )
        }
    }

    /** Blocks ready for the canvas, spanning their real length. */
    private fun vocalBlockViews(): List<VocalBlockView> {
        VocalGridRows.ensure(project)
        return project.vocalClips.mapNotNull { clip ->
            val rowIndex = VocalGridRows.rowIndexOf(project, clip)
            if (rowIndex < 0) return@mapNotNull null
            val row = project.vocalRows[rowIndex]
            val duration = when {
                clip.durationSteps > 0.0 -> clip.durationSteps
                vocalAudio[clip.fileName] != null -> {
                    val seconds = vocalAudio[clip.fileName]!!.size /
                        AudioPlayer.SAMPLE_RATE.toDouble()
                    val trimmed = (if (clip.trimEndSec > clip.trimStartSec) {
                        clip.trimEndSec
                    } else seconds) - clip.trimStartSec
                    VocalGridRows.durationStepsFor(project, trimmed)
                }
                else -> project.stepsPerBar.toDouble()
            }
            VocalBlockView(
                clip, rowIndex, clip.startStep(project), duration,
                clip.name.ifBlank { row.name },
                clip.mute || row.mute
            )
        }
    }

    private fun gridPlayheadStep(): Int =
        if (player.playing) floor(player.currentStep).toInt().coerceAtLeast(0)
        else vocalStartBar * project.stepsPerBar

    private fun selectionWords(): String {
        val sel = gridSelection ?: return "No squares highlighted yet."
        val music = pattern.channels.size
        fun rowName(unified: Int): String = if (unified < music) {
            pattern.channels.getOrNull(unified)?.displayName() ?: "music row"
        } else {
            project.vocalRows.getOrNull(unified - music)?.name ?: "vocal row"
        }
        return "Highlighted steps ${sel.firstStep + 1}–${sel.lastStep + 1}, " +
            "${rowName(sel.firstRow)}" +
            (if (sel.lastRow != sel.firstRow) " to ${rowName(sel.lastRow)}" else "") +
            ". Copy, Cut or Duplicate it, or tap Done."
    }

    /** Paste the clipboard at a unified row/step, undo-safe. */
    private fun doGridPaste(unifiedRow: Int, step: Int) {
        val clipboard = gridClipboard
        if (clipboard == null) {
            setStatus("Nothing copied yet. Tap Select, drag over squares, tap Copy.")
            return
        }
        autosave(forceUndoSnapshot = true)
        val error = GridClipboardEngine.paste(
            project, currentPatternIndex, clipboard, unifiedRow, step,
            repeat = gridPasteRepeat
        )
        if (error != null) {
            setStatus(error)
            return
        }
        gridPasteArmed = false
        player.refreshVocals(vocalAudio)
        autosave(forceUndoSnapshot = true)
        refreshContent()
        val pastLoop = clipboard.noteCount > 0 &&
            step + clipboard.widthSteps * gridPasteRepeat > pattern.lengthSteps
        setStatus(
            "Pasted ${clipboard.summary()}" +
                (if (gridPasteRepeat > 1) " x$gridPasteRepeat" else "") +
                " at step ${step + 1}. Undo (in the Select row) takes it back." +
                (if (pastLoop) {
                    " Note: music past step ${pattern.lengthSteps} is past " +
                        "the loop point — lengthen the grid to hear it."
                } else "")
        )
        gridPasteRepeat = 1
    }

    private fun removeVocalRowUi(rowIndex: Int) {
        VocalGridRows.ensure(project)
        val row = project.vocalRows.getOrNull(rowIndex) ?: return
        if (!VocalGridRows.canRemove(project, rowIndex)) {
            setStatus(
                "This is the only vocal row left, so it cannot be " +
                    "removed. A song always keeps at least one."
            )
            return
        }
        val blocks = VocalGridRows.clipsOnRow(project, row).size
        showConfirm(
            "Remove vocal row?",
            "Remove \"${row.name}\" and its $blocks vocal block(s) from " +
                "the grid? The recordings stay in My Vocals. " +
                "${project.vocalRows.size - 1} vocal row(s) will be left. " +
                "Undo brings the row back.",
            "Yes, remove it"
        ) {
            autosave(forceUndoSnapshot = true)
            VocalGridRows.remove(project, rowIndex)
            selectedVocalRowIndex = selectedVocalRowIndex
                .coerceIn(0, project.vocalRows.size - 1)
            player.refreshVocals(vocalAudio)
            autosave(forceUndoSnapshot = true)
            refreshContent()
            setStatus("Vocal row \"${row.name}\" removed.")
        }
    }

    /** Tap on a vocal row: block menu, or choose the row. */
    private fun onVocalGridTap(rowIndex: Int, step: Int) {
        VocalGridRows.ensure(project)
        val row = project.vocalRows.getOrNull(rowIndex) ?: return
        val block = vocalBlockViews()
            .filter {
                it.rowIndex == rowIndex &&
                    step >= floor(it.startStep).toInt() &&
                    step < it.startStep + maxOf(1.0, it.durationSteps)
            }
            .lastOrNull()?.clip
        if (block == null) {
            // Selecting a vocal row on the grid opens the full
            // Vocals panel for that row, right here with the music.
            showVocalRowAdjust(rowIndex)
        } else {
            selectVocalRow(rowIndex, announce = false)
            showVocalBlockMenu(block, rowIndex, step)
        }
    }

    private fun showVocalBlockMenu(clip: VocalClip, rowIndex: Int, tappedStep: Int) {
        val row = project.vocalRows.getOrNull(rowIndex)
        val name = clip.name.ifBlank { row?.name ?: "Vocal block" }
        showChoice(
            "\"$name\" on ${row?.name ?: "vocal row"}, " +
                "step ${floor(clip.startStep(project)).toInt() + 1}",
            listOf(
                "Adjust voice — full panel (this row)",
                "✂️ Edit this voice clip — cut / copy / paste / drop over",
                "Move — to another row / step",
                "Copy — to another row / step",
                "Split here (step ${tappedStep + 1})",
                "Trim — start / end / length",
                "Rename this block",
                "Remove this block"
            )
        ) { index ->
            when (index) {
                0 -> showVocalRowAdjust(rowIndex, clip)
                1 -> showVocalClipEdit(clip, rowIndex, tappedStep)
                2 -> pickBlockDestination(clip, copy = false)
                3 -> pickBlockDestination(clip, copy = true)
                4 -> {
                    autosave(forceUndoSnapshot = true)
                    val second = VocalGridRows.splitBlock(
                        project, clip, tappedStep.toDouble()
                    )
                    if (second == null) {
                        setStatus(
                            "Tap inside the block (not on its first " +
                                "square) to split it there."
                        )
                    } else {
                        autosave(forceUndoSnapshot = true)
                        refreshContent()
                        setStatus(
                            "Split at step ${tappedStep + 1}: two blocks " +
                                "now, same row. Undo joins them back."
                        )
                    }
                }
                5 -> showVocalBlockTrim(clip)
                6 -> showTextInput("Block name", name, false) { newName ->
                    if (newName.isNotBlank()) clip.name = newName.trim()
                    scheduleAutosave()
                    refreshContent()
                }
                7 -> showConfirm(
                    "Remove vocal block?",
                    "Take \"$name\" off the grid? The recording stays " +
                        "in My Vocals. Undo brings the block back.",
                    "Yes, remove it"
                ) {
                    autosave(forceUndoSnapshot = true)
                    VocalGridRows.removeBlock(project, clip)
                    player.refreshVocals(vocalAudio)
                    autosave(forceUndoSnapshot = true)
                    refreshContent()
                    setStatus("Vocal block \"$name\" removed from the grid.")
                }
            }
        }
    }

    private fun pickBlockDestination(clip: VocalClip, copy: Boolean) {
        VocalGridRows.ensure(project)
        val verb = if (copy) "Copy" else "Move"
        showChoice(
            "$verb to which vocal row?",
            project.vocalRows.map { it.name } +
                listOf("$verb to the playhead (same row)")
        ) { index ->
            if (index >= project.vocalRows.size) {
                val rowIndex = VocalGridRows.rowIndexOf(project, clip)
                    .coerceAtLeast(0)
                finishBlockDestination(clip, copy, rowIndex, gridPlayheadStep())
            } else {
                showTextInput(
                    "$verb to step number (1 = first square)",
                    (floor(clip.startStep(project)).toInt() + 1).toString(),
                    true
                ) { text ->
                    val step = (text.toIntOrNull() ?: 1).coerceAtLeast(1) - 1
                    finishBlockDestination(clip, copy, index, step)
                }
            }
        }
    }

    private fun finishBlockDestination(
        clip: VocalClip, copy: Boolean, rowIndex: Int, step: Int
    ) {
        autosave(forceUndoSnapshot = true)
        val ok = if (copy) {
            VocalGridRows.copyBlock(project, clip, rowIndex, step.toDouble()) != null
        } else {
            VocalGridRows.moveBlock(project, clip, rowIndex, step.toDouble())
        }
        if (!ok) {
            setStatus("That row is not there any more. Nothing changed.")
            return
        }
        selectedVocalRowIndex = rowIndex
        player.refreshVocals(vocalAudio)
        autosave(forceUndoSnapshot = true)
        refreshContent()
        setStatus(
            (if (copy) "Copied" else "Moved") +
                " to \"${project.vocalRows[rowIndex].name}\", step ${step + 1}. " +
                "It sounds like that row now."
        )
    }

    private fun showVocalBlockTrim(clip: VocalClip) {
        val endWords = if (clip.trimEndSec > clip.trimStartSec) {
            "%.2f s".format(clip.trimEndSec)
        } else "the end"
        showChoice(
            "Trim: starts %.2f s in, ends at %s, spans %s steps".format(
                clip.trimStartSec, endWords,
                if (clip.durationSteps > 0) {
                    clip.durationSteps.roundToInt().toString()
                } else "its whole length"
            ),
            listOf(
                "Start a little later (+0.1 s)",
                "Start a little earlier (-0.1 s)",
                "End a little earlier (-0.1 s)",
                "End a little later (+0.1 s)",
                "Half as long on the grid",
                "Twice as long on the grid",
                "Reset trim (whole recording)"
            )
        ) { index ->
            autosave(forceUndoSnapshot = true)
            val audioSec = vocalAudio[clip.fileName]?.let {
                it.size / AudioPlayer.SAMPLE_RATE.toDouble()
            }
            when (index) {
                0 -> VocalGridRows.trimBlock(
                    clip, clip.trimStartSec + 0.1, clip.trimEndSec
                )
                1 -> VocalGridRows.trimBlock(
                    clip, maxOf(0.0, clip.trimStartSec - 0.1), clip.trimEndSec
                )
                2 -> {
                    val end = if (clip.trimEndSec > clip.trimStartSec) {
                        clip.trimEndSec
                    } else audioSec ?: (clip.trimStartSec + 1.0)
                    VocalGridRows.trimBlock(clip, clip.trimStartSec, end - 0.1)
                }
                3 -> {
                    val end = if (clip.trimEndSec > clip.trimStartSec) {
                        clip.trimEndSec
                    } else audioSec ?: (clip.trimStartSec + 1.0)
                    VocalGridRows.trimBlock(clip, clip.trimStartSec, end + 0.1)
                }
                4 -> {
                    val dur = if (clip.durationSteps > 0) clip.durationSteps
                        else project.stepsPerBar.toDouble()
                    VocalGridRows.trimBlock(
                        clip, clip.trimStartSec, clip.trimEndSec,
                        maxOf(1.0, dur / 2)
                    )
                }
                5 -> {
                    val dur = if (clip.durationSteps > 0) clip.durationSteps
                        else project.stepsPerBar.toDouble()
                    VocalGridRows.trimBlock(
                        clip, clip.trimStartSec, clip.trimEndSec, dur * 2
                    )
                }
                6 -> VocalGridRows.trimBlock(clip, 0.0, -1.0, 0.0)
            }
            autosave(forceUndoSnapshot = true)
            refreshContent()
            setStatus("Trim set. Play it to hear exactly that part.")
        }
    }

    /**
     * Voice clip editing (Bunny, Dec 19): cut a clip, copy a
     * certain part and paste it, take a part out, edit just a
     * small part with its own effects, drop a part over another
     * part. Big plain controls; every edit is non-destructive
     * (the recording file is never touched) and Undo takes it
     * back. Opened from the Vocals tab, the grid block menu and
     * the grid vocal panel — same editor everywhere.
     */
    private fun showVocalClipEdit(
        clip: VocalClip, rowIndex: Int, tappedStep: Int? = null
    ) {
        VocalGridRows.ensure(project)
        val row = project.vocalRows.getOrNull(rowIndex) ?: run {
            setStatus("That vocal row is not there any more.")
            return
        }
        val audioSec = vocalAudio[clip.fileName]?.let {
            it.size / AudioPlayer.SAMPLE_RATE.toDouble()
        }
        val clipStart = floor(clip.startStep(project)).toInt()
        val clipEnd = floor(
            VocalClipEdit.endStepOf(project, clip, audioSec)
        ).toInt().coerceAtLeast(clipStart + 1)
        var fromStep = (tappedStep ?: clipStart)
            .coerceIn(clipStart, maxOf(clipStart, clipEnd - 1))
        var toStep = minOf(clipEnd, fromStep + 4)
            .coerceAtLeast(fromStep + 1)
        var pasteRowIndex = rowIndex

        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label(
            "✂️ Edit voice clip: " +
                clip.name.ifBlank { row.name }, 20f, bold = true
        ))
        column.addView(hint(
            "This clip runs from step ${clipStart + 1} to step " +
                "$clipEnd on \"${row.name}\". Pick a part with the " +
                "step numbers, then cut it, copy it, take it out, " +
                "or change just that part. Your recording itself " +
                "is never changed, and Undo takes any edit back."
        ))

        fun numberInput(initial: Int): EditText {
            val input = EditText(this)
            input.setText(initial.toString())
            input.textSize = 19f
            input.setTextColor(CryptColors.TEXT)
            input.inputType = InputType.TYPE_CLASS_NUMBER
            input.minHeight = dp(60)
            return input
        }
        val fromInput = numberInput(fromStep + 1)
        val toInput = numberInput(toStep + 1)
        column.addView(label("Part to work on (step numbers)", 18f, bold = true))
        column.addView(row(label("From step", 17f), fromInput))
        column.addView(row(label("To step", 17f), toInput))
        column.addView(hint(
            "Example: From 5, To 9 works on steps 5, 6, 7 and 8."
        ))

        fun readSection(): Pair<Int, Int>? {
            val from = fromInput.text.toString().toIntOrNull()
            val to = toInput.text.toString().toIntOrNull()
            if (from == null || to == null) {
                setStatus(
                    "Type step numbers first, like From 5 and To 9. " +
                        "Nothing changed."
                )
                return null
            }
            fromStep = from - 1
            toStep = to - 1
            return fromStep to toStep
        }

        fun finish(
            result: com.bunny.cryptwave.engine.VocalEditResult,
            doneWords: String, reopenClip: VocalClip? = clip
        ) {
            if (!result.ok) {
                setStatus(result.error ?: "Nothing changed.")
                return
            }
            player.refreshVocals(vocalAudio)
            autosave(forceUndoSnapshot = true)
            refreshContent()
            setStatus(doneWords)
            dialog.dismiss()
            val target = reopenClip?.takeIf { it in project.vocalClips }
            if (target != null) {
                val targetRow = VocalGridRows.rowIndexOf(project, target)
                    .takeIf { it >= 0 } ?: rowIndex
                showVocalClipEdit(target, targetRow, fromStep)
            }
        }

        fun big(text: String, onClick: () -> Unit): Button {
            val button = btn(text, 18f) { onClick() }
            button.minHeight = dp(64)
            button.minimumHeight = dp(64)
            column.addView(button)
            return button
        }

        column.addView(label("Cut it into pieces", 18f, bold = true))
        big("✂️ Split at the playhead") {
            autosave(forceUndoSnapshot = true)
            val at = gridPlayheadStep()
            finish(
                VocalClipEdit.splitAt(
                    project, clip, at.toDouble(), audioSec
                ),
                "Split at step ${at + 1}: two pieces now. " +
                    "Undo joins them back."
            )
        }
        big("✂️ Split at the From step") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            finish(
                VocalClipEdit.splitAt(
                    project, clip, section.first.toDouble(), audioSec
                ),
                "Split at step ${section.first + 1}: two pieces " +
                    "now. Undo joins them back."
            )
        }
        big("Crop — keep only this part") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            finish(
                VocalClipEdit.cropToSection(
                    project, clip, section.first.toDouble(),
                    section.second.toDouble(), audioSec
                ),
                "Cropped: only steps ${section.first + 1} to " +
                    "${section.second} play now. The rest of the " +
                    "recording is still safe; Undo brings it back."
            )
        }
        big("Trim start / end a little ▾") {
            dialog.dismiss()
            showVocalBlockTrim(clip)
        }

        column.addView(label("Copy, cut, take out", 18f, bold = true))
        big("📋 Copy this part") {
            val section = readSection() ?: return@big
            val result = VocalClipEdit.copySection(
                project, clip, section.first.toDouble(),
                section.second.toDouble(), audioSec
            )
            if (!result.ok) {
                setStatus(result.error ?: "Nothing copied.")
            } else {
                vocalSectionClipboard = result.clip
                setStatus(
                    "Copied steps ${section.first + 1} to " +
                        "${section.second}. Now paste it below — " +
                        "insert, drop over, or overlay."
                )
            }
        }
        big("✂️ Cut this part out (leave a gap)") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            val result = VocalClipEdit.cutSection(
                project, clip, section.first.toDouble(),
                section.second.toDouble(), closeGap = false,
                audioSec = audioSec
            )
            if (result.ok) vocalSectionClipboard = result.clip
            finish(
                result,
                "Cut out steps ${section.first + 1} to " +
                    "${section.second}; a gap is left there and " +
                    "the part is copied, ready to paste. Undo " +
                    "brings it back.",
                reopenClip = project.vocalClips.firstOrNull {
                    it.trackId == row.id
                }
            )
        }
        big("✂️ Cut this part out (close the gap)") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            val result = VocalClipEdit.cutSection(
                project, clip, section.first.toDouble(),
                section.second.toDouble(), closeGap = true,
                audioSec = audioSec
            )
            if (result.ok) vocalSectionClipboard = result.clip
            finish(
                result,
                "Cut out steps ${section.first + 1} to " +
                    "${section.second} and pulled the later parts " +
                    "earlier to close the gap. The part is " +
                    "copied, ready to paste. Undo brings it back.",
                reopenClip = project.vocalClips.firstOrNull {
                    it.trackId == row.id
                }
            )
        }
        big("🗑 Take this part out (leave a gap)") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            finish(
                VocalClipEdit.deleteSection(
                    project, rowIndex, section.first.toDouble(),
                    section.second.toDouble(), closeGap = false
                ),
                "Took out steps ${section.first + 1} to " +
                    "${section.second} on \"${row.name}\"; a gap " +
                    "is left. Undo brings it back.",
                reopenClip = project.vocalClips.firstOrNull {
                    it.trackId == row.id
                }
            )
        }
        big("🗑 Take this part out (close the gap)") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            finish(
                VocalClipEdit.deleteSection(
                    project, rowIndex, section.first.toDouble(),
                    section.second.toDouble(), closeGap = true
                ),
                "Took out steps ${section.first + 1} to " +
                    "${section.second} on \"${row.name}\" and " +
                    "closed the gap. Undo brings it back.",
                reopenClip = project.vocalClips.firstOrNull {
                    it.trackId == row.id
                }
            )
        }

        column.addView(label("Paste the copied part", 18f, bold = true))
        column.addView(hint(
            if (vocalSectionClipboard == null) {
                "Nothing copied yet — Copy or Cut a part first."
            } else {
                "Copied part ready: " +
                    VocalClipEdit.describe(
                        project, vocalSectionClipboard!!
                    ) + ". It pastes at the From step."
            }
        ))
        val pasteRowButton = big(
            "Paste onto row: ${project.vocalRows[pasteRowIndex].name} ▾"
        ) { }
        pasteRowButton.setOnClickListener {
            pasteRowIndex =
                (pasteRowIndex + 1) % project.vocalRows.size
            pasteRowButton.text = "Paste onto row: " +
                project.vocalRows[pasteRowIndex].name + " ▾"
        }
        big("Paste — insert (push later parts right)") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            val result = VocalClipEdit.pasteInsert(
                project, vocalSectionClipboard, pasteRowIndex,
                section.first.toDouble()
            )
            finish(
                result,
                "Pasted at step ${section.first + 1} on \"" +
                    project.vocalRows[pasteRowIndex].name +
                    "\"; later parts moved right to make room. " +
                    "Undo takes it back.",
                reopenClip = result.clip ?: clip
            )
        }
        big("Paste — drop over (replace what is under it)") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            val result = VocalClipEdit.pasteOverwrite(
                project, vocalSectionClipboard, pasteRowIndex,
                section.first.toDouble()
            )
            finish(
                result,
                "Dropped over step ${section.first + 1} on \"" +
                    project.vocalRows[pasteRowIndex].name +
                    "\"; what was under it there is replaced. " +
                    "Undo brings it back.",
                reopenClip = result.clip ?: clip
            )
        }
        big("Paste — overlay (both voices heard)") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            val result = VocalClipEdit.pasteOverlay(
                project, vocalSectionClipboard, pasteRowIndex,
                section.first.toDouble()
            )
            finish(
                result,
                "Overlaid at step ${section.first + 1} on \"" +
                    project.vocalRows[pasteRowIndex].name +
                    "\" — both voices are heard together, with " +
                    "soft fades. Undo takes it back.",
                reopenClip = result.clip ?: clip
            )
        }

        column.addView(label(
            "Edit just this small part", 18f, bold = true
        ))
        column.addView(hint(
            "This cuts the part into its own piece with its own " +
                "effects, pitch and volume. The rest of the clip " +
                "and the row do not change."
        ))
        big("🎚 Edit just this part (its own effects)") {
            val section = readSection() ?: return@big
            autosave(forceUndoSnapshot = true)
            val result = VocalClipEdit.isolateSection(
                project, clip, section.first.toDouble(),
                section.second.toDouble(), audioSec
            )
            finish(
                result,
                "That part is its own piece now. Use the " +
                    "pitch, voice size, distortion, volume and " +
                    "fade controls below — they change only " +
                    "this piece.",
                reopenClip = result.clip ?: clip
            )
        }
        val ownLayer = clip.effectStack.lastOrNull()
        val pitchLabel = label(
            "This piece's pitch: " +
                (ownLayer?.params?.pitchShift?.let {
                    if (it == 0.0) "normal" else "%+.0f".format(it)
                } ?: "same as the row"),
            17f
        )
        column.addView(pitchLabel)
        column.addView(row(
            btn("Pitch down −1", 17f) {
                autosave(forceUndoSnapshot = true)
                val value = VocalClipEdit.nudgePiecePitch(
                    project, clip, -1.0
                )
                pitchLabel.text = "This piece's pitch: %+.0f".format(value)
                scheduleAutosave()
                setStatus("Just this piece pitched down. Play to hear it.")
            },
            btn("Pitch up +1", 17f) {
                autosave(forceUndoSnapshot = true)
                val value = VocalClipEdit.nudgePiecePitch(
                    project, clip, 1.0
                )
                pitchLabel.text = "This piece's pitch: %+.0f".format(value)
                scheduleAutosave()
                setStatus("Just this piece pitched up. Play to hear it.")
            }
        ))
        val formantLabel = label(
            "This piece's voice size: " +
                (ownLayer?.params?.formantShift?.let {
                    if (it == 0.0) "normal" else "%+.0f".format(it)
                } ?: "same as the row") +
                " (＋ smaller / more feminine, − bigger / more masculine)",
            17f
        )
        column.addView(formantLabel)
        column.addView(row(
            btn("Bigger voice −1", 17f) {
                autosave(forceUndoSnapshot = true)
                val value = VocalClipEdit.nudgePieceFormant(
                    project, clip, -1.0
                )
                formantLabel.text =
                    "This piece's voice size: %+.0f".format(value)
                scheduleAutosave()
                setStatus("Just this piece's voice made bigger.")
            },
            btn("Smaller voice +1", 17f) {
                autosave(forceUndoSnapshot = true)
                val value = VocalClipEdit.nudgePieceFormant(
                    project, clip, 1.0
                )
                formantLabel.text =
                    "This piece's voice size: %+.0f".format(value)
                scheduleAutosave()
                setStatus("Just this piece's voice made smaller.")
            }
        ))
        column.addView(sliderRow(
            "This piece distortion",
            ((ownLayer?.params?.distortionAmount ?: 0f) * 100).toInt(),
            { "$it%" }
        ) { percent ->
            VocalClipEdit.setPieceDistortion(
                project, clip, percent / 100f
            )
        })
        column.addView(sliderRow(
            "This piece volume",
            (clip.takeVolume.coerceIn(0f, 1.5f) / 1.5f * 100).toInt(),
            { "${(it * 1.5f).toInt()}%" }
        ) { percent ->
            VocalClipEdit.setPieceVolume(clip, percent / 100f * 1.5f)
        })
        big("🎚 All effects for just this piece (Voice Layers) ▾") {
            autosave(forceUndoSnapshot = true)
            VocalClipEdit.ensureOwnLayer(project, clip)
            autosave(forceUndoSnapshot = true)
            dialog.dismiss()
            showVocalStackPanel(clip)
        }

        column.addView(label("Fades and crossfade", 18f, bold = true))
        column.addView(hint(
            "Fade in ${"%.2f".format(clip.fadeInSec)} s, fade " +
                "out ${"%.2f".format(clip.fadeOutSec)} s on this piece."
        ))
        column.addView(row(
            btn("Fade in: none", 16f) {
                autosave(forceUndoSnapshot = true)
                VocalClipEdit.setFades(
                    project, clip, 0.0, clip.fadeOutSec
                )
                scheduleAutosave(); setStatus("Fade in off for this piece.")
            },
            btn("Fade in: soft", 16f) {
                autosave(forceUndoSnapshot = true)
                VocalClipEdit.setFades(
                    project, clip, 0.25, clip.fadeOutSec
                )
                scheduleAutosave(); setStatus("Soft fade in on this piece.")
            },
            btn("Fade out: soft", 16f) {
                autosave(forceUndoSnapshot = true)
                VocalClipEdit.setFades(
                    project, clip, clip.fadeInSec, 0.25
                )
                scheduleAutosave(); setStatus("Soft fade out on this piece.")
            },
            btn("Fade out: none", 16f) {
                autosave(forceUndoSnapshot = true)
                VocalClipEdit.setFades(
                    project, clip, clip.fadeInSec, 0.0
                )
                scheduleAutosave(); setStatus("Fade out off for this piece.")
            }
        ))
        big("Crossfade into the next part") {
            autosave(forceUndoSnapshot = true)
            finish(
                VocalClipEdit.crossfadeWithNext(project, clip, 0.25),
                "Crossfading into the next part: this piece " +
                    "melts out while the next melts in, both " +
                    "heard together. Undo takes it back."
            )
        }

        column.addView(row(
            btn("↩ Undo", 18f) {
                dialog.dismiss()
                undoEdit()
            },
            btn("Done", 18f) { dialog.dismiss() }
        ))
        val scroll = ScrollView(this)
        scroll.background = screenBackground()
        scroll.addView(column)
        dialog.setContentView(scroll)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    /**
     * The SAME full vocal panel as the Vocals page + Vocal Rack,
     * opened from the grid for THIS row (Bunny, Dec 17): every
     * filter / voice-changing effect, all 50 presets and her saved
     * versions, pitch/tone, macros, distortion, reverb/delay/EQ,
     * volume/pan, Save Vocals This Way, My Vocals — worked on while
     * the grid music plays. Every change is heard immediately on
     * the next audio block: no Apply button, no restarting
     * playback (see GridVocalPanel). Other rows keep theirs, the
     * pattern only ever changes by her hand, and the panel reopens
     * at the same scroll place after a preset/reset choice.
     */
    private fun showVocalRowAdjust(
        rowIndex: Int,
        block: VocalClip? = null,
        restoreScrollY: Int = 0
    ) {
        VocalGridRows.ensure(project)
        val row = project.vocalRows.getOrNull(rowIndex) ?: return
        selectVocalRow(rowIndex, announce = false)
        val firstClip = block ?: VocalGridRows.clipsOnRow(project, row)
            .firstOrNull()
        if (firstClip != null) lastVocalFile = firstClip.fileName
        captureVoiceUndo()
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        val blockName = block?.name?.ifBlank { null }
        column.addView(label(
            if (block != null) {
                "Adjust voice: ${blockName ?: row.name} (${row.name})"
            } else "Adjust vocal row: ${row.name}",
            20f, bold = true
        ))
        column.addView(hint(
            "The full Vocals panel, right here on the grid. These " +
                "boxes are for THIS row only — every block on it " +
                "sounds this way, other vocal rows keep theirs. " +
                "Play the music and move anything: every change is " +
                "heard right away, no Apply button, no restarting."
        ))
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        column.addView(btn("Close", 18f) {
            dialog.dismiss(); scheduleAutosave(); refreshContent()
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(60)
        ).apply { setMargins(0, dp(10), 0, 0) })

        fun changed() {
            VocalGridRows.applyRowToClips(project, row)
            vocalPreset = row.preset
            vocalParams = row.params
            scheduleAutosave()
        }
        fun reopen() {
            val y = scroll.scrollY
            dialog.dismiss()
            showVocalRowAdjust(rowIndex, block, y)
        }
        fun syncGlobals() {
            vocalPreset = row.preset
            vocalParams = row.params
            if (firstClip != null) lastVocalFile = firstClip.fileName
        }

        controls.addView(label(
            "Play and record — with the grid music", 18f, bold = true
        ))
        controls.addView(btn("▶ Play Vocals + Music", 18f) {
            syncGlobals()
            playAllVocalsWithMusic()
            setStatus(
                "Playing with the music — move any slider or change " +
                    "preset and hear it change right away."
            )
        })
        controls.addView(btn("▶ Play This Row's Vocal", 18f) {
            val fileName = firstClip?.fileName ?: lastVocalFile
            if (fileName == null) {
                setStatus(
                    "No vocal on this row yet. Record one — it " +
                        "lands on \"${row.name}\" — then adjust while it plays."
                )
            } else {
                playVocalWithChain(
                    fileName, { row.preset }, { row.params },
                    gainProvider = { if (row.mute) 0f else row.volume },
                    panProvider = { row.pan },
                    clipProvider = { firstClip }
                )
            }
        })
        addBigStopVocals(controls)
        controls.addView(row(
            btn("● Record Over Music", 17f) {
                dialog.dismiss()
                selectVocalRow(rowIndex, announce = false)
                onRecordVocalButton(VocalRecordMode.OVER_MUSIC)
            },
            btn("● Record Vocals Alone", 17f) {
                dialog.dismiss()
                selectVocalRow(rowIndex, announce = false)
                onRecordVocalButton(VocalRecordMode.ALONE)
            }
        ))
        controls.addView(hint(
            "New recordings land on \"${row.name}\". Over Music " +
                "plays the song while you sing; Alone is silence, " +
                "no music. Stop Vocals stops only the vocals — " +
                "the music keeps playing."
        ))
        // ---- Parity deck (DarkFamiliar, Dec 17): Play Both /
        // Just Vocals / Vocals+Pattern / Whole Mix, right here. ----
        controls.addView(row(
            btn("▶ Play Both", 17f) {
                syncGlobals()
                playAllVocalsWithMusic()
            },
            btn("▶ Just Vocals", 17f) {
                if (project.vocalClips.isEmpty()) {
                    setStatus("No vocal yet. Record one first.")
                } else {
                    syncGlobals()
                    stopPreview()
                    modeSong = true
                    player.playJustVocals(
                        vocalStartBar, project.stepsPerBar
                    )
                    updateTransport()
                    setStatus(
                        "Just the vocals — music silent for this " +
                            "play only. Your saved mutes are untouched."
                    )
                }
            }
        ))
        controls.addView(row(
            btn("▶ Play Vocals + Pattern", 17f) {
                if (project.vocalClips.isEmpty()) {
                    setStatus("No vocal yet. Record one first.")
                } else {
                    syncGlobals()
                    stopPreview()
                    modeSong = false
                    gridVocalOn.clear()
                    gridVocalOn.addAll(project.vocalClips.indices)
                    player.playVocalsWithPattern(
                        currentPatternIndex, gridVocalOn
                    )
                    updateTransport()
                    setStatus(
                        "Vocals over this pattern as it cycles. " +
                            "Stop Vocals stops just the vocals."
                    )
                }
            },
            btn("■ Stop Vocals + Music", 17f) {
                stopPreview()
                player.stopTransport()
                gridVocalOn.clear()
                player.setPatternVocals(gridVocalOn)
                updateTransport()
                setStatus("Vocals and music stopped.")
            }
        ))
        controls.addView(btn(
            if (recordingMix) "■ Done — Save Whole Mix"
            else "● Record Whole Mix (everything together)", 17f
        ) {
            dialog.dismiss()
            toggleRecordWholeMix()
            refreshContent()
        })
        controls.addView(btn("▶ Play Vocal With Effect", 17f) {
            val fileName = firstClip?.fileName ?: lastVocalFile
            if (fileName == null) {
                setStatus(
                    "Record your voice first, then hear it with the effect."
                )
            } else {
                playVocalWithChain(
                    fileName, { row.preset }, { row.params },
                    gainProvider = { if (row.mute) 0f else row.volume },
                    panProvider = { row.pan },
                    clipProvider = { firstClip }
                )
            }
        })
        // Count-ins + metronome, same switches as the Vocals page.
        val aloneCountBtn = btn(
            "Alone count-in: ${if (vocalAloneCountIn) "On" else "Off"}",
            16f
        ) { button ->
            vocalAloneCountIn = !vocalAloneCountIn
            savePreferences()
            (button as? Button)?.text =
                "Alone count-in: ${if (vocalAloneCountIn) "On" else "Off"}"
            setButtonActive(button as Button, vocalAloneCountIn)
        }
        setButtonActive(aloneCountBtn, vocalAloneCountIn)
        val aloneMetroBtn = btn(
            "Alone metronome: " +
                "${if (vocalAloneMetronome) "On" else "Off"}", 16f
        ) { button ->
            vocalAloneMetronome = !vocalAloneMetronome
            savePreferences()
            (button as? Button)?.text = "Alone metronome: " +
                if (vocalAloneMetronome) "On" else "Off"
            setButtonActive(button as Button, vocalAloneMetronome)
        }
        setButtonActive(aloneMetroBtn, vocalAloneMetronome)
        controls.addView(row(aloneCountBtn, aloneMetroBtn))
        val overCountBtn = btn(
            "Over-music count-in: ${if (vocalCountIn) "On" else "Off"}",
            16f
        ) { button ->
            vocalCountIn = !vocalCountIn
            savePreferences()
            (button as? Button)?.text =
                "Over-music count-in: ${if (vocalCountIn) "On" else "Off"}"
            setButtonActive(button as Button, vocalCountIn)
        }
        setButtonActive(overCountBtn, vocalCountIn)
        controls.addView(overCountBtn)
        controls.addView(row(
            btn("▶ Track: ${row.name} ▾", 16f) {
                showChoice(
                    "Record onto / adjust which vocal row?",
                    project.vocalRows.mapIndexed { i, each ->
                        "Vocals ${i + 1}. ${each.name}"
                    }
                ) { target ->
                    dialog.dismiss()
                    showVocalRowAdjust(target)
                }
            },
            btn("＋ New Vocal Row", 16f) {
                val index = VocalGridRows.add(project)
                selectVocalRow(index, announce = false)
                scheduleAutosave()
                dialog.dismiss()
                showVocalRowAdjust(index)
                setStatus("New vocal row added. Recordings land on it.")
            }
        ))
        controls.addView(btn(
            "Sync: Align All To Bar ${vocalStartBar + 1}", 16f
        ) {
            val count = VocalTracks.alignAllToBar(project, vocalStartBar)
            scheduleAutosave()
            setStatus(
                "$count vocal track(s) aligned to bar " +
                    "${vocalStartBar + 1}, timing offsets cleared."
            )
            reopen()
        })
        val loopButton = btn(
            "Loop Preview: ${if (vocalLoopPreview) "On" else "Off"}", 17f
        ) { button ->
            vocalLoopPreview = !vocalLoopPreview
            (button as? Button)?.text =
                "Loop Preview: ${if (vocalLoopPreview) "On" else "Off"}"
        }
        val bypassButton = btn(
            "Hear Original: ${if (vocalBypass) "On" else "Off"}", 17f
        ) { button ->
            vocalBypass = !vocalBypass
            (button as? Button)?.text =
                "Hear Original: ${if (vocalBypass) "On" else "Off"}"
            setStatus(
                if (vocalBypass) "Hearing your original recording, no effect."
                else "Hearing the effect again."
            )
        }
        controls.addView(row(loopButton, bypassButton))

        controls.addView(label("Voice preset", 18f, bold = true))
        controls.addView(btn(
            "Vocal preset: ${currentUserPresetName ?: Names.vocalPreset(row.preset)} ▾ " +
                "(${VocalPreset.values().size} presets)", 18f
        ) {
            showVocalPresetChoice { preset, params, userName ->
                captureVoiceUndo()
                GridVocalPanel.applyPreset(project, rowIndex, preset, params)
                currentUserPresetName = userName
                changed()
                setStatus(
                    "\"${row.name}\" preset: " +
                        "${userName ?: Names.vocalPreset(preset)} — " +
                        "heard right away."
                )
                reopen()
            }
        })
        controls.addView(hint(Names.vocalPresetDescription(row.preset)))
        controls.addView(row(
            btn("Reset To Preset", 17f) {
                captureVoiceUndo()
                GridVocalPanel.resetRowToPreset(project, rowIndex)
                currentUserPresetName = null
                changed()
                setStatus(
                    "\"${row.name}\" reset to the plain " +
                        "${Names.vocalPreset(row.preset)} preset. " +
                        "Undo Voice Changes brings your tweaks back."
                )
                reopen()
            },
            btn("Undo Voice Changes", 17f) {
                val preset = voiceUndoPreset
                val params = voiceUndoParams
                if (preset == null || params == null) {
                    setStatus("Nothing to undo yet — tweak the voice first.")
                } else {
                    captureVoiceUndo()
                    GridVocalPanel.applyPreset(
                        project, rowIndex, preset, params
                    )
                    changed()
                    setStatus(
                        "Voice settings put back how they were. " +
                            "Your recording was never changed."
                    )
                    reopen()
                }
            }
        ))

        controls.addView(label("This row", 18f, bold = true))
        controls.addView(sliderRow(
            "Volume", (row.volume * 100).roundToInt(), { "$it%" }
        ) { row.volume = it / 100f; changed() })
        controls.addView(sliderRow(
            "Pan", (VocalTracks.panToPercent(row.pan) + 100) / 2,
            { percent ->
                VocalTracks.panWords(
                    VocalTracks.panPercentToPan(percent * 2 - 100)
                )
            }
        ) { percent ->
            row.pan = VocalTracks.panPercentToPan(percent * 2 - 100)
            changed()
        })
        val muteButton = btn(if (row.mute) "Muted" else "Mute", 17f) { button ->
            row.mute = !row.mute
            changed()
            (button as? Button)?.text = if (row.mute) "Muted" else "Mute"
            setButtonActive(button as Button, row.mute, danger = true)
        }
        setButtonActive(muteButton, row.mute, danger = true)
        val soloButton = btn(if (row.solo) "Solo ON" else "Solo", 17f) { button ->
            row.solo = !row.solo
            changed()
            (button as? Button)?.text = if (row.solo) "Solo ON" else "Solo"
            setButtonActive(button as Button, row.solo)
        }
        setButtonActive(soloButton, row.solo)
        controls.addView(row(muteButton, soloButton))
        // Timing offset + track speed for this row, heard live,
        // plus Sync Align for just this row (DarkFamiliar parity).
        controls.addView(sliderRow(
            "Timing offset",
            ((row.offsetMs + 500.0) / 10.0).roundToInt(),
            { percent ->
                val ms = percent * 10 - 500
                when {
                    ms < 0 -> "${-ms} ms earlier"
                    ms > 0 -> "$ms ms later"
                    else -> "In time (0 ms)"
                }
            }
        ) { percent ->
            row.offsetMs = (percent * 10 - 500).toDouble()
            changed()
        })
        controls.addView(sliderRow(
            "Track speed",
            ((row.speed - 0.5) / 1.5 * 100).roundToInt(),
            { percent ->
                val speed = 0.5 + percent / 100.0 * 1.5
                "${(speed * 100).roundToInt()}%"
            }
        ) { percent ->
            row.speed = 0.5 + percent / 100.0 * 1.5
            changed()
        })
        controls.addView(hint(
            "Timing offset and speed are this row only, saved with " +
                "the song. Speed is tape-style: pitch moves with it."
        ))
        controls.addView(btn("Sync Align This Row", 16f) {
            val count = GridVocalPanel.alignRow(
                project, row, vocalStartBar
            )
            scheduleAutosave()
            setStatus(
                "\"${row.name}\" lined up at bar " +
                    "${vocalStartBar + 1} ($count block(s)), " +
                    "timing offset back to 0."
            )
            reopen()
        })


        controls.addView(label("Pitch + Tone", 18f, bold = true))
        controls.addView(vocalPitchSlider())
        controls.addView(hint(
            "Pitch: whole voice higher or lower, in notes. Move it " +
                "while the vocal plays — heard right away."
        ))
        controls.addView(vocalToneSlider())
        controls.addView(hint("Tone: darker to brighter, heard right away."))
        val params = row.params
        fun pct(name: String, get: () -> Float, set: (Float) -> Unit) {
            controls.addView(sliderRow(
                name, (get() * 100).roundToInt(), { "$it%" }
            ) { set(it / 100f); changed() })
        }
        controls.addView(label("Voice shape", 18f, bold = true))
        pct("Cluster", { params.cluster }) { params.cluster = it }
        controls.addView(hint(
            "Cluster: pitched copies above and below your voice."
        ))
        pct("Monster", { params.monster }) { params.monster = it }
        controls.addView(hint(
            "Monster: a deep copy an octave below. Bigger, darker."
        ))
        pct("Grit (distortion bite)", { params.grit }) { params.grit = it }
        pct("Metal", { params.metal }) { params.metal = it }
        controls.addView(hint(
            "Metal: robotic ring-mod and crushed, crunchy edges."
        ))
        pct("Space (echo + reverb)", { params.space }) { params.space = it }
        pct("Words (clarity)", { params.words }) { params.words = it }
        controls.addView(hint(
            "Words: how clear and understandable your words stay."
        ))
        controls.addView(sliderRow(
            "Formant (voice size)",
            ((params.formantShift + 6) / 10 * 100).roundToInt(),
            { percent ->
                val semis = (percent / 100.0 * 10 - 6).roundToInt()
                if (semis == 0) "Normal" else "%+d".format(semis)
            }
        ) { percent ->
            params.formantShift =
                (percent / 100.0 * 10 - 6).roundToInt().toDouble()
            changed()
        })

        controls.addView(label("Distortion", 18f, bold = true))
        pct("Extra distortion", { params.distortionAmount }) {
            params.distortionAmount = it
        }
        controls.addView(btn(
            "Distortion kind: ${params.distortionType.displayName} ▾", 17f
        ) { button ->
            showChoice(
                "Vocal distortion kind",
                DistortionType.values().map { it.displayName }
            ) { index ->
                params.distortionType = DistortionType.values()[index]
                changed()
                (button as? Button)?.text =
                    "Distortion kind: ${params.distortionType.displayName} ▾"
            }
        })

        addPitchCorrectionControls(
            add = { controls.addView(it) },
            params = params,
            onChange = { changed() },
            onChoice = { changed(); reopen() }
        )

        controls.addView(label("Cleanup", 18f, bold = true))
        pct("Noise gate", { params.gateAmount }) { params.gateAmount = it }
        pct("De-esser (tame harsh S sounds)", { params.deEss }) {
            params.deEss = it
        }
        pct("Breath reducer", { params.breathReduce }) {
            params.breathReduce = it
        }
        pct("Hum remover (50/60 Hz)", { params.humRemove }) {
            params.humRemove = it
        }
        pct("Mouth-click reducer", { params.clickReduce }) {
            params.clickReduce = it
        }
        controls.addView(btn("Cleanup EQ preset ▾", 17f) {
            showChoice("Vocal EQ preset", listOf(
                "Clean Vocal", "Bright Pop", "Warm", "Podcast-ish"
            )) { index ->
                GridVocalPanel.applyCleanupEqPreset(params, index)
                changed()
                setStatus("EQ preset applied — heard right away.")
                reopen()
            }
        })
        controls.addView(btn(
            "Loudness normalize: ${if (params.normalize) "Yes" else "No"} ▾",
            17f
        ) { button ->
            showChoice("Normalize vocal loudness?", listOf("Yes", "No")) {
                index ->
                params.normalize = index == 0
                (button as? Button)?.text =
                    "Loudness normalize: " +
                        "${if (params.normalize) "Yes" else "No"} ▾"
                changed()
            }
        })

        controls.addView(label("More effects", 18f, bold = true))
        pct("Harmonizer (third/fifth/octave copies)",
            { params.harmonizer }) { params.harmonizer = it }
        pct("Vocoder (true filterbank)", { params.vocoderAmount }) {
            params.vocoderAmount = it
        }
        pct("Flanger", { params.flanger }) { params.flanger = it }
        pct("Phaser", { params.phaser }) { params.phaser = it }
        pct("Telephone", { params.telephone }) { params.telephone = it }
        pct("Megaphone", { params.megaphone }) { params.megaphone = it }
        pct("Whisper enhancer (air)", { params.whisperEnhance }) {
            params.whisperEnhance = it
        }
        pct("Growl enhancer (low weight)", { params.growlEnhance }) {
            params.growlEnhance = it
        }
        pct("Stutter", { params.stutter }) { params.stutter = it }
        controls.addView(btn(
            "Reverse vocal: ${if (params.reverse) "Yes" else "No"} ▾", 17f
        ) { button ->
            showChoice("Play the vocal backwards?", listOf("Yes", "No")) {
                index ->
                params.reverse = index == 0
                (button as? Button)?.text =
                    "Reverse vocal: ${if (params.reverse) "Yes" else "No"} ▾"
                changed()
            }
        })
        controls.addView(btn("Voice safety — read before screaming", 17f) {
            showVoiceSafety()
        })

        controls.addView(label("Song vocals", 18f, bold = true))
        controls.addView(btn(
            "Vocal timing (latency): " +
                "${project.vocalLatencyMs.roundToInt()} ms ▾", 17f
        ) { button ->
            showChoice(
                "If vocals land late, nudge them earlier. How much?",
                listOf("0 ms (off)", "50 ms", "100 ms", "150 ms",
                    "200 ms", "300 ms")
            ) { index ->
                project.vocalLatencyMs =
                    listOf(0.0, 50.0, 100.0, 150.0, 200.0, 300.0)[index]
                (button as? Button)?.text =
                    "Vocal timing (latency): " +
                        "${project.vocalLatencyMs.roundToInt()} ms ▾"
                scheduleAutosave()
                setStatus(
                    "Vocal timing nudge set to " +
                        "${project.vocalLatencyMs.roundToInt()} ms."
                )
            }
        })
        val musicMuteButton = btn(
            if (project.musicMuted) "Music: MUTED" else "Music: On", 17f
        ) { button ->
            project.musicMuted = !project.musicMuted
            scheduleAutosave()
            (button as? Button)?.text =
                if (project.musicMuted) "Music: MUTED" else "Music: On"
            setButtonActive(button as Button, project.musicMuted,
                danger = true)
            setStatus(
                if (project.musicMuted) {
                    "Music muted — vocals only. " +
                        "(Muted stays muted in exports too.)"
                } else "Music back on."
            )
        }
        setButtonActive(musicMuteButton, project.musicMuted, danger = true)
        val vocalsMuteButton = btn(
            if (project.vocalsMuted) "Vocals: MUTED" else "Vocals: On", 17f
        ) { button ->
            project.vocalsMuted = !project.vocalsMuted
            scheduleAutosave()
            (button as? Button)?.text =
                if (project.vocalsMuted) "Vocals: MUTED" else "Vocals: On"
            setButtonActive(button as Button, project.vocalsMuted,
                danger = true)
            setStatus(
                if (project.vocalsMuted) {
                    "All vocal tracks muted — music only. " +
                        "(Muted stays muted in exports too.)"
                } else "Vocal tracks back on."
            )
        }
        setButtonActive(vocalsMuteButton, project.vocalsMuted, danger = true)
        controls.addView(row(musicMuteButton, vocalsMuteButton))
        controls.addView(btn("Load a Voice / Audio File ▾", 17f) {
            dialog.dismiss()
            selectVocalRow(rowIndex, announce = false)
            syncGlobals()
            pickImportFile(ImportPurpose.VOCAL_AUDIO)
        })
        controls.addView(hint(
            "A loaded voice lands on \"${row.name}\" with this " +
                "row's preset. Only use recordings you have the " +
                "right to use."
        ))

        controls.addView(label("Keep this sound", 18f, bold = true))
        val voicePitcherButton = btn(
            "🎙 Voice Pitcher — Feminine / Masculine / Childlike / " +
                "Monster + full chain ▾", 19f
        ) {
            syncGlobals()
            dialog.dismiss()
            showVoicePitcherPanel()
        }
        voicePitcherButton.minHeight = dp(64)
        voicePitcherButton.minimumHeight = dp(64)
        setButtonActive(voicePitcherButton, true)
        controls.addView(voicePitcherButton)
        controls.addView(hint(
            "Voice Pitcher for this row: pitch and voice size " +
                "together, Breathiness, and all the other " +
                "adjustments in that one panel, heard live."
        ))
        val vocalMusicMatchButton = btn(
            VocalMusicMatch.LABEL, 20f
        ) {
            if (runVocalMusicMatch(rowIndex)) reopen()
        }
        vocalMusicMatchButton.minHeight = dp(72)
        vocalMusicMatchButton.minimumHeight = dp(72)
        setButtonActive(vocalMusicMatchButton, true)
        controls.addView(vocalMusicMatchButton)
        controls.addView(hint(
            "Vocal Music Match: auto sync, tone and pitch for this " +
                "row — blocks line up on the grid and tempo, pitch " +
                "correction matches the music's key, and tone, " +
                "reverb and level sit with the music. Nothing is " +
                "rewritten; every setting stays adjustable after, " +
                "and Undo takes the whole match back."
        ))
        val stackButton = btn(
            "🎚 Voice Layers — stack effects on top ▾", 19f
        ) {
            val clip = block ?: firstClip
            if (clip == null) {
                setStatus(
                    "No vocal on this row yet. Record one, then " +
                        "stack effect layers on it."
                )
            } else {
                dialog.dismiss()
                showVocalStackPanel(clip)
            }
        }
        stackButton.minHeight = dp(64)
        stackButton.minimumHeight = dp(64)
        setButtonActive(stackButton, true)
        controls.addView(stackButton)
        controls.addView(hint(
            "Change the voice, then another change on top of that " +
                "change, in order — bypass, move, adjust each " +
                "layer, hear it all live, Bake into a new take " +
                "(original kept) and layer more."
        ))
        val clipEditButton = btn(
            "✂️ Edit Voice Clip — cut / copy / paste / drop over ▾", 19f
        ) {
            val clip = block ?: firstClip
            if (clip == null) {
                setStatus(
                    "No vocal on this row yet. Record one, then " +
                        "cut, copy and paste parts of it here."
                )
            } else {
                dialog.dismiss()
                showVocalClipEdit(clip, rowIndex)
            }
        }
        clipEditButton.minHeight = dp(64)
        clipEditButton.minimumHeight = dp(64)
        setButtonActive(clipEditButton, true)
        controls.addView(clipEditButton)
        controls.addView(hint(
            "Cut a clip into pieces, copy a certain part and " +
                "paste it (insert, drop over, or overlay both " +
                "voices), take a part out, or edit just a small " +
                "part with its own pitch and effects. The " +
                "recording is never changed; Undo takes it back."
        ))
        controls.addView(btn("Save Vocals This Way (this row) ▾", 18f) {
            syncGlobals()
            showSaveVocalsThisWay()
        })
        controls.addView(btn("Save My Version", 17f) {
            syncGlobals()
            saveMyVocalVersion()
        })
        controls.addView(btn("My Vocals — load onto this row ▾", 18f) {
            dialog.dismiss()
            showMyVocals(rowIndex)
        })
        val userPresetsNow = try {
            EngineBridge.userPresets(project)
        } catch (e: Exception) {
            emptyList()
        }
        if (userPresetsNow.isNotEmpty()) {
            controls.addView(btn("Delete a Saved Voice Preset ▾", 17f) {
                showChoice(
                    "Delete which of your voice presets?",
                    userPresetsNow.map { it.name }
                ) { index ->
                    val name = userPresetsNow[index].name
                    EngineBridge.deleteUserPreset(project, name)
                    if (currentUserPresetName == name) {
                        currentUserPresetName = null
                    }
                    scheduleAutosave()
                    setStatus("Your voice preset \"$name\" deleted. Saved ✓")
                    reopen()
                }
            })
        }

        controls.addView(row(
            btn("✎ Rename Row", 17f) {
                dialog.dismiss()
                showTextInput("Vocal row name", row.name, false) { name ->
                    if (VocalGridRows.rename(project, rowIndex, name)) {
                        scheduleAutosave()
                        refreshContent()
                        setStatus("Vocal row renamed to \"${row.name}\".")
                    }
                }
            },
            btn("Duplicate Row", 17f) {
                dialog.dismiss()
                autosave(forceUndoSnapshot = true)
                val dup = VocalGridRows.duplicate(project, rowIndex)
                if (dup >= 0) selectedVocalRowIndex = dup
                autosave(forceUndoSnapshot = true)
                refreshContent()
                setStatus("Vocal row duplicated with its blocks.")
            }
        ))
        // Vocal starts at bar + Add Vocal to Song, and the takes
        // on this row with comping (DarkFamiliar parity).
        controls.addView(label(
            "This row and its takes", 18f, bold = true
        ))
        controls.addView(row(
            btn("Add Vocal to Song", 16f) {
                syncGlobals()
                dialog.dismiss()
                addVocalToSong()
            },
            btn("Vocal starts at bar: ${vocalStartBar + 1} ▾", 16f) {
                showChoice(
                    "At which bar does the vocal start in the song?",
                    (1..SONG_BARS).map { "Bar $it" }
                ) { index ->
                    vocalStartBar = index
                    scheduleAutosave()
                    reopen()
                }
            }
        ))
        controls.addView(row(
            btn("● Record Keys Over Vocals + Music", 16f) {
                dialog.dismiss()
                recordKeysOverVocals()
            },
            btn("Beatbox Over Vocals + Music ▾", 16f) {
                dialog.dismiss()
                showBeatboxDialog()
            }
        ))
        val rowTakes = VocalGridRows.clipsOnRow(project, row)
        if (rowTakes.isEmpty()) {
            controls.addView(hint(
                "No takes on this row yet. Record Vocals Alone " +
                    "(no music) or Record Over Music up top — the " +
                    "take lands here."
            ))
        }
        for (clip in rowTakes) {
            val takeName = clip.name.ifBlank { clip.fileName }
            val silent = VocalGridRows.takeSilent(project, clip)
            controls.addView(label(
                "$takeName — bar ${clip.startBar + 1}" +
                    (if (clip.effectStack.isNotEmpty()) {
                        " · ${clip.effectStack.size} voice layer(s)"
                    } else if (clip.bakedTake) " · baked take" else "") +
                    (if (clip.takeMute) " · muted" else "") +
                    (if (clip.takeSolo) " · comp solo" else "") +
                    (if (silent) " · silent now" else ""),
                16f
            ))
            controls.addView(row(
                btn("▶ Play Take", 16f) {
                    lastVocalFile = clip.fileName
                    playVocalWithChain(
                        clip.fileName, { row.preset }, { row.params },
                        gainProvider = {
                            if (row.mute) 0f
                            else row.volume * clip.takeVolume
                        },
                        panProvider = { row.pan },
                        clipProvider = { clip }
                    )
                },
                btn("Use This Take", 16f) {
                    val silenced = GridVocalPanel.useThisTake(
                        project, clip
                    )
                    scheduleAutosave()
                    setStatus(
                        "Comp: only $takeName sounds on " +
                            "\"${row.name}\" ($silenced other " +
                            "take(s) silent, still saved)."
                    )
                    reopen()
                }
            ))
            val takeMuteBtn = btn(
                if (clip.takeMute) "Take Muted" else "Mute Take", 16f
            ) {
                clip.takeMute = !clip.takeMute
                scheduleAutosave()
                reopen()
            }
            controls.addView(btn(
                "🎚 Voice Layers: $takeName ▾", 17f
            ) {
                dialog.dismiss()
                showVocalStackPanel(clip)
            })
            setButtonActive(takeMuteBtn, clip.takeMute, danger = true)
            val takeSoloBtn = btn(
                if (clip.takeSolo) "Take Solo ON" else "Solo Take", 16f
            ) {
                clip.takeSolo = !clip.takeSolo
                if (clip.takeSolo) clip.takeMute = false
                scheduleAutosave()
                reopen()
            }
            setButtonActive(takeSoloBtn, clip.takeSolo)
            controls.addView(row(takeMuteBtn, takeSoloBtn))
            controls.addView(row(
                btn("✎ Rename Take", 16f) {
                    dialog.dismiss()
                    showTextInput(
                        "Name this take", clip.name, false
                    ) { name ->
                        if (name.isNotBlank()) clip.name = name.trim()
                        scheduleAutosave()
                        showVocalRowAdjust(rowIndex)
                    }
                },
                btn("Move Take ▾", 16f) {
                    showChoice(
                        "Move $takeName to which bar?",
                        (1..SONG_BARS).map { "Bar $it" }
                    ) { index ->
                        clip.startBar = index
                        clip.startStepOffset = 0.0
                        scheduleAutosave()
                        setStatus("$takeName moved to bar ${index + 1}.")
                        reopen()
                    }
                },
                btn("Delete Take", 16f) {
                    showConfirm(
                        "Delete take?",
                        "Take \"$takeName\" off row " +
                            "\"${row.name}\"? The recording file " +
                            "stays in My Vocals.",
                        "Yes, delete it"
                    ) {
                        project.vocalClips.remove(clip)
                        player.refreshVocals(vocalAudio)
                        scheduleAutosave()
                        reopen()
                    }
                }
            ))
            controls.addView(sliderRow(
                "Take volume — $takeName",
                (clip.takeVolume * 100).roundToInt(),
                { "$it%" }
            ) { percent ->
                clip.takeVolume = percent / 100f
                scheduleAutosave()
            })
        }
        if (rowTakes.any { it.takeSolo }) {
            controls.addView(btn(
                "Hear All Takes On \"${row.name}\" Again", 16f
            ) {
                GridVocalPanel.clearComp(project, row)
                scheduleAutosave()
                setStatus(
                    "Comp cleared: every unmuted take on " +
                        "\"${row.name}\" sounds."
                )
                reopen()
            })
        }

        controls.addView(btn("✕ Remove This Vocal Row", 17f) {
            dialog.dismiss()
            removeVocalRowUi(rowIndex)
        })

        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
        if (restoreScrollY > 0) {
            scroll.post { scroll.scrollTo(0, restoreScrollY) }
        }
    }

    /** Drag ghost preview: snapped target, plain words, no change yet. */
    private fun dragPreview(drag: BlockDrag): DragFeedback {
        val music = pattern.channels.size
        val clip = drag.vocalClip
        return if (clip != null) {
            val target = GridBlockDrag.vocalTarget(
                project, clip, music, drag.toUnifiedRow, drag.toStep,
                drag.grabOffsetSteps,
                GridLength.columnsShown(pattern.lengthSteps)
            )
            setStatus(
                (if (gridDragCopy) "Copying: " else "Moving: ") +
                    target.message
            )
            DragFeedback(target.valid, target.overlaps)
        } else {
            val target = GridBlockDrag.noteTarget(
                pattern, drag.toUnifiedRow,
                drag.toStep - drag.grabOffsetSteps,
                GridLength.columnsShown(pattern.lengthSteps),
                exclude = drag.note
            )
            setStatus(
                (if (gridDragCopy) "Copying: " else "Moving: ") +
                    target.message
            )
            DragFeedback(target.valid, target.overlaps)
        }
    }

    /** Drop: move or copy, undo snapshot first, autosave after. */
    private fun dragDrop(drag: BlockDrag) {
        val music = pattern.channels.size
        autosave(forceUndoSnapshot = true)
        val words: String?
        val clip = drag.vocalClip
        if (clip != null) {
            val target = GridBlockDrag.vocalTarget(
                project, clip, music, drag.toUnifiedRow, drag.toStep,
                drag.grabOffsetSteps,
                GridLength.columnsShown(pattern.lengthSteps)
            )
            words = GridBlockDrag.dropVocal(
                project, clip, target, gridDragCopy
            )
            if (words != null && target.rowIndex in
                project.vocalRows.indices
            ) {
                selectedVocalRowIndex = target.rowIndex
            }
        } else if (drag.note != null) {
            val target = GridBlockDrag.noteTarget(
                pattern, drag.toUnifiedRow,
                drag.toStep - drag.grabOffsetSteps,
                GridLength.columnsShown(pattern.lengthSteps),
                exclude = drag.note
            )
            words = GridBlockDrag.dropNote(
                pattern, drag.fromUnifiedRow, drag.note, target,
                gridDragCopy
            )
            if (words != null) selectedChannelIndex = target.channelIndex
        } else {
            words = null
        }
        if (words == null) {
            setStatus("That block cannot land there. Nothing changed.")
            return
        }
        player.refreshVocals(vocalAudio)
        autosave(forceUndoSnapshot = true)
        refreshContent()
        setStatus(words)
    }

    private fun dragCancel(drag: BlockDrag) {
        setStatus(
            "Drag cancelled — \"${drag.label}\" stayed where it was. " +
                "Nothing changed."
        )
        refreshStepColors(lastPlayheadColumn)
    }

    private fun buildPatternTab(): View {
        VocalGridRows.ensure(project)
        selectedVocalRowIndex = selectedVocalRowIndex
            .coerceIn(0, project.vocalRows.size - 1)
        val currentPattern = pattern
        // Grid is ALWAYS full size: at least all 64 squares; Full
        // is long enough for a whole 3-minute song. 16/32/64 only
        // choose where the music starts over. (Bunny, Dec 13.)
        val shownSteps = GridLength.columnsShown(currentPattern.lengthSteps)
        fun wholeSongSteps(): Int {
            val furthest = currentPattern.channels
                .flatMap { it.notes }.maxOfOrNull { it.startStep.toInt() } ?: 0
            val vocalEnd = (project.vocalClips.maxOfOrNull { it.startBar + 1 } ?: 0) *
                project.stepsPerBar
            return GridLength.wholeSongSteps(
                maxOf(project.songLengthBars() * project.stepsPerBar, vocalEnd),
                furthest, project.bpm
            )
        }

        val patternChoiceButton = btn("Pattern: ${currentPattern.name} ▾", 17f) {
            showPatternChoice()
        }
        val addPatternButton = btn("Add Pattern", 17f) {
            val newPattern = ProjectFactory.emptyPattern(
                "Pattern ${project.patterns.size + 1}"
            )
            player.withAudioLock { project.patterns.add(newPattern) }
            selectPattern(project.patterns.size - 1)
            refreshContent()
            setStatus(
                "New empty pattern added — 32 steps (2 bars). " +
                    "Tap squares to put notes in, or load a loop from the Loops tab."
            )
        }
        val renameButton = btn("Rename", 17f) {
            showTextInput("Pattern name", currentPattern.name, false) { name ->
                currentPattern.name = name
                updateTransport()
                refreshContent()
            }
        }
        val deleteButton = btn("Delete", 17f) {
            if (project.patterns.size <= 1) {
                setStatus("There is only one pattern, so it cannot be deleted. Use Clear instead.")
            } else {
                showConfirm(
                    "Delete pattern?",
                    "Delete \"${currentPattern.name}\" and take it out of the song? This cannot be undone.",
                    "Yes, delete it"
                ) {
                    autosave(forceUndoSnapshot = true)
                    val deletedIndex = currentPatternIndex
                    project.patterns.removeAt(deletedIndex)
                    project.blocks.removeAll { it.patternIndex == deletedIndex }
                    for (block in project.blocks) {
                        if (block.patternIndex > deletedIndex) block.patternIndex--
                    }
                    selectPattern(0)
                    refreshContent()
                    setStatus("Pattern deleted.")
                }
            }
        }

        val lengthButton = btn(
            "Grid length: ${GridLength.label(currentPattern.lengthSteps)} ▾", 17f
        ) {
            showChoice(
                "Where does the music start over? Full plays the " +
                    "whole song through with no loop. (The grid always " +
                    "shows all 64 squares.) (16 steps = 1 bar)",
                listOf(
                    "16 steps (1 bar) — short loop",
                    "32 steps (2 bars) — normal",
                    "64 steps (4 bars) — long loop",
                    "Full — whole 3-minute song (${wholeSongSteps()} steps), no loop"
                )
            ) { index ->
                currentPattern.lengthSteps =
                    if (index < GridLength.CHOICES.size) {
                        GridLength.CHOICES[index]
                    } else {
                        wholeSongSteps()
                    }
                scheduleAutosave()
                refreshContent()
                setStatus(
                    (if (GridLength.isFull(currentPattern.lengthSteps)) {
                        "Full grid: ${GridLength.label(currentPattern.lengthSteps)} " +
                            "— plays through once, no loop. "
                    } else {
                        "Music now starts over every " +
                            "${GridLength.label(currentPattern.lengthSteps)}. "
                    }) +
                        "The grid always shows all 64 squares, numbered " +
                        "the whole way — squares past the start-over " +
                        "point are dimmed but editable. Scroll sideways."
                )
            }
        }
        val clearButton = btn("Clear Pattern", 17f) {
            showConfirm(
                "Clear pattern?",
                "Take every note out of \"${currentPattern.name}\"? The sounds stay chosen.",
                "Yes, clear it"
            ) {
                autosave(forceUndoSnapshot = true)
                for (eachChannel in currentPattern.channels) eachChannel.notes.clear()
                autosave()
                refreshContent()
                setStatus("Pattern cleared. Tap squares to build it back up. Undo brings it back.")
            }
        }

        // Step grid: row controls on the left, then the canvas
        // grid (numbered the whole way, long enough for a whole
        // 3-minute song in Full) scrolling sideways with them.
        val grid = LinearLayout(this)
        grid.orientation = LinearLayout.HORIZONTAL
        val controlsColumn = LinearLayout(this)
        controlsColumn.orientation = LinearLayout.VERTICAL
        val headerSpacer = label("Channel", 16f, bold = true)
        controlsColumn.addView(
            headerSpacer, LinearLayout.LayoutParams(dp(526), dp(44))
        )

        stepChannelButtons = arrayOfNulls(currentPattern.channels.size)
        for ((rowIndex, eachChannel) in currentPattern.channels.withIndex()) {
            val gridRow = LinearLayout(this)
            gridRow.orientation = LinearLayout.HORIZONTAL
            gridRow.gravity = Gravity.CENTER_VERTICAL

            val nameButton = btn(
                (if (rowIndex == selectedChannelIndex) "▶ " else "") +
                    "${rowIndex + 1}. ${eachChannel.displayName()}",
                16f
            ) {
                pickRow(rowIndex)
                refreshContent()
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            // Bonus only: long-press also opens Shape Sound. The visible
            // "Shape" button next to it is the main way.
            nameButton.setOnLongClickListener {
                showShapeSound(rowIndex)
                true
            }
            setButtonActive(nameButton, rowIndex == selectedChannelIndex)
            stepChannelButtons[rowIndex] = nameButton
            gridRow.addView(
                nameButton,
                LinearLayout.LayoutParams(dp(142), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val soundButton = btn("Sound ▾", 15f) { showInstrumentChoice(rowIndex) }
            gridRow.addView(
                soundButton,
                LinearLayout.LayoutParams(dp(84), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val shapeButton = btn("Shape", 15f) { showShapeSound(rowIndex) }
            styleButton(shapeButton, CryptColors.PANEL, CryptColors.channelColor(rowIndex))
            gridRow.addView(
                shapeButton,
                LinearLayout.LayoutParams(dp(84), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            // Every row's own volume, one tap away — never buried.
            val volButton = btn(
                "Vol ${KeyboardLayout.volumeGainToPercent(eachChannel.volume)}%",
                15f
            ) { showChannelVolume(rowIndex) }
            styleButton(volButton, CryptColors.PANEL, CryptColors.channelColor(rowIndex))
            gridRow.addView(
                volButton,
                LinearLayout.LayoutParams(dp(72), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )

            // Every row's own Remove, right on the row — never buried
            // in another tab. Plain words, asks first, says how many
            // notes go with it, and the last row cannot be removed.
            val removeButton = btn("✕ Remove", 15f) { removeChannel(rowIndex) }
            styleButton(removeButton, CryptColors.RED_DARK, CryptColors.RED)
            gridRow.addView(
                removeButton,
                LinearLayout.LayoutParams(dp(104), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )

            controlsColumn.addView(
                gridRow, LinearLayout.LayoutParams(dp(526), dp(60))
            )
        }
        // Vocal rows under the music rows, same header shape:
        // name (tap = choose row, hold = rename), Adjust (this
        // row's own boxes), Vol, Remove (asks first).
        for ((vocalIndex, vocalRow) in project.vocalRows.withIndex()) {
            val gridRow = LinearLayout(this)
            gridRow.orientation = LinearLayout.HORIZONTAL
            gridRow.gravity = Gravity.CENTER_VERTICAL
            val nameButton = btn(
                (if (vocalIndex == selectedVocalRowIndex) "▶ " else "") +
                    "🎤 ${vocalRow.name}",
                16f
            ) {
                // Tap the row name: full Vocals panel for this row.
                showVocalRowAdjust(vocalIndex)
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            nameButton.setOnLongClickListener {
                showTextInput("Vocal row name", vocalRow.name, false) { name ->
                    if (VocalGridRows.rename(project, vocalIndex, name)) {
                        scheduleAutosave()
                        refreshContent()
                    }
                }
                true
            }
            setButtonActive(nameButton, vocalIndex == selectedVocalRowIndex)
            gridRow.addView(
                nameButton,
                LinearLayout.LayoutParams(dp(194), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val adjustButton = btn("Adjust", 15f) {
                showVocalRowAdjust(vocalIndex)
            }
            styleButton(adjustButton, CryptColors.PANEL, CryptColors.MAGENTA)
            gridRow.addView(
                adjustButton,
                LinearLayout.LayoutParams(dp(104), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val volButton = btn(
                "Vol ${(vocalRow.volume * 100).roundToInt()}%", 15f
            ) { showVocalRowAdjust(vocalIndex) }
            styleButton(volButton, CryptColors.PANEL, CryptColors.MAGENTA)
            gridRow.addView(
                volButton,
                LinearLayout.LayoutParams(dp(92), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val removeButton = btn("✕ Remove", 15f) {
                removeVocalRowUi(vocalIndex)
            }
            styleButton(removeButton, CryptColors.RED_DARK, CryptColors.RED)
            gridRow.addView(
                removeButton,
                LinearLayout.LayoutParams(dp(120), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            controlsColumn.addView(
                gridRow, LinearLayout.LayoutParams(dp(526), dp(60))
            )
        }
        grid.addView(controlsColumn)
        val canvasGrid = StepGridView(this)
        canvasGrid.pattern = currentPattern
        canvasGrid.shownSteps = shownSteps
        canvasGrid.selectedRow = selectedChannelIndex
        canvasGrid.stepInputOn = stepInputOn
        canvasGrid.stepInput = stepInput
        canvasGrid.onToggle = { row, step -> toggleStep(row, step) }
        canvasGrid.onLongPress = { row, step ->
            val channel = currentPattern.channels[row]
            var note = channel.notes.firstOrNull {
                it.startStep == step.toDouble()
            } ?: channel.notes.lastOrNull {
                it.heldTone && step >= it.startStep &&
                    step < it.startStep + it.lengthSteps
            }
            if (note == null) {
                note = NoteEvent(
                    step.toDouble(),
                    ProjectFactory.defaultLength(channel.instrument),
                    ProjectFactory.defaultMidi(channel.instrument),
                    0.9f
                )
                channel.notes.add(note)
                refreshStepColors(lastPlayheadColumn)
                scheduleAutosave()
            }
            showBlockAdjust(row, note)
        }
        canvasGrid.vocalRows = project.vocalRows.toList()
        canvasGrid.vocalBlocks = vocalBlockViews()
        canvasGrid.selectedVocalRow = selectedVocalRowIndex
        canvasGrid.selectMode = gridSelectMode
        canvasGrid.selection = gridSelection
        canvasGrid.pasteArmed = gridPasteArmed
        canvasGrid.onVocalTap = { row, step -> onVocalGridTap(row, step) }
        canvasGrid.onSelectionDrag = { selection ->
            gridSelection = selection
            setStatus(selectionWords())
        }
        canvasGrid.onPasteTap = { unifiedRow, step ->
            doGridPaste(unifiedRow, step)
        }
        canvasGrid.dragMode = gridDragMode
        canvasGrid.loopRegionOn = project.loopRegionOn
        canvasGrid.loopStartStep = project.loopStartStep
        canvasGrid.loopEndStep = project.loopEndStep
        canvasGrid.onDragPreview = { drag -> dragPreview(drag) }
        canvasGrid.onDragDrop = { drag -> dragDrop(drag) }
        canvasGrid.onDragCancel = { drag -> dragCancel(drag) }
        stepGridView = canvasGrid
        grid.addView(
            canvasGrid,
            LinearLayout.LayoutParams(
                dp(GridLength.widthUnits(shownSteps, 60)),
                dp(44 + (currentPattern.channels.size +
                    project.vocalRows.size) * 60)
            )
        )
        val gridScroll = HorizontalScrollView(this)
        gridScroll.addView(grid)
        val barJumpPx = dp(GridLength.widthUnits(16, 60))
        val pageDownButton = btn("◀ Bar", 17f) {
            gridScroll.smoothScrollBy(-barJumpPx, 0)
        }
        val pageLabel = label(
            if (GridLength.isFull(currentPattern.lengthSteps)) {
                "Full whole-song grid — $shownSteps steps, no loop"
            } else {
                "Full 64-step grid — starts over at step " +
                    "${currentPattern.lengthSteps + 1}"
            },
            17f, bold = true
        )
        pageLabel.gravity = Gravity.CENTER
        val pageUpButton = btn("Bar ▶", 17f) {
            gridScroll.smoothScrollBy(barJumpPx, 0)
        }

        val beatboxButton = btn("Beatbox It — mouth beat to blocks", 18f) {
            showBeatboxDialog()
        }
        styleButton(beatboxButton, CryptColors.RED_DARK, CryptColors.RED)
        val loadButton = btn("Load From Other Places ▾", 17f) { showLoadFromMenu() }
        val carryBanner: View? = if (carryBlock != null) {
            val banner = LinearLayout(this)
            banner.orientation = LinearLayout.VERTICAL
            banner.addView(
                label(
                    "Carrying ($carrySetting) — tap blocks to paint it on. " +
                        "Untapped blocks keep following the main sound.",
                    17f, bold = true
                )
            )
            banner.addView(btn("Done Carrying", 17f) {
                carryBlock = null
                refreshContent()
                setStatus("Done carrying. Blocks keep the settings you painted.")
            })
            banner
        } else null
        val stepInputButton = btn(
            if (stepInputOn) "Step Input: ON (${stepInput.mode.displayName}) ▾"
            else "Step Input — keys fill blocks", 17f
        ) {
            if (stepInputOn) showStepInputMenu() else toggleStepInput()
        }
        setButtonActive(stepInputButton, stepInputOn)
        val layersButton = btn("Layers / Takes ▾", 17f) { showLayersDialog() }
        val addChannelButton = btn(
            "＋ Add Channel — add as many rows as you want", 19f
        ) { showAddChannel() }
        addChannelButton.setTypeface(addChannelButton.typeface, Typeface.BOLD)
        addChannelButton.minHeight = dp(64)
        addChannelButton.minimumHeight = dp(64)
        // Obvious play/stop WITH the grid: big buttons right above
        // the squares, so playing the pattern — or the vocals with
        // the music — while tapping blocks needs no hunting.
        val gridPlay = btn("▶ Play Pattern", 20f) { togglePatternPlay() }
        gridPlay.setTypeface(gridPlay.typeface, Typeface.BOLD)
        gridPlayButton = gridPlay
        val gridVocals = btn("▶ Play Vocals + Music", 20f) { togglePlayVocals() }
        gridVocals.setTypeface(gridVocals.typeface, Typeface.BOLD)
        gridVocalsButton = gridVocals
        val gridTransportRow = LinearLayout(this)
        gridTransportRow.orientation = LinearLayout.HORIZONTAL
        gridTransportRow.gravity = Gravity.CENTER_VERTICAL
        for (button in listOf(gridPlay, gridVocals)) {
            gridTransportRow.addView(
                button,
                LinearLayout.LayoutParams(0, dp(72), 1f).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
            )
        }
        // Big Stop Vocals with the grid: stops every vocal track
        // right away, pattern keeps playing. Always here, always
        // the same plain words — no hunting while vocals blast.
        val gridStopVocals = bigStopVocalsButton()
        // Vocal tracks under the grid transport: Play Vocal Track
        // 1/2/3..., each on its own, playing as the grid cycles,
        // plus Record Whole Mix for everything together.
        gridVocalOn.retainAll(project.vocalClips.indices.toSet())
        val gridVocalViews = mutableListOf<View>()
        gridVocalViews.add(label(
            "Vocal tracks — play with the grid", 18f, bold = true
        ))
        if (project.vocalClips.isEmpty()) {
            gridVocalTrackButtons = emptyList()
            gridVocalViews.add(hint(
                "No vocal tracks yet. Record one on the Vocals tab " +
                    "(Record Vocals Alone or Record Over Music) and its " +
                    "Play Vocal Track button appears here."
            ))
        } else {
            val trackButtons = mutableListOf<Button>()
            for ((index, clip) in project.vocalClips.withIndex()) {
                val trackButton = btn(gridVocalButtonText(index), 18f) {
                    toggleGridVocalTrack(index)
                }
                trackButton.setTypeface(trackButton.typeface, Typeface.BOLD)
                trackButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                trackButton.minHeight = dp(64)
                trackButton.minimumHeight = dp(64)
                trackButtons.add(trackButton)
                gridVocalViews.add(trackButton)
            }
            gridVocalTrackButtons = trackButtons
            gridVocalViews.add(hint(
                "Each vocal track plays or stops on its own while the " +
                    "grid cycles underneath — a playing track's button " +
                    "says ■ Stop. ■ Stop Vocals above stops them all " +
                    "at once; the pattern keeps playing."
            ))
        }
        // Record vocals without leaving the grid, grouped with
        // Play / Stop Vocals above. Takes land on the chosen
        // (▶) vocal row; Done is on the same button.
        val gridRecordOver = btn(
            when {
                vocalCountingIn &&
                    vocalRecordMode == VocalRecordMode.OVER_MUSIC ->
                    "Counting in... (tap to cancel)"
                recording &&
                    vocalRecordMode == VocalRecordMode.OVER_MUSIC ->
                    "■ Done — keep this take"
                else -> "● Record Over Music"
            }, 18f
        ) { onRecordVocalButton(VocalRecordMode.OVER_MUSIC) }
        val gridRecordAlone = btn(
            when {
                vocalCountingIn &&
                    vocalRecordMode == VocalRecordMode.ALONE ->
                    "Counting in... (tap to cancel)"
                recording && vocalRecordMode == VocalRecordMode.ALONE ->
                    "■ Done — keep this take (alone, no music)"
                else -> "● Record Vocals Alone — NO music"
            }, 18f
        ) { onRecordVocalButton(VocalRecordMode.ALONE) }
        gridVocalViews.add(row(gridRecordOver, gridRecordAlone))
        gridVocalViews.add(hint(
            "Record right here on the grid: the take lands as a " +
                "block on the chosen (▶) vocal row. Then tap that " +
                "row to open the full Vocals panel and adjust it " +
                "while the music plays — every change heard live."
        ))
        val mixButton = btn(
            "● Record Whole Mix — grid + vocals together", 19f
        ) { toggleRecordWholeMix() }
        mixButton.setTypeface(mixButton.typeface, Typeface.BOLD)
        mixRecordButton = mixButton
        mixButton.minHeight = dp(72)
        mixButton.minimumHeight = dp(72)
        gridVocalViews.add(mixButton)
        gridVocalViews.add(hint(
            "Record Whole Mix plays the grid and the switched-on vocal " +
                "tracks together and records everything you hear. " +
                "Tap Done, name it, Save — it goes to My Vocals and " +
                "Downloads as a WAV."
        ))
        // Highlight / copy / paste: big plain buttons. Select, drag
        // over one row or many (music + vocal together), Copy/Cut/
        // Duplicate, then Paste and tap where it lands.
        fun bigGridButton(text: String, active: Boolean = false,
                          action: () -> Unit): Button {
            val button = btn(text, 18f) { action() }
            button.setTypeface(button.typeface, Typeface.BOLD)
            button.minHeight = dp(64)
            button.minimumHeight = dp(64)
            setButtonActive(button, active)
            return button
        }
        val selectButton = bigGridButton(
            if (gridSelectMode) {
                "Select Mode: ON — drag = highlight"
            } else {
                "Select Mode: OFF — drag = scroll"
            },
            gridSelectMode
        ) {
            gridSelectMode = !gridSelectMode
            gridPasteArmed = false
            if (gridSelectMode) gridDragMode = false
            refreshContent()
            setStatus(
                if (gridSelectMode) {
                    "Select Mode ON: one finger drags the highlight. " +
                        "Hold your finger at any screen edge and the " +
                        "screen scrolls with it — sideways and up/down — " +
                        "so you can highlight as much of the whole grid " +
                        "as you want in one drag. Two fingers always " +
                        "move the screen. Then tap Copy, Cut or Duplicate."
                } else {
                    "Select Mode OFF: one finger drags the screen " +
                        "(scroll) and taps edit squares as normal. " +
                        "Two fingers move the screen too."
                }
            )
        }
        selectButton.minWidth = dp(340)
        val copyButton = bigGridButton("Copy") {
            val sel = gridSelection
            if (sel == null) {
                setStatus("Highlight some squares first: Select Mode ON and drag, " +
                        "or type numbers and tap Select These Numbers.")
            } else {
                gridClipboard = GridClipboardEngine.capture(
                    project, currentPatternIndex, sel
                )
                gridSelectMode = false
                refreshContent()
                setStatus(
                    "Copied ${gridClipboard!!.summary()}. Tap Paste, " +
                        "then tap the row and square where it should land " +
                        "— or Paste at Playhead. Hold Paste to paste " +
                        "it repeated."
                )
            }
        }
        val pasteButton = bigGridButton(
            if (gridPasteArmed) "Paste: tap where it lands" else "Paste",
            gridPasteArmed
        ) {
            if (gridClipboard == null) {
                setStatus("Nothing copied yet. Tap Select, drag, tap Copy.")
            } else {
                gridPasteArmed = true
                gridSelectMode = false
                refreshContent()
                setStatus(
                    "Tap the row and square where the copy should " +
                        "start. Music notes land on music rows, vocal " +
                        "blocks on vocal rows."
                )
            }
        }
        pasteButton.setOnLongClickListener {
            if (gridClipboard == null) {
                setStatus("Nothing copied yet. Tap Select, drag, tap Copy.")
            } else {
                showChoice(
                    "Paste it how many times in a row?",
                    listOf("Once", "Twice", "4 times", "8 times")
                ) { index ->
                    gridPasteRepeat = listOf(1, 2, 4, 8)[index]
                    gridPasteArmed = true
                    gridSelectMode = false
                    refreshContent()
                    setStatus(
                        "Tap where the first copy lands; it repeats " +
                            "$gridPasteRepeat times."
                    )
                }
            }
            true
        }
        val cutButton = bigGridButton("Cut") {
            val sel = gridSelection
            if (sel == null) {
                setStatus("Highlight some squares first: Select Mode ON and drag, " +
                        "or type numbers and tap Select These Numbers.")
            } else {
                autosave(forceUndoSnapshot = true)
                gridClipboard = GridClipboardEngine.cut(
                    project, currentPatternIndex, sel
                )
                gridSelectMode = false
                player.refreshVocals(vocalAudio)
                autosave(forceUndoSnapshot = true)
                refreshContent()
                setStatus(
                    "Cut ${gridClipboard!!.summary()}. Tap Paste and " +
                        "tap where it should go. Undo brings it back."
                )
            }
        }
        val duplicateButton = bigGridButton("Duplicate") {
            val sel = gridSelection
            if (sel == null) {
                setStatus("Highlight some squares first: Select Mode ON and drag, " +
                        "or type numbers and tap Select These Numbers.")
            } else {
                autosave(forceUndoSnapshot = true)
                val error = GridClipboardEngine.duplicate(
                    project, currentPatternIndex, sel
                )
                if (error != null) {
                    setStatus(error)
                } else {
                    player.refreshVocals(vocalAudio)
                    autosave(forceUndoSnapshot = true)
                    refreshContent()
                    setStatus(
                        "Duplicated right after the highlighted part. " +
                            "Undo takes it back."
                    )
                }
            }
        }
        val doneButton = bigGridButton("Done") {
            gridSelectMode = false
            gridPasteArmed = false
            gridSelection = null
            refreshContent()
            setStatus("Done selecting. Select Mode OFF: drags scroll the grid.")
        }
        val pastePlayheadButton = bigGridButton("Paste at Playhead") {
            val clipboard = gridClipboard
            if (clipboard == null) {
                setStatus("Nothing copied yet. Tap Select, drag, tap Copy.")
            } else {
                val music = currentPattern.channels.size
                val targetRow = gridSelection?.firstRow
                    ?: if (clipboard.rows.firstOrNull()?.kind?.name == "VOCAL") {
                        music + selectedVocalRowIndex
                    } else selectedChannelIndex
                doGridPaste(targetRow, gridPlayheadStep())
            }
        }
        val undoGridButton = bigGridButton("Undo") { undoEdit() }
        val dragModeButton = bigGridButton(
            if (gridDragMode) "Drag Blocks: ON — drag a block"
            else "Drag Blocks",
            gridDragMode
        ) {
            gridDragMode = !gridDragMode
            if (gridDragMode) {
                gridSelectMode = false
                gridPasteArmed = false
            }
            refreshContent()
            setStatus(
                if (gridDragMode) {
                    "Drag Blocks on: drag a vocal block or a music " +
                        "note to another square or row. Green = good, " +
                        "yellow = overlaps (both play), red = cannot " +
                        "land. Let go to drop. Scrolling pauses while " +
                        "you hold a block."
                } else {
                    "Drag Blocks off: drags scroll the grid again. " +
                        "Holding a vocal block still picks it up."
                }
            )
        }
        val dragCopyButton = bigGridButton(
            if (gridDragCopy) "Drag Copies: ON" else "Drag Copies: Off",
            gridDragCopy
        ) {
            gridDragCopy = !gridDragCopy
            refreshContent()
            setStatus(
                if (gridDragCopy) {
                    "Drag Copies on: dropping a block leaves the " +
                        "original where it is and puts a copy down."
                } else {
                    "Drag Copies off: dropping a block moves it."
                }
            )
        }
        // Manual highlight (Bunny, Dec 18): type the start and end
        // numbers — steps or bars — and tap Select. Exact, no
        // dragging. Highlights every row, music and vocal together.
        fun manualNumberBox(hintText: String, initial: String): EditText {
            val box = EditText(this)
            box.hint = hintText
            box.setText(initial)
            box.textSize = 20f
            box.setTextColor(CryptColors.TEXT)
            box.setHintTextColor(CryptColors.MUTED)
            box.inputType = InputType.TYPE_CLASS_NUMBER
            box.minHeight = dp(64)
            box.minimumHeight = dp(64)
            box.minWidth = dp(160)
            box.gravity = Gravity.CENTER
            return box
        }
        val manualStartBox = manualNumberBox("Start number", manualSelStart)
        val manualEndBox = manualNumberBox("End number", manualSelEnd)
        val manualUnitButton = bigGridButton(
            if (manualSelBars) {
                "Numbers are: BARS (${project.stepsPerBar} steps each)"
            } else {
                "Numbers are: STEPS (the numbers on the grid)"
            },
            manualSelBars
        ) {
            manualSelStart = manualStartBox.text.toString()
            manualSelEnd = manualEndBox.text.toString()
            manualSelBars = !manualSelBars
            refreshContent()
            setStatus(
                if (manualSelBars) {
                    "Manual numbers are BARS now: bar 1 is steps " +
                        "1–${project.stepsPerBar}, bar 2 the next " +
                        "${project.stepsPerBar}, and so on."
                } else {
                    "Manual numbers are STEPS now: the exact numbers " +
                        "printed on top of the grid."
                }
            )
        }
        val manualSelectButton = bigGridButton("Select These Numbers") {
            manualSelStart = manualStartBox.text.toString()
            manualSelEnd = manualEndBox.text.toString()
            VocalGridRows.ensure(project)
            val result = TouchSelect.manual(
                manualSelStart, manualSelEnd,
                if (manualSelBars) ManualSelectUnit.BARS
                else ManualSelectUnit.STEPS,
                project.stepsPerBar,
                currentPattern.channels.size + project.vocalRows.size,
                shownSteps
            )
            val sel = result.selection
            if (sel == null) {
                setStatus(result.message)
            } else {
                gridSelection = sel
                gridPasteArmed = false
                stepGridView?.selection = sel
                stepGridView?.invalidate()
                // Bring the start of the highlight on screen.
                val controlsWidth = dp(526)
                gridScroll.smoothScrollTo(
                    controlsWidth + sel.firstStep * dp(60), 0
                )
                setStatus(result.message)
            }
        }
        manualUnitButton.minWidth = dp(340)
        manualSelectButton.minWidth = dp(340)
        // Loop Region (Bunny, Dec 17): pick two numbers at the top
        // of the grid; just that part replays over and over.
        fun loopWords(): String =
            "Loop Region: numbers ${project.loopStartStep + 1} to " +
                "${project.loopEndStep} " +
                if (project.loopRegionOn) "(ON — replaying just that part)"
                else "(off — whole song/pattern plays)"
        fun loopChanged(message: String) {
            if (project.loopEndStep <= project.loopStartStep) {
                project.loopEndStep = project.loopStartStep + 1
            }
            scheduleAutosave()
            refreshContent()
            setStatus(message + " " + loopWords() + ".")
        }
        val loopToggleButton = bigGridButton(
            if (project.loopRegionOn) {
                "🔁 Section Loop ON: ${project.loopStartStep + 1}–" +
                    "${project.loopEndStep} (tap for whole song)"
            } else {
                "🔁 Section Loop: Off (tap to loop a part)"
            },
            project.loopRegionOn
        ) {
            project.loopRegionOn = !project.loopRegionOn
            loopChanged(
                if (project.loopRegionOn) {
                    "Looping just that part over and over, music " +
                        "and vocals together. Change the numbers " +
                        "any time — it follows right away."
                } else {
                    "Loop Region off. The whole song/pattern " +
                        "plays again."
                }
            )
        }
        val loopStartButton = bigGridButton(
            "Loop from number: ${project.loopStartStep + 1} ▾", false
        ) {
            val maxNumber = maxOf(
                GridLength.columnsShown(pattern.lengthSteps), 64
            )
            showChoice(
                "Loop from which number at the top of the grid?",
                (1..maxNumber).map { "Number $it" }
            ) { index ->
                project.loopStartStep = index
                if (project.loopEndStep <= index) {
                    project.loopEndStep = index + 1
                }
                project.loopRegionOn = true
                loopChanged("Loop start set.")
            }
        }
        val loopEndButton = bigGridButton(
            "Loop to number: ${project.loopEndStep} ▾", false
        ) {
            val maxNumber = maxOf(
                GridLength.columnsShown(pattern.lengthSteps), 64
            )
            showChoice(
                "Loop to which number? (the part before it replays)",
                (1..maxNumber).map { "Number $it" }
            ) { index ->
                project.loopEndStep = index + 1
                if (project.loopStartStep >= project.loopEndStep) {
                    project.loopStartStep = project.loopEndStep - 1
                }
                project.loopRegionOn = true
                loopChanged("Loop end set.")
            }
        }
        val loopMinusButton = bigGridButton("Loop −1 step", false) {
            if (project.loopEndStep - project.loopStartStep > 1) {
                project.loopEndStep -= 1
            }
            project.loopRegionOn = true
            loopChanged("Loop one step shorter.")
        }
        val loopPlusButton = bigGridButton("Loop +1 step", false) {
            project.loopEndStep += 1
            project.loopRegionOn = true
            loopChanged("Loop one step longer.")
        }
        val loopStopButton = bigGridButton(
            "■ Stop Loop (stop playing)", false
        ) {
            project.loopRegionOn = false
            stopPreview()
            player.stopTransport()
            gridVocalOn.clear()
            player.setPatternVocals(gridVocalOn)
            updateTransport()
            scheduleAutosave()
            refreshContent()
            setStatus(
                "Loop stopped and playing stopped. Press Play " +
                    "for the whole song, or tap Section Loop to " +
                    "loop the part again."
            )
        }
        val loopRemoveButton = bigGridButton(
            "✕ Remove Loop (clear both numbers)", false
        ) {
            project.loopRegionOn = false
            project.loopStartStep = 0
            project.loopEndStep = 16
            scheduleAutosave()
            refreshContent()
            setStatus(
                "Loop removed — both numbers cleared. The whole " +
                    "song/pattern plays. Tap Section Loop and " +
                    "pick two numbers any time to loop a part."
            )
        }

        val addHeldToneButton = bigGridButton(
            "〰 Add Held Tone — hold ANY sound ▾", false
        ) {
            val chosenChannel = pattern.channels[selectedChannelIndex]
            val choices = listOf(
                "Hold this row's sound: " +
                    "${Names.instrument(chosenChannel.instrument)} " +
                    "— any sound works",
                "Pick ANY sound to hold… (new row, every sound)"
            ) + HeldTone.PRESETS.map {
                "Bend preset: ${it.name} — ${it.plain} " +
                    "(your row's sound stays)"
            }
            fun addHeldNote(
                channelIndex: Int, preset: HeldTone.Preset?
            ) {
                val channel = pattern.channels[channelIndex]
                val taken = channel.notes.map {
                    it.startStep.toInt()
                }.toSet()
                val start = (0 until GridLength.columnsShown(
                    pattern.lengthSteps
                )).firstOrNull { it !in taken } ?: 0
                val note = NoteEvent(
                    start.toDouble(), 16.0,
                    ProjectFactory.defaultMidi(channel.instrument), 0.85f
                )
                if (preset != null) {
                    HeldTone.applyPreset(note, preset)
                } else {
                    HeldTone.makeHeld(note, 16)
                }
                autosave(forceUndoSnapshot = true)
                channel.notes.add(note)
                channel.notes.sortBy { it.startStep }
                selectedChannelIndex = channelIndex
                player.syncLivePattern(pattern)
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "Held Tone added: " +
                        "${Names.instrument(channel.instrument)} " +
                        "held on ${channelLabel(channelIndex)}, " +
                        "step ${start + 1}: " +
                        "${HeldTone.describe(note)}. Any sound can " +
                        "hold like this. Hold its long bar to " +
                        "adjust every knob, drag it to move or copy it."
                )
            }
            showChoice(
                "Held Tone — hold ANY sound, one constant sound " +
                    "across the blocks",
                choices
            ) { index ->
                when {
                    index == 0 -> addHeldNote(selectedChannelIndex, null)
                    index == 1 -> {
                        var addedIndex = -1
                        showInstrumentPicker(
                            "Pick ANY sound to hold — tap to hear " +
                                "it, Close to add its Held Tone row",
                            chosenChannel.instrument,
                            onClose = {
                                if (addedIndex >= 0) {
                                    addHeldNote(addedIndex, null)
                                } else {
                                    refreshContent()
                                }
                            }
                        ) { inst ->
                            if (addedIndex < 0) {
                                addedIndex =
                                    ChannelRows.add(project, inst)
                            } else {
                                for (eachPattern in project.patterns) {
                                    eachPattern.channels
                                        .getOrNull(addedIndex)
                                        ?.instrument = inst
                                }
                            }
                            if (addedIndex >= 0) {
                                selectedChannelIndex = addedIndex
                                player.syncLivePattern(pattern)
                                previewNote(
                                    inst, inst.defaultMidi, addedIndex
                                )
                            }
                        }
                    }
                    else -> addHeldNote(
                        selectedChannelIndex,
                        HeldTone.PRESETS[index - 2]
                    )
                }
            }
        }
        val addVocalRowButton = bigGridButton("＋ Add Vocal Row") {
            autosave(forceUndoSnapshot = true)
            val index = VocalGridRows.add(project)
            selectVocalRow(index, announce = false)
            autosave(forceUndoSnapshot = true)
            refreshContent()
            setStatus(
                "Vocal row \"${project.vocalRows[index].name}\" added " +
                    "under the music rows. Recordings land on it now."
            )
        }
        val duplicateVocalRowButton = bigGridButton("Duplicate Vocal Row") {
            autosave(forceUndoSnapshot = true)
            val index = VocalGridRows.duplicate(
                project, selectedVocalRowIndex
            )
            if (index >= 0) selectVocalRow(index, announce = false)
            autosave(forceUndoSnapshot = true)
            refreshContent()
            setStatus("Vocal row duplicated, blocks and boxes included.")
        }
        val view = scrollColumn(
            buildRecordMyKeysBar(),
            stretchRow(patternChoiceButton, addPatternButton),
            row(beatboxButton, loadButton),
            addChannelButton,
            row(stepInputButton, layersButton),
            *(if (carryBanner != null) arrayOf<View>(carryBanner) else emptyArray()),
            row(renameButton, deleteButton, lengthButton),
            row(pageDownButton, pageLabel, pageUpButton, clearButton),
            hint(
                "Tap a square to turn a note on or off. HOLD a square to adjust that " +
                    "one block (★ means adjusted). Tap a channel name to choose it. " +
                    "\"Sound ▾\" changes the instrument, \"Shape\" changes distortion, " +
                    "pitch and tone — notes stay. \"✕ Remove\" on a row removes that " +
                    "row (it asks first). Scroll sideways or down for more channels — " +
                    "add as many rows as you want, there is no limit."
            ),
            hint(cpuHintText()),
            gridTransportRow,
            gridStopVocals,
            *gridVocalViews.toTypedArray(),
            *sampleTrackViews().toTypedArray(),
            *buildGridSynthViews().toTypedArray(),
            label("Highlight, copy and paste grid squares", 18f, bold = true),
            hint(
                "Select Mode ON: one finger drags the highlight over " +
                    "one row or many — music and vocal together. Hold " +
                    "at any screen edge and the screen scrolls with " +
                    "your finger, so you can highlight as much of the " +
                    "whole grid as you want. Select Mode OFF: one " +
                    "finger scrolls and taps edit as normal. Two " +
                    "fingers ALWAYS move the screen. Or type start " +
                    "and end numbers below and tap Select These " +
                    "Numbers — no dragging. Then Copy, Cut or " +
                    "Duplicate; Paste, then tap where it lands."
            ),
            row(selectButton),
            row(copyButton, pasteButton, cutButton),
            row(duplicateButton, doneButton),
            label("Highlight by numbers — no dragging", 18f, bold = true),
            row(manualStartBox, manualEndBox),
            row(manualUnitButton),
            row(manualSelectButton),
            row(pastePlayheadButton, undoGridButton),
            row(dragModeButton, dragCopyButton),
            label("〰 Held Tone — one constant sound across blocks", 18f, bold = true),
            hint(
                "ANY sound can hold. Want a drone or siren that " +
                    "goes through all the blocks? Add a Held Tone " +
                    "(this row's sound, or pick any sound), or " +
                    "HOLD any block and " +
                    "tap Make This a Held Tone. Pick how many blocks " +
                    "it covers and how its pitch bends up or down " +
                    "while it holds — the sound stays constant, it " +
                    "does not restart on every block. Industrial " +
                    "and witch house style. Its long bar shows on " +
                    "the grid; drag it, copy it, loop a section " +
                    "over it — every knob is heard live."
            ),
            row(addHeldToneButton),
            label("Section Loop — replay just one part", 18f, bold = true),
            hint(
                "Working on one part? Pick two numbers from the " +
                    "top of the grid and just the part between " +
                    "them replays over and over, music and vocals " +
                    "together — no waiting for the whole song. " +
                    "The green band on the grid shows the part. " +
                    "Tap Loop Region ON to go back to the whole " +
                    "song. In Song play the numbers count steps " +
                    "from the start of the song (16 steps = 1 bar)."
            ),
            row(loopToggleButton),
            row(loopStartButton, loopEndButton),
            row(loopMinusButton, loopPlusButton),
            row(loopStopButton, loopRemoveButton),
            hint(
                "Move blocks by dragging: HOLD a vocal block and " +
                    "drag it, or tap Drag Blocks and drag vocal " +
                    "blocks and music notes. It snaps to squares " +
                    "and rows; green is good, yellow overlaps " +
                    "(both play), red cannot land there. Drag " +
                    "Copies leaves the original and drops a copy. " +
                    "Undo takes a drop back."
            ),
            label("Vocal rows on the grid", 18f, bold = true),
            hint(
                "The 🎤 rows under the music are just for vocals — " +
                    "blocks span their length. Tap a vocal row name, " +
                    "an empty vocal square, or Adjust to open the " +
                    "FULL Vocals panel for that row right here — " +
                    "every preset and effect, heard live with the " +
                    "music. Tap a block for Adjust voice, Move, " +
                    "Copy, Remove, Split or Trim. New recordings " +
                    "land on the chosen (▶) vocal row."
            ),
            row(addVocalRowButton, duplicateVocalRowButton),
            gridScroll
        )
        refreshStepColors(-1)
        updateTransport()
        return view
    }

    private fun toggleStep(channelIndex: Int, stepIndex: Int) {
        if (stepInputOn && carryBlock == null) {
            stepInput.channelIndex = channelIndex
            stepInput.step = stepIndex
            selectedChannelIndex = channelIndex
            refreshStepColors(lastPlayheadColumn)
            setStatus(stepInputStatus())
            return
        }
        val carry = carryBlock
        if (carry != null) {
            if (stepIndex >= GridLength.columnsShown(pattern.lengthSteps)) {
                setStatus("That step is past the end of this pattern.")
                return
            }
            val targetChannel = pattern.channels[channelIndex]
            selectedChannelIndex = channelIndex
            var note = targetChannel.notes.firstOrNull {
                it.startStep == stepIndex.toDouble()
            }
            if (note == null) {
                note = NoteEvent(
                    stepIndex.toDouble(),
                    ProjectFactory.defaultLength(targetChannel.instrument),
                    ProjectFactory.defaultMidi(targetChannel.instrument),
                    0.9f
                )
                targetChannel.notes.add(note)
            }
            when (carrySetting) {
                "Pitch" -> note.blockPitch = carry.blockPitch
                "Tone" -> note.blockTone = carry.blockTone
                "Distortion" -> {
                    note.blockDistortion = carry.blockDistortion
                    note.blockDistortionType = carry.blockDistortionType
                }
                "Volume" -> note.velocity = carry.velocity
                "Length" -> note.blockLength = carry.blockLength
                "Pan" -> note.blockPan = carry.blockPan
                else -> {
                    note.blockPitch = carry.blockPitch
                    note.blockTone = carry.blockTone
                    note.blockDistortion = carry.blockDistortion
                    note.blockDistortionType = carry.blockDistortionType
                    note.blockLength = carry.blockLength
                    note.blockPan = carry.blockPan
                    note.velocity = carry.velocity
                    note.heldTone = carry.heldTone
                    note.heldBendSemitones = carry.heldBendSemitones
                    note.heldBendShape = carry.heldBendShape
                    note.heldFadeInSec = carry.heldFadeInSec
                    note.heldFadeOutSec = carry.heldFadeOutSec
                    if (carry.heldTone) note.lengthSteps = carry.lengthSteps
                }
            }
            refreshStepColors(lastPlayheadColumn)
            scheduleAutosave()
            setStatus(
                "$carrySetting carried onto ${channelLabel(channelIndex)}, step ${stepIndex + 1}. " +
                    "Tap more blocks, or Done Carrying."
            )
            if (!player.playing) {
                previewNote(
                    targetChannel.instrument,
                    (note.midi + note.blockPitch.roundToInt()).coerceIn(0, 127),
                    channelIndex
                )
            }
            return
        }
        val targetPattern = pattern
        if (stepIndex >= GridLength.columnsShown(targetPattern.lengthSteps)) {
            setStatus("That step is past the end of this pattern. Make the pattern longer first.")
            return
        }
        val targetChannel = targetPattern.channels[channelIndex]
        selectedChannelIndex = channelIndex
        val heldHere = targetChannel.notes.lastOrNull {
            it.heldTone && stepIndex > it.startStep &&
                stepIndex < it.startStep + it.lengthSteps
        }
        if (heldHere != null &&
            targetChannel.notes.none { it.startStep == stepIndex.toDouble() }
        ) {
            showBlockAdjust(channelIndex, heldHere)
            setStatus(
                "${HeldTone.describe(heldHere)} — adjust it here, " +
                    "or tap its first square to remove it."
            )
            return
        }
        val existing = targetChannel.notes.filter { it.startStep == stepIndex.toDouble() }
        if (existing.isNotEmpty()) {
            targetChannel.notes.removeAll(existing)
            setStatus("Note off: ${channelLabel(channelIndex)}, step ${stepIndex + 1}.")
        } else {
            val midi = ProjectFactory.defaultMidi(targetChannel.instrument)
            targetChannel.notes.add(
                NoteEvent(
                    stepIndex.toDouble(),
                    ProjectFactory.defaultLength(targetChannel.instrument),
                    midi,
                    0.9f
                )
            )
            setStatus("Note on: ${channelLabel(channelIndex)}, step ${stepIndex + 1}.")
            if (!player.playing) previewNote(targetChannel.instrument, midi, channelIndex)
        }
        refreshStepColors(lastPlayheadColumn)
        scheduleAutosave()
        // Keep the chosen-channel marker fresh without rebuilding the grid.
        for ((index, button) in stepChannelButtons.withIndex()) {
            if (button != null) {
                val eachChannel = targetPattern.channels[index]
                button.text = (if (index == selectedChannelIndex) "▶ " else "") +
                    "${index + 1}. ${eachChannel.displayName()}"
                setButtonActive(button, index == selectedChannelIndex)
            }
        }
    }

    private fun refreshStepColors(playheadColumn: Int) {
        val view = stepGridView ?: return
        view.pattern = pattern
        view.shownSteps = GridLength.columnsShown(pattern.lengthSteps)
        view.selectedRow = selectedChannelIndex
        view.playheadColumn = playheadColumn
        view.stepInputOn = stepInputOn
        view.stepInput = stepInput
        VocalGridRows.ensure(project)
        view.vocalRows = project.vocalRows.toList()
        view.vocalBlocks = vocalBlockViews()
        view.selectedVocalRow = selectedVocalRowIndex
        view.selectMode = gridSelectMode
        view.selection = gridSelection
        view.pasteArmed = gridPasteArmed
        view.invalidate()
        for ((rowIndex, nameButton) in stepChannelButtons.withIndex()) {
            nameButton?.let {
                setButtonActive(it, rowIndex == selectedChannelIndex)
            }
        }
    }

    // =====================================================================
    // Loops tab: ready-made editable patterns, one tap to load
    // =====================================================================

    private fun buildLoopsTab(): View {
        val views = mutableListOf<View>()
        views.add(label("Loops — ready-made and loaded", 20f, bold = true))
        val loadButton = btn("Load From Other Places ▾", 18f) { showLoadFromMenu() }
        views.add(loadButton)
        views.add(
            hint(
                "Load audio files (WAV, MP3, M4A, OGG, FLAC), MIDI files from other " +
                    "music makers, project/stems ZIPs, or one-shot sounds. " +
                    "Only load sounds you have the right to use."
            )
        )
        val beatboxButton = btn("Beatbox It — mouth beat to blocks", 18f) {
            showBeatboxDialog()
        }
        styleButton(beatboxButton, CryptColors.RED_DARK, CryptColors.RED)
        views.add(beatboxButton)
        if (project.audioClips.isNotEmpty()) {
            views.add(label("Loaded audio clips", 18f, bold = true))
            for (clip in project.audioClips.toList()) {
                val clipButton = btn(
                    "${clip.displayName} — bar ${clip.startBar + 1}, " +
                        "${"%.1f".format(clip.durationSec)}s · Edit ▾",
                    17f
                ) { showClipEditor(clip) }
                clipButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                views.add(clipButton)
            }
        }
        views.add(label("Ready-made loops", 20f, bold = true))
        views.add(
            hint(
                "Tap a loop to load it. It becomes a normal pattern you can edit — " +
                    "change any notes, and swap any channel's sound with \"Sound ▾\" " +
                    "on the Pattern tab. All loops were composed for StaticBlack DAW."
            )
        )
        val loops = try {
            Loops.library()
        } catch (e: Exception) {
            emptyList()
        }
        if (loops.isEmpty()) {
            views.add(label("No loops found.", 17f))
        }
        for (loop in loops) {
            val noteCount = loop.channels.sumOf { it.notes.size }
            val loopButton = btn(
                "${loop.name}\n${loop.lengthSteps} steps · $noteCount notes",
                18f
            ) {
                showChoice(
                    "Load \"${loop.name}\"",
                    listOf(
                        "Load into a new pattern (keeps your other patterns)",
                        "Load into a new pattern and play it",
                        "Replace the current pattern \"${pattern.name}\""
                    )
                ) { choice ->
                    when (choice) {
                        0 -> loadLoop(loop, replace = false, playAfter = false)
                        1 -> loadLoop(loop, replace = false, playAfter = true)
                        2 -> loadLoop(loop, replace = true, playAfter = false)
                    }
                }
            }
            loopButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            loopButton.minHeight = dp(72)
            views.add(loopButton)
        }
        return scrollColumn(*views.toTypedArray())
    }

    private fun loadLoop(loop: Pattern, replace: Boolean, playAfter: Boolean) {
        if (replace) {
            autosave(forceUndoSnapshot = true)
            // Crash fix (Dec 17 2026): mutate the project under
            // the audio lock. Padding every pattern's rows and
            // adding/replacing patterns while the audio thread
            // iterates those lists to play was a race.
            player.withAudioLock {
                normalizePatternChannels(loop)
                project.patterns[currentPatternIndex] = loop
            }
            autosave()
            player.setPattern(currentPatternIndex)
            updateTransport()
            showTab(Tab.PATTERN)
            setStatus("\"${loop.name}\" replaced the current pattern. Edit it however you like.")
        } else {
            player.withAudioLock {
                normalizePatternChannels(loop)
                project.patterns.add(loop)
            }
            selectPattern(project.patterns.size - 1)
            showTab(Tab.PATTERN)
            setStatus("\"${loop.name}\" loaded as a new pattern. Edit it however you like.")
        }
        if (playAfter) {
            modeSong = false
            player.play(false, currentPatternIndex)
            updateTransport()
        }
    }

    private fun normalizePatternChannels(target: Pattern) {
        padPatternToSongRows(target)
    }

    // =====================================================================
    // Keys tab: wide live keyboard, records into the pattern when armed
    // =====================================================================

    private fun buildKeysTab(): View {
        val channelButton = btn("Channel: ${channelLabel(selectedChannelIndex)} ▾", 17f) {
            showChannelChoice()
        }
        val soundButton = btn("Sound ▾", 17f) { showInstrumentChoice(selectedChannelIndex) }

        val octaveDown = btn("Octave −", 17f) {
            keyboardOctave = (keyboardOctave - 1).coerceIn(1, 6)
            refreshContent()
        }
        val octaveLabel = label("Octave $keyboardOctave", 17f, bold = true)
        octaveLabel.gravity = Gravity.CENTER
        val octaveUp = btn("Octave +", 17f) {
            keyboardOctave = (keyboardOctave + 1).coerceIn(1, 6)
            refreshContent()
        }
        val keySizeButton = btn("Key size: $visibleOctaves octaves ▾", 17f) {
            showChoice(
                "How many octaves fit on screen? (fewer = wider keys)",
                listOf(
                    "1 octave — widest keys",
                    "1.5 octaves — wide keys",
                    "2 octaves — more keys, narrower",
                    "3 octaves — most keys, narrowest"
                )
            ) { index ->
                visibleOctaves = listOf(1.0, 1.5, 2.0, 3.0)[index]
                refreshContent()
                setStatus("Keyboard now shows $visibleOctaves octaves.")
            }
        }

        val scaleLockButton = btn(
            if (scaleLock) "Scale lock: ON" else "Scale lock: Off", 17f
        ) {
            scaleLock = !scaleLock
            refreshContent()
            setStatus(
                if (scaleLock) {
                    "Scale lock on: every key plays a note in " +
                        "${Names.ROOT_NAMES[rootPc]} ${Names.SCALES[scaleIndex].first}. " +
                        "Purple dots show the scale notes."
                } else {
                    "Scale lock off: every key plays its own note."
                }
            )
        }
        setButtonActive(scaleLockButton, scaleLock)
        val rootButton = btn("Root: ${Names.ROOT_NAMES[rootPc]} ▾", 17f) { showRootChoice() }
        val scaleButton = btn("Scale: ${Names.SCALES[scaleIndex].first} ▾", 17f) {
            showScaleChoice()
        }
        val sustainButton = btn(if (sustainOn) "Sustain: ON" else "Sustain: Off", 17f) {
            toggleSustain()
            refreshContent()
        }
        setButtonActive(sustainButton, sustainOn)

        val keyboard = KeyboardView(this)
        configureKeyboard(keyboard)
        keyboardView = keyboard

        // Compact control rows first, then the piano keys at a GUARANTEED
        // fixed height, then everything else in a scroll area below.
        // (Before: fixed rows + pads + hint above a weighted keyboard
        // ate all the height on Bunny's A16 and the keys collapsed to 0.)
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(dp(8), dp(8), dp(8), dp(8))
        // V3.4: ONLY compact rows above the keys (record+row picker,
        // channel row). The full record bar + volume/octave/scale rows
        // pushed the piano off-screen on Bunny's phone. Those controls
        // now scroll below the keys, like the other editions.
        column.addView(buildRecordMyKeysBar(compact = true))
        column.addView(
            stretchRow(
                channelButton, soundButton,
                btn("Shape Sound", 17f) { showShapeSound(selectedChannelIndex) }
            )
        )
        val keyboardHeightDp = KeyboardLayout.keysTabKeyboardHeightDp(landscape)
        keyboard.minimumHeight = dp(keyboardHeightDp)
        column.addView(
            keyboard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(keyboardHeightDp)
            ).apply { setMargins(0, dp(6), 0, dp(6)) }
        )
        // The rest (pop-up button, labels, step input, pads, hint) scrolls
        // below the keys, so it can never squeeze them out.
        val belowColumn = LinearLayout(this)
        belowColumn.orientation = LinearLayout.VERTICAL
        val belowScroll = ScrollView(this)
        belowScroll.addView(belowColumn)
        column.addView(
            belowScroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        val popUpButton = btn("Pop-up Keys (channel keys over any tab)", 17f) {
            openKeyboardPanelFor(PanelTarget.KEYS)
        }
        val labelsButton = btn(
            if (showKeyLabels) "Note labels: ON" else "Note labels: Off", 17f
        ) {
            showKeyLabels = !showKeyLabels
            savePreferences()
            refreshContent()
        }
        setButtonActive(labelsButton, showKeyLabels)
        // Record options + this sound's own volume + octave/scale,
        // below the keys where they can never squeeze the piano out.
        belowColumn.addView(row(midiKeyboardButton()))
        belowColumn.addView(hint(
            "1. Pick a row  2. Tap Record My Keys  3. Play keys  " +
                "4. Tap Done — it fills the chart and plays it back."
        ))
        belowColumn.addView(row(
            btn("Count-in: ${if (recordCountIn) "On" else "Off"}", 16f) {
                recordCountIn = !recordCountIn
                savePreferences()
                refreshRecordSurfaces()
            },
            btn("Tidy timing: ${tidyTimingName()} ▾", 16f) {
                showTidyTimingChoice()
            },
            btn("${recordMode.displayName} ▾", 16f) { showRecordModeChoice() }
        ))
        val keysChannelIndex = selectedChannelIndex
        val keysChannel = pattern.channels[keysChannelIndex]
        belowColumn.addView(sliderRow(
            "Volume — ${keysChannel.displayName()}",
            KeyboardLayout.volumeGainToPercent(keysChannel.volume),
            { "$it%" },
            onRelease = {
                if (!player.playing) {
                    previewNote(
                        keysChannel.instrument,
                        keysChannel.instrument.defaultMidi,
                        keysChannelIndex
                    )
                }
            }
        ) { percent ->
            keysChannel.volume = KeyboardLayout.volumePercentToGain(percent)
        })
        belowColumn.addView(row(octaveDown, octaveLabel, octaveUp, keySizeButton))
        belowColumn.addView(row(scaleLockButton, rootButton, scaleButton, sustainButton))
        belowColumn.addView(row(popUpButton, labelsButton))
        val stepInputKeysButton = btn(
            if (stepInputOn) "Step Input: ON (${stepInput.mode.displayName}) ▾"
            else "Step Input — keys fill blocks", 17f
        ) {
            if (stepInputOn) showStepInputMenu() else toggleStepInput()
        }
        setButtonActive(stepInputKeysButton, stepInputOn)
        belowColumn.addView(
            row(stepInputKeysButton, btn("Layers / Takes ▾", 17f) { showLayersDialog() })
        )
        // Drum pads: tap to play (and record / step-input) each channel.
        belowColumn.addView(label("Pads — tap a channel to play it", 17f, bold = true))
        val padsRow = LinearLayout(this)
        padsRow.orientation = LinearLayout.HORIZONTAL
        for ((index, eachChannel) in pattern.channels.withIndex()) {
            val pad = btn("${index + 1}\n${eachChannel.displayName()}", 14f) {
                selectedChannelIndex = index
                highlightPickedRow()
                val midi = eachChannel.instrument.defaultMidi
                keysNoteOn(midi, 0.95f)
                handler.postDelayed({ keysNoteOff(midi) }, 220)
                setStatus("${channelLabel(index)} pad.")
            }
            styleButton(pad, CryptColors.PANEL, CryptColors.channelColor(index))
            padsRow.addView(
                pad,
                LinearLayout.LayoutParams(dp(104), dp(84)).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
            )
        }
        val padsScroll = HorizontalScrollView(this)
        padsScroll.isHorizontalScrollBarEnabled = false
        padsScroll.addView(padsRow)
        belowColumn.addView(padsScroll)
        belowColumn.addView(
            hint(
                "Play low on a key for louder, high on a key for softer. " +
                    if (recordMyKeysActive) {
                        "Recording now — tap Done and it fills the chart, " +
                            "then plays it back from the chart."
                    } else {
                        "Pick a row above, tap Record My Keys, play, tap Done. " +
                            "It works with the music playing or not playing."
                    }
            )
        )
        return column
    }

    private fun keysNoteOn(midi: Int, velocity: Float) {
        sustainedNotes.remove(midi)
        heldKeys.add(midi)
        if (channel.isSynthGridRow) {
            // Synth row picked on Keys: sound its stored synth
            // patch/layered setup, not the generic instrument.
            val layered = channel.synthLayeredEncoded?.let {
                runCatching { SynthSongIO.decodeLayered(it) }.getOrNull()
            }
            val patch = channel.synthPatchEncoded?.let {
                runCatching { SynthSongIO.decodePatch(it) }.getOrNull()
            }
            when {
                layered != null -> player.synthNoteOn(layered, midi, velocity)
                patch != null -> player.synthNoteOn(patch, midi, velocity)
                else -> player.liveNoteOn(
                    channel.instrument, midi, velocity, selectedChannelIndex
                )
            }
        } else {
            player.liveNoteOn(channel.instrument, midi, velocity, selectedChannelIndex)
        }
        if (stepInputOn) {
            stepInputKey(midi, velocity)
            return
        }
        if (recordMyKeysActive && !recordCountingIn) {
            // The picked row's instrument is already sounding (above);
            // keep the press for the take. Place: playhead while the
            // music plays, tempo timing while it does not.
            val nowMs = SystemClock.elapsedRealtime()
            recordingNotes.remove(midi)?.let { previous ->
                captureHeldNote(midi, previous, nowMs)
            }
            val targetPattern = project.patterns.getOrNull(recordPatternIndex)
                ?: pattern
            val startStep = if (player.playing) {
                RecordMyKeys.stepAtPlayhead(
                    player.currentStep, targetPattern.lengthSteps
                )
            } else {
                RecordMyKeys.stepAtElapsed(
                    nowMs - recordStartedAtMs, project.bpm,
                    targetPattern.lengthSteps
                )
            }
            recordingNotes[midi] = RecordingNote(
                selectedChannelIndex, startStep, velocity, nowMs
            )
        }
    }

    private fun keysNoteOff(midi: Int) {
        heldKeys.remove(midi)
        if (stepInputOn && heldKeys.isEmpty() && stepInputChordPending &&
            stepInput.advance
        ) {
            stepInputChordPending = false
            stepInput.advanceSelection(pattern)
            selectedChannelIndex = stepInput.channelIndex
                .coerceIn(0, pattern.channels.size - 1)
            refreshStepColors(lastPlayheadColumn)
            setStatus(stepInputStatus())
        }
        if (sustainOn || midiKeysSustain) {
            sustainedNotes.add(midi)
            return
        }
        if (channel.isSynthGridRow) player.synthNoteOff(midi)
        player.liveNoteOff(channel.instrument, midi)
        finishRecordingNote(midi)
    }

    private fun finishRecordingNote(midi: Int) {
        val recorded = recordingNotes.remove(midi) ?: return
        if (!recordMyKeysActive) return
        captureHeldNote(midi, recorded, SystemClock.elapsedRealtime())
        setStatus(
            "${Names.noteName(midi)} kept for the take " +
                "(${capturedKeys.size} so far). Keep playing, or tap Done."
        )
    }


    // =====================================================================
    // Physical MIDI keyboard/controller (USB + Bluetooth)
    // =====================================================================

    private fun midiDeviceName(info: MidiDeviceInfo): String {
        val props = try { info.properties } catch (e: Exception) { null }
        val name = listOf(
            MidiDeviceInfo.PROPERTY_NAME,
            MidiDeviceInfo.PROPERTY_PRODUCT,
            MidiDeviceInfo.PROPERTY_MANUFACTURER
        ).firstNotNullOfOrNull { key ->
            props?.getString(key)?.trim()?.takeIf { it.isNotEmpty() }
        }
        return name ?: "MIDI keyboard"
    }

    private fun midiDeviceKind(info: MidiDeviceInfo): String = when (info.type) {
        MidiDeviceInfo.TYPE_USB -> "USB"
        MidiDeviceInfo.TYPE_BLUETOOTH -> "Bluetooth"
        else -> "MIDI"
    }

    private fun midiButtonText(): String {
        val connected = midiConnectedInfo
        return if (connected != null) {
            "🎹 MIDI Keyboard: Connected — ${midiDeviceName(connected)} ▾"
        } else if (midiAvailableInfos.isNotEmpty()) {
            "🎹 MIDI Keyboard: Found — tap to connect ▾"
        } else {
            "🎹 MIDI Keyboard: None found — tap for help ▾"
        }
    }

    private fun midiKeyboardButton(): Button {
        val button = btn(midiButtonText(), 17f) { showMidiKeyboardDialog() }
        button.minHeight = dp(56)
        button.minimumHeight = dp(56)
        midiButtons.add(button)
        return button
    }

    private fun setMidiStatus(message: String, announce: Boolean = true) {
        midiStatusMessage = message
        midiButtons.removeAll { it.parent == null }
        for (button in midiButtons) button.text = midiButtonText()
        if (midiDialog?.isShowing == true) populateMidiDialog()
        if (announce && ::statusText.isInitialized) setStatus(message)
    }

    private fun startMidiInput() {
        midiManager = try {
            getSystemService(Context.MIDI_SERVICE) as? MidiManager
        } catch (e: Exception) {
            null
        }
        val manager = midiManager
        if (manager == null) {
            midiStatusMessage =
                "This phone does not offer MIDI keyboard support. " +
                    "Everything else works as before."
            return
        }
        val callback = object : MidiManager.DeviceCallback() {
            override fun onDeviceAdded(info: MidiDeviceInfo) {
                handler.post {
                    refreshMidiDevices(autoConnect = midiEnabled)
                    if (midiConnectedInfo == null) {
                        setMidiStatus(
                            "MIDI keyboard found: ${midiDeviceName(info)}. " +
                                if (midiEnabled) "Connecting…" else
                                    "Tap MIDI Keyboard, then Connect."
                        )
                    }
                }
            }
            override fun onDeviceRemoved(info: MidiDeviceInfo) {
                handler.post {
                    if (midiConnectedInfo?.id == info.id) {
                        closeMidiConnection()
                        setMidiStatus(
                            "MIDI keyboard unplugged. Held notes were " +
                                "released; your song is untouched."
                        )
                    }
                    refreshMidiDevices(autoConnect = false)
                }
            }
        }
        midiDeviceCallback = callback
        try {
            manager.registerDeviceCallback(callback, handler)
        } catch (e: Exception) {
            // Hot-plug notices are a bonus; manual Refresh still works.
        }
        refreshMidiDevices(autoConnect = midiEnabled)
    }

    private fun stopMidiInput() {
        try {
            midiDeviceCallback?.let { midiManager?.unregisterDeviceCallback(it) }
        } catch (e: Exception) {
            // Nothing to undo if Android already dropped it.
        }
        midiDeviceCallback = null
        closeMidiConnection()
    }

    private fun refreshMidiDevices(autoConnect: Boolean) {
        val manager = midiManager ?: return
        midiAvailableInfos = try {
            manager.devices.filter { info ->
                info.outputPortCount > 0 &&
                    (info.type == MidiDeviceInfo.TYPE_USB ||
                        info.type == MidiDeviceInfo.TYPE_BLUETOOTH)
            }
        } catch (e: Exception) {
            emptyList()
        }
        if (midiConnectedInfo != null &&
            midiAvailableInfos.none { it.id == midiConnectedInfo?.id }
        ) {
            closeMidiConnection()
        }
        if (autoConnect && midiEnabled && midiConnectedInfo == null) {
            val chosen = midiAvailableInfos.firstOrNull {
                midiDeviceName(it) == midiSelectedDeviceName
            } ?: midiAvailableInfos.firstOrNull()
            if (chosen != null) connectMidiDevice(chosen)
        }
        midiButtons.removeAll { it.parent == null }
        for (button in midiButtons) button.text = midiButtonText()
        if (midiDialog?.isShowing == true) populateMidiDialog()
    }

    private fun connectMidiDevice(info: MidiDeviceInfo) {
        val manager = midiManager ?: run {
            setMidiStatus("This phone does not offer MIDI keyboard support.")
            return
        }
        if (midiConnectedInfo?.id == info.id) {
            setMidiStatus("MIDI keyboard already connected: ${midiDeviceName(info)}.")
            return
        }
        closeMidiConnection()
        midiEnabled = true
        midiSelectedDeviceName = midiDeviceName(info)
        savePreferences()
        setMidiStatus("Connecting to ${midiDeviceName(info)}…")
        try {
            manager.openDevice(info, { device ->
                handler.post {
                    if (device == null) {
                        setMidiStatus(
                            "Could not open ${midiDeviceName(info)}. " +
                                "Unplug/replug it, then tap Refresh."
                        )
                        return@post
                    }
                    try {
                        val ports = mutableListOf<MidiOutputPort>()
                        for (portInfo in info.ports) {
                            if (portInfo.type != MidiDeviceInfo.PortInfo.TYPE_OUTPUT) {
                                continue
                            }
                            val port = device.openOutputPort(portInfo.portNumber)
                                ?: continue
                            val parser = MidiKeyboardParser()
                            port.connect(object : MidiReceiver() {
                                override fun onSend(
                                    msg: ByteArray, offset: Int,
                                    count: Int, timestamp: Long
                                ) {
                                    if (midiInputSuspended) return
                                    val events = try {
                                        parser.feed(msg, offset, count)
                                    } catch (e: Exception) {
                                        emptyList()
                                    }
                                    if (events.isNotEmpty()) {
                                        handler.post {
                                            if (!midiInputSuspended) {
                                                midiRouter.handleAll(events)
                                            }
                                        }
                                    }
                                }
                            })
                            ports.add(port)
                        }
                        if (ports.isEmpty()) {
                            try { device.close() } catch (e: Exception) {}
                            setMidiStatus(
                                "${midiDeviceName(info)} has no MIDI output " +
                                    "port this app can listen to."
                            )
                            return@post
                        }
                        midiDevice = device
                        midiPorts = ports
                        midiConnectedInfo = info
                        setMidiStatus(
                            "MIDI keyboard connected: ${midiDeviceName(info)}. " +
                                "Play it — Keys/Synth switch chooses the sound. " +
                                "Record My Keys / Record Synth records it too."
                        )
                    } catch (e: Exception) {
                        try { device.close() } catch (ignored: Exception) {}
                        setMidiStatus(
                            "MIDI connection failed safely: ${e.message}. " +
                                "Your song is untouched."
                        )
                    }
                }
            }, handler)
        } catch (e: Exception) {
            setMidiStatus(
                "MIDI connection failed safely: ${e.message}. " +
                    "Your song is untouched."
            )
        }
    }

    private fun closeMidiConnection() {
        midiRouter.releaseAll()
        for (port in midiPorts) {
            try { port.close() } catch (e: Exception) {}
        }
        midiPorts.clear()
        try { midiDevice?.close() } catch (e: Exception) {}
        midiDevice = null
        midiConnectedInfo = null
    }

    private fun disconnectMidiByHand() {
        midiEnabled = false
        savePreferences()
        closeMidiConnection()
        setMidiStatus(
            "MIDI keyboard disconnected. It will not reconnect by " +
                "itself until you tap Connect."
        )
    }

    private fun syncMidiTargetFromPanel() {
        midiRouter.setTarget(
            if (panelTarget == PanelTarget.SYNTH) {
                MidiKeyboardTarget.SYNTH
            } else {
                MidiKeyboardTarget.KEYS
            }
        )
    }

    private fun setMidiTarget(target: PanelTarget) {
        panelTarget = target
        panelTargetExplicit = true
        syncMidiTargetFromPanel()
        if (keyboardPanelOpen) {
            panelKeyboard?.releaseAll()
            refreshKeyboardPanel()
            applyKeyboardPanelHeight(animate = false)
        }
        setMidiStatus(
            if (target == PanelTarget.SYNTH) {
                "MIDI keyboard now plays Synth only."
            } else {
                "MIDI keyboard now plays Keys (the chosen row) only."
            }
        )
    }

    private fun setMidiSustain(target: MidiKeyboardTarget, on: Boolean) {
        if (target == MidiKeyboardTarget.KEYS) {
            midiKeysSustain = on
            if (!on && !sustainOn && sustainedNotes.isNotEmpty()) {
                val held = sustainedNotes.toList()
                sustainedNotes.clear()
                for (midi in held) {
                    player.liveNoteOff(channel.instrument, midi)
                    finishRecordingNote(midi)
                }
            }
        } else {
            midiSynthSustain = on
            if (!on && !synthSustainPedal && synthSustainedNotes.isNotEmpty()) {
                val held = synthSustainedNotes.toList()
                synthSustainedNotes.clear()
                for (midi in held) synthNoteOffNow(midi)
            }
        }
    }

    private fun showMidiKeyboardDialog() {
        refreshMidiDevices(autoConnect = false)
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        val scroll = ScrollView(this)
        scroll.addView(column)
        dialog.setContentView(scroll)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.setOnDismissListener {
            if (midiDialog === dialog) {
                midiDialog = null
                midiDialogColumn = null
            }
            midiRouter.cancelLearningMasterVolume()
        }
        midiDialog = dialog
        midiDialogColumn = column
        populateMidiDialog()
        dialog.show()
    }

    private fun populateMidiDialog() {
        val column = midiDialogColumn ?: return
        val dialog = midiDialog ?: return
        column.removeAllViews()
        column.addView(label("🎹 MIDI Keyboard / Controller", 21f, bold = true))
        column.addView(hint(midiStatusMessage))
        column.addView(
            hint(
                "Plug in a USB MIDI keyboard, or pair a Bluetooth MIDI " +
                    "keyboard in Android Bluetooth settings first. " +
                    "Connected keyboards reconnect by themselves unless " +
                    "you tap Disconnect. Keys side plays the chosen row; " +
                    "Synth side plays the synthesizer only. The sustain " +
                    "pedal, pitch bend and mod wheel work on Synth. " +
                    "Record My Keys and Record Synth record MIDI playing."
            )
        )
        column.addView(label("MIDI plays:", 18f, bold = true))
        val keysTargetButton = btn("Keys — chosen row", 18f) {
            setMidiTarget(PanelTarget.KEYS)
        }
        val synthTargetButton = btn("Synth — synthesizer", 18f) {
            setMidiTarget(PanelTarget.SYNTH)
        }
        keysTargetButton.minHeight = dp(60)
        keysTargetButton.minimumHeight = dp(60)
        synthTargetButton.minHeight = dp(60)
        synthTargetButton.minimumHeight = dp(60)
        setButtonActive(keysTargetButton, panelTarget == PanelTarget.KEYS)
        setButtonActive(synthTargetButton, panelTarget == PanelTarget.SYNTH)
        column.addView(row(keysTargetButton, synthTargetButton))
        if (midiAvailableInfos.isEmpty()) {
            column.addView(
                hint(
                    "No MIDI keyboard found yet. Plug it in (a USB " +
                        "adapter may be needed), or pair Bluetooth, then " +
                        "tap Refresh."
                )
            )
        } else {
            for (info in midiAvailableInfos) {
                val connected = midiConnectedInfo?.id == info.id
                val button = btn(
                    if (connected) {
                        "✓ Connected: ${midiDeviceName(info)} " +
                            "(${midiDeviceKind(info)})"
                    } else {
                        "Connect: ${midiDeviceName(info)} " +
                            "(${midiDeviceKind(info)})"
                    },
                    18f
                ) { connectMidiDevice(info) }
                button.minHeight = dp(60)
                button.minimumHeight = dp(60)
                setButtonActive(button, connected)
                column.addView(button)
            }
        }
        val refreshButton = btn("Refresh — look again", 18f) {
            refreshMidiDevices(autoConnect = midiEnabled)
            if (midiAvailableInfos.isEmpty()) {
                setMidiStatus(
                    "Still no MIDI keyboard found. Check the cable or " +
                        "Bluetooth pairing, then Refresh."
                )
            }
        }
        refreshButton.minHeight = dp(60)
        refreshButton.minimumHeight = dp(60)
        column.addView(refreshButton)
        if (midiConnectedInfo != null) {
            val disconnectButton = btn("Disconnect MIDI Keyboard", 18f) {
                disconnectMidiByHand()
            }
            disconnectButton.minHeight = dp(60)
            disconnectButton.minimumHeight = dp(60)
            column.addView(disconnectButton)
        }
        column.addView(label("MIDI Learn — master volume knob", 18f, bold = true))
        column.addView(
            hint(
                when {
                    midiRouter.learningMasterVolume ->
                        "Move the knob or slider you want now. Notes and " +
                            "the sustain pedal will not be learned."
                    midiLearnedCc >= 0 ->
                        "Knob CC $midiLearnedCc controls master volume. " +
                            "Remembered in this app."
                    else ->
                        "No knob learned yet. Tap Learn, then move a knob."
                }
            )
        )
        val learnButton = btn(
            if (midiRouter.learningMasterVolume) {
                "Cancel MIDI Learn"
            } else {
                "MIDI Learn: Master Volume Knob"
            },
            18f
        ) {
            if (midiRouter.learningMasterVolume) {
                midiRouter.cancelLearningMasterVolume()
                setMidiStatus("MIDI Learn cancelled. Nothing changed.")
            } else if (midiConnectedInfo == null) {
                setMidiStatus("Connect a MIDI keyboard first, then MIDI Learn.")
            } else {
                midiRouter.startLearningMasterVolume()
                setMidiStatus("MIDI Learn: move the knob you want for master volume.")
            }
        }
        learnButton.minHeight = dp(60)
        learnButton.minimumHeight = dp(60)
        column.addView(learnButton)
        if (midiLearnedCc >= 0) {
            val clearButton = btn("Clear Learned Knob", 18f) {
                midiRouter.clearLearnedMasterVolume()
                midiLearnedCc = -1
                savePreferences()
                setMidiStatus("Learned master-volume knob cleared.")
            }
            clearButton.minHeight = dp(60)
            clearButton.minimumHeight = dp(60)
            column.addView(clearButton)
        }
        val closeButton = btn("Close", 18f) { dialog.dismiss() }
        closeButton.minHeight = dp(60)
        closeButton.minimumHeight = dp(60)
        column.addView(closeButton)
    }

    // =====================================================================
    // Pop-up keyboard panel: slides up in the layout stack, working screen
    // shrinks and stays visible/usable above it (like the Android typing
    // keyboard). Control strip directly above the keys mirrors the tab bar
    // and every keyboard control, so nothing needs closing the keyboard.
    // =====================================================================

    private fun whiteKeyCountFor(octaves: Double): Int = when (octaves) {
        1.0 -> 7
        2.0 -> 14
        3.0 -> 21
        else -> 11 // 1.5 octaves: about 10-11 wide white keys
    }

    private fun configureKeyboard(keyboard: KeyboardView) {
        keyboard.baseMidi = (keyboardOctave + 1) * 12
        keyboard.whiteKeyCount = whiteKeyCountFor(visibleOctaves)
        keyboard.keyWidthScale = keyWidthScale
        keyboard.showLabels = showKeyLabels
        keyboard.scaleLock = scaleLock
        keyboard.rootPc = rootPc
        keyboard.scaleIntervals = Names.SCALES[scaleIndex].second
        // Channel Keys only: if this is the pop-up and the switch
        // is on Synth, these keys must never sound the channel.
        keyboard.onNoteOn = { midi, velocity ->
            if (keyboard !== panelKeyboard ||
                panelTarget == PanelTarget.KEYS
            ) keysNoteOn(midi, velocity)
        }
        keyboard.onNoteOff = { midi -> keysNoteOff(midi) }
    }

    /**
     * 3.38 Key Height toggle (Bunny): full or 2/3 size synth
     * keys. One remembered setting for the Synth tab and the
     * pop-up synth keys. Held notes stop cleanly first so no
     * note sticks when the keys resize under a finger.
     */
    private fun toggleSynthKeyHeight() {
        synthKeyHeightTwoThirds = !synthKeyHeightTwoThirds
        savePreferences()
        synthKeyboardView?.releaseAll()
        panelKeyboard?.releaseAll()
        setStatus(
            if (synthKeyHeightTwoThirds) {
                "Synth key height: 2/3 — keys are shorter, more " +
                    "room below. Tap Key Height again for Full. " +
                    "Remembered."
            } else {
                "Synth key height: Full — keys are full size. " +
                    "Tap Key Height again for 2/3. Remembered."
            }
        )
        if (keyboardPanelOpen) refreshKeyboardPanel()
        if (currentTab == Tab.SYNTH) refreshContent()
    }

    /** The Key Height button, same words everywhere it sits. */
    private fun synthKeyHeightButton(textSizeSp: Float): Button {
        val button = btn(
            KeyboardLayout.synthKeyHeightToggleLabel(
                synthKeyHeightTwoThirds
            ), textSizeSp
        ) { toggleSynthKeyHeight() }
        setButtonActive(button, synthKeyHeightTwoThirds)
        button.setTypeface(button.typeface, Typeface.BOLD)
        button.setPadding(dp(4), dp(2), dp(4), dp(2))
        button.maxLines = 2
        return button
    }

    /** Configure a keyboard as SYNTH only (own octave/size/labels/scale). */
    private fun configureSynthKeyboard(keyboard: KeyboardView) {
        keyboard.baseMidi = (synthOctave + 1) * 12
        keyboard.whiteKeyCount = synthWhiteKeyCount

        keyboard.keyWidthScale = synthKeyWidthScale
        keyboard.showLabels = synthShowLabels
        keyboard.scaleLock = synthScaleLock
        keyboard.rootPc = synthRootPc
        keyboard.scaleIntervals = Names.SCALES[synthScaleIndex].second
        keyboard.onNoteOn = { midi, velocity ->
            if (keyboard !== panelKeyboard ||
                panelTarget == PanelTarget.SYNTH
            ) synthNoteOn(midi, velocity)
        }
        keyboard.onNoteOff = { midi -> synthNoteOff(midi) }
        keyboard.onAftertouch = { midi, amount -> player.synthAftertouch(midi, amount) }
    }

    /**
     * Pop-up SYNTH keys: a totally separate panel from channel
     * Keys — synth sound, Record Synth, synth octave/size/labels/
     * scale/pedal. No channel, no row picker, no Record My Keys.
     * Guaranteed height like the Keys panel, so it always pops up
     * under the Synth tab (and over the grid while recording).
     */
    private fun refreshSynthKeyboardPanel(landscape: Boolean) {
        fun control(view: View, widthDp: Int = 0): View {
            view.layoutParams = LinearLayout.LayoutParams(
                if (widthDp > 0) dp(widthDp) else ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(56)
            ).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
            return view
        }
        val tabsRow = LinearLayout(this)
        tabsRow.orientation = LinearLayout.HORIZONTAL
        tabsRow.gravity = Gravity.CENTER_VERTICAL
        for (tab in Tab.values()) {
            val tabButton = btn(tab.label, 16f) { showTab(tab) }
            tabButton.minWidth = dp(104); tabButton.minimumWidth = dp(104)
            setButtonActive(tabButton, tab == currentTab)
            panelTabButtons[tab] = tabButton
            tabsRow.addView(control(tabButton))
        }
        val controlsRow = LinearLayout(this)
        controlsRow.orientation = LinearLayout.HORIZONTAL
        controlsRow.gravity = Gravity.CENTER_VERTICAL
        controlsRow.addView(control(btn("Close Synth Keys ▼", 16f) {
            closeKeyboardPanel()
        }))
        val keysSideBtn = btn("Keys", 16f) { openKeyboardPanelFor(PanelTarget.KEYS) }
        setButtonActive(keysSideBtn, false)
        controlsRow.addView(control(keysSideBtn))
        val synthSideBtn = btn("Synth", 16f) { openKeyboardPanelFor(PanelTarget.SYNTH) }
        setButtonActive(synthSideBtn, true)
        controlsRow.addView(control(synthSideBtn))
        // 3.38: same Key Height toggle as the Synth tab; the
        // pop-up keys below follow the same remembered size.
        controlsRow.addView(control(synthKeyHeightButton(16f)))
        controlsRow.addView(control(label("Size:", 16f, bold = true)))
        for ((sizeName, fraction) in listOf(
            "1/3" to 1.0 / 3.0, "1/2" to 0.5, "Full" to 1.0
        )) {
            val sizeButton = btn(sizeName, 16f) {
                synthPanelSizeFraction = fraction
                savePreferences(); refreshKeyboardPanel()
                applyKeyboardPanelHeight(animate = true)
            }
            setButtonActive(
                sizeButton,
                kotlin.math.abs(synthPanelSizeFraction - fraction) < 0.01
            )
            controlsRow.addView(control(sizeButton))
        }
        controlsRow.addView(control(btn("Octave −", 16f) {
            synthOctave = (synthOctave - 1).coerceIn(1, 6)
            savePreferences(); refreshKeyboardPanel()
            if (currentTab == Tab.SYNTH) refreshContent()
        }))
        val octaveLabel = label("Synth Octave $synthOctave", 16f, bold = true)
        octaveLabel.gravity = Gravity.CENTER
        controlsRow.addView(control(octaveLabel))
        controlsRow.addView(control(btn("Octave +", 16f) {
            synthOctave = (synthOctave + 1).coerceIn(1, 6)
            savePreferences(); refreshKeyboardPanel()
            if (currentTab == Tab.SYNTH) refreshContent()
        }))
        val recordBtn = btn(
            if (synthRecording) "■ Stop — Save Synth Song"
            else "● Record My Synth Keys", 16f
        ) {
            if (synthRecording) finishSynthRecord()
            else startSynthRecord(overGrid = currentTab != Tab.SYNTH)
            refreshKeyboardPanel()
        }
        controlsRow.addView(control(recordBtn))
        controlsRow.addView(control(btn(
            if (player.synthSongPlaying) "■ Stop Synth Songs"
            else "▶ Play Synth Songs", 16f
        ) { toggleSynthSongs(); refreshKeyboardPanel() }))
        // Record & Play together in the pop-up strip too: record over
        // grid + vocals, play/record everything, stop vocals only.
        controlsRow.addView(control(btn(
            "● Record Synth Over Grid + Vocals", 16f
        ) {
            if (synthRecording) finishSynthRecord()
            else startSynthRecord(overGrid = true)
            refreshKeyboardPanel()
        }))
        controlsRow.addView(control(btn(
            "▶ Play Everything Together", 16f
        ) { playEverythingTogether(); refreshKeyboardPanel() }))
        controlsRow.addView(control(btn(
            "● Record Everything Together", 16f
        ) {
            if (synthRecording) finishSynthRecord()
            else startSynthRecord(overGrid = true, recordEverything = true)
            refreshKeyboardPanel()
        }))
        controlsRow.addView(control(btn("■ Stop Vocals", 16f) {
            stopAllVocals(); refreshKeyboardPanel()
        }))
        controlsRow.addView(control(btn("Synth Tab", 16f) {
            showTab(Tab.SYNTH)
        }))
        val pedalBtn = btn(
            if (synthSustainPedal) "Pedal: ON" else "Pedal: Off", 16f
        ) {
            toggleSynthSustainPedal()
            refreshKeyboardPanel()
        }
        setButtonActive(pedalBtn, synthSustainPedal)
        controlsRow.addView(control(pedalBtn))
        val labelsBtn = btn(
            if (synthShowLabels) "Labels: ON" else "Labels: Off", 16f
        ) {
            synthShowLabels = !synthShowLabels
            savePreferences(); refreshKeyboardPanel()
            if (currentTab == Tab.SYNTH) refreshContent()
        }
        setButtonActive(labelsBtn, synthShowLabels)
        controlsRow.addView(control(labelsBtn))
        val scaleBtn = btn(
            if (synthScaleLock) "Scale lock: ON" else "Scale lock: Off", 16f
        ) {
            synthScaleLock = !synthScaleLock
            savePreferences(); refreshKeyboardPanel()
            if (currentTab == Tab.SYNTH) refreshContent()
        }
        setButtonActive(scaleBtn, synthScaleLock)
        controlsRow.addView(control(scaleBtn))
        controlsRow.addView(control(btn(
            "Root: ${Names.ROOT_NAMES[synthRootPc]} ▾", 16f
        ) {
            showChoice("Synth scale root", Names.ROOT_NAMES) { index ->
                synthRootPc = index
                savePreferences(); refreshKeyboardPanel()
                if (currentTab == Tab.SYNTH) refreshContent()
            }
        }))
        controlsRow.addView(control(btn(
            "Scale: ${Names.SCALES[synthScaleIndex].first} ▾", 16f
        ) {
            showChoice(
                "Synth scale", Names.SCALES.map { it.first }
            ) { index ->
                synthScaleIndex = index
                savePreferences(); refreshKeyboardPanel()
                if (currentTab == Tab.SYNTH) refreshContent()
            }
        }))

        if (landscape) {
            val stripRow = LinearLayout(this)
            stripRow.orientation = LinearLayout.HORIZONTAL
            stripRow.gravity = Gravity.CENTER_VERTICAL
            stripRow.addView(tabsRow)
            stripRow.addView(control(label("|", 18f, bold = true)))
            stripRow.addView(controlsRow)
            val stripScroll = HorizontalScrollView(this)
            stripScroll.isHorizontalScrollBarEnabled = false
            stripScroll.addView(stripRow)
            keyboardPanel.addView(
                stripScroll,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        } else {
            val tabsScroll = HorizontalScrollView(this)
            tabsScroll.isHorizontalScrollBarEnabled = false
            tabsScroll.addView(tabsRow)
            keyboardPanel.addView(
                tabsScroll,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            val controlsScroll = HorizontalScrollView(this)
            controlsScroll.isHorizontalScrollBarEnabled = false
            controlsScroll.addView(controlsRow)
            keyboardPanel.addView(
                controlsScroll,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        val nameRow = LinearLayout(this)
        nameRow.orientation = LinearLayout.HORIZONTAL
        nameRow.gravity = Gravity.CENTER_VERTICAL
        nameRow.addView(label(
            "Synth: " + if (synthLayersOn) synthLayered.name else synthPatch.name +
                " — synth keys only, channel Keys are separate",
            16f, bold = true
        ))
        keyboardPanel.addView(
            nameRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val keyboard = KeyboardView(this)
        configureSynthKeyboard(keyboard)
        keyboard.minimumHeight = dp(
            KeyboardLayout.synthKeyHeightToggleDp(
                KeyboardLayout.PANEL_KEYBOARD_MIN_DP,
                synthKeyHeightTwoThirds
            )
        )
        panelKeyboard = keyboard
        // 3.38 Key Height 2/3 in the pop-up too: spacer weight
        // 0.25 above + keys 1 + spacer 0.25 below gives the
        // keys exactly 2/3 of the room, centred. Full = no
        // spacers, keys fill the panel exactly as before.
        if (synthKeyHeightTwoThirds) {
            keyboardPanel.addView(
                View(this),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0,
                    KeyboardLayout.SYNTH_POPUP_SPACER_WEIGHT
                )
            )
        }
        keyboardPanel.addView(
            keyboard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0,
                KeyboardLayout.SYNTH_POPUP_KEY_WEIGHT
            )
        )
        if (synthKeyHeightTwoThirds) {
            keyboardPanel.addView(
                View(this),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0,
                    KeyboardLayout.SYNTH_POPUP_SPACER_WEIGHT
                )
            )
        }
        updateTransport()
    }

    private fun toggleSustain() {
        sustainOn = !sustainOn
        if (!sustainOn && !midiKeysSustain) {
            for (midi in sustainedNotes) {
                player.liveNoteOff(channel.instrument, midi)
                finishRecordingNote(midi)
            }
            sustainedNotes.clear()
        }
        savePreferences()
        setStatus(
            if (sustainOn) "Sustain on: notes keep ringing after you lift your finger."
            else "Sustain off: notes stop when you lift your finger."
        )
    }

    private fun toggleKeyboardPanel() {
        if (keyboardPanelOpen) closeKeyboardPanel() else openKeyboardPanel()
    }

    /** Open the pop-up on an explicit side: Keys or Synth, never both. */
    private fun openKeyboardPanelFor(target: PanelTarget) {
        panelTarget = target
        panelTargetExplicit = true
        syncMidiTargetFromPanel()
        panelKeyboard?.releaseAll()
        if (keyboardPanelOpen) {
            refreshKeyboardPanel()
            applyKeyboardPanelHeight(animate = false)
            keyboardPanel.visibility = View.VISIBLE
            updateTransport()
        } else {
            openKeyboardPanel()
        }
        setStatus(
            if (target == PanelTarget.SYNTH) {
                "Synth keys up — these play the synthesizer only. " +
                    "Tap Keys in the strip for the channel keys."
            } else {
                "Keys up — these play the chosen channel only. " +
                    "Tap Synth in the strip for the synthesizer."
            }
        )
    }

    private fun openKeyboardPanel() {
        if (!::keyboardPanel.isInitialized) return
        // The pop-up opens on the side she is on: Synth tab or a
        // synth take = synth keys; everywhere else = channel Keys.
        // An explicit Keys/Synth button choice always wins.
        if (!panelTargetExplicit) {
            panelTarget = if (KeyboardSeparation.opensAsSynth(currentTab == Tab.SYNTH, synthRecording)) {
                PanelTarget.SYNTH
            } else PanelTarget.KEYS
        }
        panelTargetExplicit = false
        syncMidiTargetFromPanel()
        keyboardPanelOpen = true
        // Give the working screen room: BPM row and status row hide while
        // the keyboard is up (BPM is in the control strip).
        bpmRowView.visibility = View.GONE
        statusRowView.visibility = View.GONE
        refreshKeyboardPanel()
        // Height is set synchronously, right now — never 0-then-post,
        // which could leave the keys collapsed if the post was lost.
        applyKeyboardPanelHeight(animate = false)
        keyboardPanel.visibility = View.VISIBLE
        keyboardPanel.requestLayout()
        updateTransport()
    }

    private fun closeKeyboardPanel() {
        if (!::keyboardPanel.isInitialized) return
        keyboardPanelOpen = false
        panelKeyboard?.releaseAll()
        // Restore exactly the chrome this tab/rotation should
        // have (Synth keeps menu/BPM hidden, landscape keeps
        // status hidden) instead of forcing everything visible.
        applyDjChrome()
        val startHeight = keyboardPanel.height
        if (startHeight <= 0) {
            keyboardPanel.visibility = View.GONE
        } else {
            val animator = ValueAnimator.ofInt(startHeight, 0)
            animator.duration = 200
            animator.addUpdateListener { animation ->
                keyboardPanel.layoutParams.height = animation.animatedValue as Int
                keyboardPanel.requestLayout()
            }
            animator.addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!keyboardPanelOpen) keyboardPanel.visibility = View.GONE
                }
            })
            animator.start()
        }
        updateTransport()
        setStatus("Keyboard closed.")
    }

    /**
     * Panel height: 1/3 or 1/2 of the screen (control strip included), or
     * Full (working screen hidden, transport and tab bar still visible).
     * Always at least header + 180dp, so the keys keep at least 160dp.
     * The working screen above shrinks to fit.
     */
    private fun applyKeyboardPanelHeight(animate: Boolean) {
        if (!::keyboardPanel.isInitialized || !keyboardPanelOpen) return
        val rootHeight = (keyboardPanel.parent as? View)?.height
            ?.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val density = resources.displayMetrics.density
        val rootHeightDp = (rootHeight / density).toInt()
        val target = dp(
            KeyboardLayout.panelHeightDp(rootHeightDp, if (panelTarget == PanelTarget.SYNTH) synthPanelSizeFraction else keyboardSizeFraction, landscape)
        )
        if (!animate) {
            keyboardPanel.layoutParams.height = target
            keyboardPanel.requestLayout()
            return
        }
        val animator = ValueAnimator.ofInt(keyboardPanel.height, target)
        animator.duration = 220
        animator.addUpdateListener { animation ->
            keyboardPanel.layoutParams.height = animation.animatedValue as Int
            keyboardPanel.requestLayout()
        }
        animator.start()
    }

    /** Rebuild the control strip + keys from current state (panel stays up). */
    private fun refreshKeyboardPanel() {
        if (!::keyboardPanel.isInitialized) return
        val savedPanelScroll = captureScrollPositions(keyboardPanel)
        panelKeyboard?.releaseAll()
        keyboardPanel.removeAllViews()
        panelTabButtons.clear()
        panelRowChips.clear()
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (panelTarget == PanelTarget.SYNTH) {
            refreshSynthKeyboardPanel(landscape)
            return
        }

        fun control(view: View, widthDp: Int = 0): View {
            view.layoutParams = LinearLayout.LayoutParams(
                if (widthDp > 0) dp(widthDp) else ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(56)
            ).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
            return view
        }

        // Tab strip: same tabs, same order, same labels as the top tab bar.
        val tabsRow = LinearLayout(this)
        tabsRow.orientation = LinearLayout.HORIZONTAL
        tabsRow.gravity = Gravity.CENTER_VERTICAL
        for (tab in Tab.values()) {
            val tabButton = btn(tab.label, 16f) { showTab(tab) }
            tabButton.minWidth = dp(104)
            tabButton.minimumWidth = dp(104)
            setButtonActive(tabButton, tab == currentTab)
            panelTabButtons[tab] = tabButton
            tabsRow.addView(control(tabButton))
        }

        // Control strip: everything reachable without closing the keyboard.
        val controlsRow = LinearLayout(this)
        controlsRow.orientation = LinearLayout.HORIZONTAL
        controlsRow.gravity = Gravity.CENTER_VERTICAL

        val closeButton = btn("Close Keys ▼", 16f) { closeKeyboardPanel() }
        val closeControl = control(closeButton)
        val playBtn = btn(if (player.playing) "Stop" else "Play", 17f) { togglePlay() }
        panelPlayButton = playBtn
        val playControl = control(playBtn)
        val recordBtn = btn(recordMyKeysButtonText(), 16f) {
            onRecordMyKeysButton()
        }
        if (recordMyKeysActive) {
            styleButton(recordBtn, CryptColors.RED, CryptColors.RED)
        } else {
            styleButton(recordBtn, CryptColors.RED_DARK, CryptColors.RED)
        }
        panelRecordButton = recordBtn
        val recordControl = control(recordBtn)
        val bpmBtn = btn("${project.bpm.roundToInt()} BPM", 16f) {
            showTextInput(
                "Tempo in BPM (40 to 240)", project.bpm.roundToInt().toString(), true
            ) { text ->
                val value = text.toIntOrNull()
                if (value != null) {
                    project.bpm = value.coerceIn(40, 240).toDouble()
                    updateTransport()
                    scheduleAutosave()
                    refreshKeyboardPanel()
                }
            }
        }
        val bpmControl = control(bpmBtn)
        val channelBtn = btn("Channel: ${channelLabel(selectedChannelIndex)} ▾", 16f) {
            showChannelChoice()
        }
        val channelControl = control(channelBtn)
        val soundBtn = btn("Sound ▾", 16f) {
            showInstrumentChoice(selectedChannelIndex)
        }
        val soundControl = control(soundBtn)
        val shapeBtn = btn("Shape", 16f) { showShapeSound(selectedChannelIndex) }
        val shapeControl = control(shapeBtn)
        val octaveDown = btn("Octave −", 16f) {
            keyboardOctave = (keyboardOctave - 1).coerceIn(1, 6)
            savePreferences()
            refreshKeyboardPanel()
            if (currentTab == Tab.KEYS) refreshContent()
        }
        val octaveDownControl = control(octaveDown)
        val octaveLabel = label("Octave $keyboardOctave", 16f, bold = true)
        octaveLabel.gravity = Gravity.CENTER
        val octaveLabelControl = control(octaveLabel)
        val octaveUp = btn("Octave +", 16f) {
            keyboardOctave = (keyboardOctave + 1).coerceIn(1, 6)
            savePreferences()
            refreshKeyboardPanel()
            if (currentTab == Tab.KEYS) refreshContent()
        }
        val octaveUpControl = control(octaveUp)

        val sizeLabel = label("Size:", 16f, bold = true)
        val sizeLabelControl = control(sizeLabel)
        val sizes = listOf(
            "1/3" to 1.0 / 3.0,
            "1/2" to 0.5,
            "Full" to 1.0
        )
        val sizeControls = mutableListOf<View>()
        for ((sizeName, fraction) in sizes) {
            val sizeButton = btn(sizeName, 16f) {
                keyboardSizeFraction = fraction
                savePreferences()
                refreshKeyboardPanel()
                applyKeyboardPanelHeight(animate = true)
            }
            setButtonActive(
                sizeButton,
                kotlin.math.abs(keyboardSizeFraction - fraction) < 0.01
            )
            sizeControls.add(control(sizeButton))
        }

        val keysCountBtn = btn("Keys: $visibleOctaves octaves ▾", 16f) {
            showChoice(
                "How many keys fit on screen? (fewer = wider keys)",
                listOf(
                    "1 octave — widest keys",
                    "1.5 octaves — wide keys",
                    "2 octaves — more keys, narrower",
                    "3 octaves — most keys, narrowest"
                )
            ) { index ->
                visibleOctaves = listOf(1.0, 1.5, 2.0, 3.0)[index]
                savePreferences()
                refreshKeyboardPanel()
                if (currentTab == Tab.KEYS) refreshContent()
            }
        }
        val keysCountControl = control(keysCountBtn)

        val keyWidthSlider = sliderRow(
            "Key width",
            (keyWidthScale * 100).roundToInt(),
            { "$it%" }
        ) { percent ->
            keyWidthScale = (percent / 100f).coerceIn(0.6f, 1.8f)
            panelKeyboard?.keyWidthScale = keyWidthScale
            panelKeyboard?.invalidate()
            keyboardView?.keyWidthScale = keyWidthScale
            keyboardView?.invalidate()
            savePreferences()
        }
        val keyWidthControl = control(keyWidthSlider, widthDp = 330)

        val scaleLockBtn = btn(
            if (scaleLock) "Scale lock: ON" else "Scale lock: Off", 16f
        ) {
            scaleLock = !scaleLock
            savePreferences()
            refreshKeyboardPanel()
            if (currentTab == Tab.KEYS || currentTab == Tab.PIANO) refreshContent()
        }
        setButtonActive(scaleLockBtn, scaleLock)
        val scaleLockControl = control(scaleLockBtn)
        val rootBtn = btn("Root: ${Names.ROOT_NAMES[rootPc]} ▾", 16f) { showRootChoice() }
        val rootControl = control(rootBtn)
        val scaleBtn = btn("Scale: ${Names.SCALES[scaleIndex].first} ▾", 16f) {
            showScaleChoice()
        }
        val scaleControl = control(scaleBtn)
        val sustainBtn = btn(
            if (sustainOn) "Sustain: ON" else "Sustain: Off", 16f
        ) {
            toggleSustain()
            refreshKeyboardPanel()
        }
        setButtonActive(sustainBtn, sustainOn)
        val sustainControl = control(sustainBtn)
        val labelsBtn = btn(
            if (showKeyLabels) "Labels: ON" else "Labels: Off", 16f
        ) {
            showKeyLabels = !showKeyLabels
            savePreferences()
            refreshKeyboardPanel()
            if (currentTab == Tab.KEYS) refreshContent()
        }
        setButtonActive(labelsBtn, showKeyLabels)
        val labelsControl = control(labelsBtn)

        // Order matters: Close, Size (1/3, 1/2, Full), Octave, Keys count
        // and Key width come FIRST, always visible without scrolling the
        // strip sideways. The rest follows.
        controlsRow.addView(closeControl)
        // Explicit side switch: Keys (this side, lit) | Synth.
        val keysSideBtn = btn("Keys", 16f) { openKeyboardPanelFor(PanelTarget.KEYS) }
        setButtonActive(keysSideBtn, true)
        controlsRow.addView(control(keysSideBtn))
        val synthSideBtn = btn("Synth", 16f) { openKeyboardPanelFor(PanelTarget.SYNTH) }
        setButtonActive(synthSideBtn, false)
        controlsRow.addView(control(synthSideBtn))
        controlsRow.addView(sizeLabelControl)
        for (sizeControl in sizeControls) controlsRow.addView(sizeControl)
        controlsRow.addView(octaveDownControl)
        controlsRow.addView(octaveLabelControl)
        controlsRow.addView(octaveUpControl)
        controlsRow.addView(keysCountControl)
        controlsRow.addView(keyWidthControl)
        controlsRow.addView(recordControl)
        if (recordMyKeysActive && !recordCountingIn) {
            controlsRow.addView(control(btn("Cancel take", 16f) {
                cancelRecordMyKeys()
            }))
        }
        controlsRow.addView(control(btn(
            "Count-in: ${if (recordCountIn) "On" else "Off"}", 16f
        ) {
            recordCountIn = !recordCountIn
            savePreferences()
            refreshRecordSurfaces()
        }))
        controlsRow.addView(control(btn("Tidy: ${tidyTimingName()} ▾", 16f) {
            showTidyTimingChoice()
        }))
        controlsRow.addView(control(btn("${recordMode.displayName} ▾", 16f) {
            showRecordModeChoice()
        }))
        if (lastTake != null && !recordMyKeysActive) {
            controlsRow.addView(control(btn("Undo Last Take", 16f) {
                undoLastTake()
            }))
        }
        controlsRow.addView(playControl)
        val stopVocalsBtn = btn("■ Stop Vocals", 16f) { stopAllVocals() }
        stopVocalsBtn.setTypeface(stopVocalsBtn.typeface, Typeface.BOLD)
        stopVocalsButtons.add(stopVocalsBtn)
        controlsRow.addView(control(stopVocalsBtn))
        controlsRow.addView(bpmControl)
        controlsRow.addView(channelControl)
        controlsRow.addView(soundControl)
        controlsRow.addView(shapeControl)
        controlsRow.addView(scaleLockControl)
        controlsRow.addView(rootControl)
        controlsRow.addView(scaleControl)
        controlsRow.addView(sustainControl)
        controlsRow.addView(labelsControl)

        if (landscape) {
            // One strip row in landscape, so keys and working screen keep
            // their height: tabs first, then controls, all scrollable.
            val stripRow = LinearLayout(this)
            stripRow.orientation = LinearLayout.HORIZONTAL
            stripRow.gravity = Gravity.CENTER_VERTICAL
            stripRow.addView(tabsRow)
            val divider = label("|", 18f, bold = true)
            stripRow.addView(control(divider))
            stripRow.addView(controlsRow)
            val stripScroll = HorizontalScrollView(this)
            stripScroll.isHorizontalScrollBarEnabled = false
            stripScroll.addView(stripRow)
            keyboardPanel.addView(
                stripScroll,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        } else {
            val tabsScroll = HorizontalScrollView(this)
            tabsScroll.isHorizontalScrollBarEnabled = false
            tabsScroll.addView(tabsRow)
            keyboardPanel.addView(
                tabsScroll,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            val controlsScroll = HorizontalScrollView(this)
            controlsScroll.isHorizontalScrollBarEnabled = false
            controlsScroll.addView(controlsRow)
            keyboardPanel.addView(
                controlsScroll,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        // Row picker right above the keys: picked row lit up, tapping a
        // row plays its instrument. Record My Keys is in the strip.
        val pickerRow = LinearLayout(this)
        pickerRow.orientation = LinearLayout.HORIZONTAL
        pickerRow.gravity = Gravity.CENTER_VERTICAL
        pickerRow.addView(label("Row:", 16f, bold = true))
        pickerRow.addView(
            buildRowPicker(panel = true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        keyboardPanel.addView(
            pickerRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val keyboard = KeyboardView(this)
        configureKeyboard(keyboard)
        keyboard.minimumHeight = dp(KeyboardLayout.PANEL_KEYBOARD_MIN_DP)
        panelKeyboard = keyboard
        keyboardPanel.addView(
            keyboard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        restoreScrollPositions(keyboardPanel, savedPanelScroll)
        updateTransport()
    }

    // =====================================================================
    // Piano Roll tab
    // =====================================================================

    private fun buildPianoTab(): View {
        val currentPattern = pattern
        val pageCount = maxOf(1, (GridLength.columnsShown(currentPattern.lengthSteps) + pianoVisibleSteps - 1) / pianoVisibleSteps)
        pianoPage = pianoPage.coerceIn(0, pageCount - 1)

        val channelButton = btn("Channel: ${channelLabel(selectedChannelIndex)} ▾", 17f) {
            showChannelChoice()
        }
        val soundButton = btn("Sound ▾", 17f) { showInstrumentChoice(selectedChannelIndex) }
        val rootButton = btn("Root: ${Names.ROOT_NAMES[rootPc]} ▾", 17f) { showRootChoice() }
        val scaleButton = btn("Scale: ${Names.SCALES[scaleIndex].first} ▾", 17f) {
            showScaleChoice()
        }

        val pageDown = btn("◀ Steps", 17f) {
            if (pianoPage > 0) {
                pianoPage--
                refreshContent()
            }
        }
        val pageLabel = label(
            "Steps ${pianoPage * pianoVisibleSteps + 1}–" +
                "${minOf(GridLength.columnsShown(currentPattern.lengthSteps), (pianoPage + 1) * pianoVisibleSteps)}",
            17f, bold = true
        )
        pageLabel.gravity = Gravity.CENTER
        val pageUp = btn("Steps ▶", 17f) {
            if (pianoPage < pageCount - 1) {
                pianoPage++
                refreshContent()
            }
        }
        val zoomButton = btn("Show: $pianoVisibleSteps steps ▾", 17f) {
            showChoice(
                "How many steps fit across the piano roll?",
                listOf("16 steps — biggest squares", "32 steps", "64 steps — whole long pattern")
            ) { index ->
                pianoVisibleSteps = listOf(16, 32, 64)[index]
                refreshContent()
            }
        }

        val higherButton = btn("Higher notes ▲", 17f) {
            pianoTopMidi = (pianoTopMidi + 12).coerceAtMost(119)
            refreshContent()
        }
        val lowerButton = btn("Lower notes ▼", 17f) {
            pianoTopMidi = (pianoTopMidi - 12).coerceAtLeast(35)
            refreshContent()
        }
        val noteLengthButton = btn("New note length: ${pianoNoteLength.roundToInt()} ▾", 17f) {
            showChoice(
                "How long is a new note? (in steps; 16 steps = 1 bar)",
                listOf("1 step", "2 steps", "4 steps", "8 steps", "16 steps (1 bar)")
            ) { index ->
                pianoNoteLength = listOf(1.0, 2.0, 4.0, 8.0, 16.0)[index]
                refreshContent()
            }
        }
        val clearChannelButton = btn("Clear Channel", 17f) {
            showConfirm(
                "Clear channel?",
                "Take every note out of the ${Names.instrument(channel.instrument)} " +
                    "channel in \"${currentPattern.name}\"?",
                "Yes, clear it"
            ) {
                channel.notes.clear()
                refreshContent()
                setStatus("${Names.instrument(channel.instrument)} channel cleared in this pattern.")
            }
        }

        val roll = PianoRollView(this)
        roll.pattern = currentPattern
        roll.channel = channel
        roll.startStep = pianoPage * pianoVisibleSteps
        roll.visibleSteps = pianoVisibleSteps
        roll.fullSteps = GridLength.columnsShown(currentPattern.lengthSteps)
        roll.topMidi = pianoTopMidi
        roll.rootPc = rootPc
        roll.scaleIntervals = Names.SCALES[scaleIndex].second
        roll.newNoteLength = pianoNoteLength
        roll.onChanged = {
            scheduleAutosave()
            setStatus(
                "${channelLabel(selectedChannelIndex)} in \"${currentPattern.name}\": " +
                    "${channel.notes.size} notes."
            )
        }
        roll.noteColor = CryptColors.channelColor(selectedChannelIndex)
        roll.onEditNote = { note -> showBlockAdjust(selectedChannelIndex, note) }
        roll.onPreviewNote = { midi ->
            if (!player.playing) {
                previewNote(channel.instrument, midi, selectedChannelIndex)
            }
        }
        pianoView = roll

        return scrollColumn(
            stretchRow(
                channelButton, soundButton,
                btn("Shape Sound", 17f) { showShapeSound(selectedChannelIndex) }
            ),
            row(rootButton, scaleButton),
            row(pageDown, pageLabel, pageUp, zoomButton),
            row(lowerButton, higherButton, noteLengthButton, clearChannelButton),
            row(
                btn(
                    if (stepInputOn) "Step Input: ON (${stepInput.mode.displayName}) ▾"
                    else "Step Input — keys fill blocks", 17f
                ) {
                    if (stepInputOn) showStepInputMenu() else toggleStepInput()
                },
                btn("Layers / Takes ▾", 17f) { showLayersDialog() }
            ),
            hint(
                "Tap an empty square to add a note. Tap a note to delete it. " +
                    "HOLD a note to adjust that note only (★ = adjusted). " +
                    "Drag a note to move it. Purple rows are in " +
                    "${Names.ROOT_NAMES[rootPc]} ${Names.SCALES[scaleIndex].first}; " +
                    "the red-tinted row is the root note. Tap a note name on the left to hear it."
            ),
            roll.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(540)
                )
            }
        )
    }

    // =====================================================================
    // Song tab: playlist of pattern blocks + vocal row
    // =====================================================================

    private fun buildSongTab(): View {
        val playSongButton = btn("Play Song", 18f) {
            modeSong = true
            player.play(true, currentPatternIndex)
            updateTransport()
            setStatus("Playing the whole song from bar 1.")
        }
        val playPatternButton = btn("Play Pattern", 18f) {
            modeSong = false
            player.play(false, currentPatternIndex)
            updateTransport()
            setStatus("Playing pattern \"${pattern.name}\" over and over.")
        }
        val songStopVocals = bigStopVocalsButton()
        val clearSongButton = btn("Clear Song", 17f) {
            showConfirm(
                "Clear song?",
                "Take every pattern block out of the song? Patterns and vocals stay saved.",
                "Yes, clear it"
            ) {
                autosave(forceUndoSnapshot = true)
                project.blocks.clear()
                autosave()
                refreshContent()
                setStatus("Song cleared. Tap squares to place patterns again. Undo brings it back.")
            }
        }
        val addPatternButton = btn("Add Pattern", 17f) {
            player.withAudioLock {
                project.patterns.add(
                    ProjectFactory.emptyPattern("Pattern ${project.patterns.size + 1}")
                )
            }
            refreshContent()
            setStatus(
                "New pattern added — 32 steps (2 bars). " +
                    "Tap its name to edit it; it covers 2 bars here."
            )
        }

        val grid = LinearLayout(this)
        grid.orientation = LinearLayout.VERTICAL

        val headerRow = LinearLayout(this)
        headerRow.orientation = LinearLayout.HORIZONTAL
        headerRow.gravity = Gravity.CENTER_VERTICAL
        headerRow.addView(
            label("Pattern \\ Bar", 16f, bold = true),
            LinearLayout.LayoutParams(dp(190), dp(44))
        )
        for (bar in 0 until SONG_BARS) {
            val barLabel = label((bar + 1).toString(), 15f)
            barLabel.gravity = Gravity.CENTER
            if (bar % 4 == 0) barLabel.setTextColor(CryptColors.PURPLE_BRIGHT)
            headerRow.addView(barLabel, LinearLayout.LayoutParams(dp(56), dp(44)))
        }
        grid.addView(headerRow)

        val allRows = mutableListOf<List<Button>>()
        for ((patternIndex, eachPattern) in project.patterns.withIndex()) {
            val gridRow = LinearLayout(this)
            gridRow.orientation = LinearLayout.HORIZONTAL
            gridRow.gravity = Gravity.CENTER_VERTICAL
            val nameButton = btn("${patternIndex + 1}. ${eachPattern.name}", 16f) {
                selectPattern(patternIndex)
                showTab(Tab.PATTERN)
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            if (patternIndex == currentPatternIndex) setButtonActive(nameButton, true)
            gridRow.addView(
                nameButton,
                LinearLayout.LayoutParams(dp(186), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val cells = mutableListOf<Button>()
            for (bar in 0 until SONG_BARS) {
                val cell = btn("", 17f) { toggleSongBlock(patternIndex, bar) }
                cells.add(cell)
                gridRow.addView(
                    cell,
                    LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )
            }
            allRows.add(cells)
            grid.addView(gridRow)
        }
        songCellButtons = allRows

        // Vocal row.
        val vocalRow = LinearLayout(this)
        vocalRow.orientation = LinearLayout.HORIZONTAL
        vocalRow.gravity = Gravity.CENTER_VERTICAL
        val vocalNameButton = btn("Vocals", 16f) { showTab(Tab.VOCAL) }
        vocalNameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        styleButton(vocalNameButton, CryptColors.RED_DARK, CryptColors.RED)
        vocalRow.addView(
            vocalNameButton,
            LinearLayout.LayoutParams(dp(186), dp(56)).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
        )
        val vocalCells = mutableListOf<Button>()
        for (bar in 0 until SONG_BARS) {
            val cell = btn("", 17f) { tapVocalBar(bar) }
            vocalCells.add(cell)
            vocalRow.addView(
                cell,
                LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
        }
        songVocalButtons = vocalCells
        grid.addView(vocalRow)

        // Imported audio clips row.
        val audioRow = LinearLayout(this)
        audioRow.orientation = LinearLayout.HORIZONTAL
        audioRow.gravity = Gravity.CENTER_VERTICAL
        val audioNameButton = btn("Audio Clips", 16f) { showLoadFromMenu() }
        audioNameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        styleButton(audioNameButton, CryptColors.PANEL, CryptColors.MAGENTA)
        audioRow.addView(
            audioNameButton,
            LinearLayout.LayoutParams(dp(186), dp(56)).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            }
        )
        val audioCells = mutableListOf<Button>()
        for (bar in 0 until SONG_BARS) {
            val clipsHere = project.audioClips.filter { it.startBar == bar }
            val cell = btn(if (clipsHere.isEmpty()) "" else "A", 17f) {
                tapAudioBar(bar)
            }
            if (clipsHere.isNotEmpty()) {
                styleButton(cell, CryptColors.MAGENTA, CryptColors.PURPLE_BRIGHT)
            }
            audioCells.add(cell)
            audioRow.addView(
                cell,
                LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
        }
        grid.addView(audioRow)

        val gridScroll = HorizontalScrollView(this)
        gridScroll.addView(grid)

        val songBars = try {
            project.songLengthBars()
        } catch (e: Exception) {
            0
        }

        val songViews = mutableListOf<View>(
            row(playSongButton, playPatternButton),
            songStopVocals,
            row(addPatternButton, clearSongButton),
            hint(
                "Tap a square to place that pattern at that bar; tap again to take it out. " +
                    "Long patterns cover more than one bar. Tap a pattern name to edit it. " +
                    "Tap the Vocals row to move your vocal clip to that bar. " +
                    "The Audio Clips row holds sounds loaded from other places. " +
                    "Song length now: $songBars bars. Scroll sideways for more bars."
            ),
            gridScroll
        )
        if (project.audioClips.isNotEmpty()) {
            songViews.add(label("Loaded audio clips", 18f, bold = true))
            for (clip in project.audioClips.toList()) {
                val clipButton = btn(
                    "${clip.displayName} — bar ${clip.startBar + 1}, " +
                        "${"%.1f".format(clip.durationSec)}s" +
                        (if (clip.loopCount > 1) ", loops ${clip.loopCount}x" else "") +
                        " · Edit ▾",
                    17f
                ) { showClipEditor(clip) }
                clipButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                songViews.add(clipButton)
            }
        }
        val loadAudioButton = btn("Load Audio / MIDI / ZIP From Other Places ▾", 17f) {
            showLoadFromMenu()
        }
        songViews.add(loadAudioButton)
        val view = scrollColumn(*songViews.toTypedArray())
        refreshSongCells(-1)
        return view
    }

    private fun toggleSongBlock(patternIndex: Int, bar: Int) {
        val startingHere = project.blocks.firstOrNull {
            it.patternIndex == patternIndex && it.startBar == bar
        }
        if (startingHere != null) {
            project.blocks.remove(startingHere)
            setStatus(
                "\"${project.patterns[patternIndex].name}\" taken out at bar ${bar + 1}."
            )
        } else {
            val covering = project.blocks.firstOrNull { block ->
                if (block.patternIndex != patternIndex) {
                    false
                } else {
                    val span = maxOf(
                        1,
                        (project.patterns[patternIndex].lengthSteps + 15) / 16
                    )
                    bar in block.startBar until block.startBar + span
                }
            }
            if (covering != null) {
                project.blocks.remove(covering)
                setStatus(
                    "\"${project.patterns[patternIndex].name}\" taken out at bar " +
                        "${covering.startBar + 1}."
                )
            } else {
                project.blocks.add(Block(patternIndex, bar))
                setStatus(
                    "\"${project.patterns[patternIndex].name}\" placed at bar ${bar + 1}."
                )
            }
        }
        refreshSongCells(lastSongBar)
        scheduleAutosave()
    }

    private fun tapVocalBar(bar: Int) {
        val clips = project.vocalClips
        when {
            clips.isEmpty() -> {
                showChoice(
                    "No vocal in the song yet",
                    listOf("Go to the Vocal tab to record one")
                ) { showTab(Tab.VOCAL) }
            }
            clips.size == 1 -> {
                clips[0].startBar = bar
                refreshSongCells(lastSongBar)
                setStatus("Vocal moved to bar ${bar + 1}.")
                scheduleAutosave()
            }
            else -> {
                showChoice(
                    "Move which vocal to bar ${bar + 1}?",
                    clips.map { clip ->
                        "${clip.fileName} (bar ${clip.startBar + 1}, " +
                            "${Names.vocalPreset(clip.preset)})"
                    }
                ) { index ->
                    clips[index].startBar = bar
                    refreshSongCells(lastSongBar)
                    setStatus("Vocal moved to bar ${bar + 1}.")
                scheduleAutosave()
                }
            }
        }
    }

    private fun tapAudioBar(bar: Int) {
        val here = project.audioClips.filter { it.startBar == bar }
        when {
            here.size == 1 -> showClipEditor(here[0])
            here.size > 1 -> showChoice(
                "Edit which clip at bar ${bar + 1}?",
                here.map { it.displayName }
            ) { index -> showClipEditor(here[index]) }
            project.audioClips.isEmpty() -> showChoice(
                "No loaded audio clips yet",
                listOf("Load audio from other places")
            ) { showLoadFromMenu() }
            else -> showChoice(
                "Move which clip to bar ${bar + 1}?",
                project.audioClips.map {
                    "${it.displayName} (bar ${it.startBar + 1})"
                }
            ) { index ->
                project.audioClips[index].startBar = bar
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "\"" + project.audioClips[index].displayName + "\" moved to bar ${bar + 1}."
                )
            }
        }
    }

    private fun refreshSongCells(playheadBar: Int) {
        for ((patternIndex, cells) in songCellButtons.withIndex()) {
            val eachPattern = project.patterns.getOrNull(patternIndex) ?: continue
            val span = maxOf(1, (eachPattern.lengthSteps + 15) / 16)
            for ((bar, cell) in cells.withIndex()) {
                val startsHere = project.blocks.any {
                    it.patternIndex == patternIndex && it.startBar == bar
                }
                val covered = project.blocks.any { block ->
                    block.patternIndex == patternIndex &&
                        bar in block.startBar until block.startBar + span
                }
                cell.text = when {
                    startsHere -> (patternIndex + 1).toString()
                    covered -> "—"
                    else -> ""
                }
                val fill = when {
                    covered && bar == playheadBar -> CryptColors.RED
                    covered -> CryptColors.PURPLE_BRIGHT
                    bar == playheadBar -> 0xFF4A2A6E.toInt()
                    bar % 4 == 0 -> CryptColors.PANEL
                    else -> CryptColors.PANEL_DARK
                }
                val stroke = if (bar == playheadBar) CryptColors.PLAYHEAD
                else 0xFF3A1C66.toInt()
                styleButton(cell, fill, stroke)
                cell.textSize = 17f
            }
        }
        for ((bar, cell) in songVocalButtons.withIndex()) {
            val clipCount = project.vocalClips.count { it.startBar == bar }
            cell.text = if (clipCount > 0) "V" else ""
            val fill = when {
                clipCount > 0 && bar == playheadBar -> CryptColors.RED
                clipCount > 0 -> CryptColors.RED_DARK
                bar == playheadBar -> 0xFF4A2A6E.toInt()
                bar % 4 == 0 -> CryptColors.PANEL
                else -> CryptColors.PANEL_DARK
            }
            val stroke = if (bar == playheadBar) CryptColors.PLAYHEAD else CryptColors.RED_DARK
            styleButton(cell, fill, stroke)
            cell.textSize = 17f
        }
    }

    // =====================================================================
    // Vocal tab: presets, macro sliders, mic recording, chain playback
    // =====================================================================

    private fun buildVocalTab(): View {
        val views = mutableListOf<View>()
        views.add(label("Vocals — record alone, or over the music", 20f, bold = true))
        views.add(hint(
            "Pick one: Record Vocals Alone plays NO music at all. " +
                "Record Over Music plays the song while you sing over it."
        ))
        // ---- Hear Myself Live (3.34 TEST): sing, hear every
        // vocal setting on your own voice, tweak while singing.
        val hearButton = btn(
            if (hearMyselfOn) {
                "🎧 Hear Myself Live: ON — tap to stop hearing yourself"
            } else {
                "🎧 Hear Myself Live — sing and hear your voice " +
                    "with all the effects"
            }, 20f
        ) { onHearMyselfButton() }
        hearButton.setTypeface(hearButton.typeface, Typeface.BOLD)
        hearButton.minHeight = dp(80)
        hearButton.minimumHeight = dp(80)
        setButtonActive(hearButton, hearMyselfOn)
        views.add(hearButton)
        val hearWarning = label(
            "⚠ HEADPHONES ON first! Without headphones your voice " +
                "comes out of the speaker, back into the mic, and " +
                "screams feedback. Turn it down if it starts to ring.",
            17f, bold = true
        )
        hearWarning.setTextColor(CryptColors.RED)
        views.add(hearWarning)
        views.add(hint(
            "Hear Myself Live: sing into the mic and hear yourself " +
                "right away with ALL your vocal settings — preset, " +
                "pitch, Voice Pitcher, scream, distortion, echo, " +
                "reverb, every slider and layer. Move anything below " +
                "while you sing and hear it change that second. " +
                "The grid can play at the same time, and Record " +
                "still records your take while you hear yourself. " +
                LiveMonitor.latencyWords()
        ))
        views.add(sliderRow(
            "Hear Myself volume",
            (hearMyselfVolume / 1.5f * 100).roundToInt(),
            { "${(it * 1.5f).roundToInt()}%" }
        ) { percent ->
            hearMyselfVolume = percent / 100f * 1.5f
            savePreferences()
        })
        // ---- Choice 1: alone, silent by default ----
        val aloneActive = vocalRecordMode == VocalRecordMode.ALONE &&
            (vocalCountingIn || recording)
        val recordAloneButton = btn(
            when {
                aloneActive && vocalCountingIn -> "Counting in... (tap to cancel)"
                aloneActive && recording -> "■ Done — keep this take (alone, no music)"
                else -> "● Record Vocals Alone — NO music"
            }, 20f
        ) { onRecordVocalButton(VocalRecordMode.ALONE) }
        recordAloneButton.setTypeface(recordAloneButton.typeface, Typeface.BOLD)
        recordAloneButton.minHeight = dp(72)
        recordAloneButton.minimumHeight = dp(72)
        styleButton(
            recordAloneButton,
            if (aloneActive) CryptColors.RED else CryptColors.RED_DARK,
            CryptColors.RED
        )
        views.add(recordAloneButton)
        views.add(hint(
            "Alone means silence: no music and no other vocal tracks " +
                "play while you record, and nothing plays after either — " +
                "press Play yourself when you want to hear it in the song. " +
                "Count-in and metronome clicks are OFF unless you turn " +
                "them on here (headphones if you do, or the mic hears them)."
        ))
        val aloneCountInButton = btn(
            "Alone count-in: ${if (vocalAloneCountIn) "On" else "Off"}", 17f
        ) {
            vocalAloneCountIn = !vocalAloneCountIn
            savePreferences()
            refreshContent()
            setStatus(
                if (vocalAloneCountIn) {
                    "Alone count-in on: 4 clicks, then recording starts. " +
                        "Still no music. Headphones, or the mic hears the clicks."
                } else {
                    "Alone count-in off: recording starts in silence, " +
                        "straight away. No music."
                }
            )
        }
        setButtonActive(aloneCountInButton, vocalAloneCountIn)
        val aloneMetronomeButton = btn(
            "Alone metronome: ${if (vocalAloneMetronome) "On" else "Off"}", 17f
        ) {
            vocalAloneMetronome = !vocalAloneMetronome
            savePreferences()
            refreshContent()
            setStatus(
                if (vocalAloneMetronome) {
                    "Alone metronome on: a click on every beat at " +
                        "${project.bpm.roundToInt()} BPM while you record. " +
                        "Still no music. Headphones, or the mic hears the clicks."
                } else {
                    "Alone metronome off: silence while you record. No music."
                }
            )
        }
        setButtonActive(aloneMetronomeButton, vocalAloneMetronome)
        views.add(row(aloneCountInButton, aloneMetronomeButton))
        // ---- Choice 2: over the music, as before ----
        val overActive = vocalRecordMode == VocalRecordMode.OVER_MUSIC &&
            (vocalCountingIn || recording)
        val recordOverButton = btn(
            when {
                overActive && vocalCountingIn -> "Counting in... (tap to cancel)"
                overActive && recording -> "■ Done — keep this take"
                else -> "● Record Over Music"
            }, 20f
        ) { onRecordVocalButton(VocalRecordMode.OVER_MUSIC) }
        recordOverButton.setTypeface(recordOverButton.typeface, Typeface.BOLD)
        recordOverButton.minHeight = dp(72)
        recordOverButton.minimumHeight = dp(72)
        styleButton(
            recordOverButton,
            if (overActive) CryptColors.RED else CryptColors.RED_DARK,
            CryptColors.RED
        )
        views.add(recordOverButton)
        val headphones = label(
            "Over Music: use headphones, so the music does not leak into the microphone.",
            17f, bold = true
        )
        headphones.setTextColor(CryptColors.RED)
        views.add(headphones)
        val vocalCountInButton = btn(
            "Over-music count-in: ${if (vocalCountIn) "On" else "Off"}", 17f
        ) {
            vocalCountIn = !vocalCountIn
            savePreferences()
            refreshContent()
            setStatus(
                if (vocalCountIn) "Count-in on: 4 clicks, then music and recording start together."
                else "Count-in off: music and recording start straight away."
            )
        }
        setButtonActive(vocalCountInButton, vocalCountIn)
        val musicMuteButton = btn(
            if (project.musicMuted) "Music: MUTED" else "Music: On", 17f
        ) {
            project.musicMuted = !project.musicMuted
            scheduleAutosave()
            refreshContent()
            setStatus(
                if (project.musicMuted) {
                    "Music muted — vocals only. (Muted stays muted in exports too.)"
                } else "Music back on."
            )
        }
        setButtonActive(musicMuteButton, project.musicMuted, danger = true)
        val vocalsMuteButton = btn(
            if (project.vocalsMuted) "Vocals: MUTED" else "Vocals: On", 17f
        ) {
            project.vocalsMuted = !project.vocalsMuted
            scheduleAutosave()
            refreshContent()
            setStatus(
                if (project.vocalsMuted) {
                    "All vocal tracks muted — music only. (Muted stays muted in exports too.)"
                } else "Vocal tracks back on."
            )
        }
        setButtonActive(vocalsMuteButton, project.vocalsMuted, danger = true)
        views.add(row(vocalCountInButton, musicMuteButton, vocalsMuteButton))
        views.add(row(
            btn("● Record Keys Over Vocals + Music", 17f) { recordKeysOverVocals() },
            btn("Beatbox Over Vocals + Music ▾", 17f) { showBeatboxDialog() }
        ))
        views.add(hint(
            "Both ways: sing alone in silence, sing over the music, or " +
                "play keys / beatbox / tap blocks on the Pattern chart " +
                "while the vocals play. Everything layers; nothing is erased."
        ))
        // Big Stop Vocals right with the record choices: whatever
        // vocal sound is playing (preview, tracks, song), this
        // stops it now and the music keeps playing.
        views.add(bigStopVocalsButton())
        views.add(hint(
            "Music and vocals are separate. Every take — alone or over " +
                "the music — is kept as its own named track below, at " +
                "bar ${vocalStartBar + 1}: overlay harmonies, or comp " +
                "takes: keep the best, mute the rest. Nothing is ever " +
                "deleted by recording again."
        ))
        val vocalStatus = label(
            when {
                vocalCountingIn && vocalRecordMode == VocalRecordMode.ALONE ->
                    "Count-in... then silence, no music. Get ready to sing!"
                vocalCountingIn -> "Count-in... get ready to sing!"
                recording && vocalRecordMode == VocalRecordMode.ALONE ->
                    "Recording your voice alone — no music playing."
                recording -> "Recording your voice over the music..."
                lastVocalFile != null -> "Last recording: $lastVocalFile"
                else -> "No vocal recorded yet."
            },
            17f
        )
        recordStatusText = vocalStatus
        views.add(vocalStatus)

        // Vocal grid rows: recordings land on the chosen row, and
        // each row has its own Adjust boxes.
        VocalGridRows.ensure(project)
        views.add(label("Vocal rows (recordings land on the chosen row)", 18f, bold = true))
        for ((rowIndex, vocalRow) in project.vocalRows.withIndex()) {
            val chosen = rowIndex == selectedVocalRowIndex
            val pickButton = btn(
                (if (chosen) "▶ " else "") + "🎤 ${vocalRow.name}" +
                    " — ${VocalGridRows.clipsOnRow(project, vocalRow).size} block(s)",
                17f
            ) {
                selectVocalRow(rowIndex)
                refreshContent()
            }
            setButtonActive(pickButton, chosen)
            views.add(row(
                pickButton,
                btn("Adjust", 17f) { showVocalRowAdjust(rowIndex) }
            ))
        }
        views.add(row(
            btn("＋ Add Vocal Row", 17f) {
                val index = VocalGridRows.add(project)
                selectVocalRow(index, announce = false)
                scheduleAutosave()
                refreshContent()
                setStatus("Vocal row added. Recordings land on it now.")
            },
            btn("Duplicate Vocal Row", 17f) {
                val index = VocalGridRows.duplicate(
                    project, selectedVocalRowIndex
                )
                if (index >= 0) selectVocalRow(index, announce = false)
                scheduleAutosave()
                refreshContent()
                setStatus("Vocal row duplicated, blocks and boxes included.")
            }
        ))
        val presetDisplayName = currentUserPresetName
            ?: Names.vocalPreset(vocalPreset)
        val presetButton = btn("Vocal preset: $presetDisplayName ▾", 18f) {
            captureVoiceUndo()
            showVocalPresetChoice { preset, params, userName ->
                vocalPreset = preset
                vocalParams = params.copy()
                currentUserPresetName = userName
                applyVocalTweaksToClip()
                savePreferences()
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "Vocal preset: ${userName ?: Names.vocalPreset(preset)}. " +
                        "Adjust it with the sliders, then close the panel."
                )
                showVocalAdjustPanel()
            }
        }
        views.add(presetButton)
        val voicePitcherButton = btn(
            "🎙 Voice Pitcher — Feminine / Masculine / Childlike / " +
                "Monster + full chain ▾", 19f
        ) { showVoicePitcherPanel() }
        voicePitcherButton.minHeight = dp(64)
        voicePitcherButton.minimumHeight = dp(64)
        setButtonActive(voicePitcherButton, true)
        views.add(voicePitcherButton)
        views.add(hint(
            "Voice Pitcher: pitch and voice size together, with " +
                "Breathiness, Mix in Voice Layers, and ALL the " +
                "other adjustments in that one panel — distortion " +
                "kind and drive, scream cluster, chorus, echo, " +
                "reverb, ring-mod, bitcrush, tone, gate. Aggrotech, " +
                "hellektro and harsh starting points too."
        ))
        val vocalMusicMatchButton = btn(
            VocalMusicMatch.LABEL, 20f
        ) {
            if (runVocalMusicMatch()) refreshContent()
        }
        vocalMusicMatchButton.minHeight = dp(72)
        vocalMusicMatchButton.minimumHeight = dp(72)
        setButtonActive(vocalMusicMatchButton, true)
        views.add(vocalMusicMatchButton)
        views.add(hint(
            "Vocal Music Match: auto sync, tone and pitch for all " +
                "your vocals — blocks line up on the grid and " +
                "tempo, pitch correction matches the music's key, " +
                "and tone, reverb and level sit with the music. " +
                "Nothing is rewritten; every setting stays " +
                "adjustable after, and Undo takes the whole " +
                "match back."
        ))
        val stackClipNow = currentVocalClip()
        val stackButton = btn(
            "🎚 Voice Layers — stack effects on top" +
                (stackClipNow?.let {
                    " (${it.effectStack.size} layer(s) on " +
                        "\"${it.name.ifBlank { it.fileName }}\")"
                } ?: "") + " ▾",
            19f
        ) {
            val clip = currentVocalClip()
            if (clip == null) {
                setStatus(
                    "Record or load a vocal first, then stack " +
                        "effect layers on it."
                )
            } else {
                showVocalStackPanel(clip)
            }
        }
        stackButton.minHeight = dp(64)
        stackButton.minimumHeight = dp(64)
        setButtonActive(stackButton, true)
        views.add(stackButton)
        views.add(hint(
            "Voice Layers: change your voice, then put another " +
                "change on top of that change — presets, scream, " +
                "robot, choir, anything — move them, bypass them, " +
                "hear the whole stack live, then Bake it into a " +
                "new take (original kept) and layer more on top."
        ))
        val clipEditTabButton = btn(
            "✂️ Edit Voice Clip — cut / copy / paste / drop over ▾", 19f
        ) {
            val clip = currentVocalClip()
            if (clip == null) {
                setStatus(
                    "Record or load a vocal first, then cut, " +
                        "copy and paste parts of it here."
                )
            } else {
                val clipRow = VocalGridRows.rowIndexOf(project, clip)
                    .takeIf { it >= 0 } ?: selectedVocalRowIndex
                showVocalClipEdit(clip, clipRow)
            }
        }
        clipEditTabButton.minHeight = dp(64)
        clipEditTabButton.minimumHeight = dp(64)
        setButtonActive(clipEditTabButton, true)
        views.add(clipEditTabButton)
        views.add(hint(
            "Cut a clip into pieces, copy a certain part and " +
                "paste it (insert, drop over, or overlay both " +
                "voices), take a part out, trim/crop, crossfade, " +
                "or edit just a small part with its own pitch, " +
                "voice size, distortion and volume. The " +
                "recording is never changed; Undo takes it back."
        ))
        val adjustButton = btn("Adjust Voice Sliders", 18f) { showVocalAdjustPanel() }
        views.add(btn("Vocal Rack — Pitch Correction, cleanup, all effects ▾", 18f) {
            showVocalRackDialog()
        })
        views.add(btn("Voice safety — read before screaming", 17f) { showVoiceSafety() })
        views.add(btn(
            "Vocal timing (latency): ${project.vocalLatencyMs.roundToInt()} ms ▾", 17f
        ) { button ->
            showChoice(
                "If vocals land late, nudge them earlier. How much?",
                listOf("0 ms (off)", "50 ms", "100 ms", "150 ms", "200 ms", "300 ms")
            ) { index ->
                project.vocalLatencyMs =
                    listOf(0.0, 50.0, 100.0, 150.0, 200.0, 300.0)[index]
                (button as? Button)?.text =
                    "Vocal timing (latency): ${project.vocalLatencyMs.roundToInt()} ms ▾"
                scheduleAutosave()
                setStatus("Vocal timing nudge set to ${project.vocalLatencyMs.roundToInt()} ms.")
            }
        })
        views.add(hint(
            "Input meter shows while recording: aim for Good level, never TOO LOUD. " +
                "If your voice lands late against the music, raise Vocal timing (latency)."
        ))
        val saveVersionButton = btn("Save My Version", 18f) { saveMyVocalVersion() }
        views.add(row(adjustButton, saveVersionButton))
        views.add(btn("Save Vocals This Way ▾", 18f) { showSaveVocalsThisWay() })
        views.add(btn("My Vocals ▾", 18f) { showMyVocals() })
        views.add(hint(
            "Save Vocals This Way: Apply / Bake the whole layer " +
                "stack into a new take (original kept), save a " +
                "named preset, or export the adjusted vocal WAV."
        ))
        val userPresetsNow = try {
            EngineBridge.userPresets(project)
        } catch (e: Exception) {
            emptyList()
        }
        if (userPresetsNow.isNotEmpty()) {
            val deletePresetButton = btn("Delete a Saved Voice Preset ▾", 17f) {
                showChoice(
                    "Delete which of your voice presets?",
                    userPresetsNow.map { it.name }
                ) { index ->
                    val name = userPresetsNow[index].name
                    EngineBridge.deleteUserPreset(project, name)
                    if (currentUserPresetName == name) currentUserPresetName = null
                    scheduleAutosave()
                    refreshContent()
                    setStatus("Your voice preset \"$name\" deleted. Saved ✓")
                }
            }
            views.add(deletePresetButton)
        }
        views.add(hint(Names.vocalPresetDescription(vocalPreset)))

        views.add(label("Shape the voice", 18f, bold = true))
        views.add(vocalPitchSlider())
        views.add(hint(
            "Pitch: whole voice higher or lower, in notes. High scream " +
                "presets start partway up — move it while the vocal " +
                "plays and hear it change right away."
        ))
        views.add(vocalToneSlider())
        views.add(hint("Tone: darker to brighter, heard right away."))
        views.add(
            sliderRow("Cluster", (vocalParams.cluster * 100).roundToInt(), { "$it%" }) {
                vocalParams.cluster = it / 100f
                applyVocalTweaksToClip()
            }
        )
        views.add(hint("Cluster: how strong the pitched copies above and below your voice are."))
        views.add(
            sliderRow("Monster", (vocalParams.monster * 100).roundToInt(), { "$it%" }) {
                vocalParams.monster = it / 100f
                applyVocalTweaksToClip()
            }
        )
        views.add(hint("Monster: adds a deep copy an octave below, for a bigger, darker voice."))
        views.add(
            sliderRow("Grit", (vocalParams.grit * 100).roundToInt(), { "$it%" }) {
                vocalParams.grit = it / 100f
                applyVocalTweaksToClip()
            }
        )
        views.add(hint("Grit: distortion and bite."))
        views.add(
            sliderRow("Metal", (vocalParams.metal * 100).roundToInt(), { "$it%" }) {
                vocalParams.metal = it / 100f
                applyVocalTweaksToClip()
            }
        )
        views.add(hint("Metal: robotic ring-mod and crushed, crunchy edges."))
        views.add(
            sliderRow("Space", (vocalParams.space * 100).roundToInt(), { "$it%" }) {
                vocalParams.space = it / 100f
                applyVocalTweaksToClip()
            }
        )
        views.add(hint("Space: echo and dark reverb around the voice."))
        views.add(
            sliderRow(
                "Words",
                (EngineBridge.getWords(vocalParams) * 100).roundToInt(),
                { "$it%" }
            ) {
                EngineBridge.setWords(vocalParams, it / 100f)
                applyVocalTweaksToClip()
            }
        )
        views.add(
            hint(
                "Words: how clear and understandable your words stay. " +
                    "Higher keeps the words clear; lower lets the effect swallow them more."
            )
        )

        val loadVocalButton = btn("Load a Voice / Audio File ▾", 18f) {
            pickImportFile(ImportPurpose.VOCAL_AUDIO)
        }
        views.add(loadVocalButton)
        views.add(
            hint(
                "Load a voice recording from somewhere else (WAV, MP3, M4A, OGG, FLAC) " +
                    "and put any vocal preset on it. Only use recordings you have the right to use."
            )
        )

        val playVocalButton = btn("Play Vocal With Effect", 18f) {
            val fileName = lastVocalFile
            if (fileName == null) {
                setStatus("Record your voice first, then you can hear it with the effect.")
            } else {
                playVocalWithChain(
                    fileName, { vocalPreset }, { vocalParams },
                    clipProvider = { currentVocalClip() }
                )
            }
        }
        views.add(playVocalButton)
        views.add(bigStopVocalsButton())
        views.add(hint(
            "Adjust while you listen: press Play Vocal With Effect (it loops), " +
                "then move any slider or change preset — you hear it change " +
                "right away, in the preview and in the song. ■ Stop Vocals " +
                "stops it at once. Your original recording is never changed."
        ))
        val loopButton = btn(
            "Loop Preview: ${if (vocalLoopPreview) "On" else "Off"}", 17f
        ) { button ->
            vocalLoopPreview = !vocalLoopPreview
            (button as? Button)?.text =
                "Loop Preview: ${if (vocalLoopPreview) "On" else "Off"}"
        }
        val bypassButton = btn(
            "Hear Original: ${if (vocalBypass) "On" else "Off"}", 17f
        ) { button ->
            vocalBypass = !vocalBypass
            (button as? Button)?.text =
                "Hear Original: ${if (vocalBypass) "On" else "Off"}"
            setStatus(
                if (vocalBypass) "Hearing your original recording, no effect."
                else "Hearing the effect again."
            )
        }
        views.add(row(loopButton, bypassButton))
        views.add(row(
            btn("Reset Voice To Preset", 17f) { resetVoiceToPreset() },
            btn("Undo Voice Changes", 17f) { undoVoiceChanges() }
        ))

        val barButton = btn("Vocal starts at bar: ${vocalStartBar + 1} ▾", 17f) {
            showChoice(
                "At which bar does the vocal start in the song?",
                (1..SONG_BARS).map { "Bar $it" }
            ) { index ->
                vocalStartBar = index
                refreshContent()
            }
        }
        val addToSongButton = btn("Add Vocal to Song", 18f) {
            addVocalToSong()
        }
        views.add(stretchRow(addToSongButton, barButton))
        views.add(
            hint(
                "Tip: Record Vocals Alone (up top) records in silence, " +
                    "no music. Record Over Music plays the song while " +
                    "you sing, so your vocal lands in time."
            )
        )

        views.add(label("Vocal tracks in this song (they overlay)", 18f, bold = true))
        if (project.vocalClips.isNotEmpty()) {
            views.add(btn("▶ Play All Vocal Tracks Together", 18f) {
                if (vocalAloneActive()) {
                    setStatus(
                        "Recording vocals alone — nothing plays " +
                            "until you tap Done."
                    )
                    return@btn
                }
                playAllVocalsWithMusic()
            })
            views.add(bigStopVocalsButton())
            views.add(btn("Sync: Align All To Bar ${vocalStartBar + 1}", 17f) {
                val count = VocalTracks.alignAllToBar(project, vocalStartBar)
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "$count vocal track(s) aligned to bar ${vocalStartBar + 1}, " +
                        "timing offsets cleared. They all start at the same time."
                )
            })
        }
        if (project.vocalClips.isEmpty()) {
            views.add(hint(
                "None yet. Tap Record Vocals Alone (no music) or " +
                    "Record Over Music up top."
            ))
        }
        for ((clipIndex, clip) in project.vocalClips.withIndex()) {
            views.add(
                label(
                    "${VocalTracks.displayName(clip, clipIndex)}" +
                        (if (clip.mute) "  (muted)" else "") +
                        (if (clip.solo) "  (solo)" else "") + "\n" +
                        "Starts at bar ${clip.startBar + 1} · " +
                        "${Names.vocalPreset(clip.preset)} · pan ${VocalTracks.panWords(clip.pan)} · " +
                        "${VocalTracks.offsetWords(clip.offsetMs)} · ${VocalTracks.speedWords(clip.speed)}",
                    17f, bold = true
                )
            )
            val clipPlaying = previewPlaying && previewFileName == clip.fileName
            val clipPlay = btn(
                if (clipPlaying) "■ Stop Vocal Track ${clipIndex + 1}"
                else "▶ Play Vocal Track ${clipIndex + 1}", 17f
            ) {
                if (clipPlaying) {
                    stopPreview()
                    refreshContent()
                    setStatus("${VocalTracks.displayName(clip, clipIndex)} stopped.")
                } else {
                    // Sliders shape this clip; preview hears tweaks live.
                    captureVoiceUndo()
                    lastVocalFile = clip.fileName
                    vocalPreset = clip.preset
                    vocalParams = clip.params.copy()
                    playVocalWithChain(
                        clip.fileName, { clip.preset }, { clip.params },
                        clipProvider = { clip }
                    )
                    refreshContent()
                }
            }
            setButtonActive(clipPlay, clipPlaying, danger = true)
            val clipMove = btn("Move ▾", 17f) {
                showChoice(
                    "Move this vocal to which bar?",
                    (1..SONG_BARS).map { "Bar $it" }
                ) { index ->
                    clip.startBar = index
                    clip.startStepOffset = 0.0
                    refreshContent()
                    setStatus("Vocal moved to bar ${index + 1}.")
                    scheduleAutosave()
                }
            }
            val clipPreset = btn("Preset ▾", 17f) {
                showVocalPresetChoice { preset, params, userName ->
                    clip.preset = preset
                    try {
                        EngineBridge.setClipParams(clip, params.copy())
                    } catch (e: Exception) {
                        // ignore
                    }
                    VocalGridRows.syncRowFromClip(project, clip)
                    scheduleAutosave()
                    refreshContent()
                    setStatus(
                        "Clip preset: ${userName ?: Names.vocalPreset(preset)}. Saved ✓"
                    )
                }
            }
            val clipDelete = btn("Delete", 17f) {
                showConfirm(
                    "Delete vocal from song?",
                    "Take \"${clip.fileName}\" out of the song? The recording file stays on the phone.",
                    "Yes, take it out"
                ) {
                    project.vocalClips.remove(clip)
                    player.refreshVocals(vocalAudio)
                    refreshContent()
                    setStatus("Vocal taken out of the song.")
                }
            }
            val clipRename = btn(
                "✎ Rename Vocal Track ${clipIndex + 1}: " +
                    VocalTracks.displayName(clip, clipIndex), 18f
            ) {
                showNameVocalTrackDialog(clip)
            }
            clipRename.setTypeface(clipRename.typeface, Typeface.BOLD)
            clipRename.minHeight = dp(64)
            clipRename.minimumHeight = dp(64)
            clipRename.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            val clipAdjust = btn("Adjust", 17f) {
                captureVoiceUndo()
                lastVocalFile = clip.fileName
                vocalPreset = clip.preset
                vocalParams = clip.params.copy()
                setStatus(
                    "Adjusting ${VocalTracks.displayName(clip, clipIndex)} — " +
                        "its own effects. Other tracks keep theirs."
                )
                showVocalAdjustPanel()
            }
            views.add(clipRename)
            views.add(row(clipPlay, clipAdjust, clipMove))
            val clipMute = btn(if (clip.mute) "Muted" else "Mute", 17f) {
                clip.mute = !clip.mute
                VocalGridRows.syncRowFromClip(project, clip)
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "${VocalTracks.displayName(clip, clipIndex)} " +
                        if (clip.mute) "muted." else "back on."
                )
            }
            setButtonActive(clipMute, clip.mute, danger = true)
            val clipSolo = btn(if (clip.solo) "Solo ON" else "Solo", 17f) {
                clip.solo = !clip.solo
                VocalGridRows.syncRowFromClip(project, clip)
                scheduleAutosave()
                refreshContent()
                setStatus(
                    if (clip.solo) {
                        "Solo: only ${VocalTracks.displayName(clip, clipIndex)} " +
                            "sings (music still plays)."
                    } else "Solo off: all unmuted vocal tracks sing."
                )
            }
            setButtonActive(clipSolo, clip.solo)
            val clipComp = btn("Keep This Take Only", 17f) {
                val muted = VocalTracks.compKeepOnly(project, clip)
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "Comped: ${VocalTracks.displayName(clip, clipIndex)} kept, " +
                        "$muted other take(s) at bar ${clip.startBar + 1} muted " +
                        "(not deleted — unmute any time)."
                )
            }
            views.add(row(clipMute, clipSolo, clipComp))
            val clipSync = btn("Sync / Timing / Speed ▾", 17f) {
                showVocalTrackSync(clip, clipIndex)
            }
            val clipStem = btn("Export Stem", 17f) {
                exportVocalTrackStem(clip, clipIndex)
            }
            views.add(row(clipSync, clipStem))
            views.add(row(clipPreset, clipDelete))
            views.add(
                sliderRow(
                    "Volume — ${VocalTracks.displayName(clip, clipIndex)}",
                    (clip.volume * 100).roundToInt(),
                    { "$it%" }
                ) {
                    clip.volume = it / 100f
                    VocalGridRows.syncRowFromClip(project, clip)
                }
            )
            views.add(
                sliderRow(
                    "Pan — ${VocalTracks.displayName(clip, clipIndex)}",
                    // sliderRow is 0..100; 50 = centre
                    (VocalTracks.panToPercent(clip.pan) + 100) / 2,
                    { percent ->
                        VocalTracks.panWords(
                            VocalTracks.panPercentToPan(percent * 2 - 100)
                        )
                    }
                ) { percent ->
                    clip.pan = VocalTracks.panPercentToPan(percent * 2 - 100)
                    VocalGridRows.syncRowFromClip(project, clip)
                }
            )
        }

        return scrollColumn(*views.toTypedArray())
    }

    /**
     * Per-track sync: align to a bar, nudge timing earlier/later,
     * change speed. All saved with the song, this track only.
     */
    private fun showVocalTrackSync(clip: VocalClip, clipIndex: Int) {
        val name = VocalTracks.displayName(clip, clipIndex)
        showChoice(
            "$name — sync, timing, speed (now: bar ${clip.startBar + 1}, " +
                "${VocalTracks.offsetWords(clip.offsetMs)}, ${VocalTracks.speedWords(clip.speed)})",
            listOf(
                "Align to bar ${vocalStartBar + 1} (offset cleared)",
                "Nudge earlier 10 ms",
                "Nudge earlier 50 ms",
                "Nudge later 10 ms",
                "Nudge later 50 ms",
                "Timing offset back to in time",
                "Speed: half (0.5x)",
                "Speed: slower (0.75x)",
                "Speed: normal (1x)",
                "Speed: faster (1.25x)",
                "Speed: faster (1.5x)",
                "Speed: double (2x)"
            )
        ) { index ->
            when (index) {
                0 -> { clip.startBar = vocalStartBar; clip.offsetMs = 0.0 }
                1 -> clip.offsetMs = (clip.offsetMs - 10.0).coerceIn(-2000.0, 2000.0)
                2 -> clip.offsetMs = (clip.offsetMs - 50.0).coerceIn(-2000.0, 2000.0)
                3 -> clip.offsetMs = (clip.offsetMs + 10.0).coerceIn(-2000.0, 2000.0)
                4 -> clip.offsetMs = (clip.offsetMs + 50.0).coerceIn(-2000.0, 2000.0)
                5 -> clip.offsetMs = 0.0
                6 -> clip.speed = 0.5
                7 -> clip.speed = 0.75
                8 -> clip.speed = 1.0
                9 -> clip.speed = 1.25
                10 -> clip.speed = 1.5
                11 -> clip.speed = 2.0
            }
            if (index == 0) clip.startStepOffset = 0.0
            VocalGridRows.syncRowFromClip(project, clip)
            scheduleAutosave()
            refreshContent()
            setStatus(
                "$name: bar ${clip.startBar + 1}, " +
                    "${VocalTracks.offsetWords(clip.offsetMs)}, " +
                    "${VocalTracks.speedWords(clip.speed)}. Saved with the song."
            )
        }
    }

    /** Export just this vocal track as its own WAV stem. */
    private fun exportVocalTrackStem(clip: VocalClip, clipIndex: Int) {
        val name = VocalTracks.displayName(clip, clipIndex)
        runExport("the stem for vocal track \"$name\"", SaveKind.VOCALS) {
            loadVocalCache()
            val stereo = Engine.renderVocalTrackStem(project, clipIndex, vocalAudio)
            val file = File(
                exportsDir(),
                safeFileName(project.name) + " - Vocal - " + safeFileName(name) + ".wav"
            )
            file.writeBytes(EngineBridge.writeWav(stereo, 2))
            file to "audio/wav"
        }
    }

    private fun addVocalToSong() {
        val fileName = lastVocalFile
        if (fileName == null) {
            setStatus("Record your voice first, then add it to the song.")
            return
        }
        VocalGridRows.ensure(project)
        val row = project.vocalRows[selectedVocalRowIndex
            .coerceIn(0, project.vocalRows.size - 1)]
        row.preset = vocalPreset
        if (row.params !== vocalParams) row.params = vocalParams.copy()
        val existing = project.vocalClips.firstOrNull { it.fileName == fileName }
        val clip = existing ?: VocalClip(
            fileName, vocalStartBar, vocalPreset, 0.9f,
            vocalParams.copy(), name = VocalTracks.nextTakeName(project)
        ).also { project.vocalClips.add(it) }
        loadVocalCache()
        vocalAudio[fileName]?.let { audio ->
            clip.durationSteps = VocalGridRows.durationStepsFor(
                project, audio.size / AudioPlayer.SAMPLE_RATE.toDouble()
            )
        }
        VocalGridRows.moveBlock(
            project, clip, selectedVocalRowIndex,
            (vocalStartBar * project.stepsPerBar).toDouble()
        )
        setStatus(
            "Vocal on row \"${row.name}\" at bar ${vocalStartBar + 1} with the " +
                "${Names.vocalPreset(vocalPreset)} preset. Play the Song to hear it in place."
        )
        applyVocalTweaksToClip()
        loadVocalCache()
        player.refreshVocals(vocalAudio)
        scheduleAutosave()
        refreshContent()
    }

    /**
     * Drop-down of every vocal preset: all built-in presets (whatever the
     * engine enum contains) followed by the user's own saved versions.
     */
    private fun showVocalPresetChoice(
        onChosen: (preset: VocalPreset, params: VocalParams, userName: String?) -> Unit
    ) {
        val builtIns = VocalPreset.values().toList()
        val userPresets = try {
            EngineBridge.userPresets(project)
        } catch (e: Exception) {
            emptyList()
        }
        val options = builtIns.map { Names.vocalPreset(it) } +
            userPresets.map { "My preset: ${it.name}" }
        showChoice("Choose a vocal preset", options) { index ->
            if (index < builtIns.size) {
                val preset = builtIns[index]
                val params = try {
                    EngineBridge.vocalParams(preset)
                } catch (e: Exception) {
                    vocalParams.copy()
                }
                onChosen(preset, params, null)
            } else {
                val userPreset = userPresets[index - builtIns.size]
                onChosen(userPreset.preset, userPreset.params.copy(), userPreset.name)
            }
        }
    }

    /** The clip the vocal sliders currently shape, if there is one. */
    private fun currentVocalClip(): VocalClip? {
        return project.vocalClips.firstOrNull { it.fileName == lastVocalFile }
            ?: project.vocalClips.lastOrNull()
    }

    /**
     * Slider tweaks land on the current clip too, so the song uses them.
     * Playback reads clip params every block, so this is heard live in
     * the song as well as in preview. Original recording untouched.
     */
    private fun applyVocalTweaksToClip() {
        val layer = layerAdjustLayer
        if (layer != null) {
            // Sliders are shaping one stack layer: its own preset
            // and tweaks only. Heard live in the whole stack.
            layer.preset = vocalPreset
            layer.params = vocalParams
            scheduleAutosave()
            return
        }
        val clip = currentVocalClip()
        // The row's boxes and the block never disagree, both ways:
        // identity wins (grid panel sliders hold the row's own
        // params object), else the adjusted clip's / chosen row.
        val fallback = clip?.let {
            VocalGridRows.rowIndexOf(project, it)
        }?.takeIf { it >= 0 } ?: selectedVocalRowIndex
        val tweaked = GridVocalPanel.applyGlobalTweaks(
            project, vocalPreset, vocalParams, fallback
        )
        if (tweaked < 0 && clip != null) {
            clip.preset = vocalPreset
            try {
                EngineBridge.setClipParams(clip, vocalParams.copy())
            } catch (e: Exception) {
                // ignore
            }
        }
        scheduleAutosave()
    }


    /**
     * Vocal Music Match (Bunny, Dec 19): auto sync / tone / pitch —
     * vocals matched to the music (grid + tempo fit, key pitch
     * correction, tone EQ / reverb / level). Non-destructive: only
     * hand-adjustable settings move, recordings untouched, and an
     * undo snapshot is taken first so Undo (Edit menu) takes the
     * whole match back. [rowIndex] null = all vocal rows (Vocals
     * tab); a row index = just that row (grid panel).
     */
    private fun runVocalMusicMatch(rowIndex: Int? = null): Boolean {
        captureVoiceUndo()
        autosave(forceUndoSnapshot = true)
        val result = VocalMusicMatch.apply(project, rowIndex)
        if (!result.changed) {
            setStatus(result.summary)
            return false
        }
        // Keep the Vocals-page sliders on the matched row's settings.
        val row = project.vocalRows.getOrNull(
            rowIndex ?: selectedVocalRowIndex
        )
        if (row != null) {
            vocalPreset = row.preset
            vocalParams = row.params
        }
        player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
        autosave(forceUndoSnapshot = true)
        setStatus(result.summary)
        return true
    }

    /** Remember the voice settings before a change, for Undo. */
    private fun captureVoiceUndo() {
        voiceUndoPreset = vocalPreset
        voiceUndoParams = vocalParams.copy()
    }

    private fun undoVoiceChanges() {
        val preset = voiceUndoPreset
        val params = voiceUndoParams
        if (preset == null || params == null) {
            setStatus("Nothing to undo yet — tweak the voice first.")
            return
        }
        captureVoiceUndo()
        vocalPreset = preset
        vocalParams = params
        applyVocalTweaksToClip()
        savePreferences()
        if (currentTab == Tab.VOCAL) refreshContent()
        setStatus("Voice settings put back how they were. Your recording was never changed.")
    }

    private fun resetVoiceToPreset() {
        captureVoiceUndo()
        vocalParams = VocalChain.paramsFor(vocalPreset)
        currentUserPresetName = null
        applyVocalTweaksToClip()
        savePreferences()
        if (currentTab == Tab.VOCAL) refreshContent()
        setStatus(
            "Voice reset to the plain ${Names.vocalPreset(vocalPreset)} preset. " +
                "Undo Voice Changes brings your tweaks back."
        )
    }


    // ---- Voice Layers: stack effects on top, then bake (Dec 18) ----

    /**
     * Big plain Voice Layers panel for one take: the stack in order,
     * add another preset/effect layer on top, move layers earlier or
     * later, bypass, remove, adjust each layer on its own, hear the
     * whole stack live, and Apply / Bake it into a new take with the
     * original kept — then layer and bake again.
     */
    private fun showVocalStackPanel(
        clip: VocalClip,
        restoreScrollY: Int = 0
    ) {
        VocalGridRows.ensure(project)
        val row = VocalGridRows.rowFor(project, clip)
        lastVocalFile = clip.fileName
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        val takeName = clip.name.ifBlank { clip.fileName }
        column.addView(label("Voice Layers: $takeName", 20f, bold = true))
        column.addView(hint(
            "Layer 1 changes your recording. Layer 2 changes what " +
                "layer 1 made, and so on — as many changes on top " +
                "of each other as you want. Everything is heard " +
                "live, in this order, in the song and the export. " +
                "Your original recording is never changed."
        ))
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        column.addView(btn("Close", 18f) {
            dialog.dismiss()
            layerAdjustClip = null
            layerAdjustLayer = null
            scheduleAutosave()
            refreshContent()
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(60)
        ).apply { setMargins(0, dp(10), 0, 0) })

        fun reopen() {
            val y = scroll.scrollY
            dialog.dismiss()
            showVocalStackPanel(clip, y)
        }
        fun changed(message: String) {
            scheduleAutosave()
            setStatus(message)
            reopen()
        }

        controls.addView(label(
            "Now: " + VocalStacks.describe(clip), 17f, bold = true
        ))
        if (clip.bakedTake && clip.effectStack.isEmpty()) {
            controls.addView(hint(
                "This take is already baked — its sound is in the " +
                    "recording. Add a layer to change it more, then " +
                    "bake again whenever you like."
            ))
        } else if (clip.effectStack.isEmpty()) {
            controls.addView(hint(
                "No layers yet: this take sounds through the row " +
                    "preset. Adding a layer keeps that sound as " +
                    "layer 1 and puts the new change on top of it."
            ))
        }
        val playStackButton = btn("▶ Play Whole Stack", 19f) {
            playVocalWithChain(
                clip.fileName,
                { row?.preset ?: clip.preset },
                { row?.params ?: clip.params },
                gainProvider = {
                    if (row?.mute == true) 0f
                    else (row?.volume ?: clip.volume) * clip.takeVolume
                },
                panProvider = { row?.pan ?: clip.pan },
                clipProvider = { clip }
            )
            setStatus(
                "Playing the whole stack in order — add, move, " +
                    "bypass or adjust layers while it plays."
            )
        }
        playStackButton.minHeight = dp(64)
        playStackButton.minimumHeight = dp(64)
        controls.addView(playStackButton)
        addBigStopVocals(controls)
        controls.addView(row(
            btn("▶ Play With Music", 17f) { playAllVocalsWithMusic() },
            btn("Hear Original: ${if (vocalBypass) "On" else "Off"}", 17f) { button ->
                vocalBypass = !vocalBypass
                (button as? Button)?.text =
                    "Hear Original: ${if (vocalBypass) "On" else "Off"}"
                setStatus(
                    if (vocalBypass) {
                        "Hearing the recording with no layers."
                    } else "Hearing the whole stack again."
                )
            }
        ))

        // The stack itself, in order, big plain controls per layer.
        for ((index, layer) in clip.effectStack.withIndex()) {
            controls.addView(label(
                "Layer ${index + 1} — ${layer.name}" +
                    if (layer.bypass) " (bypassed: skipped, kept)" else "",
                18f, bold = true
            ))
            controls.addView(hint(
                when {
                    index == 0 && clip.bakedTake ->
                        "First change on top of the baked sound."
                    index == 0 -> "Changes your recording first."
                    else -> "Changes what layer $index made."
                } + " Preset: ${Names.vocalPreset(layer.preset)}."
            ))
            val bypassButton = btn(
                if (layer.bypass) "Bypassed — tap to hear it"
                else "Bypass This Layer",
                17f
            ) {
                VocalStacks.setBypass(clip, index, !layer.bypass)
                changed(
                    if (layer.bypass) {
                        "Layer ${index + 1} bypassed — skipped, " +
                            "still in the stack."
                    } else {
                        "Layer ${index + 1} back in the stack."
                    }
                )
            }
            setButtonActive(bypassButton, layer.bypass, danger = true)
            controls.addView(bypassButton)
            controls.addView(sliderRow(
                "Layer amount",
                (layer.mix * 100).roundToInt(),
                { "$it%" }
            ) { percent ->
                VocalStacks.setMix(clip, index, percent / 100f)
                scheduleAutosave()
            })
            controls.addView(row(
                btn("Adjust This Layer", 17f) {
                    vocalPreset = layer.preset
                    vocalParams = layer.params
                    currentUserPresetName = null
                    dialog.dismiss()
                    showVocalAdjustPanel(clip, layer)
                },
                btn("All Effects ▾", 17f) {
                    vocalPreset = layer.preset
                    vocalParams = layer.params
                    currentUserPresetName = null
                    dialog.dismiss()
                    showVocalRackDialog(clip, layer)
                }
            ))
            controls.addView(btn(
                "🎙 Voice Pitcher This Layer ▾", 17f
            ) {
                vocalPreset = layer.preset
                vocalParams = layer.params
                currentUserPresetName = null
                dialog.dismiss()
                showVoicePitcherPanel(clip, layer)
            })
            controls.addView(row(
                btn("Change Preset ▾", 16f) {
                    showVocalPresetChoice { preset, params, userName ->
                        VocalStacks.setLayerPreset(
                            clip, index, preset, params,
                            userName ?: preset.displayName
                        )
                        changed(
                            "Layer ${index + 1} is now " +
                                "${userName ?: Names.vocalPreset(preset)}."
                        )
                    }
                },
                btn("Duplicate Layer", 16f) {
                    if (VocalStacks.duplicateLayer(clip, index)) {
                        changed(
                            "Layer ${index + 1} copied on top of " +
                                "itself — the change now happens twice."
                        )
                    } else {
                        setStatus(
                            "That is ${VocalStacks.MAX_LAYERS} layers. " +
                                "Bake them into a new take, then keep " +
                                "layering on top."
                        )
                    }
                }
            ))
            controls.addView(row(
                btn("↑ Move Earlier", 16f) {
                    if (VocalStacks.moveLayer(clip, index, -1)) {
                        changed(
                            "Layer moved earlier — it now happens " +
                                "before the one above it."
                        )
                    } else {
                        setStatus("That layer is already first.")
                    }
                },
                btn("↓ Move Later", 16f) {
                    if (VocalStacks.moveLayer(clip, index, 1)) {
                        changed(
                            "Layer moved later — it now happens " +
                                "after the one below it."
                        )
                    } else {
                        setStatus("That layer is already last, on top.")
                    }
                },
                btn("✕ Remove", 16f) {
                    val removedName = layer.name
                    VocalStacks.removeLayer(clip, index)
                    changed(
                        "\"$removedName\" layer removed. " +
                            if (clip.effectStack.isEmpty()) {
                                if (clip.bakedTake) {
                                    "The baked take sounds as it was baked."
                                } else {
                                    "The row preset sounds again."
                                }
                            } else {
                                "The rest of the stack still sounds."
                            }
                    )
                }
            ))
        }

        val addButton = btn(
            "＋ Add Another Effect Layer On Top ▾", 19f
        ) {
            if (clip.effectStack.size >= VocalStacks.MAX_LAYERS) {
                setStatus(
                    "That is ${VocalStacks.MAX_LAYERS} layers. Bake " +
                        "them into a new take below, then keep " +
                        "layering on top of the baked sound."
                )
            } else {
                showVocalPresetChoice { preset, params, userName ->
                    // Keep the sound she has as layer 1, new change
                    // goes on top of it.
                    VocalStacks.seedFromCurrentSound(project, clip)
                    val added = VocalStacks.addLayer(
                        clip, preset, params,
                        userName ?: preset.displayName
                    )
                    if (added == null) {
                        setStatus(
                            "That is ${VocalStacks.MAX_LAYERS} layers. " +
                                "Bake them, then keep layering."
                        )
                        reopen()
                    } else {
                        changed(
                            "\"${added.name}\" added on top as layer " +
                                "${clip.effectStack.size}. Play the " +
                                "whole stack to hear it all together."
                        )
                    }
                }
            }
        }
        addButton.minHeight = dp(68)
        addButton.minimumHeight = dp(68)
        setButtonActive(addButton, true)
        controls.addView(addButton)
        controls.addView(hint(
            "Any preset can be a layer — Voice Pitcher on top of a " +
                "scream, scream on top of a whisper, " +
                "robot on top of a choir, your own saved versions " +
                "too. Adjust each layer's pitch, formant, distortion " +
                "kind, chorus, echo, reverb, ring mod and bitcrush " +
                "on its own."
        ))

        val bakeButton = btn(
            "🔥 Apply / Bake Layers Into A New Take", 19f
        ) {
            dialog.dismiss()
            bakeStackAsNewTake(clip) { baked ->
                showVocalStackPanel(baked)
            }
        }
        bakeButton.minHeight = dp(68)
        bakeButton.minimumHeight = dp(68)
        styleButton(bakeButton, CryptColors.RED_DARK, CryptColors.RED)
        controls.addView(bakeButton)
        controls.addView(hint(
            "Bake makes a NEW take with the whole stack in its " +
                "sound, in the same place. The original take is " +
                "kept right there (muted so they do not double — " +
                "unmute it any time to compare), and its recording " +
                "file is never touched. Then add more layers on " +
                "the baked take and bake again, as often as you like."
        ))
        controls.addView(btn("Save This Take In My Vocals", 17f) {
            saveVocalSidecar(clip.fileName)
            setStatus(
                "\"$takeName\" saved in My Vocals with its layers — " +
                    "loading it brings the stack back in order."
            )
        })

        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
        if (restoreScrollY > 0) {
            scroll.post { scroll.scrollTo(0, restoreScrollY) }
        }
    }

    /**
     * Apply / Bake: render the take's whole stack (or its current
     * row sound, seeded as layer 1) into a new baked take in the
     * same place, original kept. Then more layers + bake again.
     */
    private fun bakeStackAsNewTake(
        clip: VocalClip,
        after: (VocalClip) -> Unit = {}
    ) {
        loadVocalCache()
        val input = vocalAudio[clip.fileName]
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        VocalStacks.seedFromCurrentSound(project, clip)
        if (VocalStacks.enabledLayers(clip).isEmpty()) {
            setStatus(
                if (clip.bakedTake) {
                    "Nothing new to bake yet — add a layer on top " +
                        "of the baked take first."
                } else {
                    "Every layer is bypassed — un-bypass one, or " +
                        "add a layer, then bake."
                }
            )
            return
        }
        val layers = clip.effectStack.map { it.copy() }
        // Bake exactly the part of the recording this block plays.
        val row = VocalGridRows.rowFor(project, clip)
        val speed = (row?.speed ?: clip.speed).coerceIn(0.25, 4.0)
        val trimStart = (clip.trimStartSec.coerceAtLeast(0.0) *
            AudioPlayer.SAMPLE_RATE).toInt().coerceIn(0, input.size)
        var trimEnd = if (clip.trimEndSec > clip.trimStartSec) {
            (clip.trimEndSec * AudioPlayer.SAMPLE_RATE).toInt()
        } else input.size
        if (clip.durationSteps > 0.0) {
            val secPerStep = 60.0 /
                project.bpm.coerceIn(30.0, 300.0) / 4.0
            val cap = trimStart + (clip.durationSteps *
                secPerStep * speed * AudioPlayer.SAMPLE_RATE).toInt()
            trimEnd = minOf(trimEnd, cap)
        }
        trimEnd = trimEnd.coerceIn(trimStart, input.size)
        val segment = input.copyOfRange(trimStart, trimEnd)
        val originalName = clip.name.ifBlank { clip.fileName }
        setStatus("Baking ${layers.count { !it.bypass }} layer(s) into a new take...")
        Thread({
            try {
                val stereo = VocalStacks.bakeStack(
                    segment, layers, project.bpm
                )
                handler.post {
                    autosave(forceUndoSnapshot = true)
                    val bakedName = uniqueMediaName(
                        vocalsDir(), "$originalName baked.wav"
                    )
                    val bakedFile = File(vocalsDir(), bakedName)
                    bakedFile.writeBytes(EngineBridge.writeWav(stereo, 2))
                    copyVocalToFolderLater(bakedFile)
                    val mono = FloatArray(stereo.size / 2) { frame ->
                        (stereo[frame * 2] +
                            stereo[frame * 2 + 1]) * 0.5f
                    }
                    vocalAudio[bakedName] = mono
                    val baked = VocalStacks.placeBakedTake(
                        project, clip, bakedName,
                        stereo.size / 2.0 / AudioPlayer.SAMPLE_RATE
                    )
                    lastVocalFile = bakedName
                    vocalPreset = VocalPreset.CLEAN
                    vocalParams =
                        VocalChain.paramsFor(VocalPreset.CLEAN)
                    currentUserPresetName = null
                    saveVocalSidecar(bakedName)
                    refreshPlayerMedia()
                    scheduleAutosave()
                    if (currentTab == Tab.VOCAL) refreshContent()
                    setStatus(
                        "Baked: \"${baked.name}\" is in the song with " +
                            "the layers in its sound. The original " +
                            "take is kept right there, muted so they " +
                            "do not double. Add more layers on the " +
                            "baked take and bake again any time."
                    )
                    after(baked)
                }
            } catch (t: Throwable) {
                handler.post {
                    setStatus("Baking the layers failed: ${t.message}")
                }
            }
        }, "cryptwave-bake-stack").apply { isDaemon = true }.start()
    }

    /**
     * "Save Vocals This Way" (Bunny, Dec 12): keep the sound she just
     * dialled in, three explicit ways — bake it as a new clip in the
     * song (original recording file kept safe), save it as a named
     * voice preset, and/or export the adjusted vocal as a WAV.
     */
    private fun showSaveVocalsThisWay() {
        val fileName = lastVocalFile
        if (fileName == null) {
            setStatus("Record or load a vocal first, adjust it, then save it this way.")
            return
        }
        showChoice(
            "Save vocals this way — ${Names.vocalPreset(vocalPreset)}",
            listOf(
                "Apply / Bake layers into a new take (original kept)",
                "Save as a named voice preset",
                "Export adjusted vocal WAV",
                "Do all three"
            )
        ) { index ->
            when (index) {
                0 -> bakeVocalAsNewClip(fileName)
                1 -> saveMyVocalVersion()
                2 -> exportAdjustedVocalWav(fileName)
                else -> {
                    bakeVocalAsNewClip(fileName)
                    exportAdjustedVocalWav(fileName)
                    saveMyVocalVersion()
                }
            }
        }
    }

    private fun bakeVocalAsNewClip(fileName: String) {
        val clip = project.vocalClips
            .firstOrNull { it.fileName == fileName }
        if (clip != null) {
            // Whole stack into a new take, original kept in the
            // song (muted so they do not double). With no layers
            // yet, the sound she dialled in becomes layer 1.
            if (clip.effectStack.isEmpty() && !clip.bakedTake) {
                VocalStacks.seedFromCurrentSound(project, clip)
                clip.effectStack.firstOrNull()?.let { layer ->
                    layer.preset = vocalPreset
                    layer.params = vocalParams.copy()
                    layer.name = Names.vocalPreset(vocalPreset)
                }
            }
            bakeStackAsNewTake(clip)
            return
        }
        loadVocalCache()
        val input = vocalAudio[fileName]
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        val preset = vocalPreset
        val params = vocalParams.copy()
        setStatus("Baking your adjusted vocal into a new clip...")
        Thread({
            try {
                val stereo = bakeAdjustedVocal(input, preset, params, project.bpm)
                handler.post {
                    val bakedName = uniqueMediaName(
                        clipsDir(),
                        "Baked vocal ${Names.vocalPreset(preset)}.wav"
                    )
                    File(clipsDir(), bakedName)
                        .writeBytes(EngineBridge.writeWav(stereo, 2))
                    clipAudio[bakedName] = stereo
                    project.audioClips.add(
                        AudioClip(
                            fileName = bakedName,
                            displayName = bakedName.removeSuffix(".wav"),
                            startBar = vocalStartBar,
                            durationSec = stereo.size / 2.0 / AudioPlayer.SAMPLE_RATE
                        )
                    )
                    refreshPlayerMedia()
                    scheduleAutosave()
                    if (currentTab == Tab.VOCAL) refreshContent()
                    setStatus(
                        "Baked vocal is in the song at bar " +
                            "${vocalStartBar + 1} as \"$bakedName\". " +
                            "Your original recording is kept safe " +
                            "and untouched."
                    )
                }
            } catch (t: Throwable) {
                handler.post { setStatus("Baking the vocal failed: ${t.message}") }
            }
        }, "cryptwave-bake-vocal").apply { isDaemon = true }.start()
    }

    private fun exportAdjustedVocalWav(fileName: String) {
        loadVocalCache()
        val input = vocalAudio[fileName]
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        val preset = vocalPreset
        val params = vocalParams.copy()
        val clip = project.vocalClips
            .firstOrNull { it.fileName == fileName }
        val layers = clip?.effectStack?.map { it.copy() }
        runExport("your adjusted vocal WAV", SaveKind.VOCALS) {
            val stereo = if (layers != null &&
                (layers.isNotEmpty() || clip.bakedTake)
            ) {
                VocalStacks.bakeStack(input, layers, project.bpm)
            } else {
                bakeAdjustedVocal(input, preset, params, project.bpm)
            }
            val file = File(
                exportsDir(),
                safeFileName(project.name) + " - adjusted vocal " +
                    safeFileName(Names.vocalPreset(preset)) + ".wav"
            )
            file.writeBytes(EngineBridge.writeWav(stereo, 2))
            file to "audio/wav"
        }
    }

    // ---- My Vocals library ----
    // Named vocal files live in vocalsDir as WAV + a small sidecar JSON
    // holding the preset/adjustments they were saved with, so loading
    // one into a song brings its sound back exactly.

    private fun vocalSidecar(fileName: String): File =
        File(vocalsDir(), fileName.removeSuffix(".wav") + ".vocal.json")

    private fun saveVocalSidecar(fileName: String) {
        try {
            val holder = Project(name = "vocal-library-entry")
            val songClip = project.vocalClips
                .firstOrNull { it.fileName == fileName }
            holder.vocalClips.add(
                VocalClip(
                    fileName, 0, vocalPreset, 0.9f, vocalParams.copy(),
                    effectStack = songClip?.effectStack
                        ?.map { it.copy() } ?: emptyList(),
                    bakedTake = songClip?.bakedTake ?: false
                )
            )
            vocalSidecar(fileName).writeText(EngineBridge.saveProject(holder))
        } catch (e: Exception) {
            // Sidecar is a bonus; the WAV itself is the library entry.
        }
    }

    /** Saved preset/adjustments/stack for a library vocal, if any. */
    private fun loadVocalSidecar(fileName: String): VocalClip? {
        val sidecar = vocalSidecar(fileName)
        if (!sidecar.exists()) return null
        return try {
            EngineBridge.loadProject(sidecar.readText())
                .vocalClips.firstOrNull()
        } catch (e: Exception) {
            null
        }
    }

    private fun myVocalFiles(): List<File> =
        vocalsDir().listFiles { file -> file.name.endsWith(".wav") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    private fun showMyVocals(loadToRowIndex: Int? = null) {
        simpleDialog(
            "My Vocals",
            "Your saved vocal recordings. Preview them live, load one " +
                "into the song with its adjustments, rename, export, or " +
                "delete. Originals are never changed by tweaking."
        ) { controls, dialog ->
            addBigStopVocals(controls)
            controls.addView(btn("Save Current Vocal With A Name", 18f) {
                dialog.dismiss()
                saveCurrentVocalNamed()
            })
            controls.addView(btn("Import a Vocal File ▾", 18f) {
                dialog.dismiss()
                pickImportFile(ImportPurpose.VOCAL_AUDIO)
            })
            val files = myVocalFiles()
            if (files.isEmpty()) {
                controls.addView(hint("No vocals saved yet. Record one first."))
            }
            for (file in files) {
                val seconds = try {
                    val audio = vocalAudio[file.name]
                        ?: EngineBridge.readWav(file.readBytes())
                            .also { vocalAudio[file.name] = it }
                    audio.size / AudioPlayer.SAMPLE_RATE
                } catch (e: Exception) {
                    0
                }
                val saved = loadVocalSidecar(file.name)
                controls.addView(label(
                    "${file.name.removeSuffix(".wav")}  ·  ${seconds}s" +
                        (saved?.let {
                            "  ·  " + if (it.effectStack.isNotEmpty()) {
                                "${it.effectStack.size} voice layer(s)"
                            } else Names.vocalPreset(it.preset)
                        } ?: ""),
                    17f, bold = true
                ))
                val previewButton = btn(
                    if (previewPlaying && previewFileName == file.name) {
                        "■ Stop Vocals"
                    } else "▶ Preview",
                    16f
                ) { button ->
                    if (previewPlaying && previewFileName == file.name) {
                        stopAllVocals()
                        button.text = "▶ Preview"
                    } else {
                        previewLibraryVocal(file.name)
                        button.text = "■ Stop Vocals"
                    }
                }
                controls.addView(row(
                    previewButton,
                    btn(
                        if (loadToRowIndex != null) "Load Onto This Row"
                        else "Load Into Song", 16f
                    ) {
                        dialog.dismiss()
                        loadLibraryVocalIntoSong(file.name, loadToRowIndex)
                    }
                ))
                val renameButton = btn(
                    "✎ Rename: ${file.name.removeSuffix(".wav")}", 18f
                ) {
                    dialog.dismiss()
                    renameLibraryVocal(file.name)
                }
                renameButton.setTypeface(renameButton.typeface, Typeface.BOLD)
                renameButton.minHeight = dp(64)
                renameButton.minimumHeight = dp(64)
                renameButton.gravity =
                    Gravity.CENTER_VERTICAL or Gravity.START
                controls.addView(renameButton)
                controls.addView(row(
                    btn("Export WAV", 16f) { exportLibraryVocal(file) },
                    btn("Delete", 16f) {
                        dialog.dismiss()
                        deleteLibraryVocal(file.name)
                    }
                ))
            }
        }
    }

    private fun saveCurrentVocalNamed() {
        val fileName = lastVocalFile
        if (fileName == null) {
            setStatus("Record or load a vocal first, then save it with a name.")
            return
        }
        loadVocalCache()
        val input = vocalAudio[fileName]
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        showTextInput(
            "Name this vocal",
            fileName.removeSuffix(".wav"),
            false
        ) { name ->
            val clean = safeFileName(name)
            val newName = uniqueMediaName(vocalsDir(), "$clean.wav")
            try {
                val namedFile = File(vocalsDir(), newName)
                namedFile.writeBytes(EngineBridge.writeWav(input, 1))
                vocalAudio[newName] = input
                lastVocalFile = newName
                saveVocalSidecar(newName)
                val folderWords = copyToChosenFolder(SaveKind.VOCALS, namedFile)
                setStatus(
                    "Saved in My Vocals as \"$newName\" with its " +
                        "${Names.vocalPreset(vocalPreset)} adjustments." +
                        if (folderWords.isEmpty()) "" else " $folderWords."
                )
            } catch (e: Exception) {
                setStatus("Saving the vocal failed: ${e.message}")
            }
        }
    }

    private fun previewLibraryVocal(fileName: String) {
        captureVoiceUndo()
        lastVocalFile = fileName
        val saved = loadVocalSidecar(fileName)
        if (saved != null) {
            vocalPreset = saved.preset
            vocalParams = saved.params.copy()
        }
        playVocalWithChain(
            fileName, { vocalPreset }, { vocalParams },
            clipProvider = { saved }
        )
    }

    private fun loadLibraryVocalIntoSong(
        fileName: String, loadToRowIndex: Int? = null
    ) {
        captureVoiceUndo()
        lastVocalFile = fileName
        loadVocalCache()
        val saved = loadVocalSidecar(fileName)
        if (saved != null) {
            vocalPreset = saved.preset
            vocalParams = saved.params.copy()
        }
        VocalGridRows.ensure(project)
        val rowIndex = (loadToRowIndex ?: selectedVocalRowIndex)
            .coerceIn(0, project.vocalRows.size - 1)
        val row = project.vocalRows[rowIndex]
        // Its saved adjustments become this row's boxes.
        row.preset = vocalPreset
        if (row.params !== vocalParams) row.params = vocalParams.copy()
        val existing = project.vocalClips.firstOrNull { it.fileName == fileName }
        val clip = existing ?: VocalClip(
            fileName, vocalStartBar, vocalPreset, 0.9f,
            vocalParams.copy(),
            name = fileName.removeSuffix(".wav")
        ).also { project.vocalClips.add(it) }
        vocalAudio[fileName]?.let { audio ->
            clip.durationSteps = VocalGridRows.durationStepsFor(
                project, audio.size / AudioPlayer.SAMPLE_RATE.toDouble()
            )
        }
        if (saved != null &&
            (saved.effectStack.isNotEmpty() || saved.bakedTake)
        ) {
            // Its saved layers come back with it, in order.
            clip.effectStack = saved.effectStack.map { it.copy() }
            clip.bakedTake = saved.bakedTake
        }
        VocalGridRows.moveBlock(
            project, clip, rowIndex,
            (vocalStartBar * project.stepsPerBar).toDouble()
        )
        selectedVocalRowIndex = rowIndex
        refreshPlayerMedia()
        scheduleAutosave()
        showTab(Tab.VOCAL)
        setStatus(
            "\"${fileName.removeSuffix(".wav")}\" is on vocal row " +
                "\"${row.name}\" at bar ${vocalStartBar + 1} with its " +
                "saved adjustments. Tweak the sliders while it plays " +
                "to change it live."
        )
    }

    private fun renameLibraryVocal(fileName: String) {
        showTextInput("Rename vocal", fileName.removeSuffix(".wav"), false) { name ->
            val clean = safeFileName(name)
            if (clean.isEmpty()) return@showTextInput
            val newName = uniqueMediaName(vocalsDir(), "$clean.wav")
            try {
                val oldFile = File(vocalsDir(), fileName)
                val newFile = File(vocalsDir(), newName)
                if (!oldFile.renameTo(newFile)) {
                    newFile.writeBytes(oldFile.readBytes())
                    oldFile.delete()
                }
                val oldSidecar = vocalSidecar(fileName)
                if (oldSidecar.exists()) {
                    oldSidecar.renameTo(vocalSidecar(newName))
                }
                copyVocalToFolderLater(newFile)
                vocalAudio.remove(fileName)?.let { vocalAudio[newName] = it }
                if (lastVocalFile == fileName) lastVocalFile = newName
                for (clip in project.vocalClips) {
                    if (clip.fileName == fileName) {
                        clip.fileName = newName
                        clip.name = newName.removeSuffix(".wav")
                    }
                }
                refreshPlayerMedia()
                scheduleAutosave()
                setStatus("Renamed to \"$newName\".")
                showMyVocals()
            } catch (e: Exception) {
                setStatus("Renaming failed: ${e.message}")
            }
        }
    }

    private fun exportLibraryVocal(file: File) {
        runExport("the vocal \"${file.name}\"", SaveKind.VOCALS) {
            val out = File(exportsDir(), file.name)
            out.writeBytes(file.readBytes())
            out to "audio/wav"
        }
    }

    private fun deleteLibraryVocal(fileName: String) {
        val inSong = project.vocalClips.any { it.fileName == fileName }
        showConfirm(
            "Delete this vocal?",
            "Delete \"${fileName.removeSuffix(".wav")}\" from My Vocals for good?" +
                if (inSong) " It is in this song, so it will come out of the song too."
                else "",
            "Yes, delete it"
        ) {
            try {
                File(vocalsDir(), fileName).delete()
                vocalSidecar(fileName).delete()
                vocalAudio.remove(fileName)
                project.vocalClips.removeAll { it.fileName == fileName }
                if (lastVocalFile == fileName) lastVocalFile = null
                refreshPlayerMedia()
                scheduleAutosave()
                if (currentTab == Tab.VOCAL) refreshContent()
                setStatus("Vocal deleted.")
            } catch (e: Exception) {
                setStatus("Deleting failed: ${e.message}")
            }
        }
    }

    private fun saveMyVocalVersion() {
        val suggested = currentUserPresetName
            ?: "${Names.vocalPreset(vocalPreset)} (mine)"
        showTextInput("Name your voice preset", suggested, false) { name ->
            try {
                EngineBridge.saveUserPreset(project, name, vocalPreset, vocalParams)
                currentUserPresetName = name
                applyVocalTweaksToClip()
                savePreferences()
                scheduleAutosave()
                setStatus(
                    "Saved your voice preset \"$name\". It is in the vocal preset " +
                        "drop-down, and it is saved inside this song."
                )
                if (currentTab == Tab.VOCAL) refreshContent()
            } catch (e: Exception) {
                setStatus("Your voice preset could not be saved: ${e.message}")
            }
        }
    }

    /**
     * Pop-up adjustment panel for the chosen preset: big sliders with plain
     * labels and values. Opens when a preset is chosen; tweaks apply live
     * to the current vocal clip and to preview playback.
     */
    /**
     * Pitch slider, obvious and first in every vocal adjustment
     * surface: whole voice higher/lower in notes (semitones),
     * -12..+12. Heard live while the vocal plays (preview and song
     * both read the params every block) and saved with the clip.
     * High scream presets start partway up; this moves from there.
     */
    private fun vocalPitchSlider(): View = sliderRow(
        "Pitch",
        ((vocalParams.pitchShift + 12) / 24 * 100).roundToInt(),
        { percent ->
            val semis = (percent / 100.0 * 24 - 12).roundToInt()
            when {
                semis == 0 -> "Normal"
                semis > 0 -> "+$semis higher"
                else -> "$semis lower"
            }
        }
    ) { percent ->
        vocalParams.pitchShift =
            (percent / 100.0 * 24 - 12).roundToInt().toDouble()
        applyVocalTweaksToClip()
    }

    /** Tone slider, next to Pitch: dark <-> bright, heard live. */
    private fun vocalToneSlider(): View = sliderRow(
        "Tone",
        ((vocalParams.toneEq + 1) * 50).roundToInt(),
        { percent ->
            when {
                percent < 40 -> "Darker"
                percent > 60 -> "Brighter"
                else -> "Original"
            }
        }
    ) { percent ->
        vocalParams.toneEq = (percent / 50f - 1f).coerceIn(-1f, 1f)
        applyVocalTweaksToClip()
    }

    /** Formant (voice size) slider, next to Pitch. Heard live. */
    private fun vocalFormantSlider(): View = sliderRow(
        "Formant",
        ((vocalParams.formantShift + 6) / 12 * 100).roundToInt(),
        { percent ->
            val semis = (percent / 100.0 * 12 - 6).roundToInt()
            when {
                semis == 0 -> "Normal size"
                semis > 0 -> "+$semis smaller"
                else -> "$semis bigger"
            }
        }
    ) { percent ->
        vocalParams.formantShift =
            (percent / 100.0 * 12 - 6).roundToInt().toDouble()
        applyVocalTweaksToClip()
    }

    /**
     * Pitch correction, plain and big (generic name only): snap the
     * voice to a key + scale. Strength = how far notes snap, Speed
     * = natural easing to hard-tune robot instant snap, Formant
     * keep = voice size stays put. Heard live, works on a row or on
     * one stack layer, and bakes with the stack.
     */
    private fun addPitchCorrectionControls(
        add: (View) -> Unit,
        params: VocalParams,
        onChange: () -> Unit,
        onChoice: () -> Unit = onChange
    ) {
        add(label("Pitch Correction — snap to key + scale", 18f, bold = true))
        add(hint(
            "Sing a little off and it pulls each note toward the " +
                "key. Slow speed sounds natural; fast speed is the " +
                "hard robot snap. Set the key to your song's key."
        ))
        add(sliderRow(
            "Snap strength",
            (params.correctionStrength * 100).roundToInt(),
            { percent -> if (percent == 0) "Off" else "$percent%" }
        ) { percent ->
            params.correctionStrength = percent / 100f
            onChange()
        })
        add(sliderRow(
            "Snap speed",
            (params.correctionSpeed * 100).roundToInt(),
            { percent ->
                when {
                    percent < 25 -> "Natural"
                    percent < 60 -> "Smooth"
                    percent < 90 -> "Fast"
                    else -> "Hard robot"
                }
            }
        ) { percent ->
            params.correctionSpeed = percent / 100f
            onChange()
        })
        fun keyText(): String =
            "Key: ${Names.ROOT_NAMES[params.correctionKey.coerceIn(0, 11)]} ▾"
        fun scaleText(): String =
            "Scale: ${params.correctionScale.displayName} ▾"
        add(row(
            btn(keyText(), 17f) { button ->
                showChoice(
                    "Song key for pitch correction",
                    Names.ROOT_NAMES
                ) { index ->
                    params.correctionKey = index
                    (button as? Button)?.text = keyText()
                    onChange()
                    setStatus(
                        "Pitch correction key: " +
                            "${Names.ROOT_NAMES[index]} " +
                            params.correctionScale.displayName +
                            " — heard right away."
                    )
                }
            },
            btn(scaleText(), 17f) { button ->
                showChoice(
                    "Scale to snap to",
                    CorrectionScale.values().map { it.displayName }
                ) { index ->
                    params.correctionScale =
                        CorrectionScale.values()[index]
                    params.correctionMinor =
                        params.correctionScale ==
                            CorrectionScale.MINOR ||
                        params.correctionScale ==
                            CorrectionScale.HARMONIC_MINOR ||
                        params.correctionScale ==
                            CorrectionScale.MELODIC_MINOR ||
                        params.correctionScale ==
                            CorrectionScale.MINOR_PENTATONIC
                    (button as? Button)?.text = scaleText()
                    onChange()
                    setStatus(
                        "Pitch correction scale: " +
                            "${params.correctionScale.displayName} " +
                            "in ${Names.ROOT_NAMES[params.correctionKey]}" +
                            " — heard right away."
                    )
                }
            }
        ))
        val formantButton = btn(
            "Formant keep (voice size stays): " +
                if (params.correctionFormantKeep) "On" else "Off",
            17f
        ) { button ->
            params.correctionFormantKeep = !params.correctionFormantKeep
            (button as? Button)?.text =
                "Formant keep (voice size stays): " +
                    if (params.correctionFormantKeep) "On" else "Off"
            setButtonActive(button as Button, params.correctionFormantKeep)
            onChange()
            setStatus(
                if (params.correctionFormantKeep) {
                    "Formant keep on: pitch snaps, voice size stays."
                } else {
                    "Formant keep off: voice size travels with " +
                        "the correction."
                }
            )
        }
        setButtonActive(formantButton, params.correctionFormantKeep)
        add(formantButton)
        add(btn("Pitch correction preset ▾", 17f) {
            showChoice(
                "Pitch correction presets",
                StudioTools.CORRECTION_PRESET_NAMES
            ) { index ->
                StudioTools.applyCorrectionPreset(params, index)
                onChoice()
                setStatus(
                    "Pitch correction: " +
                        "${StudioTools.CORRECTION_PRESET_NAMES[index]}" +
                        " — heard right away. Key and scale stay yours."
                )
            }
        })
    }

    /**
     * Chorus / Delay / Reverb / Ring Mod / Bitcrush, each its own
     * live slider (Dec 18). The slider starts where the preset /
     * Space / Metal already puts it; moving it makes that one
     * effect hers alone, the others stay as they were.
     */
    private fun addVocalEffectAmountSliders(add: (View) -> Unit) {
        val amounts = VocalChain.effectAmounts(vocalPreset, vocalParams)
        fun amountSlider(
            name: String, start: Float, set: (Float) -> Unit
        ) {
            add(sliderRow(
                name, (start * 100).roundToInt(), { "$it%" }
            ) { percent ->
                set(percent / 100f)
                applyVocalTweaksToClip()
            })
        }
        amountSlider("Chorus", amounts.chorus) {
            vocalParams.chorusAmount = it
        }
        amountSlider("Delay echo", amounts.delay) {
            vocalParams.delayAmount = it
        }
        amountSlider("Reverb", amounts.reverb) {
            vocalParams.reverbAmount = it
        }
        amountSlider("Ring mod", amounts.ringMod) {
            vocalParams.ringModAmount = it
        }
        amountSlider("Bitcrush", amounts.bitcrush) {
            vocalParams.bitcrushAmount = it
        }
    }

    /**
     * Voice Pitcher panel (Bunny, Dec 18): pitch + formant together
     * (Feminine / Masculine / Childlike / Monster and more), and in
     * this ONE panel ALL the other adjustments too — the full
     * aggrotech / industrial / hellektro chain: distortion kind +
     * drive, scream cluster, chorus, reverb, delay, ring-mod,
     * bitcrush, tone/EQ, gate, cleanup, pitch correction — every
     * knob its own live control, heard while the vocal plays.
     * Works on the vocal row, or on ONE Voice Layers stack layer
     * (then Mix is that layer's amount), so it layers and bakes
     * like every other preset. Original recording never changed.
     */
    private fun showVoicePitcherPanel(
        layerClip: VocalClip? = null,
        layer: VocalEffectLayer? = null
    ) {
        layerAdjustClip = layerClip
        layerAdjustLayer = layer
        captureVoiceUndo()
        val params = vocalParams
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label(
            if (layer != null) {
                "Voice Pitcher — layer \"${layer.name}\""
            } else "Voice Pitcher",
            20f, bold = true
        ))
        column.addView(hint(
            "Change how high or low and how big or small the voice " +
                "sounds — Feminine, Masculine, Childlike, Monster, " +
                "or the aggrotech / hellektro / harsh chains. " +
                "Presets are starting points: every knob below is " +
                "yours, heard live while the vocal plays." +
                if (layer != null) {
                    " These knobs change ONLY this layer; Mix blends " +
                        "it with what came into it."
                } else {
                    " To blend it with the original, put it in " +
                        "Voice Layers and use that layer's Mix."
                }
        ))
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        fun pct(name: String, get: () -> Float, set: (Float) -> Unit) {
            controls.addView(sliderRow(
                name, (get() * 100).roundToInt(), { "$it%" }
            ) { set(it / 100f); applyVocalTweaksToClip() })
        }
        // Starting points, big and plain.
        controls.addView(label(
            "Voice Pitcher starting points", 18f, bold = true
        ))
        controls.addView(btn(
            "Voice Pitcher preset: " +
                "${Names.vocalPreset(vocalPreset)} ▾", 18f
        ) {
            showChoice(
                "Voice Pitcher — pick a starting point",
                VoicePitcher.PRESETS.map { Names.vocalPreset(it) }
            ) { index ->
                val preset = VoicePitcher.PRESETS[index]
                captureVoiceUndo()
                vocalPreset = preset
                GridVocalPanel.copyParamsInto(
                    vocalParams, VocalChain.paramsFor(preset)
                )
                currentUserPresetName = null
                if (layer != null) layer.name = preset.displayName
                applyVocalTweaksToClip()
                savePreferences()
                setStatus(
                    "${Names.vocalPreset(preset)} — play the vocal " +
                        "and move Pitch, Formant and Breathiness " +
                        "until it sounds right. Heard right away."
                )
                dialog.dismiss()
                showVoicePitcherPanel(layerClip, layer)
            }
        })
        if (VoicePitcher.isVoicePitcher(vocalPreset)) {
            controls.addView(hint(
                VoicePitcher.description(vocalPreset)
            ))
        }
        // The Voice Pitcher knobs themselves.
        controls.addView(label(
            "Pitch, size and breath (heard live)", 18f, bold = true
        ))
        controls.addView(vocalPitchSlider())
        controls.addView(hint(
            "Pitch: whole voice higher or lower, in notes."
        ))
        controls.addView(vocalFormantSlider())
        controls.addView(hint(
            "Formant: voice size — smaller and higher, or bigger " +
                "and darker, without changing the pitch. Pitch " +
                "and Formant together are what change the voice."
        ))
        pct("Breathiness", { params.breathiness }) {
            params.breathiness = it
        }
        controls.addView(hint(
            "Breathiness: airy breath around the voice. More is " +
                "softer and closer; none is clean and solid."
        ))
        if (layer != null) {
            controls.addView(sliderRow(
                "Mix (this layer)",
                (layer.mix * 100).roundToInt(), { "$it%" }
            ) { percent ->
                layer.mix = percent / 100f
                scheduleAutosave()
            })
            controls.addView(hint(
                "Mix: how much of this layer you hear against what " +
                    "came into it. 100% is the full change."
            ))
        }
        controls.addView(vocalToneSlider())
        controls.addView(hint("Tone / EQ: darker to brighter."))
        // The full chain, in this same panel.
        controls.addView(label(
            "Distortion and scream", 18f, bold = true
        ))
        pct("Distortion drive", { params.distortionAmount }) {
            params.distortionAmount = it
        }
        controls.addView(btn(
            "Distortion kind: ${params.distortionType.displayName} ▾",
            17f
        ) { button ->
            showChoice(
                "Vocal distortion kind",
                DistortionType.values().map { it.displayName }
            ) { index ->
                params.distortionType = DistortionType.values()[index]
                (button as? Button)?.text =
                    "Distortion kind: " +
                        "${params.distortionType.displayName} ▾"
                applyVocalTweaksToClip()
            }
        })
        pct("Grit", { params.grit }) { params.grit = it }
        pct("Cluster (scream copies)", { params.cluster }) {
            params.cluster = it
        }
        controls.addView(hint(
            "Cluster: pitched copies above and below — the scream " +
                "and hellektro sound."
        ))
        pct("Monster (deep copy)", { params.monster }) {
            params.monster = it
        }
        pct("Words (clarity)", { params.words }) { params.words = it }
        controls.addView(label(
            "Chorus, echo, reverb, ring, crush — each its own",
            18f, bold = true
        ))
        addVocalEffectAmountSliders { controls.addView(it) }
        pct("Metal", { params.metal }) { params.metal = it }
        pct("Space (echo + reverb)", { params.space }) {
            params.space = it
        }
        controls.addView(label("More effects", 18f, bold = true))
        pct("Harmonizer (third/fifth/octave copies)",
            { params.harmonizer }) { params.harmonizer = it }
        pct("Vocoder (true filterbank)", { params.vocoderAmount }) {
            params.vocoderAmount = it
        }
        pct("Flanger", { params.flanger }) { params.flanger = it }
        pct("Phaser", { params.phaser }) { params.phaser = it }
        pct("Telephone", { params.telephone }) { params.telephone = it }
        pct("Megaphone", { params.megaphone }) { params.megaphone = it }
        pct("Whisper enhancer (air)", { params.whisperEnhance }) {
            params.whisperEnhance = it
        }
        pct("Growl enhancer (low weight)", { params.growlEnhance }) {
            params.growlEnhance = it
        }
        pct("Stutter", { params.stutter }) { params.stutter = it }
        controls.addView(btn(
            "Reverse vocal: ${if (params.reverse) "Yes" else "No"} ▾",
            17f
        ) { button ->
            showChoice("Play the vocal backwards?", listOf("Yes", "No")) {
                index ->
                params.reverse = index == 0
                (button as? Button)?.text =
                    "Reverse vocal: " +
                        "${if (params.reverse) "Yes" else "No"} ▾"
                applyVocalTweaksToClip()
            }
        })
        controls.addView(label("Cleanup and gate", 18f, bold = true))
        pct("Noise gate", { params.gateAmount }) {
            params.gateAmount = it
        }
        pct("De-esser (tame harsh S sounds)", { params.deEss }) {
            params.deEss = it
        }
        pct("Breath reducer", { params.breathReduce }) {
            params.breathReduce = it
        }
        pct("Hum remover (50/60 Hz)", { params.humRemove }) {
            params.humRemove = it
        }
        pct("Mouth-click reducer", { params.clickReduce }) {
            params.clickReduce = it
        }
        controls.addView(btn(
            "Loudness normalize: " +
                "${if (params.normalize) "Yes" else "No"} ▾", 17f
        ) { button ->
            showChoice("Normalize vocal loudness?", listOf("Yes", "No")) {
                index ->
                params.normalize = index == 0
                (button as? Button)?.text =
                    "Loudness normalize: " +
                        "${if (params.normalize) "Yes" else "No"} ▾"
                applyVocalTweaksToClip()
            }
        })
        addPitchCorrectionControls(
            add = { controls.addView(it) },
            params = params,
            onChange = { applyVocalTweaksToClip() }
        )
        controls.addView(btn("Voice safety — read before screaming", 17f) {
            showVoiceSafety()
        })
        val playButton = btn(
            if (layer != null) "▶ Play Whole Stack"
            else "▶ Play Vocal With Voice Pitcher", 18f
        ) {
            val fileName = layerClip?.fileName ?: lastVocalFile
            if (fileName == null) {
                setStatus(
                    "Record your voice first, then you can hear it " +
                        "with Voice Pitcher."
                )
            } else {
                playVocalWithChain(
                    fileName, { vocalPreset }, { vocalParams },
                    clipProvider = { layerClip ?: currentVocalClip() }
                )
                setStatus(
                    "Playing — move any knob and hear it change " +
                        "right away."
                )
            }
        }
        playButton.minHeight = dp(64)
        playButton.minimumHeight = dp(64)
        column.addView(playButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(64)
        ).apply { setMargins(0, dp(8), 0, dp(6)) })
        addBigStopVocals(column)
        column.addView(row(
            btn("Reset To Preset", 17f) {
                resetVoiceToPreset()
                dialog.dismiss()
                showVoicePitcherPanel(layerClip, layer)
            },
            btn("Undo Changes", 17f) {
                undoVoiceChanges()
                dialog.dismiss()
                showVoicePitcherPanel(layerClip, layer)
            }
        ))
        val closeButton = btn(
            if (layer != null) "Done — back to layers" else "Close",
            18f
        ) {
            dialog.dismiss()
            layerAdjustClip = null
            layerAdjustLayer = null
            savePreferences()
            scheduleAutosave()
            if (layerClip != null) showVocalStackPanel(layerClip)
            else if (currentTab == Tab.VOCAL) refreshContent()
        }
        column.addView(closeButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(60)
        ))
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    private fun showVocalAdjustPanel(
        layerClip: VocalClip? = null,
        layer: VocalEffectLayer? = null
    ) {
        layerAdjustClip = layerClip
        layerAdjustLayer = layer
        captureVoiceUndo()
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        val titleName = currentUserPresetName ?: Names.vocalPreset(vocalPreset)
        column.addView(label(
            if (layer != null) "Adjust this layer: ${layer.name}"
            else "Adjust: $titleName", 20f, bold = true
        ))
        if (layer != null) {
            column.addView(hint(
                "These sliders change ONLY this layer. Play the whole " +
                    "stack and move them — heard right away."
            ))
        }
        column.addView(hint(Names.vocalPresetDescription(vocalPreset)))
        column.addView(btn(
            "🎙 Voice Pitcher — pitch, size, breath + full chain ▾",
            18f
        ) {
            dialog.dismiss()
            showVoicePitcherPanel(layerClip, layer)
        })

        val sliders = LinearLayout(this)
        sliders.orientation = LinearLayout.VERTICAL
        sliders.addView(vocalPitchSlider())
        sliders.addView(hint(
            "Pitch: whole voice higher or lower, in notes. " +
                "Move it while the vocal plays — heard right away."
        ))
        sliders.addView(vocalToneSlider())
        sliders.addView(hint("Tone: darker to brighter. Heard right away too."))
        sliders.addView(vocalFormantSlider())
        sliders.addView(hint(
            "Formant: voice size — bigger and darker, or smaller and " +
                "higher, without changing the pitch."
        ))
        sliders.addView(sliderRow(
            "Breathiness",
            (vocalParams.breathiness * 100).roundToInt(), { "$it%" }
        ) { percent ->
            vocalParams.breathiness = percent / 100f
            applyVocalTweaksToClip()
        })
        sliders.addView(hint(
            "Breathiness: airy breath around the voice (Voice Pitcher)."
        ))
        sliders.addView(
            sliderRow(
                "Distortion",
                (vocalParams.distortionAmount * 100).roundToInt(),
                { "$it%" }
            ) {
                vocalParams.distortionAmount = it / 100f
                applyVocalTweaksToClip()
            }
        )
        sliders.addView(btn(
            "Distortion kind: ${vocalParams.distortionType.displayName} ▾",
            17f
        ) { button ->
            showChoice(
                "Vocal distortion kind",
                DistortionType.values().map { it.displayName }
            ) { index ->
                vocalParams.distortionType = DistortionType.values()[index]
                (button as? Button)?.text =
                    "Distortion kind: " +
                        "${vocalParams.distortionType.displayName} ▾"
                applyVocalTweaksToClip()
            }
        })
        sliders.addView(hint(
            "Distortion kind: Grit, Crunch, Fuzz, Bitcrush, Wavefold, " +
                "Tube Warmth or Harsh Clip."
        ))
        sliders.addView(
            sliderRow("Cluster", (vocalParams.cluster * 100).roundToInt(), { "$it%" }) {
                vocalParams.cluster = it / 100f
                applyVocalTweaksToClip()
            }
        )
        sliders.addView(hint("Cluster: pitched copies above and below your voice."))
        sliders.addView(
            sliderRow("Monster", (vocalParams.monster * 100).roundToInt(), { "$it%" }) {
                vocalParams.monster = it / 100f
                applyVocalTweaksToClip()
            }
        )
        sliders.addView(hint("Monster: a deep copy an octave below. Bigger, darker."))
        sliders.addView(
            sliderRow("Grit", (vocalParams.grit * 100).roundToInt(), { "$it%" }) {
                vocalParams.grit = it / 100f
                applyVocalTweaksToClip()
            }
        )
        sliders.addView(hint("Grit: distortion and bite."))
        sliders.addView(
            sliderRow("Metal", (vocalParams.metal * 100).roundToInt(), { "$it%" }) {
                vocalParams.metal = it / 100f
                applyVocalTweaksToClip()
            }
        )
        sliders.addView(hint("Metal: robotic ring-mod and crushed, crunchy edges."))
        sliders.addView(
            sliderRow("Space", (vocalParams.space * 100).roundToInt(), { "$it%" }) {
                vocalParams.space = it / 100f
                applyVocalTweaksToClip()
            }
        )
        sliders.addView(hint("Space: echo and dark reverb around the voice."))
        sliders.addView(
            sliderRow(
                "Words",
                (EngineBridge.getWords(vocalParams) * 100).roundToInt(),
                { "$it%" }
            ) {
                EngineBridge.setWords(vocalParams, it / 100f)
                applyVocalTweaksToClip()
            }
        )
        sliders.addView(hint("Words: how clear and understandable your words stay."))
        sliders.addView(label(
            "Chorus, echo, reverb, ring, crush — each its own",
            18f, bold = true
        ))
        addVocalEffectAmountSliders { sliders.addView(it) }
        sliders.addView(hint(
            "Each slider starts where the preset puts it. Move one " +
                "and only that effect changes — Space and Metal still " +
                "drive the ones you have not touched."
        ))
        addPitchCorrectionControls(
            add = { sliders.addView(it) },
            params = vocalParams,
            onChange = { applyVocalTweaksToClip() }
        )
        val slidersScroll = ScrollView(this)
        slidersScroll.addView(sliders)
        column.addView(
            slidersScroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val playButton = btn(
            if (layer != null) "▶ Play Whole Stack"
            else "Play Vocal With Effect", 18f
        ) {
            val fileName = layerClip?.fileName ?: lastVocalFile
            if (fileName == null) {
                setStatus("Record your voice first, then you can hear it with the effect.")
            } else {
                playVocalWithChain(
                    fileName, { vocalPreset }, { vocalParams },
                    clipProvider = { layerClip ?: currentVocalClip() }
                )
            }
        }
        column.addView(
            playButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(8), 0, dp(6))
            }
        )
        addBigStopVocals(column)
        column.addView(hint(
            "Play the vocal, then move sliders while it loops — every " +
                "change is heard right away. ■ Stop Vocals stops it at once."
        ))
        column.addView(row(
            btn("Reset To Preset", 17f) { resetVoiceToPreset() },
            btn("Undo Changes", 17f) { undoVoiceChanges() }
        ))
        column.addView(btn("Save Vocals This Way ▾", 18f) { showSaveVocalsThisWay() })
        val saveButton = btn("Save My Version", 18f) { saveMyVocalVersion() }
        column.addView(
            saveButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, 0, 0, dp(6))
            }
        )
        val closeButton = btn(
            if (layer != null) "Done — back to layers" else "Close", 18f
        ) {
            dialog.dismiss()
            layerAdjustClip = null
            layerAdjustLayer = null
            savePreferences()
            scheduleAutosave()
            if (layerClip != null) showVocalStackPanel(layerClip)
            else if (currentTab == Tab.VOCAL) refreshContent()
        }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    // ---- Microphone recording ----

    /**
     * The two vocal choices (V3.5):
     *  - Record Vocals Alone: NO music and NO other vocal tracks
     *    play — silence, unless she turned the alone count-in /
     *    metronome clicks on. Nothing auto-plays after Done either.
     *  - Record Over Music: count-in if on, then the song (music +
     *    other vocal tracks) and the mic start together; Done keeps
     *    the take and replays the song so she hears it in place.
     * Either way Done keeps the take as a new named track; record
     * again for another take over it. Nothing is ever erased.
     */
    private fun onRecordVocalButton(mode: VocalRecordMode) {
        when {
            vocalCountingIn && mode != vocalRecordMode -> setStatus(
                "Already counting in — tap Counting in... (tap to " +
                    "cancel) on that button first."
            )
            vocalCountingIn -> {
                vocalRecordGeneration++
                vocalCountingIn = false
                restoreVocalTakeGuard()
                refreshContent()
                setStatus(
                    "Count-in cancelled. Nothing recorded, and your " +
                        "pattern is exactly as it was."
                )
            }
            recording && mode != vocalRecordMode -> setStatus(
                if (vocalRecordMode == VocalRecordMode.ALONE) {
                    "Already recording vocals alone — tap Done on " +
                        "that button first. The music stays off."
                } else {
                    "Already recording over the music — tap Done " +
                        "on that button first."
                }
            )
            recording -> {
                stopRecording(save = true)
                refreshContent()
            }
            else -> {
                vocalRecordMode = mode
                pendingMicAction = { beginVocalTake(mode) }
                requestRecording()
            }
        }
    }

    /**
     * Put everything back exactly as it was before the vocal take:
     * same pattern on the grid, same step page, same row, same
     * Pattern/Song mode, same mute settings. The only change a
     * take may make is the new vocal track itself.
     */
    private fun restoreVocalTakeGuard() {
        val guard = vocalTakeGuard ?: return
        vocalTakeGuard = null
        applyGridViewState(guard.restoreAfterTake(project))
        player.setPattern(currentPatternIndex)
        // Grid vocal selection back to exactly her own switches.
        player.setPatternVocals(gridVocalOn)
        // Only sync the player's mode while stopped: setMode seeks,
        // and restoring must never jump music that is playing.
        if (!player.playing) player.setMode(modeSong, currentPatternIndex)
    }

    private fun beginVocalTake(mode: VocalRecordMode) {
        if (recording || vocalCountingIn) return
        // Snapshot BEFORE anything plays or stops: this is the
        // pattern/song/view she must get back, exactly.
        vocalTakeGuard = VocalTakeGuard.capture(project, gridViewState())
        autosave()
        vocalRecordMode = mode
        val plan = VocalRecordModes.plan(
            mode,
            countIn = if (mode == VocalRecordMode.ALONE) {
                vocalAloneCountIn
            } else {
                vocalCountIn
            },
            metronome = mode == VocalRecordMode.ALONE && vocalAloneMetronome
        )
        vocalRecordGeneration++
        val generation = vocalRecordGeneration
        // Any vocal preview stops either way, so it cannot leak
        // into the mic or double up with the song.
        stopPreview()
        if (!plan.playMusic) {
            // ALONE: the music stops NOW — before any count-in —
            // and stays off for the whole take. The song's own
            // mute settings are not touched, so exports and later
            // playback are exactly as she left them.
            player.stopTransport()
            updateTransport()
        }
        if (!plan.countIn) {
            startVocalTakeNow(mode)
            return
        }
        vocalCountingIn = true
        refreshContent()
        val beatMs = VocalRecordModes.beatMs(project.bpm)
        setStatus(
            if (mode == VocalRecordMode.ALONE) {
                "Count-in... then silence, no music. Get ready to sing!"
            } else {
                "Count-in... headphones on, get ready to sing!"
            }
        )
        for (beat in 0 until VocalRecordModes.COUNT_IN_BEATS) {
            handler.postDelayed({
                if (generation != vocalRecordGeneration || !vocalCountingIn) {
                    return@postDelayed
                }
                previewNote(InstrumentId.RIM, if (beat == 0) 84 else 72)
                setStatus(
                    "Count-in: ${beat + 1} of " +
                        "${VocalRecordModes.COUNT_IN_BEATS}..."
                )
            }, beat * beatMs)
        }
        handler.postDelayed({
            if (generation != vocalRecordGeneration || !vocalCountingIn) {
                return@postDelayed
            }
            vocalCountingIn = false
            startVocalTakeNow(mode)
        }, VocalRecordModes.COUNT_IN_BEATS * beatMs)
    }

    private fun startVocalTakeNow(mode: VocalRecordMode) {
        vocalRecordMode = mode
        val plan = VocalRecordModes.plan(
            mode,
            countIn = if (mode == VocalRecordMode.ALONE) {
                vocalAloneCountIn
            } else {
                vocalCountIn
            },
            metronome = mode == VocalRecordMode.ALONE && vocalAloneMetronome
        )
        pendingVocalTrackAdd = true
        pendingVocalAlone = !plan.playMusic
        // The take lands on the chosen vocal row, at the playhead
        // (or the chosen start bar when nothing is playing).
        VocalGridRows.ensure(project)
        pendingRecordRowIndex = selectedVocalRowIndex
            .coerceIn(0, project.vocalRows.size - 1)
        pendingRecordStep = if (player.playing) {
            floor(player.currentStep).coerceAtLeast(0.0)
        } else {
            (vocalStartBar * project.stepsPerBar).toDouble()
        }
        vocalMetronomeBeat = -1
        stopPreview()
        if (plan.playMusic) {
            // Hear everything she is singing over: music + other
            // takes. Playback-only override — her saved mute
            // settings and Pattern/Song mode are NOT changed, so
            // the grid she returns to is exactly the one she left.
            // (The old code flipped mode to Song and unmuted both
            // sides for good: returning to the grid, a different
            // pattern was playing and her mutes were gone.)
            if (project.blocks.isNotEmpty()) {
                player.playForRecordingOver(
                    vocalStartBar, project.stepsPerBar,
                    songMode = true, patternIdx = currentPatternIndex
                )
            } else {
                // No song blocks: this grid pattern cycles and the
                // other takes play with it while she records. Her
                // own grid switches are restored after the take.
                player.setPatternVocals(project.vocalClips.indices.toSet())
                player.playForRecordingOver(
                    0, project.stepsPerBar,
                    songMode = false, patternIdx = currentPatternIndex
                )
            }
        } else {
            // ALONE: no music, no other vocals. Transport stays
            // stopped; only the optional metronome clicks may sound.
            player.stopTransport()
        }
        updateTransport()
        startRecording()
        if (!recording) {
            pendingVocalTrackAdd = false
            pendingVocalAlone = false
            player.stopTransport()
            restoreVocalTakeGuard()
            updateTransport()
            refreshContent()
            return
        }
        refreshContent()
        setStatus(
            when {
                plan.playMusic ->
                    "Sing! Music and your other vocal tracks are " +
                        "playing. Tap Done — keep this take when finished."
                plan.metronome ->
                    "Sing! No music — just the metronome clicks. " +
                        "Tap Done — keep this take when finished."
                else ->
                    "Sing! No music is playing — silence, just your " +
                        "voice. Tap Done — keep this take when finished."
            }
        )
    }

    /** A finished vocal take becomes its own named track in the song. */
    private fun addRecordedVocalAsTrack(fileName: String, alone: Boolean) {
        val name = VocalTracks.nextTakeName(project)
        VocalGridRows.ensure(project)
        val rowIndex = pendingRecordRowIndex
            .coerceIn(0, project.vocalRows.size - 1)
        val row = project.vocalRows[rowIndex]
        // Her current voice choice becomes this row's boxes.
        row.preset = vocalPreset
        if (row.params !== vocalParams) row.params = vocalParams.copy()
        val clip = VocalClip(
            fileName = fileName,
            startBar = vocalStartBar,
            preset = vocalPreset,
            volume = row.volume,
            params = vocalParams.copy(),
            name = name
        )
        vocalAudio[fileName]?.let { audio ->
            clip.durationSteps = VocalGridRows.durationStepsFor(
                project, audio.size / AudioPlayer.SAMPLE_RATE.toDouble()
            )
        }
        project.vocalClips.add(clip)
        VocalGridRows.moveBlock(project, clip, rowIndex, pendingRecordStep)
        selectedVocalRowIndex = rowIndex
        loadVocalCache()
        player.refreshVocals(vocalAudio)
        // Done means STOP — alone or over music. Nothing blasts on
        // while she names the take, and nothing auto-plays a
        // different pattern at her. Her grid, mode and mutes come
        // back exactly; she presses Play herself.
        player.stopTransport()
        stopPreview()
        restoreVocalTakeGuard()
        // Autosave right now: the take and the untouched song are
        // saved before the name box even opens.
        autosave()
        updateTransport()
        setStatus(
            "\"$name\" kept on vocal row \"${row.name}\" at step " +
                "${floor(pendingRecordStep).toInt() + 1}. Your pattern \"${pattern.name}\" " +
                "is exactly as you left it. Nothing is playing — " +
                "tap ▶ Play Vocals + Music to hear it with the music, " +
                "or record another take."
        )
        showNameVocalTrackDialog(clip, justRecorded = true)
    }

    /**
     * Name box when a take is done (and for renaming later): type a
     * name, tap Save. The track name and its saved file in My Vocals
     * both take the name. Cancel keeps the name it already has —
     * a take is never lost by not naming it.
     */
    private fun showNameVocalTrackDialog(
        clip: VocalClip,
        justRecorded: Boolean = false
    ) {
        val index = project.vocalClips.indexOf(clip)
        showTextInput(
            if (justRecorded) {
                "Name this vocal track — Save"
            } else {
                "Rename vocal track — Save"
            },
            VocalTracks.displayName(clip, maxOf(0, index)),
            false
        ) { name ->
            applyVocalTrackName(clip, name)
            autosave()
            refreshContent()
            setStatus(
                "Vocal track saved as \"${clip.name}\". " +
                    "It is in My Vocals with that name too."
            )
        }
    }

    /** Track name + its My Vocals file name, kept in step. */
    private fun applyVocalTrackName(clip: VocalClip, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        clip.name = clean
        val shared = project.vocalClips.any {
            it !== clip && it.fileName == clip.fileName
        }
        val oldFile = File(vocalsDir(), clip.fileName)
        if (!shared && oldFile.exists()) {
            val newName = uniqueMediaName(
                vocalsDir(), safeFileName(clean) + ".wav"
            )
            if (newName != clip.fileName) {
                val newFile = File(vocalsDir(), newName)
                val moved = oldFile.renameTo(newFile) || try {
                    newFile.writeBytes(oldFile.readBytes())
                    oldFile.delete()
                    true
                } catch (e: Exception) {
                    false
                }
                if (moved) {
                    val oldSidecar = vocalSidecar(clip.fileName)
                    if (oldSidecar.exists()) {
                        oldSidecar.renameTo(vocalSidecar(newName))
                    }
                    vocalAudio.remove(clip.fileName)?.let {
                        vocalAudio[newName] = it
                    }
                    if (lastVocalFile == clip.fileName) {
                        lastVocalFile = newName
                    }
                    clip.fileName = newName
                    refreshPlayerMedia()
                }
            }
        }
        scheduleAutosave()
    }

    private fun requestRecording() {
        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            val pending = pendingMicAction
            pendingMicAction = null
            if (pending != null) pending() else startRecording()
            refreshContent()
            return
        }
        // Plain explanation first, then the system permission box.
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("Recording your voice", 20f, bold = true))
        column.addView(
            label(
                "StaticBlack DAW needs the microphone to record your vocal. " +
                    "The recording stays on this phone, in the app's own folder. " +
                    "Nothing is sent anywhere.\n\n" +
                    "Use headphones so the music does not leak into the recording.\n\n" +
                    "Next, Android will ask if the app may use the microphone. " +
                    "Tap Allow to record.",
                17f
            )
        )
        val okButton = btn("OK, ask me", 18f) {
            dialog.dismiss()
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                REQUEST_RECORD_AUDIO
            )
        }
        column.addView(
            okButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, dp(6))
            }
        )
        val cancelButton = btn("Cancel", 18f) { dialog.dismiss() }
        column.addView(
            cancelButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_RECORD_AUDIO) return
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            val pending = pendingMicAction
            pendingMicAction = null
            if (pending != null) {
                pending()
            } else {
                setStatus("Microphone allowed. Recording now — sing!")
                startRecording()
                if (currentTab == Tab.VOCAL) refreshContent()
            }
        } else {
            pendingMicAction = null
            setStatus(
                "Microphone was not allowed, so vocals cannot be recorded. " +
                    "You can allow it later in Android Settings, under Apps, " +
                    "StaticBlack DAW, Permissions."
            )
        }
    }

    private fun startRecording() {
        if (recording) return
        if (hearMyselfOn) {
            // Hear Myself already owns the one mic: record from
            // its tap. She keeps hearing herself, the grid keeps
            // playing, the take records the raw voice as always.
            liveMonitorState.startRecording()
            synchronized(recordedChunks) { recordedChunks.clear() }
            recordedSamples = 0
            recordingViaMonitor = true
            recording = true
            recordStartedAt = System.currentTimeMillis()
            setStatus(
                "Recording your voice — and you can still hear " +
                    "yourself live. Tap Done when finished."
            )
            return
        }
        val minBuffer = AudioRecord.getMinBufferSize(
            AudioPlayer.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            setStatus("This phone would not open the microphone for recording.")
            return
        }
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                AudioPlayer.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, AudioPlayer.SAMPLE_RATE)
            )
        } catch (e: Exception) {
            setStatus("Could not start the microphone: ${e.message}")
            return
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            setStatus("The microphone could not be opened. Another app may be using it.")
            return
        }
        synchronized(recordedChunks) {
            recordedChunks.clear()
        }
        recordedSamples = 0
        audioRecord = recorder
        liveMonitorState.startRecording()
        recording = true
        recordStartedAt = System.currentTimeMillis()
        recorder.startRecording()
        val thread = Thread({
          try {
            val buffer = ShortArray(4096)
            while (recording) {
                val read = try {
                    recorder.read(buffer, 0, buffer.size)
                } catch (t: Throwable) {
                    -1
                }
                if (read > 0) {
                    // Hear Myself taps this same mic stream.
                    if (hearMyselfOn) monitorTap.offer(buffer, read)
                    synchronized(recordedChunks) {
                        recordedChunks.add(buffer.copyOf(read))
                    }
                    recordedSamples += read
                    // Safety cap: 5 minutes.
                    if (recordedSamples >= AudioPlayer.SAMPLE_RATE * 300) {
                        handler.post {
                            if (recording) {
                                stopRecording(save = true)
                                if (currentTab == Tab.VOCAL) refreshContent()
                                setStatus("Recording stopped at 5 minutes and saved.")
                            }
                        }
                        break
                    }
                } else if (read < 0 && recording) {
                    break
                }
            }
          } catch (t: Throwable) {
            // Out of memory on a long take must stop the take
            // cleanly, never crash the app (3.37).
            handler.post {
                if (recording) {
                    stopRecording(save = true)
                    setStatus(
                        "Recording stopped and saved what it could: " +
                            "${t.message}"
                    )
                }
            }
          }
        }, "cryptwave-record")
        thread.isDaemon = true
        recordThread = thread
        thread.start()
        setStatus(
            "Recording your voice. " +
                if (player.playing) "The music keeps playing — sing along!"
                else "Tap Stop Recording when you are done."
        )
    }

    private fun stopRecording(save: Boolean) {
        if (!recording && audioRecord == null) return
        recording = false
        liveMonitorState.stopRecording()
        if (recordingViaMonitor) {
            // The mic belongs to Hear Myself: do not stop or
            // release it. Just finish the take from the tap.
            recordingViaMonitor = false
            finishRecordedTake(save)
            return
        }
        val recorder = audioRecord
        audioRecord = null
        try {
            recorder?.stop()
        } catch (e: Exception) {
            // ignore
        }
        try {
            recordThread?.join(700)
        } catch (e: InterruptedException) {
            // ignore
        }
        recordThread = null
        try {
            recorder?.release()
        } catch (e: Exception) {
            // ignore
        }
        // Hear Myself was tapping this recording's mic: give it
        // its own mic stream so she keeps hearing herself.
        if (hearMyselfOn && !monitorRestartSuppressed) {
            restartHearMyselfWithOwnMic()
        }
        finishRecordedTake(save)
    }

    /** Save (or drop) the just-recorded chunks as a vocal take. */
    private fun finishRecordedTake(save: Boolean) {
        if (!save) {
            pendingVocalTrackAdd = false
            pendingVocalAlone = false
            restoreVocalTakeGuard()
            return
        }

        var chunks: List<ShortArray>?
        synchronized(recordedChunks) {
            chunks = recordedChunks.toList()
            recordedChunks.clear()
        }
        val total = chunks!!.sumOf { it.size }
        if (total == 0) {
            pendingVocalTrackAdd = false
            pendingVocalAlone = false
            player.stopTransport()
            restoreVocalTakeGuard()
            updateTransport()
            setStatus(
                "Nothing was recorded. Check the microphone and try " +
                    "again. Your pattern is exactly as it was."
            )
            return
        }
        val samples = FloatArray(total)
        var position = 0
        for (chunk in chunks!!) {
            for (value in chunk) {
                samples[position++] = value / 32768f
            }
        }
        // Chunk arrays are dead weight from here; drop them
        // before the WAV bytes allocate (long takes, 3.37).
        chunks = null
        val fileName = "vocal-${System.currentTimeMillis()}.wav"
        try {
            val file = File(vocalsDir(), fileName)
            file.writeBytes(EngineBridge.writeWav(samples, 1))
            copyVocalToFolderLater(file)
            vocalAudio[fileName] = samples
            lastVocalFile = fileName
            player.refreshVocals(vocalAudio)
            val seconds = total / AudioPlayer.SAMPLE_RATE
            if (pendingVocalTrackAdd) {
                pendingVocalTrackAdd = false
                val alone = pendingVocalAlone
                pendingVocalAlone = false
                addRecordedVocalAsTrack(fileName, alone)
            } else {
                setStatus(
                    "Vocal saved ($seconds seconds). Tap Play Vocal With Effect " +
                        "to hear it, or Add Vocal to Song."
                )
            }
        } catch (t: Throwable) {
            // A long take on a basic phone can run out of memory
            // here; that must be a plain message, not a crash.
            pendingVocalTrackAdd = false
            pendingVocalAlone = false
            player.stopTransport()
            restoreVocalTakeGuard()
            updateTransport()
            setStatus("The vocal could not be saved: ${t.message}")
        }
    }

    // ---- Hear Myself Live (3.34 TEST) ----

    private fun onHearMyselfButton() {
        if (hearMyselfOn) {
            stopHearMyself(announce = true)
            refreshContent()
            return
        }
        if (beatboxRecording) {
            setStatus(
                "Beatbox is using the microphone right now. " +
                    "Wait for it to finish, then tap Hear Myself Live."
            )
            return
        }
        pendingMicAction = { startHearMyself() }
        requestRecording()
        // requestRecording may have run it already (permission held)
        // or shown the plain-words box first; either way refresh so
        // the button tells the truth.
        refreshContent()
    }

    /**
     * Sing and hear yourself through ALL the vocal settings.
     * Shares the one mic with recording (see LiveMonitorState):
     * if a take is recording, tap its stream; if Hear Myself starts
     * first, recording taps this stream. Grid/song playback is
     * never touched, and the pattern only changes by her hand.
     */
    private fun startHearMyself() {
        if (hearMyselfOn) return
        val action = liveMonitorState.startMonitor()
        val ownsMic = action == LiveMonitorState.StartAction.OPEN_MIC
        var recorder: AudioRecord? = null
        if (ownsMic) {
            recorder = openMonitorMic()
            if (recorder == null) {
                liveMonitorState.micOpenFailed(forMonitor = true)
                setStatus(
                    "The microphone could not be opened. Another " +
                        "app may be using it."
                )
                refreshContent()
                return
            }
        }
        monitorRecord = recorder
        monitorTap.clear()
        hearMyselfOn = true
        val generation = ++monitorGeneration
        val thread = Thread({
            runHearMyselfLoop(generation, recorder)
        }, "cryptwave-hear-myself")
        thread.isDaemon = true
        monitorThread = thread
        thread.start()
        refreshContent()
        setStatus(
            "🎧 Hear Myself Live ON — sing! Headphones on, or it " +
                "will feedback-scream. Every vocal slider, preset " +
                "and layer below changes what you hear right away. " +
                "The grid can play and Record still works."
        )
    }

    /** Low-delay mic: unprocessed voice when the phone allows it. */
    private fun openMonitorMic(): AudioRecord? {
        val minBuffer = AudioRecord.getMinBufferSize(
            AudioPlayer.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return null
        // Small buffer = low delay; at least a few blocks of slack
        // so a busy phone does not drop sound.
        val bufferBytes = maxOf(
            minBuffer, LiveMonitor.BLOCK_FRAMES * 2 * 4
        )
        val sources = if (Build.VERSION.SDK_INT >= 24) {
            intArrayOf(
                MediaRecorder.AudioSource.UNPROCESSED,
                MediaRecorder.AudioSource.MIC
            )
        } else {
            intArrayOf(MediaRecorder.AudioSource.MIC)
        }
        for (source in sources) {
            val recorder = try {
                AudioRecord(
                    source,
                    AudioPlayer.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
            } catch (e: Exception) {
                null
            } ?: continue
            if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                try {
                    recorder.startRecording()
                    return recorder
                } catch (e: Exception) {
                    recorder.release()
                }
            } else {
                recorder.release()
            }
        }
        return null
    }

    private fun runHearMyselfLoop(
        generation: Int,
        recorder: AudioRecord?
    ) {
        var track: AudioTrack? = null
        try {
            android.os.Process.setThreadPriority(
                android.os.Process.THREAD_PRIORITY_AUDIO
            )
        } catch (e: Exception) {
            // ignore: priority is a hint, not a requirement
        }
        try {
            val minOut = AudioTrack.getMinBufferSize(
                AudioPlayer.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(AudioPlayer.SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(
                    // 3.39: 8 blocks of queue (was 4): a busy grid
                    // thread must not starve the monitor into
                    // choppy dropouts; still low delay.
                    maxOf(minOut, LiveMonitor.BLOCK_FRAMES * 4 * 8)
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
            if (Build.VERSION.SDK_INT >= 26) {
                builder.setPerformanceMode(
                    AudioTrack.PERFORMANCE_MODE_LOW_LATENCY
                )
            }
            track = builder.build()
            monitorTrack = track
            track.play()
            val processor = LiveMonitorProcessor()
            val block = LiveMonitor.BLOCK_FRAMES
            val inBuf = ShortArray(block)
            val outBuf = ShortArray(block * 2)
            var cachedClip: VocalClip? = null
            var blocksSinceClip = Int.MAX_VALUE
            while (hearMyselfOn && generation == monitorGeneration) {
                val read = if (recorder != null) {
                    try {
                        recorder.read(inBuf, 0, block)
                    } catch (e: Exception) {
                        -1
                    }
                } else {
                    // Tapping the recording's mic stream.
                    val got = monitorTap.poll(inBuf)
                    if (got == 0) {
                        try {
                            Thread.sleep(2)
                        } catch (e: InterruptedException) {
                            break
                        }
                    }
                    got
                }
                if (read < 0) break
                if (read == 0) continue
                if (recorder != null && recordingViaMonitor) {
                    // The take records the raw voice from this tap,
                    // exactly as a normal recording would.
                    synchronized(recordedChunks) {
                        recordedChunks.add(inBuf.copyOf(read))
                    }
                    recordedSamples += read
                    if (recordedSamples >=
                        AudioPlayer.SAMPLE_RATE * 300
                    ) {
                        handler.post {
                            if (recording) {
                                stopRecording(save = true)
                                if (currentTab == Tab.VOCAL) {
                                    refreshContent()
                                }
                                setStatus(
                                    "Recording stopped at 5 minutes " +
                                        "and saved. Hear Myself " +
                                        "stays on."
                                )
                            }
                        }
                    }
                }
                // Fresh settings every block: preset, params, layer
                // stack, tempo, volume, bypass — tweak while singing.
                // Clip lookup is cached/refreshed gently so the
                // audio thread never races list edits on screen.
                if (++blocksSinceClip >= 200) {
                    blocksSinceClip = 0
                    cachedClip = try {
                        currentVocalClip()
                    } catch (t: Throwable) {
                        cachedClip
                    }
                }
                processor.externalGridVoices =
                    if (player.playing) 24 else 0
                processor.processBlock(
                    inBuf, read,
                    cachedClip,
                    vocalPreset, vocalParams,
                    project.bpm, hearMyselfVolume,
                    outBuf,
                    bypass = vocalBypass
                )
                track.write(outBuf, 0, read * 2)
            }
        } catch (t: Throwable) {
            // Even an Error must not crash the app from the
            // monitor thread; stop cleanly and say so.
            if (hearMyselfOn && generation == monitorGeneration) {
                handler.post {
                    setStatus("Hear Myself Live stopped: ${t.message}")
                    stopHearMyself(announce = false)
                    refreshContent()
                }
            }
        } finally {
            try { track?.stop() } catch (t: Throwable) { }
            try { track?.release() } catch (t: Throwable) { }
            if (monitorTrack === track) monitorTrack = null
        }
    }

    /**
     * A take that owned the mic just ended while Hear Myself was
     * tapping it: reopen the mic for the monitor alone.
     */
    private fun restartHearMyselfWithOwnMic() {
        hearMyselfOn = false
        monitorGeneration++
        try {
            // stop() wakes a thread blocked in write() at once,
            // so rapid off/on never leaves a zombie monitor
            // doubling the voice (3.37).
            monitorTrack?.stop()
        } catch (t: Throwable) {
            // ignore
        }
        val thread = monitorThread
        if (thread != null && thread !== Thread.currentThread()) {
            try {
                thread.join(700)
            } catch (e: InterruptedException) {
                // ignore
            }
        }
        monitorThread = null
        liveMonitorState.stopMonitor()
        startHearMyself()
    }

    private fun stopHearMyself(announce: Boolean) {
        if (!hearMyselfOn && monitorRecord == null) return
        hearMyselfOn = false
        monitorGeneration++
        try {
            // stop() wakes a thread blocked in write() at once,
            // so rapid off/on never leaves a zombie monitor
            // doubling the voice (3.37).
            monitorTrack?.stop()
        } catch (t: Throwable) {
            // ignore
        }
        // Let the monitor thread finish its block before the mic
        // is released or handed to a recording take: one reader
        // at a time, no stolen/lost chunks.
        val thread = monitorThread
        if (thread != null && thread !== Thread.currentThread()) {
            try {
                thread.join(700)
            } catch (e: InterruptedException) {
                // ignore
            }
        }
        val stop = liveMonitorState.stopMonitor()
        val recorder = monitorRecord
        monitorRecord = null
        if (recorder != null &&
            stop == LiveMonitorState.StopAction.RELEASE_MIC
        ) {
            try { recorder.stop() } catch (e: Exception) { }
            try { recorder.release() } catch (e: Exception) { }
        } else if (recorder != null && recordingViaMonitor) {
            // A take is recording from this mic: hand the stream
            // over so the take keeps recording without a gap in
            // ownership. The recording thread takes over reading.
            handMicToRecording(recorder)
        }
        monitorThread = null
        monitorTap.clear()
        if (announce) {
            setStatus(
                "Hear Myself Live off." +
                    if (recording) {
                        " Your take is still recording."
                    } else {
                        ""
                    }
            )
        }
    }

    /**
     * Hear Myself turned off mid-take: the recording keeps the same
     * mic stream. A reader thread takes over appending raw chunks
     * (and the 5-minute cap) exactly like a normal recording.
     */
    private fun handMicToRecording(recorder: AudioRecord) {
        recordingViaMonitor = false
        audioRecord = recorder
        val thread = Thread({
          try {
            val buffer = ShortArray(4096)
            while (recording) {
                val read = try {
                    recorder.read(buffer, 0, buffer.size)
                } catch (t: Throwable) {
                    -1
                }
                if (read > 0) {
                    synchronized(recordedChunks) {
                        recordedChunks.add(buffer.copyOf(read))
                    }
                    recordedSamples += read
                    if (recordedSamples >=
                        AudioPlayer.SAMPLE_RATE * 300
                    ) {
                        handler.post {
                            if (recording) {
                                stopRecording(save = true)
                                if (currentTab == Tab.VOCAL) {
                                    refreshContent()
                                }
                                setStatus(
                                    "Recording stopped at 5 minutes " +
                                        "and saved."
                                )
                            }
                        }
                        break
                    }
                } else if (read < 0 && recording) {
                    break
                }
            }
          } catch (t: Throwable) {
            handler.post {
                if (recording) {
                    stopRecording(save = true)
                    setStatus(
                        "Recording stopped and saved what it could: " +
                            "${t.message}"
                    )
                }
            }
          }
        }, "cryptwave-record-handoff")
        thread.isDaemon = true
        recordThread = thread
        thread.start()
    }

    // ---- Vocal preview through the effect chain ----

    /**
     * Live vocal preview: the raw recording streams through
     * [LiveVocalProcessor] block by block and the preset/params providers
     * are read fresh every block, so moving any slider (or changing
     * preset) is heard while it plays — no stop, no re-render.
     * Loops until Stop Vocal (toggleable) so she can tweak against it.
     * The original recording is never changed.
     */
    private fun playVocalWithChain(
        fileName: String,
        presetProvider: () -> VocalPreset,
        paramsProvider: () -> VocalParams,
        gainProvider: () -> Float = { 1f },
        panProvider: () -> Float = { 0f },
        clipProvider: () -> VocalClip? = { null }
    ) {
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — nothing plays until you tap Done."
            )
            return
        }
        stopPreview()
        previewFileName = fileName
        loadVocalCache()
        val input = vocalAudio[fileName]
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        setStatus(
            "Playing your vocal live — move the sliders while it plays " +
                "and hear the change right away."
        )
        previewPlaying = true
        val generation = ++previewGeneration
        val thread = Thread({
            var track: AudioTrack? = null
            try {
                val minBuffer = AudioTrack.getMinBufferSize(
                    AudioPlayer.SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(AudioPlayer.SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuffer, 8192))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                previewTrack = track
                track.play()
                val peak = input.maxOfOrNull { kotlin.math.abs(it) } ?: 0f
                val processor = LiveVocalStackProcessor()
                processor.rawPeak = peak
                val block = 1024
                val inBuf = FloatArray(block)
                val outBuf = FloatArray(block * 2)
                val chunk = ShortArray(block * 2)
                var pos = 0
                while (previewPlaying &&
                    generation == previewGeneration
                ) {
                    val params = paramsProvider()
                    val clip = clipProvider()
                    val reverse = clip?.let {
                        VocalStacks.effectiveReverse(it, params)
                    } ?: params.reverse
                    // Row volume/pan/mute heard live in preview too.
                    val gain = gainProvider().coerceIn(0f, 1.5f)
                    val pan = panProvider().coerceIn(-1f, 1f)
                    val gainL = gain * (1f - maxOf(0f, pan))
                    val gainR = gain * (1f + minOf(0f, pan))
                    for (i in 0 until block) {
                        val at = pos + i
                        inBuf[i] = if (at in input.indices) {
                            if (reverse) input[input.size - 1 - at]
                            else input[at]
                        } else 0f
                    }
                    processor.quality =
                        com.bunny.cryptwave.engine.VocalQuality
                            .forLoad(processor.layerUnits(clip))
                    processor.processBlock(
                        inBuf, 0, block, clip, presetProvider(), params,
                        project.bpm, outBuf, 0,
                        bypassAll = vocalBypass
                    )
                    for (i in chunk.indices) {
                        val g = if (i % 2 == 0) gainL else gainR
                        val value = (outBuf[i] * g).coerceIn(-1f, 1f)
                        chunk[i] = (value * 32767f).toInt().toShort()
                    }
                    track.write(chunk, 0, chunk.size)
                    pos += block
                    val tail = clip?.let {
                        VocalStacks.tailSamples(it, params)
                    } ?: (AudioPlayer.SAMPLE_RATE *
                        VocalChain.tailSeconds(params)).toInt()
                    if (pos >= input.size + tail) {
                        if (!vocalLoopPreview) break
                        pos = 0
                        processor.reset(clip)
                        processor.rawPeak = peak
                    }
                }
            } catch (t: Throwable) {
                // Even an Error (out of memory on a basic phone)
                // must never take the app down with the preview.
                if (previewPlaying &&
                    generation == previewGeneration
                ) {
                    handler.post {
                        setStatus("Vocal playback failed: ${t.message}")
                    }
                }
            } finally {
                try { track?.stop() } catch (t: Throwable) { }
                try { track?.release() } catch (t: Throwable) { }
                if (previewTrack === track) previewTrack = null
                if (generation == previewGeneration) {
                    previewPlaying = false
                }
            }
        }, "cryptwave-vocal-preview")
        thread.isDaemon = true
        previewThread = thread
        thread.start()
    }

    private fun stopPreview() {
        previewPlaying = false
        previewGeneration++
        previewFileName = null
        try {
            // stop(), not pause/flush: a preview thread blocked
            // in write() wakes at once and, with the generation
            // bumped, can never resume inside the next Play and
            // double the vocal (second-play static, 3.37).
            previewTrack?.stop()
        } catch (t: Throwable) {
            // ignore
        }
        // The preview thread releases its own track; do not join on the UI
        // thread (processing may take a moment).
        previewThread = null
    }


    // =====================================================================
    // Instruments tab: per-channel instrument picker + sound tweaks
    // Effects tab: selected channel effect sliders
    // =====================================================================

    /** Effect sliders for the chosen channel (Mixer box and Effects tab). */
    private fun buildSelectedChannelFxBox(): View {
        val chosen = channel
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setBackgroundColor(CryptColors.PANEL_DARK)
        box.setPadding(dp(10), dp(10), dp(10), dp(10))
        box.addView(
            label(
                "Effects for: ${channelLabel(selectedChannelIndex)}",
                18f, bold = true
            )
        )
        val soundButton = btn("Change sound ▾", 17f) {
            showInstrumentChoice(selectedChannelIndex)
        }
        val shapeButton = btn("Shape Sound — distortion, pitch, tone", 17f) {
            showShapeSound(selectedChannelIndex)
        }
        styleButton(shapeButton, CryptColors.PANEL, CryptColors.channelColor(selectedChannelIndex))
        box.addView(row(soundButton, shapeButton))
        box.addView(
            sliderRow(
                "Distortion",
                (chosen.shape.distortion * 100).roundToInt(),
                { "$it%" }
            ) { chosen.shape.distortion = it / 100f }
        )
        box.addView(hint("Distortion: grit, crunch, fuzz or bitcrush — pick the kind in Shape Sound."))
        box.addView(
            sliderRow("Drive", (chosen.drive * 100).roundToInt(), { "$it%" }) {
                chosen.drive = it / 100f
            }
        )
        box.addView(hint("Drive: distortion and crunch on this channel."))
        box.addView(
            sliderRow("Cutoff", (chosen.cutoff * 100).roundToInt(), { "$it%" }) {
                chosen.cutoff = it / 100f
            }
        )
        box.addView(hint("Cutoff: lower is darker and muffled, higher is brighter."))
        box.addView(
            sliderRow("Chorus", (chosen.chorusSend * 100).roundToInt(), { "$it%" }) {
                chosen.chorusSend = it / 100f
            }
        )
        box.addView(hint("Chorus: thickens the sound, like several voices at once."))
        box.addView(
            sliderRow("Delay", (chosen.delaySend * 100).roundToInt(), { "$it%" }) {
                chosen.delaySend = it / 100f
            }
        )
        box.addView(hint("Delay: echo that repeats in time with the tempo."))
        box.addView(
            sliderRow("Reverb", (chosen.reverbSend * 100).roundToInt(), { "$it%" }) {
                chosen.reverbSend = it / 100f
            }
        )
        box.addView(hint("Reverb: the size of the dark room around the sound."))
        box.addView(label("EQ + compressor", 17f, bold = true))
        fun eqRow(name: String, get: () -> Float, set: (Float) -> Unit) {
            box.addView(sliderRow(
                name, ((get() + 1f) * 50).roundToInt(),
                { percent ->
                    when {
                        percent < 45 -> "Cut ${50 - percent}"
                        percent > 55 -> "Boost ${percent - 50}"
                        else -> "Flat"
                    }
                }
            ) { percent -> set((percent / 50f - 1f).coerceIn(-1f, 1f)) })
        }
        eqRow("EQ Low (weight)", { chosen.eqLow }) { chosen.eqLow = it }
        eqRow("EQ Mid (body)", { chosen.eqMid }) { chosen.eqMid = it }
        eqRow("EQ High (air)", { chosen.eqHigh }) { chosen.eqHigh = it }
        box.addView(sliderRow(
            "Compressor", (chosen.compAmount * 100).roundToInt(), { "$it%" }
        ) { chosen.compAmount = it / 100f })
        box.addView(hint("Compressor: evens out loud and quiet hits on this channel."))
        box.addView(btn(
            "Mixer bus: ${chosen.bus.ifEmpty { "None" }} ▾", 17f
        ) { button ->
            showChoice("Put this channel on a bus (group fader)", listOf(
                "None", "Drums", "Bass", "Music", "Vocals"
            )) { index ->
                chosen.bus = listOf("", "Drums", "Bass", "Music", "Vocals")[index]
                (button as? Button)?.text =
                    "Mixer bus: ${chosen.bus.ifEmpty { "None" }} ▾"
                scheduleAutosave()
            }
        })
        box.addView(btn("Automation lanes for this channel ▾", 17f) {
            showAutomationDialog()
        })
        box.addView(label("StaticBlack DAW tools", 17f, bold = true))
        box.addView(
            hint(
                "One-tap shaping styles for this channel. Voice tools " +
                    "(pitch cluster, ring-mod metal, formant, de-ess, gate, " +
                    "telephone, multiband tear, dark rooms) live in the " +
                    "Vocals tab presets. All generic tools, made by us."
            )
        )
        for (macro in com.bunny.cryptwave.engine.PaidTools.MACROS) {
            box.addView(btn("✦ ${macro.name}", 16f) {
                macro.apply(chosen)
                scheduleAutosave()
                setStatus("${macro.name} shaping applied to ${channelLabel(selectedChannelIndex)}.")
                refreshContent()
            })
        }
        return box
    }

    // =====================================================================
    // Synth Studio (paid): a real playable synthesizer.
    // Play it, shape it, record it, save synth songs, play saved
    // synth music while using the grid/other tabs, play/record
    // multiple tracks together (grid + vocals + synth songs).
    // Buttons live in the right places: Synth tab in the tab strip,
    // Synth Songs in the transport (every tab), synth track buttons
    // under the grid, and Synth entries in every desktop menu.
    // =====================================================================

    private fun synthSongsFile(): File = File(filesDir, "synth-songs.txt")
    private fun synthPatchesFile(): File = File(filesDir, "synth-patches.txt")
    private fun synthLayeredFile(): File = File(filesDir, "synth-layered.txt")
    private fun synthLayeredCurrentFile(): File =
        File(filesDir, "synth-layered-current.txt")

    private fun loadSynthLibrary() {
        try {
            val songsFile = synthSongsFile()
            if (songsFile.exists()) {
                synthSongs.clear()
                synthSongs.addAll(SynthSongIO.decodeSongs(songsFile.readText()))
            }
            val patchesFile = synthPatchesFile()
            if (patchesFile.exists()) {
                synthUserPatches.clear()
                for (line in patchesFile.readLines()) {
                    if (line.isNotBlank()) {
                        synthUserPatches.add(SynthSongIO.decodePatch(line))
                    }
                }
            }
            val layeredFile = synthLayeredFile()
            if (layeredFile.exists()) {
                synthUserLayered.clear()
                for (block in layeredFile.readText()
                    .split("LAYEREDSETUP\n")) {
                    if (block.isNotBlank()) {
                        SynthSongIO.decodeLayered(block)?.let {
                            synthUserLayered.add(it)
                        }
                    }
                }
            }
            val currentFile = synthLayeredCurrentFile()
            if (currentFile.exists()) {
                SynthSongIO.decodeLayered(currentFile.readText())?.let {
                    if (it.layers.isNotEmpty()) synthLayered = it
                }
            }
            while (synthLayered.layers.size < LayeredSynth.MAX_LAYERS) {
                synthLayered.layers.add(
                    SynthLayer(enabled = false)
                )
            }
        } catch (e: Exception) {
            // A broken synth library file must never stop the app.
        }
        if (synthSongs.isEmpty()) {
            // Starter synth song so Play Synth Songs works at once.
            val demo = SynthSong(
                name = "Crypt Synth Starter",
                patch = SynthPresets.byName("Midnight Arp"),
                bpm = 140.0, lengthSteps = 32, volume = 0.8f, loop = true
            )
            val riff = listOf(45, 45, 48, 45, 50, 48, 45, 43)
            for ((i, midi) in riff.withIndex()) {
                demo.notes.add(SynthNote(midi, i * 4.0, 3.5, 0.9f))
            }
            synthSongs.add(demo)
            saveSynthLibrary()
        }
        synthSelectedSongs.retainAll(synthSongs.map { it.name }.toSet())
        if (synthSelectedSongs.isEmpty() && synthSongs.isNotEmpty()) {
            synthSelectedSongs.add(synthSongs.first().name)
        }
    }

    private fun saveSynthLibrary() {
        try {
            synthSongsFile().writeText(SynthSongIO.encodeSongs(synthSongs))
            synthPatchesFile().writeText(
                synthUserPatches.joinToString("\n") {
                    SynthSongIO.encodePatch(it)
                }
            )
            synthLayeredFile().writeText(
                synthUserLayered.joinToString("LAYEREDSETUP\n") {
                    SynthSongIO.encodeLayered(it)
                }
            )
            synthLayeredCurrentFile().writeText(
                SynthSongIO.encodeLayered(synthLayered)
            )
        } catch (e: Exception) {
            setStatus("Saving synth library failed: ${e.message}")
        }
    }

    private fun synthNoteOn(midi: Int, velocity: Float) {
        synthSustainedNotes.remove(midi)
        if (synthLayersOn) {
            player.synthNoteOn(synthLayered, midi, velocity)
        } else {
            player.synthNoteOn(synthPatch, midi, velocity)
        }
        if (synthRecording) {
            val nowMs = SystemClock.elapsedRealtime()
            synthHeld.remove(midi)?.let { held ->
                finishSynthHeldNote(midi, held, nowMs)
            }
            val startStep = if (synthRecordOverGrid && player.playing) {
                RecordMyKeys.stepAtPlayhead(
                    player.currentStep, pattern.lengthSteps
                )
            } else {
                SynthRecorder.stepAtElapsed(
                    nowMs - synthRecordStartedAtMs, project.bpm
                )
            }
            synthHeld[midi] = SynthHeldNote(startStep, velocity, nowMs)
        }
        if (synthGridRecording) {
            val nowMs = SystemClock.elapsedRealtime()
            synthGridHeld.remove(midi)?.let { held ->
                finishSynthGridHeldNote(midi, held, nowMs)
            }
            val targetPattern =
                project.patterns.getOrNull(synthGridPatternIndex) ?: pattern
            // Same timing as Record My Keys: playhead when the
            // music is playing, BPM clock when it is not; wraps
            // round the pattern either way.
            val startStep = if (player.playing) {
                RecordMyKeys.stepAtPlayhead(
                    player.currentStep, targetPattern.lengthSteps
                )
            } else {
                RecordMyKeys.stepAtElapsed(
                    nowMs - synthGridStartedAtMs, project.bpm,
                    targetPattern.lengthSteps
                )
            }
            synthGridHeld[midi] = SynthHeldNote(startStep, velocity, nowMs)
        }
    }

    private fun synthNoteOff(midi: Int) {
        if (synthSustainPedal || midiSynthSustain) {
            // Sustain pedal down: notes keep ringing (and keep
            // recording) until the pedal lifts.
            synthSustainedNotes.add(midi)
            return
        }
        synthNoteOffNow(midi)
    }

    private fun synthNoteOffNow(midi: Int) {
        player.synthNoteOff(midi)
        synthHeld.remove(midi)?.let { held ->
            finishSynthHeldNote(midi, held, SystemClock.elapsedRealtime())
        }
        synthGridHeld.remove(midi)?.let { held ->
            finishSynthGridHeldNote(midi, held, SystemClock.elapsedRealtime())
        }
    }

    private fun finishSynthGridHeldNote(
        midi: Int, held: SynthHeldNote, nowMs: Long
    ) {
        if (!synthGridRecording) return
        val targetPattern =
            project.patterns.getOrNull(synthGridPatternIndex) ?: pattern
        synthGridCaptured.add(
            CapturedKey(
                channelIndex = 0, // row chosen at Stop
                midi = midi,
                velocity = held.velocity,
                startStep = held.startStep,
                lengthSteps = RecordMyKeys.heldSteps(
                    nowMs - held.downAtMs, project.bpm,
                    targetPattern.lengthSteps
                )
            )
        )
    }

    /** Toggle 2: synth keys -> editable grid blocks, sound kept. */
    private fun onSynthGridRecordButton() {
        if (synthGridRecording) finishSynthGridRecord()
        else startSynthGridRecord()
    }

    private fun startSynthGridRecord() {
        if (synthRecording) {
            setStatus(
                "Recording a synth song right now — tap " +
                    "■ Stop — Save Synth Song first, then " +
                    "● Record Keys to Grid."
            )
            return
        }
        if (recordMyKeysActive) {
            setStatus(
                "Record My Keys is recording — tap Done there " +
                    "first, then ● Record Keys to Grid."
            )
            return
        }
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — finish that take first, " +
                    "then record keys to the grid."
            )
            return
        }
        // Snapshot the exact sound now: changing patch mid-take
        // never changes what this take's row sounds like.
        synthGridPatchEncoded = SynthSongIO.encodePatch(synthPatch.copy())
        synthGridLayeredEncoded = if (synthLayersOn) {
            SynthSongIO.encodeLayered(synthLayered.copy())
        } else null
        synthGridRowName = SynthRecordingNames.nextName(
            synthRecordingNames()
        ) + " — " + (if (synthLayersOn) synthLayered.name
            else synthPatch.name)
        synthGridPatternIndex = currentPatternIndex
        synthGridCaptured.clear()
        synthGridHeld.clear()
        synthGridStartedAtMs = SystemClock.elapsedRealtime()
        synthGridRecording = true
        refreshContent()
        setStatus(
            "Recording keys to the grid — play the synth keys. " +
                "Tap ■ Stop and they become editable blocks on a " +
                "\"$synthGridRowName\" row in \"${pattern.name}\"."
        )
    }

    private fun finishSynthGridRecord() {
        if (!synthGridRecording) return
        val nowMs = SystemClock.elapsedRealtime()
        for ((midi, held) in synthGridHeld.toMap()) {
            finishSynthGridHeldNote(midi, held, nowMs)
        }
        synthGridHeld.clear()
        synthGridRecording = false
        val targetPattern =
            project.patterns.getOrNull(synthGridPatternIndex) ?: pattern
        val quantize = when {
            synthQuantize <= 0.01 -> QuantizeStrength.OFF
            synthQuantize >= 0.99 -> QuantizeStrength.FULL
            else -> QuantizeStrength.LIGHT
        }
        val take = SynthGridRecord.applySynthTake(
            project, targetPattern, synthGridCaptured.toList(),
            synthGridPatchEncoded, synthGridLayeredEncoded,
            synthGridRowName, quantize,
            "Synth to grid — $synthGridRowName"
        )
        synthGridCaptured.clear()
        if (take == null) {
            refreshContent()
            setStatus(
                "No synth keys were played, so nothing changed " +
                    "and no row was added."
            )
            return
        }
        lastTake = take.applied
        lastTakePatternIndex = synthGridPatternIndex
        lastSynthGridTake = take
        lastSynthGridPatternIndex = synthGridPatternIndex
        selectedChannelIndex = take.channelIndex
        scheduleAutosave()
        player.syncLivePattern(pattern)
        refreshContent()
        val actualRowName =
            targetPattern.channels[take.channelIndex].displayName()
        setStatus(
            "Saved $actualRowName — ${take.addedCount} synth notes " +
                "are now editable blocks on that row " +
                "(row ${take.channelIndex + 1}) in " +
                "\"${targetPattern.name}\" — same synth sound. " +
                "Press ▶ Play to hear them with the grid; " +
                "Undo Last Take removes this take."
        )
    }

    private fun toggleSynthSustainPedal() {
        synthSustainPedal = !synthSustainPedal
        if (!synthSustainPedal && !midiSynthSustain) {
            val held = synthSustainedNotes.toList()
            synthSustainedNotes.clear()
            for (midi in held) synthNoteOffNow(midi)
        }
        setStatus(
            if (synthSustainPedal) {
                "Sustain pedal ON: synth notes ring after you lift " +
                    "your finger, until you tap it off."
            } else {
                "Sustain pedal off: synth notes stop when you lift."
            }
        )
    }

    private fun finishSynthHeldNote(
        midi: Int, held: SynthHeldNote, nowMs: Long
    ) {
        if (!synthRecording) return
        val endStep = held.startStep +
            SynthRecorder.stepAtElapsed(nowMs - held.downAtMs, project.bpm)
        synthRecordedNotes.add(
            SynthRecorder.makeNote(
                midi, held.startStep, endStep, held.velocity,
                synthQuantize
            )
        )
    }

    /** Start recording synth keys. Optionally grid+vocals play too. */
    private fun startSynthRecord(
        overGrid: Boolean,
        recordEverything: Boolean = false
    ) {
        if (synthGridRecording) {
            setStatus(
                "Recording keys to the grid right now — tap " +
                    "■ Stop there first, then record a synth song."
            )
            return
        }
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — finish that take first, " +
                    "then record synth."
            )
            return
        }
        synthRecording = true
        synthRecordOverGrid = overGrid
        synthRecordEverything = recordEverything
        synthRecordedNotes.clear()
        synthHeld.clear()
        synthRecordStartedAtMs = SystemClock.elapsedRealtime()
        if (overGrid || recordEverything) {
            // Multiple tracks together: grid + every vocal track +
            // selected synth songs all play while she records synth.
            if (project.vocalClips.isNotEmpty()) {
                gridVocalOn.addAll(project.vocalClips.indices)
            }
            modeSong = false
            player.setPatternVocals(gridVocalOn)
            val selected = synthSongs.filter { it.name in synthSelectedSongs }
            if (selected.isNotEmpty()) player.playSynthSongs(selected)
            if (recordEverything && !recordingMix) {
                recordingMix = true
                player.beginMixCapture(currentPatternIndex, gridVocalOn)
            } else {
                player.play(false, currentPatternIndex)
            }
        }
        updateTransport()
        if (currentTab == Tab.SYNTH || currentTab == Tab.PATTERN) {
            refreshContent()
        }
        setStatus(
            when {
                recordEverything ->
                    "Recording EVERYTHING together — grid, vocals, " +
                        "synth songs and your synth keys. Play the " +
                        "synth keys, tap ■ Stop when finished."
                overGrid ->
                    "Recording synth over the grid + vocals + synth " +
                        "songs. Play the synth keys, tap ■ Stop."
                else ->
                    "Recording synth. Play the keys, tap ■ Stop — " +
                        "then name and save your synth song."
            }
        )
    }

    /** Existing recording names: synth songs + synth grid rows. */
    private fun synthRecordingNames(): List<String> =
        synthSongs.map { it.name } + project.patterns.flatMap { pat ->
            pat.channels.filter { it.isSynthGridRow }
                .map { it.displayName() }
        }

    /** Stop: auto-save as "Synth Recording N", no naming prompt. */
    private fun finishSynthRecord() {
        if (!synthRecording) return
        val nowMs = SystemClock.elapsedRealtime()
        for ((midi, held) in synthHeld.toMap()) {
            finishSynthHeldNote(midi, held, nowMs)
        }
        synthHeld.clear()
        synthRecording = false
        val wasEverything = synthRecordEverything
        synthRecordEverything = false
        synthRecordOverGrid = false
        if (wasEverything && recordingMix) {
            // Bounce first (its own name box), synth song after.
            finishRecordWholeMix()
        }
        if (synthRecordedNotes.isEmpty()) {
            updateTransport()
            if (currentTab == Tab.SYNTH) refreshContent()
            setStatus("No synth notes were played, so nothing was saved.")
            return
        }
        val notes = synthRecordedNotes.toList()
        synthRecordedNotes.clear()
        val length = SynthRecorder.evenLength(notes)
        // Auto-name, same library as every synth song: Synth
        // Recording 1, 2, 3... next unused, never overwriting.
        val name = SynthRecordingNames.nextName(synthRecordingNames())
        run {
            val song = SynthSong(
                name = name,
                patch = if (synthLayersOn) {
                    (synthLayered.layers.firstOrNull { it.enabled }
                        ?: synthLayered.layers.firstOrNull())?.patch?.copy()
                        ?: synthPatch.copy()
                } else synthPatch.copy(),
                layered = if (synthLayersOn) synthLayered.copy() else null,
                notes = notes.map { it.copy() }.toMutableList(),
                bpm = project.bpm,
                lengthSteps = length,
                volume = 0.85f,
                loop = true
            )
            synthSongs.add(song)
            synthSelectedSongs.add(name)
            saveSynthLibrary()
            updateTransport()
            if (currentTab == Tab.SYNTH || currentTab == Tab.PATTERN) {
                refreshContent()
            }
            setStatus(
                "Saved $name (${notes.size} notes, $length steps). " +
                    "Press ▶ Play Synth Songs any time — it plays " +
                    "while you use the grid."
            )
        }
        updateTransport()
        if (currentTab == Tab.SYNTH) refreshContent()
    }

    /** Transport button: play/stop selected synth songs together. */
    private fun toggleSynthSongs() {
        if (player.synthSongPlaying) {
            player.stopSynthSong()
            setStatus("Synth songs stopped. Grid/vocals keep going.")
        } else {
            val selected = synthSongs.filter { it.name in synthSelectedSongs }
            if (selected.isEmpty()) {
                showTab(Tab.SYNTH)
                setStatus(
                    "Pick a synth song here (tick Together), then " +
                        "▶ Play Synth Songs plays them together."
                )
                return
            }
            player.playSynthSongs(selected)
            setStatus(
                "Playing synth song(s) together: " +
                    selected.joinToString(", ") { it.name } +
                    ". They keep playing on every tab — make beats " +
                    "on the grid over them."
            )
        }
        updateTransport()
        if (currentTab == Tab.SYNTH || currentTab == Tab.PATTERN) {
            refreshContent()
        }
    }

    /** Play grid + vocals + selected synth songs, all together. */
    private fun playEverythingTogether() {
        if (vocalAloneActive()) {
            setStatus("Recording vocals alone — finish that take first.")
            return
        }
        if (project.vocalClips.isNotEmpty()) {
            gridVocalOn.addAll(project.vocalClips.indices)
        }
        modeSong = false
        player.setPatternVocals(gridVocalOn)
        val selected = synthSongs.filter { it.name in synthSelectedSongs }
        if (selected.isNotEmpty()) player.playSynthSongs(selected)
        player.play(false, currentPatternIndex)
        updateTransport()
        if (currentTab == Tab.PATTERN || currentTab == Tab.SYNTH) {
            refreshContent()
        }
        setStatus(
            "Playing everything together — grid" +
                (if (gridVocalOn.isNotEmpty()) " + ${gridVocalOn.size} vocal track(s)" else "") +
                (if (selected.isNotEmpty()) " + synth: " +
                    selected.joinToString(", ") { it.name } else "") +
                ". ■ Stop Vocals stops just vocals; " +
                "■ Stop Synth Songs stops just synth."
        )
    }

    private fun toggleSynthSong(song: SynthSong) {
        if (song.name in player.playingSynthSongs) {
            player.stopSynthSong(song.name)
            setStatus("Synth song \"${song.name}\" stopped.")
        } else {
            player.playSynthSong(song)
            setStatus(
                "Playing synth song \"${song.name}\" — it keeps " +
                    "playing while you use the grid and other tabs."
            )
        }
        updateTransport()
        if (currentTab == Tab.SYNTH || currentTab == Tab.PATTERN) {
            refreshContent()
        }
    }

    private fun exportSynthSong(song: SynthSong, midi: Boolean) {
        runExport(
            if (midi) "a MIDI file of synth song \"${song.name}\""
            else "a WAV file of synth song \"${song.name}\""
        ) {
            val playerOffline = SynthPlayer(AudioPlayer.SAMPLE_RATE)
            if (midi) {
                val file = File(
                    exportsDir(), safeFileName(song.name) + " synth.mid"
                )
                file.writeBytes(playerOffline.midiBytes(song))
                file to "audio/midi"
            } else {
                val stereo = playerOffline.renderSongOffline(song)
                val file = File(
                    exportsDir(), safeFileName(song.name) + " synth.wav"
                )
                file.writeBytes(WavIO.write(stereo, AudioPlayer.SAMPLE_RATE))
                file to "audio/wav"
            }
        }
    }

    /** Put a synth song's notes into the chosen grid row. */
    private fun sendSynthSongToGrid(song: SynthSong) {
        showChoice(
            "Put \"${song.name}\" into row " +
                "${channelLabel(selectedChannelIndex)}",
            listOf(
                "Add on top of the row's blocks",
                "Replace the row's blocks"
            )
        ) { index ->
            val target = pattern.channels[selectedChannelIndex]
            if (index == 1) target.notes.clear()
            var added = 0
            for (note in song.notes) {
                val start = note.startStep % pattern.lengthSteps
                target.notes.add(
                    NoteEvent(
                        start,
                        note.lengthSteps.coerceIn(0.25, 16.0),
                        note.midi, note.velocity
                    )
                )
                added++
            }
            scheduleAutosave()
            setStatus(
                "$added synth notes put into row " +
                    "${channelLabel(selectedChannelIndex)} on the grid. " +
                    "The synth song itself is still saved."
            )
            showTab(Tab.PATTERN)
        }
    }

    private fun synthSlider(
        parent: LinearLayout, name: String,
        value: Float, min: Float, max: Float,
        format: (Float) -> String,
        onChange: (Float) -> Unit
    ) {
        val percent = (((value - min) / (max - min)) * 100f)
            .roundToInt().coerceIn(0, 100)
        parent.addView(sliderRow(name, percent, { p ->
            format(min + (max - min) * p / 100f)
        }) { p ->
            onChange(min + (max - min) * p / 100f)
        })
    }

    /** Instant loop-mix style set: bass + arp + pad songs together. */
    private fun makeSynthLoopSet(kind: String) {
        val (bassName, arpName, padName, root) = when (kind) {
            "Dark Dance" -> listOf(
                "House Organ Bass", "Factory Arp", "Crypt Pad", "45"
            )
            "Cathedral" -> listOf(
                "Sub Pulse Bass", "Glass Pluck", "Funeral Pad", "41"
            )
            else -> listOf(
                "Factory Reese Bass", "Midnight Arp", "Terror Choir Pad", "40"
            )
        }
        val rootMidi = root.toInt()
        fun song(name: String, patchName: String, notes: List<SynthNote>): SynthSong =
            SynthSong(
                name = "$kind $name",
                patch = SynthPresets.byName(patchName),
                notes = notes.toMutableList(),
                bpm = project.bpm, lengthSteps = 32,
                volume = 0.8f, loop = true
            )
        val bassNotes = (0 until 8).map {
            SynthNote(rootMidi, it * 4.0, 3.5, 0.95f)
        }
        val arpNotes = listOf(0, 3, 7, 12, 7, 3, 10, 7).mapIndexed { i, iv ->
            SynthNote(rootMidi + 24 + iv, i * 4.0, 3.0, 0.85f)
        }
        val padNotes = listOf(
            SynthNote(rootMidi + 12, 0.0, 30.0, 0.8f)
        )
        val made = listOf(
            song("Bass Loop", bassName, bassNotes),
            song("Arp Loop", arpName, arpNotes),
            song("Pad Loop", padName, padNotes)
        )
        for (each in made) {
            synthSongs.removeAll { it.name == each.name }
            synthSongs.add(each)
            synthSelectedSongs.add(each.name)
        }
        saveSynthLibrary()
        player.playSynthSongs(made)
        updateTransport()
        refreshContent()
        setStatus(
            "$kind Loop Set playing together — bass, arp and pad. " +
                "Make beats on the grid over it, or record " +
                "everything together."
        )
    }

    private fun exportSynthLibrary() {
        runExport("your synth library (songs + sounds)") {
            val file = File(exportsDir(), "StaticBlack DAW synth library.txt")
            file.writeText(
                SynthSongIO.encodeSongs(synthSongs) +
                    "\nMY SOUNDS\n" +
                    synthUserPatches.joinToString("\n") {
                        SynthSongIO.encodePatch(it)
                    } +
                    "\nMY LAYERED SOUNDS\n" +
                    synthUserLayered.joinToString("LAYEREDSETUP\n") {
                        SynthSongIO.encodeLayered(it)
                    }
            )
            file to "text/plain"
        }
    }

    /** Pitch bend / mod wheel / sustain pedal strip under the keys. */
    private fun buildSynthPerformanceStrip(landscape: Boolean): View {
        val strip = LinearLayout(this)
        strip.orientation = LinearLayout.HORIZONTAL
        strip.gravity = Gravity.CENTER_VERTICAL
        val stripHeight = KeyboardLayout.synthPerformanceStripDp(landscape)
        fun stripLabel(text: String): TextView {
            val view = label(text, 14f, bold = true)
            view.setPadding(dp(4), dp(2), dp(4), dp(2))
            return view
        }
        fun stripSeek(
            initial: Int, onChange: (Int) -> Unit, onRelease: () -> Unit
        ): SeekBar {
            val seek = SeekBar(this)
            seek.max = 100
            seek.progress = initial.coerceIn(0, 100)
            seek.minHeight = dp(stripHeight)
            seek.progressTintList =
                ColorStateList.valueOf(CryptColors.ACCENT)
            seek.thumbTintList =
                ColorStateList.valueOf(CryptColors.PURPLE_BRIGHT)
            seek.progressBackgroundTintList =
                ColorStateList.valueOf(CryptColors.ACCENT_SOFT)
            seek.setPadding(dp(10), dp(3), dp(10), dp(3))
            seek.setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                        seekBar: SeekBar?, progress: Int, fromUser: Boolean
                    ) {
                        if (fromUser) onChange(progress)
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                        onRelease()
                    }
                }
            )
            return seek
        }
        // Pitch bend springs back to centre when let go, like a wheel.
        lateinit var bendSeek: SeekBar
        bendSeek = stripSeek(
            ((synthPitchBend + 2f) / 4f * 100f).roundToInt(),
            { progress ->
                synthPitchBend = progress / 100f * 4f - 2f
                player.synthPitchBend(synthPitchBend)
            },
            {
                synthPitchBend = 0f
                player.synthPitchBend(0f)
                bendSeek.progress = 50
            }
        )
        val modSeek = stripSeek(
            (synthModWheel * 100f).roundToInt(),
            { progress ->
                synthModWheel = progress / 100f
                player.synthModWheel(synthModWheel)
            },
            {}
        )
        val pedalButton = btn(
            if (synthSustainPedal) "Pedal: ON" else "Pedal: Off", 15f
        ) {
            toggleSynthSustainPedal()
            refreshContent()
        }
        pedalButton.minHeight = dp(stripHeight)
        pedalButton.minimumHeight = dp(stripHeight)
        setButtonActive(pedalButton, synthSustainPedal)
        pedalButton.minHeight = dp(stripHeight)
        pedalButton.minimumHeight = dp(stripHeight)
        strip.addView(stripLabel("Bend"))
        strip.addView(
            bendSeek,
            LinearLayout.LayoutParams(0, dp(stripHeight), 1f)
        )
        strip.addView(stripLabel("Mod"))
        strip.addView(
            modSeek,
            LinearLayout.LayoutParams(0, dp(stripHeight), 1f)
        )
        strip.addView(pedalButton)
        return strip
    }

    /**
     * V3.8 layered synth setup: up to 4 sounds on the same key.
     * Each layer: its own sound, on/off, volume, pan, detune,
     * octave, velocity range and key zone (splits + layers).
     */
    private fun buildSynthLayersSection(below: LinearLayout) {
        below.addView(label(
            "Layered sounds — up to 4 sounds on one key",
            19f, bold = true
        ))
        below.addView(hint(
            "Turn Layers on and every key plays the layers together. " +
                "Give a layer a key zone for a split (bass low, lead " +
                "high) or a velocity range (soft = one sound, hard = " +
                "another). Recording a synth song with Layers on saves " +
                "the whole layered setup with the song."
        ))
        val layersToggle = btn(
            if (synthLayersOn) "Layers: ON — ${synthLayered.name}"
            else "Layers: Off — single sound", 18f
        ) {
            synthLayersOn = !synthLayersOn
            savePreferences(); saveSynthLibrary(); refreshContent()
            setStatus(
                if (synthLayersOn) {
                    "Layers on: keys play \"${synthLayered.name}\" — " +
                        "${synthLayered.layers.count { it.enabled }} " +
                        "sounds together."
                } else {
                    "Layers off: keys play the single sound " +
                        "\"${synthPatch.name}\"."
                }
            )
        }
        setButtonActive(layersToggle, synthLayersOn)
        below.addView(row(
            layersToggle,
            btn("Layered presets ▾", 17f) {
                val all = LayeredPresets.ALL + synthUserLayered
                showChoice(
                    "Layered sounds (${all.size})",
                    all.map { setup ->
                        "${setup.name} — " +
                            setup.layers.filter { it.enabled }
                                .joinToString(" + ") { it.patch.name }
                    }
                ) { index ->
                    synthLayered = all[index].copy()
                    while (synthLayered.layers.size <
                        LayeredSynth.MAX_LAYERS) {
                        synthLayered.layers.add(SynthLayer(enabled = false))
                    }
                    synthLayersOn = true
                    synthSelectedLayer = 0
                    savePreferences(); saveSynthLibrary(); refreshContent()
                    setStatus(
                        "Layered sound \"${synthLayered.name}\" on. " +
                            "Play the keys."
                    )
                }
            },
            btn("🎲 Random Layers", 17f) {
                synthLayered = SynthPerform.randomLayered()
                while (synthLayered.layers.size <
                    LayeredSynth.MAX_LAYERS) {
                    synthLayered.layers.add(SynthLayer(enabled = false))
                }
                synthLayersOn = true
                synthSelectedLayer = 0
                savePreferences(); saveSynthLibrary(); refreshContent()
                setStatus(
                    "Random layered sound made: " +
                        synthLayered.layers.filter { it.enabled }
                            .joinToString(" + ") { it.patch.name } +
                        ". Play it, tweak it, save it."
                )
            },
            btn("Save My Layers", 17f) {
                showTextInput(
                    "Name your layered sound — Save",
                    synthLayered.name, false
                ) { name ->
                    val saved = synthLayered.copy()
                    saved.name = name
                    synthUserLayered.removeAll { it.name == name }
                    synthUserLayered.add(saved)
                    synthLayered = saved.copy()
                    saveSynthLibrary(); refreshContent()
                    setStatus("Layered sound \"$name\" saved.")
                }
            }
        ))
        // Pick which layer to edit.
        val layerButtons = synthLayered.layers.mapIndexed { index, layer ->
            val button = btn(
                "${index + 1}: ${layer.patch.name}" +
                    if (layer.enabled) "" else " (off)", 15f
            ) {
                synthSelectedLayer = index
                refreshContent()
            }
            setButtonActive(button, index == synthSelectedLayer)
            button
        }
        below.addView(row(*layerButtons.toTypedArray()))
        val layer = synthLayered.layers[
            synthSelectedLayer.coerceIn(0, synthLayered.layers.size - 1)
        ]
        val layerNumber = synthSelectedLayer + 1
        below.addView(row(
            btn("Layer $layerNumber sound: ${layer.patch.name} ▾", 17f) {
                showSynthSoundBrowser(
                    "Layer $layerNumber sound", layer.patch.name
                ) { picked ->
                    layer.patch = picked.copy()
                    layer.enabled = true
                    saveSynthLibrary(); refreshContent()
                    setStatus(
                        "Layer $layerNumber is now " +
                            "\"${layer.patch.name}\"."
                    )
                }
            },
            btn(
                if (layer.enabled) "Layer $layerNumber: ON"
                else "Layer $layerNumber: Off", 17f
            ) {
                layer.enabled = !layer.enabled
                saveSynthLibrary(); refreshContent()
            },
            btn("Use main sound here", 16f) {
                layer.patch = synthPatch.copy()
                layer.enabled = true
                saveSynthLibrary(); refreshContent()
                setStatus(
                    "Layer $layerNumber now uses \"${synthPatch.name}\"."
                )
            },
            btn("Edit in main sliders", 16f) {
                synthPatch = layer.patch.copy()
                refreshContent()
                setStatus(
                    "\"${layer.patch.name}\" loaded into the main " +
                        "sliders. Shape it, then \"Use main sound " +
                        "here\" puts it back into layer $layerNumber."
                )
            }
        ))
        fun layerSlider(
            name: String, value: Float, min: Float, max: Float,
            format: (Float) -> String, onChange: (Float) -> Unit
        ) {
            synthSlider(below, "L$layerNumber $name", value, min, max,
                format) { changed ->
                onChange(changed)
                layer.clampAll()
                saveSynthLibrary()
            }
        }
        layerSlider("volume", layer.volume, 0f, 1.2f,
            { "${(it * 100).roundToInt()}%" }) { layer.volume = it }
        layerSlider("pan", layer.pan, -1f, 1f, {
            when {
                it < -0.05f -> "Left ${(abs(it) * 100).roundToInt()}%"
                it > 0.05f -> "Right ${(it * 100).roundToInt()}%"
                else -> "Center"
            }
        }) { layer.pan = it }
        layerSlider("detune", layer.detuneCents.toFloat(), -100f, 100f,
            { "${it.roundToInt()} cents" }) {
            layer.detuneCents = it.toDouble()
        }
        layerSlider("octave", layer.octave.toFloat(), -3f, 3f,
            { "${it.roundToInt()}" }) { layer.octave = it.roundToInt() }
        layerSlider("softest hit", layer.velocityLow, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { layer.velocityLow = it }
        layerSlider("hardest hit", layer.velocityHigh, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { layer.velocityHigh = it }
        layerSlider("lowest key", layer.zoneLow.toFloat(), 0f, 127f,
            { Names.noteName(it.roundToInt()) }) {
            layer.zoneLow = it.roundToInt()
        }
        layerSlider("highest key", layer.zoneHigh.toFloat(), 0f, 127f,
            { Names.noteName(it.roundToInt()) }) {
            layer.zoneHigh = it.roundToInt()
        }
        below.addView(row(
            btn("Split: this layer low keys only", 16f) {
                layer.zoneLow = 0; layer.zoneHigh = 59
                layer.enabled = true
                saveSynthLibrary(); refreshContent()
                setStatus(
                    "Layer $layerNumber plays low keys up to B3. " +
                        "Give another layer the high keys."
                )
            },
            btn("Split: this layer high keys only", 16f) {
                layer.zoneLow = 60; layer.zoneHigh = 127
                layer.enabled = true
                saveSynthLibrary(); refreshContent()
                setStatus(
                    "Layer $layerNumber plays high keys from " +
                        "middle C up."
                )
            },
            btn("Whole keyboard", 16f) {
                layer.zoneLow = 0; layer.zoneHigh = 127
                layer.velocityLow = 0f; layer.velocityHigh = 1f
                saveSynthLibrary(); refreshContent()
            }
        ))
    }

    /** V3.8 performance: curves, glide modes, strum, morph, scale. */
    private fun buildSynthPerformanceSection(below: LinearLayout) {
        below.addView(label(
            "Performance — how the keys feel", 19f, bold = true
        ))
        below.addView(hint(
            "Pitch bend and mod wheel are right under the keys. " +
                "Pressing harder or sliding down a held key opens " +
                "the sound (aftertouch). Bend springs back to centre."
        ))
        below.addView(row(
            btn("Touch curve: ${synthPatch.velocityCurve.displayName} ▾", 16f) {
                showChoice(
                    "How hard must you hit for loud notes?",
                    SynthVelocityCurve.values().map { it.displayName }
                ) { index ->
                    synthPatch.velocityCurve =
                        SynthVelocityCurve.values()[index]
                    refreshContent()
                }
            },
            btn("Glide mode: ${synthPatch.portamento.displayName} ▾", 16f) {
                showChoice(
                    "Portamento (pitch slide between notes)",
                    SynthPortamento.values().map { it.displayName }
                ) { index ->
                    synthPatch.portamento = SynthPortamento.values()[index]
                    refreshContent()
                    setStatus(
                        "Glide mode: " +
                            synthPatch.portamento.displayName +
                            ". The Glide slider sets how slow."
                    )
                }
            },
            btn("Arp pattern: ${synthPatch.arpPattern.displayName} ▾", 16f) {
                showChoice(
                    "Arp step pattern (rests and accents)",
                    SynthArpPattern.values().map { it.displayName }
                ) { index ->
                    synthPatch.arpPattern = SynthArpPattern.values()[index]
                    refreshContent()
                }
            }
        ))
        below.addView(row(
            btn(
                if (synthScaleLock) "Scale lock: ON" else "Scale lock: Off", 16f
            ) {
                synthScaleLock = !synthScaleLock
                savePreferences(); refreshContent()
                setStatus(
                    if (synthScaleLock) {
                        "Scale lock on: every synth key plays a note " +
                            "in ${Names.ROOT_NAMES[synthRootPc]} " +
                            "${Names.SCALES[synthScaleIndex].first}."
                    } else {
                        "Scale lock off: every key plays its own note."
                    }
                )
            },
            btn("Root: ${Names.ROOT_NAMES[synthRootPc]} ▾", 16f) {
                showChoice("Synth scale root", Names.ROOT_NAMES) { index ->
                    synthRootPc = index
                    savePreferences(); refreshContent()
                }
            },
            btn("Scale: ${Names.SCALES[synthScaleIndex].first} ▾", 16f) {
                showChoice("Synth scale", Names.SCALES.map { it.first }) { index ->
                    synthScaleIndex = index
                    savePreferences(); refreshContent()
                }
            },
            btn(
                if (synthShowLabels) "Note labels: ON"
                else "Note labels: Off", 16f
            ) {
                synthShowLabels = !synthShowLabels
                savePreferences(); refreshContent()
            }
        ))
        synthSlider(below, "Wavetable position",
            synthPatch.wavetablePosition, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) {
            synthPatch.wavetablePosition = it
        }
        below.addView(hint(
            "Wavetable position morphs Harmonic and Wavetable " +
                "tones from mellow to bright."
        ))
        synthSlider(below, "Chord strum", synthPatch.strumMs, 0f, 250f,
            { "${it.roundToInt()} ms" }) { synthPatch.strumMs = it }
        synthSlider(below, "Humanize", synthPatch.humanize, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.humanize = it }
        synthSlider(below, "Aftertouch", synthPatch.aftertouchAmount,
            0f, 1f, { "${(it * 100).roundToInt()}%" }) {
            synthPatch.aftertouchAmount = it
        }
        // Preset morph: slide between this sound and another.
        below.addView(row(
            btn(
                "Morph to: ${synthMorphTarget?.name ?: "pick a sound"} ▾",
                16f
            ) {
                showSynthSoundBrowser(
                    "Morph towards which sound?",
                    synthMorphTarget?.name ?: synthPatch.name
                ) { picked ->
                    synthMorphFrom = synthPatch.copy()
                    synthMorphTarget = picked.copy()
                    refreshContent()
                    setStatus(
                        "Morph ready: slide Morph to blend " +
                            "\"${synthMorphFrom?.name}\" into " +
                            "\"${synthMorphTarget?.name}\"."
                    )
                }
            },
            btn("🎲 Random morph target", 16f) {
                synthMorphFrom = synthPatch.copy()
                synthMorphTarget = SynthPresets.ALL.random().copy()
                refreshContent()
                setStatus(
                    "Random morph target: " +
                        "\"${synthMorphTarget?.name}\". Slide Morph."
                )
            }
        ))
        synthSlider(below, "Morph", 0f, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { amount ->
            val from = synthMorphFrom
            val target = synthMorphTarget
            if (from != null && target != null) {
                synthPatch = SynthPerform.morph(from, target, amount)
            }
        }
    }

    private fun buildSynthTab(): View {
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        // 3.31 first-screen fit (Bunny A16): compact picker +
        // record rows fixed ABOVE the keys, keys fitted to the
        // real content height, sliders scroll below. Row heights
        // here are exactly KeyboardLayout.synthAboveKeyboardDp /
        // synthNonKeyDp — keep them in step.
        column.setPadding(dp(6), dp(3), dp(6), dp(3))

        fun weightedRow(
            heightDp: Int, vararg items: Pair<View, Float>
        ): LinearLayout {
            val layout = LinearLayout(this)
            layout.orientation = LinearLayout.HORIZONTAL
            layout.gravity = Gravity.CENTER_VERTICAL
            for ((view, weight) in items) {
                val params = LinearLayout.LayoutParams(
                    0, dp(heightDp), weight
                )
                params.setMargins(dp(3), dp(3), dp(3), dp(3))
                layout.addView(view, params)
            }
            return layout
        }
        fun equalRow(heightDp: Int, vararg views: View): LinearLayout =
            weightedRow(heightDp, *views.map { it to 1f }.toTypedArray())
        fun bigButton(text: String, textSizeSp: Float, action: () -> Unit): Button {
            val button = btn(text, textSizeSp) { action() }
            button.setTypeface(button.typeface, Typeface.BOLD)
            button.setPadding(dp(4), dp(2), dp(4), dp(2))
            button.maxLines = 3
            return button
        }
        fun sized(button: Button, heightDp: Int): Button {
            button.minHeight = dp(heightDp)
            button.minimumHeight = dp(heightDp)
            return button
        }

        // ---- 1. SOUND PICKER, compact, right at the top ----
        val totalSounds = SynthPresets.ALL.size + synthUserPatches.size
        val browseButton = bigButton(
            "🎹 Browse All $totalSounds Sounds ▾",
            if (landscape) 16f else 19f
        ) {
            showSynthSoundBrowser(
                "Browse Synth Sounds", synthPatch.name
            ) {
                synthPatch = it.copy()
                refreshContent()
                setStatus("Synth sound: ${synthPatch.name}. Play the keys.")
            }
        }
        styleButton(browseButton, CryptColors.ACCENT_SOFT, CryptColors.ACCENT)
        browseButton.setPadding(dp(4), dp(2), dp(4), dp(2))
        val currentLabel = label(
            if (synthLayersOn) {
                "Now: ${synthLayered.name} (layered) — " +
                    "${synthPatch.name} • ${synthPatch.category}"
            } else {
                "Now: ${synthPatch.name}  •  ${synthPatch.category}"
            },
            if (landscape) 15f else 16f, bold = true
        )
        currentLabel.setPadding(dp(6), dp(2), dp(6), dp(2))
        currentLabel.maxLines = 1
        currentLabel.ellipsize = TextUtils.TruncateAt.END
        currentLabel.gravity = Gravity.CENTER_VERTICAL
        val prevButton = bigButton("◀ Prev", 15f) { stepSynthSound(-1) }
        val nextButton = bigButton("Next ▶", 15f) { stepSynthSound(1) }
        val randomButton = bigButton("Random", 15f) {
            val base = SynthPresets.ALL.random().copy()
            base.name = "Random ${base.category}"
            base.cutoff = (0.25f + Math.random().toFloat() * 0.7f)
            base.resonance = Math.random().toFloat() * 0.8f
            base.distortion = Math.random().toFloat() * 0.5f
            base.chorus = Math.random().toFloat() * 0.6f
            base.delay = Math.random().toFloat() * 0.5f
            base.reverb = Math.random().toFloat() * 0.6f
            synthPatch = base.clampAll()
            refreshContent()
            setStatus("Random synth sound made. Play it, shape it, save it.")
        }
        val saveButton = bigButton("Save", 15f) {
            showTextInput("Name your synth sound — Save", synthPatch.name, false) { name ->
                val saved = synthPatch.copy()
                saved.name = name
                saved.category = "My Sounds"
                synthUserPatches.removeAll { it.name == name }
                synthUserPatches.add(saved)
                synthPatch = saved.copy()
                saveSynthLibrary()
                refreshContent()
                setStatus("Synth sound \"$name\" saved in My Sounds.")
            }
        }
        if (landscape) {
            // Wide + short: picker is ONE row (44dp with margins).
            column.addView(weightedRow(
                38,
                sized(browseButton, 38) to 2.3f,
                currentLabel to 2.6f,
                sized(prevButton, 38) to 1f,
                sized(nextButton, 38) to 1f,
                sized(randomButton, 38) to 1.15f,
                sized(saveButton, 38) to 1f
            ))
        } else {
            // Browse 42 + Now 22 (one line) + Prev/Next/Random/Save 42.
            column.addView(sized(browseButton, 36),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(36)).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                })
            column.addView(currentLabel, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(22)))
            column.addView(equalRow(
                36,
                sized(prevButton, 36), sized(nextButton, 36),
                sized(randomButton, 36), sized(saveButton, 36)
            ))
        }

        // ---- 2. RECORD & PLAY, fixed above the keys ----
        // All five, always visible, never in scroll (Bunny A16:
        // they were hard to find under the keys).
        val recordButton = bigButton(
            if (synthRecording) "■ Stop — Save Synth Song"
            else "● Record My Synth Keys", if (landscape) 14f else 15f
        ) {
            if (synthRecording) finishSynthRecord()
            else startSynthRecord(overGrid = false)
        }
        if (synthRecording) {
            styleButton(recordButton, CryptColors.RED, CryptColors.RED)
        } else {
            styleButton(recordButton, CryptColors.RED_DARK, CryptColors.RED)
        }
        recordButton.setPadding(dp(4), dp(2), dp(4), dp(2))
        val playSongsButton = bigButton(
            if (player.synthSongPlaying) "■ Stop Synth Songs"
            else "▶ Play Synth Songs", if (landscape) 13f else 12.5f
        ) { toggleSynthSongs() }
        val trioSize = if (landscape) 13f else 12f
        val overGridButton = bigButton(
            "● Record Synth Over Grid + Vocals", trioSize
        ) {
            if (synthRecording) finishSynthRecord()
            else startSynthRecord(overGrid = true)
        }
        val recordEverythingButton = bigButton(
            "● Record Everything Together", trioSize
        ) {
            if (synthRecording) finishSynthRecord()
            else startSynthRecord(
                overGrid = true, recordEverything = true
            )
        }
        val playEverythingButton = bigButton(
            "▶ Play Everything Together", trioSize
        ) { playEverythingTogether() }
        // Toggle 2: synth keys become editable grid blocks.
        val gridRecordButton = bigButton(
            if (synthGridRecording) "■ Stop — Put in Grid"
            else "● Record Keys to Grid", if (landscape) 14f else 15f
        ) { onSynthGridRecordButton() }
        styleButton(
            gridRecordButton,
            if (synthGridRecording) CryptColors.RED
            else CryptColors.RED_DARK,
            CryptColors.RED
        )
        gridRecordButton.setPadding(dp(4), dp(2), dp(4), dp(2))
        // 3.38 Key Height toggle, in the record row itself so
        // it is on the first screen with no extra row eating
        // key height: Full keeps the keys exactly as they were.
        val keyHeightButton = synthKeyHeightButton(
            if (landscape) 13f else 14f
        )
        if (landscape) {
            // Both big red toggles + Play/Over/Everything, one
            // row (48dp with margins).
            column.addView(weightedRow(
                42,
                sized(recordButton, 42) to 1.3f,
                sized(gridRecordButton, 42) to 1.3f,
                sized(playSongsButton, 42) to 1f,
                sized(overGridButton, 42) to 1.3f,
                sized(recordEverythingButton, 42) to 1.3f,
                sized(playEverythingButton, 42) to 1.3f,
                sized(keyHeightButton, 42) to 1.2f
            ))
        } else {
            // Two big red toggles + Key Height 52, then Play
            // Synth Songs / Over Grid / Everything row 54.
            column.addView(weightedRow(
                46,
                sized(recordButton, 46) to 1.25f,
                sized(gridRecordButton, 46) to 1.25f,
                sized(keyHeightButton, 46) to 1f
            ))
            column.addView(equalRow(
                48,
                sized(playSongsButton, 48),
                sized(overGridButton, 48),
                sized(recordEverythingButton, 48),
                sized(playEverythingButton, 48)
            ))
        }

        // ---- 3. KEYS, fitted to the real first-screen room ----
        // Remembered height is the preference; on a short screen
        // the keys shrink to fit instead of running off the
        // bottom. Estimated from the window now, then corrected
        // to the measured column height on layout (rotation,
        // pop-up panel, status dismiss all re-fit).
        val preferredKeyHeightDp = if (landscape) {
            synthKeyHeightLandscapeDp
        } else {
            synthKeyHeightPortraitDp
        }
        val density = resources.displayMetrics.density
        val windowHeightDp =
            (resources.displayMetrics.heightPixels / density).roundToInt()
        var keyHeightNow = KeyboardLayout.synthKeyHeightToggleDp(
            KeyboardLayout.synthKeyHeightForWindowDp(
                windowHeightDp, landscape, preferredKeyHeightDp
            ),
            synthKeyHeightTwoThirds
        )
        var keyHeightLabel: TextView? = null
        val keyboard = KeyboardView(this)
        configureSynthKeyboard(keyboard)
        synthKeyboardView = keyboard
        keyboard.minimumHeight = dp(
            KeyboardLayout.synthKeyHeightToggleDp(
                KeyboardLayout.SYNTH_KEY_MIN_FIT_DP,
                synthKeyHeightTwoThirds
            )
        )
        column.addView(
            keyboard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(keyHeightNow)
            ).apply { setMargins(0, dp(3), 0, dp(3)) }
        )

        // Pitch bend + mod wheel + sustain pedal, right under the
        // keys where a playing hand can reach them (never in scroll).
        column.addView(buildSynthPerformanceStrip(landscape))

        // ---- 4. Everything else scrolls below the keys ----
        val below = LinearLayout(this)
        below.orientation = LinearLayout.VERTICAL
        val belowScroll = ScrollView(this)
        belowScroll.addView(below)
        column.addView(
            belowScroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        column.addOnLayoutChangeListener { _, _, top, _, bottom,
                _, _, _, _ ->
            val contentHeightDp = ((bottom - top) / density).roundToInt()
            if (contentHeightDp > 0) {
                val fitted = KeyboardLayout.synthKeyHeightToggleDp(
                    KeyboardLayout.synthKeyHeightForContentDp(
                        contentHeightDp, landscape, preferredKeyHeightDp
                    ),
                    synthKeyHeightTwoThirds
                )
                if (kotlin.math.abs(fitted - keyHeightNow) >= 2) {
                    keyHeightNow = fitted
                    keyboard.layoutParams.height = dp(fitted)
                    keyboard.requestLayout()
                    keyHeightLabel?.text = "${fitted}dp"
                }
            }
        }

        below.addView(row(btn("Pop-up Synth Keys (synth over any tab)", 17f) {
            openKeyboardPanelFor(PanelTarget.SYNTH)
        }))
        below.addView(hint(
            "Browse / Prev / Next pick a sound. Record & Play are " +
                "fixed above the keys; key size, sliders and songs " +
                "scroll here."
        ))

        // Key size / octave / timing, grouped together.
        below.addView(label(
            "Keys — size, octave and timing", 18f, bold = true))
        fun compactButton(text: String, action: () -> Unit): Button {
            val button = btn(text, 15f) { action() }
            button.minHeight = dp(52); button.minimumHeight = dp(52)
            button.setPadding(dp(8), dp(4), dp(8), dp(4))
            return button
        }
        val heightStep = if (landscape) 10 else 20
        below.addView(row(
            label("Key size:", 15f, bold = true),
            compactButton("Keys: $synthWhiteKeyCount ▾") {
                showChoice(
                    "How many white keys on the synth? " +
                        "(fewer = wider keys)",
                    KeyboardLayout.SYNTH_WHITE_KEY_COUNTS.map {
                        "$it white keys"
                    }
                ) { index ->
                    synthWhiteKeyCount =
                        KeyboardLayout.SYNTH_WHITE_KEY_COUNTS[index]
                    savePreferences(); refreshContent()
                    setStatus(
                        "Synth keys: $synthWhiteKeyCount white keys. " +
                            "Remembered."
                    )
                }
            },
            compactButton("Width −") {
                synthKeyWidthScale = KeyboardLayout
                    .clampSynthKeyWidthScale(synthKeyWidthScale - 0.1f)
                savePreferences(); refreshContent()
            },
            label("${(synthKeyWidthScale * 100).roundToInt()}%", 15f),
            compactButton("Width +") {
                synthKeyWidthScale = KeyboardLayout
                    .clampSynthKeyWidthScale(synthKeyWidthScale + 0.1f)
                savePreferences(); refreshContent()
            },
            compactButton("Height −") {
                if (landscape) {
                    synthKeyHeightLandscapeDp = KeyboardLayout
                        .clampSynthKeyHeightDp(
                            synthKeyHeightLandscapeDp - heightStep, true
                        )
                } else {
                    synthKeyHeightPortraitDp = KeyboardLayout
                        .clampSynthKeyHeightDp(
                            synthKeyHeightPortraitDp - heightStep, false
                        )
                }
                savePreferences(); refreshContent()
            },
            label("${keyHeightNow}dp", 15f).also {
                keyHeightLabel = it
            },
            compactButton("Height +") {
                if (landscape) {
                    synthKeyHeightLandscapeDp = KeyboardLayout
                        .clampSynthKeyHeightDp(
                            synthKeyHeightLandscapeDp + heightStep, true
                        )
                } else {
                    synthKeyHeightPortraitDp = KeyboardLayout
                        .clampSynthKeyHeightDp(
                            synthKeyHeightPortraitDp + heightStep, false
                        )
                }
                savePreferences(); refreshContent()
            }
        ))
        below.addView(row(
            btn("Octave −", 17f) {
                synthOctave = (synthOctave - 1).coerceIn(1, 6)
                refreshContent()
            },
            label("Octave $synthOctave", 17f, bold = true),
            btn("Octave +", 17f) {
                synthOctave = (synthOctave + 1).coerceIn(1, 6)
                refreshContent()
            },
            btn("Tidy timing: ${(synthQuantize * 100).roundToInt()}% ▾", 16f) {
                showChoice(
                    "Tidy timing when recording synth",
                    listOf("Off (exactly as played)", "Light 50%", "Full 100%")
                ) { index ->
                    synthQuantize = listOf(0.0, 0.5, 1.0)[index]
                    refreshContent()
                }
            },
            btn("■ Stop Synth Notes", 17f) {
                player.synthAllNotesOff()
                setStatus("Synth notes stopped.")
            }
        ))
        below.addView(row(midiKeyboardButton()))

        // Shape-the-sound sections follow (layers, performance,
        // oscillators, filter, envelope, effects), then saved
        // songs. You hear slider changes right away.
        below.addView(label(
            "Shape the sound — sliders (you hear changes right away)",
            19f, bold = true
        ))
        below.addView(hint(
            "Saved synth songs play while you make beats on " +
                "the grid. Tick Together on songs to play several " +
                "at once."
        ))

        // ---- V3.8 layers + performance ----
        buildSynthLayersSection(below)
        buildSynthPerformanceSection(below)

        // ---- Oscillators ----
        below.addView(label("Oscillators — the raw tones", 18f, bold = true))
        below.addView(row(
            btn("Osc 1: ${synthPatch.wave1.displayName} ▾", 17f) {
                showChoice(
                    "Oscillator 1 tone",
                    SynthWave.values().map { it.displayName }
                ) { index ->
                    synthPatch.wave1 = SynthWave.values()[index]
                    refreshContent()
                }
            },
            btn("Osc 2: ${synthPatch.wave2.displayName} ▾", 17f) {
                showChoice(
                    "Oscillator 2 tone",
                    SynthWave.values().map { it.displayName }
                ) { index ->
                    synthPatch.wave2 = SynthWave.values()[index]
                    refreshContent()
                }
            },
            btn("Chord: ${synthPatch.chord.displayName} ▾", 17f) {
                showChoice(
                    "Chord mode (one key plays a chord)",
                    SynthChord.values().map { it.displayName }
                ) { index ->
                    synthPatch.chord = SynthChord.values()[index]
                    refreshContent()
                }
            },
            btn("Arp: ${synthPatch.arpMode.displayName} ▾", 17f) {
                showChoice(
                    "Arpeggiator (notes play one after another)",
                    SynthArpMode.values().map { it.displayName }
                ) { index ->
                    synthPatch.arpMode = SynthArpMode.values()[index]
                    refreshContent()
                }
            }
        ))
        synthSlider(below, "Osc 2 mix", synthPatch.oscMix, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.oscMix = it }
        synthSlider(below, "Osc 2 pitch", synthPatch.osc2Semitones.toFloat(),
            -24f, 24f, { "${it.roundToInt()} notes" }) {
            synthPatch.osc2Semitones = it.roundToInt()
        }
        synthSlider(below, "Osc 2 detune", synthPatch.osc2DetuneCents.toFloat(),
            -100f, 100f, { "${it.roundToInt()} cents" }) {
            synthPatch.osc2DetuneCents = it.toDouble()
        }
        synthSlider(below, "Pulse width", synthPatch.pulseWidth, 0.05f, 0.95f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.pulseWidth = it }
        synthSlider(below, "Sub bass", synthPatch.subLevel, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.subLevel = it }
        synthSlider(below, "Noise", synthPatch.noiseLevel, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.noiseLevel = it }
        synthSlider(below, "FM amount", synthPatch.fmAmount, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.fmAmount = it }
        synthSlider(below, "Unison voices", synthPatch.unisonVoices.toFloat(),
            1f, 7f, { "${it.roundToInt()} voices" }) {
            synthPatch.unisonVoices = it.roundToInt()
        }
        synthSlider(below, "Unison spread", synthPatch.unisonDetune, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.unisonDetune = it }
        synthSlider(below, "Glide", synthPatch.glide, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.glide = it }
        synthSlider(below, "Transpose", synthPatch.transpose.toFloat(),
            -12f, 12f, { "${it.roundToInt()} notes" }) {
            synthPatch.transpose = it.roundToInt()
        }
        synthSlider(below, "Touch feel", synthPatch.touchSensitivity,
            0f, 1f, { "${(it * 100).roundToInt()}%" }) {
            synthPatch.touchSensitivity = it
        }
        synthSlider(below, "Arp speed", synthPatch.arpRateSteps.toFloat(),
            0.25f, 2f, { "every $it steps" }) {
            synthPatch.arpRateSteps = it.toDouble()
        }

        // ---- Filter ----
        below.addView(label("Filter — dark to bright", 18f, bold = true))
        below.addView(row(
            btn("Filter: ${synthPatch.filterType.displayName} ▾", 17f) {
                showChoice(
                    "Filter type",
                    SynthFilterType.values().map { it.displayName }
                ) { index ->
                    synthPatch.filterType = SynthFilterType.values()[index]
                    refreshContent()
                }
            },
            btn("LFO: ${synthPatch.lfoTarget.displayName} ▾", 17f) {
                showChoice(
                    "LFO wobbles what?",
                    SynthLfoTarget.values().map { it.displayName }
                ) { index ->
                    synthPatch.lfoTarget = SynthLfoTarget.values()[index]
                    refreshContent()
                }
            }
        ))
        synthSlider(below, "Cutoff", synthPatch.cutoff, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.cutoff = it }
        synthSlider(below, "Resonance", synthPatch.resonance, 0f, 0.98f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.resonance = it }
        synthSlider(below, "Filter env", synthPatch.filterEnvAmount, -1f, 1f,
            { "${(it * 100).roundToInt()}%" }) {
            synthPatch.filterEnvAmount = it
        }
        synthSlider(below, "Key track", synthPatch.keyTrack, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.keyTrack = it }
        synthSlider(below, "LFO rate", synthPatch.lfoRate, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.lfoRate = it }
        synthSlider(below, "LFO depth", synthPatch.lfoDepth, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.lfoDepth = it }

        // ---- Envelopes ----
        below.addView(label("Envelope — how notes start and end", 18f, bold = true))
        synthSlider(below, "Attack", synthPatch.attack, 0.001f, 2f,
            { "${(it * 1000).roundToInt()} ms" }) { synthPatch.attack = it }
        synthSlider(below, "Decay", synthPatch.decay, 0.01f, 3f,
            { "${(it * 1000).roundToInt()} ms" }) { synthPatch.decay = it }
        synthSlider(below, "Sustain", synthPatch.sustain, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.sustain = it }
        synthSlider(below, "Release", synthPatch.release, 0.01f, 4f,
            { "${(it * 1000).roundToInt()} ms" }) { synthPatch.release = it }
        synthSlider(below, "Filter attack", synthPatch.filterAttack,
            0.001f, 2f, { "${(it * 1000).roundToInt()} ms" }) {
            synthPatch.filterAttack = it
        }
        synthSlider(below, "Filter decay", synthPatch.filterDecay,
            0.01f, 3f, { "${(it * 1000).roundToInt()} ms" }) {
            synthPatch.filterDecay = it
        }
        synthSlider(below, "Filter sustain", synthPatch.filterSustain,
            0f, 1f, { "${(it * 100).roundToInt()}%" }) {
            synthPatch.filterSustain = it
        }
        synthSlider(below, "Filter release", synthPatch.filterRelease,
            0.01f, 4f, { "${(it * 1000).roundToInt()} ms" }) {
            synthPatch.filterRelease = it
        }

        // ---- Effects / output ----
        below.addView(label("Effects and volume", 18f, bold = true))
        below.addView(row(
            btn("Distortion: ${synthPatch.distortionType.displayName} ▾", 17f) {
                showChoice(
                    "Distortion kind",
                    DistortionType.values().map { it.displayName }
                ) { index ->
                    synthPatch.distortionType = DistortionType.values()[index]
                    refreshContent()
                }
            }
        ))
        synthSlider(below, "Distortion", synthPatch.distortion, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.distortion = it }
        synthSlider(below, "Chorus", synthPatch.chorus, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.chorus = it }
        synthSlider(below, "Delay", synthPatch.delay, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.delay = it }
        synthSlider(below, "Reverb", synthPatch.reverb, 0f, 1f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.reverb = it }
        synthSlider(below, "Synth volume", synthPatch.volume, 0f, 1.2f,
            { "${(it * 100).roundToInt()}%" }) { synthPatch.volume = it }
        synthSlider(below, "Pan", synthPatch.pan, -1f, 1f,
            {
                when {
                    it < -0.05f -> "Left ${(abs(it) * 100).roundToInt()}%"
                    it > 0.05f -> "Right ${(it * 100).roundToInt()}%"
                    else -> "Center"
                }
            }) { synthPatch.pan = it }

        // ---- Saved synth songs: play together, edit, export ----
        below.addView(label(
            "Loop Sets — instant bands, play together",
            19f, bold = true
        ))
        below.addView(hint(
            "One tap makes a set of synth songs (bass + arp/pad + " +
                "lead) that play together in a loop while you make " +
                "beats on the grid. Edit or delete them below like " +
                "any synth song."
        ))
        below.addView(row(
            btn("Industrial Loop Set", 17f) { makeSynthLoopSet("Industrial") },
            btn("Dark Dance Loop Set", 17f) { makeSynthLoopSet("Dark Dance") },
            btn("Cathedral Loop Set", 17f) { makeSynthLoopSet("Cathedral") },
            btn("Export Synth Library", 17f) { exportSynthLibrary() }
        ))
        below.addView(label(
            "My Synth Songs — play while you work the grid",
            19f, bold = true
        ))
        below.addView(row(
            btn("▶ Play Everything Together", 18f) {
                playEverythingTogether()
            },
            btn("● Record Everything Together", 18f) {
                if (synthRecording) finishSynthRecord()
                else startSynthRecord(
                    overGrid = true, recordEverything = true
                )
            },
            btn("■ Stop Synth Songs", 18f) {
                player.stopSynthSong()
                updateTransport()
                refreshContent()
                setStatus("Synth songs stopped.")
            }
        ))
        if (synthSongs.isEmpty()) {
            below.addView(hint(
                "No synth songs yet. Tap ● Record My Synth Keys, play the " +
                    "keys, tap ■ Stop, name it — it appears here."
            ))
        }
        for (song in synthSongs.toList()) {
            val playing = song.name in player.playingSynthSongs
            val together = song.name in synthSelectedSongs
            below.addView(label(
                "${song.name} — ${song.patch.name}, " +
                    "${song.notes.size} notes, ${song.lengthSteps} steps" +
                    if (playing) "  ▶ playing" else "",
                17f, bold = true
            ))
            below.addView(row(
                btn(
                    if (playing) "■ Stop" else "▶ Play", 18f
                ) { toggleSynthSong(song) },
                btn(
                    if (together) "☑ Together" else "☐ Together", 17f
                ) {
                    if (together) synthSelectedSongs.remove(song.name)
                    else synthSelectedSongs.add(song.name)
                    refreshContent()
                    setStatus(
                        if (together) {
                            "\"${song.name}\" taken out of Play Together."
                        } else {
                            "\"${song.name}\" will play in Play Together."
                        }
                    )
                },
                btn(if (song.loop) "Loop: On" else "Loop: Off", 17f) {
                    song.loop = !song.loop
                    saveSynthLibrary()
                    refreshContent()
                },
                btn("Load Sound", 17f) {
                    synthPatch = song.patch.copy()
                    if (song.layered != null) {
                        synthLayered = song.layered!!.copy()
                        while (synthLayered.layers.size <
                            LayeredSynth.MAX_LAYERS) {
                            synthLayered.layers.add(
                                SynthLayer(enabled = false)
                            )
                        }
                        synthLayersOn = true
                        savePreferences(); saveSynthLibrary()
                    }
                    refreshContent()
                    setStatus(
                        "Synth sound loaded from \"${song.name}\": " +
                            "${synthPatch.name}" +
                            if (song.layered != null) {
                                " with its layered setup " +
                                    "\"${song.layered!!.name}\" on."
                            } else ". Play the keys."
                    )
                }
            ))
            synthSlider(
                below, "Volume — ${song.name}", song.volume, 0f, 1.2f,
                { "${(it * 100).roundToInt()}%" }
            ) { value ->
                song.volume = value
                player.setSynthSongVolume(value, song.name)
                saveSynthLibrary()
            }
            below.addView(row(
                btn("✎ Rename", 17f) {
                    showTextInput("Rename synth song", song.name, false) { name ->
                        val wasPlaying = song.name in player.playingSynthSongs
                        if (wasPlaying) player.stopSynthSong(song.name)
                        if (song.name in synthSelectedSongs) {
                            synthSelectedSongs.remove(song.name)
                            synthSelectedSongs.add(name)
                        }
                        song.name = name
                        saveSynthLibrary()
                        refreshContent()
                        setStatus("Synth song renamed to \"$name\".")
                    }
                },
                btn("Put Into Grid Row", 17f) { sendSynthSongToGrid(song) },
                btn("Export WAV", 17f) { exportSynthSong(song, midi = false) },
                btn("Export MIDI", 17f) { exportSynthSong(song, midi = true) },
                btn("Delete", 17f) {
                    showConfirm(
                        "Delete synth song \"${song.name}\"?",
                        "The saved synth song is deleted. " +
                            "Grid blocks and exports stay.",
                        "Yes, delete"
                    ) {
                        player.stopSynthSong(song.name)
                        synthSelectedSongs.remove(song.name)
                        synthSongs.remove(song)
                        saveSynthLibrary()
                        refreshContent()
                        setStatus("Synth song \"${song.name}\" deleted.")
                    }
                }
            ))
        }
        below.addView(hint(
            "Play Everything Together = grid + vocal tracks + " +
                "ticked synth songs, all at once. Record Everything " +
                "Together records that whole mix AND your synth " +
                "playing as a new synth song. Synth songs keep " +
                "playing on every tab until you stop them."
        ))
        return column
    }

    /** Synth track buttons under the grid (right place, easy). */
    private fun buildGridSynthViews(): List<View> {
        val views = mutableListOf<View>()
        views.add(label(
            "Synth songs — play with the grid", 18f, bold = true
        ))
        views.add(row(
            btn("▶ Play Everything Together", 18f) {
                playEverythingTogether()
            },
            btn("● Record Everything Together", 18f) {
                if (synthRecording) finishSynthRecord()
                else startSynthRecord(
                    overGrid = true, recordEverything = true
                )
            },
            btn("Synth Tab", 18f) { showTab(Tab.SYNTH) }
        ))
        if (synthSongs.isEmpty()) {
            views.add(hint(
                "No synth songs yet. Open the Synth tab, record " +
                    "one, and its Play button appears here."
            ))
        } else {
            for (song in synthSongs.toList()) {
                val playing = song.name in player.playingSynthSongs
                val together = song.name in synthSelectedSongs
                views.add(row(
                    btn(
                        if (playing) {
                            "■ Stop Synth: ${song.name}"
                        } else {
                            "▶ Play Synth: ${song.name}"
                        }, 18f
                    ) { toggleSynthSong(song) },
                    btn(
                        if (together) "☑ Together" else "☐ Together", 16f
                    ) {
                        if (together) synthSelectedSongs.remove(song.name)
                        else synthSelectedSongs.add(song.name)
                        refreshContent()
                    }
                ))
            }
            views.add(btn(
                if (player.synthSongPlaying) "■ Stop Synth Songs"
                else "▶ Play Synth Songs Together", 18f
            ) { toggleSynthSongs() })
        }
        return views
    }

    private fun buildEffectsTab(): View {
        val channelButton = btn("Channel: ${channelLabel(selectedChannelIndex)} ▾", 18f) {
            showChannelChoice()
        }
        return scrollColumn(
            label("Effects — pattern \"${pattern.name}\"", 20f, bold = true),
            hint(
                "Effects for one channel at a time. Choose the channel, then " +
                    "shape its sound. Changes save by themselves."
            ),
            channelButton,
            buildSelectedChannelFxBox()
        )
    }

    private fun buildInstrumentsTab(): View {
        val views = mutableListOf<View>()
        views.add(label("Instruments — pattern \"${pattern.name}\"", 20f, bold = true))
        views.add(
            hint(
                "Every channel has its own instrument sound. Changing a sound " +
                    "never changes the notes, so loops can wear any sounds you like."
            )
        )
        val chosen = channel
        views.add(label("Chosen channel: ${channelLabel(selectedChannelIndex)}", 18f, bold = true))
        val channelButton = btn("Choose channel ▾", 17f) { showChannelChoice() }
        val soundButton = btn("Instrument: ${Names.instrument(chosen.instrument)} ▾", 17f) {
            showInstrumentChoice(selectedChannelIndex)
        }
        views.add(row(channelButton, soundButton))
        val shapeButton = btn("Shape Sound — distortion, pitch, tone", 17f) {
            showShapeSound(selectedChannelIndex)
        }
        views.add(shapeButton)
        views.add(
            row(
                btn("＋ Add Channel", 17f) { showAddChannel() },
                btn("Duplicate", 17f) { duplicateChannel(selectedChannelIndex) },
                btn("Rename", 17f) { renameChannel(selectedChannelIndex) },
                btn("Remove", 17f) { removeChannel(selectedChannelIndex) }
            )
        )
        views.add(hint(cpuHintText()))
        views.add(
            sliderRow("Volume", (chosen.volume * 100).roundToInt(), { "$it%" }) {
                chosen.volume = it / 100f
            }
        )
        views.add(
            sliderRow(
                "Pan",
                ((chosen.pan + 1f) * 50f).roundToInt(),
                { percent ->
                    when {
                        percent < 45 -> "Left ${50 - percent}"
                        percent > 55 -> "Right ${percent - 50}"
                        else -> "Centre"
                    }
                }
            ) { percent ->
                chosen.pan = (percent / 50f - 1f).coerceIn(-1f, 1f)
            }
        )
        views.add(
            sliderRow("Drive", (chosen.drive * 100).roundToInt(), { "$it%" }) {
                chosen.drive = it / 100f
            }
        )
        views.add(hint("Drive: distortion and crunch on this instrument."))
        views.add(
            sliderRow("Cutoff", (chosen.cutoff * 100).roundToInt(), { "$it%" }) {
                chosen.cutoff = it / 100f
            }
        )
        views.add(hint("Cutoff: lower is darker and muffled, higher is brighter."))
        val hearButton = btn("Hear This Instrument", 17f) {
            previewNote(
                chosen.instrument,
                if (chosen.sampleFileName != null) chosen.sampleRootMidi
                else ProjectFactory.defaultMidi(chosen.instrument),
                selectedChannelIndex
            )
        }
        views.add(hearButton)
        views.add(label("Loaded sound for this channel", 18f, bold = true))
        if (chosen.sampleFileName != null) {
            views.add(
                hint(
                    "This channel plays your loaded sound \"${chosen.sampleDisplayName}\" " +
                        "instead of the built-in ${Names.instrument(chosen.instrument)}. " +
                        "Notes stay editable and the keys pitch it up and down."
                )
            )
            val removeSampleButton = btn("Remove Loaded Sound (back to built-in)", 17f) {
                for (eachPattern in project.patterns) {
                    val ch = eachPattern.channels.getOrNull(selectedChannelIndex)
                        ?: continue
                    ch.sampleFileName = null
                    ch.sampleDisplayName = ""
                }
                refreshPlayerMedia()
                scheduleAutosave()
                refreshContent()
                setStatus("Loaded sound removed. Built-in sound is back.")
            }
            views.add(removeSampleButton)
        } else {
            views.add(
                hint(
                    "Load a one-shot sound of your own (a drum hit, a bass stab, " +
                        "any short WAV/MP3/M4A/OGG/FLAC) and this channel will play it " +
                        "instead of the built-in sound, in every pattern."
                )
            )
        }
        val loadSampleButton = btn("Load a One-Shot Sound For This Channel ▾", 18f) {
            pickImportFile(ImportPurpose.SAMPLE, selectedChannelIndex)
        }
        views.add(loadSampleButton)

        views.add(label("All channels (${pattern.channels.size} rows — add as many as you want)", 18f, bold = true))
        views.add(hint("Tap a channel to choose it. Sound ▾ changes its instrument. Shape changes distortion, pitch and tone."))
        views.add(btn("＋ Add Channel — any sound", 17f) { showAddChannel() })
        for ((index, eachChannel) in pattern.channels.withIndex()) {
            val nameButton = btn(
                (if (index == selectedChannelIndex) "▶ " else "") +
                    "${index + 1}. ${eachChannel.displayName()}" +
                    if (eachChannel.sampleFileName != null) {
                        " — loaded: ${eachChannel.sampleDisplayName}"
                    } else "",
                17f
            ) {
                selectedChannelIndex = index
                refreshContent()
                setStatus("${channelLabel(index)} chosen.")
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setButtonActive(nameButton, index == selectedChannelIndex)
            val channelSoundButton = btn("Sound ▾", 16f) { showInstrumentChoice(index) }
            val channelShapeButton = btn("Shape", 16f) { showShapeSound(index) }
            styleButton(channelShapeButton, CryptColors.PANEL, CryptColors.channelColor(index))
            val channelDuplicateButton = btn("Duplicate", 16f) {
                duplicateChannel(index)
            }
            val channelRemoveButton = btn("✕ Remove", 16f) {
                removeChannel(index)
            }
            styleButton(channelRemoveButton, CryptColors.RED_DARK, CryptColors.RED)
            for (rowButton in listOf(
                nameButton, channelSoundButton, channelShapeButton,
                channelDuplicateButton, channelRemoveButton
            )) {
                rowButton.minHeight = dp(60)
                rowButton.minimumHeight = dp(60)
            }
            views.add(
                stretchRow(
                    nameButton, channelSoundButton, channelShapeButton,
                    channelDuplicateButton, channelRemoveButton
                )
            )
        }
        views.add(label("My Sounds", 18f, bold = true))
        val allSounds = (mySounds + project.userSoundPresets).distinctBy { it.name }
        if (allSounds.isEmpty()) {
            views.add(hint("No saved sounds yet. Open Shape Sound, make a sound you love, tap Save This Sound."))
        } else {
            views.add(hint("Tap one to put it on the chosen channel. Hold to delete it."))
            for (preset in allSounds) {
                val presetButton = btn(
                    "${preset.name} — ${Names.instrument(preset.instrument)}", 17f
                ) {
                    preset.applyTo(channel)
                    scheduleAutosave()
                    refreshContent()
                    setStatus("Your sound \"${preset.name}\" is on ${channelLabel(selectedChannelIndex)}.")
                    previewNote(
                        channel.instrument, channel.instrument.defaultMidi,
                        selectedChannelIndex
                    )
                }
                presetButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                presetButton.setOnLongClickListener {
                    showConfirm(
                        "Delete saved sound?",
                        "Delete \"${preset.name}\" from My Sounds?",
                        "Yes, delete it"
                    ) {
                        mySounds.removeAll { it.name == preset.name }
                        saveMySounds()
                        project.userSoundPresets.removeAll { it.name == preset.name }
                        scheduleAutosave()
                        refreshContent()
                        setStatus("\"${preset.name}\" deleted from My Sounds.")
                    }
                    true
                }
                views.add(presetButton)
            }
        }
        return scrollColumn(*views.toTypedArray())
    }

    // =====================================================================
    // Mixer tab
    // =====================================================================

    // =====================================================================
    // DJ Decks (Bunny, Dec 19, StaticBlack DAW only): two digital
    // turntables at the bottom, controls on top, everything else
    // gone while she is in here, exit at the top. Decks load
    // stuff made in the DAW — this song, saved songs, vocals,
    // exports, samples/clips, recent files — and playing a deck
    // never changes the song she is working on.
    // =====================================================================


    /** Undo snapshot autosave(forceUndoSnapshot = true) a sample-track edit. */
    private fun sampleEditBefore() { autosave(forceUndoSnapshot = true) }

    /** Autosave + media refresh scheduleAutosave()
        player.refreshMedia(vocalAudio, clipAudio, sampleAudio) a sample-track edit. */
    private fun sampleEditAfter() {
        scheduleAutosave()
        player.refreshMedia(vocalAudio, clipAudio, sampleAudio)
    }

    private fun sampleEdit(message: () -> String) {
        sampleEditBefore()
        val words = message()
        sampleEditAfter()
        refreshContent()
        setStatus(words)
    }

    /**
     * Sample Track rows in the grid (3.31): whole-song rows
     * like vocal rows. Blocks move/copy/trim/remove, row
     * volume/mute/solo/effects/rename/remove — every edit
     * undoable, pattern notes never touched.
     */
    private fun sampleTrackViews(): List<View> {
        if (project.sampleTracks.isEmpty()) return emptyList()
        val views = mutableListOf<View>()
        views.add(label(
            "Sample Tracks — whole-song rows in the grid",
            19f, bold = true))
        views.add(hint(
            "These rows play with the whole song, like vocal " +
                "rows. Move, copy, trim or remove blocks; " +
                "row volume, mute, solo and effects are " +
                "here. Editing them never changes your " +
                "pattern — Undo brings anything back."))
        for (row in project.sampleTracks.toList()) {
            views.add(label(
                "🎚 ${row.name}" +
                    (if (row.mute) " (muted)" else "") +
                    (if (row.solo) " (solo)" else "") +
                    (if (row.useEffects) {
                        " · ${row.preset.displayName}"
                    } else ""),
                17f, bold = true))
            views.add(row(
                btn(if (row.mute) "Unmute" else "Mute", 15f) {
                    sampleEdit {
                        row.mute = !row.mute
                        if (row.mute) {
                            "Sample track \"${row.name}\" muted."
                        } else {
                            "Sample track \"${row.name}\" unmuted."
                        }
                    }
                },
                btn(if (row.solo) "Solo off" else "Solo", 15f) {
                    sampleEdit {
                        row.solo = !row.solo
                        if (row.solo) {
                            "Only sample track \"${row.name}\" " +
                                "of the sample tracks plays."
                        } else {
                            "Sample track solo off."
                        }
                    }
                },
                btn("Effects: ${row.preset.displayName} ▾", 15f) {
                    val presets = VocalPreset.values()
                    showChoice(
                        "Effect for sample track \"${row.name}\"",
                        presets.map { it.displayName }
                    ) { index ->
                        sampleEdit {
                            SampleTracks.setPreset(
                                row, presets[index])
                        }
                    }
                }
            ))
            views.add(sliderRow(
                "${row.name} volume",
                (row.volume * 100).toInt().coerceIn(0, 125),
                { "$it%" }
            ) { value ->
                row.volume = value / 100f
                scheduleAutosave()
            })
            views.add(row(
                btn("Rename row", 15f) {
                    showTextInput("Sample track name", row.name,
                        false) { name ->
                        sampleEdit {
                            SampleTracks.rename(row, name)
                        }
                    }
                },
                btn("✕ Remove row", 15f) {
                    showConfirm(
                        "Remove sample track?",
                        "Remove \"${row.name}\" and its " +
                            "blocks from the song? Undo " +
                            "brings it back. Your pattern " +
                            "is not touched.",
                        "Yes, remove it"
                    ) {
                        sampleEdit {
                            SampleTracks.removeRow(project, row)
                        }
                    }
                }
            ))
            for (clip in SampleTracks.blocks(project, row)) {
                views.add(label(
                    "Block: ${clip.displayName} · bar " +
                        "${clip.startBar + 1} · " +
                        "${"%.1f".format(clip.playLengthSec())}s" +
                        (if (clip.trimStartSec > 0) {
                            " · starts ${"%.1f".format(
                                clip.trimStartSec)}s in"
                        } else ""),
                    15f))
                views.add(row(
                    btn("◀ Bar", 14f) {
                        sampleEdit {
                            SampleTracks.moveBlock(clip, -1)
                        }
                    },
                    btn("Bar ▶", 14f) {
                        sampleEdit {
                            SampleTracks.moveBlock(clip, 1)
                        }
                    },
                    btn("Copy block", 14f) {
                        sampleEdit {
                            SampleTracks.copyBlock(project, clip)
                        }
                    },
                    btn("✕ Block", 14f) {
                        sampleEdit {
                            SampleTracks.removeBlock(project, clip)
                        }
                    }
                ))
                views.add(row(
                    btn("Trim start +1s", 14f) {
                        sampleEdit {
                            SampleTracks.trimStart(clip, 1.0)
                        }
                    },
                    btn("Trim start −1s", 14f) {
                        sampleEdit {
                            SampleTracks.trimStart(clip, -1.0)
                        }
                    },
                    btn("Trim end −1s", 14f) {
                        sampleEdit {
                            SampleTracks.trimEnd(clip, -1.0)
                        }
                    },
                    btn("Trim end +1s", 14f) {
                        sampleEdit {
                            SampleTracks.trimEnd(clip, 1.0)
                        }
                    }
                ))
            }
        }
        return views
    }

    private fun djTime(seconds: Double): String {
        val total = seconds.coerceAtLeast(0.0).toInt()
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun refreshDjLabels() {
        for (deck in listOf(player.djMixer.deckA, player.djMixer.deckB)) {
            val track = deck.track
            djDeckTitleTexts[deck]?.text = track?.describe()
                ?: "${deck.deckName}: empty — tap Load"
            val bpm = deck.effectiveBpm
            djDeckTimeTexts[deck]?.text =
                "${djTime(deck.positionSec)} / ${djTime(deck.durationSec)}" +
                    " (-${djTime(deck.remainingSec)})" +
                    (if (bpm != null) {
                        " · ${bpm.toInt()} BPM" +
                            if (track?.bpmEstimated == true) {
                                " (est.)"
                            } else ""
                    } else "") +
                    " · tempo ${"%+.0f".format(deck.tempoPercent)}%" +
                    (deck.currentBeat?.let {
                        " · beat ${it.toInt() + 1}"
                    } ?: "") +
                    (track?.keyGuess?.let {
                        " · key guess $it"
                    } ?: "") +
                    (if (deck.loopRegionOn) {
                        " · loop ${deck.loopBeatsNow()?.let {
                            "%.2g".format(it) } ?: "?"} beats"
                    } else if (deck.loop) " · loop on" else "") +
                    (if (deck.fx != DjFx.NONE) {
                        " · ${deck.fx.label}"
                    } else "") +
                    (if (player.djMixer.previewDeck === deck) {
                        " · PREVIEW (solo)"
                    } else "")
            djPlayButtons[deck]?.text =
                if (deck.playing) "■ Pause" else "▶ Play"
            djLoopButtons[deck]?.let {
                setButtonActive(it, deck.loop)
            }
            if (deck !in djSeekTracking) {
                djSeekBars[deck]?.progress =
                    (deck.progress * 1000).toInt()
            }
            djHotCueButtons[deck]?.forEachIndexed { index, button ->
                button.text = if (deck.hotCue(index) != null) {
                    "Hot ${index + 1} ●"
                } else "Hot ${index + 1} +"
                setButtonActive(button, deck.hotCue(index) != null)
            }
            djPlatters[deck]?.invalidate()
            djWaveforms[deck]?.invalidate()
        }
        djSamplerButtons.forEachIndexed { index, button ->
            val pad = player.djMixer.samplerPads.getOrNull(index)
            button.text = when {
                pad?.track == null -> "Pad ${index + 1}\nempty — hold to load"
                pad.playing -> "■ Pad ${index + 1}\n${pad.track!!.name}"
                else -> "▶ Pad ${index + 1}\n${pad.track!!.name}"
            }
            setButtonActive(button, pad?.playing == true)
        }
    }

    /** Big labelled slider, values mapped from 0..1000. */
    private fun djSlider(
        name: String,
        initial: Double,
        min: Double,
        max: Double,
        format: (Double) -> String,
        onChange: (Double) -> Unit
    ): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        val nameLabel = label(name, 16f, bold = true)
        val valueLabel = label(format(initial), 15f)
        valueLabel.setTextColor(CryptColors.MUTED)
        val seek = SeekBar(this)
        seek.max = 1000
        seek.progress = (((initial - min) / (max - min)) * 1000)
            .toInt().coerceIn(0, 1000)
        seek.minHeight = dp(52)
        seek.progressTintList =
            ColorStateList.valueOf(CryptColors.ACCENT)
        seek.thumbTintList =
            ColorStateList.valueOf(CryptColors.PURPLE_BRIGHT)
        seek.setPadding(dp(14), dp(14), dp(14), dp(14))
        seek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?, progress: Int, fromUser: Boolean
                ) {
                    val value = min + (max - min) * progress / 1000.0
                    valueLabel.text = format(value)
                    if (fromUser) onChange(value)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        layout.addView(nameLabel)
        layout.addView(seek, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)))
        layout.addView(valueLabel)
        return layout
    }

    private fun djDeckControls(deck: DjDeck, other: DjDeck): LinearLayout {
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(dp(6), dp(6), dp(6), dp(6))
        fun add(view: View, heightDp: Int? = null) {
            column.addView(view, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                if (heightDp != null) dp(heightDp)
                else ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(3), 0, dp(3)) })
        }
        fun buttonRow(vararg buttons: Button) {
            val rowLayout = LinearLayout(this)
            rowLayout.orientation = LinearLayout.HORIZONTAL
            for (button in buttons) {
                rowLayout.addView(button, LinearLayout.LayoutParams(
                    0, dp(60), 1f).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                })
            }
            add(rowLayout, 66)
        }
        val title = label("", 17f, bold = true)
        djDeckTitleTexts[deck] = title
        add(title)
        val time = label("", 15f)
        time.setTextColor(CryptColors.MUTED)
        djDeckTimeTexts[deck] = time
        add(time)
        val waveform = DjWaveformView(this)
        waveform.deck = deck
        waveform.accent = if (deck === player.djMixer.deckA) {
            CryptColors.PURPLE_BRIGHT
        } else CryptColors.RED
        djWaveforms[deck] = waveform
        add(waveform, 64)
        add(label("Waveform — tap/drag to jump in the track", 13f))
        buttonRow(
            btn("Load onto ${deck.deckName} ▾", 18f) {
                showDjLoadPicker(deck)
            },
            btn("Eject", 17f) {
                player.withAudioLock { deck.eject() }
                djStatusText?.text =
                    "${deck.deckName} ejected — empty and ready. " +
                        "The song and files are untouched."
                refreshDjLabels()
            }
        )
        buttonRow(btn(
            "🎚 Load ONE track/part onto ${deck.deckName} ▾", 16f) {
            showDjPartPicker(deck)
        })
        buttonRow(btn(
            "💾 Save ${deck.deckName} track / put into grid ▾", 16f) {
            val track = deck.track
            if (track == null) {
                djStatusText?.text =
                    "${deck.deckName} is empty. Load a track " +
                        "first. Nothing changed."
            } else {
                showSaveDeckAudio(
                    "${deck.deckName} track", track.stereo.copyOf(),
                    track.name)
            }
        })
        val playButton = btn("▶ Play", 19f) {
            if (deck.track == null) {
                djStatusText?.text =
                    "${deck.deckName} is empty. Tap Load first."
            } else {
                deck.togglePlay()
                refreshDjLabels()
            }
        }
        djPlayButtons[deck] = playButton
        buttonRow(playButton, btn("Cue", 18f) {
            if (!deck.cueButton()) {
                djStatusText?.text =
                    "${deck.deckName} is empty. Tap Load first."
            }
            refreshDjLabels()
        })
        buttonRow(
            btn("Set Cue Here", 16f) {
                deck.setCueHere()
                djStatusText?.text =
                    "${deck.deckName} cue set at ${djTime(deck.positionSec)}."
            },
            btn("Stop", 16f) { deck.stop(); refreshDjLabels() }
        )
        val loopButton = btn("Loop", 16f) {
            deck.loop = !deck.loop
            djStatusText?.text = if (deck.loop)
                "${deck.deckName} will loop from its cue point."
            else "${deck.deckName} loop off."
            refreshDjLabels()
        }
        djLoopButtons[deck] = loopButton
        buttonRow(
            btn("Sync to ${other.deckName}", 16f) {
                val words = deck.syncTo(other)
                // Rebuild so the tempo slider shows the new tempo.
                refreshContent()
                djStatusText?.text = words
            },
            loopButton
        )
        // Hot cues 1-4: tap empty = set here, tap set = jump
        // there and play, hold = clear that one.
        val hotRow = LinearLayout(this)
        hotRow.orientation = LinearLayout.HORIZONTAL
        val hotButtons = mutableListOf<Button>()
        for (index in 0 until DjDeck.HOT_CUES) {
            val hot = btn("Hot ${index + 1} +", 16f) {
                djStatusText?.text = deck.hotCueButton(index)
                refreshDjLabels()
            }
            hot.setOnLongClickListener {
                djStatusText?.text = deck.clearHotCue(index)
                refreshDjLabels()
                true
            }
            hotButtons.add(hot)
            hotRow.addView(hot, LinearLayout.LayoutParams(
                0, dp(60), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        djHotCueButtons[deck] = hotButtons
        add(hotRow, 66)
        // 3.31 real-deck controls: memory cue, preview solo,
        // reverse, key lock, quantize.
        buttonRow(
            btn("Save Memory Cue", 15f) {
                djStatusText?.text = deck.saveMemoryCue()
                refreshDjLabels()
            },
            btn("Memory Cue ▶", 15f) {
                djStatusText?.text = deck.callMemoryCue()
                refreshDjLabels()
            }
        )
        fun toggleBtn(text: String, isOn: () -> Boolean,
                      flip: () -> String): Button {
            val b = btn(text, 15f) {}
            b.setOnClickListener {
                djStatusText?.text = flip()
                setButtonActive(b, isOn())
                refreshDjLabels()
            }
            setButtonActive(b, isOn())
            return b
        }
        buttonRow(
            toggleBtn("🎧 Preview (solo)",
                { player.djMixer.previewDeck === deck }) {
                player.djMixer.togglePreview(deck)
            },
            toggleBtn("Reverse", { deck.reverse }) {
                deck.reverse = !deck.reverse
                if (deck.reverse) "${deck.deckName} playing in reverse."
                else "${deck.deckName} playing forwards again."
            }
        )
        buttonRow(
            toggleBtn("Key Lock", { deck.keyLock }) {
                deck.keyLock = !deck.keyLock
                if (deck.keyLock) "${deck.deckName} key lock on: " +
                    "tempo moves, pitch stays (it can colour " +
                    "the sound a little)."
                else "${deck.deckName} key lock off: tempo and " +
                    "pitch move together, like vinyl."
            },
            toggleBtn("Quantize", { deck.quantize }) {
                deck.quantize = !deck.quantize
                if (deck.quantize) "${deck.deckName} quantize on: " +
                    "cues, loops and beat jumps snap to the beat."
                else "${deck.deckName} quantize off: cues and " +
                    "loops land exactly where you tap."
            }
        )
        // Beat loops 1/2/4/8 + in/out/exit/reloop/resize/move/roll.
        add(label("Beat loop", 15f, bold = true))
        buttonRow(
            btn("Loop 1", 16f) {
                djStatusText?.text = deck.loopBeats(1.0); refreshDjLabels() },
            btn("Loop 2", 16f) {
                djStatusText?.text = deck.loopBeats(2.0); refreshDjLabels() },
            btn("Loop 4", 16f) {
                djStatusText?.text = deck.loopBeats(4.0); refreshDjLabels() },
            btn("Loop 8", 16f) {
                djStatusText?.text = deck.loopBeats(8.0); refreshDjLabels() }
        )
        buttonRow(
            btn("Loop In", 15f) {
                djStatusText?.text = deck.loopInHere(); refreshDjLabels() },
            btn("Loop Out", 15f) {
                djStatusText?.text = deck.loopOutHere(); refreshDjLabels() },
            btn("Exit Loop", 15f) {
                djStatusText?.text = deck.exitLoop(); refreshDjLabels() },
            btn("Reloop", 15f) {
                djStatusText?.text = deck.reloop(); refreshDjLabels() }
        )
        buttonRow(
            btn("Loop ½", 15f) {
                djStatusText?.text = deck.resizeLoop(0.5); refreshDjLabels() },
            btn("Loop ×2", 15f) {
                djStatusText?.text = deck.resizeLoop(2.0); refreshDjLabels() },
            btn("Move ◀", 15f) {
                djStatusText?.text = deck.moveLoop(-4.0); refreshDjLabels() },
            btn("Move ▶", 15f) {
                djStatusText?.text = deck.moveLoop(4.0); refreshDjLabels() }
        )
        fun rollButton(text: String, beats: Double): Button {
            val b = btn(text, 15f) {}
            b.setOnTouchListener { _, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        djStatusText?.text = deck.startRoll(beats)
                        refreshDjLabels(); true
                    }
                    android.view.MotionEvent.ACTION_UP,
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        djStatusText?.text = deck.endRoll()
                        refreshDjLabels(); true
                    }
                    else -> false
                }
            }
            return b
        }
        buttonRow(
            rollButton("Hold: Roll 1 beat", 1.0),
            rollButton("Hold: Roll 2 beats", 2.0)
        )
        add(label("Beat jump", 15f, bold = true))
        buttonRow(
            btn("◀◀ 8", 15f) {
                djStatusText?.text = deck.beatJump(-8.0); refreshDjLabels() },
            btn("◀ 4", 15f) {
                djStatusText?.text = deck.beatJump(-4.0); refreshDjLabels() },
            btn("◀ 1", 15f) {
                djStatusText?.text = deck.beatJump(-1.0); refreshDjLabels() },
            btn("1 ▶", 15f) {
                djStatusText?.text = deck.beatJump(1.0); refreshDjLabels() },
            btn("4 ▶", 15f) {
                djStatusText?.text = deck.beatJump(4.0); refreshDjLabels() },
            btn("8 ▶▶", 15f) {
                djStatusText?.text = deck.beatJump(8.0); refreshDjLabels() }
        )
        buttonRow(
            btn("◀◀ 5s", 16f) { deck.nudgeSeconds(-5.0); refreshDjLabels() },
            btn("5s ▶▶", 16f) { deck.nudgeSeconds(5.0); refreshDjLabels() }
        )
        // Bend: hold to slow/speed the deck a little, like a
        // finger on the platter edge. Touch down/up, no rebuild.
        fun bendButton(text: String, factor: Double): Button {
            val button = btn(text, 16f) {}
            button.setOnTouchListener { _, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        deck.bendFactor = factor; true
                    }
                    android.view.MotionEvent.ACTION_UP,
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        deck.bendFactor = 1.0; true
                    }
                    else -> false
                }
            }
            return button
        }
        buttonRow(
            bendButton("Hold: Slow", 0.92),
            bendButton("Hold: Fast", 1.08)
        )
        // Seek bar (where in the track).
        val seekLabel = label("Place in track", 16f, bold = true)
        add(seekLabel)
        val seekBar = SeekBar(this)
        seekBar.max = 1000
        seekBar.progress = (deck.progress * 1000).toInt()
        seekBar.minHeight = dp(52)
        seekBar.progressTintList =
            ColorStateList.valueOf(CryptColors.ACCENT)
        seekBar.thumbTintList =
            ColorStateList.valueOf(CryptColors.PURPLE_BRIGHT)
        seekBar.setPadding(dp(14), dp(14), dp(14), dp(14))
        seekBar.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?, progress: Int, fromUser: Boolean
                ) {
                    if (fromUser) deck.seekFraction(progress / 1000.0)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    djSeekTracking.add(deck)
                }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    djSeekTracking.remove(deck)
                    refreshDjLabels()
                }
            })
        djSeekBars[deck] = seekBar
        add(seekBar, 52)
        add(djSlider("Tempo (speed + pitch, like vinyl)",
            deck.tempoPercent, -50.0, 50.0,
            { "%+.0f%%".format(it) }) {
            deck.tempoPercent = it; refreshDjLabels()
        })
        add(djSlider("Key shift / pitch (tempo stays)",
            deck.pitchSemitones, -12.0, 12.0,
            { "%+.0f notes".format(it) }) {
            deck.pitchSemitones = it
        })
        add(djSlider("Channel volume (fader)", deck.volume.toDouble(), 0.0, 1.25,
            { "${(it * 100).toInt()}%" }) {
            deck.volume = it.toFloat()
        })
        add(djSlider("Trim / gain (before fader)", deck.trim.toDouble(), 0.0, 2.0,
            { "${(it * 100).toInt()}%" }) {
            deck.trim = it.toFloat()
        })
        // Deck FX: type cycles, amount + echo beats are live.
        val fxButton = btn("FX: ${deck.fx.label} ▾", 16f) {}
        fxButton.setOnClickListener {
            val all = DjFx.values()
            deck.fx = all[(deck.fx.ordinal + 1) % all.size]
            fxButton.text = "FX: ${deck.fx.label} ▾"
            setButtonActive(fxButton, deck.fx != DjFx.NONE)
            djStatusText?.text = if (deck.fx == DjFx.NONE) {
                "${deck.deckName} FX off."
            } else {
                "${deck.deckName} ${deck.fx.label} on — " +
                    "move FX amount to hear more or less."
            }
            refreshDjLabels()
        }
        setButtonActive(fxButton, deck.fx != DjFx.NONE)
        val beatsButton = btn("Echo: ${deck.fxBeats} beats ▾", 15f) {}
        beatsButton.setOnClickListener {
            val choices = listOf(0.25, 0.5, 0.75, 1.0)
            val next = choices.firstOrNull { it > deck.fxBeats + 0.01 }
                ?: choices.first()
            deck.fxBeats = next
            beatsButton.text = "Echo: ${deck.fxBeats} beats ▾"
            djStatusText?.text = "${deck.deckName} echo time " +
                "${deck.fxBeats} beats."
        }
        buttonRow(fxButton, beatsButton)
        add(djSlider("FX amount", deck.fxAmount.toDouble(), 0.0, 1.0,
            { "${(it * 100).toInt()}%" }) {
            deck.fxAmount = it.toFloat()
        })
        add(djSlider("Bass EQ", deck.eqLowDb.toDouble(), -24.0, 12.0,
            { "%+.0f dB".format(it) }) { deck.eqLowDb = it.toFloat() })
        add(djSlider("Mid EQ", deck.eqMidDb.toDouble(), -24.0, 12.0,
            { "%+.0f dB".format(it) }) { deck.eqMidDb = it.toFloat() })
        add(djSlider("Treble EQ", deck.eqHighDb.toDouble(), -24.0, 12.0,
            { "%+.0f dB".format(it) }) { deck.eqHighDb = it.toFloat() })
        add(djSlider("Filter (left dark, right thin)",
            deck.filter.toDouble(), -1.0, 1.0,
            {
                when {
                    it < -0.05 -> "lowpass ${(-it * 100).toInt()}%"
                    it > 0.05 -> "highpass ${(it * 100).toInt()}%"
                    else -> "open"
                }
            }) { deck.filter = it.toFloat() })
        return column
    }

    private fun buildDjTab(): View {
        djDeckTitleTexts.clear(); djDeckTimeTexts.clear()
        djPlayButtons.clear(); djLoopButtons.clear()
        djSeekBars.clear(); djPlatters.clear()
        djHotCueButtons.clear(); djWaveforms.clear()
        djSamplerButtons.clear()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = screenBackground()
        root.setPadding(dp(8), dp(8), dp(8), dp(8))

        // Exit at the top — the only way out she needs, always there.
        val exitButton = btn("✕ Exit DJ Decks — back to the song", 19f) {
            showTab(tabBeforeDj)
        }
        styleButton(exitButton, CryptColors.RED_DARK, CryptColors.RED)
        root.addView(exitButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(64)).apply {
            setMargins(0, 0, 0, dp(4))
        })
        val status = label(
            "Load a song, vocal or export onto each deck, " +
                "press Play on both, and move the crossfader. " +
                "Drag a platter round to scratch. Hot cues: " +
                "tap empty to set, tap set to jump and play, " +
                "hold to clear. Your song " +
                "being edited is not changed by DJing.",
            16f)
        status.setTextColor(CryptColors.MUTED)
        djStatusText = status
        root.addView(status)

        // Controls on top: crossfader + master + stop both.
        root.addView(djSlider(
            "Crossfader  ◀ Deck A · both · Deck B ▶",
            player.djMixer.crossfader.toDouble(), -1.0, 1.0,
            {
                when {
                    it < -0.05 -> "mostly Deck A"
                    it > 0.05 -> "mostly Deck B"
                    else -> "both decks"
                }
            }) { player.djMixer.crossfader = it.toFloat() })
        val masterRow = LinearLayout(this)
        masterRow.orientation = LinearLayout.HORIZONTAL
        masterRow.gravity = Gravity.CENTER_VERTICAL
        val masterSlider = djSlider("DJ master volume",
            player.djMixer.masterVolume.toDouble(), 0.0, 1.25,
            { "${(it * 100).toInt()}%" }) {
            player.djMixer.masterVolume = it.toFloat()
        }
        masterRow.addView(masterSlider, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        masterRow.addView(btn("■ Stop Both Decks", 17f) {
            player.djMixer.stopBoth()
            refreshDjLabels()
        }, LinearLayout.LayoutParams(dp(190), dp(64)).apply {
            setMargins(dp(6), 0, 0, 0)
        })
        root.addView(masterRow)
        val recordDjButton = btn(
            if (recordingDjMix) "■ Done — Save DJ Mix"
            else "● Record DJ Mix — both decks + crossfader",
            18f
        ) { toggleRecordDjMix() }
        if (recordingDjMix) {
            styleButton(recordDjButton,
                CryptColors.RED, CryptColors.RED)
        } else {
            styleButton(recordDjButton,
                CryptColors.RED_DARK, CryptColors.RED)
        }
        root.addView(recordDjButton, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(64)).apply {
            setMargins(0, dp(4), 0, dp(4))
        })

        root.addView(djSlider(
            "Crossfader curve (left smooth blend, right sharp cut)",
            player.djMixer.crossfaderCurve.toDouble(), 0.0, 1.0,
            {
                when {
                    it < 0.33 -> "smooth"
                    it > 0.66 -> "sharp cut"
                    else -> "medium"
                }
            }) { player.djMixer.crossfaderCurve = it.toFloat() })
        // Sampler pads: tap plays/stops, hold loads a clip.
        root.addView(label(
            "Sampler pads — tap to play/stop, HOLD to load " +
                "a clip, sample or vocal", 16f, bold = true))
        val padsRow = LinearLayout(this)
        padsRow.orientation = LinearLayout.HORIZONTAL
        for (index in player.djMixer.samplerPads.indices) {
            val padButton = btn("Pad ${index + 1}", 15f) {
                djStatusText?.text =
                    player.djMixer.samplerPads[index].tap()
                refreshDjLabels()
            }
            padButton.setOnLongClickListener {
                showDjSamplerPicker(index)
                true
            }
            djSamplerButtons.add(padButton)
            padsRow.addView(padButton, LinearLayout.LayoutParams(
                0, dp(64), 1f).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })
        }
        root.addView(padsRow)
        root.addView(djSlider("Sampler volume",
            player.djMixer.samplerVolume.toDouble(), 0.0, 1.25,
            { "${(it * 100).toInt()}%" }) {
            player.djMixer.samplerVolume = it.toFloat()
        })

        // Deck controls side by side (scrolls if the phone is short).
        val decksRow = LinearLayout(this)
        decksRow.orientation = LinearLayout.HORIZONTAL
        decksRow.addView(
            djDeckControls(player.djMixer.deckA, player.djMixer.deckB),
            LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        decksRow.addView(
            djDeckControls(player.djMixer.deckB, player.djMixer.deckA),
            LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val decksScroll = ScrollView(this)
        decksScroll.addView(decksRow)
        root.addView(decksScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Two turntables at the bottom.
        val plattersRow = LinearLayout(this)
        plattersRow.orientation = LinearLayout.HORIZONTAL
        for ((deck, accent) in listOf(
            player.djMixer.deckA to CryptColors.PURPLE_BRIGHT,
            player.djMixer.deckB to CryptColors.RED
        )) {
            val holder = LinearLayout(this)
            holder.orientation = LinearLayout.VERTICAL
            holder.gravity = Gravity.CENTER_HORIZONTAL
            val platter = DjPlatterView(this)
            platter.deck = deck
            platter.accent = accent
            platter.contentDescription =
                "${deck.deckName} turntable. Drag round to scratch."
            platter.onScratch = { velocity ->
                deck.scratchVelocity = velocity
                if (velocity == null) refreshDjLabels()
            }
            djPlatters[deck] = platter
            holder.addView(platter, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(210)))
            holder.addView(label(
                "${deck.deckName} — drag to scratch", 15f, bold = true))
            plattersRow.addView(holder, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(4), 0, dp(4), 0)
            })
        }
        root.addView(plattersRow)
        refreshDjLabels()
        return root
    }

    /** Audio files in one of her chosen folders, newest first. */
    private fun djFilesInChosenFolder(
        kind: SaveKind
    ): List<Pair<String, Uri>> {
        val choice = folderChoice(kind)
        if (!choice.isChosen) return emptyList()
        val out = mutableListOf<Triple<String, Uri, Long>>()
        try {
            val treeUri = Uri.parse(choice.treeUri)
            val childrenUri =
                DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri, DocumentsContract.getTreeDocumentId(treeUri))
            contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ), null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    if (!DjLibrary.isDeckAudio(name) &&
                        !name.lowercase().endsWith(".json")) continue
                    val docUri = DocumentsContract
                        .buildDocumentUriUsingTree(
                            treeUri, cursor.getString(0))
                    val modified =
                        if (cursor.isNull(2)) 0L else cursor.getLong(2)
                    out.add(Triple(name, docUri, modified))
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return out.sortedByDescending { it.third }
            .map { it.first to it.second }
    }

    /** Everything she made that can go on a deck, plain and big. */
    private fun djLibraryItems(): List<DjLibraryItem> {
        val items = mutableListOf<DjLibraryItem>()
        items.add(DjLibraryItem(
            name = project.name.ifBlank { "Untitled song" },
            kind = DjSourceKind.CURRENT_SONG,
            detail = "${project.bpm.roundToInt()} BPM, as it sounds now",
            bpm = project.bpm
        ))
        fun addDir(
            dir: File, kind: DjSourceKind, includeJson: Boolean = false
        ) {
            val files = dir.listFiles()?.filter { file ->
                file.isFile && (DjLibrary.isDeckAudio(file.name) ||
                    (includeJson &&
                        file.name.lowercase().endsWith(".json")))
            }?.sortedByDescending { it.lastModified() } ?: emptyList()
            for (file in files) {
                items.add(DjLibraryItem(
                    name = file.name.removeSuffix(".json"),
                    kind = kind,
                    detail = file.name,
                    locator = file.absolutePath,
                    modifiedMs = file.lastModified()
                ))
            }
        }
        // Individual tracks/parts of this song (3.31): each
        // grid row, vocal track/block, clip, synth part.
        items.addAll(DjTracks.partItems(
            project, synthSongs.map { it.name }))
        addDir(projectsDir(), DjSourceKind.SAVED_SONG, includeJson = true)
        for ((name, uri) in songsInChosenFolder()) {
            items.add(DjLibraryItem(
                name = name.removeSuffix(".json"),
                kind = DjSourceKind.SAVED_SONG,
                detail = "in your Songs folder",
                locator = uri.toString()
            ))
        }
        addDir(vocalsDir(), DjSourceKind.VOCAL)
        for ((name, uri) in djFilesInChosenFolder(SaveKind.VOCALS)) {
            items.add(DjLibraryItem(name, DjSourceKind.VOCAL,
                "in your Vocals folder", uri.toString()))
        }
        addDir(exportsDir(), DjSourceKind.EXPORT, includeJson = true)
        for ((name, uri) in djFilesInChosenFolder(SaveKind.EXPORTS)) {
            items.add(DjLibraryItem(name, DjSourceKind.EXPORT,
                "in your Exports folder", uri.toString()))
        }
        addDir(samplesDir(), DjSourceKind.SAMPLE)
        addDir(clipsDir(), DjSourceKind.CLIP)
        for (recent in recentLoads) {
            items.add(DjLibraryItem(
                name = recent.displayName,
                kind = DjSourceKind.RECENT,
                detail = "loaded before",
                locator = recent.uri,
                modifiedMs = recent.atMs
            ))
        }
        return DjLibrary.ordered(items)
    }

    /**
     * Browse like a real deck (3.31): pick a category first —
     * this song, saved songs, vocals, exports, samples, clips,
     * recent — or a file from the phone, then the track.
     * [padIndex] loads onto a sampler pad instead of a deck.
     */
    private fun showDjLoadPicker(deck: DjDeck) =
        showDjBrowse(deck, null)

    private fun showDjSamplerPicker(padIndex: Int) =
        showDjBrowse(player.djMixer.deckA, padIndex)

    /** Just the individual tracks/parts, plain and big. */
    private fun showDjPartPicker(deck: DjDeck) {
        val parts = DjTracks.partItems(
            project, synthSongs.map { it.name })
        if (parts.isEmpty()) {
            djStatusText?.text = "No individual tracks yet. " +
                "Put notes on the grid or record a vocal " +
                "first. Nothing changed."
            return
        }
        showChoice(
            "Load ONE track/part onto ${deck.deckName} — " +
                "the other deck and your song stay untouched",
            parts.map { it.pickerLabel }
        ) { index -> loadDjItem(deck, parts[index]) }
    }

    private fun showDjBrowse(deck: DjDeck, padIndex: Int?) {
        val target = if (padIndex != null) {
            "Sampler pad ${padIndex + 1}"
        } else deck.deckName
        val items = djLibraryItems()
        val categories = listOf(
            "Everything" to null,
            "This song (whole)" to DjSourceKind.CURRENT_SONG,
            "🎚 Individual tracks / parts" to
                DjSourceKind.TRACK_PART,
            "Saved songs" to DjSourceKind.SAVED_SONG,
            "Vocals / recordings" to DjSourceKind.VOCAL,
            "Exports" to DjSourceKind.EXPORT,
            "Samples" to DjSourceKind.SAMPLE,
            "Clips / loops" to DjSourceKind.CLIP,
            "Recent files" to DjSourceKind.RECENT
        )
        val labels = categories.map { (label, kind) ->
            val count = if (kind == null) items.size
                else items.count { it.kind == kind }
            "$label ($count)"
        } + "📁 Pick a file from this phone…"
        showChoice("Load onto $target — browse", labels) { index ->
            if (index == labels.size - 1) {
                pickDjFile(deck, padIndex)
            } else {
                val kind = categories[index].second
                val filtered = if (kind == null) items
                    else items.filter { it.kind == kind }
                if (filtered.isEmpty()) {
                    djStatusText?.text = "Nothing in " +
                        "${categories[index].first} yet. Save a " +
                        "song, record a vocal or export one and " +
                        "it will show here. Nothing changed."
                } else {
                    showChoice(
                        "Load onto $target — " +
                            categories[index].first,
                        filtered.map { it.pickerLabel }
                    ) { pick ->
                        loadDjItem(deck, filtered[pick],
                            padIndex = padIndex)
                    }
                }
            }
        }
    }

    /** Phone file picker for a deck / sampler pad (SAF). */
    private fun pickDjFile(deck: DjDeck, padIndex: Int?) {
        pendingDjDeck = deck
        pendingDjPad = padIndex
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        intent.type = "*/*"
        intent.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf("audio/*", "application/json",
                "application/octet-stream")
        )
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_DJ_FILE)
        } catch (e: Exception) {
            djStatusText?.text =
                "No file picker opened on this phone: ${e.message}"
        }
    }

    /** Referenced media for a saved song, from the usual folders. */
    private fun djMediaFor(saved: Project):
        Triple<Map<String, FloatArray>, Map<String, FloatArray>,
            Map<String, FloatArray>> {
        val vocals = mutableMapOf<String, FloatArray>()
        for (clip in saved.vocalClips) {
            val file = File(vocalsDir(), clip.fileName)
            if (file.exists()) try {
                vocals[clip.fileName] =
                    EngineBridge.readWav(file.readBytes())
            } catch (e: Exception) { /* plays without it */ }
        }
        val clips = mutableMapOf<String, FloatArray>()
        for (clip in saved.audioClips) {
            val file = File(clipsDir(), clip.fileName)
            if (file.exists()) try {
                clips[clip.fileName] = AudioTools
                    .decodeWavToStereo48k(file.readBytes())
            } catch (e: Exception) { /* plays without it */ }
        }
        val samples = mutableMapOf<String, FloatArray>()
        for (pattern in saved.patterns) {
            for (channel in pattern.channels) {
                val name = channel.sampleFileName ?: continue
                val file = File(samplesDir(), name)
                if (file.exists()) try {
                    samples[name] = AudioTools
                        .decodeWavToMono48k(file.readBytes())
                } catch (e: Exception) { /* synth plays instead */ }
            }
        }
        return Triple(vocals, clips, samples)
    }

    private fun loadDjItem(
        deck: DjDeck, item: DjLibraryItem,
        autoplay: Boolean = false,
        padIndex: Int? = null
    ) {
        djStatusText?.text =
            "Loading \"${item.name}\" onto ${deck.deckName}..."
        // Current song renders from the live project + media;
        // snapshot the maps so the background render is stable.
        loadMediaCache()
        val currentProject = project
        val currentVocals = vocalAudio.toMap()
        val currentClips = clipAudio.toMap()
        val currentSamples = sampleAudio.toMap()
        val bundled = bundledSamples
        val synthSnapshot = synthSongs.toList()
        Thread({
            try {
                val track: DjTrack = when {
                    item.part?.kind == DjPartKind.SYNTH_SONG -> {
                        val song = synthSnapshot.getOrNull(
                            item.part.index)
                            ?: throw IllegalArgumentException(
                                "That synth part is not there " +
                                    "any more. Nothing changed.")
                        DjTracks.fromSynthSong(song)
                    }
                    item.part != null -> DjTracks.fromPart(
                        currentProject, item.part, currentVocals,
                        currentClips, currentSamples, bundled)
                    item.kind == DjSourceKind.CURRENT_SONG ->
                        DjTracks.fromSong(
                            currentProject, currentVocals,
                            currentClips, currentSamples, bundled)
                    item.locator.lowercase().endsWith(".json") ||
                        item.kind == DjSourceKind.SAVED_SONG -> {
                        val text = if (item.locator.startsWith("content:")) {
                            val uri = Uri.parse(item.locator)
                            String(readUriBytesCapped(uri, item.name),
                                Charsets.UTF_8)
                        } else {
                            File(item.locator).readText()
                        }
                        val saved = ProjectIO.load(text)
                        val (vocals, clips, samples) = djMediaFor(saved)
                        DjTracks.fromSong(saved, vocals, clips, samples,
                            bundled, DjSourceKind.SAVED_SONG)
                    }
                    else -> {
                        val bytes = if (
                            item.locator.startsWith("content:")) {
                            readUriBytesCapped(
                                Uri.parse(item.locator), item.name)
                        } else {
                            val file = File(item.locator)
                            ImportLimits.checkFileSize(
                                file.length(), "\"${item.name}\"")
                            file.readBytes()
                        }
                        if (ImportDetect.detect(bytes, item.name) ==
                            ImportKind.PROJECT_JSON) {
                            val saved = ProjectIO.load(
                                String(bytes, Charsets.UTF_8))
                            val (vocals, clips, samples) =
                                djMediaFor(saved)
                            DjTracks.fromSong(saved, vocals, clips,
                                samples, bundled,
                                DjSourceKind.SAVED_SONG)
                        } else {
                            DjTracks.fromStereo(
                                item.name,
                                decodeAudioBytes(bytes, item.name),
                                item.kind)
                        }
                    }
                }
                handler.post {
                    // Swap the deck under the audio lock so the
                    // render thread never sees a half-loaded deck.
                    player.withAudioLock {
                        if (padIndex != null) {
                            player.djMixer.samplerPads[padIndex]
                                .load(track)
                        } else {
                            deck.load(track)
                            if (autoplay) deck.play()
                        }
                    }
                    djStatusText?.text = if (padIndex != null) {
                        "Sampler pad ${padIndex + 1} loaded: " +
                            "${track.describe()}. Tap the pad " +
                            "to play it over the mix."
                    } else {
                        "${deck.deckName} loaded: ${track.describe()}." +
                            if (autoplay) " Playing." else {
                                " Press Play on ${deck.deckName}."
                            }
                    }
                    refreshDjLabels()
                }
            } catch (e: Exception) {
                handler.post {
                    djStatusText?.text =
                        "\"${item.name}\" could not go on " +
                            "${deck.deckName}: ${e.message} " +
                            "Nothing changed."
                }
            }
        }, "cryptwave-dj-load").apply { isDaemon = true }.start()
    }

    private fun buildMixerTab(): View {
        val views = mutableListOf<View>()
        views.add(label("Mixer — pattern \"${pattern.name}\"", 20f, bold = true))
        views.add(
            sliderRow(
                "Master volume",
                (project.masterVolume * 100).roundToInt(),
                { "$it%" }
            ) { project.masterVolume = it / 100f }
        )
        views.add(hint("Master volume is the loudness of the whole song."))
        views.add(hint(cpuHintText()))
        views.add(btn("Mastering + loudness check ▾", 17f) { showMasteringDialog() })
        for (busName in listOf("Drums", "Bass", "Music", "Vocals")) {
            val level = project.busLevels[busName] ?: 1f
            views.add(sliderRow(
                "$busName bus", (level * 100).roundToInt(), { "$it%" }
            ) { project.busLevels[busName] = it / 100f })
        }
        views.add(hint("Bus faders move every channel on that bus together. Assign buses in the channel box below."))

        // Effects for the chosen channel, in their own box so choosing a
        // channel below can rebuild just this part. Same box as Effects tab.
        val fxContainer = FrameLayout(this)
        fxContainer.addView(buildSelectedChannelFxBox())
        views.add(fxContainer)

        views.add(label("Channels", 18f, bold = true))
        views.add(
            hint(
                "Tap a channel name to choose it for effects, Keys and Piano Roll. " +
                    "Mute silences a channel. Solo plays only the solo channels."
            )
        )
        val channelNameButtons = mutableListOf<Button>()
        for ((index, eachChannel) in pattern.channels.withIndex()) {
            val nameButton = btn(
                (if (index == selectedChannelIndex) "▶ " else "") +
                    "${index + 1}. ${eachChannel.displayName()}",
                17f
            ) {
                selectedChannelIndex = index
                for ((buttonIndex, button) in channelNameButtons.withIndex()) {
                    val other = pattern.channels[buttonIndex]
                    button.text = (if (buttonIndex == selectedChannelIndex) "▶ " else "") +
                        "${buttonIndex + 1}. ${other.displayName()}"
                    setButtonActive(button, buttonIndex == selectedChannelIndex)
                }
                fxContainer.removeAllViews()
                fxContainer.addView(buildSelectedChannelFxBox())
                setStatus(
                    "${channelLabel(index)} chosen. " +
                        "Its effects are in the box at the top."
                )
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setButtonActive(nameButton, index == selectedChannelIndex)
            channelNameButtons.add(nameButton)

            val muteButton = btn(if (eachChannel.mute) "Muted" else "Mute", 16f) {}
            muteButton.setOnClickListener {
                eachChannel.mute = !eachChannel.mute
                muteButton.text = if (eachChannel.mute) "Muted" else "Mute"
                setButtonActive(muteButton, eachChannel.mute, danger = true)
                scheduleAutosave()
            }
            setButtonActive(muteButton, eachChannel.mute, danger = true)

            val soloButton = btn(if (eachChannel.solo) "Solo ON" else "Solo", 16f) {}
            soloButton.setOnClickListener {
                eachChannel.solo = !eachChannel.solo
                soloButton.text = if (eachChannel.solo) "Solo ON" else "Solo"
                setButtonActive(soloButton, eachChannel.solo)
                scheduleAutosave()
            }
            setButtonActive(soloButton, eachChannel.solo)

            views.add(stretchRow(nameButton, muteButton, soloButton))
            views.add(
                sliderRow(
                    "Volume — ${eachChannel.displayName()}",
                    KeyboardLayout.volumeGainToPercent(eachChannel.volume)
                        .coerceAtMost(100),
                    { "$it%" },
                    onRelease = {
                        if (!player.playing) {
                            previewNote(
                                eachChannel.instrument,
                                eachChannel.instrument.defaultMidi,
                                index
                            )
                        }
                    }
                ) { percent ->
                    eachChannel.volume = KeyboardLayout.volumePercentToGain(percent)
                }
            )
            views.add(
                sliderRow(
                    "Pan",
                    ((eachChannel.pan + 1f) * 50f).roundToInt(),
                    { percent ->
                        when {
                            percent < 45 -> "Left ${50 - percent}"
                            percent > 55 -> "Right ${percent - 50}"
                            else -> "Centre"
                        }
                    }
                ) { percent ->
                    eachChannel.pan = (percent / 50f - 1f).coerceIn(-1f, 1f)
                }
            )
        }
        return scrollColumn(*views.toTypedArray())
    }

    // =====================================================================
    // Menu tab: project save/load/new, export, report, about, donate
    // =====================================================================

    private fun buildMenuTab(): View {
        val views = mutableListOf<View>()
        val headerArt = com.bunny.cryptwave.ui.CryptHeaderView(this)
        headerArt.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(150)
        )
        views.add(headerArt)
        views.add(label("Menu — your project", 20f, bold = true))
        views.add(hint(cpuHintText()))

        views.add(label("Song name", 17f, bold = true))
        val nameInput = EditText(this)
        nameInput.setText(project.name)
        nameInput.textSize = 19f
        nameInput.setTextColor(CryptColors.TEXT)
        nameInput.minHeight = dp(60)
        views.add(nameInput)
        val useNameButton = btn("Use This Name", 17f) {
            val name = nameInput.text.toString().trim()
            if (name.isNotEmpty()) {
                project.name = name
                autosave()
                setStatus("Song is now called \"$name\".")
            }
        }
        views.add(useNameButton)

        val saveButton = btn("Save Song", 18f) { saveProjectToFile() }
        views.add(saveButton)
        views.add(hint("Saves under the song name above. The app also autosaves by itself."))

        val loadButton = btn("Load a Saved Song ▾", 18f) { showLoadChoice() }
        views.add(loadButton)
        views.add(
            hint(
                "Saved songs in your Songs folder (below) show here too."
            )
        )

        views.add(label("Where things save", 19f, bold = true))
        views.add(
            hint(
                "Pick a folder on your phone for each kind of thing — " +
                    "songs, project files, vocals and exports can each " +
                    "go somewhere different. The usual copy inside " +
                    "StaticBlack DAW (or Downloads) is always kept too, so if " +
                    "a folder is moved or deleted, saving falls back to " +
                    "the usual place and tells you plainly. Nothing is " +
                    "ever lost."
            )
        )
        for (kind in SaveKind.values()) {
            val choice = folderChoice(kind)
            views.add(btn(SaveFolders.buttonWords(kind, choice), 18f) {
                chooseSaveFolder(kind)
            })
            views.add(hint(SaveFolders.whereWords(kind, choice)))
        }

        views.add(label("Load from other places", 19f, bold = true))
        val loadFromButton = btn("Load From Other Places ▾", 18f) { showLoadFromMenu() }
        views.add(loadFromButton)
        views.add(btn("Recent Files You Loaded ▾", 18f) { showRecentLoads() })
        views.add(
            hint(
                "The file picker remembers where you last loaded from " +
                    "and opens there next time."
            )
        )
        views.add(
            hint(
                "Audio files (WAV, MP3, M4A, OGG, FLAC — whatever this phone can decode), " +
                    "MIDI files from other music makers, StaticBlack DAW project/stems ZIPs, " +
                    "and one-shot sounds for channels. You can also open or share a file " +
                    "to StaticBlack DAW from another app. " +
                    "Only load sounds you have the right to use — your own recordings, " +
                    "or files you bought or were given permission for."
            )
        )
        val beatboxButton = btn("Beatbox It — mouth beat to blocks", 18f) {
            showBeatboxDialog()
        }
        styleButton(beatboxButton, CryptColors.RED_DARK, CryptColors.RED)
        views.add(beatboxButton)
        views.add(
            hint("Beatbox with your mouth and the sequencer blocks fill themselves in.")
        )

        val newDemoButton = btn("New Demo Song", 18f) {
            showConfirm(
                "Start a new demo song?",
                "Your current song is autosaved, but unsaved changes to it will be replaced " +
                    "by the demo song. Save first if you want to keep it.",
                "Yes, new demo song"
            ) {
                val demo = try {
                    DemoProject.create()
                } catch (e: Exception) {
                    ProjectFactory.emptyProject()
                }
                replaceProject(demo, "New demo song loaded. Press Play to hear it.")
            }
        }
        views.add(newDemoButton)

        val newEmptyButton = btn("New Empty Song", 18f) {
            showConfirm(
                "Start a new empty song?",
                "Your current song is autosaved, but unsaved changes to it will be replaced " +
                    "by an empty song. Save first if you want to keep it.",
                "Yes, new empty song"
            ) {
                replaceProject(
                    ProjectFactory.emptyProject(),
                    "New empty song. Tap squares on the Pattern tab, or load a loop."
                )
            }
        }
        views.add(newEmptyButton)

        views.add(label("Export — play anywhere", 19f, bold = true))
        val exportWavButton = btn("Export WAV", 18f) { exportWav() }
        views.add(exportWavButton)
        views.add(hint("WAV: best quality, big file. Plays everywhere."))
        val exportM4aButton = btn("Export M4A", 18f) { exportM4a() }
        views.add(exportM4aButton)
        views.add(hint("M4A: small file, plays on phones."))
        if (ExportEncoders.hasMp3Encoder()) {
            val exportMp3Button = btn("Export MP3", 18f) { exportMp3() }
            views.add(exportMp3Button)
            views.add(hint("MP3: small file, plays almost everywhere."))
        } else {
            views.add(
                hint(
                    "MP3 isn't available on this phone, M4A is the small-file choice."
                )
            )
        }
        val shareButton = btn("Share Last Export", 17f) {
            val file = lastExportFile
            if (file != null && file.exists()) {
                shareFile(file, lastExportMime)
            } else {
                setStatus("Export something first, then you can share it.")
            }
        }
        views.add(shareButton)
        views.add(
            hint(
                "Exports go to your Exports folder above if you picked " +
                    "one, otherwise to Downloads. If neither is possible " +
                    "on this phone, the share sheet opens instead."
            )
        )

        views.add(label("Export — edit in other music makers", 19f, bold = true))
        val exportMidiSongButton = btn("Export MIDI Song", 18f) { exportMidiSong() }
        views.add(exportMidiSongButton)
        views.add(
            hint(
                "MIDI song: all the notes of the whole song, for other music makers. " +
                    "Pitch changes travel as notes; distortion has no MIDI meaning, " +
                    "so export WAV or stems for the exact sound."
            )
        )
        val exportMidiPatternButton = btn(
            "Export MIDI Pattern (\"${pattern.name}\")", 18f
        ) { exportMidiPattern() }
        views.add(exportMidiPatternButton)
        views.add(hint("MIDI pattern: just the current pattern's notes."))
        val exportStemsButton = btn("Export Stems (ZIP of WAVs)", 18f) { exportStems() }
        views.add(exportStemsButton)
        views.add(
            hint(
                "Stems: one WAV file per track (kick, bass, vocals and so on), " +
                    "zipped together, for mixing in other music makers."
            )
        )
        val exportProjectButton = btn("Export Project File (ZIP, with audio)", 18f) {
            exportProjectFile()
        }
        views.add(exportProjectButton)
        views.add(
            hint(
                "Project file: this song exactly as it is, with its vocals, loaded " +
                    "clips and sounds inside one ZIP. Load it back here any time from " +
                    "Load From Other Places — everything comes back together."
            )
        )

        views.add(label("Information — MIDI keyboard/controller", 19f, bold = true))
        views.add(
            hint(
                "A MIDI keyboard/controller controls StaticBlack DAW. " +
                    "Plug in a USB MIDI keyboard, or pair a Bluetooth MIDI " +
                    "keyboard in Android Bluetooth settings first. Then tap " +
                    "MIDI Keyboard on Keys, Synth, or below and tap Connect. " +
                    "Keys side plays the chosen row; Synth side plays the " +
                    "synthesizer only — never both. Sustain pedal, pitch " +
                    "bend and mod wheel work on Synth, and MIDI Learn can " +
                    "give one knob the master-volume job. Record My Keys " +
                    "and Record Synth record your MIDI playing."
            )
        )
        views.add(midiKeyboardButton())
        views.add(label("Look", 19f, bold = true))
        val themeButton = btn("Theme: ${CryptColors.themeName} ▾", 18f) {
            showChoice("Choose the look", CryptColors.THEMES) { index ->
                CryptColors.applyTheme(CryptColors.THEMES[index])
                savePreferences()
                rebuildUi()
                setStatus("Look changed to ${CryptColors.themeName}.")
            }
        }
        views.add(themeButton)
        views.add(btn("Glass Colour ▾ (Aero tint + my own colour)", 18f) {
            showGlassTint()
        })
        views.add(hint("Violet Crypt, Blood Red, Toxic Teal, Mono, Cathedral Gold or Ultraviolet. Remembered next time."))
        val aboutButton = btn("About and Licences", 18f) { showAbout() }
        views.add(aboutButton)
        views.add(label("StaticBlack DAW V$VERSION", 16f))

        val reportButton = btn(
            "Email / report a problem: zoeflapjacks@gmail.com", 17f
        ) { reportProblem() }
        views.add(reportButton)
        views.add(
            hint(
                "Opens your email app with a message to zoeflapjacks@gmail.com. " +
                    "Nothing is attached — you write what happened and press send yourself."
            )
        )

        // Donate is always the very last thing in the menu. No pop-ups, ever.
        views.add(label("Donations — StaticBlack DAW", 19f, bold = true))
        views.add(
            hint(
                "StaticBlack DAW is made with love. If it helps your music, " +
                    "a donation keeps new sounds and tools coming. No pop-ups, no nagging."
            )
        )
        val donateButton = btn("Donate to StaticBlack DAW: Cash App \$Zoeflapjacks", 18f) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://cash.app/\$Zoeflapjacks"))
                )
            } catch (e: Exception) {
                copyDonateTag()
            }
        }
        donateButton.setOnLongClickListener {
            copyDonateTag()
            true
        }
        styleButton(donateButton, CryptColors.PANEL_DARK, CryptColors.MAGENTA)
        views.add(donateButton)
        views.add(hint("Tap to open Cash App. Long-press to copy the tag."))

        return scrollColumn(*views.toTypedArray())
    }

    private fun copyDonateTag() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Cash App tag", "\$Zoeflapjacks"))
        setStatus("Cash App tag \$Zoeflapjacks copied.")
    }

    private fun projectsDir(): File {
        val dir = File(filesDir, "projects")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    // =====================================================================
    // Where things save (3.23, Bunny): she picks a folder on her phone
    // for songs, project files, vocals and exports — each its own.
    // The usual internal copy is ALWAYS kept too, so if a chosen
    // folder goes away saving falls back to the usual place and says
    // so in plain words. Nothing is ever lost to a missing folder.
    // =====================================================================

    private fun folderChoice(kind: SaveKind): SaveFolderChoice =
        saveFolders[kind] ?: SaveFolderChoice()

    /** Big plain choice: pick a folder, or go back to the usual place. */
    private fun chooseSaveFolder(kind: SaveKind) {
        val choice = folderChoice(kind)
        val options = mutableListOf("Choose a folder on this phone…")
        if (choice.isChosen) {
            options.add("Use the usual place instead (${kind.usualPlace})")
        }
        showChoice(
            "${kind.label} — where should they save?\n" +
                SaveFolders.whereWords(kind, choice),
            options
        ) { index ->
            if (index == 1) {
                // Back to usual: hand the folder permission back.
                try {
                    contentResolver.releasePersistableUriPermission(
                        Uri.parse(choice.treeUri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                } catch (e: Exception) {
                    // Already gone — that is fine.
                }
                saveFolders[kind] = SaveFolderChoice()
                savePreferences()
                refreshContent()
                setStatus(
                    "${kind.label} will save the usual way again: " +
                        "${kind.usualPlace}."
                )
            } else {
                pendingFolderKind = kind
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                intent.addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                )
                if (choice.isChosen && Build.VERSION.SDK_INT >= 26) {
                    intent.putExtra(
                        DocumentsContract.EXTRA_INITIAL_URI,
                        Uri.parse(choice.treeUri)
                    )
                }
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(intent, REQUEST_CHOOSE_FOLDER)
                } catch (e: Exception) {
                    setStatus(
                        "No folder picker opened on this phone, so " +
                            "${kind.label.lowercase()} keep saving the " +
                            "usual way: ${kind.usualPlace}. Nothing is lost."
                    )
                }
            }
        }
    }

    private fun onFolderPicked(kind: SaveKind, treeUri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: Exception) {
            // Some providers hand out no persistable grant; the
            // folder still works this session and the usual copy
            // is always kept.
        }
        val displayName = treeDisplayName(treeUri)
        saveFolders[kind] = SaveFolderChoice(treeUri.toString(), displayName)
        savePreferences()
        if (currentTab == Tab.MENU) refreshContent()
        setStatus(
            "${kind.label} will also save in your folder " +
                "\"$displayName\". The usual copy (${kind.usualPlace}) " +
                "is still kept too, so nothing can be lost."
        )
    }

    private fun treeDisplayName(treeUri: Uri): String {
        try {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri, DocumentsContract.getTreeDocumentId(treeUri)
            )
            contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        } catch (e: Exception) {
            // Fall through to the name inside the URI.
        }
        return SaveFolders.displayNameFromTreeUri(treeUri.toString())
    }

    /**
     * Copy [file] into her chosen folder for [kind], updating the
     * same-named file there if it exists (saving again updates,
     * never piles up copies). Returns plain words for the status
     * line: "" when no folder is chosen (usual place, no fuss),
     * saved-in-folder words on success, plain fallback words when
     * the folder could not be used. The usual copy must already
     * exist before this is called — it is the safety net.
     */
    private fun copyToChosenFolder(kind: SaveKind, file: File): String {
        val choice = folderChoice(kind)
        if (!choice.isChosen) return ""
        return try {
            writeIntoTree(choice, file)
            SaveFolders.savedInFolderWords(kind, choice)
        } catch (e: Exception) {
            SaveFolders.fallbackWords(kind, choice)
        }
    }

    private fun writeIntoTree(choice: SaveFolderChoice, file: File) {
        val treeUri = Uri.parse(choice.treeUri)
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        var existingDocId: String? = null
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri, rootDocId
        )
        contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)
                val mime = cursor.getString(2)
                if (name == file.name &&
                    mime != DocumentsContract.Document.MIME_TYPE_DIR
                ) {
                    existingDocId = cursor.getString(0)
                    break
                }
            }
        }
        val docUri = if (existingDocId != null) {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, existingDocId)
        } else {
            DocumentsContract.createDocument(
                contentResolver,
                DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId),
                SaveFolders.mimeFor(file.name),
                file.name
            ) ?: throw IllegalStateException("folder refused the file")
        }
        val output = contentResolver.openOutputStream(docUri, "wt")
            ?: throw IllegalStateException("folder refused the file")
        output.use { stream -> stream.write(file.readBytes()) }
    }

    /** Vocal copy to her vocals folder, off the UI thread. */
    private fun copyVocalToFolderLater(file: File) {
        if (!folderChoice(SaveKind.VOCALS).isChosen) return
        Thread({
            val words = copyToChosenFolder(SaveKind.VOCALS, file)
            if (words.contains("could not be used")) {
                handler.post { setStatus(words) }
            }
        }, "cryptwave-vocal-folder").apply { isDaemon = true }.start()
    }

    /** Songs sitting in her chosen songs folder, newest first. */
    private fun songsInChosenFolder(): List<Pair<String, Uri>> {
        val choice = folderChoice(SaveKind.SONG)
        if (!choice.isChosen) return emptyList()
        val out = mutableListOf<Triple<String, Uri, Long>>()
        try {
            val treeUri = Uri.parse(choice.treeUri)
            val childrenUri =
                DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri, DocumentsContract.getTreeDocumentId(treeUri)
                )
            contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ),
                null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1) ?: continue
                    if (!name.lowercase().endsWith(".json")) continue
                    val docUri = DocumentsContract
                        .buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                    val modified = if (cursor.isNull(2)) 0L else cursor.getLong(2)
                    out.add(Triple(name, docUri, modified))
                }
            }
        } catch (e: Exception) {
            // Folder gone: the usual saved songs still list below.
            return emptyList()
        }
        return out.sortedByDescending { it.third }
            .map { it.first to it.second }
    }

    /** Recent files she loaded — one tap loads the same file again. */
    private fun showRecentLoads() {
        if (recentLoads.isEmpty()) {
            setStatus(
                "Nothing loaded from other places yet. Load a file " +
                    "once and it will be remembered here."
            )
            return
        }
        showChoice(
            "Recent files you loaded",
            recentLoads.map { it.displayName }
        ) { index ->
            val recent = recentLoads[index]
            val purpose = ImportPurpose.values()
                .firstOrNull { it.name == recent.purpose }
                ?: ImportPurpose.ANY
            importFromUri(Uri.parse(recent.uri), purpose)
        }
    }

    private fun safeFileName(name: String): String {
        val cleaned = name.trim().replace(Regex("[^A-Za-z0-9 _-]"), "").trim()
        // Cap so a very long song name still saves (extension is
        // added by callers; 200 chars leaves room for it).
        val capped = cleaned.take(200).trim()
        return if (capped.isEmpty()) "Untitled Song" else capped
    }

    private fun saveProjectToFile() {
        try {
            val file = File(projectsDir(), safeFileName(project.name) + ".json")
            file.writeText(EngineBridge.saveProject(project))
            autosave()
            val folderWords = copyToChosenFolder(SaveKind.SONG, file)
            setStatus(
                "Song \"${project.name}\" saved." +
                    if (folderWords.isEmpty()) "" else " $folderWords."
            )
        } catch (e: Exception) {
            setStatus("The song could not be saved: ${e.message}")
        }
    }

    private fun showLoadChoice() {
        val files = projectsDir().listFiles { file -> file.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
        val folderSongs = songsInChosenFolder()
        if (files.isEmpty() && folderSongs.isEmpty()) {
            setStatus(
                "No saved songs yet. Tap Save Song first — or load " +
                    "one from other places."
            )
            return
        }
        val labels = files.map { it.name.removeSuffix(".json") } +
            folderSongs.map {
                it.first.removeSuffix(".json") + " (in your Songs folder)"
            }
        showChoice("Load which saved song?", labels) { index ->
            try {
                val text = if (index < files.size) {
                    files[index].readText()
                } else {
                    val uri = folderSongs[index - files.size].second
                    contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    } ?: throw IllegalStateException("file could not be opened")
                }
                val loaded = EngineBridge.loadProject(text)
                replaceProject(
                    loaded,
                    "Song \"${loaded.name}\" loaded. Press Play to hear it."
                )
            } catch (e: Exception) {
                setStatus("That saved song could not be loaded: ${e.message}")
            }
        }
    }

    private fun exportsDir(): File {
        val dir = File(filesDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Run an export on a background thread: build the file, save it to
     * Downloads when possible (Android 10+), otherwise open the share sheet.
     * Plain success message with the file name either way.
     */
    private fun runExport(
        what: String,
        kind: SaveKind = SaveKind.EXPORTS,
        work: () -> Pair<File, String>
    ) {
        setStatus("Making $what of \"${project.name}\"... this can take a moment.")
        Thread({
            try {
                loadMediaCache()
                val (file, mime) = work()
                lastExportFile = file
                lastExportMime = mime
                // Her chosen folder for this kind comes first; the
                // usual Downloads/share route is the plain fallback.
                val folderWords = copyToChosenFolder(kind, file)
                val inFolder = folderWords.startsWith("also saved")
                val inDownloads = if (inFolder) false
                    else copyToDownloads(file, mime)
                handler.post {
                    when {
                        inFolder -> setStatus(
                            "Saved: ${file.name} — $folderWords."
                        )
                        inDownloads -> setStatus(
                            "Saved: ${file.name} — in your Downloads folder." +
                                if (folderWords.isEmpty()) ""
                                else " $folderWords"
                        )
                        else -> {
                            setStatus(
                                "Saved: ${file.name}. Choose where to send " +
                                    "it in the share sheet." +
                                    if (folderWords.isEmpty()) ""
                                    else " $folderWords"
                            )
                            shareFile(file, mime)
                        }
                    }
                }
            } catch (t: Throwable) {
                handler.post { setStatus("Export failed: ${t.message}") }
            }
        }, "cryptwave-export").apply { isDaemon = true }.start()
    }

    private fun renderSongPcm(): FloatArray {
        val raw = EngineBridge.renderSong(
            project, vocalAudio, clipAudio, sampleAudio, bundledSamples)
        return StudioTools.master(
            raw, AudioPlayer.SAMPLE_RATE, project.masterPreset,
            project.exportNormalize, project.exportFadeOut
        ).audio
    }

    private fun exportWav() {
        runExport("a WAV file") {
            val stereo = renderSongPcm()
            val file = File(exportsDir(), safeFileName(project.name) + ".wav")
            file.writeBytes(EngineBridge.writeWav(stereo, 2))
            file to "audio/wav"
        }
    }

    private fun exportM4a() {
        runExport("an M4A file") {
            val stereo = renderSongPcm()
            val file = File(exportsDir(), safeFileName(project.name) + ".m4a")
            ExportEncoders.encodeM4a(stereo, AudioPlayer.SAMPLE_RATE, file)
            file to "audio/mp4"
        }
    }

    private fun exportMp3() {
        if (!ExportEncoders.hasMp3Encoder()) {
            setStatus("MP3 isn't available on this phone, M4A is the small-file choice.")
            return
        }
        runExport("an MP3 file") {
            val stereo = renderSongPcm()
            val file = File(exportsDir(), safeFileName(project.name) + ".mp3")
            ExportEncoders.encodeMp3(stereo, AudioPlayer.SAMPLE_RATE, file)
            file to "audio/mpeg"
        }
    }

    private fun exportMidiSong() {
        // Empty song: plain refusal, no silent file written.
        val notes = project.blocks.sumOf { block ->
            project.patterns.getOrNull(block.patternIndex)
                ?.channels?.sumOf { it.notes.size } ?: 0
        }
        if (notes == 0) {
            setStatus(
                "This song has no notes yet, so there is no " +
                    "MIDI to export. Put some blocks on the " +
                    "grid first. Nothing was written."
            )
            return
        }
        runExport("a MIDI file of the whole song") {
            val file = File(exportsDir(), safeFileName(project.name) + ".mid")
            file.writeBytes(EngineBridge.midiSong(project))
            file to "audio/midi"
        }
    }

    private fun exportMidiPattern() {
        val patternIndex = currentPatternIndex
        val patternName = pattern.name
        if (pattern.channels.all { it.notes.isEmpty() }) {
            setStatus(
                "Pattern \"$patternName\" has no notes yet, " +
                    "so there is no MIDI to export. Put some " +
                    "blocks on the grid first. " +
                    "Nothing was written."
            )
            return
        }
        runExport("a MIDI file of pattern \"$patternName\"") {
            val file = File(
                exportsDir(),
                safeFileName(project.name) + " - " + safeFileName(patternName) + ".mid"
            )
            file.writeBytes(EngineBridge.midiPattern(project, patternIndex))
            file to "audio/midi"
        }
    }

    private fun exportStems() {
        runExport("stems (one WAV per track, zipped)") {
            val stems = EngineBridge.renderStems(project, vocalAudio, clipAudio, sampleAudio, bundledSamples)
            if (stems.isEmpty()) {
                throw IllegalStateException("No tracks to export yet.")
            }
            val file = File(exportsDir(), safeFileName(project.name) + " stems.zip")
            ZipOutputStream(file.outputStream().buffered()).use { zip ->
                for ((trackName, stereo) in stems) {
                    zip.putNextEntry(ZipEntry(safeFileName(trackName) + ".wav"))
                    zip.write(EngineBridge.writeWav(stereo, 2))
                    zip.closeEntry()
                }
            }
            file to "application/zip"
        }
    }

    private fun exportProjectFile() {
        runExport("a project file", SaveKind.PROJECT) {
            loadMediaCache()
            // Bundle the project with every audio file it references, so it
            // re-opens exactly — vocals, loaded clips and channel sounds.
            val media = HashMap<String, ByteArray>()
            for (name in project.referencedMedia()) {
                val file = listOf(vocalsDir(), clipsDir(), samplesDir())
                    .map { File(it, name) }
                    .firstOrNull { it.exists() }
                if (file != null) media[name] = file.readBytes()
            }
            val bundle = ZipImport.writeProjectBundle(project, media)
            val file = File(
                exportsDir(),
                safeFileName(project.name) + ".cryptwave.zip"
            )
            file.writeBytes(bundle)
            // Also keep a plain copy with the saved songs, so it can be
            // re-opened here from Load a Saved Song.
            File(projectsDir(), safeFileName(project.name) + ".json")
                .writeText(EngineBridge.saveProject(project))
            file to "application/zip"
        }
    }

    /** Copy an exported file into the public Downloads folder (Android 10+). */
    private fun copyToDownloads(file: File, mime: String): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return try {
            val values = ContentValues()
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            values.put(MediaStore.MediaColumns.MIME_TYPE, mime)
            // Column name as a literal so this also runs on older Android.
            values.put("relative_path", "Download/StaticBlackDAW")
            val uri = contentResolver.insert(
                MediaStore.Files.getContentUri("external"), values
            ) ?: return false
            val output = contentResolver.openOutputStream(uri) ?: return false
            output.use { stream -> stream.write(file.readBytes()) }
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun shareFile(file: File, mime: String) {
        try {
            val uri = Uri.Builder()
                .scheme("content")
                .authority("com.bunny.cryptwave.exports")
                .appendPath(file.name)
                .build()
            val intent = Intent(Intent.ACTION_SEND)
            intent.type = mime
            intent.putExtra(Intent.EXTRA_STREAM, uri)
            intent.putExtra(Intent.EXTRA_SUBJECT, project.name)
            intent.clipData = ClipData.newRawUri(file.name, uri)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, "Share \"${file.name}\""))
        } catch (e: Exception) {
            setStatus("Sharing did not open: ${e.message}")
        }
    }

    private fun reportProblem() {
        val subject = Uri.encode("StaticBlack DAW problem report")
        val body = Uri.encode(
            "What happened:\n\n\n" +
                "---\n" +
                "StaticBlack DAW version $VERSION\n" +
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                "Phone: ${Build.MANUFACTURER} ${Build.MODEL}\n"
        )
        val intent = Intent(
            Intent.ACTION_SENDTO,
            Uri.parse("mailto:zoeflapjacks@gmail.com?subject=$subject&body=$body")
        )
        try {
            startActivity(intent)
        } catch (e: Exception) {
            setStatus("No email app found. You can write to zoeflapjacks@gmail.com yourself.")
        }
    }

    // =====================================================================
    // Load stuff from other places: audio, MIDI, project/stems ZIP, samples.
    // Only files the user picks are loaded; nothing is bundled. The user is
    // responsible for the rights to what they load (said plainly in the UI).
    // =====================================================================

    private fun clipsDir(): File {
        val dir = File(filesDir, "clips")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun samplesDir(): File {
        val dir = File(filesDir, "samples")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun mediaDirFor(fileName: String): File = when {
        project.vocalClips.any { it.fileName == fileName } -> vocalsDir()
        project.audioClips.any { it.fileName == fileName } -> clipsDir()
        else -> samplesDir()
    }

    /** Load every referenced media file (vocals mono, clips stereo, samples mono). */
    private fun loadMediaCache() {
        // Resource guard (Dec 18 2026): media decoded for songs
        // loaded earlier in the session was retained forever, so
        // a long session piled up every vocal/clip/sample ever
        // touched. Drop entries this song does not reference when
        // their file is still on disk (undo/load reloads them via
        // this same function). The newest vocal take is kept.
        val guard = com.bunny.cryptwave.engine.ResourceGuard
        guard.retainReferenced(
            vocalAudio,
            project.vocalClips.map { it.fileName }.toSet() +
                listOfNotNull(lastVocalFile)
        ) { name -> File(vocalsDir(), name).exists() }
        guard.retainReferenced(
            clipAudio,
            project.audioClips.map { it.fileName }.toSet()
        ) { name -> File(clipsDir(), name).exists() }
        guard.retainReferenced(
            sampleAudio,
            project.patterns.flatMap { pat ->
                pat.channels.mapNotNull { it.sampleFileName }
            }.toSet()
        ) { name -> File(samplesDir(), name).exists() }
        loadVocalCache()
        for (clip in project.audioClips) {
            if (clipAudio.containsKey(clip.fileName)) continue
            val file = File(clipsDir(), clip.fileName)
            if (file.exists()) {
                try {
                    clipAudio[clip.fileName] =
                        AudioTools.decodeWavToStereo48k(file.readBytes())
                } catch (e: Exception) {
                    // Broken clip file: song still plays without it.
                }
            }
        }
        for (eachPattern in project.patterns) {
            for (eachChannel in eachPattern.channels) {
                val name = eachChannel.sampleFileName ?: continue
                if (sampleAudio.containsKey(name)) continue
                val file = File(samplesDir(), name)
                if (file.exists()) {
                    try {
                        sampleAudio[name] = AudioTools.decodeWavToMono48k(file.readBytes())
                    } catch (e: Exception) {
                        // Broken sample file: synth sound plays instead.
                    }
                }
            }
        }
    }

    private fun refreshPlayerMedia() {
        loadMediaCache()
        player.refreshMedia(vocalAudio, clipAudio, sampleAudio)
        player.syncLivePattern(pattern)
    }

    private fun uniqueMediaName(dir: File, baseName: String): String {
        val clean = safeFileName(baseName.removeSuffix(".wav")).ifEmpty { "loaded" }
        var candidate = "$clean.wav"
        var n = 2
        while (File(dir, candidate).exists() ||
            vocalAudio.containsKey(candidate) || clipAudio.containsKey(candidate) ||
            sampleAudio.containsKey(candidate)
        ) {
            candidate = "$clean-$n.wav"
            n++
        }
        return candidate
    }

    private fun showLoadFromMenu() {
        showChoice(
            "Load from other places",
            listOf(
                "Load an audio file (WAV, MP3, M4A, OGG, FLAC)",
                "Load a MIDI file from another music maker (.mid)",
                "Load a StaticBlack DAW project or stems ZIP",
                "Load a one-shot sound for a channel",
                "Load audio as a vocal (with vocal presets)",
                "Recent files you loaded"
            )
        ) { index ->
            when (index) {
                0 -> pickImportFile(ImportPurpose.AUDIO_CLIP)
                1 -> pickImportFile(ImportPurpose.MIDI)
                2 -> pickImportFile(ImportPurpose.PROJECT_OR_ZIP)
                3 -> pickImportFile(ImportPurpose.SAMPLE)
                4 -> pickImportFile(ImportPurpose.VOCAL_AUDIO)
                5 -> showRecentLoads()
            }
        }
        setStatus(
            "Pick a file from your phone. Only load sounds you have the right to use — " +
                "your own recordings, or files you bought or were given permission for."
        )
    }

    private fun pickImportFile(purpose: ImportPurpose, sampleChannelIndex: Int? = null) {
        pendingImportPurpose = purpose
        pendingSampleChannelIndex = sampleChannelIndex
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "*/*"
        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        // Open where she last loaded from (same kind of load first),
        // else in her chosen folder for that kind of thing.
        if (Build.VERSION.SDK_INT >= 26) {
            val startAt = RecentLoads.initialUriFor(recentLoads, purpose.name)
                ?: when (purpose) {
                    ImportPurpose.PROJECT_OR_ZIP ->
                        folderChoice(SaveKind.PROJECT).treeUri
                    ImportPurpose.VOCAL_AUDIO ->
                        folderChoice(SaveKind.VOCALS).treeUri
                    else -> folderChoice(SaveKind.EXPORTS).treeUri
                }.ifBlank { null }
            if (startAt != null) {
                intent.putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(startAt)
                )
            }
        }
        intent.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf(
                "audio/*", "audio/midi", "audio/x-midi", "application/zip",
                "application/json", "application/octet-stream"
            )
        )
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_IMPORT_FILE)
        } catch (e: Exception) {
            setStatus("No file picker opened on this phone: ${e.message}")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode == REQUEST_CHOOSE_FOLDER) {
            val kind = pendingFolderKind
            pendingFolderKind = null
            if (resultCode != RESULT_OK || uri == null || kind == null) {
                setStatus(
                    "No folder chosen — things keep saving the usual way."
                )
                return
            }
            onFolderPicked(kind, uri)
            return
        }
        if (requestCode == REQUEST_DJ_SAVE_FILE) {
            val uri = data?.data
            val bytes = pendingDjSaveBytes
            val name = pendingDjSaveName
            pendingDjSaveBytes = null; pendingDjSaveName = ""
            if (resultCode != RESULT_OK || uri == null ||
                bytes == null) {
                setStatus("Nothing was saved.")
                return
            }
            Thread({
                try {
                    val out = contentResolver
                        .openOutputStream(uri, "wt")
                        ?: throw IllegalStateException(
                            "That place could not be written.")
                    out.use { it.write(bytes) }
                    handler.post {
                        setStatus(
                            "Saved \"$name.wav\" where you " +
                                "chose.")
                    }
                } catch (e: Exception) {
                    handler.post {
                        setStatus(
                            "That could not be saved there: " +
                                "${e.message}")
                    }
                }
            }, "dj-save-write").apply { isDaemon = true }.start()
            return
        }
        if (requestCode == REQUEST_DJ_FILE) {
            val uri = data?.data
            val deck = pendingDjDeck
            val pad = pendingDjPad
            pendingDjDeck = null; pendingDjPad = null
            if (resultCode != RESULT_OK || uri == null ||
                deck == null) {
                setStatus("Nothing was loaded onto the deck.")
                return
            }
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) { /* still readable now */ }
            val name = displayNameFor(uri)
            loadDjItem(deck, DjLibraryItem(
                name = name.removeSuffix(".json"),
                kind = DjSourceKind.RECENT,
                detail = "picked from this phone",
                locator = uri.toString(),
                modifiedMs = System.currentTimeMillis()
            ), padIndex = pad)
            return
        }
        if (requestCode != REQUEST_IMPORT_FILE) return
        if (resultCode != RESULT_OK || uri == null) {
            setStatus("Nothing was loaded.")
            return
        }
        // Remember this load: the picker opens here next time and
        // the file joins Recent files you loaded.
        try {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: Exception) {
            // No persistable grant from this provider; recent entry
            // may not reopen, and loading fresh still works.
        }
        recentLoads = RecentLoads.add(
            recentLoads,
            RecentLoad(
                uri.toString(), displayNameFor(uri),
                pendingImportPurpose.name, System.currentTimeMillis()
            )
        )
        savePreferences()
        importFromUri(uri, pendingImportPurpose)
    }

    /** Open-with / share-to: another app handed us a file. */
    private fun handleImportIntent(intent: Intent?) {
        if (intent == null) return
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            }
            else -> null
        }
        if (uri != null) {
            handler.post { importFromUri(uri, ImportPurpose.ANY) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleImportIntent(intent)
    }

    private fun displayNameFor(uri: Uri): String {
        try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) {
                    val name = cursor.getString(index)
                    if (!name.isNullOrBlank()) return name
                }
            }
        } catch (e: Exception) {
            // fall through
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "loaded file"
    }

    private fun readUriBytesCapped(uri: Uri, displayName: String): ByteArray {
        val input = contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("That file could not be opened.")
        return input.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                ImportLimits.checkFileSize(total, "\"$displayName\"")
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    }

    private fun importFromUri(uri: Uri, purpose: ImportPurpose) {
        val displayName = displayNameFor(uri)
        setStatus("Loading \"$displayName\"...")
        Thread({
            try {
                val bytes = readUriBytesCapped(uri, displayName)
                ImportLimits.checkFileSize(bytes.size.toLong(), "\"$displayName\"")
                when (ImportDetect.detect(bytes, displayName)) {
                    ImportKind.AUDIO -> {
                        val stereo = decodeAudioBytes(bytes, displayName)
                        handler.post { onAudioImported(displayName, stereo, purpose) }
                    }
                    ImportKind.MIDI -> {
                        val result = MidiImport.parse(bytes)
                        handler.post { showMidiImportDialog(displayName, result) }
                    }
                    ImportKind.PROJECT_JSON -> {
                        val loaded = ProjectIO.load(String(bytes, Charsets.UTF_8))
                        handler.post {
                            showConfirm(
                                "Load project \"${loaded.name}\"?",
                                "This replaces the song you are working on. " +
                                    "Save first if you want to keep it. " +
                                    "Note: a plain project file has no audio inside it — " +
                                    "vocal/clip/sample files it mentions only play if they " +
                                    "are already in the app. The project ZIP keeps everything together.",
                                "Yes, load it"
                            ) {
                                replaceProject(
                                    loaded,
                                    "Project \"${loaded.name}\" loaded. Press Play to hear it."
                                )
                            }
                        }
                    }
                    ImportKind.ZIP -> {
                        val zip = ZipImport.read(bytes)
                        handler.post { onZipImported(displayName, zip) }
                    }
                    ImportKind.UNKNOWN -> handler.post {
                        setStatus(ImportDetect.plainUnsupported(displayName))
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    setStatus(e.message ?: "That file could not be loaded.")
                }
            }
        }, "cryptwave-import").apply { isDaemon = true }.start()
    }

    /** WAV via our decoder; everything else via Android's decoders. */
    private fun decodeAudioBytes(bytes: ByteArray, displayName: String): FloatArray {
        val isWav = bytes.size >= 12 &&
            String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF"
        if (isWav) return AudioTools.decodeWavToStereo48k(bytes)
        val temp = File(cacheDir, "import-temp.audio")
        temp.writeBytes(bytes)
        try {
            return AudioDecoder.decodeFile(temp, displayName).stereo48k
        } finally {
            temp.delete()
        }
    }

    private fun onAudioImported(
        displayName: String,
        stereo: FloatArray,
        purpose: ImportPurpose
    ) {
        val seconds = stereo.size / 2.0 / AudioPlayer.SAMPLE_RATE
        when (purpose) {
            ImportPurpose.VOCAL_AUDIO -> addImportedAsVocal(displayName, stereo)
            ImportPurpose.SAMPLE -> assignSampleToChannel(
                displayName, stereo, pendingSampleChannelIndex
            )
            ImportPurpose.AUDIO_CLIP -> {
                val clip = addImportedAsClip(displayName, stereo)
                showClipEditor(clip)
            }
            else -> showAudioImportChoices(displayName, stereo, seconds)
        }
    }

    private fun showAudioImportChoices(
        displayName: String,
        stereo: FloatArray,
        seconds: Double
    ) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("Loaded \"$displayName\"", 20f, bold = true))
        column.addView(
            label(
                "${"%.1f".format(seconds)} seconds of audio. What should it become?\n\n" +
                    "Only use sounds you have the right to use — your own recordings, " +
                    "or files you bought or were given permission for.",
                17f
            )
        )
        fun choice(text: String, action: () -> Unit) {
            val button = btn(text, 18f) {
                dialog.dismiss()
                action()
            }
            button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            column.addView(
                button,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(64)
                ).apply { setMargins(0, dp(4), 0, dp(4)) }
            )
        }
        choice("Put it on the playlist as a clip") {
            val clip = addImportedAsClip(displayName, stereo)
            showClipEditor(clip)
        }
        choice("Use it as a vocal (vocal presets)") {
            addImportedAsVocal(displayName, stereo)
        }
        choice("Chop it into 16 steps") { chopImportedAudio(displayName, stereo) }
        choice("Use it as a one-shot sound on a channel") {
            assignSampleToChannel(displayName, stereo, null)
        }
        choice("Hear it first") {
            playStereoPreview(stereo, "\"$displayName\"")
            showAudioImportChoices(displayName, stereo, seconds)
        }
        val closeButton = btn("Cancel — do not load it", 18f) { dialog.dismiss() }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60)
            ).apply { setMargins(0, dp(10), 0, 0) }
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun addImportedAsClip(displayName: String, stereo: FloatArray): AudioClip {
        val fileName = uniqueMediaName(clipsDir(), displayName)
        File(clipsDir(), fileName).writeBytes(EngineBridge.writeWav(stereo, 2))
        clipAudio[fileName] = stereo
        val clip = AudioClip(
            fileName = fileName,
            displayName = displayName.removeSuffix(".wav").removeSuffix(".mp3")
                .removeSuffix(".m4a").removeSuffix(".ogg").removeSuffix(".flac"),
            startBar = 0,
            durationSec = stereo.size / 2.0 / AudioPlayer.SAMPLE_RATE
        )
        project.audioClips.add(clip)
        refreshPlayerMedia()
        scheduleAutosave()
        setStatus(
            "\"${clip.displayName}\" is on the playlist at bar 1. " +
                "Trim it, loop it, pitch it, or put a vocal preset on it in the clip editor."
        )
        return clip
    }

    private fun addImportedAsVocal(displayName: String, stereo: FloatArray) {
        val mono = FloatArray(stereo.size / 2)
        for (i in mono.indices) mono[i] = (stereo[i * 2] + stereo[i * 2 + 1]) * 0.5f
        val fileName = uniqueMediaName(vocalsDir(), displayName)
        File(vocalsDir(), fileName).writeBytes(EngineBridge.writeWav(mono, 1))
        vocalAudio[fileName] = mono
        lastVocalFile = fileName
        VocalGridRows.ensure(project)
        val existing = project.vocalClips.firstOrNull { it.fileName == fileName }
        val clip = existing ?: VocalClip(
            fileName, vocalStartBar, vocalPreset, 0.9f,
            vocalParams.copy(), name = displayName
        ).also { project.vocalClips.add(it) }
        clip.durationSteps = VocalGridRows.durationStepsFor(
            project, mono.size / AudioPlayer.SAMPLE_RATE.toDouble()
        )
        VocalGridRows.moveBlock(
            project, clip, selectedVocalRowIndex,
            (vocalStartBar * project.stepsPerBar).toDouble()
        )
        refreshPlayerMedia()
        scheduleAutosave()
        // Loaded from the grid panel: stay on the grid, scroll and
        // selection exactly where she was.
        if (currentTab != Tab.PATTERN) showTab(Tab.VOCAL)
        else refreshContent()
        setStatus(
            "\"$displayName\" loaded as a vocal at bar ${vocalStartBar + 1} with the " +
                "${Names.vocalPreset(vocalPreset)} preset. Adjust it with the sliders."
        )
    }

    private fun assignSampleToChannel(
        displayName: String,
        stereo: FloatArray,
        channelIndex: Int?
    ) {
        val seconds = stereo.size / 2.0 / AudioPlayer.SAMPLE_RATE
        try {
            ImportLimits.checkSampleSeconds(seconds)
        } catch (e: IllegalArgumentException) {
            setStatus(e.message ?: "That sound is too long for a one-shot.")
            showAudioImportChoices(displayName, stereo, seconds)
            return
        }
        val chooseChannel: (Int) -> Unit = { chosenIndex ->
            showChoice(
                "What note was this sound recorded at?",
                listOf(
                    "C2 (low)", "C3", "C4 (middle C — usual choice)",
                    "C5", "It is a drum hit (pitch does not matter)"
                )
            ) { rootIndex ->
                val rootMidi = listOf(36, 48, 60, 72, 60)[rootIndex]
                val mono = FloatArray(stereo.size / 2)
                for (i in mono.indices) {
                    mono[i] = (stereo[i * 2] + stereo[i * 2 + 1]) * 0.5f
                }
                val fileName = uniqueMediaName(samplesDir(), displayName)
                File(samplesDir(), fileName).writeBytes(EngineBridge.writeWav(mono, 1))
                sampleAudio[fileName] = mono
                // Same channel in every pattern gets the sound, so the
                // instrument is the same sound through the whole song.
                for (eachPattern in project.patterns) {
                    val ch = eachPattern.channels.getOrNull(chosenIndex) ?: continue
                    ch.sampleFileName = fileName
                    ch.sampleDisplayName = displayName
                    ch.sampleRootMidi = rootMidi
                }
                selectedChannelIndex = chosenIndex
                refreshPlayerMedia()
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "\"$displayName\" is now the sound of the " +
                        "${Names.instrument(pattern.channels[chosenIndex].instrument)} channel " +
                        "in every pattern. Notes stay editable; keys pitch it up and down."
                )
                previewNote(pattern.channels[chosenIndex].instrument, rootMidi)
            }
        }
        if (channelIndex != null) {
            chooseChannel(channelIndex)
        } else {
            showChoice(
                "Which channel should play \"$displayName\"?",
                pattern.channels.mapIndexed { index, ch ->
                    "${index + 1}. ${Names.instrument(ch.instrument)}" +
                        if (ch.sampleFileName != null) " (now: ${ch.sampleDisplayName})" else ""
                }
            ) { index -> chooseChannel(index) }
        }
    }

    private fun chopImportedAudio(displayName: String, stereo: FloatArray) {
        val mono = FloatArray(stereo.size / 2)
        for (i in mono.indices) mono[i] = (stereo[i * 2] + stereo[i * 2 + 1]) * 0.5f
        showChoice(
            "Chop \"$displayName\" how?",
            listOf(
                "Chop into 16 steps (new pattern, slice per step)",
                "Chop into 8 steps (new pattern)",
                "First 5 slices onto the drum channels"
            )
        ) { index ->
            val fileName = uniqueMediaName(samplesDir(), displayName)
            File(samplesDir(), fileName).writeBytes(EngineBridge.writeWav(mono, 1))
            sampleAudio[fileName] = mono
            when (index) {
                0, 1 -> {
                    val slices = if (index == 0) 16 else 8
                    val chopped = AudioTools.chopPattern(
                        "Chopped: ${displayName.take(24)}",
                        InstrumentId.INDUSTRIAL, mono, slices
                    )
                    val ch = chopped.channel(InstrumentId.INDUSTRIAL)
                    ch.sampleFileName = fileName
                    ch.sampleDisplayName = displayName
                    ch.sampleRootMidi = 60
                    player.withAudioLock { project.patterns.add(chopped) }
                    selectPattern(project.patterns.size - 1)
                    refreshPlayerMedia()
                    scheduleAutosave()
                    showTab(Tab.PATTERN)
                    setStatus(
                        "\"$displayName\" chopped into $slices steps on the Pipe Hit channel. " +
                            "Tap blocks to rearrange the slices; Sound changes stay editable."
                    )
                }
                else -> {
                    val starts = AudioTools.chopPoints(mono, 16)
                    val drumChannels = listOf(
                        InstrumentId.KICK, InstrumentId.SNARE, InstrumentId.HAT,
                        InstrumentId.CLAP, InstrumentId.INDUSTRIAL
                    )
                    for ((slice, instrument) in drumChannels.withIndex()) {
                        for (eachPattern in project.patterns) {
                            val ch = eachPattern.channel(instrument)
                            ch.sampleFileName = fileName
                            ch.sampleDisplayName = "$displayName slice ${slice + 1}"
                            ch.sampleRootMidi = 60
                        }
                        // A starter hit so each slice can be heard right away;
                        // the offset lives on the note.
                        val ch = pattern.channel(instrument)
                        if (ch.notes.none { it.sampleOffsetSec >= 0 }) {
                            ch.notes.add(
                                NoteEvent(
                                    slice * 4.0, 2.0, 60, 0.95f,
                                    sampleOffsetSec = starts[slice]
                                )
                            )
                        }
                    }
                    refreshPlayerMedia()
                    scheduleAutosave()
                    showTab(Tab.PATTERN)
                    setStatus(
                        "First 5 slices of \"$displayName\" are on the drum channels " +
                            "(kick, snare, hat, clap, pipe). Starter hits added — edit freely."
                    )
                }
            }
        }
    }

    private fun onZipImported(displayName: String, zip: ZipImportResult) {
        val warnings = if (zip.warnings.isEmpty()) ""
            else "\n\n" + zip.warnings.joinToString("\n")
        if (zip.projectJson != null) {
            val loaded = try {
                ProjectIO.load(zip.projectJson)
            } catch (e: Exception) {
                setStatus("The project inside \"$displayName\" could not be read: ${e.message}")
                return
            }
            showConfirm(
                "Load project \"${loaded.name}\"?",
                "This ZIP holds a whole StaticBlack DAW project with ${zip.media.size} audio " +
                    "file(s). Loading it replaces the song you are working on. " +
                    "Save first if you want to keep it.$warnings",
                "Yes, load it"
            ) {
                // Write media next to the project, decoded to plain WAV so
                // everything plays exactly as saved.
                Thread({
                    var written = 0
                    for (entry in zip.media) {
                        try {
                            val stereo = decodeAudioBytes(entry.bytes, entry.name)
                            val isVocal = loaded.vocalClips.any { it.fileName == entry.name }
                            val isClip = loaded.audioClips.any { it.fileName == entry.name }
                            when {
                                isVocal -> {
                                    val mono = FloatArray(stereo.size / 2)
                                    for (i in mono.indices) {
                                        mono[i] = (stereo[i * 2] + stereo[i * 2 + 1]) * 0.5f
                                    }
                                    File(vocalsDir(), entry.name)
                                        .writeBytes(EngineBridge.writeWav(mono, 1))
                                    vocalAudio[entry.name] = mono
                                }
                                isClip -> {
                                    File(clipsDir(), entry.name)
                                        .writeBytes(EngineBridge.writeWav(stereo, 2))
                                    clipAudio[entry.name] = stereo
                                }
                                else -> {
                                    val mono = FloatArray(stereo.size / 2)
                                    for (i in mono.indices) {
                                        mono[i] = (stereo[i * 2] + stereo[i * 2 + 1]) * 0.5f
                                    }
                                    File(samplesDir(), entry.name)
                                        .writeBytes(EngineBridge.writeWav(mono, 1))
                                    sampleAudio[entry.name] = mono
                                }
                            }
                            written++
                        } catch (e: Exception) {
                            // One bad file must not sink the whole project.
                        }
                    }
                    handler.post {
                        replaceProject(
                            loaded,
                            "Project \"${loaded.name}\" loaded with $written audio file(s). " +
                                "Press Play to hear it exactly as it was saved."
                        )
                    }
                }, "cryptwave-zip-import").apply { isDaemon = true }.start()
            }
            return
        }
        // Stems zip: every audio file becomes a clip starting at bar 1,
        // lined up like stems from another music maker.
        val audioEntries = zip.media.filter {
            val lower = it.name.lowercase()
            !lower.endsWith(".mid") && !lower.endsWith(".midi")
        }
        val midiEntries = zip.media.filter {
            val lower = it.name.lowercase()
            lower.endsWith(".mid") || lower.endsWith(".midi")
        }
        if (audioEntries.isEmpty() && midiEntries.size == 1) {
            try {
                showMidiImportDialog(midiEntries[0].name, MidiImport.parse(midiEntries[0].bytes))
            } catch (e: Exception) {
                setStatus(e.message ?: "That MIDI file could not be loaded.")
            }
            return
        }
        showConfirm(
            "Load ${audioEntries.size} stem(s) from \"$displayName\"?",
            "Each audio file becomes a clip on the playlist starting at bar 1, " +
                "lined up together. You can trim, loop, pitch and effect each one.$warnings",
            "Yes, load them"
        ) {
            Thread({
                var added = 0
                val failures = ArrayList<String>()
                for (entry in audioEntries) {
                    try {
                        val stereo = decodeAudioBytes(entry.bytes, entry.name)
                        handler.post {
                            addImportedAsClip(entry.name, stereo)
                        }
                        added++
                    } catch (e: Exception) {
                        failures.add(entry.name)
                    }
                }
                handler.post {
                    refreshContent()
                    setStatus(
                        "$added stem clip(s) loaded at bar 1." +
                            if (failures.isEmpty()) ""
                            else " Could not load: ${failures.joinToString(", ")}."
                    )
                }
            }, "cryptwave-stems-import").apply { isDaemon = true }.start()
        }
    }

    private fun showMidiImportDialog(displayName: String, result: MidiImportResult) {
        val mapping = HashMap<Int, InstrumentId?>()
        val splitDrums = HashSet<Int>()
        for (track in result.tracks) {
            mapping[track.index] = MidiImport.suggestInstrument(track)
            if (track.isDrums) splitDrums.add(track.index)
        }
        var useTempo = true
        var destination = MidiImport.Destination.SONG

        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("MIDI file: \"$displayName\"", 20f, bold = true))
        val bars = maxOf(1, kotlin.math.ceil(result.durationSteps / 16.0).toInt())
        column.addView(
            label(
                "${result.totalNotes} notes, ${result.tracks.size} track(s), about $bars bar(s), " +
                    "tempo ${result.bpm.roundToInt()} BPM.\n" +
                    "Choose which StaticBlack DAW sound plays each track. " +
                    "Drum tracks can split by drum note (kick/snare/hat/clap/pipe)." +
                    if (result.warnings.isEmpty()) ""
                    else "\n\n" + result.warnings.joinToString("\n"),
                17f
            )
        )
        val scrollContent = LinearLayout(this)
        scrollContent.orientation = LinearLayout.VERTICAL
        val trackButtons = HashMap<Int, Button>()
        fun trackButtonText(track: com.bunny.cryptwave.engine.MidiTrackImport): String {
            val target = when {
                track.index in splitDrums -> "Drums split by note"
                mapping[track.index] == null -> "Skip this track"
                else -> Names.instrument(mapping[track.index]!!)
            }
            return "${track.name} — ${track.noteCount} notes\nPlays as: $target ▾"
        }
        for (track in result.tracks) {
            val button = btn(trackButtonText(track), 17f) {
                val options = ArrayList<String>()
                if (track.isDrums) options.add("Drums split by note (kick/snare/hat/clap/pipe)")
                for (instrument in InstrumentId.values()) {
                    options.add(Names.instrument(instrument))
                }
                options.add("Skip this track")
                showChoice("Track \"${track.name}\" plays as...", options) { index ->
                    val drumOptionCount = if (track.isDrums) 1 else 0
                    when {
                        track.isDrums && index == 0 -> {
                            splitDrums.add(track.index)
                            mapping[track.index] = InstrumentId.KICK
                        }
                        index - drumOptionCount < InstrumentId.values().size -> {
                            splitDrums.remove(track.index)
                            mapping[track.index] =
                                InstrumentId.values()[index - drumOptionCount]
                        }
                        else -> {
                            splitDrums.remove(track.index)
                            mapping[track.index] = null
                        }
                    }
                    trackButtons[track.index]?.text = trackButtonText(track)
                }
            }
            button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            button.minHeight = dp(72)
            trackButtons[track.index] = button
            scrollContent.addView(
                button,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(4), 0, dp(4)) }
            )
        }
        val tempoButton = btn("Use the file's tempo (${result.bpm.roundToInt()} BPM): Yes ▾", 17f) {
            showChoice(
                "Tempo for the loaded notes?",
                listOf(
                    "Use the file's tempo (${result.bpm.roundToInt()} BPM)",
                    "Keep this song's tempo (${project.bpm.roundToInt()} BPM)"
                )
            ) { index ->
                useTempo = index == 0
                (it as? Button)?.text =
                    if (useTempo) "Use the file's tempo (${result.bpm.roundToInt()} BPM): Yes ▾"
                    else "Keep this song's tempo (${project.bpm.roundToInt()} BPM) ▾"
            }
        }
        scrollContent.addView(tempoButton)
        val destinationButton = btn("Put notes: in the song (new patterns) ▾", 17f) { button ->
            showChoice(
                "Where do the notes go?",
                listOf(
                    "In the song (new patterns, placed after what is there)",
                    "As new patterns only (place them myself)",
                    "Into the current pattern \"${pattern.name}\""
                )
            ) { index ->
                destination = listOf(
                    MidiImport.Destination.SONG,
                    MidiImport.Destination.NEW_PATTERNS,
                    MidiImport.Destination.CURRENT_PATTERN
                )[index]
                (button as? Button)?.text = "Put notes: " + listOf(
                    "in the song (new patterns)",
                    "as new patterns only",
                    "into the current pattern"
                )[index] + " ▾"
            }
        }
        scrollContent.addView(destinationButton)
        val scroll = ScrollView(this)
        scroll.addView(scrollContent)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val loadButton = btn("Load These Notes", 19f) {
            try {
                val summary = MidiImport.applyToProject(
                    project, result, mapping, splitDrums, destination,
                    currentPatternIndex = currentPatternIndex,
                    useFileTempo = useTempo,
                    namePrefix = displayName.removeSuffix(".mid").removeSuffix(".midi")
                        .take(28).ifEmpty { "MIDI" }
                )
                dialog.dismiss()
                refreshPlayerMedia()
                scheduleAutosave()
                updateTransport()
                showTab(
                    if (destination == MidiImport.Destination.SONG) Tab.SONG
                    else Tab.PATTERN
                )
                setStatus(summary + " Every note is editable, block by block.")
            } catch (e: Exception) {
                setStatus(e.message ?: "Those notes could not be loaded.")
            }
        }
        styleButton(loadButton, CryptColors.RED_DARK, CryptColors.RED)
        column.addView(
            loadButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)).apply {
                setMargins(0, dp(10), 0, dp(6))
            }
        )
        val cancelButton = btn("Cancel", 18f) { dialog.dismiss() }
        column.addView(
            cancelButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    /** Clip editor: trim, loop, pitch, speed, volume/pan, sends, vocal preset. */
    private fun showClipEditor(clip: AudioClip) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("Clip: ${clip.displayName}", 20f, bold = true))
        val duration = maxOf(0.1, clip.durationSec)
        column.addView(
            hint(
                "${"%.1f".format(duration)} seconds, starts at bar ${clip.startBar + 1}. " +
                    "Everything here saves by itself and can be changed any time."
            )
        )
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        fun changed() {
            player.refreshMedia(vocalAudio, clipAudio, sampleAudio)
            scheduleAutosave()
        }
        controls.addView(
            sliderRow(
                "Trim start",
                (clip.trimStartSec / duration * 100).roundToInt(),
                { "${"%.1f".format(it / 100.0 * duration)}s" }
            ) {
                clip.trimStartSec = it / 100.0 * duration
                if (clip.trimEndSec in 0.0..clip.trimStartSec) clip.trimEndSec = -1.0
                changed()
            }
        )
        controls.addView(
            sliderRow(
                "Trim end",
                if (clip.trimEndSec < 0) 100
                else (clip.trimEndSec / duration * 100).roundToInt(),
                { if (it >= 100) "End" else "${"%.1f".format(it / 100.0 * duration)}s" }
            ) {
                clip.trimEndSec = if (it >= 100) -1.0 else it / 100.0 * duration
                changed()
            }
        )
        val loopButton = btn("Loop: plays ${clip.loopCount} time(s) ▾", 17f) { button ->
            showChoice(
                "How many times does the clip play?",
                listOf("Once", "Twice", "4 times", "8 times", "16 times")
            ) { index ->
                clip.loopCount = listOf(1, 2, 4, 8, 16)[index]
                (button as? Button)?.text = "Loop: plays ${clip.loopCount} time(s) ▾"
                changed()
            }
        }
        controls.addView(loopButton)
        controls.addView(
            sliderRow(
                "Pitch",
                ((clip.pitchSemitones + 12) / 24.0 * 100).roundToInt(),
                { percent ->
                    val semis = (percent / 100.0 * 24 - 12).roundToInt()
                    if (semis == 0) "Normal" else "%+d notes".format(semis)
                }
            ) {
                clip.pitchSemitones = (it / 100.0 * 24 - 12).roundToInt().toDouble()
                changed()
            }
        )
        controls.addView(hint("Pitch: up/down without changing the length."))
        controls.addView(
            sliderRow(
                "Speed",
                ((clip.speed - 0.5) / 1.5 * 100).roundToInt(),
                { "${((0.5 + it / 100.0 * 1.5) * 100).roundToInt()}%" }
            ) {
                clip.speed = 0.5 + it / 100.0 * 1.5
                changed()
            }
        )
        controls.addView(
            hint("Speed: faster/slower like tape — the pitch moves with it. 100% is normal.")
        )
        controls.addView(
            sliderRow(
                "Time-stretch (pitch stays)",
                ((clip.stretch - 0.5) / 1.5 * 100).roundToInt(),
                { "${((0.5 + it / 100.0 * 1.5) * 100).roundToInt()}% long" }
            ) {
                clip.stretch = 0.5 + it / 100.0 * 1.5
                changed()
            }
        )
        controls.addView(hint("Time-stretch: fit a loop to the song tempo without chipmunk pitch."))
        controls.addView(btn(
            "Reverse clip: ${if (clip.reversed) "Yes" else "No"} ▾", 17f
        ) { button ->
            showChoice("Play this clip backwards?", listOf("Yes", "No")) { index ->
                clip.reversed = index == 0
                (button as? Button)?.text =
                    "Reverse clip: ${if (clip.reversed) "Yes" else "No"} ▾"
                changed()
            }
        })
        controls.addView(sliderRow(
            "Fade in", (clip.fadeInSec / 2.0 * 100).roundToInt(),
            { "${"%.1f".format(it / 100.0 * 2)}s" }
        ) { clip.fadeInSec = it / 100.0 * 2; changed() })
        controls.addView(sliderRow(
            "Fade out", (clip.fadeOutSec / 2.0 * 100).roundToInt(),
            { "${"%.1f".format(it / 100.0 * 2)}s" }
        ) { clip.fadeOutSec = it / 100.0 * 2; changed() })
        controls.addView(btn("Slice By Hits → drum rows", 17f) {
            val stereo = clipAudio[clip.fileName]
            if (stereo == null) {
                setStatus("Clip audio is not loaded yet.")
            } else {
                val mono = FloatArray(stereo.size / 2) {
                    (stereo[it * 2] + stereo[it * 2 + 1]) * 0.5f
                }
                val points = StudioTools.sliceByHits(mono, AudioPlayer.SAMPLE_RATE)
                setStatus(
                    "Found ${points.size} hits in this clip. Use Chop from " +
                        "Load From Other Places to put slices on drum rows."
                )
            }
        })
        controls.addView(
            sliderRow("Volume", (clip.volume * 100).roundToInt(), { "$it%" }) {
                clip.volume = it / 100f
                changed()
            }
        )
        controls.addView(
            sliderRow(
                "Pan",
                ((clip.pan + 1f) * 50f).roundToInt(),
                { percent ->
                    when {
                        percent < 45 -> "Left ${50 - percent}"
                        percent > 55 -> "Right ${percent - 50}"
                        else -> "Centre"
                    }
                }
            ) {
                clip.pan = (it / 50f - 1f).coerceIn(-1f, 1f)
                changed()
            }
        )
        val presetButton = btn(
            "Vocal preset on this clip: " +
                if (clip.useVocalPreset) Names.vocalPreset(clip.preset) + " ▾"
                else "Off ▾",
            17f
        ) { button ->
            val options = listOf("Off (clip plays as it is)") +
                VocalPreset.values().map { Names.vocalPreset(it) }
            showChoice("Put a vocal preset on this clip?", options) { index ->
                if (index == 0) {
                    clip.useVocalPreset = false
                } else {
                    clip.useVocalPreset = true
                    clip.preset = VocalPreset.values()[index - 1]
                    clip.params = EngineBridge.vocalParams(clip.preset)
                }
                (button as? Button)?.text = "Vocal preset on this clip: " +
                    if (clip.useVocalPreset) Names.vocalPreset(clip.preset) + " ▾"
                    else "Off ▾"
                changed()
            }
        }
        controls.addView(presetButton)
        controls.addView(
            sliderRow("Delay", (clip.delaySend * 100).roundToInt(), { "$it%" }) {
                clip.delaySend = it / 100f
                changed()
            }
        )
        controls.addView(
            sliderRow("Reverb", (clip.reverbSend * 100).roundToInt(), { "$it%" }) {
                clip.reverbSend = it / 100f
                changed()
            }
        )
        controls.addView(
            sliderRow("Chorus", (clip.chorusSend * 100).roundToInt(), { "$it%" }) {
                clip.chorusSend = it / 100f
                changed()
            }
        )
        val barButton = btn("Starts at bar: ${clip.startBar + 1} ▾", 17f) { button ->
            showChoice(
                "At which bar does this clip start?",
                (1..SONG_BARS).map { "Bar $it" }
            ) { index ->
                clip.startBar = index
                (button as? Button)?.text = "Starts at bar: ${index + 1} ▾"
                changed()
            }
        }
        controls.addView(barButton)
        val playButton = btn("Play This Clip", 18f) {
            val raw = clipAudio[clip.fileName]
            if (raw == null) {
                setStatus("That clip's audio could not be found on the phone.")
            } else {
                Thread({
                    val rendered = AudioTools.renderClip(clip, raw, project.bpm)
                    handler.post { playStereoPreview(rendered, "\"${clip.displayName}\"") }
                }, "cryptwave-clip-preview").apply { isDaemon = true }.start()
            }
        }
        controls.addView(playButton)
        val chopButton = btn("Chop This Clip Into Steps", 17f) {
            val raw = clipAudio[clip.fileName]
            if (raw != null) {
                dialog.dismiss()
                chopImportedAudio(clip.displayName, raw)
            }
        }
        controls.addView(chopButton)
        val deleteButton = btn("Take This Clip Out of the Song", 17f) {
            showConfirm(
                "Take clip out?",
                "Take \"${clip.displayName}\" off the playlist? The loaded file stays on the phone.",
                "Yes, take it out"
            ) {
                project.audioClips.remove(clip)
                dialog.dismiss()
                changed()
                refreshContent()
                setStatus("Clip taken out of the song.")
            }
        }
        controls.addView(deleteButton)
        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val closeButton = btn("Close", 18f) {
            dialog.dismiss()
            refreshContent()
        }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, 0)
            }
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    /** Play interleaved stereo through the preview track. */
    private fun playStereoPreview(stereo: FloatArray, what: String) {
        if (vocalAloneActive()) {
            setStatus(
                "Recording vocals alone — nothing plays until you tap Done."
            )
            return
        }
        stopPreview()
        previewPlaying = true
        val generation = ++previewGeneration
        val thread = Thread({
            var track: AudioTrack? = null
            try {
                val minBuffer = AudioTrack.getMinBufferSize(
                    AudioPlayer.SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(AudioPlayer.SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuffer, 8192))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                previewTrack = track
                track.play()
                handler.post { setStatus("Playing $what.") }
                val chunk = ShortArray(4096)
                var index = 0
                while (previewPlaying &&
                    generation == previewGeneration &&
                    index < stereo.size
                ) {
                    val count = minOf(chunk.size, stereo.size - index)
                    for (i in 0 until count) {
                        chunk[i] = (com.bunny.cryptwave.engine.OutputStage.softLimitSample(stereo[index + i]) * 32767f)
                            .toInt().toShort()
                    }
                    track.write(chunk, 0, count)
                    index += count
                }
            } catch (t: Throwable) {
                if (generation == previewGeneration) {
                    handler.post {
                        setStatus("Playback failed: ${t.message}")
                    }
                }
            } finally {
                try { track?.stop() } catch (t: Throwable) { }
                try { track?.release() } catch (t: Throwable) { }
                if (previewTrack === track) previewTrack = null
                if (generation == previewGeneration) {
                    previewPlaying = false
                }
            }
        }, "cryptwave-preview")
        thread.isDaemon = true
        previewThread = thread
        thread.start()
    }

    // =====================================================================
    // Beatbox it: mouth beat -> sequencer blocks, layered takes, undo.
    // =====================================================================

    private fun showBeatboxDialog() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("Beatbox it", 22f, bold = true))
        column.addView(
            label(
                "Make the beat with your mouth and StaticBlack DAW fills in the blocks.\n\n" +
                    "Use headphones so the music does not leak into the microphone. " +
                    "Hold the phone close. Big separate sounds work best:\n" +
                    "• \"boom\" — low thump becomes Kick\n" +
                    "• \"ka\" / \"tsh\" — noise burst becomes Snare\n" +
                    "• \"tss\" — high tick becomes Hat\n" +
                    "• clicks and toms become Pipe Hit\n\n" +
                    "You get a count-in, then record ${beatboxBars} bar(s) at " +
                    "${project.bpm.roundToInt()} BPM into pattern \"${pattern.name}\". " +
                    "It layers over what is already there — nothing is erased. " +
                    "Every block stays editable, and any row's sound can be swapped after.",
                17f
            )
        )
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        val barsButton = btn("Length: $beatboxBars bar(s) ▾", 18f) { button ->
            showChoice(
                "How many bars will you beatbox?",
                listOf("1 bar", "2 bars", "4 bars")
            ) { index ->
                beatboxBars = listOf(1, 2, 4)[index]
                (button as? Button)?.text = "Length: $beatboxBars bar(s) ▾"
            }
        }
        controls.addView(barsButton)
        controls.addView(
            sliderRow(
                "Snap to grid",
                (beatboxStrength * 100).roundToInt(),
                { "$it%" }
            ) { beatboxStrength = it / 100f }
        )
        controls.addView(
            hint("Snap to grid: 100% puts every hit exactly on a step. Lower keeps your human timing.")
        )
        controls.addView(
            sliderRow(
                "Swing",
                (beatboxSwing / 0.6f * 100).roundToInt(),
                { "$it%" }
            ) { beatboxSwing = it / 100f * 0.6f }
        )
        controls.addView(hint("Swing: delays every second 16th for a lazy groove."))
        val metronomeButton = btn(
            "Count-in + metronome clicks: ${if (beatboxMetronome) "On" else "Off"} ▾", 17f
        ) { button ->
            showChoice(
                "Count-in and metronome clicks?",
                listOf("On — clicks keep you in time (headphones!)", "Off — silent")
            ) { index ->
                beatboxMetronome = index == 0
                (button as? Button)?.text =
                    "Count-in + metronome clicks: ${if (beatboxMetronome) "On" else "Off"} ▾"
            }
        }
        controls.addView(metronomeButton)
        val keepButton = btn(
            "Keep my mouth recording as a clip too: ${if (beatboxKeepClip) "Yes" else "No"} ▾",
            17f
        ) { button ->
            showChoice(
                "Keep the original mouth recording?",
                listOf(
                    "Yes — also put it on the playlist as a clip",
                    "No — blocks only"
                )
            ) { index ->
                beatboxKeepClip = index == 0
                (button as? Button)?.text =
                    "Keep my mouth recording as a clip too: ${if (beatboxKeepClip) "Yes" else "No"} ▾"
            }
        }
        controls.addView(keepButton)
        val overMusicButton = btn(
            "Play music + vocals while I beatbox: " +
                "${if (beatboxOverMusic) "On" else "Off"} ▾", 17f
        ) { button ->
            showChoice(
                "Hear the music and vocal tracks while you beatbox?",
                listOf(
                    "On — beatbox over the song (headphones!)",
                    "Off — clicks only"
                )
            ) { index ->
                beatboxOverMusic = index == 0
                (button as? Button)?.text =
                    "Play music + vocals while I beatbox: " +
                        "${if (beatboxOverMusic) "On" else "Off"} ▾"
            }
        }
        controls.addView(overMusicButton)
        // Row sound swaps: which instrument each kind of hit lands on.
        controls.addView(label("Row sounds (swap any time)", 18f, bold = true))
        for (kind in BeatboxKind.values()) {
            val current = beatboxRowInstruments[kind] ?: kind.instrument
            val rowButton = btn(
                "${kind.displayName} → ${Names.instrument(current)} ▾", 17f
            ) { button ->
                showInstrumentPicker(
                    "${kind.displayName} hits play as...",
                    beatboxRowInstruments[kind] ?: kind.instrument,
                    onClose = {
                        val chosen = beatboxRowInstruments[kind] ?: kind.instrument
                        (button as? Button)?.text =
                            "${kind.displayName} → ${Names.instrument(chosen)} ▾"
                    }
                ) { chosen ->
                    beatboxRowInstruments[kind] = chosen
                    (button as? Button)?.text =
                        "${kind.displayName} → ${Names.instrument(chosen)} ▾"
                }
            }
            controls.addView(rowButton)
        }
        if (project.beatboxLayers.isNotEmpty()) {
            controls.addView(label("Beatbox layers in this song", 18f, bold = true))
            for (layer in project.beatboxLayers.toList()) {
                val noteCount = project.patterns.sumOf { p ->
                    p.channels.sumOf { ch -> ch.notes.count { it.layerId == layer.id } }
                }
                controls.addView(label("${layer.name} — $noteCount hits", 17f))
                val muteButton = btn(if (layer.mute) "Muted" else "Mute", 16f) { button ->
                    layer.mute = !layer.mute
                    (button as? Button)?.text = if (layer.mute) "Muted" else "Mute"
                    scheduleAutosave()
                }
                val soloButton = btn(if (layer.solo) "Solo ON" else "Solo", 16f) { button ->
                    layer.solo = !layer.solo
                    (button as? Button)?.text = if (layer.solo) "Solo ON" else "Solo"
                    scheduleAutosave()
                }
                val undoButton = btn("Undo this take", 16f) {
                    Beatbox.removeLayer(project, layer.id)
                    if (lastBeatboxLayerId == layer.id) lastBeatboxLayerId = null
                    scheduleAutosave()
                    dialog.dismiss()
                    refreshContent()
                    setStatus("\"${layer.name}\" taken out. Everything else stays.")
                }
                controls.addView(row(muteButton, soloButton, undoButton))
            }
        }
        val scroll = ScrollView(this)
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val recordButton = btn("Record My Beatbox", 20f) {
            dialog.dismiss()
            requestMicThen { recordBeatbox() }
        }
        styleButton(recordButton, CryptColors.RED_DARK, CryptColors.RED)
        column.addView(
            recordButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(68)).apply {
                setMargins(0, dp(10), 0, dp(6))
            }
        )
        val closeButton = btn("Close", 18f) { dialog.dismiss() }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    private fun requestMicThen(action: () -> Unit) {
        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
            return
        }
        pendingMicAction = action
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("Using the microphone", 20f, bold = true))
        column.addView(
            label(
                "StaticBlack DAW needs the microphone to hear your beatboxing. " +
                    "The recording stays on this phone. Nothing is sent anywhere.\n\n" +
                    "Use headphones so the music and clicks do not leak in.\n\n" +
                    "Next, Android will ask if the app may use the microphone. Tap Allow.",
                17f
            )
        )
        val okButton = btn("OK, ask me", 18f) {
            dialog.dismiss()
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                REQUEST_RECORD_AUDIO
            )
        }
        column.addView(
            okButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, dp(6))
            }
        )
        val cancelButton = btn("Cancel", 18f) {
            pendingMicAction = null
            dialog.dismiss()
        }
        column.addView(
            cancelButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    /** Count-in clicks (4 beats), then record exactly the chosen bars. */
    private fun recordBeatbox() {
        if (beatboxRecording) return
        if (hearMyselfOn) {
            setStatus(
                "Hear Myself Live is using the microphone. Tap it " +
                    "off on the Vocals tab, then record your beatbox."
            )
            return
        }
        val bars = beatboxBars
        val bpm = project.bpm
        val barSeconds = 4.0 * 60.0 / bpm
        val recordSeconds = bars * barSeconds + 0.35
        beatboxRecording = true
        setStatus(
            if (beatboxMetronome) "Count-in... get ready to beatbox!"
            else "Recording your beatbox now — $bars bar(s)!"
        )
        val thread = Thread({
            try {
                if (beatboxMetronome) {
                    playClicks(4, bpm, accentFirst = true)
                }
                if (beatboxOverMusic) {
                    // Song (music + vocal tracks) starts with the mic,
                    // so the hits land against the vocals.
                    handler.post {
                        // Playback-only override: her saved mutes
                        // and mode are not changed by recording.
                        player.playForRecordingOver(
                            if (project.vocalClips.isNotEmpty()) {
                                vocalStartBar
                            } else 0,
                            project.stepsPerBar,
                            songMode = project.blocks.isNotEmpty(),
                            patternIdx = currentPatternIndex
                        )
                        updateTransport()
                    }
                    Thread.sleep(60)
                }
                handler.post {
                    setStatus(
                        "Beatbox now! Recording $bars bar(s)" +
                            if (beatboxOverMusic) " over the music and vocals..." else "..."
                    )
                }
                val mono = recordMonoSeconds(recordSeconds, metronome = beatboxMetronome, bpm = bpm)
                handler.post {
                    beatboxRecording = false
                    if (mono == null) {
                        setStatus(
                            "The microphone could not be opened. Another app may be using it."
                        )
                    } else {
                        finishBeatboxTake(mono, bars)
                    }
                }
            } catch (t: Throwable) {
                handler.post {
                    beatboxRecording = false
                    setStatus("Beatbox recording failed: ${t.message}")
                }
            }
        }, "cryptwave-beatbox")
        thread.isDaemon = true
        thread.start()
    }

    /** Short click track: [beats] clicks at [bpm]. Blocks the calling thread. */
    private fun playClicks(beats: Int, bpm: Double, accentFirst: Boolean) {
        val beatSamples = (60.0 / bpm * AudioPlayer.SAMPLE_RATE).toInt()
        val total = beatSamples * beats
        val stereo = FloatArray(total * 2)
        for (beat in 0 until beats) {
            val freq = if (accentFirst && beat == 0) 1568.0 else 1046.0
            val amp = if (accentFirst && beat == 0) 0.5f else 0.35f
            val start = beat * beatSamples
            for (i in 0 until minOf(2400, total - start)) {
                val t = i.toDouble() / AudioPlayer.SAMPLE_RATE
                val v = (sin(2.0 * PI * freq * t) * amp *
                    kotlin.math.exp(-t * 60.0)).toFloat()
                stereo[(start + i) * 2] += v
                stereo[(start + i) * 2 + 1] += v
            }
        }
        playStereoBlocking(stereo)
    }

    private fun playStereoBlocking(stereo: FloatArray) {
        val minBuffer = AudioTrack.getMinBufferSize(
            AudioPlayer.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(AudioPlayer.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuffer, 8192))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        try {
            track.play()
            val chunk = ShortArray(4096)
            var index = 0
            while (index < stereo.size) {
                val count = minOf(chunk.size, stereo.size - index)
                for (i in 0 until count) {
                    chunk[i] = (com.bunny.cryptwave.engine.OutputStage.softLimitSample(stereo[index + i]) * 32767f)
                        .toInt().toShort()
                }
                track.write(chunk, 0, count)
                index += count
            }
            // Let the last click finish before recording starts.
            Thread.sleep((stereo.size / 2.0 / AudioPlayer.SAMPLE_RATE * 1000).toLong()
                .coerceIn(0, 10000) / 8 + 60)
        } finally {
            try { track.stop() } catch (e: Exception) { /* ignore */ }
            track.release()
        }
    }

    /** Record mono for [seconds]; optional metronome clicks alongside. */
    private fun recordMonoSeconds(
        seconds: Double,
        metronome: Boolean,
        bpm: Double
    ): FloatArray? {
        val minBuffer = AudioRecord.getMinBufferSize(
            AudioPlayer.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return null
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                AudioPlayer.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, AudioPlayer.SAMPLE_RATE)
            )
        } catch (e: Exception) {
            return null
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return null
        }
        val clickThread = if (metronome) {
            Thread({
                val beats = (seconds * bpm / 60.0).toInt()
                playClicks(beats, bpm, accentFirst = true)
            }, "cryptwave-metronome").apply { isDaemon = true }
        } else null
        try {
            recorder.startRecording()
            clickThread?.start()
            val totalWanted = (seconds * AudioPlayer.SAMPLE_RATE).toInt()
            val out = FloatArray(totalWanted)
            val buffer = ShortArray(4096)
            var filled = 0
            while (filled < totalWanted) {
                val read = recorder.read(buffer, 0, minOf(buffer.size, totalWanted - filled))
                if (read <= 0) break
                for (i in 0 until read) out[filled + i] = buffer[i] / 32768f
                filled += read
            }
            return if (filled > AudioPlayer.SAMPLE_RATE / 4) out.copyOf(filled) else null
        } finally {
            try { recorder.stop() } catch (e: Exception) { /* ignore */ }
            recorder.release()
        }
    }

    private fun finishBeatboxTake(mono: FloatArray, bars: Int) {
        setStatus("Listening back and filling in the blocks...")
        Thread({
            val result = Beatbox.analyse(mono)
            handler.post {
                if (result.hits.isEmpty()) {
                    setStatus(
                        result.guidance
                            ?: "No clear hits were heard. Try again, closer and louder."
                    )
                    showBeatboxDialog()
                    return@post
                }
                // Make sure every row sound has a channel row to land on.
                for (kind in BeatboxKind.values()) {
                    val inst = beatboxRowInstruments[kind] ?: kind.instrument
                    if (pattern.channels.none { it.instrument == inst }) {
                        ChannelRows.add(project, inst)
                    }
                }
                val layer = Beatbox.applyToPattern(
                    project, pattern, result.hits, bars,
                    strength = beatboxStrength,
                    swing = beatboxSwing,
                    rowInstruments = beatboxRowInstruments
                )
                lastBeatboxLayerId = layer.id
                var clipNote = ""
                if (beatboxKeepClip) {
                    val stereo = FloatArray(mono.size * 2)
                    for (i in mono.indices) {
                        stereo[i * 2] = mono[i]
                        stereo[i * 2 + 1] = mono[i]
                    }
                    val clip = addImportedAsClip(layer.name + " (mouth)", stereo)
                    clip.volume = 0.0f // kept for reference; blocks make the sound
                    clipNote = " Your mouth recording is kept as a muted clip on the " +
                        "playlist (unmute it in the clip editor to hear it)."
                }
                refreshPlayerMedia()
                scheduleAutosave()
                showTab(Tab.PATTERN)
                val confidenceWords = when {
                    result.averageConfidence >= 0.7f -> "very sure"
                    result.averageConfidence >= 0.55f -> "fairly sure"
                    else -> "not very sure — check the rows"
                }
                setStatus(
                    "${layer.name}: ${result.hits.size} hits filled in — " +
                        "${result.countOf(BeatboxKind.KICK)} kick, " +
                        "${result.countOf(BeatboxKind.SNARE)} snare, " +
                        "${result.countOf(BeatboxKind.HAT)} hat, " +
                        "${result.countOf(BeatboxKind.PERC)} other perc. " +
                        "I am $confidenceWords about the sorting. " +
                        (result.guidance ?: "") +
                        " Record another take to layer it, swap any row's Sound, " +
                        "or undo this take from Beatbox it." + clipNote
                )
            }
        }, "cryptwave-beatbox-analyse").apply { isDaemon = true }.start()
    }

    private fun showAbout() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("About StaticBlack DAW V$VERSION", 20f, bold = true))
        val text = label(
            "StaticBlack DAW V$VERSION\n\n" +
                "StaticBlack DAW for Android is free, with the synth and DJ " +
                "decks included. DarkFamiliar is the sold edition with the " +
                "assistant.\n\n" +
                "MIDI keyboard/controller: plug in USB or pair Bluetooth, " +
                "tap MIDI Keyboard on Keys, Synth or Project Information, " +
                "then Connect. Keys/Synth switch chooses the sound; Record " +
                "My Keys and Record Synth record MIDI playing.\n\n" +
                "Rows: add as many channel rows as you want — tap Add Channel " +
                "on the grid, Remove on any row to take one away. No limit.\n\n" +
                "Vocal rows: the grid has 3 lines just for vocals under the " +
                "music rows (add or duplicate more). Each vocal row has its " +
                "own Adjust boxes — volume, pan, mute, solo, preset and " +
                "effects. Tap a vocal block to move, copy, remove, split " +
                "or trim it. New recordings land on the chosen vocal row.\n\n" +
                "Highlight and copy: Select Mode ON means one finger drags " +
                "the highlight (music and vocal rows together); hold at a " +
                "screen edge and the screen scrolls with your finger so " +
                "the highlight can cover as much of the whole grid as you " +
                "want. Select Mode OFF means one finger scrolls and taps " +
                "edit. Two fingers always move the screen. Or type start " +
                "and end numbers (steps or bars) and tap Select These " +
                "Numbers. Then Copy, Cut or Duplicate; Paste and tap where " +
                "it lands, or Paste at Playhead.\n\n" +
                "A music maker for goth, industrial and hellektro, made to be easy to use: " +
                "big buttons, plain words, and a drop-down menu for every choice.\n\n" +
                "Everything in here was made for this app: all the instrument sounds are " +
                "synthesised in code or rendered by our own synthesis and bundled " +
                "(no third-party samples), all loops were composed for StaticBlack DAW " +
                "Studio, and all effect and preset names are generic descriptions. " +
                "No other music program's sounds, loops, presets, artwork or names are used.\n\n" +
                "Licences: StaticBlack DAW's own code and sounds are the work of its maker. " +
                "The app uses only the Android platform itself — no outside libraries are " +
                "bundled, so there are no third-party licence texts to include. " +
                "Music you make with it is yours.\n\n" +
                "Your songs and vocal recordings stay on this phone unless you export " +
                "or share them yourself. The app sends nothing anywhere on its own.\n\n" +
                "Loading from other places: you can load your own audio, MIDI, " +
                "project and stems files. Nothing third-party is bundled with the app. " +
                "You are responsible for the rights to whatever you load — only use " +
                "sounds you made, bought, or were given permission to use.",
            17f
        )
        val scroll = ScrollView(this)
        scroll.addView(text)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val closeButton = btn("Close", 18f) { dialog.dismiss() }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(10), 0, 0)
            }
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }
}
