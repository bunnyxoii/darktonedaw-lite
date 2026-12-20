package com.bunny.darktonedawlite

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
import android.view.MotionEvent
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
import com.bunny.darktonedawlite.engine.AudioClip
import com.bunny.darktonedawlite.engine.AudioTools
import com.bunny.darktonedawlite.engine.Beatbox
import com.bunny.darktonedawlite.engine.BeatboxKind
import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Channel
import com.bunny.darktonedawlite.engine.DemoProject
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.GridClipboard
import com.bunny.darktonedawlite.engine.GridDrag
import com.bunny.darktonedawlite.engine.GridLength
import com.bunny.darktonedawlite.engine.HeldBendShape
import com.bunny.darktonedawlite.engine.HeldTone
import com.bunny.darktonedawlite.engine.HeldTonePresets
import com.bunny.darktonedawlite.engine.GridSelection
import com.bunny.darktonedawlite.engine.TouchSelect
import com.bunny.darktonedawlite.engine.VocalGridRows
import com.bunny.darktonedawlite.engine.VocalClipEdit
import com.bunny.darktonedawlite.engine.DistortionType
import com.bunny.darktonedawlite.engine.DjDeck
import com.bunny.darktonedawlite.engine.DjLibrary
import com.bunny.darktonedawlite.engine.DjLibraryEntry
import com.bunny.darktonedawlite.engine.DjSourceKind
import com.bunny.darktonedawlite.engine.InstrumentCategory
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.ChannelRows
import com.bunny.darktonedawlite.engine.SoundPresets
import com.bunny.darktonedawlite.engine.SoundShape
import com.bunny.darktonedawlite.engine.UserSoundPreset
import com.bunny.darktonedawlite.engine.ImportDetect
import com.bunny.darktonedawlite.engine.KeyboardLayout
import com.bunny.darktonedawlite.engine.ScrollMemory
import com.bunny.darktonedawlite.engine.ScrollPosition
import com.bunny.darktonedawlite.engine.ImportKind
import com.bunny.darktonedawlite.engine.ImportLimits
import com.bunny.darktonedawlite.engine.Loops
import com.bunny.darktonedawlite.engine.MidiExport
import com.bunny.darktonedawlite.engine.MidiImport
import com.bunny.darktonedawlite.engine.MidiImportResult
import com.bunny.darktonedawlite.engine.MidiKeyboardCallbacks
import com.bunny.darktonedawlite.engine.MidiKeyboardParser
import com.bunny.darktonedawlite.engine.MidiKeyboardRouter
import com.bunny.darktonedawlite.engine.MidiKeyboardTarget
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.AutomationLane
import com.bunny.darktonedawlite.engine.Overdub
import com.bunny.darktonedawlite.engine.SectionLabel
import com.bunny.darktonedawlite.engine.StudioTools
import com.bunny.darktonedawlite.engine.QuantizeStrength
import com.bunny.darktonedawlite.engine.SimpleRecord
import com.bunny.darktonedawlite.engine.SimpleRecordSession
import com.bunny.darktonedawlite.engine.TakeMode
import com.bunny.darktonedawlite.engine.TakeResult
import com.bunny.darktonedawlite.engine.TrackMix
import com.bunny.darktonedawlite.engine.VocalTrack
import com.bunny.darktonedawlite.engine.StepInputMode
import com.bunny.darktonedawlite.engine.StepInputState
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.LiveVocalProcessor
import com.bunny.darktonedawlite.engine.LiveVocalStackProcessor
import com.bunny.darktonedawlite.engine.VocalEffectLayer
import com.bunny.darktonedawlite.engine.VocalStack
import com.bunny.darktonedawlite.engine.VoicePitcher
import com.bunny.darktonedawlite.engine.VocalMusicMatch
import com.bunny.darktonedawlite.engine.bakeAdjustedVocal
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.UserVocalPreset
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalParams
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.VocalRecordMode
import com.bunny.darktonedawlite.engine.VocalNaming
import com.bunny.darktonedawlite.engine.VocalRecordModes
import com.bunny.darktonedawlite.engine.AtomicSave
import com.bunny.darktonedawlite.engine.ResourceGuards
import com.bunny.darktonedawlite.engine.FolderChoice
import com.bunny.darktonedawlite.engine.RecentItem
import com.bunny.darktonedawlite.engine.RecentKind
import com.bunny.darktonedawlite.engine.SaveKind
import com.bunny.darktonedawlite.engine.SaveLoadFolders
import com.bunny.darktonedawlite.engine.PatternGuard
import com.bunny.darktonedawlite.engine.VocalStop
import com.bunny.darktonedawlite.engine.WavIO
import com.bunny.darktonedawlite.engine.ZipImport
import com.bunny.darktonedawlite.engine.ZipImportResult
import com.bunny.darktonedawlite.engine.referencedMedia
import com.bunny.darktonedawlite.ui.AudioDecoder
import com.bunny.darktonedawlite.ui.AudioPlayer
import com.bunny.darktonedawlite.ui.DarkColors
import com.bunny.darktonedawlite.ui.ExportEncoders
import com.bunny.darktonedawlite.ui.KeyboardView
import com.bunny.darktonedawlite.ui.Names
import com.bunny.darktonedawlite.ui.PianoRollView
import com.bunny.darktonedawlite.ui.ProjectFactory
import com.bunny.darktonedawlite.ui.StepGridView
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.roundToInt

/**
 * DarkToneDAW Lite — a music maker for goth / industrial / hellektro.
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
        // Separate tracks first, all starting at the same time:
        // Music together, then each named vocal track on its own.
        stems["Music"] = Engine.renderMusicStem(
            project, vocals, clips, samples, bundled)
        for (track in VocalGridRows.ensureDefaultRows(project)) {
            if (project.vocalClips.any { it.trackId == track.id }) {
                // Two tracks may share a name; never lose a stem.
                var stemName = "Vocal - ${track.name}"
                if (stemName in stems) stemName += " (${track.id})"
                stems[stemName] = Engine.renderVocalTrackStem(
                    project, track.id, vocals, clips, samples)
            }
        }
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
        if (project.vocalClips.isNotEmpty()) {
            stems["Vocals (all tracks)"] =
                Engine.renderVocalStem(project, vocals, clips, samples)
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
        private const val VERSION = "3.29"
        private const val REQUEST_RECORD_AUDIO = 41
        private const val REQUEST_IMPORT_FILE = 42
        private const val REQUEST_CHOOSE_FOLDER = 43
        private const val REQUEST_SAVE_SONG_AS = 44
        private const val SONG_BARS = 32
    }

    private enum class Tab(val label: String) {
        PATTERN("Pattern"),
        KEYS("Keys"),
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
    private enum class ImportPurpose { ANY, AUDIO_CLIP, VOCAL_AUDIO, SAMPLE, MIDI, PROJECT_OR_ZIP, DJ_A, DJ_B }

    private lateinit var project: Project
    private lateinit var player: AudioPlayer
    private val vocalAudio = mutableMapOf<String, FloatArray>()
    private val clipAudio = mutableMapOf<String, FloatArray>()
    private val sampleAudio = mutableMapOf<String, FloatArray>()
    private var pendingImportPurpose = ImportPurpose.ANY
    /** Where songs/vocals/exports save and loads start (3.23). */
    private var saveLoadFolders = SaveLoadFolders()
    private var pendingFolderKind: SaveKind = SaveKind.SONGS
    private var pendingSampleChannelIndex: Int? = null
    private var pendingMicAction: (() -> Unit)? = null
    private var beatboxBars = 1
    private var beatboxStrength = 1f
    private var beatboxSwing = 0f
    private var beatboxMetronome = true
    private var beatboxKeepClip = true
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
    // Overdub layers. Timing help defaults to Light (v2.3): halfway
    // to the grid, feel kept. Off/Full are in the Timing choice.
    private var quantizeStrength = SimpleRecord.DEFAULT_QUANTIZE
    private var overdubCountIn = true
    private var overdubMetronome = false
    private var currentPassLayerId: Int? = null
    private var passCount = 0
    private var lastBeatHeard = -1
    // Record My Keys (v2.3 simple session): tap Record, play keys,
    // tap Done, the chosen row fills with blocks. No Play needed.
    private var takeMode = TakeMode.LAYER
    private var simpleSession: SimpleRecordSession? = null
    private var lastTake: TakeResult? = null
    private var takeCount = 0
    private var lastSimpleBeat = -1
    /** Live Record My Keys buttons (Pattern/Keys/pop-up), updated in
     *  place so recording never rebuilds the screen or loses scroll. */
    private val simpleRecordButtons = mutableListOf<Button>()
    // Undo/redo history (project snapshots).
    private val undoStack = mutableListOf<String>()
    private val redoStack = mutableListOf<String>()
    private var lastUndoSnapshotAt = 0L
    private var restoringUndo = false
    // Autosave file writes run on one background thread (v2.3.9):
    // serialising stays on the UI thread so the snapshot is a
    // consistent picture of the song, but the disk write no
    // longer stalls the screen after every tweak. A sequence
    // number under a lock means a slow older write can never
    // land after — and overwrite — a newer one; flushes (pause,
    // navigation) still write synchronously before returning.
    private val autosaveWriteLock = Any()
    private var autosaveSeq = 0L
    private var autosaveWrittenSeq = 0L
    private var lastAutosaveSnapshot: String? = null
    private val autosaveWriter =
        java.util.concurrent.Executors.newSingleThreadExecutor { r ->
            Thread(r, "darktone-autosave").apply { isDaemon = true }
        }
    private val mySounds = mutableListOf<UserSoundPreset>()
    private var bundledSamples: Map<InstrumentId, Pair<FloatArray, Int>> = emptyMap()
    private var cpuWarnedAt = 0L
    private val beatboxRowInstruments = mutableMapOf<BeatboxKind, InstrumentId>()
    private var currentTab: Tab = Tab.PATTERN
    private var currentPatternIndex = 0
    private var selectedChannelIndex = 5 // Hellektro Bass by default
    private var modeSong = false
    private var recordArm = false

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
        val startStep: Int,
        val startStepFloat: Double,
        val velocity: Float
    )
    private val recordingNotes = mutableMapOf<Int, RecordingNote>()

    // Piano roll state
    private var pianoPage = 0
    private var pianoVisibleSteps = 16
    private var pianoTopMidi = 83
    private var pianoNoteLength = 2.0

    // Vocal state
    private var vocalPreset: VocalPreset = VocalPreset.CLASSIC_HELLEKTRO
    private lateinit var vocalParams: VocalParams
    private var lastVocalFile: String? = null
    private var currentUserPresetName: String? = null
    /** Which effect layer the voice sliders shape (-1 = none yet). */
    private var stackEditIndex = -1
    private var vocalStartBar = 0
    // Vocal tracks (v2.3): chosen track new takes record onto.
    private var selectedVocalTrackId = 1
    private var pendingVocalTrackId: Int? = null
    private var pendingVocalStartBar: Int? = null
    /** Step inside the bar a punched-in take started on (v2.3.5). */
    private var pendingVocalStartStepOffset: Double = 0.0
    // Highlight / copy / paste on the grid (v2.3.5).
    private var gridSelectMode = false
    private var gridDragMode = false
    private var gridDragCopy = false
    private var gridPasteTapMode = false
    private var gridSelection: GridSelection? = null
    private var gridClipboard: GridClipboard.Clipboard? = null
    // Select by numbers (v3.21): typed start/end square or bar and
    // first/last row, kept across screen rebuilds so typing is
    // never lost. Blank rows = all rows.
    private var manualStartSquare = ""
    private var manualEndSquare = ""
    private var manualStartBar = ""
    private var manualEndBar = ""
    private var manualFirstRow = ""
    private var manualLastRow = ""
    private var selectedVocalBlock: VocalClip? = null
    // Voice clip editing (3.26): part numbers inside the chosen
    // clip, paste square, and the copied part (kept for re-paste).
    private var clipEditFromSquare = ""
    private var clipEditToSquare = ""
    private var clipEditPasteSquare = ""
    private var copiedVoicePart: VocalClip? = null
    private var autoAddVocalTake = false
    private var vocalCountInPending = false
    private var vocalCountInToken = 0
    // Record Vocals Alone (v2.2.1): silent by default. These clicks
    // are only for alone recording and start OFF, separate from the
    // over-music count-in above.
    private var vocalAloneCountIn = VocalRecordModes.ALONE_COUNT_IN_DEFAULT
    private var vocalAloneMetronome = VocalRecordModes.ALONE_METRONOME_DEFAULT
    private var vocalAloneMetronomeToken = 0
    /**
     * What is playing right now, for plain button labels:
     * "both", "justMusic", "justVocals", "vocal:<trackId>",
     * "gridAll", "gridTrack:<trackId>", "preview:<file>", "bounce".
     * Session-only; never saved, never changes the song.
     */
    private var auditionKey: String? = null
    /** File the vocal preview loop is playing, if any. */
    @Volatile private var previewFileName: String? = null
    /**
     * Every Play/Stop vocal button on screen (key -> button), so
     * labels always say what tapping does, wherever she is.
     * Cleared on tab rebuild; dialog buttons prune when detached.
     */
    private val vocalButtons = mutableListOf<Pair<String, Button>>()

    // Recording (mic)
    @Volatile private var recording = false
    private var audioRecord: AudioRecord? = null
    private var recordThread: Thread? = null
    private val recordedChunks = mutableListOf<ShortArray>()
    @Volatile private var recordedSamples = 0
    private var recordStartedAt = 0L

    // Vocal preview playback (live: sliders are heard while it plays)
    @Volatile private var previewPlaying = false
    @Volatile private var vocalLoopPreview = true
    @Volatile private var vocalBypass = false
    private var voiceUndoPreset: VocalPreset? = null
    private var voiceUndoParams: VocalParams? = null
    private var previewTrack: AudioTrack? = null
    private var previewThread: Thread? = null

    private var lastExportFile: File? = null
    private var lastExportMime: String = "audio/wav"

    // ---- Views kept for live updates ----
    private lateinit var contentFrame: FrameLayout
    private lateinit var statusText: TextView
    private lateinit var savedText: TextView
    private lateinit var playButton: Button
    private lateinit var modeButton: Button
    private lateinit var recordArmButton: Button
    private lateinit var bpmButton: Button
    private lateinit var patternButton: Button
    private val tabButtons = mutableMapOf<Tab, Button>()
    private var stepGridView: StepGridView? = null
    private var stepChannelButtons: Array<Button?> = emptyArray()
    private var lastStyledSelectedRow = Int.MIN_VALUE
    private var lastPlayheadColumn = -2
    private var songCellButtons: List<List<Button>> = emptyList()
    private var songVocalRows: List<Pair<Int, List<Button>>> = emptyList()
    private var lastSongBar = -2
    private var pianoView: PianoRollView? = null
    private var keyboardView: KeyboardView? = null
    private var recordStatusText: TextView? = null
    private lateinit var bpmRowView: LinearLayout
    private lateinit var statusRowView: LinearLayout
    /** Everything that is not the working screen (menu/transport/
     *  BPM/tabs): hidden on the DJ Decks tab so the decks have the
     *  whole screen, restored on every other tab. */
    private val chromeViews = mutableListOf<View>()
    private var djStatusText: TextView? = null
    private var djDeckInfo = arrayOfNulls<TextView>(2)
    private var djPlatters = arrayOfNulls<View>(2)
    private var djTickRunning = false
    private var statusDismissed = false
    // v2.1 scroll law: manual scroll only, never auto-jump. Every
    // scroll view registers under a stable key; positions are saved
    // as you scroll and before any rebuild, restored after it.
    private val scrollMemory = ScrollMemory()
    private val scrollViewsByKey = mutableMapOf<String, View>()
    private var panelAnimator: ValueAnimator? = null
    private lateinit var keyboardPanel: LinearLayout
    private lateinit var keysToggleButton: Button
    private var panelKeyboard: KeyboardView? = null
    private var panelPlayButton: Button? = null
    /** Pattern-tab Play Vocals button, kept so its label flips to Stop. */
    private var patternPlayVocalsButton: Button? = null
    /** Under-grid Play Vocal Track buttons: track id -> button. */
    private var patternTrackButtons: List<Pair<Int, Button>> = emptyList()
    /** Record Whole Mix (bounce) button + state. */
    private var mixRecordButton: Button? = null
    private var mixRecording = false
    private val panelTabButtons = mutableMapOf<Tab, Button>()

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
    private var midiStatusMessage = "MIDI keyboard: looking…"
    private val midiButtons = mutableListOf<Button>()
    private var midiDialog: Dialog? = null
    private var midiDialogColumn: LinearLayout? = null
    private val midiRouter = MidiKeyboardRouter(object : MidiKeyboardCallbacks {
        override fun noteOn(target: MidiKeyboardTarget, note: Int, velocity: Float) {
            if (target == MidiKeyboardTarget.KEYS) keysNoteOn(note, velocity)
        }
        override fun noteOff(target: MidiKeyboardTarget, note: Int) {
            if (target == MidiKeyboardTarget.KEYS) keysNoteOff(note)
        }
        override fun sustain(target: MidiKeyboardTarget, on: Boolean) {
            setMidiKeysSustain(on)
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

    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            // A playhead/UI hiccup while playing must never
            // crash the app.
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
        bundledSamples = loadBundledSamples()
        player = AudioPlayer(project, vocalAudio, clipAudio, sampleAudio)
        player.setBundledSamples(bundledSamples)
        player.syncLivePattern(pattern)
        player.setPattern(currentPatternIndex)
        player.setMode(modeSong, currentPatternIndex)
        buildRootLayout()
        startMidiInput()
        showTab(Tab.PATTERN)
        setStatus(
            "Welcome to DarkToneDAW Lite — \"${project.name}\" is loaded. " +
                "Tap Loops, Keys or Vocals to start. (✕ hides this message.)"
        )
        handleImportIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotation mid-song: activity is NOT recreated (manifest
        // configChanges), so project, tab, playhead, playback and any
        // vocal recording carry on. Just relayout for the new shape.
        // Autosave first so the exact pattern/page/row is on disk.
        if (::project.isInitialized) flushAutosave()
        if (::contentFrame.isInitialized) {
            refreshContent()
        }
        if (keyboardPanelOpen) {
            refreshKeyboardPanel()
            applyKeyboardPanelHeight(animate = false)
        }
        updateTransport()
    }

    override fun onResume() {
        super.onResume()
        midiInputSuspended = false
        refreshMidiDevices(autoConnect = midiEnabled)
        player.startThread()
        handler.removeCallbacks(pollRunnable)
        handler.post(pollRunnable)
        updateTransport()
    }

    override fun onPause() {
        super.onPause()
        // Leaving mid-take: put what was played into the chart now
        // (quietly, no screen rebuild) instead of losing it.
        if (simpleSession != null) finishSimpleRecord(quiet = true)
        handler.removeCallbacks(pollRunnable)
        if (recording) stopRecording(save = true)
        stopPreview()
        auditionKey = null
        keyboardView?.releaseAll()
        panelKeyboard?.releaseAll()
        midiInputSuspended = true
        midiRouter.releaseAll()
        player.stopTransport()
        player.stopThread()
        flushAutosave()
        updateTransport()
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app: save everything exactly as it is.
        flushAutosave()
    }

    /** Hardware keyboard shortcuts (desktop feel). */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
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
        if (recording) stopRecording(save = false)
        stopPreview()
        player.stopThread()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Back closes the pop-up keyboard first, then returns to the
        // Pattern tab; only exits from there.
        if (keyboardPanelOpen) {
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

    /** Glassy gradient panel/button background with a glowing edge. */
    private fun buttonBackground(fill: Int, stroke: Int): android.graphics.drawable.Drawable {
        fun gradient(f: Int, st: Int, width: Int): GradientDrawable {
            val drawable = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(lighten(f, 0.16f), f, darken(f, 0.18f))
            )
            drawable.cornerRadius = dp(14).toFloat()
            drawable.setStroke(width, st)
            return drawable
        }
        // Tactile pressed state: darker fill, brighter glowing edge.
        val states = android.graphics.drawable.StateListDrawable()
        states.addState(
            intArrayOf(android.R.attr.state_pressed),
            gradient(darken(fill, 0.30f), lighten(stroke, 0.45f), dp(3))
        )
        states.addState(
            intArrayOf(android.R.attr.state_focused),
            gradient(fill, lighten(stroke, 0.35f), dp(3))
        )
        states.addState(intArrayOf(), gradient(fill, stroke, dp(2)))
        return states
    }

    /** Rich dark gradient for screen backgrounds. */
    private fun screenBackground(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(DarkColors.BG_TOP, DarkColors.BG, darken(DarkColors.BG, 0.4f))
    )

    private fun styleButton(button: Button, fill: Int, stroke: Int, textColor: Int = DarkColors.TEXT) {
        button.background = buttonBackground(fill, stroke)
        button.setTextColor(textColor)
        button.isAllCaps = false
        button.minHeight = dp(56)
        button.minimumHeight = dp(56)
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
        styleButton(button, DarkColors.PANEL, DarkColors.PURPLE)
        button.setOnClickListener { onClick(button) }
        return button
    }

    private fun setButtonActive(button: Button, active: Boolean, danger: Boolean = false) {
        when {
            active && danger -> styleButton(button, DarkColors.RED, DarkColors.RED)
            active -> styleButton(button, DarkColors.PURPLE, DarkColors.PURPLE_BRIGHT)
            else -> styleButton(button, DarkColors.PANEL, DarkColors.PURPLE)
        }
    }

    private fun label(text: String, textSizeSp: Float = 17f, bold: Boolean = false): TextView {
        val view = TextView(this)
        view.text = text
        view.textSize = textSizeSp
        view.setTextColor(DarkColors.TEXT)
        if (bold) view.setTypeface(view.typeface, Typeface.BOLD)
        view.setPadding(dp(6), dp(8), dp(6), dp(8))
        return view
    }

    private fun hint(text: String): TextView {
        val view = label(text, 16f)
        view.setTextColor(DarkColors.MUTED)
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

    /** Row of weighted views at a fixed height (big touch targets). */
    private fun weightedButtonRow(
        heightDp: Int, vararg weighted: Pair<View, Float>
    ): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.HORIZONTAL
        layout.gravity = Gravity.CENTER_VERTICAL
        for ((view, weight) in weighted) {
            layout.addView(
                view,
                LinearLayout.LayoutParams(0, dp(heightDp), weight).apply {
                    setMargins(dp(3), dp(3), dp(3), dp(3))
                }
            )
        }
        return layout
    }

    /**
     * Register a scroll view under a stable [key]: its position is
     * remembered as the user scrolls and restored (post-layout, clamped
     * to the rebuilt content) whenever the screen is rebuilt — menus,
     * dialogs, adjustments, refreshContent and rotation all keep the
     * user exactly where they were working. Nothing ever scrolls a
     * view back to the top except the user's own finger.
     */
    private fun preserveScroll(view: View, key: String): View {
        scrollViewsByKey[key] = view
        view.setOnScrollChangeListener { _, scrollX, scrollY, _, _ ->
            scrollMemory.save(key, scrollX, scrollY)
        }
        val saved = scrollMemory.restore(key)
        if (saved != ScrollPosition.TOP) {
            view.post {
                val child = (view as? ViewGroup)?.getChildAt(0)
                val maxX = ((child?.width ?: 0) - view.width).coerceAtLeast(0)
                val maxY = ((child?.height ?: 0) - view.height).coerceAtLeast(0)
                val target = saved.clamped(maxX, maxY)
                view.scrollTo(target.x, target.y)
            }
        }
        return view
    }

    /** Save every live scroll position before a rebuild tears views down. */
    private fun captureScrollPositions() {
        for ((key, view) in scrollViewsByKey) {
            scrollMemory.save(key, view.scrollX, view.scrollY)
        }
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
        preserveScroll(scroll, "tab:$currentTab")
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
        preserveScroll(optionsScroll, "choice:$title")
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
        styleButton(confirmButton, DarkColors.RED_DARK, DarkColors.RED)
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
        input.setTextColor(DarkColors.TEXT)
        input.setHintTextColor(DarkColors.MUTED)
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
        onDone: (() -> Unit)? = null,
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
        seek.progressTintList = ColorStateList.valueOf(DarkColors.ACCENT)
        seek.thumbTintList = ColorStateList.valueOf(DarkColors.PURPLE_BRIGHT)
        seek.progressBackgroundTintList =
            ColorStateList.valueOf(DarkColors.ACCENT_SOFT)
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
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                // e.g. volume sliders preview the sound at its new
                // level when the finger lifts (while playing, the
                // change is already heard live on the next hits).
                onDone?.invoke()
            }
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
        // A fresh message always brings the status row back, even if the
        // last one was dismissed with ✕. While the pop-up keyboard is up
        // the row stays hidden (the panel needs the room); closing the
        // keyboard sets a status, which shows it again.
        statusDismissed = false
        if (::statusText.isInitialized) statusText.text = message
        if (::statusRowView.isInitialized && !keyboardPanelOpen) {
            statusRowView.visibility = View.VISIBLE
        }
    }

    // =====================================================================
    // Root layout: transport (always visible) + tabs + content + status
    // =====================================================================

    /** Rebuild the whole interface (theme change). Song and playback stay. */
    private fun rebuildUi() {
        captureScrollPositions()
        val tab = currentTab
        buildRootLayout()
        showTab(tab)
        if (keyboardPanelOpen) {
            bpmRowView.visibility = View.GONE
            statusRowView.visibility = View.GONE
            refreshKeyboardPanel()
            keyboardPanel.visibility = View.VISIBLE
            applyKeyboardPanelHeight(animate = false)
        }
        updateTransport()
    }

    private fun buildRootLayout() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = screenBackground()

        // Desktop-DAW menu bar: File / Edit / View / Tools / Help.
        val menuBar = LinearLayout(this)
        menuBar.orientation = LinearLayout.HORIZONTAL
        menuBar.setBackgroundColor(DarkColors.PANEL_DARK)
        menuBar.setPadding(dp(4), dp(2), dp(4), dp(2))
        val titleLabel = label("DarkToneDAW Lite", 16f, bold = true)
        titleLabel.setTextColor(DarkColors.ACCENT)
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
        root.addView(menuBar)
        chromeViews.clear()
        chromeViews.add(menuBar)

        // Transport row 1: Play/Stop, Pattern/Song mode, record-arm.
        playButton = btn("Play", 20f) { togglePlay() }
        playButton.setTypeface(playButton.typeface, Typeface.BOLD)
        modeButton = btn("Mode: Pattern ▾", 17f) { showModeChoice() }
        recordArmButton = btn("Record: Off", 17f) { toggleRecordArm() }
        val transportRow = LinearLayout(this)
        transportRow.orientation = LinearLayout.HORIZONTAL
        transportRow.gravity = Gravity.CENTER_VERTICAL
        transportRow.setPadding(dp(6), dp(6), dp(6), dp(2))
        transportRow.addView(
            playButton,
            LinearLayout.LayoutParams(0, dp(64), 1.2f).apply { setMargins(dp(3), 0, dp(3), 0) }
        )
        transportRow.addView(
            modeButton,
            LinearLayout.LayoutParams(0, dp(64), 1.2f).apply { setMargins(dp(3), 0, dp(3), 0) }
        )
        transportRow.addView(
            recordArmButton,
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
        )
        root.addView(transportRow)
        chromeViews.add(transportRow)

        // Transport row 2: BPM and pattern picker, reachable from everywhere.
        val bpmDown = btn("BPM −", 17f) { changeBpm(-1) }
        bpmDown.setOnLongClickListener { changeBpm(-5); true }
        bpmButton = btn("140 BPM", 18f) {
            showTextInput("Tempo in BPM (40 to 240)", project.bpm.roundToInt().toString(), true) { text ->
                val value = text.toIntOrNull()
                if (value != null) {
                    project.bpm = value.coerceIn(40, 240).toDouble()
                    scheduleAutosave()
                    updateTransport()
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
        root.addView(bpmRow)
        chromeViews.add(bpmRow)

        // Tab bar: one tap to every main area, including Loops.
        val tabsRow = LinearLayout(this)
        tabsRow.orientation = LinearLayout.HORIZONTAL
        tabsRow.setPadding(dp(6), dp(2), dp(6), dp(4))
        for (tab in Tab.values()) {
            val tabButton = btn(tab.label, 17f) { showTab(tab) }
            tabButtons[tab] = tabButton
            tabsRow.addView(
                tabButton,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(60)).apply {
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
        preserveScroll(tabsScroll, "root:tabs")
        root.addView(tabsScroll)
        chromeViews.add(tabsScroll)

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
        statusText.setTextColor(DarkColors.MUTED)
        // Never let a long message eat the screen (v2.1: the long
        // welcome looked stuck at the bottom and squeezed the Keys
        // tab). Two lines max, ellipsised, dismissible with ✕.
        statusText.maxLines = 2
        statusText.ellipsize = TextUtils.TruncateAt.END
        statusText.setPadding(dp(6), dp(4), dp(6), dp(4))
        savedText = label("", 15f, bold = true)
        savedText.setTextColor(DarkColors.PURPLE_BRIGHT)
        savedText.gravity = Gravity.CENTER
        val statusRow = LinearLayout(this)
        statusRow.orientation = LinearLayout.HORIZONTAL
        statusRow.gravity = Gravity.CENTER_VERTICAL
        statusRow.setBackgroundColor(DarkColors.PANEL_DARK)
        statusRow.addView(
            statusText,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        statusRow.addView(
            savedText,
            LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        val dismissStatusButton = btn("✕", 18f) {
            statusDismissed = true
            statusRowView.visibility = View.GONE
        }
        dismissStatusButton.contentDescription = "Hide status message"
        dismissStatusButton.setPadding(dp(4), dp(4), dp(4), dp(4))
        statusRow.addView(
            dismissStatusButton,
            LinearLayout.LayoutParams(dp(52), dp(52)).apply {
                setMargins(dp(2), dp(2), dp(4), dp(2))
            }
        )
        if (statusDismissed || keyboardPanelOpen) {
            statusRow.visibility = View.GONE
        }
        statusRowView = statusRow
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
        keyboardPanel.setBackgroundColor(DarkColors.PANEL_DARK)
        keyboardPanel.visibility = View.GONE
        root.addView(
            keyboardPanel,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0)
        )

        setContentView(root)
        updateTransport()
    }

    private fun showTab(tab: Tab) {
        // Bunny's law: navigation never changes the pattern, and
        // unsaved work is never lost — flush the autosave (and the
        // exact pattern/page/row choices) before leaving a screen.
        if (::project.isInitialized) flushAutosave()
        vocalButtons.clear()
        // Keep the user's place: remember every scroll position before
        // the rebuild, the new views restore theirs (see preserveScroll).
        captureScrollPositions()
        if (currentTab == Tab.KEYS && tab != Tab.KEYS) {
            keyboardView?.releaseAll()
        }
        // Leaving the DJ Decks finishes a DJ mix recording and
        // saves it, exactly like tapping Stop — it never stays
        // half-open to silently resume on the next visit. A
        // project whole-mix recording is not touched by DJ trips.
        if (currentTab == Tab.DJ && tab != Tab.DJ &&
            ::player.isInitialized && player.mixCapturing &&
            player.mixCaptureForDjDecks
        ) {
            saveDjMix(player.stopMixCapture())
        }
        currentTab = tab
        // DJ Decks isolation: decks sound, project untouched,
        // everything else away. Leaving pauses the decks.
        if (::player.isInitialized) player.setDjActive(tab == Tab.DJ)
        val djMode = tab == Tab.DJ
        for (chrome in chromeViews) {
            chrome.visibility = if (djMode) View.GONE else View.VISIBLE
        }
        if (::statusRowView.isInitialized) {
            statusRowView.visibility = when {
                djMode -> View.GONE
                keyboardPanelOpen || statusDismissed -> View.GONE
                else -> View.VISIBLE
            }
        }
        if (::keyboardPanel.isInitialized && djMode) {
            keyboardPanel.visibility = View.GONE
        }
        for ((eachTab, button) in tabButtons) {
            setButtonActive(button, eachTab == tab)
        }
        stepGridView = null
        stepChannelButtons = emptyArray()
        songCellButtons = emptyList()
        songVocalRows = emptyList()
        pianoView = null
        keyboardView = null
        recordStatusText = null
        patternPlayVocalsButton = null
        patternTrackButtons = emptyList()
        mixRecordButton = null
        lastPlayheadColumn = -2
        lastSongBar = -2
        val view: View = when (tab) {
            Tab.PATTERN -> buildPatternTab()
            Tab.KEYS -> buildKeysTab()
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
        updateTransport()
        if (keyboardPanelOpen) refreshKeyboardPanel()
        flushAutosave()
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
            playButton.text = "Stop"
            styleButton(playButton, DarkColors.RED, DarkColors.RED)
        } else {
            playButton.text = "Play"
            styleButton(playButton, DarkColors.PURPLE, DarkColors.PURPLE_BRIGHT)
        }
        modeButton.text = if (modeSong) "Mode: Song ▾" else "Mode: Pattern ▾"
        recordArmButton.text = if (recordArm) "Record: ON" else "Record: Off"
        setButtonActive(recordArmButton, recordArm, danger = true)
        bpmButton.text = "${project.bpm.roundToInt()} BPM"
        patternButton.text = "Pattern: ${pattern.name} ▾"
        if (::keysToggleButton.isInitialized) {
            keysToggleButton.text = if (keyboardPanelOpen) "Keys ▼" else "Keys ▲"
            setButtonActive(keysToggleButton, keyboardPanelOpen)
        }
        panelPlayButton?.let { button ->
            button.text = if (player.playing) "Stop" else "Play"
            if (player.playing) {
                styleButton(button, DarkColors.RED, DarkColors.RED)
            } else {
                styleButton(button, DarkColors.PURPLE, DarkColors.PURPLE_BRIGHT)
            }
        }
        patternPlayVocalsButton?.let { button ->
            val playingAll = player.playing && player.patternVocalsPlaying &&
                player.patternVocalTrackIdPlaying == null
            button.text = if (playingAll) {
                "■ Stop Vocals + Grid Music"
            } else {
                "▶ Play Vocals (with grid music)"
            }
            setButtonActive(button, playingAll, danger = true)
        }
        for ((trackId, button) in patternTrackButtons) {
            val track = project.vocalTracks.firstOrNull { it.id == trackId }
            val number = project.vocalTracks.indexOfFirst { it.id == trackId } + 1
            val playingThis = player.playing && player.patternVocalsPlaying &&
                player.patternVocalTrackIdPlaying == trackId
            button.text = if (playingThis) {
                "■ Stop Vocal Track $number — ${track?.name ?: ""}"
            } else {
                "▶ Play Vocal Track $number — ${track?.name ?: ""}"
            }
            setButtonActive(button, playingThis, danger = true)
        }
        mixRecordButton?.let { button ->
            button.text = if (mixRecording) {
                "■ Stop — Save Whole Mix (${player.mixCaptureSeconds}s)"
            } else {
                "● Record Whole Mix (bounce)"
            }
            setButtonActive(button, mixRecording, danger = true)
        }
        refreshSimpleRecordButtons()
        refreshVocalButtons()
    }

    // =====================================================================
    // Stop Vocals (v2.3.1): one obvious way to stop vocals, everywhere
    // =====================================================================

    /** Are vocals sounding right now (preview loop or transport)? */
    private fun vocalsPlayingNow(): Boolean =
        previewPlaying || (player.playing && vocalsAudibleNow())

    /** Would vocals sound in the current transport playback? */
    private fun vocalsAudibleNow(): Boolean =
        player.vocalsOverride ?: TrackMix.audible(project).vocals

    /** Would music sound in the current transport playback? */
    private fun musicAudibleNow(): Boolean =
        player.musicOverride ?: TrackMix.audible(project).music

    /**
     * Register a vocal Play/Stop button under [key] so its label
     * always tells the truth. Keys: "stopVocals", "both",
     * "justMusic", "justVocals", "vocal:<trackId>", "gridAll",
     * "gridTrack:<trackId>", "preview", "preview:<file>".
     */
    private fun registerVocalButton(key: String, button: Button): Button {
        vocalButtons.removeAll { it.first == key && it.second === button }
        vocalButtons.add(key to button)
        refreshVocalButtons()
        return button
    }

    /** The big obvious Stop Vocals button, same everywhere. */
    private fun stopVocalsButton(textSizeSp: Float = 19f): Button {
        val button = btn("■ Stop Vocals", textSizeSp) {
            stopAllVocalPlayback()
        }
        button.setTypeface(button.typeface, Typeface.BOLD)
        button.minHeight = dp(64)
        button.minimumHeight = dp(64)
        return registerVocalButton("stopVocals", button)
    }

    /** Plain labels: every vocal button says what tapping it does. */
    private fun refreshVocalButtons() {
        if (!::project.isInitialized || !::player.isInitialized) return
        // Prune buttons from closed pop-ups.
        vocalButtons.removeAll { (_, button) ->
            !button.isAttachedToWindow && button.parent == null &&
                vocalButtons.size > 40
        }
        val vocalsOn = vocalsPlayingNow()
        for ((key, button) in vocalButtons) {
            when {
                key == "stopVocals" -> {
                    button.text = when {
                        mixRecording -> "■ Stop Vocals (finishes Whole Mix)"
                        vocalsOn -> "■ Stop Vocals"
                        else -> "■ Stop Vocals (nothing playing)"
                    }
                    setButtonActive(button, vocalsOn || mixRecording, danger = true)
                }
                key == "both" -> {
                    val on = player.playing && auditionKey == "both"
                    button.text = if (on) "■ Stop Both" else "▶ Play Both"
                    setButtonActive(button, on, danger = true)
                }
                key == "justMusic" -> {
                    val on = player.playing && auditionKey == "justMusic"
                    button.text = if (on) "■ Stop Music" else "▶ Just Music"
                    setButtonActive(button, on, danger = true)
                }
                key == "justVocals" -> {
                    val on = player.playing && auditionKey == "justVocals"
                    button.text = if (on) "■ Stop Vocals" else "▶ Just Vocals"
                    setButtonActive(button, on, danger = true)
                }
                key.startsWith("vocal:") -> {
                    val trackId = key.removePrefix("vocal:").toIntOrNull()
                    val on = player.playing && auditionKey == key
                    val track = project.vocalTracks.firstOrNull { it.id == trackId }
                    button.text = if (on) {
                        "■ Stop"
                    } else {
                        "▶ Play"
                    }
                    button.contentDescription =
                        if (on) "Stop vocal track ${track?.name ?: ""}"
                        else "Play vocal track ${track?.name ?: ""}"
                    setButtonActive(button, on, danger = true)
                }
                key == "preview" -> {
                    button.text = if (previewPlaying) {
                        "■ Stop Vocals"
                    } else {
                        "▶ Play Vocal With Effect"
                    }
                    setButtonActive(button, previewPlaying, danger = true)
                }
                key.startsWith("preview:") -> {
                    val file = key.removePrefix("preview:")
                    val on = previewPlaying && previewFileName == file
                    button.text = if (on) "■ Stop" else "▶ Preview"
                    setButtonActive(button, on, danger = true)
                }
                key.startsWith("clip:") -> {
                    val file = key.removePrefix("clip:")
                    val on = previewPlaying && previewFileName == file
                    button.text = if (on) "■ Stop" else "▶ Play"
                    setButtonActive(button, on, danger = true)
                }
            }
        }
    }

    /**
     * Stop ALL vocal playback right now — preview loop, Play Both,
     * Just Vocals, a vocal track, Play Vocals on the grid, My
     * Vocals preview. Music that is playing with the vocals keeps
     * playing untouched; only-vocals playback stops. The pattern,
     * the song, mute/solo and Pattern/Song mode never change.
     */
    private fun stopAllVocalPlayback() {
        val guard = PatternGuard.snapshot(project)
        val action = VocalStop.decide(
            previewPlaying = previewPlaying,
            transportPlaying = player.playing,
            musicAudible = musicAudibleNow(),
            vocalsAudible = vocalsAudibleNow(),
            mixRecording = mixRecording
        )
        when (action) {
            VocalStop.Action.FINISH_BOUNCE -> {
                stopPreview()
                finishMixRecording()
                setStatus(
                    "Vocals stopped. The whole-mix recording is finished " +
                        "and ready to name and save."
                )
            }
            VocalStop.Action.SUPPRESS_VOCALS_KEEP_MUSIC -> {
                stopPreview()
                player.stopVocalsKeepMusic()
                auditionKey = "justMusic"
                setStatus(
                    "Vocals stopped. The music keeps playing. " +
                        "Your pattern and song did not change."
                )
            }
            VocalStop.Action.STOP_TRANSPORT -> {
                stopPreview()
                player.stopTransport()
                auditionKey = null
                recordingNotes.clear()
                setStatus(
                    "Vocals stopped. Your pattern and song did not change."
                )
            }
            VocalStop.Action.STOP_PREVIEW -> {
                stopPreview()
                setStatus("Vocal playback stopped.")
            }
            VocalStop.Action.NOTHING -> {
                setStatus("No vocals are playing right now.")
            }
        }
        if (PatternGuard.restoreMusicIfChanged(project, guard)) {
            player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
            player.syncLivePattern(pattern)
        }
        updateTransport()
    }

    /**
     * Play Vocals on the Pattern/grid screen: the vocals and this
     * grid's music start together and loop evenly (the grid repeats
     * under longer vocals, both restart together), whether or not
     * the pattern is placed in the Playlist. Tap again to stop.
     */
    private fun togglePlayVocalsOnGrid(track: VocalTrack? = null) {
        if (player.playing && player.patternVocalsPlaying &&
            player.patternVocalTrackIdPlaying == track?.id
        ) {
            // Tap again = stop vocals + grid music (this button is
            // labelled that way). The big ■ Stop Vocals button
            // stops just the vocals and lets the grid keep playing.
            player.stopTransport()
            auditionKey = null
            updateTransport()
            setStatus(
                if (track == null) "Stopped vocals + grid music."
                else "Stopped \"${track.name}\" + grid music."
            )
            return
        }
        if (recording) {
            setStatus(
                "You are recording vocals right now. Tap " +
                    "\"■ Stop — Keep This Take\" first, then Play Vocals."
            )
            return
        }
        stopPreview()
        // Session-only overrides make both sides sound for this
        // play. Saved mute/solo, the track's own mute, Pattern/Song
        // mode and the pattern itself are never changed by playing.
        if (track != null) {
            // Choose it so the sliders shape what is playing. Its
            // saved mute stays as she left it; the audition
            // override is what makes this play sound.
            selectVocalTrack(track, announce = false)
        }
        auditionKey = if (track == null) "gridAll" else "gridTrack:${track.id}"
        player.playPatternVocals(currentPatternIndex, track?.id)
        updateTransport()
        val takes = if (track == null) {
            project.vocalClips.size
        } else {
            TrackMix.takesOn(project, track.id).size
        }
        setStatus(
            if (track != null && takes == 0) {
                "No takes on \"${track.name}\" yet, so just the grid music " +
                    "is playing (${GridLength.label(pattern.lengthSteps)}, " +
                    "repeating). Record a take onto it, then tap its " +
                    "Play button under the grid."
            } else if (track != null) {
                "Playing \"${track.name}\" with the grid music — the vocal " +
                    "plays as the grid cycles " +
                    "(${GridLength.label(pattern.lengthSteps)}), both start " +
                    "again together. Tap its ■ Stop button to stop."
            } else if (takes == 0) {
                "No vocal takes yet, so just the grid music is playing " +
                    "(${GridLength.label(pattern.lengthSteps)}, repeating). " +
                    "Record with ● Record Vocals Alone or ● Record Over " +
                    "Music, then tap ▶ Play Vocals to hear them together."
            } else {
                "Playing vocals + grid music together from the start. " +
                    "Grid is ${GridLength.label(pattern.lengthSteps)} and " +
                    "repeats under the vocals; both start again together. " +
                    "Tap ■ Stop Vocals to stop just the vocals (grid keeps " +
                    "playing), or ■ Stop Vocals + Grid Music to stop both."
            }
        )
    }

    // =====================================================================
    // Vocal rows on the grid + highlight/copy/paste (v2.3.5)
    // =====================================================================

    /** Snapshot before a grid operation so Undo puts it back. */
    private fun pushGridUndoSnapshot() {
        val snapshot = EngineBridge.saveProject(project)
        if (undoStack.lastOrNull() != snapshot) {
            undoStack.add(snapshot)
            ResourceGuards.trimHistory(undoStack, redoStack)
        }
    }

    /** After a grid operation: save now (Undo gets the new state too). */
    private fun finishGridOp(status: String) {
        lastUndoSnapshotAt = 0L
        flushAutosave()
        player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
        player.syncLivePattern(pattern)
        refreshContent()
        setStatus(status)
    }

    private fun gridSelectionStatus(selection: GridSelection): String {
        val rows = selection.rowCount
        val steps = selection.stepCount
        val clipboard = GridClipboard.copy(project, pattern, selection)
        return "Highlighted $rows ${if (rows == 1) "row" else "rows"} × " +
            "$steps ${if (steps == 1) "square" else "squares"} " +
            "(${clipboard.describe()}). Tap Copy, Cut, Duplicate or Delete."
    }

    /**
     * Section Loop (v2.3.6, Bunny: big plain "Section Loop"
     * button at the top of the grid; tap it, put in a start
     * number and an end number, then Start / Stop / Remove).
     * While it is on, the numbers stay visible at the top, the
     * part between them is highlighted green on the grid, and
     * playback replays just that part over and over — music and
     * vocals together. Stop = whole song again, numbers kept.
     * Remove = one tap, numbers cleared, whole song, playback
     * carries on with no restart. Saved with the song; export
     * always renders the whole song.
     */
    private fun loopRegionViews(): List<View> {
        val views = mutableListOf<View>()
        views.add(weightedButtonRow(
            72,
            btn(
                if (project.loopRegionOn) {
                    "🔁 Section Loop: numbers " +
                        "${project.loopRegionStartStep + 1} to " +
                        "${project.loopRegionEndStep} — tap to change"
                } else {
                    "🔁 Section Loop"
                }, 19f
            ) { showSectionLoopDialog() } to 1f
        ))
        if (project.loopRegionOn) {
            views.add(label(
                "Replaying numbers " +
                    "${project.loopRegionStartStep + 1} to " +
                    "${project.loopRegionEndStep} over and over " +
                    "(music + vocals). The green part on the grid " +
                    "is the part that replays.",
                16f, bold = true
            ))
            views.add(weightedButtonRow(
                60,
                btn("■ Stop Loop", 17f) {
                    project.loopRegionOn = false
                    scheduleAutosave()
                    refreshContent()
                    setStatus(
                        "Section Loop stopped. The whole song " +
                            "plays again, right where it is. Your " +
                            "numbers are kept — tap Section Loop " +
                            "and Start to loop that part again."
                    )
                } to 1f,
                btn("✕ Remove / Whole Song", 17f) {
                    project.loopRegionOn = false
                    project.loopRegionStartStep = 0
                    project.loopRegionEndStep = 16
                    scheduleAutosave()
                    refreshContent()
                    setStatus(
                        "Section Loop removed. Both numbers are " +
                            "gone and the whole song plays again, " +
                            "right where it is — no restart."
                    )
                } to 1.2f
            ))
            views.add(weightedButtonRow(
                52,
                btn("Start −1", 16f) {
                    setLoopRegion(
                        project.loopRegionStartStep - 1,
                        project.loopRegionEndStep
                    )
                } to 1f,
                btn("Start +1", 16f) {
                    if (project.loopRegionStartStep + 1 <
                        project.loopRegionEndStep
                    ) setLoopRegion(
                        project.loopRegionStartStep + 1,
                        project.loopRegionEndStep
                    ) else setStatus(
                        "Start must stay before the end number."
                    )
                } to 1f,
                btn("End −1", 16f) {
                    if (project.loopRegionEndStep - 1 >
                        project.loopRegionStartStep
                    ) setLoopRegion(
                        project.loopRegionStartStep,
                        project.loopRegionEndStep - 1
                    ) else setStatus(
                        "End must stay after the start number."
                    )
                } to 1f,
                btn("End +1", 16f) {
                    setLoopRegion(
                        project.loopRegionStartStep,
                        project.loopRegionEndStep + 1
                    )
                } to 1f
            ))
        } else {
            views.add(hint(
                "Tap Section Loop, put in a start number and an " +
                    "end number (the numbers at the top of the " +
                    "grid), tap Start — just that part replays " +
                    "over and over instead of waiting for the " +
                    "whole song."
            ))
        }
        return views
    }

    private fun setLoopRegion(start: Int, end: Int) {
        val maxStep = gridShownSteps().coerceIn(1, 4096)
        val lo = start.coerceIn(0, maxStep - 1)
        val hi = end.coerceIn(lo + 1, maxStep)
        project.loopRegionStartStep = lo
        project.loopRegionEndStep = hi
        project.loopRegionOn = true
        scheduleAutosave()
        refreshContent()
        setStatus(
            "Section Loop: replaying numbers ${lo + 1} to $hi " +
                "over and over, music and vocals together. " +
                "Tap ■ Stop Loop for the whole song, or " +
                "✕ Remove to clear both numbers."
        )
    }

    /** Section Loop box: start/end numbers, Start / Stop / Remove. */
    private fun showSectionLoopDialog() {
        val maxStep = gridShownSteps().coerceIn(1, 4096)
        var start = (project.loopRegionStartStep.coerceIn(0, 4095) + 1)
            .coerceIn(1, maxStep)
        var end = project.loopRegionEndStep.coerceIn(1, maxStep)
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("🔁 Section Loop", 22f, bold = true))
        column.addView(hint(
            "Put in a start number and an end number — the " +
                "numbers at the top of the grid. Tap Start and " +
                "just the part in-between them replays over and " +
                "over, music and vocals together."
        ))
        val startLabel = label("Start number: $start", 20f, bold = true)
        val endLabel = label("End number: $end", 20f, bold = true)
        fun refreshLabels() {
            startLabel.text = "Start number: $start"
            endLabel.text = "End number: $end"
        }
        column.addView(startLabel)
        column.addView(weightedButtonRow(
            64,
            btn("−1", 20f) {
                start = (start - 1).coerceAtLeast(1); refreshLabels()
            } to 1f,
            btn("+1", 20f) {
                start = (start + 1).coerceAtMost(maxStep); refreshLabels()
            } to 1f,
            btn("Type start number", 17f) {
                showTextInput("Start number", "$start", true) { text ->
                    text.toIntOrNull()?.let {
                        start = it.coerceIn(1, maxStep); refreshLabels()
                    }
                }
            } to 1.4f
        ))
        column.addView(endLabel)
        column.addView(weightedButtonRow(
            64,
            btn("−1", 20f) {
                end = (end - 1).coerceAtLeast(1); refreshLabels()
            } to 1f,
            btn("+1", 20f) {
                end = (end + 1).coerceAtMost(maxStep); refreshLabels()
            } to 1f,
            btn("Type end number", 17f) {
                showTextInput("End number", "$end", true) { text ->
                    text.toIntOrNull()?.let {
                        end = it.coerceIn(1, maxStep); refreshLabels()
                    }
                }
            } to 1.4f
        ))
        column.addView(weightedButtonRow(
            72,
            btn("▶ Start", 20f) {
                if (start >= end) {
                    setStatus(
                        "The start number must be before the end " +
                            "number. Start is $start, end is $end — " +
                            "make the end number bigger."
                    )
                } else {
                    dialog.dismiss()
                    setLoopRegion(start - 1, end)
                }
            } to 1f,
            btn("■ Stop", 20f) {
                project.loopRegionOn = false
                project.loopRegionStartStep = (start - 1)
                    .coerceAtLeast(0)
                project.loopRegionEndStep = end
                scheduleAutosave()
                dialog.dismiss()
                refreshContent()
                setStatus(
                    "Section Loop stopped. The whole song plays " +
                        "again. Your numbers are kept."
                )
            } to 1f,
            btn("✕ Remove", 20f) {
                project.loopRegionOn = false
                project.loopRegionStartStep = 0
                project.loopRegionEndStep = 16
                scheduleAutosave()
                dialog.dismiss()
                refreshContent()
                setStatus(
                    "Section Loop removed. Both numbers are gone " +
                        "and the whole song plays again, right " +
                        "where it is — no restart."
                )
            } to 1f
        ))
        column.addView(btn("Close", 18f) { dialog.dismiss() })
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    /** A big plain number box for Select by numbers (v3.21). */
    private fun manualNumberInput(
        hintText: String, value: String, onChange: (String) -> Unit
    ): EditText {
        val input = EditText(this)
        input.hint = hintText
        input.setText(value)
        input.textSize = 19f
        input.setTextColor(DarkColors.TEXT)
        input.setHintTextColor(DarkColors.MUTED)
        input.minHeight = dp(64)
        input.gravity = Gravity.CENTER
        input.inputType = InputType.TYPE_CLASS_NUMBER or
            InputType.TYPE_NUMBER_FLAG_SIGNED
        input.contentDescription = hintText
        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}
            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) { onChange(s?.toString() ?: "") }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        return input
    }

    /**
     * Select by numbers (v3.21): typed start/end squares — or
     * whole bars — plus first/last row makes exactly the same
     * highlight as dragging, so Copy/Cut/Paste/Duplicate/Delete
     * work the same. Select blocks turns OFF afterwards so the
     * screen scrolls freely with the highlight staying put.
     */
    private fun applyManualSelection(byBars: Boolean) {
        val totalRows = GridClipboard.totalRows(project, pattern)
        val result = if (byBars) {
            TouchSelect.manualByBars(
                manualStartBar, manualEndBar,
                manualFirstRow, manualLastRow,
                totalRows, gridShownSteps(), project.stepsPerBar
            )
        } else {
            TouchSelect.manualBySquares(
                manualStartSquare, manualEndSquare,
                manualFirstRow, manualLastRow,
                totalRows, gridShownSteps()
            )
        }
        val selection = result.selection
        if (selection == null) {
            setStatus(result.problem
                ?: "Those numbers do not make a highlight.")
            return
        }
        gridSelection = selection
        gridSelectMode = false
        gridPasteTapMode = false
        refreshContent()
        // Bring the start of the highlight on screen.
        stepGridView?.post {
            val view = stepGridView ?: return@post
            val cell = dp(60)
            view.requestRectangleOnScreen(
                android.graphics.Rect(
                    selection.firstStep * cell,
                    dp(44) + selection.firstRow * cell,
                    (selection.firstStep + 1) * cell,
                    dp(44) + (selection.firstRow + 1) * cell
                ), false
            )
        }
        setStatus(
            gridSelectionStatus(selection) +
                (result.note?.let { " $it" } ?: "") +
                " Select blocks is OFF, so you can scroll the " +
                "screen freely — the highlight stays."
        )
    }

    /** Big Select blocks / Copy / Paste / Cut / Duplicate / Done. */
    private fun gridSelectBarViews(): List<View> {
        val selectButton = btn(
            if (gridSelectMode) "▦ Select blocks: ON — drag to highlight"
            else "▦ Select blocks: OFF — drag scrolls screen", 17f
        ) {
            gridSelectMode = !gridSelectMode
            gridPasteTapMode = false
            if (gridSelectMode) gridDragMode = false
            refreshContent()
            setStatus(
                if (gridSelectMode) {
                    "Select blocks is ON. Drag one finger over the " +
                        "squares you want. Hold your finger near an " +
                        "edge of the screen and the grid scrolls " +
                        "that way while the highlight keeps growing " +
                        "— capture as much as you want. Two fingers " +
                        "move the screen without changing the " +
                        "highlight. Then tap Copy."
                } else {
                    "Select blocks is OFF. One finger drags the " +
                        "screen and tapping squares works as normal. " +
                        "Your highlight stays."
                }
            )
        }
        setButtonActive(selectButton, gridSelectMode)
        val copyButton = btn("⧉ Copy", 17f) { copyGridSelection() }
        val pasteButton = btn(
            if (gridPasteTapMode) "⎘ Paste: tap a square (again = playhead)"
            else "⎘ Paste", 17f
        ) { pasteGridButton() }
        setButtonActive(pasteButton, gridPasteTapMode)
        val cutButton = btn("✂ Cut", 17f) { cutGridSelection() }
        val duplicateButton = btn("⧉⧉ Duplicate", 17f) {
            duplicateGridSelection()
        }
        val deleteButton = btn("🗑 Delete", 17f) { deleteGridSelection() }
        styleButton(deleteButton, DarkColors.RED_DARK, DarkColors.RED)
        val undoButton = btn("↩ Undo", 17f) { undoEdit() }
        val doneButton = btn("✓ Done", 17f) {
            gridSelectMode = false
            gridPasteTapMode = false
            gridDragMode = false
            gridSelection = null
            refreshContent()
            setStatus("Done highlighting. Your copy is kept — Paste still works.")
        }
        return listOf(
            label("Highlight, copy and paste grid stuff", 18f, bold = true),
            hint(
                "Highlight squares three ways: turn Select blocks ON " +
                    "and drag one finger (hold near a screen edge and " +
                    "the grid scrolls with you, highlight growing); " +
                    "move the screen any time with two fingers, " +
                    "highlight untouched; or type numbers below — no " +
                    "dragging needed. Select blocks OFF = one finger " +
                    "scrolls the screen and taps edit as normal. Then " +
                    "Copy and Paste somewhere else. Music notes paste " +
                    "on music rows, vocal blocks on vocal rows."
            ),
            weightedButtonRow(
                64,
                btn(
                    if (gridDragMode) "✋ Drag blocks: ON — slide blocks"
                    else "✋ Drag blocks", 17f
                ) {
                    gridDragMode = !gridDragMode
                    if (gridDragMode) {
                        gridSelectMode = false
                        gridPasteTapMode = false
                    }
                    refreshContent()
                    setStatus(
                        if (gridDragMode) {
                            "Drag is ON. Touch a vocal block, a music " +
                                "note, or highlighted squares and slide " +
                                "it to a new square or row. Let go to " +
                                "drop. Undo puts it back."
                        } else {
                            "Drag is off. Tapping and scrolling work " +
                                "as normal. Holding a vocal block " +
                                "still drags it."
                        }
                    )
                }.also { setButtonActive(it, gridDragMode) } to 1.4f,
                btn(
                    if (gridDragCopy) "⧉ Copy while dragging: ON"
                    else "⧉ Copy while dragging: Off", 17f
                ) {
                    gridDragCopy = !gridDragCopy
                    refreshContent()
                    setStatus(
                        if (gridDragCopy) {
                            "Copy while dragging is ON: dropping " +
                                "leaves a duplicate and keeps the original."
                        } else {
                            "Copy while dragging is off: dropping " +
                                "moves the block."
                        }
                    )
                }.also { setButtonActive(it, gridDragCopy) } to 1.4f
            ),
            weightedButtonRow(
                64, selectButton to 1.6f, copyButton to 1f, pasteButton to 1.4f
            ),
            weightedButtonRow(
                64, cutButton to 1f, duplicateButton to 1.3f,
                deleteButton to 1f, undoButton to 1f, doneButton to 1f
            ),
            label("Select by numbers — no dragging needed", 18f, bold = true),
            hint(
                "Type the start and end square numbers (the numbers " +
                    "at the top of the grid), or whole bars (bar 1 = " +
                    "squares 1 to ${project.stepsPerBar.coerceIn(4, 32)}). " +
                    "First/last row: 1 is the top row, blank means " +
                    "all rows. Then tap Select. Copy, Cut, Paste, " +
                    "Duplicate and Delete work on it just like a " +
                    "dragged highlight."
            ),
            weightedButtonRow(
                64,
                manualNumberInput("First row", manualFirstRow) {
                    manualFirstRow = it
                } to 1f,
                manualNumberInput("Last row", manualLastRow) {
                    manualLastRow = it
                } to 1f,
                btn("All rows", 17f) {
                    manualFirstRow = ""
                    manualLastRow = ""
                    refreshContent()
                    setStatus(
                        "All rows: the next Select by numbers " +
                            "highlights every row, music and vocals.")
                } to 1f
            ),
            weightedButtonRow(
                64,
                manualNumberInput("Start square", manualStartSquare) {
                    manualStartSquare = it
                } to 1f,
                manualNumberInput("End square", manualEndSquare) {
                    manualEndSquare = it
                } to 1f,
                btn("▦ Select these squares", 17f) {
                    applyManualSelection(byBars = false)
                } to 1.4f
            ),
            weightedButtonRow(
                64,
                manualNumberInput("Start bar", manualStartBar) {
                    manualStartBar = it
                } to 1f,
                manualNumberInput("End bar", manualEndBar) {
                    manualEndBar = it
                } to 1f,
                btn("▦ Select these bars", 17f) {
                    applyManualSelection(byBars = true)
                } to 1.4f
            )
        )
    }

    private fun copyGridSelection() {
        val selection = gridSelection
        if (selection == null) {
            setStatus("Highlight some squares first: turn Select blocks ON and drag, " +
                "or type numbers under Select by numbers.")
            return
        }
        val clipboard = GridClipboard.copy(project, pattern, selection)
        if (clipboard.isEmpty) {
            setStatus("Those squares are empty, so there is nothing to copy.")
            return
        }
        gridClipboard = clipboard
        gridSelectMode = false
        refreshContent()
        setStatus(
            "Copied ${clipboard.describe()}. Tap Paste, then tap the " +
                "square where it should go. You can paste again and again."
        )
    }

    private fun cutGridSelection() {
        val selection = gridSelection
        if (selection == null) {
            setStatus("Highlight some squares first: turn Select blocks ON and drag, " +
                "or type numbers under Select by numbers.")
            return
        }
        val peek = GridClipboard.copy(project, pattern, selection)
        if (peek.isEmpty) {
            setStatus("Those squares are empty, so there is nothing to cut.")
            return
        }
        pushGridUndoSnapshot()
        gridClipboard = GridClipboard.cut(project, pattern, selection)
        gridSelectMode = false
        finishGridOp(
            "Cut ${peek.describe()}. Tap Paste to put it somewhere " +
                "else, or Undo to put it back."
        )
    }

    private fun deleteGridSelection() {
        val selection = gridSelection
        if (selection == null) {
            setStatus("Highlight some squares first: turn Select blocks ON and drag, " +
                "or type numbers under Select by numbers.")
            return
        }
        val peek = GridClipboard.copy(project, pattern, selection)
        if (peek.isEmpty) {
            setStatus("Those squares are already empty.")
            return
        }
        showConfirm(
            "Delete highlighted squares?",
            "Delete ${peek.describe()} from the highlighted squares? " +
                "Undo can put it back.",
            "Yes, delete"
        ) {
            pushGridUndoSnapshot()
            GridClipboard.delete(project, pattern, selection)
            gridSelectMode = false
            gridSelection = null
            finishGridOp("Deleted ${peek.describe()}. Undo puts it back.")
        }
    }

    private fun duplicateGridSelection() {
        val selection = gridSelection
        if (selection == null) {
            setStatus("Highlight some squares first: turn Select blocks ON and drag, " +
                "or type numbers under Select by numbers.")
            return
        }
        pushGridUndoSnapshot()
        val result = GridClipboard.duplicate(project, pattern, selection)
        if (result.problem != null) {
            setStatus(result.problem)
            return
        }
        gridSelectMode = false
        finishGridOp(
            "Duplicated right after itself: ${result.notes} " +
                "${if (result.notes == 1) "note" else "notes"} and " +
                "${result.blocks} vocal " +
                "${if (result.blocks == 1) "block" else "blocks"}. " +
                "Undo puts it back."
        )
    }

    private fun pasteGridButton() {
        val clipboard = gridClipboard
        if (clipboard == null || clipboard.isEmpty) {
            setStatus("Nothing copied yet. Highlight squares (Select blocks ON and " +
                "drag, or Select by numbers), then tap Copy.")
            return
        }
        if (!gridPasteTapMode) {
            gridPasteTapMode = true
            gridSelectMode = false
            refreshContent()
            setStatus(
                "Tap the square where the copy should go — its top-left " +
                    "corner lands there. Or tap Paste again to paste at " +
                    "the playhead."
            )
            return
        }
        // Second tap: paste at the playhead, on the highlighted row
        // (or the chosen music row when nothing is highlighted).
        val destRow = gridSelection?.firstRow ?: selectedChannelIndex
        val destStep = floor(player.currentStep).toInt().coerceAtLeast(0)
        pasteGridClipboardAt(destRow, destStep)
    }

    private fun pasteGridClipboardAt(row: Int, step: Int) {
        val clipboard = gridClipboard ?: return
        pushGridUndoSnapshot()
        val result = GridClipboard.paste(project, pattern, clipboard, row, step)
        if (result.problem != null) {
            setStatus(result.problem)
            return
        }
        gridPasteTapMode = false
        gridSelection = GridSelection(
            row, row + clipboard.rowCount - 1,
            step, step + clipboard.stepCount - 1
        )
        finishGridOp(
            "Pasted ${result.notes} " +
                "${if (result.notes == 1) "note" else "notes"} and " +
                "${result.blocks} vocal " +
                "${if (result.blocks == 1) "block" else "blocks"} at " +
                "step ${step + 1}. Tap Paste to paste it again, or Undo."
        )
    }

    /** ✕ Remove on a vocal row: asks first, blocks go too. */
    private fun confirmRemoveVocalRow(track: VocalTrack) {
        if (project.vocalTracks.size <= 1) {
            setStatus(
                "This is the only vocal row left, so it stays. " +
                    "Add another vocal row first if you want to remove this one."
            )
            return
        }
        val blocks = VocalGridRows.blocksOnRow(project, track.id).size
        val left = project.vocalTracks.size - 1
        showConfirm(
            "Remove vocal row?",
            "Remove \"${track.name}\" and its $blocks vocal " +
                "${if (blocks == 1) "block" else "blocks"} from the grid? " +
                "The recordings stay safe in My Vocals. You have " +
                "${project.vocalTracks.size} vocal rows now; $left will " +
                "be left. Undo can put the row back.",
            "Yes, remove row"
        ) {
            pushGridUndoSnapshot()
            val removed = VocalGridRows.removeVocalRow(project, track.id)
            if (removed < 0) {
                setStatus("That vocal row could not be removed.")
                return@showConfirm
            }
            if (selectedVocalTrackId == track.id) {
                selectVocalTrack(project.vocalTracks.first(), announce = false)
            }
            if (selectedVocalBlock?.trackId == track.id) {
                selectedVocalBlock = null
            }
            finishGridOp(
                "\"${track.name}\" removed with its $removed " +
                    "${if (removed == 1) "block" else "blocks"}. " +
                    "$left vocal ${if (left == 1) "row" else "rows"} left. " +
                    "Undo puts it back."
            )
        }
    }

    /**
     * THE full vocal panel, on the Grid (v2.3.6, Bunny Dec 17):
     * selecting a vocal row (its name or Adjust button) or a vocal
     * block opens the SAME vocal adjustments as the Vocals page —
     * all 48 presets + My presets, pitch/tone, every macro,
     * distortion, reverb/delay/EQ, the whole Vocal Rack inline,
     * volume/pan/mute/solo, timing/speed, Save Vocals This Way,
     * Save My Version and My Vocals — for THIS vocal row. The
     * boxes shape the whole row (every block on it), plainly;
     * other vocal rows keep their own sound. The Vocals page
     * shows the same row and the same boxes, synced both ways.
     *
     * Every adjustment applies IMMEDIATELY and is heard live with
     * the music while it plays: the engine reads the row's
     * settings every audio block. No apply button, no restarting
     * playback. (Timing/speed/latency land on the next vocal
     * block that starts, still with no restart.) The grouped
     * record/play deck and ■ Stop Vocals stay fixed at the top,
     * reachable while adjusting. Closing returns to the grid
     * exactly where she was: scroll and selection stay put, the
     * pattern only ever changes by hand, and everything autosaves.
     */
    private fun showVocalRowAdjust(
        track: VocalTrack, clip: VocalClip? = null
    ) {
        selectVocalTrack(track, announce = false)
        if (clip != null) selectedVocalBlock = clip
        // Save Vocals This Way / My Vocals / preview act on this
        // row's recording: the tapped block, else its first block.
        val rowBlock = clip ?: VocalGridRows.blocksOnRow(project, track.id)
            .firstOrNull()
        if (rowBlock != null) lastVocalFile = rowBlock.fileName
        captureVoiceUndo()
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label(
            "🎤 Voice adjustments — \"${track.name}\"", 20f, bold = true))
        column.addView(hint(
            "The full Vocals-page panel, right here on the grid, for " +
                "this vocal row. Every change applies immediately and " +
                "is heard live with the music while it plays — no " +
                "apply button, no restarting playback. These boxes " +
                "shape every block on \"${track.name}\"; other vocal " +
                "rows keep their own sound. The Vocals page shows " +
                "this same row, synced both ways."
        ))
        // Grouped record/play deck, fixed at the top so it is
        // reachable while adjusting, plus ■ Stop Vocals.
        val deck = LinearLayout(this)
        deck.orientation = LinearLayout.VERTICAL
        deck.addView(weightedButtonRow(
            60,
            btn("▶ Play This Row + Grid Music", 16f) {
                togglePlayVocalsOnGrid(track)
            } to 1.3f,
            registerVocalButton(
                "both",
                btn("▶ Play Both", 16f) {
                    playMusicVocals(true, true, vocalStartBar)
                }
            ) to 1f
        ))
        val recordOverButton = btn(
            when {
                recording -> "■ Stop — Keep This Take"
                vocalCountInPending -> "Count-in… tap to cancel"
                else -> "● Record Over Music"
            }, 16f
        ) {
            dialog.dismiss()
            showRecordVocalOverMusic()
        }
        styleButton(recordOverButton, DarkColors.RED_DARK, DarkColors.RED)
        val recordAloneButton = btn(
            when {
                recording -> "■ Stop — Keep This Take"
                vocalCountInPending -> "Count-in… tap to cancel"
                else -> "● Record Vocals Alone"
            }, 16f
        ) {
            dialog.dismiss()
            showRecordVocalsAlone()
        }
        styleButton(recordAloneButton, DarkColors.RED_DARK, DarkColors.RED)
        deck.addView(weightedButtonRow(
            60, recordOverButton to 1f, recordAloneButton to 1f))
        deck.addView(weightedButtonRow(64, stopVocalsButton() to 1f))
        // Parity with the paid studio panel (Bunny Dec 17: everything
        // non-assistant goes in all of them): Just Vocals / Just
        // Music, Play Vocals + Pattern (all rows), the labelled
        // both-stop, music/vocals mute+solo, count-in/metronome
        // toggles, row chooser / new row / Sync, Record Whole Mix.
        deck.addView(weightedButtonRow(
            56,
            registerVocalButton(
                "justVocals",
                btn("▶ Just Vocals", 16f) {
                    playMusicVocals(false, true, vocalStartBar)
                }
            ) to 1f,
            registerVocalButton(
                "justMusic",
                btn("▶ Just Music", 16f) {
                    playMusicVocals(true, false, vocalStartBar)
                }
            ) to 1f,
            btn("▶ Play Vocals + Pattern", 16f) {
                togglePlayVocalsOnGrid(null)
            } to 1.3f
        ))
        deck.addView(weightedButtonRow(
            56,
            btn("■ Stop Vocals + Music", 16f) {
                if (recording || vocalCountInPending) {
                    setStatus(
                        "Recording — I will not stop the music under " +
                            "your take. Tap Stop first to keep it."
                    )
                } else {
                    stopPreview()
                    player.stopTransport()
                    auditionKey = null
                    updateTransport()
                    setStatus("Vocals and music stopped. Your pattern " +
                        "and song did not change.")
                }
            } to 1f,
            mixRecordButtonView() to 1.2f
        ))
        val (panelMusicMute, panelMusicSolo) = muteSoloButtons(
            { project.musicMute }, { project.musicMute = it },
            { project.musicSolo }, { project.musicSolo = it },
            "Music track"
        )
        val (panelVocalMute, panelVocalSolo) = muteSoloButtons(
            { project.vocalMute }, { project.vocalMute = it },
            { project.vocalSolo }, { project.vocalSolo = it },
            "Vocals"
        )
        deck.addView(weightedButtonRow(
            52,
            label("🎵 Music", 16f, bold = true) to 0.8f,
            panelMusicMute to 1f, panelMusicSolo to 1f,
            label("🎤 Vocals", 16f, bold = true) to 0.8f,
            panelVocalMute to 1f, panelVocalSolo to 1f
        ))
        deck.addView(weightedButtonRow(
            52,
            vocalAloneCountInButton() to 1.2f,
            vocalAloneMetronomeButton() to 1.2f,
            countInButton() to 0.9f
        ))
        deck.addView(weightedButtonRow(
            52,
            btn("Vocal row: \"${track.name}\" ▾", 16f) {
                val rows = VocalGridRows.ensureDefaultRows(project)
                showChoice(
                    "Adjust which vocal row?",
                    rows.map {
                        (if (it.id == track.id) "▶ " else "") + it.name
                    }
                ) { index ->
                    dialog.dismiss()
                    showVocalRowAdjust(rows[index])
                }
            } to 1.4f,
            btn("＋ New Vocal Row", 16f) {
                pushGridUndoSnapshot()
                val newRow = VocalGridRows.addVocalRow(project)
                dialog.dismiss()
                finishGridOp(
                    "\"${newRow.name}\" added under the other vocal " +
                        "rows. Undo puts it back."
                )
                showVocalRowAdjust(newRow)
            } to 1f,
            btn("Sync / Align All", 16f) {
                val count = TrackMix.alignAll(project)
                scheduleAutosave()
                setStatus(
                    "Synced: music and $count vocal " +
                        "${if (count == 1) "row" else "rows"} aligned " +
                        "exactly to the bar (timing nudges back to 0)."
                )
            } to 1f
        ))
        column.addView(deck)

        val sliders = LinearLayout(this)
        sliders.orientation = LinearLayout.VERTICAL

        if (clip != null) {
            sliders.addView(label(
                "Block: ${clip.fileName.removeSuffix(".wav")}", 18f,
                bold = true))
            sliders.addView(hint(
                "You tapped this block. The voice boxes below shape " +
                    "its whole row (\"${track.name}\"), so every block " +
                    "on the row sounds the same way. Move, copy, " +
                    "split, trim and remove for this one block are " +
                    "in Block tools."
            ))
            sliders.addView(btn(
                "Block tools: move / copy / split / trim / remove ▾", 17f
            ) {
                dialog.dismiss()
                showVocalBlockMenu(clip)
            })
        }
        // Voice clip editing (3.26), same controls as Vocals tab.
        for (view in vocalClipEditViews(clip) {
            dialog.dismiss(); showVocalRowAdjust(track, selectedVocalBlock)
        }) sliders.addView(view)

        // ---- Presets: all 36 + My presets, same as Vocals page ----
        sliders.addView(label("Voice preset", 18f, bold = true))
        val presetDisplayName = currentUserPresetName
            ?: Names.vocalPreset(track.preset)
        sliders.addView(btn(
            "\"${track.name}\" effects: $presetDisplayName ▾", 18f
        ) {
            captureVoiceUndo()
            showVocalPresetChoice { preset, params, userName ->
                vocalPreset = preset
                vocalParams = params.copy()
                currentUserPresetName = userName
                applyVocalTweaksToClip()
                savePreferences()
                dialog.dismiss()
                showVocalRowAdjust(track, clip)
                setStatus(
                    "\"${track.name}\" now sounds like " +
                        "${userName ?: Names.vocalPreset(preset)} — " +
                        "heard right away if it is playing."
                )
            }
        })
        sliders.addView(hint(Names.vocalPresetDescription(track.preset)))
        sliders.addView(vocalMusicMatchButton {
            dialog.dismiss()
            showVocalRowAdjust(track, clip)
        })
        sliders.addView(voicePitcherButton())
        sliders.addView(row(
            btn("Save My Version", 17f) { saveMyVocalVersion() },
            btn("Reset Voice To Preset", 17f) {
                resetVoiceToPreset()
                dialog.dismiss()
                showVocalRowAdjust(track, clip)
            }
        ))
        sliders.addView(btn("Undo Voice Changes", 17f) {
            undoVoiceChanges()
            dialog.dismiss()
            showVocalRowAdjust(track, clip)
        })
        val userPresetsNow = try {
            EngineBridge.userPresets(project)
        } catch (e: Exception) {
            emptyList()
        }
        if (userPresetsNow.isNotEmpty()) {
            sliders.addView(btn("Delete a Saved Voice Preset ▾", 17f) {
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
                    dialog.dismiss()
                    showVocalRowAdjust(track, clip)
                    setStatus("Your voice preset \"$name\" deleted. Saved ✓")
                }
            })
        }
        sliders.addView(row(
            btn("Loop Preview: ${if (vocalLoopPreview) "On" else "Off"}", 16f) { button ->
                vocalLoopPreview = !vocalLoopPreview
                (button as? Button)?.text =
                    "Loop Preview: ${if (vocalLoopPreview) "On" else "Off"}"
            },
            btn("Hear Original: ${if (vocalBypass) "On" else "Off"}", 16f) { button ->
                vocalBypass = !vocalBypass
                (button as? Button)?.text =
                    "Hear Original: ${if (vocalBypass) "On" else "Off"}"
                setStatus(
                    if (vocalBypass) {
                        "Hearing your original recording, no effect."
                    } else {
                        "Hearing the effect again."
                    }
                )
            }
        ))
        sliders.addView(registerVocalButton(
            "preview",
            btn("▶ Play Vocal With Effect (loops)", 17f) {
                if (previewPlaying) {
                    stopAllVocalPlayback()
                } else {
                    val fileName = lastVocalFile
                    if (fileName == null) {
                        setStatus(
                            "Record your voice first (● Record buttons " +
                                "at the top), then you can hear it with " +
                                "the effect."
                        )
                    } else {
                        playVocalWithChain(
                            fileName, { vocalPreset }, { vocalParams }
                        )
                    }
                }
            }
        ))

        // ---- This row: mute/solo, volume, pan, timing, speed ----
        sliders.addView(label(
            "\"${track.name}\" — its own volume, pan, timing, speed",
            18f, bold = true))
        val (muteButton, soloButton) = muteSoloButtons(
            { track.mute }, { track.mute = it },
            { track.solo }, { track.solo = it },
            "\"${track.name}\""
        )
        sliders.addView(row(muteButton, soloButton))
        sliders.addView(sliderRow(
            "Volume", (track.volume * 100).roundToInt(), { "$it%" }
        ) {
            track.volume = it / 100f
            scheduleAutosave()
        })
        sliders.addView(sliderRow(
            "Pan", ((track.pan + 1f) * 50f).roundToInt(),
            { percent ->
                when {
                    percent < 45 -> "Left ${50 - percent}"
                    percent > 55 -> "Right ${percent - 50}"
                    else -> "Centre"
                }
            }
        ) { percent ->
            track.pan = (percent / 50f - 1f).coerceIn(-1f, 1f)
            scheduleAutosave()
        })
        val timingLabel = label(
            "Timing offset: ${track.offsetMs.roundToInt()} ms " +
                "(+ later, − earlier) · Speed: " +
                "${(track.speed * 100).roundToInt()}% (pitch kept)",
            16f, bold = true
        )
        sliders.addView(timingLabel)
        fun refreshTimingLabel() {
            timingLabel.text =
                "Timing offset: ${track.offsetMs.roundToInt()} ms " +
                    "(+ later, − earlier) · Speed: " +
                    "${(track.speed * 100).roundToInt()}% (pitch kept)"
        }
        sliders.addView(weightedButtonRow(
            52,
            btn("−1 beat", 16f) {
                track.offsetMs -= TrackMix.beatMs(project.bpm)
                scheduleAutosave(); refreshTimingLabel()
            } to 1f,
            btn("−10 ms", 16f) {
                track.offsetMs -= 10.0
                scheduleAutosave(); refreshTimingLabel()
            } to 1f,
            btn("+10 ms", 16f) {
                track.offsetMs += 10.0
                scheduleAutosave(); refreshTimingLabel()
            } to 1f,
            btn("+1 beat", 16f) {
                track.offsetMs += TrackMix.beatMs(project.bpm)
                scheduleAutosave(); refreshTimingLabel()
            } to 1f,
            btn("Align", 16f) {
                track.offsetMs = 0.0
                scheduleAutosave(); refreshTimingLabel()
                setStatus("\"${track.name}\" aligned to the bar.")
            } to 0.9f
        ))
        sliders.addView(sliderRow(
            "Speed % (50 slow — 100 normal — 150 fast)",
            ((track.speed * 100) - 50).roundToInt().coerceIn(0, 100),
            { percent -> "${percent + 50}%" }
        ) { percent ->
            track.speed = ((percent + 50) / 100.0).coerceIn(0.5, 1.5)
            scheduleAutosave()
            refreshTimingLabel()
        })
        sliders.addView(hint(
            "Volume, pan, mute/solo and every voice box are heard " +
                "immediately while it plays. Timing, speed and " +
                "latency land on the next vocal block that starts " +
                "(the next loop round) — playback never has to " +
                "restart. Speed keeps the pitch the same; far from " +
                "100% can sound grainy — that is honest, not a bug."
        ))
        sliders.addView(row(
            btn("✏ Rename This Vocal Row", 16f) {
                dialog.dismiss()
                renameVocalTrack(track)
            },
            btn("⧉ Duplicate Row", 16f) {
                pushGridUndoSnapshot()
                val copy = VocalGridRows.duplicateVocalRow(
                    project, track.id, copyBlocks = true)
                if (copy != null) {
                    selectVocalTrack(copy, announce = false)
                    dialog.dismiss()
                    finishGridOp(
                        "\"${track.name}\" duplicated as \"${copy.name}\" " +
                            "with its blocks and voice boxes. Undo " +
                            "puts it back."
                    )
                }
            }
        ))
        sliders.addView(btn("✕ Remove This Vocal Row", 16f) {
            dialog.dismiss()
            confirmRemoveVocalRow(track)
        })

        // ---- Effect layers: stack changes on top (3.22) ----
        for (view in vocalStackViews(track) {
            dialog.dismiss(); showVocalRowAdjust(track, clip)
        }) sliders.addView(view)

        // ---- Shape the voice: pitch/tone + every macro ----
        sliders.addView(label("Shape the voice", 18f, bold = true))
        for (view in pitchToneSliderViews()) sliders.addView(view)
        for (view in vocalMacroViews(includeDistortion = true)) {
            sliders.addView(view)
        }

        // ---- The whole Vocal Rack, inline (same boxes) ----
        sliders.addView(label(
            "Vocal Rack — pitch correction, cleanup, EQ, all effects",
            18f, bold = true))
        sliders.addView(hint(
            "Every box from the Vocals page, right here. Move any " +
                "of them while the music and vocals play — each " +
                "change is heard right away."
        ))
        for (view in vocalRackControlViews()) sliders.addView(view)

        // ---- Takes on this row: comp and layer (parity) ----
        sliders.addView(label(
            "Takes on \"${track.name}\" — comp and layer",
            18f, bold = true))
        val rowTakes = TrackMix.takesOn(project, track.id)
        if (rowTakes.isEmpty()) {
            sliders.addView(hint(
                "No takes on this row yet. Record one with the " +
                    "● Record buttons at the top, or load one below."
            ))
        }
        for (take in rowTakes) {
            sliders.addView(label(
                "${take.fileName.removeSuffix(".wav")} · bar " +
                    "${take.startBar + 1}" + when {
                        take.mute -> " · MUTED (comped out)"
                        take.solo -> " · SOLO"
                        else -> ""
                    }, 16f))
            val (takeMute, takeSolo) = muteSoloButtons(
                { take.mute }, { take.mute = it },
                { take.solo }, { take.solo = it },
                "This take"
            )
            sliders.addView(weightedButtonRow(
                52,
                registerVocalButton(
                    "clip:${take.fileName}",
                    btn("▶ Play", 16f) {
                        if (previewPlaying &&
                            previewFileName == take.fileName
                        ) {
                            stopAllVocalPlayback()
                        } else {
                            captureVoiceUndo()
                            lastVocalFile = take.fileName
                            selectVocalTrack(track, announce = false)
                            playVocalWithChain(
                                take.fileName,
                                { vocalPreset }, { vocalParams }
                            )
                        }
                    }
                ) to 1f,
                btn("Use This Take", 16f) {
                    val muted = TrackMix.useThisTake(project, take)
                    scheduleAutosave()
                    dialog.dismiss()
                    showVocalRowAdjust(track, clip)
                    setStatus(
                        "Using this take on \"${track.name}\". $muted " +
                            "other ${if (muted == 1) "take" else "takes"} " +
                            "muted, kept safe. Hear All Takes brings " +
                            "them back."
                    )
                } to 1.2f,
                takeMute to 0.9f, takeSolo to 0.9f
            ))
            sliders.addView(weightedButtonRow(
                52,
                btn("✏ Rename", 16f) {
                    dialog.dismiss()
                    renameLibraryVocal(take.fileName)
                } to 1f,
                btn("Move ▾", 16f) {
                    showChoice(
                        "Move this take to which bar?",
                        (1..SONG_BARS).map { "Bar $it" }
                    ) { index ->
                        take.startBar = index
                        scheduleAutosave()
                        dialog.dismiss()
                        showVocalRowAdjust(track, clip)
                        setStatus("Take moved to bar ${index + 1}.")
                    }
                } to 1f,
                btn("Row ▾", 16f) {
                    val rows = VocalGridRows.ensureDefaultRows(project)
                    showChoice(
                        "Move this take to which vocal row?",
                        rows.map {
                            (if (it.id == take.trackId) "▶ " else "") +
                                it.name
                        }
                    ) { index ->
                        VocalGridRows.moveBlock(
                            project, take, rows[index].id,
                            VocalGridRows.blockStartStep(project, take)
                        )
                        scheduleAutosave()
                        dialog.dismiss()
                        showVocalRowAdjust(rows[index])
                        setStatus(
                            "Take moved to \"${rows[index].name}\" " +
                                "and sounds like that row now."
                        )
                    }
                } to 1f,
                btn("Delete", 16f) {
                    showConfirm(
                        "Delete take from song?",
                        "Take \"${take.fileName}\" out of the song? " +
                            "The recording stays in My Vocals.",
                        "Yes, take it out"
                    ) {
                        project.vocalClips.remove(take)
                        player.refreshVocals(vocalAudio)
                        scheduleAutosave()
                        dialog.dismiss()
                        showVocalRowAdjust(track)
                        setStatus("Take taken out of the song.")
                    }
                } to 1f
            ))
            sliders.addView(sliderRow(
                "Take volume", (take.volume * 100).roundToInt(),
                { "$it%" }
            ) {
                take.volume = it / 100f
                scheduleAutosave()
            })
        }
        if (rowTakes.size > 1) {
            sliders.addView(btn(
                "Hear All Takes On \"${track.name}\" Again", 16f
            ) {
                val count = TrackMix.layerAllTakes(project, track.id)
                scheduleAutosave()
                dialog.dismiss()
                showVocalRowAdjust(track, clip)
                setStatus(
                    "All $count takes on \"${track.name}\" layered " +
                        "together again — every take sounds."
                )
            })
        }

        // ---- Load / place a vocal (parity) ----
        sliders.addView(label("Load and place a vocal", 18f, bold = true))
        sliders.addView(weightedButtonRow(
            56,
            btn("Load a Voice / Audio File ▾", 16f) {
                dialog.dismiss()
                pickImportFile(ImportPurpose.VOCAL_AUDIO)
            } to 1.3f,
            btn("Starts at bar ${vocalStartBar + 1} ▾", 16f) { button ->
                showChoice(
                    "At which bar does the vocal start in the song?",
                    (1..SONG_BARS).map { "Bar $it" }
                ) { index ->
                    vocalStartBar = index
                    savePreferences()
                    (button as? Button)?.text =
                        "Starts at bar ${index + 1} ▾"
                    setStatus(
                        "Vocals start at bar ${index + 1} on " +
                            "\"${track.name}\"."
                    )
                }
            } to 1f,
            btn("Add Vocal to Song", 16f) {
                addVocalToSong()
            } to 1f
        ))
        sliders.addView(hint(
            "Load a Voice File lands on \"${track.name}\" at the " +
                "starts-at bar with its saved adjustments. Add Vocal " +
                "to Song puts the last recording there. New takes " +
                "land on this row by themselves."
        ))

        // ---- Keep it: Save Vocals This Way + My Vocals ----
        sliders.addView(label("Keep this sound", 18f, bold = true))
        sliders.addView(btn("Save Vocals This Way ▾", 18f) {
            showSaveVocalsThisWay()
        })
        sliders.addView(btn("My Vocals ▾", 18f) {
            dialog.dismiss()
            showMyVocals()
        })
        sliders.addView(hint(
            "Save Vocals This Way: bake the adjusted vocal as a new " +
                "clip (original kept), save a named preset, or " +
                "export the adjusted vocal WAV — for this row's " +
                "recording. My Vocals loads a saved vocal onto " +
                "\"${track.name}\" with its adjustments, right here " +
                "on the grid."
        ))

        val slidersScroll = ScrollView(this)
        preserveScroll(slidersScroll, "dialog:vocalRowAdjust:${track.id}")
        slidersScroll.addView(sliders)
        column.addView(
            slidersScroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val closeButton = btn("Close — back to the grid", 18f) {
            dialog.dismiss()
            savePreferences()
            scheduleAutosave()
            refreshContent()
        }
        column.addView(
            closeButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60))
        )
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    // ---- Voice clip editing (3.26) ----
    // Cut a clip, trim it, copy just a part, paste it pushing
    // later clips / over a part / layered over, take a part out,
    // and give one small part its own effects. Same big plain
    // controls in the Vocals tab and the grid vocal panel.
    // Non-destructive: the recording file is never changed and
    // Undo (snapshot before every edit) puts everything back.

    private fun clipEditAudioSeconds(clip: VocalClip): Double =
        (vocalAudio[clip.fileName]?.size ?: 0).toDouble() /
            AudioPlayer.SAMPLE_RATE

    /** Run one clip edit with Undo snapshot; no partial edits. */
    private fun runClipEdit(
        reopen: () -> Unit,
        op: () -> VocalClipEdit.Result,
        doneWords: (VocalClipEdit.Result) -> String
    ) {
        val before = undoStack.size
        pushGridUndoSnapshot()
        val result = op()
        if (!result.ok) {
            if (undoStack.size > before) undoStack.removeAt(undoStack.lastIndex)
            setStatus(result.problem ?: "That did not work. Nothing was changed.")
            return
        }
        result.clip?.let { selectedVocalBlock = it }
        finishGridOp(doneWords(result) + " Undo puts it back.")
        reopen()
    }

    private fun vocalClipEditViews(
        clipIn: VocalClip?, reopen: () -> Unit
    ): List<View> {
        val views = mutableListOf<View>()
        views.add(label(
            "✂ Voice Clip Editing — cut, copy a part, paste, take out",
            19f, bold = true))
        val clip = clipIn?.takeIf { it in project.vocalClips }
            ?: selectedVocalBlock?.takeIf { it in project.vocalClips }
            ?: VocalGridRows.blocksOnRow(project, selectedVocalTrack().id)
                .firstOrNull()
            ?: project.vocalClips.firstOrNull()
        if (clip == null) {
            views.add(hint(
                "Record or load a voice first. Then here you can cut " +
                    "it into clips, copy just a certain part, paste " +
                    "that part somewhere else, take a part out, drop " +
                    "a part over another part, and change the effects " +
                    "on just one small part. Your recording itself " +
                    "is never changed."))
            return views
        }
        selectedVocalBlock = clip
        val track = project.vocalTracks.firstOrNull { it.id == clip.trackId }
        val audioSec = clipEditAudioSeconds(clip)
        val dur = VocalClipEdit.durationSteps(project, clip, audioSec)
        val start = VocalClipEdit.startStep(project, clip)
        val spb = project.stepsPerBar.coerceIn(4, 32)
        views.add(hint(
            "Clip: \"${clip.fileName.removeSuffix(".wav")}\" on " +
                "\"${track?.name ?: "Vocals"}\", bar " +
                "${floor(start / spb).toInt() + 1}, song square " +
                "${start.roundToInt() + 1}, ${dur.roundToInt()} squares " +
                "long" +
                (if (clip.ownEffects) ", with its OWN effects" else "") +
                ". Pick a part with the two numbers (squares inside " +
                "this clip, 1 = its first square), then tap what to " +
                "do with that part. Nothing here changes your " +
                "recording file."))
        views.add(btn("Choose a different voice clip ▾", 17f) {
            val clips = project.vocalClips.sortedWith(
                compareBy({ it.trackId },
                    { VocalClipEdit.startStep(project, it) }))
            showChoice(
                "Edit which voice clip?",
                clips.map { c ->
                    val t = project.vocalTracks
                        .firstOrNull { it.id == c.trackId }
                    "\"${c.fileName.removeSuffix(".wav")}\" — " +
                        "\"${t?.name ?: "Vocals"}\", song square " +
                        "${VocalClipEdit.startStep(project, c).roundToInt() + 1}" +
                        if (c.ownEffects) " (own effects)" else ""
                }
            ) { index ->
                selectedVocalBlock = clips[index]
                selectVocalTrack(
                    project.vocalTracks.firstOrNull {
                        it.id == clips[index].trackId
                    } ?: selectedVocalTrack(), announce = false)
                reopen()
            }
        })
        if (clipEditFromSquare.isBlank()) clipEditFromSquare = "1"
        if (clipEditToSquare.isBlank()) {
            clipEditToSquare = minOf(16, maxOf(1, dur.roundToInt())).toString()
        }
        if (clipEditPasteSquare.isBlank()) {
            clipEditPasteSquare = (start.roundToInt() + 1).toString()
        }
        views.add(weightedButtonRow(
            72,
            label("Part from square", 16f) to 1f,
            manualNumberInput("from", clipEditFromSquare) {
                clipEditFromSquare = it
            } to 0.7f,
            label("to square", 16f) to 0.8f,
            manualNumberInput("to", clipEditToSquare) {
                clipEditToSquare = it
            } to 0.7f
        ))
        fun part(): Pair<Double, Double>? {
            val from = clipEditFromSquare.toIntOrNull()
            val to = clipEditToSquare.toIntOrNull()
            if (from == null || to == null || from < 1 || to < from) {
                setStatus(
                    "Put in the part numbers first: from square " +
                        "and to square inside this clip (1 is its " +
                        "first square). Nothing was changed.")
                return null
            }
            return (from - 1).toDouble() to to.toDouble()
        }
        views.add(label("Cut this clip", 17f, bold = true))
        views.add(weightedButtonRow(
            64,
            btn("✂ Cut at part start", 16f) {
                val p = part() ?: return@btn
                runClipEdit(reopen, {
                    VocalClipEdit.splitAtStep(
                        project, clip, start + p.first, audioSec)
                }) { "Clip cut into two clips at square " +
                    "$clipEditFromSquare inside it. Same sound." }
            } to 1f,
            btn("✂ Cut at playhead", 16f) {
                if (!player.playing || !player.modeSong) {
                    setStatus(
                        "Play the song (Song mode) and tap this " +
                            "while the playhead is inside the clip — " +
                            "or use Cut at part start. " +
                            "Nothing was changed.")
                    return@btn
                }
                runClipEdit(reopen, {
                    VocalClipEdit.splitAtPlayhead(
                        project, clip, player.currentStep, audioSec)
                }) { "Clip cut at the playhead into two clips. Same sound." }
            } to 1f,
            btn("✂ Cut in middle", 16f) {
                runClipEdit(reopen, {
                    VocalClipEdit.splitAtStep(
                        project, clip, start + dur / 2.0, audioSec)
                }) { "Clip cut in the middle into two clips. Same sound." }
            } to 1f
        ))
        views.add(label("Trim this clip (adjustable, recording safe)", 17f, bold = true))
        views.add(weightedButtonRow(
            64,
            btn("Crop 1 square off start", 16f) {
                runClipEdit(reopen, {
                    VocalClipEdit.trimClipSteps(
                        project, clip, 1.0, 0.0, audioSec)
                }) { "Start cropped by 1 square. The rest stays in place." }
            } to 1f,
            btn("Put 1 square back at start", 16f) {
                runClipEdit(reopen, {
                    VocalClipEdit.trimClipSteps(
                        project, clip, -1.0, 0.0, audioSec)
                }) { "One square put back at the start." }
            } to 1f
        ))
        views.add(weightedButtonRow(
            64,
            btn("Crop 1 square off end", 16f) {
                runClipEdit(reopen, {
                    VocalClipEdit.trimClipSteps(
                        project, clip, 0.0, 1.0, audioSec)
                }) { "End cropped by 1 square." }
            } to 1f,
            btn("Put 1 square back at end", 16f) {
                runClipEdit(reopen, {
                    VocalClipEdit.trimClipSteps(
                        project, clip, 0.0, -1.0, audioSec)
                }) { "One square put back at the end." }
            } to 1f
        ))
        views.add(label("Copy just this part, then paste it", 17f, bold = true))
        val copied = copiedVoicePart
        views.add(btn(
            if (copied == null) "⧉ Copy this part"
            else "⧉ Copy this part (copied part kept: " +
                "${copied.durationSteps.roundToInt()} squares)",
            17f
        ) {
            val p = part() ?: return@btn
            val result = VocalClipEdit.copyPart(
                project, clip, p.first, p.second, audioSec)
            if (!result.ok) {
                setStatus(result.problem ?: "Nothing was copied.")
            } else {
                copiedVoicePart = result.clip
                setStatus(
                    "Copied squares $clipEditFromSquare to " +
                        "$clipEditToSquare of this clip. Now pick a " +
                        "paste square and row, then tap a Paste button.")
                reopen()
            }
        })
        views.add(weightedButtonRow(
            72,
            label("Paste at song square", 16f) to 1.2f,
            manualNumberInput("square", clipEditPasteSquare) {
                clipEditPasteSquare = it
            } to 0.8f,
            btn("Row: \"${selectedVocalTrack().name}\" ▾", 16f) {
                val rows = VocalGridRows.ensureDefaultRows(project)
                showChoice(
                    "Paste onto which vocal row?",
                    rows.map { it.name }
                ) { index ->
                    selectVocalTrack(rows[index], announce = false)
                    reopen()
                }
            } to 1.2f
        ))
        fun paste(mode: VocalClipEdit.PasteMode, newRow: Boolean, words: String) {
            val partClip = copiedVoicePart
            if (partClip == null) {
                setStatus("Copy a part first, then paste it. " +
                    "Nothing was pasted.")
                return
            }
            val square = clipEditPasteSquare.toIntOrNull()
            if (square == null || square < 1) {
                setStatus("Put in a paste square first (1 is the " +
                    "first song square). Nothing was pasted.")
                return
            }
            runClipEdit(reopen, {
                val destTrack = if (newRow) {
                    VocalGridRows.addVocalRow(project)
                } else selectedVocalTrack()
                if (newRow) selectVocalTrack(destTrack, announce = false)
                VocalClipEdit.pastePart(
                    project, partClip, destTrack.id,
                    (square - 1).toDouble(), mode)
            }) { words }
        }
        views.add(weightedButtonRow(
            68,
            btn("Paste: push later clips along", 16f) {
                paste(VocalClipEdit.PasteMode.INSERT, false,
                    "Part pasted in, pushing later clips on that " +
                        "row along to make room.")
            } to 1f,
            btn("Paste over: replace that part", 16f) {
                paste(VocalClipEdit.PasteMode.OVERWRITE, false,
                    "Part dropped over that place, replacing what " +
                        "was under it on that row.")
            } to 1f
        ))
        views.add(weightedButtonRow(
            68,
            btn("Paste over: hear BOTH together", 16f) {
                paste(VocalClipEdit.PasteMode.OVERLAY, false,
                    "Part dropped over that place and layered — " +
                        "both play together. Use the fade sliders " +
                        "for a crossfade.")
            } to 1f,
            btn("Paste over on a NEW row (both play)", 16f) {
                paste(VocalClipEdit.PasteMode.OVERLAY, true,
                    "Part pasted on a new vocal row over that " +
                        "place — both play together, each row with " +
                        "its own volume and effects.")
            } to 1f
        ))
        views.add(label("Take this part out", 17f, bold = true))
        views.add(weightedButtonRow(
            68,
            btn("Take part out, leave a gap", 16f) {
                val p = part() ?: return@btn
                runClipEdit(reopen, {
                    VocalClipEdit.deletePart(
                        project, clip, p.first, p.second,
                        closeGap = false, audioSec)
                }) { "That part is taken out. A silent gap is left " +
                    "where it was." }
            } to 1f,
            btn("Take part out, close the gap", 16f) {
                val p = part() ?: return@btn
                runClipEdit(reopen, {
                    VocalClipEdit.deletePart(
                        project, clip, p.first, p.second,
                        closeGap = true, audioSec)
                }) { "That part is taken out and the rest of this " +
                    "row pulled earlier to close the gap." }
            } to 1f
        ))
        views.add(label("Edit just this small part", 17f, bold = true))
        views.add(hint(
            "Give only this part its own voice effects — a preset, " +
                "Voice Pitcher, pitch correction, effect layers. " +
                "The rest of the clip keeps the row sound exactly."))
        views.add(weightedButtonRow(
            68,
            btn("🎤 Pick effects for just this part ▾", 16f) {
                val p = part() ?: return@btn
                showVocalPresetChoice { preset, params, userName ->
                    runClipEdit(reopen, {
                        VocalClipEdit.editPartOwnEffects(
                            project, clip, p.first, p.second,
                            preset, params,
                            stack = emptyList(), audioSec)
                    }) { "Just that part now sounds like " +
                        "${userName ?: Names.vocalPreset(preset)}. " +
                        "The rest is unchanged." }
                }
            } to 1f,
            btn("Use current voice boxes on just this part", 16f) {
                val p = part() ?: return@btn
                runClipEdit(reopen, {
                    VocalClipEdit.editPartOwnEffects(
                        project, clip, p.first, p.second,
                        vocalPreset, vocalParams,
                        stack = VocalStack.copyOf(
                            selectedVocalTrack().effectStack),
                        audioSec)
                }) { "Just that part now has its own copy of the " +
                    "current voice boxes. The rest is unchanged." }
            } to 1f
        ))
        if (clip.ownEffects) {
            views.add(hint(
                "This clip has its own effects. These sliders shape " +
                    "ONLY this clip, heard live:"))
            views.add(sliderRow(
                "Part pitch",
                ((clip.params.pitchShift + 12.0) / 24.0 * 100)
                    .roundToInt(),
                { "${(it / 100.0 * 24.0 - 12.0).roundToInt()} st" }
            ) {
                clip.params.pitchShift = it / 100.0 * 24.0 - 12.0
                scheduleAutosave()
            })
            views.add(sliderRow(
                "Part formant",
                ((clip.params.formantShift + 12.0) / 24.0 * 100)
                    .roundToInt(),
                { "${(it / 100.0 * 24.0 - 12.0).roundToInt()} st" }
            ) {
                clip.params.formantShift = it / 100.0 * 24.0 - 12.0
                scheduleAutosave()
            })
            views.add(sliderRow(
                "Part pitch fix",
                (clip.params.correctionStrength * 100).roundToInt(),
                { "$it%" }
            ) {
                clip.params.correctionStrength = it / 100f
                scheduleAutosave()
            })
            views.add(btn("Hand this clip back to the row sound", 16f) {
                runClipEdit(reopen, {
                    VocalClipEdit.setOwnEffects(project, clip, false)
                }) { "This clip uses the row sound again." }
            })
        }
        views.add(label("This clip's fades and volume", 17f, bold = true))
        views.add(hint(
            "Fade one clip out while the next or overlaid clip " +
                "fades in for a crossfade. Heard live and in export."))
        views.add(sliderRow(
            "Fade in",
            (clip.fadeInSec / 2.0 * 100).roundToInt(),
            { String.format("%.1f s", it / 50.0) }
        ) {
            clip.fadeInSec = it / 50.0
            scheduleAutosave()
        })
        views.add(sliderRow(
            "Fade out",
            (clip.fadeOutSec / 2.0 * 100).roundToInt(),
            { String.format("%.1f s", it / 50.0) }
        ) {
            clip.fadeOutSec = it / 50.0
            scheduleAutosave()
        })
        views.add(sliderRow(
            "Clip volume",
            (clip.volume / 1.5f * 100).roundToInt(),
            { "${(it * 1.5).roundToInt()}%" }
        ) {
            clip.volume = it / 100f * 1.5f
            scheduleAutosave()
        })
        return views
    }

    /** Tap a vocal block: move / copy / remove / split / trim it. */
    private fun showVocalBlockMenu(clip: VocalClip) {
        val track = project.vocalTracks.firstOrNull { it.id == clip.trackId }
        val start = VocalGridRows.blockStartStep(project, clip)
        val audioSeconds = (vocalAudio[clip.fileName]?.size ?: 0)
            .toDouble() / AudioPlayer.SAMPLE_RATE
        val duration = VocalGridRows.blockDurationSteps(
            project, clip, audioSeconds)
        val bar = floor(start / project.stepsPerBar.coerceIn(4, 32))
            .toInt() + 1
        val options = listOf(
            "◀ Move 1 square earlier",
            "▶ Move 1 square later",
            "◀◀ Move 1 bar earlier",
            "▶▶ Move 1 bar later",
            "Move to another vocal row ▾",
            "⧉ Copy block 1 bar later",
            "⧉ Copy block to another vocal row ▾",
            "✂ Split block in the middle",
            "Trim: start half a second later",
            "Trim: end half a second sooner",
            "Trim: whole recording again",
            "✂ Clip editing: cut / copy a part / paste / take out",
            "🎤 Voice adjustments — full panel (all effects)",
            "✕ Remove block (recording stays in My Vocals)"
        )
        showChoice(
            "🎤 ${clip.fileName.removeSuffix(".wav")} — " +
                "\"${track?.name ?: "Vocals"}\", bar $bar, " +
                "${duration.roundToInt()} squares",
            options
        ) { index ->
            val spb = project.stepsPerBar.coerceIn(4, 32).toDouble()
            fun moveTo(newTrackId: Int, newStart: Double, what: String) {
                pushGridUndoSnapshot()
                if (VocalGridRows.moveBlock(project, clip, newTrackId, newStart)) {
                    selectedVocalBlock = clip
                    finishGridOp("$what Undo puts it back.")
                } else {
                    setStatus("That block could not move there.")
                }
            }
            when (index) {
                0 -> moveTo(clip.trackId, start - 1,
                    "Block moved 1 square earlier.")
                1 -> moveTo(clip.trackId, start + 1,
                    "Block moved 1 square later.")
                2 -> moveTo(clip.trackId, start - spb,
                    "Block moved 1 bar earlier.")
                3 -> moveTo(clip.trackId, start + spb,
                    "Block moved 1 bar later.")
                4 -> showChoice(
                    "Move block to which vocal row?",
                    project.vocalTracks.map { it.name }
                ) { rowIndex ->
                    val dest = project.vocalTracks[rowIndex]
                    moveTo(dest.id, start,
                        "Block moved to \"${dest.name}\".")
                }
                5 -> {
                    pushGridUndoSnapshot()
                    val copy = VocalGridRows.copyBlock(
                        project, clip, clip.trackId, start + spb)
                    if (copy != null) {
                        selectedVocalBlock = copy
                        finishGridOp(
                            "Block copied 1 bar later. Undo puts it back.")
                    }
                }
                6 -> showChoice(
                    "Copy block to which vocal row?",
                    project.vocalTracks.map { it.name }
                ) { rowIndex ->
                    val dest = project.vocalTracks[rowIndex]
                    pushGridUndoSnapshot()
                    val copy = VocalGridRows.copyBlock(
                        project, clip, dest.id, start)
                    if (copy != null) {
                        selectedVocalBlock = copy
                        finishGridOp(
                            "Block copied to \"${dest.name}\". " +
                                "Undo puts it back.")
                    }
                }
                7 -> {
                    pushGridUndoSnapshot()
                    val second = VocalGridRows.splitBlock(
                        project, clip, start + duration / 2.0, audioSeconds)
                    if (second != null) {
                        selectedVocalBlock = second
                        finishGridOp(
                            "Block split in the middle into two blocks. " +
                                "The sound is unchanged. Undo puts it back.")
                    } else {
                        setStatus("That block is too short to split.")
                    }
                }
                8, 9, 10 -> {
                    pushGridUndoSnapshot()
                    val ok = when (index) {
                        8 -> VocalGridRows.trimBlock(
                            project, clip,
                            clip.trimStartSec + 0.5, clip.trimEndSec,
                            audioSeconds)
                        9 -> {
                            val end = if (clip.trimEndSec > 0) {
                                clip.trimEndSec
                            } else audioSeconds
                            VocalGridRows.trimBlock(
                                project, clip, clip.trimStartSec,
                                end - 0.5, audioSeconds)
                        }
                        else -> VocalGridRows.trimBlock(
                            project, clip, 0.0, -1.0, audioSeconds)
                    }
                    if (ok) {
                        finishGridOp(
                            when (index) {
                                8 -> "Block trimmed: starts half a second " +
                                    "later. The recording is unchanged."
                                9 -> "Block trimmed: ends half a second " +
                                    "sooner. The recording is unchanged."
                                else -> "Block is the whole recording again."
                            } + " Undo puts it back."
                        )
                    } else {
                        setStatus("That trim would leave nothing to play.")
                    }
                }
                11 -> if (track != null) showVocalRowAdjust(track, clip)
                12 -> if (track != null) showVocalRowAdjust(track, clip)
                13 -> showConfirm(
                    "Remove vocal block?",
                    "Take this block off the grid? The recording stays " +
                        "safe in My Vocals, and Undo can put the block back.",
                    "Yes, remove block"
                ) {
                    pushGridUndoSnapshot()
                    VocalGridRows.removeBlock(project, clip)
                    if (selectedVocalBlock === clip) selectedVocalBlock = null
                    finishGridOp("Block removed. Undo puts it back.")
                }
            }
        }
    }

    /**
     * Under the grid: Play Vocal Track 1 / 2 / 3... (each track
     * plays/stops with the cycling grid music), Add Vocal Track,
     * and Record Whole Mix. Obvious, full-width, plain words.
     */
    private fun patternVocalTrackViews(): List<View> {
        val views = mutableListOf<View>()
        views.add(label(
            "Play a vocal track with the grid", 18f, bold = true
        ))
        views.add(hint(
            "Each button plays just that vocal track over the grid " +
                "music. The vocal plays as the grid cycles, and both " +
                "start again together. Tap the same button to stop, " +
                "or ■ Stop Vocals to stop just the vocals."
        ))
        views.add(weightedButtonRow(72, stopVocalsButton() to 1f))
        views.add(weightedButtonRow(
            64,
            btn(
                "🎤 Voice Adjustments — \"${selectedVocalTrack().name}\" " +
                    "(all effects, live with the music)", 17f
            ) { showVocalRowAdjust(selectedVocalTrack()) } to 1f
        ))
        views.add(hint(
            "Tap a vocal row name, its 🎤 Voice button, or a vocal " +
                "block on the grid for the full Vocals-page panel: " +
                "48 presets, pitch/tone, every effect, Save Vocals " +
                "This Way and My Vocals. Every change is heard " +
                "immediately while the music plays."
        ))
        val buttons = mutableListOf<Pair<Int, Button>>()
        for ((index, track) in VocalGridRows.ensureDefaultRows(project).withIndex()) {
            val takes = TrackMix.takesOn(project, track.id).size
            val playingThis = player.playing && player.patternVocalsPlaying &&
                player.patternVocalTrackIdPlaying == track.id
            val button = btn(
                if (playingThis) {
                    "■ Stop Vocal Track ${index + 1} — ${track.name}"
                } else {
                    "▶ Play Vocal Track ${index + 1} — ${track.name}" +
                        " ($takes ${if (takes == 1) "take" else "takes"})"
                }, 18f
            ) { togglePlayVocalsOnGrid(track) }
            button.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setButtonActive(button, playingThis, danger = true)
            buttons.add(track.id to button)
            views.add(
                weightedButtonRow(64, button to 1f)
            )
        }
        patternTrackButtons = buttons
        views.add(
            weightedButtonRow(
                56,
                btn("＋ Add Vocal Row", 17f) {
                    pushGridUndoSnapshot()
                    val track = VocalGridRows.addVocalRow(project)
                    selectVocalTrack(track, announce = false)
                    finishGridOp(
                        "\"${track.name}\" added under the other vocal " +
                            "rows on the grid. Record a take onto it, " +
                            "or paste vocal blocks onto it."
                    )
                } to 1f,
                btn("⧉ Duplicate Vocal Row", 17f) {
                    val source = selectedVocalTrack()
                    pushGridUndoSnapshot()
                    val copy = VocalGridRows.duplicateVocalRow(
                        project, source.id, copyBlocks = true)
                    if (copy != null) {
                        selectVocalTrack(copy, announce = false)
                        finishGridOp(
                            "\"${source.name}\" duplicated as " +
                                "\"${copy.name}\" with its blocks and " +
                                "voice boxes. Undo puts it back."
                        )
                    }
                } to 1f,
                btn("✏ Rename Chosen Row", 17f) {
                    renameVocalTrack(selectedVocalTrack())
                } to 1f
            )
        )
        views.add(label("Record the whole mix", 18f, bold = true))
        views.add(weightedButtonRow(72, mixRecordButtonView() to 1f))
        views.add(hint(
            "Record Whole Mix (bounce): the grid music and ALL vocal " +
                "tracks start playing together and everything you hear " +
                "is recorded. Tap ■ Stop — Save Whole Mix, give it a " +
                "name, and it is saved in My Vocals and ready to export. " +
                "Up to 5 minutes."
        ))
        return views
    }

    private fun mixRecordButtonView(): Button {
        val button = btn(
            if (mixRecording) {
                "■ Stop — Save Whole Mix (${player.mixCaptureSeconds}s)"
            } else {
                "● Record Whole Mix (bounce)"
            }, 18f
        ) { toggleMixRecording() }
        button.setTypeface(button.typeface, Typeface.BOLD)
        setButtonActive(button, mixRecording, danger = true)
        mixRecordButton = button
        return button
    }

    /** Record Whole Mix: play everything together and capture it. */
    private fun toggleMixRecording() {
        if (mixRecording) {
            finishMixRecording()
            return
        }
        if (recording) {
            setStatus(
                "You are recording vocals right now. Tap " +
                    "\"■ Stop — Keep This Take\" first, then Record Whole Mix."
            )
            return
        }
        stopPreview()
        auditionKey = "bounce"
        // Overrides only: saved mute/solo and mode never change.
        player.playPatternVocals(currentPatternIndex, null)
        player.startMixCapture()
        mixRecording = true
        updateTransport()
        setStatus(
            "Recording the whole mix — grid music and all vocal tracks " +
                "playing together. Tap ■ Stop — Save Whole Mix when done."
        )
    }

    /** Stop the bounce, then name-and-save box (My Vocals + export). */
    private fun finishMixRecording() {
        if (!mixRecording) return
        mixRecording = false
        auditionKey = null
        val stereo = player.stopMixCapture()
        player.stopTransport()
        updateTransport()
        if (stereo.isEmpty()) {
            setStatus("Nothing was recorded. Tap ● Record Whole Mix and let it play.")
            return
        }
        val seconds = stereo.size / 2 / AudioPlayer.SAMPLE_RATE
        showTextInput(
            "Name this whole-mix recording ($seconds seconds)",
            VocalNaming.suggestedMixName(project.name),
            false
        ) { name ->
            try {
                val bytes = EngineBridge.writeWav(stereo, 2)
                val fileName = uniqueMediaName(
                    vocalsDir(), safeFileName(name) + ".wav"
                )
                File(vocalsDir(), fileName).writeBytes(bytes)
                mirrorVocalToChosenFolder(fileName, bytes)
                // Also ready to export/share straight away.
                val exportFile = File(exportsDir(), fileName)
                exportFile.writeBytes(bytes)
                vocalAudio[fileName] = EngineBridge.readWav(bytes)
                lastVocalFile = fileName
                // A mix is already finished: load it back Clean, so
                // no extra vocal effect is put on top of it.
                try {
                    val holder = Project(name = "vocal-library-entry")
                    holder.vocalClips.add(
                        VocalClip(
                            fileName, 0, VocalPreset.CLEAN, 0.9f,
                            VocalChain.paramsFor(VocalPreset.CLEAN)
                        )
                    )
                    vocalSidecar(fileName)
                        .writeText(EngineBridge.saveProject(holder))
                } catch (e: Exception) {
                    // Sidecar is a bonus; the WAV is saved either way.
                }
                scheduleAutosave()
                setStatus(
                    "Whole mix saved as \"$fileName\" in My Vocals " +
                        "($seconds seconds) and ready to export."
                )
                showChoice(
                    "Whole mix saved: $fileName",
                    listOf("Export / share it now", "Done")
                ) { index ->
                    if (index == 0) shareFile(exportFile, "audio/wav")
                }
            } catch (e: Exception) {
                setStatus("Saving the whole mix failed: ${e.message}")
            }
        }
    }

    /** Big obvious rename for a vocal track (track list + grid). */
    private fun renameVocalTrack(track: VocalTrack) {
        showTextInput("Rename vocal track", track.name, false) { name ->
            val clean = name.trim()
            if (clean.isEmpty()) return@showTextInput
            track.name = clean
            scheduleAutosave()
            refreshContent()
            setStatus("Track renamed to \"$clean\". Saved ✓")
        }
    }

    private fun togglePlay() {
        if (player.playing || previewPlaying) {
            // Stop means stop: transport AND any looping vocal
            // preview (that loop used to keep going with no
            // obvious way to stop it).
            player.stopTransport()
            stopPreview()
            recordingNotes.clear()
            if (auditionKey != null) {
                auditionKey = null
                refreshContent()
            }
            setStatus("Stopped.")
        } else if (recordArm && overdubCountIn) {
            // One bar of count-in clicks, then the loop starts.
            val beatMs = (60000.0 / project.bpm.coerceIn(40.0, 240.0)).toLong()
            setStatus("Count-in... get ready to play over it!")
            for (beat in 0 until 4) {
                handler.postDelayed({
                    previewNote(InstrumentId.RIM, if (beat == 0) 84 else 72)
                    setStatus("Count-in: ${beat + 1} of 4...")
                }, beat * beatMs)
            }
            handler.postDelayed({
                if (recordArm) beginOverdubPass("count-in finished")
                player.play(modeSong, currentPatternIndex)
                updateTransport()
                setStatus("Go! Playing over the loop — this pass is a new layer.")
            }, 4 * beatMs)
        } else {
            if (recordArm) beginOverdubPass("Play pressed")
            auditionKey = null
            player.play(modeSong, currentPatternIndex)
            setStatus(
                if (modeSong) "Playing the whole song."
                else "Playing pattern \"${pattern.name}\" over and over."
            )
        }
        updateTransport()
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
            auditionKey = null
            player.setMode(modeSong, currentPatternIndex)
            savePreferences()
            updateTransport()
            setStatus(if (modeSong) "Play will play the whole song." else "Play will repeat the current pattern.")
        }
    }

    private fun toggleRecordArm() {
        if (simpleSession != null) {
            setStatus(
                "Record My Keys is recording. Tap Done to put it in the chart " +
                    "first, then this Record can layer over the loop."
            )
            return
        }
        recordArm = !recordArm
        if (recordArm) {
            beginOverdubPass("Record turned on")
        } else {
            currentPassLayerId = null
        }
        updateTransport()
        setStatus(
            if (recordArm) {
                "Record is ON. Press Play, go to Keys, and what you play is written into " +
                    "pattern \"${pattern.name}\" for the ${Names.instrument(channel.instrument)} channel. " +
                    "(Or use the big Record My Keys button — no Play needed.)"
            } else {
                "Record is off. Keys just play sounds, nothing is written down."
            }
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
            "${index + 1}. ${eachPattern.name} (${GridLength.label(eachPattern.lengthSteps)})"
        }
        showChoice("Choose a pattern", options) { index ->
            selectPattern(index)
            if (currentTab == Tab.PATTERN || currentTab == Tab.PIANO || currentTab == Tab.SONG) {
                refreshContent()
            }
        }
    }

    private fun selectPattern(index: Int) {
        val session = simpleSession
        if (session != null && index != session.patternIndex) {
            setStatus(
                "Record My Keys is filling pattern " +
                    "\"${project.patterns.getOrNull(session.patternIndex)?.name ?: ""}\". " +
                    "Tap Done first, then change pattern."
            )
            return
        }
        currentPatternIndex = index.coerceIn(0, project.patterns.size - 1)
        pianoPage = 0
        player.setPattern(currentPatternIndex)
        savePreferences()
        updateTransport()
        setStatus("Pattern \"${pattern.name}\" chosen.")
    }

    private fun showChannelChoice(onPicked: (() -> Unit)? = null) {
        val options = pattern.channels.mapIndexed { index, eachChannel ->
            (if (index == selectedChannelIndex) "▶ " else "") +
                "${index + 1}. ${eachChannel.displayName()}" +
                if (index == selectedChannelIndex) "  (chosen now)" else ""
        }
        showChoice("Choose a row / channel", options) { index ->
            val switched = index != selectedChannelIndex
            selectedChannelIndex = index
            if (switched && recordArm && player.playing) {
                beginOverdubPass("switched channel")
            }
            if (stepInputOn) stepInput.channelIndex = index
            setStatus(
                "Row ${channelLabel(selectedChannelIndex)} chosen and highlighted. " +
                    "Keys sound like this row, Record My Keys fills it, and " +
                    "Piano Roll and Mixer work on it too."
            )
            if (onPicked != null) onPicked() else refreshContent()
            if (keyboardPanelOpen) refreshKeyboardPanel()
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
        searchInput.setTextColor(DarkColors.TEXT)
        searchInput.setHintTextColor(DarkColors.MUTED)
        searchInput.minHeight = dp(60)
        column.addView(searchInput)
        val listColumn = LinearLayout(this)
        listColumn.orientation = LinearLayout.VERTICAL
        val listScroll = ScrollView(this)
        preserveScroll(listScroll, "dialog:showInstrumentPicker:listScroll")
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
        preserveScroll(categoryScroll, "dialog:instrument:categories")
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

    private fun addChannel(instrument: InstrumentId, copyFromIndex: Int = -1) {
        // No row limit (v2.3.4): add as many channels as you want.
        // Rows change in every pattern, under the audio lock:
        // see loadLoop.
        selectedChannelIndex = player.withAudioLock {
            ChannelRows.addRow(
                project, instrument, copyFromIndex, currentPattern = pattern)
        }
        player.syncLivePattern(pattern)
        scheduleAutosave()
        refreshContent()
        setStatus(
            "Channel ${pattern.channels.size} added: " +
                "${channelLabel(selectedChannelIndex)}. " +
                "It is in every pattern, ready for blocks. " +
                "You have ${pattern.channels.size} rows now — " +
                "add as many as you want, there is no limit."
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
            "Add a channel — tap a sound to add it " +
                "(${pattern.channels.size} rows now, no limit)",
            InstrumentId.BASS,
            onClose = {
                if (addedIndex >= 0) {
                    selectedChannelIndex = addedIndex
                    scheduleAutosave()
                    refreshContent()
                    setStatus(
                        "Channel ${addedIndex + 1} added: " +
                            "${channelLabel(addedIndex)}. It is in every " +
                            "pattern. You have ${pattern.channels.size} " +
                            "rows now — add as many as you want, " +
                            "there is no limit."
                    )
                } else {
                    refreshContent()
                }
            }
        ) { inst ->
            if (addedIndex < 0) {
                // Under the audio lock: see loadLoop.
                addedIndex = player.withAudioLock {
                    ChannelRows.addRow(
                        project, inst, currentPattern = pattern)
                }
                selectedChannelIndex = addedIndex
                player.syncLivePattern(pattern)
            } else {
                pattern.channels[addedIndex].instrument = inst
                player.syncLivePattern(pattern)
            }
            previewNote(inst, inst.defaultMidi, addedIndex)
        }
    }

    private fun duplicateChannel(index: Int) {
        // Duplicating is uncapped too.
        addChannel(pattern.channels[index].instrument, copyFromIndex = index)
    }

    private fun removeChannel(index: Int) {
        if (pattern.channels.size <= 1) {
            setStatus(
                "This is the only row left, so it cannot be removed — " +
                    "a song needs at least one channel. " +
                    "Add another row first if you want to remove this one.")
            return
        }
        val labelText = channelLabel(index)
        val noteCount = project.patterns.sumOf {
            it.channels.getOrNull(index)?.notes?.size ?: 0
        }
        val rowsNow = pattern.channels.size
        showConfirm(
            "Remove this row?",
            "Remove \"$labelText\" from every pattern? " +
                "It has $noteCount " +
                "${if (noteCount == 1) "note" else "notes"} in the song. " +
                "You have $rowsNow rows now; ${rowsNow - 1} will be left. " +
                "This cannot be undone.",
            "Yes, remove it"
        ) {
            val wasSelected = selectedChannelIndex
            // Under the audio lock: see loadLoop.
            val removed = player.withAudioLock {
                ChannelRows.removeRow(project, index)
            }
            if (!removed) return@showConfirm
            // Combinations stay safe: a take being recorded right now
            // follows its row (or drops notes for the removed row),
            // step input follows its row, and Undo Last Take is
            // cleared rather than restoring notes to a shifted row.
            simpleSession?.onRowRemoved(index)
            if (stepInput.channelIndex > index) stepInput.channelIndex--
            stepInput.channelIndex = stepInput.channelIndex.coerceIn(
                0, pattern.channels.size - 1)
            lastTake = null
            // Keep the chosen row chosen: rows below the removed one
            // shift up, so the selection shifts with them.
            selectedChannelIndex = when {
                index < wasSelected -> wasSelected - 1
                else -> wasSelected.coerceIn(0, pattern.channels.size - 1)
            }
            player.syncLivePattern(pattern)
            scheduleAutosave()
            refreshContent()
            setStatus(
                "\"$labelText\" removed. ${pattern.channels.size} " +
                    "${if (pattern.channels.size == 1) "row" else "rows"} left.")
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
        // v2.3 one-tap shaping macros (lightweight, synth-only).
        controls.addView(label("One-tap shaping", 17f, bold = true))
        controls.addView(
            hint("Tap a shaping style and hear it straight away. " +
                "Every slider below still works on top of it.")
        )
        for (macro in com.bunny.darktonedawlite.engine.DarkTools.MACROS) {
            controls.addView(btn("✦ ${macro.name} — ${macro.blurb}", 16f) {
                macro.apply(target)
                scheduleAutosave()
                setStatus("${macro.name} shaping applied to ${channelLabel(channelIndex)}.")
                hear()
            })
        }

        // Main controls. Volume first: every sound's own loudness must
        // be obvious and reachable, never buried down the list.
        controls.addView(label("Main shaping", 18f, bold = true))
        controls.addView(sliderRow(
            "Volume", (target.volume * 100).roundToInt(), { "$it%" },
            onDone = { hear() }
        ) { target.volume = it / 100f })
        val (shapeMute, shapeSolo) = muteSoloButtons(
            { target.mute }, { target.mute = it },
            { target.solo }, { target.solo = it },
            channelLabel(channelIndex)
        )
        controls.addView(row(shapeMute, shapeSolo))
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

        // Every shaping control, shown open (Bunny Dec 17: as much
        // ability to change things as possible to get just the
        // right sounds — nothing hidden behind a fold). The button
        // can still fold it away if she wants the short list.
        val moreBox = LinearLayout(this)
        moreBox.orientation = LinearLayout.VERTICAL
        moreBox.visibility = View.VISIBLE
        val moreButton = btn("More shaping ▲ (all controls shown)", 17f) { button ->
            val show = moreBox.visibility != View.VISIBLE
            moreBox.visibility = if (show) View.VISIBLE else View.GONE
            (button as? Button)?.text =
                if (show) "More shaping ▲ (all controls shown)"
                else "More shaping ▾ (show all controls)"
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
        // EQ + compressor + bus live here too (not only in the
        // mixer): every sound-shaping parameter, its own control,
        // heard live. Same fields the mixer edits, synced.
        fun shapeEqRow(name: String, get: () -> Float, set: (Float) -> Unit) {
            moreBox.addView(sliderRow(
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
        shapeEqRow("EQ Low (weight)", { target.eqLow }) { target.eqLow = it }
        shapeEqRow("EQ Mid (body)", { target.eqMid }) { target.eqMid = it }
        shapeEqRow("EQ High (air)", { target.eqHigh }) { target.eqHigh = it }
        moreBox.addView(sliderRow(
            "Compressor", (target.compAmount * 100).roundToInt(),
            { "$it%" }
        ) { target.compAmount = it / 100f })
        moreBox.addView(hint(
            "Compressor: evens out loud and quiet hits on this sound."))
        moreBox.addView(btn(
            "Mixer bus: ${target.bus.ifEmpty { "None" }} ▾", 17f
        ) { button ->
            showChoice(
                "Put this sound on a bus (group fader)",
                listOf("None", "Drums", "Bass", "Music", "Vocals")
            ) { index ->
                target.bus =
                    listOf("", "Drums", "Bass", "Music", "Vocals")[index]
                (button as? Button)?.text =
                    "Mixer bus: ${target.bus.ifEmpty { "None" }} ▾"
                scheduleAutosave()
            }
        })
        if (target.sampleFileName != null) {
            moreBox.addView(sliderRow(
                "Sample root note",
                ((target.sampleRootMidi.coerceIn(24, 96) - 24) * 100 / 72),
                { percent -> "MIDI ${24 + percent * 72 / 100}" }
            ) { percent ->
                target.sampleRootMidi = (24 + percent * 72 / 100)
                    .coerceIn(0, 127)
            })
            moreBox.addView(hint(
                "Sample root note: other notes pitch your loaded " +
                    "sound up and down from this note."))
        }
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
        preserveScroll(scroll, "dialog:shape:$channelIndex")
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
        }, "darktonedaw-freeze")
        thread.isDaemon = true
        thread.start()
    }

    // ---- Per-block adjustments: this hit only ----

    // =====================================================================
    // Held Tone / Long Tone (v2.3.7): one constant tone through as
    // many squares as chosen, pitch bending while it holds.
    // =====================================================================

    /** Grid button: open the Held Tone panel for the chosen row,
     *  making a first held tone at square 1 if the row has none. */
    private fun openHeldToneForRow(channelIndex: Int) {
        val channel = pattern.channels.getOrNull(channelIndex) ?: return
        selectedChannelIndex = channelIndex
        var note = HeldTone.heldOnRow(channel).firstOrNull()
        if (note == null) {
            note = HeldTone.newFor(channel, 0.0)
            channel.notes.add(note)
            scheduleAutosave()
            refreshStepColors(lastPlayheadColumn)
            setStatus(
                "Held Tone made on ${channelLabel(channelIndex)} at " +
                    "square 1, 16 squares long. Pick a preset or move " +
                    "the sliders — every change is heard live.")
        }
        showHeldTone(channelIndex, note)
    }

    private fun showHeldTone(channelIndex: Int, note: NoteEvent) {
        selectedChannelIndex = channelIndex
        val channel = pattern.channels[channelIndex]
        HeldTone.makeHeld(note)
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label(
            "🎵 Held Tone — ${channelLabel(channelIndex)}, " +
                "square ${note.startStep.roundToInt() + 1}", 21f, bold = true))
        column.addView(hint(
            "One tone that holds CONSTANTLY through every square of " +
                "its length — it does not retrigger on each square. " +
                "The pitch glides/bends up or down while it holds. " +
                "Every slider is heard live while it plays. " +
                HeldTone.describe(note)))
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        fun reopen() {
            dialog.dismiss()
            scheduleAutosave()
            refreshStepColors(lastPlayheadColumn)
            showHeldTone(channelIndex, note)
        }
        fun hear() {
            player.syncLivePattern(pattern)
            player.previewHeldTone(channel, note)
            setStatus("Hearing the Held Tone. Move any slider — " +
                "you hear the change while it holds.")
        }
        controls.addView(weightedButtonRow(64,
            btn("▶ Hear Held Tone", 18f) { hear() } to 1.4f,
            btn("■ Stop Preview", 18f) {
                player.stopHeldTonePreview()
            } to 1f))
        // Presets: one tap starting points, all values stay yours.
        controls.addView(label("Presets — tap one, then tweak", 18f, bold = true))
        for (preset in HeldTonePresets.ALL) {
            controls.addView(btn(
                "${preset.name} — ${preset.plainWords}", 16f) {
                preset.applyTo(note)
                scheduleAutosave()
                refreshStepColors(lastPlayheadColumn)
                setStatus("${preset.name}: ${preset.plainWords}. " +
                    "Every slider below can still change it.")
                reopen()
            })
        }
        // Length in squares: slider + big steppers.
        controls.addView(label("How long it holds", 18f, bold = true))
        controls.addView(sliderRow(
            "Length",
            ((kotlin.math.ln(note.lengthSteps.coerceIn(1.0, 256.0)) /
                kotlin.math.ln(256.0)) * 100).roundToInt(),
            { percent ->
                val squares = Math.pow(256.0, percent / 100.0)
                    .roundToInt().coerceIn(1, 256)
                "$squares sq"
            }
        ) { percent ->
            note.lengthSteps = Math.pow(256.0, percent / 100.0)
                .roundToInt().coerceIn(1, 256).toDouble()
            refreshStepColors(lastPlayheadColumn)
        })
        controls.addView(weightedButtonRow(56,
            btn("−16 squares", 16f) {
                note.lengthSteps = (note.lengthSteps - 16)
                    .coerceIn(1.0, 256.0); reopen()
            } to 1f,
            btn("−1", 16f) {
                note.lengthSteps = (note.lengthSteps - 1)
                    .coerceIn(1.0, 256.0); reopen()
            } to 0.6f,
            btn("+1", 16f) {
                note.lengthSteps = (note.lengthSteps + 1)
                    .coerceIn(1.0, 256.0); reopen()
            } to 0.6f,
            btn("+16 squares", 16f) {
                note.lengthSteps = (note.lengthSteps + 16)
                    .coerceIn(1.0, 256.0); reopen()
            } to 1f))
        controls.addView(hint(
            "Length is in squares (16 squares = 1 bar). It can run " +
                "past the end of the grid: in the song it holds into " +
                "the next part; on the looping grid it fades at the " +
                "loop point and starts fresh, never doubled."))
        // Pitch: start, end, bend amount — all three, kept in sync
        // on reopen; each writes the same bend live.
        controls.addView(label("Pitch bend", 18f, bold = true))
        controls.addView(sliderRow(
            "Start pitch",
            ((note.midi - 12) / 84.0 * 100).roundToInt(),
            { percent ->
                Names.noteName((12 + percent / 100.0 * 84)
                    .roundToInt().coerceIn(12, 96))
            }
        ) { percent ->
            note.midi = (12 + percent / 100.0 * 84)
                .roundToInt().coerceIn(12, 96)
        })
        controls.addView(sliderRow(
            "End pitch",
            (((note.midi + note.heldBendSemitones) - 12) / 84.0 * 100)
                .roundToInt(),
            { percent ->
                Names.noteName((12 + percent / 100.0 * 84)
                    .roundToInt().coerceIn(12, 96))
            }
        ) { percent ->
            val end = (12 + percent / 100.0 * 84).roundToInt()
                .coerceIn(12, 96)
            note.heldBendSemitones = (end - note.midi).toDouble()
                .coerceIn(-36.0, 36.0)
        })
        controls.addView(sliderRow(
            "Bend amount",
            ((note.heldBendSemitones + 36.0) / 72.0 * 100).roundToInt(),
            { percent ->
                val semis = (percent / 100.0 * 72.0 - 36.0).roundToInt()
                when {
                    semis > 0 -> "up $semis notes"
                    semis < 0 -> "down ${-semis} notes"
                    else -> "no bend"
                }
            }
        ) { percent ->
            note.heldBendSemitones =
                (percent / 100.0 * 72.0 - 36.0).roundToInt().toDouble()
        })
        val shapeButton = btn(
            "Bend shape: ${note.heldBendShape.displayName} ▾", 17f
        ) { button ->
            showChoice(
                "How the pitch travels",
                HeldBendShape.values().map {
                    "${it.displayName} — ${it.plainWords}"
                }
            ) { index ->
                note.heldBendShape = HeldBendShape.values()[index]
                (button as? Button)?.text =
                    "Bend shape: ${note.heldBendShape.displayName} ▾"
                scheduleAutosave()
                setStatus("Bend shape: ${note.heldBendShape.displayName} — " +
                    "${note.heldBendShape.plainWords}. Heard live.")
            }
        }
        controls.addView(shapeButton)
        // Sustain / attack / release.
        controls.addView(label("How it holds", 18f, bold = true))
        controls.addView(sliderRow(
            "Sustain level",
            (note.heldSustain * 100).roundToInt(),
            { percent -> "$percent%" }
        ) { percent -> note.heldSustain = percent / 100f })
        controls.addView(sliderRow(
            "Fade in",
            ((kotlin.math.ln(note.heldAttackSec.coerceIn(0.001, 4.0) /
                0.001) / kotlin.math.ln(4000.0)) * 100).roundToInt(),
            { percent ->
                val sec = 0.001 * Math.pow(4000.0, percent / 100.0)
                if (sec < 0.1) "${(sec * 1000).roundToInt()} ms"
                else "%.1f s".format(sec)
            }
        ) { percent ->
            note.heldAttackSec = 0.001 * Math.pow(4000.0, percent / 100.0)
        })
        controls.addView(sliderRow(
            "Fade out",
            ((kotlin.math.ln(note.heldReleaseSec.coerceIn(0.01, 6.0) /
                0.01) / kotlin.math.ln(600.0)) * 100).roundToInt(),
            { percent ->
                val sec = 0.01 * Math.pow(600.0, percent / 100.0)
                if (sec < 0.1) "${(sec * 1000).roundToInt()} ms"
                else "%.1f s".format(sec)
            }
        ) { percent ->
            note.heldReleaseSec = 0.01 * Math.pow(600.0, percent / 100.0)
        })
        // Volume / pan / tone / distortion (this block only).
        controls.addView(sliderRow(
            "Volume",
            (note.velocity / 1.5f * 100).roundToInt(),
            { percent -> "${(percent * 1.5).roundToInt()}%" }
        ) { percent ->
            note.velocity = (percent / 100f * 1.5f).coerceIn(0.01f, 1.5f)
        })
        controls.addView(sliderRow(
            "Pan",
            ((note.blockPan + 1f) * 50f).roundToInt(),
            { percent ->
                when {
                    percent < 45 -> "Left ${50 - percent}"
                    percent > 55 -> "Right ${percent - 50}"
                    else -> "Centre"
                }
            }
        ) { percent -> note.blockPan = (percent / 50f - 1f).coerceIn(-1f, 1f) })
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
                if (percent == 0 && note.blockDistortion < 0f) "Row's"
                else "$percent%"
            }
        ) { percent ->
            note.blockDistortion = if (percent == 0) -1f else percent / 100f
        })
        val distKindButton = btn(
            "Distortion kind: " +
                (note.blockDistortionType?.displayName ?: "Row's") + " ▾", 17f
        ) { button ->
            showChoice(
                "Distortion kind for this Held Tone",
                listOf("Row's kind") +
                    DistortionType.values().map { it.displayName }
            ) { index ->
                note.blockDistortionType =
                    if (index == 0) null else DistortionType.values()[index - 1]
                if (note.blockDistortionType != null &&
                    note.blockDistortion < 0f) {
                    note.blockDistortion = channel.shape.distortion
                        .takeIf { it > 0f } ?: 0.55f
                }
                (button as? Button)?.text = "Distortion kind: " +
                    (note.blockDistortionType?.displayName ?: "Row's") + " ▾"
                scheduleAutosave()
            }
        }
        controls.addView(distKindButton)
        // Vibrato.
        controls.addView(sliderRow(
            "Vibrato",
            (note.heldVibrato * 100).roundToInt(),
            { percent -> if (percent == 0) "Off" else "$percent%" }
        ) { percent -> note.heldVibrato = percent / 100f })
        controls.addView(sliderRow(
            "Vibrato speed",
            ((note.heldVibratoRateHz - 0.1) / 11.9 * 100).roundToInt(),
            { percent ->
                "%.1f Hz".format(0.1 + percent / 100.0 * 11.9)
            }
        ) { percent ->
            note.heldVibratoRateHz = 0.1 + percent / 100.0 * 11.9
        })
        // Loaded sample looping.
        val loopButton = btn(
            if (note.heldLoopSample) {
                "Loaded sample loops to fill the length: ON"
            } else {
                "Loaded sample loops to fill the length: OFF"
            }, 16f
        ) { button ->
            note.heldLoopSample = !note.heldLoopSample
            (button as? Button)?.text = if (note.heldLoopSample) {
                "Loaded sample loops to fill the length: ON"
            } else {
                "Loaded sample loops to fill the length: OFF"
            }
            scheduleAutosave()
            setStatus(if (note.heldLoopSample) {
                "A loaded sample on this row loops smoothly for the " +
                    "whole Held Tone, bending with it."
            } else {
                "A loaded sample plays once and stops, even if the " +
                    "Held Tone is longer."
            })
        }
        controls.addView(loopButton)
        controls.addView(hint(
            "The row's own sound is what holds — change the sound " +
                "with Sound ▾ / Shape Sound on the grid and the Held " +
                "Tone uses it. Drums hold as a constant deep tone / " +
                "noise wash at the pitch you pick."))
        // Other held tones on this row + new / duplicate.
        val others = HeldTone.heldOnRow(channel)
        if (others.size > 1) {
            controls.addView(label("Held Tones on this row", 18f, bold = true))
            for (other in others) {
                val marker = if (other === note) "▶ " else ""
                controls.addView(btn(
                    "$marker Square ${other.startStep.roundToInt() + 1}: " +
                        "${other.lengthSteps.toInt()} squares, " +
                        Names.noteName(other.midi) + " → " +
                        Names.noteName(
                            HeldTone.endPitch(other).roundToInt()
                                .coerceIn(0, 127)), 16f) {
                    if (other !== note) {
                        dialog.dismiss()
                        showHeldTone(channelIndex, other)
                    }
                })
            }
        }
        controls.addView(weightedButtonRow(56,
            btn("＋ Another Held Tone", 16f) {
                val fresh = HeldTone.newFor(channel,
                    (note.startStep + note.lengthSteps)
                        .coerceAtMost(255.0))
                fresh.midi = note.midi
                channel.notes.add(fresh)
                dialog.dismiss()
                scheduleAutosave()
                refreshStepColors(lastPlayheadColumn)
                setStatus("Another Held Tone at square " +
                    "${fresh.startStep.roundToInt() + 1}. " +
                    "Drag it anywhere, or copy/paste it.")
                showHeldTone(channelIndex, fresh)
            } to 1f,
            btn("⧉ Duplicate This One", 16f) {
                val copy = note.copy()
                copy.startStep = (note.startStep + note.lengthSteps)
                    .coerceAtMost(255.0)
                channel.notes.add(copy)
                dialog.dismiss()
                scheduleAutosave()
                refreshStepColors(lastPlayheadColumn)
                setStatus("Held Tone duplicated at square " +
                    "${copy.startStep.roundToInt() + 1}, same length, " +
                    "pitch and bend.")
                showHeldTone(channelIndex, copy)
            } to 1f))
        controls.addView(btn("Turn Held Tone OFF (back to a normal block)", 16f) {
            HeldTone.turnOff(note)
            player.stopHeldTonePreview()
            dialog.dismiss()
            scheduleAutosave()
            refreshContent()
            setStatus("Held Tone off. The block is normal again — " +
                "its held settings are kept if you turn it back on.")
        })
        val deleteButton = btn("Delete This Held Tone", 16f) {
            channel.notes.remove(note)
            player.stopHeldTonePreview()
            dialog.dismiss()
            scheduleAutosave()
            refreshContent()
            setStatus("Held Tone deleted.")
        }
        styleButton(deleteButton, DarkColors.RED_DARK, DarkColors.RED)
        controls.addView(deleteButton)

        val scroll = ScrollView(this)
        preserveScroll(scroll, "dialog:held:$channelIndex:${note.startStep}")
        scroll.addView(controls)
        column.addView(scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        column.addView(btn("Close", 18f) {
            dialog.dismiss()
            scheduleAutosave()
            refreshContent()
            setStatus(HeldTone.describe(note) +
                " Tap it on the grid any time to change it.")
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
            setMargins(0, dp(10), 0, 0)
        })
        dialog.setContentView(column)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.show()
    }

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
                    channelIndex
                )
            }
        }
        controls.addView(btn(
            if (note.held) "🎵 Held Tone settings — length, bend, shape"
            else "🎵 Make This a Held Tone (long constant tone)", 18f) {
            dialog.dismiss()
            showHeldTone(channelIndex, note)
        })
        controls.addView(btn("▶ Hear This Block's Pitch", 18f) { hear() })
        // This block's own volume first — obvious, never buried.
        controls.addView(sliderRow(
            "Volume",
            (note.velocity / 1.5f * 100).roundToInt(),
            { percent -> "${(percent * 1.5).roundToInt()}%" },
            onDone = { hear() }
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
                note.held = clip.held
                note.heldBendSemitones = clip.heldBendSemitones
                note.heldBendShape = clip.heldBendShape
                note.heldSustain = clip.heldSustain
                note.heldAttackSec = clip.heldAttackSec
                note.heldReleaseSec = clip.heldReleaseSec
                note.heldVibrato = clip.heldVibrato
                note.heldVibratoRateHz = clip.heldVibratoRateHz
                note.heldLoopSample = clip.heldLoopSample
                if (clip.held) note.lengthSteps = clip.lengthSteps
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
                    "Volume only", "Length only", "Pan only",
                    "Held Tone only (length + bend + shape)"
                )
            ) { index ->
                carrySetting = listOf(
                    "Whole block sound", "Pitch", "Tone", "Distortion",
                    "Volume", "Length", "Pan", "Held Tone"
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
        styleButton(carryButton, DarkColors.PANEL, DarkColors.ACCENT)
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
        styleButton(deleteButton, DarkColors.RED_DARK, DarkColors.RED)
        controls.addView(deleteButton)

        val scroll = ScrollView(this)
        preserveScroll(scroll, "dialog:block:$channelIndex:${note.startStep}")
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
        if (simpleSession != null) {
            setStatus(
                "Record My Keys is recording. Tap Done to put it in the " +
                    "chart first, then Step Input can fill blocks."
            )
            return
        }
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

    // ---- Record My Keys (v2.3 simple session) ----
    // Pick a row, tap Record, play keys, tap Done: the row fills with
    // blocks. Timing runs from the tap (after the optional count-in)
    // at the project BPM, so Play is not needed first; while the loop
    // is playing, the playhead position at the start moment is kept
    // as an offset so notes land where in the loop they were played.

    private fun simpleRecordLabel(): String {
        val session = simpleSession ?: return "● Record My Keys"
        val now = SystemClock.uptimeMillis()
        if (!session.hasStarted(now)) {
            val beatMs = 60000.0 / session.bpm.coerceIn(40.0, 240.0)
            val beatsLeft = ceil(session.countInLeftMs(now) / beatMs)
                .toInt().coerceIn(1, 4)
            return "Count-in… $beatsLeft (tap to cancel)"
        }
        val bar = floor(session.elapsedSteps(now) / 16.0).toInt() + 1
        val count = session.noteCount()
        return "■ Done — Put It In The Chart " +
            "($count ${if (count == 1) "note" else "notes"} · bar $bar)"
    }

    private fun styleSimpleRecordButton(button: Button) {
        if (simpleSession != null) {
            styleButton(button, DarkColors.RED, DarkColors.RED)
        } else {
            styleButton(button, DarkColors.RED_DARK, DarkColors.RED)
        }
        button.minHeight = dp(68)
        button.minimumHeight = dp(68)
    }

    /** The big obvious Record My Keys / Done button (Pattern, Keys, pop-up). */
    private fun simpleRecordButton(textSizeSp: Float = 20f): Button {
        val button = btn(simpleRecordLabel(), textSizeSp) { toggleSimpleRecord() }
        button.setTypeface(button.typeface, Typeface.BOLD)
        button.contentDescription =
            "Record My Keys: tap, play the keys, tap Done and the chosen " +
                "row fills with blocks"
        styleSimpleRecordButton(button)
        simpleRecordButtons.add(button)
        if (simpleRecordButtons.size > 32) {
            simpleRecordButtons.subList(0, simpleRecordButtons.size - 32).clear()
        }
        return button
    }

    /** Update every live Record My Keys button in place — no rebuild,
     *  so scroll, selection and held keys are never disturbed. */
    private fun refreshSimpleRecordButtons() {
        if (simpleRecordButtons.isEmpty()) return
        val label = simpleRecordLabel()
        for (button in simpleRecordButtons) {
            if (button.text != label) {
                button.text = label
                styleSimpleRecordButton(button)
            }
        }
    }

    private fun undoTakeButton(): Button? {
        val take = lastTake ?: return null
        val button = btn("Undo Last Take (${take.notesWritten})", 17f) {
            undoLastTake()
        }
        button.contentDescription = "Undo Last Take: take the last " +
            "Record My Keys take back out of the chart"
        return button
    }

    /** Record button + Undo Last Take (when there is one) as one row. */
    private fun simpleRecordRow(heightDp: Int = 68): LinearLayout {
        val undo = undoTakeButton()
        return if (undo != null) {
            weightedButtonRow(heightDp, simpleRecordButton() to 2f, undo to 1.1f)
        } else {
            weightedButtonRow(heightDp, simpleRecordButton() to 1f)
        }
    }

    /** Row picker: which grid line Record My Keys fills. */
    private fun rowPickerButton(): Button {
        val row = selectedChannelIndex.coerceIn(0, pattern.channels.size - 1)
        val button = btn(
            "Row to fill: ${row + 1}. ${pattern.channels[row].displayName()} ▾", 17f
        ) { showRowPicker() }
        button.maxLines = 1
        button.ellipsize = TextUtils.TruncateAt.END
        return button
    }

    private fun showRowPicker() {
        val options = pattern.channels.mapIndexed { index, eachChannel ->
            (if (index == selectedChannelIndex) "▶ " else "") +
                "${index + 1}. ${eachChannel.displayName()}" +
                if (index == selectedChannelIndex) " — chosen now" else ""
        }
        showChoice(
            "Which row should Record My Keys fill? " +
                "The keys will sound like that row.",
            options
        ) { index -> selectRow(index) }
    }

    private fun selectRow(index: Int) {
        selectedChannelIndex = index.coerceIn(0, pattern.channels.size - 1)
        if (stepInputOn) stepInput.channelIndex = selectedChannelIndex
        // Scroll places are preserved across the rebuild (scroll law);
        // the chosen row comes back highlighted with ▶.
        refreshContent()
        if (keyboardPanelOpen) refreshKeyboardPanel()
        setStatus(
            "Row ${channelLabel(selectedChannelIndex)} chosen and highlighted. " +
                "Record My Keys fills this row, and the keys sound like this row."
        )
    }

    /** Plain layer-vs-replace choice, picked before recording. */
    private fun takeModeButton(): Button = btn("Take: ${takeMode.displayName} ▾", 17f) { button ->
        showChoice(
            "When you tap Done, what happens to the row?",
            TakeMode.values().map { it.plainWords }
        ) { index ->
            takeMode = TakeMode.values()[index]
            (button as? Button)?.text = "Take: ${takeMode.displayName} ▾"
            savePreferences()
            setStatus(
                if (takeMode == TakeMode.LAYER) {
                    "Take will add on top: what is already in the row stays."
                } else {
                    "Take will replace the row: the row(s) you play are " +
                        "cleared and only this take is put there. " +
                        "Undo Last Take puts the old notes back."
                }
            )
        }
    }

    /** Timing help (quantize): Light by default, Off keeps it exact. */
    private fun timingButton(): Button {
        fun shortName(strength: QuantizeStrength): String = when (strength) {
            QuantizeStrength.OFF -> "Off"
            QuantizeStrength.LIGHT -> "Light"
            QuantizeStrength.FULL -> "Full"
        }
        return btn("Timing: ${shortName(quantizeStrength)} ▾", 17f) { button ->
            showChoice(
                "Timing help: how exactly should played notes land on blocks?",
                QuantizeStrength.values().map { it.displayName }
            ) { index ->
                quantizeStrength = QuantizeStrength.values()[index]
                (button as? Button)?.text =
                    "Timing: ${shortName(quantizeStrength)} ▾"
                savePreferences()
            }
        }
    }

    /** Count-in on/off (the existing setting, reachable right here). */
    private fun countInButton(): Button =
        btn("Count-in: ${if (overdubCountIn) "Yes" else "No"} ▾", 17f) { button ->
            showChoice(
                "Count-in (one bar of clicks before recording starts)?",
                listOf("Yes — count me in", "No — start straight away")
            ) { index ->
                overdubCountIn = index == 0
                (button as? Button)?.text =
                    "Count-in: ${if (overdubCountIn) "Yes" else "No"} ▾"
                savePreferences()
            }
        }

    private fun toggleSimpleRecord() {
        if (simpleSession == null) startSimpleRecord() else finishSimpleRecord()
    }

    private fun startSimpleRecord() {
        // One recording way at a time, in plain sight.
        stepInputOn = false
        recordArm = false
        currentPassLayerId = null
        recordingNotes.clear()
        val now = SystemClock.uptimeMillis()
        val countInMs = if (overdubCountIn) SimpleRecord.countInMs(project.bpm) else 0L
        val session = SimpleRecordSession(
            bpm = project.bpm,
            patternIndex = currentPatternIndex,
            startChannelIndex = selectedChannelIndex
                .coerceIn(0, pattern.channels.size - 1),
            tappedAtMs = now,
            countInMs = countInMs
        )
        simpleSession = session
        lastSimpleBeat = -1
        if (countInMs > 0) {
            val beatMs = (60000.0 / project.bpm.coerceIn(40.0, 240.0)).toLong()
            for (beat in 0 until 4) {
                handler.postDelayed({
                    if (simpleSession === session && !session.hasStarted(
                            SystemClock.uptimeMillis()
                        )
                    ) {
                        previewNote(InstrumentId.RIM, if (beat == 0) 84 else 72)
                        refreshSimpleRecordButtons()
                    }
                }, beat * beatMs)
            }
            handler.postDelayed({
                if (simpleSession === session) {
                    captureSimpleStartOffset(session)
                    refreshSimpleRecordButtons()
                    setStatus(
                        "Go! Play the keys — they sound like row " +
                            "${channelLabel(selectedChannelIndex)} and fill it. " +
                            "Tap Done when you are finished."
                    )
                }
            }, countInMs)
            setStatus(
                "Count-in… get ready. Recording into row " +
                    "${channelLabel(session.startChannelIndex)} of " +
                    "\"${pattern.name}\" (${takeMode.displayName.lowercase()})."
            )
        } else {
            captureSimpleStartOffset(session)
            setStatus(
                "Recording! Play the keys — they sound like row " +
                    "${channelLabel(selectedChannelIndex)} and fill it in " +
                    "\"${pattern.name}\" (${takeMode.displayName.lowercase()}). " +
                    "Tap Done when you are finished."
            )
        }
        updateTransport()
        // Rebuild once so Step Input / Record labels tell the truth;
        // scroll places are preserved and no notes are held yet.
        refreshContent()
        if (keyboardPanelOpen) refreshKeyboardPanel()
        refreshSimpleRecordButtons()
    }

    /**
     * While the loop plays, remember where in the GRID recording
     * started. The playhead may be further along than one grid
     * (song mode, or Play Vocals looping a longer vocal over a
     * 32-step grid), so it wraps into this pattern's length —
     * quantize then lands notes on the right blocks of the grid.
     */
    private fun captureSimpleStartOffset(session: SimpleRecordSession) {
        val gridSteps = project.patterns.getOrNull(session.patternIndex)
            ?.lengthSteps?.coerceAtLeast(1) ?: GridLength.DEFAULT_STEPS
        session.startOffsetSteps = if (player.playing) {
            player.currentStep.mod(gridSteps.toDouble())
        } else {
            0.0
        }
    }

    private fun finishSimpleRecord(quiet: Boolean = false) {
        val session = simpleSession ?: return
        simpleSession = null
        val played = session.finish(SystemClock.uptimeMillis())
        if (played.isEmpty()) {
            if (!quiet) {
                refreshContent()
                if (keyboardPanelOpen) refreshKeyboardPanel()
                setStatus(
                    "Nothing recorded — no keys were played, so the chart " +
                        "is unchanged. Tap Record My Keys and play."
                )
            }
            refreshSimpleRecordButtons()
            return
        }
        takeCount++
        val rows = played.map { it.channelIndex }.distinct()
        val targetPattern = project.patterns.getOrNull(session.patternIndex)
        val takeName = if (rows.size == 1 && targetPattern != null) {
            val rowName = targetPattern.channels.getOrNull(rows[0])
                ?.displayName() ?: ""
            "Take $takeCount — row ${rows[0] + 1} $rowName"
        } else {
            "Take $takeCount — ${rows.size} rows"
        }
        val result = SimpleRecord.applyTake(
            project, session.patternIndex, played, session.bpm,
            takeMode, quantizeStrength, session.startOffsetSteps, takeName
        )
        if (result == null) {
            if (!quiet) setStatus("That take could not be put in the chart.")
            refreshSimpleRecordButtons()
            return
        }
        lastTake = result
        if (currentPassLayerId != null &&
            project.beatboxLayers.none { it.id == currentPassLayerId }
        ) currentPassLayerId = null
        scheduleAutosave()
        refreshSimpleRecordButtons()
        if (quiet) return
        // Show the filled chart: Pattern tab, scroll place preserved,
        // pop-up keys stay up if they were up.
        if (currentTab != Tab.PATTERN) {
            showTab(Tab.PATTERN)
        } else {
            refreshContent()
        }
        if (keyboardPanelOpen) refreshKeyboardPanel()
        val rowWords = result.channelIndices.sorted().joinToString(", ") { row ->
            "row ${row + 1} " +
                (targetPattern?.channels?.getOrNull(row)?.displayName() ?: "")
        }
        setStatus(
            "Done! ${result.notesWritten} " +
                "${if (result.notesWritten == 1) "note" else "notes"} put into " +
                "$rowWords of \"${targetPattern?.name ?: ""}\" " +
                "(${result.mode.displayName.lowercase()}). " +
                "Press Play to hear it from the chart. " +
                "Undo Last Take removes it."
        )
    }

    private fun undoLastTake() {
        val take = lastTake ?: run {
            setStatus("No take to undo yet. Record My Keys first.")
            return
        }
        lastTake = null
        SimpleRecord.undoTake(project, take)
        if (currentPassLayerId != null &&
            project.beatboxLayers.none { it.id == currentPassLayerId }
        ) currentPassLayerId = null
        scheduleAutosave()
        refreshContent()
        if (keyboardPanelOpen) refreshKeyboardPanel()
        setStatus(
            if (take.mode == TakeMode.REPLACE) {
                "Undid \"${take.layerName}\". The row is back exactly how it was."
            } else {
                "Undid \"${take.layerName}\". Earlier notes are untouched."
            }
        )
    }

    // ---- Overdub layers ----

    private fun beginOverdubPass(reason: String) {
        passCount++
        val name = "Pass $passCount — ${channelLabel(selectedChannelIndex)}"
        currentPassLayerId = Overdub.beginPass(project, name)
        setStatus(
            "Recording $name ($reason). Play over the loop — every pass adds " +
                "a layer, nothing is erased. Switch channel/sound for a new layer."
        )
    }

    private fun showLayersDialog() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        column.addView(label("Layers — play over it, layer upon layer", 20f, bold = true))
        column.addView(
            hint(
                "Easiest: pick a row, tap the big Record My Keys button, play " +
                    "the keys, tap Done — the row fills with blocks, no Play needed. " +
                    "Or turn Record ON, press Play, and play over the loop. " +
                    "Each take/pass is a layer here. Switch row or sound between " +
                    "takes to layer different sounds."
            )
        )
        val controls = LinearLayout(this)
        controls.orientation = LinearLayout.VERTICAL
        controls.addView(btn("Quantize: ${quantizeStrength.displayName} ▾", 17f) { button ->
            showChoice(
                "How exactly should played notes land on blocks?",
                QuantizeStrength.values().map { it.displayName }
            ) { index ->
                quantizeStrength = QuantizeStrength.values()[index]
                (button as? Button)?.text = "Quantize: ${quantizeStrength.displayName} ▾"
                savePreferences()
            }
        })
        controls.addView(btn("Count-in before recording: ${if (overdubCountIn) "Yes" else "No"} ▾", 17f) { button ->
            showChoice("Count-in (one bar of clicks before Play starts)?",
                listOf("Yes — count me in", "No — start straight away")) { index ->
                overdubCountIn = index == 0
                (button as? Button)?.text =
                    "Count-in before recording: ${if (overdubCountIn) "Yes" else "No"} ▾"
                savePreferences()
            }
        })
        controls.addView(btn("Metronome clicks while recording: ${if (overdubMetronome) "On" else "Off"} ▾", 17f) { button ->
            showChoice("Metronome clicks while the loop plays?",
                listOf("On", "Off")) { index ->
                overdubMetronome = index == 0
                (button as? Button)?.text =
                    "Metronome clicks while recording: ${if (overdubMetronome) "On" else "Off"} ▾"
                savePreferences()
            }
        })
        controls.addView(btn("Undo Last Pass", 17f) {
            val name = Overdub.undoLastPass(project)
            if (name == null) {
                setStatus("No passes to undo yet.")
            } else {
                if (currentPassLayerId != null &&
                    project.beatboxLayers.none { it.id == currentPassLayerId }
                ) currentPassLayerId = null
                if (lastTake != null &&
                    project.beatboxLayers.none { it.id == lastTake!!.layerId }
                ) lastTake = null
                scheduleAutosave()
                dialog.dismiss()
                refreshContent()
                setStatus("Undid \"$name\". Earlier layers are untouched.")
            }
        })
        if (project.beatboxLayers.isEmpty()) {
            controls.addView(hint("No layers yet. Record a pass and it will show here."))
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
        preserveScroll(scroll, "dialog:showLayersDialog:scroll")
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


    private fun undoEdit() {
        simpleSession = null
        lastTake = null
        if (undoStack.size < 2) {
            setStatus("Nothing to undo yet.")
            return
        }
        val current = undoStack.removeAt(undoStack.size - 1)
        redoStack.add(current)
        ResourceGuards.trimHistory(undoStack, redoStack)
        restoringUndo = true
        try {
            val restored = EngineBridge.loadProject(undoStack.last())
            project = restored
            normalizeProject(project)
            loadMediaCache()
            player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
            player.syncLivePattern(pattern)
            writeAutosaveSnapshot(undoStack.last(), sync = true)
            refreshContent()
            setStatus("Undone. Redo is in the Edit menu.")
        } catch (e: Exception) {
            setStatus("Undo failed: ${e.message}")
        } finally {
            restoringUndo = false
        }
    }

    private fun redoEdit() {
        simpleSession = null
        lastTake = null
        val snapshot = redoStack.removeLastOrNull() ?: run {
            setStatus("Nothing to redo.")
            return
        }
        undoStack.add(snapshot)
        ResourceGuards.trimHistory(undoStack, redoStack)
        restoringUndo = true
        try {
            project = EngineBridge.loadProject(snapshot)
            normalizeProject(project)
            loadMediaCache()
            player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
            player.syncLivePattern(pattern)
            writeAutosaveSnapshot(snapshot, sync = true)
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
                "Load From Other Places", "Export WAV / M4A / MP3",
                "Export MIDI / Stems / Project", "Project tab (all file things)"
            )) { index ->
                when (index) {
                    0 -> saveProjectToFile()
                    1 -> showLoadChoice()
                    2 -> replaceProject(
                        ProjectFactory.emptyProject(),
                        "New empty song. Tap squares on the Pattern tab, or load a loop."
                    )
                    3 -> replaceProject(
                        try { DemoProject.create() } catch (e: Exception) {
                            ProjectFactory.emptyProject()
                        },
                        "Demo song loaded. Press Play to hear it, pull it apart to learn."
                    )
                    4 -> showTemplates()
                    5 -> showLoadFromMenu()
                    6, 7, 8 -> showTab(Tab.MENU)
                }
            }
            "Edit" -> showChoice("Edit", listOf(
                "Undo", "Redo", "Step Input — keys fill blocks",
                "Carry a block sound (hold a block first)",
                "Layers / Overdub", "Groove: swing + humanize",
                "Automation lanes (draw curves)", "Chord stamp / arpeggiator",
                "Fill / roll / velocity paint"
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
                }
            }
            "View" -> showChoice("View", listOf(
                "Pattern (channel rack)", "Keys", "Piano Roll", "Playlist",
                "Instruments", "Effects", "Vocals", "Loops", "Mixer", "DJ Decks", "Project",
                "Theme: ${DarkColors.themeName}", "Pop-up keyboard on/off"
            )) { index ->
                when (index) {
                    11 -> showChoice("Choose the look", DarkColors.THEMES) { themeIndex ->
                        DarkColors.applyTheme(DarkColors.THEMES[themeIndex])
                        savePreferences()
                        rebuildUi()
                        setStatus("Look changed to ${DarkColors.themeName}.")
                    }
                    12 -> toggleKeyboardPanel()
                    else -> showTab(Tab.values()[index])
                }
            }
            "Tools" -> showChoice("Tools", listOf(
                "Beatbox It — mouth beat to blocks",
                "Shape Sound (main sound for chosen channel)",
                "Add Channel", "Automation lanes (draw curves)",
                "Groove: swing + humanize", "Mastering + loudness",
                "Sections + time signature", "Vocal rack (all voice effects)",
                "Pitch Correction + cleanup", "Performance pads (launch patterns)"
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
                }
            }
            else -> showChoice("Help", listOf(
                "Guided tour (5 quick steps)", "About and Licences",
                "Email / report a problem: zoeflapjacks@gmail.com",
                "Voice safety (read before screaming)"
            )) { index ->
                when (index) {
                    0 -> showGuidedTour(0)
                    1 -> showAbout()
                    2 -> reportProblem()
                    3 -> showVoiceSafety()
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
            "1 of 5: Press Play (top) to hear the pattern. Tap squares to change the beat — or pick a row, tap Record My Keys, play the keys, tap Done, and the row fills itself.",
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
            replaceProject(template, "Starter song loaded: ${template.name}. Press Play, then make it yours.")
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
            styleButton(pad, DarkColors.PANEL, DarkColors.channelColor(index))
            rowLayout?.addView(
                pad,
                LinearLayout.LayoutParams(0, dp(96), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
            )
        }
        val scroll = ScrollView(this)
        preserveScroll(scroll, "dialog:showPerformancePads:scroll")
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
        title: String, hintText: String, build: (LinearLayout, Dialog) -> Unit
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
        preserveScroll(scroll, "dialog:simple:$title")
        scroll.addView(controls)
        column.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        column.addView(btn("Close", 18f) {
            dialog.dismiss(); scheduleAutosave(); refreshContent()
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
            val laneView = com.bunny.darktonedawlite.ui.AutomationView(this)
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
                }, "darktonedaw-master-check").apply { isDaemon = true }.start()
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
                showChoice("Label which bar?", (1..SONG_BARS).map { "Bar $it" }) { barIndex ->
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
                // Under the audio lock: see loadLoop.
                player.withAudioLock { project.patterns.add(copy) }
                selectPattern(project.patterns.size - 1)
                scheduleAutosave(); dialog.dismiss(); refreshContent()
                setStatus("Pattern duplicated as \"${copy.name}\" — edit it without changing the original.")
            })
        }
    }


    /** Full vocal rack: every knob adjustable, plain words. */

    /**
     * The voice-shaping macro sliders, built ONCE here and used by
     * the Vocals page, the Adjust Voice panel and the full vocal
     * panel on the Grid (v2.3.6) — the same boxes everywhere, so
     * the Grid can never be missing a Vocals-page adjustment.
     * Every move is applied immediately: the engine reads the
     * row's settings every audio block, so the change is heard
     * right there with the music, no apply button, no restart.
     */
    private fun vocalMacroViews(includeDistortion: Boolean): List<View> {
        val views = mutableListOf<View>()
        fun macro(name: String, get: () -> Float, set: (Float) -> Unit,
                  help: String) {
            views.add(sliderRow(
                name, (get() * 100).roundToInt(), { "$it%" }
            ) {
                set(it / 100f)
                applyVocalTweaksToClip()
            })
            views.add(hint(help))
        }
        macro("Cluster", { vocalParams.cluster },
            { vocalParams.cluster = it },
            "Cluster: how strong the pitched copies above and below your voice are.")
        macro("Monster", { vocalParams.monster },
            { vocalParams.monster = it },
            "Monster: adds a deep copy an octave below, for a bigger, darker voice.")
        macro("Grit", { vocalParams.grit }, { vocalParams.grit = it },
            "Grit: distortion and bite.")
        macro("Metal", { vocalParams.metal }, { vocalParams.metal = it },
            "Metal: robotic ring-mod and crushed, crunchy edges.")
        if (includeDistortion) {
            macro("Distortion", { vocalParams.distortionAmount },
                { vocalParams.distortionAmount = it },
                "Distortion: extra crunch on top of the preset.")
        }
        macro("Space (reverb / delay)", { vocalParams.space },
            { vocalParams.space = it },
            "Space: echo and dark reverb around the voice.")
        // Each effect its own knob (3.22), heard live. Until moved,
        // a knob follows the preset; moving it takes over just
        // that one effect. The slider starts at the preset amount.
        fun ownKnob(name: String, effective: () -> Float,
                    set: (Float) -> Unit, help: String) {
            views.add(sliderRow(
                name, (effective().coerceIn(0f, 1f) * 100).roundToInt(),
                { "$it%" }
            ) {
                set(it / 100f)
                applyVocalTweaksToClip()
            })
            views.add(hint(help))
        }
        ownKnob("Chorus",
            { if (vocalParams.chorusAmount >= 0f) vocalParams.chorusAmount
              else VocalChain.configFor(vocalPreset).chorusMix },
            { vocalParams.chorusAmount = it },
            "Chorus: thickens the voice like several voices at once. " +
                "Its own knob — move it and only the chorus changes.")
        ownKnob("Reverb",
            { if (vocalParams.reverbAmount >= 0f) vocalParams.reverbAmount
              else vocalParams.space },
            { vocalParams.reverbAmount = it },
            "Reverb: the dark room around the voice, on its own knob " +
                "separate from delay.")
        ownKnob("Delay / Echo",
            { if (vocalParams.delayAmount >= 0f) vocalParams.delayAmount
              else vocalParams.space },
            { vocalParams.delayAmount = it },
            "Delay / Echo: repeats of your voice in time with the " +
                "tempo, on its own knob separate from reverb.")
        ownKnob("Ring Mod (robot metal)",
            { if (vocalParams.ringModAmount >= 0f) vocalParams.ringModAmount
              else (vocalParams.metal *
                  VocalChain.configFor(vocalPreset).metalScale / 0.45f)
                  .coerceIn(0f, 1f) },
            { vocalParams.ringModAmount = it },
            "Ring Mod: metallic robot clang, on its own knob " +
                "separate from bitcrush.")
        ownKnob("Bitcrush (crunchy digital)",
            { if (vocalParams.bitcrushAmount >= 0f) vocalParams.bitcrushAmount
              else (vocalParams.metal *
                  VocalChain.configFor(vocalPreset).metalScale / 0.45f)
                  .coerceIn(0f, 1f) },
            { vocalParams.bitcrushAmount = it },
            "Bitcrush: crushed, crunchy digital edges, on its own " +
                "knob separate from ring mod.")
        views.add(btn(
            "Distortion kind: ${vocalParams.distortionType.displayName} ▾", 17f
        ) { button ->
            showChoice("Vocal distortion kind",
                com.bunny.darktonedawlite.engine.DistortionType.values()
                    .map { it.displayName }) { index ->
                vocalParams.distortionType =
                    com.bunny.darktonedawlite.engine.DistortionType
                        .values()[index]
                (button as? Button)?.text =
                    "Distortion kind: " +
                        "${vocalParams.distortionType.displayName} ▾"
                applyVocalTweaksToClip()
            }
        })
        views.add(hint(
            "Distortion kind: fuzz, crunch, harsh clip, bitcrush, " +
                "wavefold and more — pick the flavour, the Distortion " +
                "slider sets how much. Heard live. Every knob here can " +
                "be baked into a layer with Effect Layers above."
        ))
        macro("Pitch Fix strength",
            { vocalParams.correctionStrength },
            { vocalParams.correctionStrength = it },
            "Pitch Fix / Tune: snaps your note to the song key " +
                "(key and scale are in the Vocal Rack). 0 = off.")
        macro("Pitch Fix speed (natural → hard-tune robot)",
            { vocalParams.correctionSpeed },
            { vocalParams.correctionSpeed = it },
            "Left = natural, smooth tuning. Right = hard-tune robot, " +
                "instant snap. Heard live; stackable and bakeable.")
        macro("Words", { EngineBridge.getWords(vocalParams) },
            { EngineBridge.setWords(vocalParams, it) },
            "Words: how clear and understandable your words stay. " +
                "Higher keeps the words clear; lower lets the effect swallow them more.")
        return views
    }

    /**
     * Every Vocal Rack box, built ONCE here and used by the Vocal
     * Rack pop-up AND inline in the full vocal panel on the Grid
     * (v2.3.6) — pitch correction, cleanup, EQ, formant,
     * distortion kind, harmonizer, vocoder, flanger, phaser,
     * telephone, megaphone, whisper, growl, stutter, reverse.
     * Every knob applies immediately and is heard live with the
     * music while it plays — no apply button, no restart.
     */
    private fun vocalRackControlViews(): List<View> {
        val params = vocalParams
        val views = mutableListOf<View>()
            fun pct(name: String, get: () -> Float, set: (Float) -> Unit) {
                views.add(sliderRow(
                    name, (get() * 100).roundToInt(), { "$it%" }
                ) { set(it / 100f); applyVocalTweaksToClip() })
            }
            views.add(label("Pitch Fix / Tune (snap to the song key)", 18f, bold = true))
            pct("Pitch Fix strength (how hard it snaps)", { params.correctionStrength }) {
                params.correctionStrength = it
            }
            pct("Pitch Fix speed (natural → hard-tune robot)", { params.correctionSpeed }) {
                params.correctionSpeed = it
            }
            views.add(btn(
                "Key: ${Names.ROOT_NAMES[params.correctionKey]} " +
                    "${if (params.correctionMinor) "Minor" else "Major"} ▾", 17f
            ) { button ->
                showChoice("Pitch Fix: song key and scale",
                    Names.ROOT_NAMES.flatMap { listOf("$it Minor", "$it Major") }
                ) { index ->
                    params.correctionKey = index / 2
                    params.correctionMinor = index % 2 == 0
                    (button as? Button)?.text =
                        "Key: ${Names.ROOT_NAMES[params.correctionKey]} " +
                            "${if (params.correctionMinor) "Minor" else "Major"} ▾"
                    applyVocalTweaksToClip()
                }
            })
            views.add(btn("Pitch Fix mode: Natural / Hard-Tune Robot ▾", 17f) {
                showChoice("Pitch Fix / Tune mode", listOf(
                    "Natural (gentle, keeps voice size)", "Gentle Tune", "Hard-Tune Robot (instant snap)", "Emo Clean Tune"
                )) { index ->
                    when (index) {
                        0 -> { params.correctionStrength = 0.5f; params.correctionSpeed = 0.25f; params.correctionKeepFormant = true }
                        1 -> { params.correctionStrength = 0.75f; params.correctionSpeed = 0.55f; params.correctionKeepFormant = true }
                        2 -> { params.correctionStrength = 1f; params.correctionSpeed = 0.98f; params.correctionKeepFormant = false }
                        3 -> { params.correctionStrength = 0.35f; params.correctionSpeed = 0.2f; params.correctionKeepFormant = true }
                    }
                    applyVocalTweaksToClip()
                    setStatus("Pitch Fix mode set — heard live. Close and reopen to see sliders.")
                }
            })
            views.add(btn(
                "Pitch Fix keep voice size (formant): " +
                    "${if (params.correctionKeepFormant) "Yes" else "No"} ▾", 17f
            ) { button ->
                showChoice("Keep voice size while Pitch Fix tunes?",
                    listOf("Yes — keep my voice size", "No — let it shift")) { index ->
                    params.correctionKeepFormant = index == 0
                    (button as? Button)?.text =
                        "Pitch Fix keep voice size (formant): " +
                            "${if (params.correctionKeepFormant) "Yes" else "No"} ▾"
                    applyVocalTweaksToClip()
                }
            })
            views.add(hint(
                "Pitch Fix / Tune snaps your note to the song key above. " +
                    "Strength = how hard it snaps, Speed = natural and " +
                    "smooth or hard-tune robot. It works live, as a layer " +
                    "in Effect Layers, and baked into a take."
            ))
            views.add(label("Cleanup", 18f, bold = true))
            pct("Noise gate", { params.gateAmount }) { params.gateAmount = it }
            pct("De-esser (tame harsh S sounds)", { params.deEss }) { params.deEss = it }
            pct("Breath reducer", { params.breathReduce }) { params.breathReduce = it }
            pct("Hum remover (50/60 Hz)", { params.humRemove }) { params.humRemove = it }
            pct("Mouth-click reducer", { params.clickReduce }) { params.clickReduce = it }
            views.add(btn("Cleanup EQ preset ▾", 17f) {
                showChoice("Vocal EQ preset", listOf(
                    "Clean Vocal", "Bright Pop", "Warm", "Podcast-ish"
                )) { index ->
                    params.toneEq = listOf(0.1f, 0.45f, -0.3f, 0.25f)[index]
                    applyVocalTweaksToClip()
                    setStatus("EQ preset applied as tone shaping.")
                }
            })
            views.add(btn(
                "Loudness normalize: ${if (params.normalize) "Yes" else "No"} ▾", 17f
            ) { button ->
                showChoice("Normalize vocal loudness?", listOf("Yes", "No")) { index ->
                    params.normalize = index == 0
                    (button as? Button)?.text =
                        "Loudness normalize: ${if (params.normalize) "Yes" else "No"} ▾"
                    applyVocalTweaksToClip()
                }
            })
            views.add(label("Shape the voice more", 18f, bold = true))
            views.add(sliderRow(
                "Pitch (higher / lower)",
                ((params.pitchShift + 12) / 24 * 100).roundToInt(),
                { percent ->
                    val semis = (percent / 100.0 * 24 - 12).roundToInt()
                    when {
                        semis > 0 -> "+$semis higher"
                        semis < 0 -> "$semis lower"
                        else -> "Normal"
                    }
                }
            ) { percent ->
                params.pitchShift = (percent / 100.0 * 24 - 12).roundToInt().toDouble()
                applyVocalTweaksToClip()
            })
            views.add(sliderRow(
                "Formant (voice size, separate from Pitch)",
                ((params.formantShift + 6) / 12 * 100).roundToInt(),
                { percent ->
                    val semis = (percent / 100.0 * 12 - 6).roundToInt()
                    if (semis == 0) "Normal" else "%+d".format(semis)
                }
            ) { percent ->
                params.formantShift = (percent / 100.0 * 12 - 6).roundToInt().toDouble()
                applyVocalTweaksToClip()
            })
            views.add(hint("Formant is approximated with tone shaping in this version."))
            pct("Breathiness (air)", { params.breathiness }) {
                params.breathiness = it
            }
            pct("Voice Pitcher Mix (effect / original)", { params.pitcherMix }) {
                params.pitcherMix = it
            }
            views.add(sliderRow(
                "Tone (darker / brighter)",
                ((params.toneEq + 1) * 50).roundToInt(),
                { percent ->
                    when {
                        percent < 45 -> "Darker"
                        percent > 55 -> "Brighter"
                        else -> "Original"
                    }
                }
            ) { percent ->
                params.toneEq = (percent / 50f - 1f).coerceIn(-1f, 1f)
                applyVocalTweaksToClip()
            })
            pct("Extra distortion", { params.distortionAmount }) {
                params.distortionAmount = it
            }
            views.add(btn(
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
            views.add(label("Effects", 18f, bold = true))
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
            views.add(btn(
                "Reverse vocal: ${if (params.reverse) "Yes" else "No"} ▾", 17f
            ) { button ->
                showChoice("Play the vocal backwards?", listOf("Yes", "No")) { index ->
                    params.reverse = index == 0
                    (button as? Button)?.text =
                        "Reverse vocal: ${if (params.reverse) "Yes" else "No"} ▾"
                    applyVocalTweaksToClip()
                }
            })
            views.add(btn("Voice safety — read before screaming", 17f) {
                showVoiceSafety()
            })
            views.add(hint(
                "Takes: record again to keep another take; punch-in by " +
                    "recording over one section. Latency calibration is " +
                    "right above; the input meter shows while recording."
            ))
            views.add(btn(
                "Latency calibration: ${project.vocalLatencyMs.roundToInt()} ms ▾", 17f
            ) { button ->
                showChoice(
                    "If vocals land late, nudge them earlier. How much?",
                    listOf("0 ms (off)", "50 ms", "100 ms", "150 ms", "200 ms", "300 ms")
                ) { index ->
                    project.vocalLatencyMs =
                        listOf(0.0, 50.0, 100.0, 150.0, 200.0, 300.0)[index]
                    (button as? Button)?.text =
                        "Latency calibration: ${project.vocalLatencyMs.roundToInt()} ms ▾"
                    scheduleAutosave()
                    setStatus("Vocal timing nudge set to ${project.vocalLatencyMs.roundToInt()} ms. It applies from the next vocal block that starts — playback keeps going, no restart.")
                }
            })
        return views
    }


    /**
     * Big plain Vocal Music Match button (3.25), same everywhere
     * it appears: Vocals tab, grid vocal panel, Adjust Voice.
     * One tap syncs/tunes/tones the vocal to the music; every
     * slider still adjusts it afterwards.
     */
    private fun vocalMusicMatchButton(reopen: () -> Unit): Button {
        val button = btn("Vocal Music Match", 21f) {
            runVocalMusicMatch(reopen)
        }
        button.setTypeface(button.typeface, Typeface.BOLD)
        button.minHeight = dp(72)
        button.minimumHeight = dp(72)
        button.contentDescription = "Vocal Music Match: line the " +
            "vocal up with the beat, tune it to the song key, and " +
            "match its tone, reverb and level to the music. You " +
            "can still adjust everything after."
        return button
    }

    private fun runVocalMusicMatch(reopen: () -> Unit) {
        val track = selectedVocalTrack()
        captureVoiceUndo()
        pushGridUndoSnapshot()
        val result = VocalMusicMatch.apply(
            project, track, vocalPreset, vocalParams,
            currentUserPresetName
        )
        if (!result.applied) {
            setStatus(result.reason)
            return
        }
        // The sliders now shape the match layer on top.
        stackEditIndex = track.effectStack.lastIndex
        vocalPreset = VocalPreset.CLEAN
        vocalParams = result.params!!.copy()
        currentUserPresetName = VocalMusicMatch.LAYER_NAME
        applyVocalTweaksToClip()
        savePreferences()
        scheduleAutosave()
        player.refreshVocals(vocalAudio)
        reopen()
        val profile = result.profile!!
        val keyPart = if (profile.melodicNotes > 0) {
            "Pitch Fix tuned to the song key, ${profile.keyName()}"
        } else {
            "no melody notes in the music yet, so Pitch Fix kept " +
                "its key, ${profile.keyName()}"
        }
        val timingPart = when {
            result.clipsAligned == 0 ->
                "record a vocal and it will line up with the beat"
            result.clipsMoved == 0 ->
                "${result.clipsAligned} vocal " +
                "${if (result.clipsAligned == 1) "block was" else "blocks were"} " +
                "already on the beat"
            else ->
                "${result.clipsMoved} vocal " +
                "${if (result.clipsMoved == 1) "block" else "blocks"} " +
                "snapped to the beat"
        }
        setStatus(
            "Vocal Music Match done: $timingPart, $keyPart, and " +
                "tone, reverb and level matched to the music. It is " +
                "a new layer on top — move any slider to adjust it, " +
                "bypass or remove the layer, or Undo to put it " +
                "back. Your original recording is unchanged."
        )
    }

    /** Big plain Voice Pitcher button, same everywhere it appears. */
    private fun voicePitcherButton(): Button {
        val button = btn(
            "🎤 Voice Pitcher — Feminine / Masculine / Childlike / " +
                "Monster + full chain ▾", 19f
        ) { showVoicePitcherPanel() }
        button.minHeight = dp(64)
        return button
    }

    /**
     * Voice Pitcher panel (3.24): pitch + formant moved together
     * (Feminine, Masculine, Childlike, Monster, Robot and harsh
     * aggrotech / hellektro / industrial variants), with ALL the
     * other adjustments in this one place — Pitch, Formant,
     * Breathiness, Mix, scream/shriek amount, distortion kind and
     * drive, cluster, monster, grit, metal, chorus, reverb, delay,
     * ring-mod, bitcrush, EQ/tone, gate, Pitch Fix and the rest of
     * the Vocal Rack. Every knob is its own live control: play the
     * vocal and move sliders, heard right away. The sound can be
     * added as an Effect Layer on top and baked into a new take,
     * original kept, and it saves with the song.
     */
    private fun showVoicePitcherPanel() {
        captureVoiceUndo()
        simpleDialog(
            "🎤 Voice Pitcher",
            "Pick a starting sound, then move any slider while the " +
                "vocal plays — every change is heard right away. " +
                "Pitch moves the note higher/lower. Formant changes " +
                "the size of the voice. Breathiness adds air. Mix " +
                "blends your original voice back in. The full chain " +
                "is here too: scream/shriek, distortion kind and " +
                "drive, chorus, reverb, delay, ring-mod, bitcrush, " +
                "EQ/tone, gate and Pitch Fix. Add it as a layer on " +
                "top of other effects, or bake it into a new take — " +
                "your original recording is never changed."
        ) { controls, dialog ->
            controls.addView(label(
                "Now: ${currentUserPresetName ?: Names.vocalPreset(vocalPreset)}",
                18f, bold = true))
            controls.addView(hint(Names.vocalPresetDescription(vocalPreset)))
            controls.addView(label("Voice Pitcher sounds", 18f, bold = true))
            val pitcherPresets = VoicePitcher.presets
            var i = 0
            while (i < pitcherPresets.size) {
                val first = pitcherPresets[i]
                val second = pitcherPresets.getOrNull(i + 1)
                fun presetButton(preset: VocalPreset): Button {
                    val b = btn(VoicePitcher.shortName(preset), 18f) {
                        captureVoiceUndo()
                        vocalPreset = preset
                        vocalParams = VocalChain.paramsFor(preset)
                        currentUserPresetName = null
                        applyVocalTweaksToClip()
                        savePreferences()
                        scheduleAutosave()
                        dialog.dismiss()
                        showVoicePitcherPanel()
                        setStatus(
                            "${Names.vocalPreset(preset)} — play the " +
                                "vocal and move any slider, heard live. " +
                                "Presets are starting points only.")
                    }
                    b.minHeight = dp(60)
                    return b
                }
                if (second != null) {
                    controls.addView(row(
                        presetButton(first), presetButton(second)))
                } else {
                    controls.addView(presetButton(first))
                }
                i += 2
            }
            controls.addView(btn("▶ Play Vocal With Effect", 18f) {
                val fileName = lastVocalFile
                if (fileName == null) {
                    setStatus(
                        "Record your voice first, then you can hear " +
                            "it with the Voice Pitcher.")
                } else {
                    playVocalWithChain(
                        fileName, { vocalPreset }, { vocalParams })
                }
            })
            controls.addView(stopVocalsButton())
            controls.addView(label(
                "Voice Pitcher sliders", 18f, bold = true))
            controls.addView(sliderRow(
                "Voice Pitcher Pitch (higher / lower)",
                ((vocalParams.pitchShift + 12) / 24 * 100).roundToInt(),
                { percent ->
                    val semis = (percent / 100.0 * 24 - 12).roundToInt()
                    when {
                        semis > 0 -> "+$semis higher"
                        semis < 0 -> "$semis lower"
                        else -> "Normal"
                    }
                }
            ) { percent ->
                vocalParams.pitchShift =
                    (percent / 100.0 * 24 - 12).roundToInt().toDouble()
                applyVocalTweaksToClip()
            })
            controls.addView(sliderRow(
                "Voice Pitcher Formant (voice size)",
                ((vocalParams.formantShift + 6) / 12 * 100).roundToInt(),
                { percent ->
                    val semis = (percent / 100.0 * 12 - 6).roundToInt()
                    when {
                        semis > 0 -> "+$semis smaller / sharper"
                        semis < 0 -> "$semis bigger / deeper"
                        else -> "Normal size"
                    }
                }
            ) { percent ->
                vocalParams.formantShift =
                    (percent / 100.0 * 12 - 6).roundToInt().toDouble()
                applyVocalTweaksToClip()
            })
            controls.addView(hint(
                "Formant is approximated with tone shaping in this " +
                    "version. Pitch and Formant together are what " +
                    "make a voice sound higher and smaller, or " +
                    "lower and bigger."))
            controls.addView(sliderRow(
                "Breathiness (air)",
                (vocalParams.breathiness * 100).roundToInt(),
                { "$it%" }
            ) { percent ->
                vocalParams.breathiness = percent / 100f
                applyVocalTweaksToClip()
            })
            controls.addView(hint(
                "Breathiness: adds soft air around the voice, " +
                    "following your singing. 0 = none."))
            controls.addView(sliderRow(
                "Voice Pitcher Mix (effect / original)",
                (vocalParams.pitcherMix * 100).roundToInt(),
                { percent ->
                    when {
                        percent >= 100 -> "Full effect"
                        percent <= 0 -> "Original voice"
                        else -> "$percent% effect"
                    }
                }
            ) { percent ->
                vocalParams.pitcherMix = percent / 100f
                applyVocalTweaksToClip()
            })
            controls.addView(sliderRow(
                "Scream / Shriek amount",
                (vocalParams.distortionAmount * 100).roundToInt(),
                { "$it%" }
            ) { percent ->
                // One big scream knob: distortion drive + grit
                // together. Both still have their own sliders
                // below for fine shaping.
                vocalParams.distortionAmount = percent / 100f
                vocalParams.grit = (percent / 100f * 0.9f)
                    .coerceIn(0f, 1f)
                applyVocalTweaksToClip()
            })
            controls.addView(hint(
                "Scream / Shriek amount: how torn and harsh the " +
                    "voice gets. Distortion kind and drive, Grit, " +
                    "Cluster and Metal below shape it further."))
            controls.addView(sliderRow(
                "EQ / Tone (darker / brighter)",
                ((vocalParams.toneEq + 1) * 50).roundToInt(),
                { percent ->
                    when {
                        percent < 45 -> "Darker"
                        percent > 55 -> "Brighter"
                        else -> "Original"
                    }
                }
            ) { percent ->
                vocalParams.toneEq =
                    (percent / 50f - 1f).coerceIn(-1f, 1f)
                applyVocalTweaksToClip()
            })
            controls.addView(label(
                "Full chain — every effect its own knob, heard live",
                18f, bold = true))
            controls.addView(hint(
                "Cluster, Monster, Grit, Metal, Distortion amount " +
                    "and kind, Space, Chorus, Reverb, Delay/Echo, " +
                    "Ring Mod, Bitcrush, Pitch Fix and Words:"))
            for (view in vocalMacroViews(includeDistortion = true)) {
                controls.addView(view)
            }
            controls.addView(label(
                "More chain — Pitch Fix, cleanup, gate and effects",
                18f, bold = true))
            controls.addView(hint(
                "Pitch Fix strength/speed/key, noise gate, " +
                    "de-esser, breath and hum cleanup, Pitch, " +
                    "Formant, Tone, harmonizer, vocoder, flanger, " +
                    "phaser, telephone, megaphone, whisper, growl, " +
                    "stutter and reverse — all here, all live. " +
                    "Compression is built into each sound's chain."))
            for (view in vocalRackControlViews()) controls.addView(view)
            controls.addView(label(
                "Layer it and bake it", 18f, bold = true))
            controls.addView(btn(
                "＋ Add This Voice Pitcher Sound As A Layer On Top",
                18f
            ) {
                val track = selectedVocalTrack()
                val name = currentUserPresetName
                    ?: Names.vocalPreset(vocalPreset)
                if (VocalStack.addLayer(
                        track.effectStack, name,
                        vocalPreset, vocalParams)) {
                    stackEditIndex = track.effectStack.lastIndex
                    applyVocalTweaksToClip()
                    scheduleAutosave()
                    setStatus(
                        "$name added as Layer " +
                            "${track.effectStack.size}, on top. " +
                            "Move, bypass or remove it in Effect " +
                            "Layers, add more on top, or bake.")
                } else {
                    setStatus(
                        "That is ${VocalStack.MAX_LAYERS} layers — " +
                            "bake them into a new take, then add " +
                            "more on the baked take.")
                }
            })
            controls.addView(btn(
                "✔ Apply / Bake Into A New Vocal Take", 18f
            ) {
                bakeStackAsNewTake(selectedVocalTrack()) {
                    dialog.dismiss()
                    showVoicePitcherPanel()
                }
            })
            controls.addView(hint(
                "Bake cooks the whole stack into a NEW take; the " +
                    "original stays in the song, muted. Settings " +
                    "save with the song; old songs load as before."))
        }
    }

    /** Add a Voice Pitcher preset as a new layer on top of a track. */
    private fun addVoicePitcherLayerOnTop(
        track: VocalTrack, reopen: () -> Unit
    ) {
        if (track.effectStack.size >= VocalStack.MAX_LAYERS) {
            setStatus("That is ${VocalStack.MAX_LAYERS} layers — " +
                "bake them into a new take, then add more.")
            return
        }
        showChoice(
            "Add Voice Pitcher layer on top",
            VoicePitcher.presets.map { Names.vocalPreset(it) }
        ) { index ->
            val preset = VoicePitcher.presets[index]
            val params = VocalChain.paramsFor(preset)
            if (track.effectStack.isEmpty()) {
                VocalStack.addLayer(
                    track.effectStack,
                    currentUserPresetName
                        ?: Names.vocalPreset(vocalPreset),
                    vocalPreset, vocalParams)
            }
            val name = Names.vocalPreset(preset)
            if (!VocalStack.addLayer(
                    track.effectStack, name, preset, params)) {
                setStatus("Layer list is full — bake first.")
                return@showChoice
            }
            stackEditIndex = track.effectStack.lastIndex
            vocalPreset = preset
            vocalParams = params.copy()
            currentUserPresetName = null
            applyVocalTweaksToClip()
            scheduleAutosave()
            reopen()
            setStatus(
                "$name added on top as Layer " +
                    "${track.effectStack.size}. The sliders shape " +
                    "this layer — open Voice Pitcher to tweak it " +
                    "with the full chain, heard live.")
        }
    }

    private fun showVocalRackDialog() {
        captureVoiceUndo()
        simpleDialog(
            "Vocal Rack — every voice effect",
            "Preset: ${Names.vocalPreset(vocalPreset)}. Pitch, Tone and the " +
                "Cluster / Monster / Grit / Metal / Space / Words sliders are " +
                "with the other voice boxes; everything else lives here. " +
                "Every knob applies immediately and is heard live while " +
                "the vocal plays with the music — no apply button, " +
                "no restarting playback."
        ) { controls, _ ->
            for (view in vocalRackControlViews()) controls.addView(view)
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
    private fun previewNote(instrument: InstrumentId, midi: Int, channelIndex: Int = -1) {
        player.syncLivePattern(pattern)
        player.liveNoteOn(instrument, midi, 0.9f, channelIndex)
        handler.postDelayed({ player.liveNoteOff(instrument, midi) }, 450)
    }

    private fun channelLabel(index: Int): String {
        val ch = pattern.channels.getOrNull(index) ?: return "Channel ${index + 1}"
        val loaded = if (ch.sampleFileName != null) " — loaded: ${ch.sampleDisplayName}" else ""
        return "${index + 1}. ${ch.displayName()}$loaded"
    }

    private fun cpuHintText(): String {
        val cpu = player.cpuPercent
        val rows = pattern.channels.size
        val manyRows = if (rows >= 40) {
            " You have $rows rows — add as many as you want, " +
                "nothing is blocked; muting or freezing a row " +
                "helps if it crackles."
        } else ""
        return when {
            cpu > 85f -> "Phone load: ${cpu.roundToInt()}% — struggling. " +
                "Mute some channels, or freeze a heavy channel to audio " +
                "(Shape Sound → Freeze) to save power." + manyRows
            cpu > 65f -> "Phone load: ${cpu.roundToInt()}% — working hard. " +
                "If it crackles, mute a channel or freeze one to audio." + manyRows
            else -> "Phone load: ${cpu.roundToInt()}% — comfortable." + manyRows
        }
    }

    // =====================================================================
    // Project helpers: normalise, autosave, preferences, vocal cache
    // =====================================================================

    private fun normalizeProject(target: Project) {
        // Vocals live on the grid: at least 3 vocal rows, always.
        // Old songs gain the extra rows here; takes/pattern stay.
        VocalGridRows.ensureDefaultRows(target)
        if (target.patterns.isEmpty()) {
            target.patterns.add(ProjectFactory.emptyPattern("Pattern 1"))
        }
        // Channel rows are song-wide: every pattern has the same
        // number of rows, so a row means the same sound everywhere.
        // Rows are uncapped (v2.3.4): normalising only PADS shorter
        // patterns with empty rows — it never removes or truncates
        // a row, however many the song has.
        // Bunny's law: a saved grid length is preserved EXACTLY on
        // load/restore (16 stays 16, 32 stays 32, even an odd
        // imported length stays). Grid length only ever changes
        // when she picks a new one by hand.
        val rowCount = ChannelRows.normalizeRows(target)
        target.blocks.removeAll { it.patternIndex !in target.patterns.indices }
        target.bpm = target.bpm.coerceIn(40.0, 240.0)
        currentPatternIndex = currentPatternIndex.coerceIn(0, target.patterns.size - 1)
        selectedChannelIndex = selectedChannelIndex.coerceIn(0, rowCount - 1)
    }

    /**
     * Pad a pattern (e.g. a loaded loop) to the song's channel-row
     * count. Never removes a row and never changes its length:
     * notes are never silently thrown away. If the loop has more
     * rows than the song, the other patterns gain empty rows so a
     * row still means the same sound everywhere.
     */
    private fun padPatternToSongRows(target: Pattern) {
        ChannelRows.padPatternToSongRows(project, target)
    }

    private fun autosaveFile(): File = File(filesDir, "autosave.json")

    private fun loadInitialProject(): Project {
        // Her autosaved song first, its backup second. A broken or
        // half-written autosave must never silently become a
        // different (demo) song — that is work lost.
        val file = autosaveFile()
        val loaded = AtomicSave.readFirstGood(
            listOf(file, AtomicSave.backupOf(file))
        ) { text -> EngineBridge.loadProject(text) }
        if (loaded != null) return loaded
        return try {
            DemoProject.create()
        } catch (e: Exception) {
            ProjectFactory.emptyProject()
        }
    }

    private fun autosave(syncWrite: Boolean = false) {
        try {
            val snapshot = EngineBridge.saveProject(project)
            if (!restoringUndo) {
                val now = System.currentTimeMillis()
                if (now - lastUndoSnapshotAt > 2500) {
                    if (undoStack.lastOrNull() != snapshot) {
                        undoStack.add(snapshot)
                        redoStack.clear()
                        // Count AND total size (v2.3.9): 30 whole-
                        // song snapshots of a big song retained
                        // tens of megabytes in a long session.
                        ResourceGuards.trimHistory(undoStack, redoStack)
                    }
                    lastUndoSnapshotAt = now
                }
            }
            // Nothing changed since the last write: skip the disk
            // work entirely (navigation flushes hit this a lot).
            if (snapshot != lastAutosaveSnapshot) {
                writeAutosaveSnapshot(snapshot, sync = syncWrite)
            }
            if (::savedText.isInitialized) savedText.text = "Saved ✓"
        } catch (t: Throwable) {
            // Autosave must never crash the app on the way out:
            // Throwable, so an OutOfMemoryError cannot kill it.
            if (::savedText.isInitialized) savedText.text = "Not saved"
        }
    }

    /**
     * Save right now, no waiting: project + exact pattern, page,
     * row and mode choices. Called on every navigation, so
     * returning (or restarting) always restores exactly where
     * she was, with every manual edit kept.
     */
    private fun flushAutosave() {
        handler.removeCallbacks(autosaveRunnable)
        // Synchronous: pause/navigation must have the song on
        // disk before returning, exactly as before.
        autosave(syncWrite = true)
        savePreferences()
    }

    /**
     * Write one autosave snapshot, on the background writer
     * unless [sync]. Atomic (temp file + previous-good backup +
     * swap) so a kill mid-write can never corrupt her song.
     * Sequence-checked under a lock: an older queued write that
     * runs late is dropped, never overwriting a newer song.
     */
    private fun writeAutosaveSnapshot(snapshot: String, sync: Boolean) {
        val seq = synchronized(autosaveWriteLock) { ++autosaveSeq }
        lastAutosaveSnapshot = snapshot
        val write = {
            synchronized(autosaveWriteLock) {
                if (seq > autosaveWrittenSeq) {
                    AtomicSave.write(autosaveFile(), snapshot)
                    autosaveWrittenSeq = seq
                }
            }
        }
        if (sync) write() else autosaveWriter.execute {
            try { write() } catch (t: Throwable) {
                // A failed background write is retried by the
                // next autosave/flush; never crash from here.
                if (lastAutosaveSnapshot == snapshot) {
                    lastAutosaveSnapshot = null
                }
            }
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
        // Short debounce (sliders fire many times a second); every
        // navigation, pause and stop flushes immediately anyway.
        handler.postDelayed(autosaveRunnable, 300)
    }

    private fun replaceProject(newProject: Project, message: String) {
        simpleSession = null
        lastTake = null
        stopPreview()
        auditionKey = null
        if (player.playing) player.stopTransport()
        project = newProject
        currentPatternIndex = 0
        pianoPage = 0
        normalizeProject(project)
        loadMediaCache()
        player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
        player.syncLivePattern(pattern)
        player.setPattern(0)
        autosave()
        showTab(Tab.PATTERN)
        setStatus(message)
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

    /**
     * A vocal's audio, loading it from disk if the pruned cache
     * does not hold it (library vocals the song does not use).
     */
    private fun vocalAudioOnDemand(fileName: String): FloatArray? {
        vocalAudio[fileName]?.let { return it }
        val file = File(vocalsDir(), fileName)
        if (!file.exists()) return null
        return try {
            EngineBridge.readWav(file.readBytes()).also { vocalAudio[fileName] = it }
        } catch (e: Exception) {
            null
        }
    }

    private fun restorePreferences() {
        val prefs = getSharedPreferences("darktonedaw", Context.MODE_PRIVATE)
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
        selectedChannelIndex = prefs.getInt("selectedChannel", 5).coerceAtLeast(0)
        pianoPage = prefs.getInt("pianoPage", 0).coerceAtLeast(0)
        // Scroll places survive recreation too: "key=x,y;key=x,y".
        prefs.getString("scrollPositions", null)?.split(";")?.forEach { entry ->
            val parts = entry.split("=")
            val xy = parts.getOrNull(1)?.split(",")
            val x = xy?.getOrNull(0)?.toIntOrNull()
            val y = xy?.getOrNull(1)?.toIntOrNull()
            if (parts.isNotEmpty() && x != null && y != null) {
                scrollMemory.save(parts[0], x, y)
            }
        }
        DarkColors.applyTheme(prefs.getString("theme", "Violet Dark") ?: "Violet Dark")
        saveLoadFolders = SaveLoadFolders.decode(
            prefs.getString("saveLoadFolders", null))
        quantizeStrength = QuantizeStrength.values().firstOrNull {
            it.name == prefs.getString("quantizeStrength", null)
        } ?: SimpleRecord.DEFAULT_QUANTIZE
        overdubCountIn = prefs.getBoolean("overdubCountIn", true)
        overdubMetronome = prefs.getBoolean("overdubMetronome", false)
        vocalAloneCountIn = prefs.getBoolean(
            "vocalAloneCountIn", VocalRecordModes.ALONE_COUNT_IN_DEFAULT
        )
        vocalAloneMetronome = prefs.getBoolean(
            "vocalAloneMetronome", VocalRecordModes.ALONE_METRONOME_DEFAULT
        )
        takeMode = TakeMode.values().firstOrNull {
            it.name == prefs.getString("takeMode", null)
        } ?: TakeMode.LAYER
        selectedVocalTrackId = prefs.getInt("selectedVocalTrackId", 1)
        currentPatternIndex = prefs.getInt("currentPattern", 0).coerceAtLeast(0)
        modeSong = prefs.getBoolean("modeSong", false)
        vocalStartBar = prefs.getInt("vocalStartBar", 0).coerceIn(0, 31)
        currentUserPresetName = prefs.getString("currentUserPresetName", null)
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
        captureScrollPositions()
        try {
            getSharedPreferences("darktonedaw", Context.MODE_PRIVATE).edit()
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
                .putInt("selectedChannel", selectedChannelIndex)
                .putInt("pianoPage", pianoPage)
                .putString(
                    "scrollPositions",
                    scrollMemory.snapshot().entries.joinToString(";") {
                        "${it.key}=${it.value.x},${it.value.y}"
                    }
                )
                .putString("quantizeStrength", quantizeStrength.name)
                .putBoolean("overdubCountIn", overdubCountIn)
                .putBoolean("overdubMetronome", overdubMetronome)
                .putBoolean("vocalAloneCountIn", vocalAloneCountIn)
                .putBoolean("vocalAloneMetronome", vocalAloneMetronome)
                .putString("takeMode", takeMode.name)
                .putInt("selectedVocalTrackId", selectedVocalTrackId)
                .putInt("currentPattern", currentPatternIndex)
                .putBoolean("modeSong", modeSong)
                .putInt("vocalStartBar", vocalStartBar)
                .putString("currentUserPresetName", currentUserPresetName)
                .putInt("midiLearnedCc", midiLearnedCc)
                .putBoolean("midiEnabled", midiEnabled)
                .putString("midiSelectedDeviceName", midiSelectedDeviceName)
                .putString("theme", DarkColors.themeName)
                .putString("saveLoadFolders", saveLoadFolders.encode())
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
        if (mixRecording) {
            // Stopped from the top transport, or the 5-minute cap:
            // finish and offer the name-and-save box by itself.
            if (!player.playing || !player.mixCapturing) {
                finishMixRecording()
            } else {
                mixRecordButton?.text =
                    "■ Stop — Save Whole Mix (${player.mixCaptureSeconds}s)"
            }
        }
        // Record My Keys runs on its own clock (Play not needed):
        // keep the Done button's count/bar current, click the
        // metronome if it is on, in both rotations, playing or not.
        simpleSession?.let { session ->
            val now = SystemClock.uptimeMillis()
            if (session.hasStarted(now) && overdubMetronome) {
                val beat = floor(session.elapsedSteps(now) / 4.0).toInt()
                if (beat != lastSimpleBeat) {
                    lastSimpleBeat = beat
                    previewNote(InstrumentId.RIM, if (beat % 4 == 0) 84 else 72)
                }
            }
            refreshSimpleRecordButtons()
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
        }
        if (!player.playing) {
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
        if (overdubMetronome && recordArm) {
            val beat = floor(player.currentStep / 4.0).toInt()
            if (beat != lastBeatHeard) {
                lastBeatHeard = beat
                previewNote(InstrumentId.RIM, if (beat % 4 == 0) 84 else 72)
            }
        }
        // CPU guard: plain words, at most once a minute, never a
        // pop-up, and it never blocks adding or playing rows. The
        // playing-row scan only runs when the phone is already
        // working hard and the warn window has passed, so it costs
        // nothing per frame however many rows there are.
        val now = System.currentTimeMillis()
        if (player.cpuPercent > 65f && now - cpuWarnedAt > 60_000) {
            val warning = ChannelRows.cpuWarningText(
                pattern.channels.size,
                ChannelRows.playingRowCount(pattern),
                player.cpuPercent
            )
            if (warning != null) {
                cpuWarnedAt = now
                setStatus(warning)
            }
        }
        val step = player.currentStep
        if (currentTab == Tab.PATTERN && stepGridView != null) {
            val stepInPattern = floor(step).toInt()
                .coerceIn(0, maxOf(0, pattern.lengthSteps - 1))
            val column = stepInPattern // every step is drawn; column == step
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

    private fun buildPatternTab(): View {
        val currentPattern = pattern
        // The grid is ALWAYS full size: all 64 squares in one
        // sideways-scrolling grid at the same square size. The
        // 16/32/64 switch only chooses where the music starts
        // over — squares past the loop point are dimmed but still
        // editable (v2.3.2, Bunny's bug + her full-size rule).
        VocalGridRows.ensureDefaultRows(project)
        val shownSteps = gridShownSteps()

        val patternChoiceButton = btn("Pattern: ${currentPattern.name} ▾", 17f) {
            showPatternChoice()
        }
        val addPatternButton = btn("Add Pattern", 17f) {
            val newPattern = ProjectFactory.emptyPattern(
                "Pattern ${project.patterns.size + 1}"
            )
            // Under the audio lock: see loadLoop.
            player.withAudioLock { project.patterns.add(newPattern) }
            selectPattern(project.patterns.size - 1)
            scheduleAutosave()
            refreshContent()
            setStatus(
                "New empty pattern added — grid is " +
                    "${GridLength.label(newPattern.lengthSteps)}. Tap squares " +
                    "to put notes in, or load a loop from the Loops tab."
            )
        }
        val renameButton = btn("Rename", 17f) {
            showTextInput("Pattern name", currentPattern.name, false) { name ->
                currentPattern.name = name
                scheduleAutosave()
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
                    val deletedIndex = currentPatternIndex
                    // Under the audio lock: see loadLoop.
                    player.withAudioLock {
                        project.patterns.removeAt(deletedIndex)
                        project.blocks.removeAll { it.patternIndex == deletedIndex }
                        for (block in project.blocks) {
                            if (block.patternIndex > deletedIndex) block.patternIndex--
                        }
                    }
                    selectPattern(0)
                    scheduleAutosave()
                    refreshContent()
                    setStatus("Pattern deleted.")
                }
            }
        }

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
        val lengthButton = btn(
            "Grid length: ${GridLength.label(currentPattern.lengthSteps)} ▾", 17f
        ) {
            showChoice(
                "Where does the music start over? Full plays the " +
                    "whole song through with no loop. (The grid always " +
                    "shows all 64 squares.) " +
                    "(16 steps = 1 bar of music)",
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
                val keptPastEnd = currentPattern.channels.sumOf { channel ->
                    channel.notes.count {
                        it.startStep >= currentPattern.lengthSteps
                    }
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
                        "The grid below always shows all 64 squares — " +
                        "squares past step ${currentPattern.lengthSteps} " +
                        "are dimmed and will not play until the loop " +
                        "is longer. Scroll sideways to see them all." +
                        if (keptPastEnd > 0) {
                            " $keptPastEnd " +
                                "${if (keptPastEnd == 1) "note" else "notes"} " +
                                "past the end ${if (keptPastEnd == 1) "is" else "are"} " +
                                "kept safe but will not play until you make " +
                                "the grid longer again."
                        } else {
                            ""
                        }
                )
            }
        }
        val clearButton = btn("Clear Pattern", 17f) {
            showConfirm(
                "Clear pattern?",
                "Take every note out of \"${currentPattern.name}\"? The sounds stay chosen.",
                "Yes, clear it"
            ) {
                for (eachChannel in currentPattern.channels) eachChannel.notes.clear()
                scheduleAutosave()
                refreshContent()
                setStatus("Pattern cleared. Tap squares to build it back up.")
            }
        }

        // Step grid: row controls on the left, then the canvas
        // grid (numbered the whole way, long enough for a whole
        // 3-minute song in Full) scrolling sideways with them.
        val grid = LinearLayout(this)
        grid.orientation = LinearLayout.HORIZONTAL
        val controlsColumn = LinearLayout(this)
        controlsColumn.orientation = LinearLayout.VERTICAL
        val headerSpacer = label(
            "Channel · Sound · Shape · Vol · Remove — vocal rows are " +
                "under the music rows, adjusted the same way",
            16f, bold = true
        )
        controlsColumn.addView(
            headerSpacer, LinearLayout.LayoutParams(dp(616), dp(44))
        )
        stepChannelButtons = arrayOfNulls(currentPattern.channels.size)
        lastStyledSelectedRow = Int.MIN_VALUE
        for ((rowIndex, eachChannel) in currentPattern.channels.withIndex()) {
            val gridRow = LinearLayout(this)
            gridRow.orientation = LinearLayout.HORIZONTAL
            gridRow.gravity = Gravity.CENTER_VERTICAL
            if (rowIndex == selectedChannelIndex) {
                gridRow.setBackgroundColor(DarkColors.ACCENT_SOFT)
            }

            val nameButton = btn(
                (if (rowIndex == selectedChannelIndex) "▶ " else "") +
                    "${rowIndex + 1}. ${eachChannel.displayName()}",
                16f
            ) {
                selectedChannelIndex = rowIndex
                if (stepInputOn) stepInput.channelIndex = rowIndex
                refreshContent()
                if (keyboardPanelOpen) refreshKeyboardPanel()
                setStatus(
                    "Row ${channelLabel(rowIndex)} chosen and highlighted. " +
                        "Record My Keys fills this row, and the keys sound " +
                        "like this row."
                )
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            // Bonus only: long-press also opens Shape Sound. The visible
            // "Shape" button next to it is the main way.
            nameButton.setOnLongClickListener {
                showShapeSound(rowIndex)
                true
            }
            stepChannelButtons[rowIndex] = nameButton
            gridRow.addView(
                nameButton,
                LinearLayout.LayoutParams(dp(150), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val soundButton = btn("Sound ▾", 15f) { showInstrumentChoice(rowIndex) }
            gridRow.addView(
                soundButton,
                LinearLayout.LayoutParams(dp(92), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val shapeButton = btn("Shape", 15f) { showShapeSound(rowIndex) }
            styleButton(shapeButton, DarkColors.PANEL, DarkColors.channelColor(rowIndex))
            gridRow.addView(
                shapeButton,
                LinearLayout.LayoutParams(dp(92), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            // This sound's own volume, right in its rack row — obvious
            // and reachable, not buried in a menu. Same value Shape
            // Sound and the Mixer move; heard live while playing (the
            // engine reads channel volume at every hit), previewed at
            // the new level when the finger lifts, saved + exported.
            val volBox = LinearLayout(this)
            volBox.orientation = LinearLayout.HORIZONTAL
            volBox.gravity = Gravity.CENTER_VERTICAL
            val volLabel = label("Vol", 15f, bold = true)
            volLabel.setPadding(dp(4), dp(4), dp(2), dp(4))
            volBox.addView(volLabel, LinearLayout.LayoutParams(dp(40), dp(56)))
            val volValue = label("${(eachChannel.volume * 100).roundToInt()}%", 15f)
            volValue.gravity = Gravity.CENTER
            volValue.setPadding(dp(2), dp(4), dp(4), dp(4))
            val volSeek = SeekBar(this)
            volSeek.max = 100
            volSeek.progress = (eachChannel.volume * 100).roundToInt().coerceIn(0, 100)
            volSeek.contentDescription =
                "Volume for ${eachChannel.displayName()}"
            volSeek.progressTintList = ColorStateList.valueOf(DarkColors.ACCENT)
            volSeek.thumbTintList = ColorStateList.valueOf(DarkColors.PURPLE_BRIGHT)
            volSeek.progressBackgroundTintList =
                ColorStateList.valueOf(DarkColors.ACCENT_SOFT)
            volSeek.setPadding(dp(12), dp(14), dp(12), dp(14))
            volSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?, progress: Int, fromUser: Boolean
                ) {
                    if (fromUser) {
                        eachChannel.volume = progress / 100f
                        volValue.text = "$progress%"
                        scheduleAutosave()
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {
                    // Dragging Vol must not scroll the grid sideways.
                    seekBar?.parent?.requestDisallowInterceptTouchEvent(true)
                }
                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    if (!player.playing) {
                        previewNote(
                            eachChannel.instrument,
                            if (eachChannel.sampleFileName != null) {
                                eachChannel.sampleRootMidi
                            } else {
                                eachChannel.instrument.defaultMidi
                            },
                            rowIndex
                        )
                    }
                }
            })
            volBox.addView(volSeek, LinearLayout.LayoutParams(0, dp(56), 1f))
            volBox.addView(volValue, LinearLayout.LayoutParams(dp(52), dp(56)))
            gridRow.addView(
                volBox,
                LinearLayout.LayoutParams(dp(172), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            // Removing a row is just as obvious as adding one: a big
            // ✕ Remove button on every row (asks first, plain words,
            // and the last row cannot be removed).
            val removeRowButton = btn("✕ Remove", 15f) {
                removeChannel(rowIndex)
            }
            removeRowButton.contentDescription =
                "Remove row ${rowIndex + 1}, ${eachChannel.displayName()}"
            styleButton(removeRowButton, DarkColors.RED_DARK, DarkColors.RED)
            gridRow.addView(
                removeRowButton,
                LinearLayout.LayoutParams(dp(100), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )

            controlsColumn.addView(
                gridRow,
                LinearLayout.LayoutParams(dp(616), dp(60))
            )
        }
        // Vocal rows in the grid (v2.3.5): each vocal line gets a
        // header just like a music row — name (choose it), Adjust
        // (its own voice boxes), Vol, ✕ Remove.
        for (track in project.vocalTracks) {
            val gridRow = LinearLayout(this)
            gridRow.orientation = LinearLayout.HORIZONTAL
            gridRow.gravity = Gravity.CENTER_VERTICAL
            if (track.id == selectedVocalTrackId) {
                gridRow.setBackgroundColor(DarkColors.ACCENT_SOFT)
            }
            val takes = VocalGridRows.blocksOnRow(project, track.id).size
            val nameButton = btn(
                (if (track.id == selectedVocalTrackId) "▶ " else "") +
                    "🎤 ${track.name} ($takes " +
                    "${if (takes == 1) "block" else "blocks"})",
                16f
            ) {
                // Selecting a vocal row opens its full voice panel.
                showVocalRowAdjust(track)
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            nameButton.contentDescription =
                "Vocal row ${track.name} — tap for voice adjustments"
            nameButton.setOnLongClickListener {
                renameVocalTrack(track)
                true
            }
            gridRow.addView(
                nameButton,
                LinearLayout.LayoutParams(dp(196), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val adjustButton = btn("🎤 Voice", 15f) {
                showVocalRowAdjust(track)
            }
            adjustButton.contentDescription =
                "Voice adjustments for vocal row ${track.name}"
            styleButton(adjustButton, DarkColors.PANEL, DarkColors.MAGENTA)
            gridRow.addView(
                adjustButton,
                LinearLayout.LayoutParams(dp(110), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val volBox = LinearLayout(this)
            volBox.orientation = LinearLayout.HORIZONTAL
            volBox.gravity = Gravity.CENTER_VERTICAL
            val volLabel = label("Vol", 15f, bold = true)
            volLabel.setPadding(dp(4), dp(4), dp(2), dp(4))
            volBox.addView(volLabel, LinearLayout.LayoutParams(dp(40), dp(56)))
            val volValue = label("${(track.volume * 100).roundToInt()}%", 15f)
            volValue.gravity = Gravity.CENTER
            volValue.setPadding(dp(2), dp(4), dp(4), dp(4))
            val volSeek = SeekBar(this)
            volSeek.max = 100
            volSeek.progress = (track.volume * 100).roundToInt()
                .coerceIn(0, 100)
            volSeek.contentDescription = "Volume for vocal row ${track.name}"
            volSeek.progressTintList =
                ColorStateList.valueOf(DarkColors.MAGENTA)
            volSeek.thumbTintList =
                ColorStateList.valueOf(DarkColors.PURPLE_BRIGHT)
            volSeek.progressBackgroundTintList =
                ColorStateList.valueOf(DarkColors.ACCENT_SOFT)
            volSeek.setPadding(dp(12), dp(14), dp(12), dp(14))
            volSeek.setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                        seekBar: SeekBar?, progress: Int, fromUser: Boolean
                    ) {
                        if (fromUser) {
                            track.volume = progress / 100f
                            volValue.text = "$progress%"
                            scheduleAutosave()
                        }
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {
                        seekBar?.parent
                            ?.requestDisallowInterceptTouchEvent(true)
                    }
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            volBox.addView(volSeek, LinearLayout.LayoutParams(0, dp(56), 1f))
            volBox.addView(volValue, LinearLayout.LayoutParams(dp(52), dp(56)))
            gridRow.addView(
                volBox,
                LinearLayout.LayoutParams(dp(190), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val removeButton = btn("✕ Remove", 15f) {
                confirmRemoveVocalRow(track)
            }
            removeButton.contentDescription =
                "Remove vocal row ${track.name}"
            styleButton(removeButton, DarkColors.RED_DARK, DarkColors.RED)
            gridRow.addView(
                removeButton,
                LinearLayout.LayoutParams(dp(100), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            controlsColumn.addView(
                gridRow,
                LinearLayout.LayoutParams(dp(616), dp(60))
            )
        }
        grid.addView(controlsColumn)
        val canvasGrid = StepGridView(this)
        canvasGrid.pattern = currentPattern
        canvasGrid.project = project
        canvasGrid.shownSteps = shownSteps
        canvasGrid.selectedRow = selectedChannelIndex
        canvasGrid.selectedVocalRow = GridClipboard.rowOfVocalTrack(
            project, currentPattern, selectedVocalTrackId)
        canvasGrid.selectedBlock = selectedVocalBlock
        canvasGrid.vocalAudioSeconds = vocalAudio.mapValues {
            it.value.size.toDouble() / AudioPlayer.SAMPLE_RATE
        }
        canvasGrid.selectMode = gridSelectMode
        canvasGrid.pasteTapMode = gridPasteTapMode
        canvasGrid.loopRegionStart =
            if (project.loopRegionOn) project.loopRegionStartStep else -1
        canvasGrid.loopRegionEnd =
            if (project.loopRegionOn) project.loopRegionEndStep else -1
        canvasGrid.dragMode = gridDragMode
        canvasGrid.dragCopyMode = gridDragCopy
        canvasGrid.selection = gridSelection
        canvasGrid.onDragStatus = { setStatus(it) }
        canvasGrid.onVocalDrop = { clip, target, copy ->
            if (!target.valid) {
                setStatus(
                    (target.problem ?: "That block cannot land there.") +
                        " Nothing moved.")
                refreshStepColors(lastPlayheadColumn)
            } else {
                pushGridUndoSnapshot()
                val landed = GridDrag.dropVocal(project, clip, target, copy)
                if (landed != null) {
                    selectedVocalBlock = landed
                    val track = project.vocalTracks.firstOrNull {
                        it.id == landed.trackId
                    }
                    if (track != null) {
                        selectVocalTrack(track, announce = false)
                    }
                    finishGridOp(
                        GridDrag.vocalTargetText(project, target, copy) +
                            " Undo puts it back.")
                } else {
                    setStatus("That block could not move there. Nothing moved.")
                }
            }
        }
        canvasGrid.onNoteDrop = { fromRow, note, target, copy ->
            if (!target.valid) {
                setStatus(
                    (target.problem ?: "That note cannot land there.") +
                        " Nothing moved.")
                refreshStepColors(lastPlayheadColumn)
            } else {
                pushGridUndoSnapshot()
                val landed = GridDrag.dropNote(
                    currentPattern, fromRow, note, target, copy)
                if (landed != null) {
                    selectedChannelIndex = target.row
                    finishGridOp(
                        (if (copy) "Note copied to " else "Note moved to ") +
                            "row ${target.row + 1}, square " +
                            "${target.step + 1}. Undo puts it back.")
                } else {
                    setStatus(
                        "A note like that is already on that square, " +
                            "so nothing was doubled or moved.")
                    refreshStepColors(lastPlayheadColumn)
                }
            }
        }
        canvasGrid.onSelectionDrop = { selection, destRow, destStep, copy ->
            pushGridUndoSnapshot()
            val result = GridDrag.dropSelection(
                project, currentPattern, selection, destRow, destStep, copy)
            if (result.problem != null) {
                setStatus(result.problem + " Nothing moved.")
                refreshStepColors(lastPlayheadColumn)
            } else {
                gridSelection = GridSelection(
                    destRow, destRow + selection.rowCount - 1,
                    destStep, destStep + selection.stepCount - 1)
                finishGridOp(
                    (if (copy) "Copied " else "Moved ") +
                        "${result.notes} " +
                        "${if (result.notes == 1) "note" else "notes"} and " +
                        "${result.blocks} vocal " +
                        "${if (result.blocks == 1) "block" else "blocks"} " +
                        "to row ${destRow + 1}, square ${destStep + 1}. " +
                        "Undo puts it back.")
            }
        }
        canvasGrid.onSelectionChanged = { selection ->
            gridSelection = selection
            setStatus(gridSelectionStatus(selection))
        }
        canvasGrid.onPasteTap = { row, step ->
            pasteGridClipboardAt(row, step)
        }
        canvasGrid.onVocalBlockTap = { clip, _, _ ->
            // Selecting a vocal block opens the full voice panel
            // for its row (Block tools inside for move/copy/...).
            selectedVocalBlock = clip
            val track = project.vocalTracks.firstOrNull {
                it.id == clip.trackId
            }
            refreshStepColors(lastPlayheadColumn)
            if (track != null) {
                showVocalRowAdjust(track, clip)
            } else {
                showVocalBlockMenu(clip)
            }
        }
        canvasGrid.onVocalEmptyTap = { row, step ->
            val track = GridClipboard.vocalTrackAt(
                project, currentPattern, row)
            if (track != null) {
                selectVocalTrack(track, announce = false)
                vocalStartBar = step / project.stepsPerBar.coerceIn(4, 32)
                refreshContent()
                setStatus(
                    "\"${track.name}\" chosen. New vocal takes record " +
                        "onto this row at bar ${vocalStartBar + 1}. " +
                        "Tap the row name or 🎤 Voice for the full " +
                        "voice panel — every Vocals-page adjustment, " +
                        "heard live with the music."
                )
            }
        }
        canvasGrid.stepInputOn = stepInputOn
        canvasGrid.stepInput = stepInput
        canvasGrid.onToggle = { row, step -> toggleStep(row, step) }
        canvasGrid.onLongPress = { row, step ->
            val channel = currentPattern.channels[row]
            val heldHere = HeldTone.covering(channel, step)
            if (heldHere != null) {
                showHeldTone(row, heldHere)
            } else {
                var note = channel.notes.firstOrNull {
                    it.startStep == step.toDouble()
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
        }
        stepGridView = canvasGrid
        grid.addView(
            canvasGrid,
            LinearLayout.LayoutParams(
                dp(shownSteps * 60),
                dp(44 + (currentPattern.channels.size +
                    project.vocalTracks.size) * 60)
            )
        )
        val gridScroll = HorizontalScrollView(this)
        gridScroll.addView(grid)
        preserveScroll(gridScroll, "pattern:grid")
        // Jump one bar (16 squares) sideways at a time; the grid
        // itself always shows every step, these just scroll it.
        val barJumpPx = dp(GridLength.widthUnits(16, 60))
        val pageDownButton = btn("◀ Bar", 17f) {
            gridScroll.smoothScrollBy(-barJumpPx, 0)
        }
        val pageLabel = label(
            if (GridLength.isFull(currentPattern.lengthSteps)) {
                "Full whole-song grid — $shownSteps steps, no loop"
            } else {
                "Full 64-step grid — starts over at step " +
                    "${currentPattern.lengthSteps + 1} " +
                    "(loops every ${GridLength.label(currentPattern.lengthSteps)})"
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
        styleButton(beatboxButton, DarkColors.RED_DARK, DarkColors.RED)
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
        val layersButton = btn("Layers / Overdub ▾", 17f) { showLayersDialog() }
        val addChannelButton = btn(
            "＋ Add Channel — as many rows as you want " +
                "(${currentPattern.channels.size} rows now, no limit)", 17f
        ) { showAddChannel() }
        val duplicateRowButton = btn("⧉ Duplicate Chosen Row", 17f) {
            duplicateChannel(
                selectedChannelIndex.coerceIn(
                    0, currentPattern.channels.size - 1))
        }
        val removeRowButton = btn("✕ Remove Chosen Row", 17f) {
            removeChannel(
                selectedChannelIndex.coerceIn(
                    0, currentPattern.channels.size - 1))
        }
        styleButton(removeRowButton, DarkColors.RED_DARK, DarkColors.RED)
        val view = scrollColumn(
            simpleRecordRow(),
            weightedButtonRow(
                60, rowPickerButton() to 1.5f, takeModeButton() to 1.1f
            ),
            weightedButtonRow(
                60, timingButton() to 1f, countInButton() to 1f
            ),
            weightedButtonRow(
                60,
                btn(
                    if (recording) "■ Stop — Keep This Take"
                    else "● Record Vocals Alone (NO music)", 17f
                ) { showRecordVocalsAlone() } to 1f
            ),
            weightedButtonRow(
                72,
                btn(
                    if (player.playing && player.patternVocalsPlaying) {
                        "■ Stop Vocals + Grid Music"
                    } else {
                        "▶ Play Vocals (with grid music)"
                    }, 18f
                ) { togglePlayVocalsOnGrid() }.also { button ->
                    patternPlayVocalsButton = button
                    setButtonActive(
                        button,
                        player.playing && player.patternVocalsPlaying,
                        danger = true
                    )
                } to 1f
            ),
            weightedButtonRow(72, stopVocalsButton() to 1f),
            weightedButtonRow(
                60,
                btn("● Record Over Music", 17f) {
                    showRecordVocalOverMusic()
                } to 1f
            ),
            hint(
                "Record My Keys: tap a row name in the grid (or Row to fill) " +
                    "to choose the row — it is highlighted and the keys sound " +
                    "like it. Tap ● Record My Keys, play the keys (Keys tab or " +
                    "pop-up Keys ▲), tap ■ Done, and this row fills with " +
                    "blocks. No Play needed first."
            ),
            stretchRow(patternChoiceButton, addPatternButton),
            row(beatboxButton, loadButton),
            addChannelButton,
            row(duplicateRowButton, removeRowButton),
            row(stepInputButton, layersButton),
            *(if (carryBanner != null) arrayOf<View>(carryBanner) else emptyArray()),
            row(renameButton, deleteButton, lengthButton),
            row(pageDownButton, pageLabel, pageUpButton, clearButton),
            hint(
                "Tap a square to turn a note on or off. HOLD a square to adjust that " +
                    "one block (★ means adjusted). Tap a channel name to choose it. " +
                    "\"Sound ▾\" changes the instrument, \"Shape\" changes distortion, " +
                    "pitch and tone — notes stay. \"Vol\" is that sound's own volume. " +
                    "\"✕ Remove\" on a row takes that row out (it asks first). " +
                    "The 🎤 vocal rows are under the music rows: tap a vocal block " +
                    "to move/copy/remove/split/trim it, Adjust for that row's own " +
                    "voice boxes. Highlight squares with Select blocks (hold near " +
                    "an edge and the grid scrolls with you; two fingers move " +
                    "the screen; or Select by numbers), then Copy and Paste " +
                    "them somewhere else — one row or many rows together. " +
                    "Select blocks OFF: one finger scrolls the screen."
            ),
            hint(cpuHintText()),
            *loopRegionViews().toTypedArray(),
            weightedButtonRow(
                64,
                btn("🎵 Held Tone / Long Tone — chosen row", 18f) {
                    openHeldToneForRow(
                        selectedChannelIndex.coerceIn(
                            0, currentPattern.channels.size - 1))
                } to 1f
            ),
            hint(
                "Held Tone: one tone holds constantly through as many " +
                    "squares as you choose, pitch bending up or down " +
                    "while it holds — witch-house drones, industrial " +
                    "siren glides. Tap a purple Held bar on the grid " +
                    "to change it; drag it, copy/paste it like any block."
            ),
            *gridSelectBarViews().toTypedArray(),
            gridScroll,
            *patternVocalTrackViews().toTypedArray()
        )
        refreshStepColors(-1)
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
                "Held Tone" -> {
                    note.held = carry.held
                    note.heldBendSemitones = carry.heldBendSemitones
                    note.heldBendShape = carry.heldBendShape
                    note.heldSustain = carry.heldSustain
                    note.heldAttackSec = carry.heldAttackSec
                    note.heldReleaseSec = carry.heldReleaseSec
                    note.heldVibrato = carry.heldVibrato
                    note.heldVibratoRateHz = carry.heldVibratoRateHz
                    note.heldLoopSample = carry.heldLoopSample
                    if (carry.held) note.lengthSteps = carry.lengthSteps
                }
                else -> {
                    note.blockPitch = carry.blockPitch
                    note.blockTone = carry.blockTone
                    note.blockDistortion = carry.blockDistortion
                    note.blockDistortionType = carry.blockDistortionType
                    note.blockLength = carry.blockLength
                    note.blockPan = carry.blockPan
                    note.velocity = carry.velocity
                    note.held = carry.held
                    note.heldBendSemitones = carry.heldBendSemitones
                    note.heldBendShape = carry.heldBendShape
                    note.heldSustain = carry.heldSustain
                    note.heldAttackSec = carry.heldAttackSec
                    note.heldReleaseSec = carry.heldReleaseSec
                    note.heldVibrato = carry.heldVibrato
                    note.heldVibratoRateHz = carry.heldVibratoRateHz
                    note.heldLoopSample = carry.heldLoopSample
                    if (carry.held) note.lengthSteps = carry.lengthSteps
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
        // Squares past the loop point are editable too; their notes
        // just wait until the loop is made longer.
        val targetChannel = targetPattern.channels[channelIndex]
        selectedChannelIndex = channelIndex
        // Tapping anywhere on a Held Tone bar opens its panel —
        // it never deletes the long tone by accident.
        val heldHere = HeldTone.covering(targetChannel, stepIndex)
        if (heldHere != null) {
            showHeldTone(channelIndex, heldHere)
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
            setStatus(
                "Note on: ${channelLabel(channelIndex)}, step ${stepIndex + 1}." +
                    if (stepIndex >= targetPattern.lengthSteps) {
                        " Past the start-over point, so it will not " +
                            "play until the loop is longer."
                    } else {
                        ""
                    }
            )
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

    /** Grid columns shown: the full grid, wider if vocal blocks
     *  sit further along the song so they can be seen/scrolled to. */
    private fun gridShownSteps(): Int = maxOf(
        GridLength.columnsShown(pattern.lengthSteps),
        VocalGridRows.columnsToShowBlocks(project)
    ).coerceAtMost(GridLength.MAX_STEPS)

    private fun refreshStepColors(playheadColumn: Int) {
        val view = stepGridView ?: return
        view.pattern = pattern
        view.project = project
        view.shownSteps = gridShownSteps()
        view.selectedRow = selectedChannelIndex
        view.selectedVocalRow = GridClipboard.rowOfVocalTrack(
            project, pattern, selectedVocalTrackId)
        view.selectedBlock = selectedVocalBlock
        view.vocalAudioSeconds = vocalAudio.mapValues {
            it.value.size.toDouble() / AudioPlayer.SAMPLE_RATE
        }
        view.selectMode = gridSelectMode
        view.pasteTapMode = gridPasteTapMode
        view.loopRegionStart =
            if (project.loopRegionOn) project.loopRegionStartStep else -1
        view.loopRegionEnd =
            if (project.loopRegionOn) project.loopRegionEndStep else -1
        view.dragMode = gridDragMode
        view.dragCopyMode = gridDragCopy
        view.selection = gridSelection
        view.playheadColumn = playheadColumn
        view.stepInputOn = stepInputOn
        view.stepInput = stepInput
        view.invalidate()
        // Only restyle row-name buttons when the chosen row actually
        // changed — with uncapped rows this must not scan every row
        // on every playhead step.
        if (selectedChannelIndex != lastStyledSelectedRow) {
            lastStyledSelectedRow = selectedChannelIndex
            for ((rowIndex, nameButton) in stepChannelButtons.withIndex()) {
                nameButton?.let {
                    setButtonActive(it, rowIndex == selectedChannelIndex)
                }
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
        styleButton(beatboxButton, DarkColors.RED_DARK, DarkColors.RED)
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
                    "on the Pattern tab. All loops were composed for DarkToneDAW Lite."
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
                "${loop.name}\n${GridLength.label(loop.lengthSteps)} · $noteCount notes",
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
        // Change the project under the audio lock. Adding and
        // padding patterns while the audio thread reads those
        // same lists to play is a race.
        player.withAudioLock {
            normalizePatternChannels(loop)
            if (replace) {
                project.patterns[currentPatternIndex] = loop
            } else {
                project.patterns.add(loop)
            }
        }
        if (replace) {
            player.setPattern(currentPatternIndex)
            updateTransport()
            showTab(Tab.PATTERN)
            setStatus("\"${loop.name}\" replaced the current pattern. Edit it however you like.")
        } else {
            selectPattern(project.patterns.size - 1)
            showTab(Tab.PATTERN)
            setStatus("\"${loop.name}\" loaded as a new pattern. Edit it however you like.")
        }
        scheduleAutosave()
        if (playAfter) {
            modeSong = false
            auditionKey = null
            savePreferences()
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
        // v2.1 layout guarantee: two compact rows (channel/sound, then
        // octave/key-size), then the piano keys at a FIXED height, then
        // everything else in a ScrollView below. Before, every control
        // row + pads + hint sat above a weighted keyboard, so the fixed
        // rows ate the whole content height and the keys collapsed to
        // 0dp — the Keys page showed no piano at all.
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        fun weightedRow(heightDp: Int, vararg weighted: Pair<View, Float>): LinearLayout {
            val layout = LinearLayout(this)
            layout.orientation = LinearLayout.HORIZONTAL
            layout.gravity = Gravity.CENTER_VERTICAL
            for ((view, weight) in weighted) {
                layout.addView(
                    view,
                    LinearLayout.LayoutParams(0, dp(heightDp), weight).apply {
                        setMargins(dp(3), dp(3), dp(3), dp(3))
                    }
                )
            }
            return layout
        }

        val channelButton = btn(
            "Row to fill: ${channelLabel(selectedChannelIndex)} ▾", 17f
        ) {
            showRowPicker()
        }
        channelButton.maxLines = 1
        channelButton.ellipsize = TextUtils.TruncateAt.END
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
        keySizeButton.maxLines = 1
        keySizeButton.ellipsize = TextUtils.TruncateAt.END

        val keyboard = KeyboardView(this)
        configureKeyboard(keyboard)
        keyboardView = keyboard
        val keyboardHeightDp = KeyboardLayout.keysTabKeyboardHeightDp(landscape)
        keyboard.minimumHeight = dp(keyboardHeightDp)

        // Everything below the keys scrolls, so it can never squeeze
        // the piano out of existence again.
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
        val popUpButton = btn("Pop-up Keyboard (play over any tab)", 17f) {
            openKeyboardPanel()
        }
        val labelsButton = btn(
            if (showKeyLabels) "Note labels: ON" else "Note labels: Off", 17f
        ) {
            showKeyLabels = !showKeyLabels
            savePreferences()
            refreshContent()
        }
        setButtonActive(labelsButton, showKeyLabels)
        val stepInputKeysButton = btn(
            if (stepInputOn) "Step Input: ON (${stepInput.mode.displayName}) ▾"
            else "Step Input — keys fill blocks", 17f
        ) {
            if (stepInputOn) showStepInputMenu() else toggleStepInput()
        }
        setButtonActive(stepInputKeysButton, stepInputOn)

        val restColumn = LinearLayout(this)
        restColumn.orientation = LinearLayout.VERTICAL
        restColumn.setPadding(0, dp(4), 0, dp(16))
        restColumn.addView(weightedRow(60, midiKeyboardButton() to 1f))
        restColumn.addView(
            weightedRow(
                56,
                takeModeButton() to 1.2f, timingButton() to 1f,
                countInButton() to 1f
            )
        )
        restColumn.addView(
            weightedRow(
                56,
                btn(
                    if (recording) "■ Stop — Keep This Take"
                    else "● Record Vocals Alone (NO music)", 16f
                ) { showRecordVocalsAlone() } to 1f
            )
        )
        restColumn.addView(
            weightedRow(
                56,
                btn("▶ Vocals + Music, Record Keys Over It", 16f) {
                    playMusicVocals(true, true, vocalStartBar)
                    if (simpleSession == null) startSimpleRecord()
                } to 1.6f,
                btn("● Record Over Music", 16f) {
                    showRecordVocalOverMusic()
                } to 1.2f
            )
        )
        restColumn.addView(
            weightedRow(64, stopVocalsButton(17f) to 1f)
        )
        restColumn.addView(
            weightedRow(
                56,
                scaleLockButton to 1.2f, rootButton to 1f,
                scaleButton to 1.2f, sustainButton to 1f
            )
        )
        restColumn.addView(
            weightedRow(
                56,
                btn("Shape Sound", 17f) { showShapeSound(selectedChannelIndex) } to 1f,
                popUpButton to 1.7f, labelsButton to 1.1f
            )
        )
        restColumn.addView(
            weightedRow(
                56,
                stepInputKeysButton to 1.5f,
                btn("Layers / Overdub ▾", 17f) { showLayersDialog() } to 1f
            )
        )
        // Drum pads: tap to play (and record / step-input) each channel.
        restColumn.addView(label("Pads — tap a channel to play it", 17f, bold = true))
        val padsRow = LinearLayout(this)
        padsRow.orientation = LinearLayout.HORIZONTAL
        for ((index, eachChannel) in pattern.channels.withIndex()) {
            val pad = btn("${index + 1}\n${eachChannel.displayName()}", 14f) {
                selectedChannelIndex = index
                val midi = eachChannel.instrument.defaultMidi
                keysNoteOn(midi, 0.95f)
                handler.postDelayed({ keysNoteOff(midi) }, 220)
                setStatus(
                    "Row ${channelLabel(index)} chosen. Keys sound like " +
                        "this row and Record My Keys fills it."
                )
            }
            styleButton(pad, DarkColors.PANEL, DarkColors.channelColor(index))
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
        preserveScroll(padsScroll, "keys:pads")
        restColumn.addView(padsScroll)
        restColumn.addView(
            hint(
                "Play low on a key for louder, high on a key for softer. " +
                    when {
                        simpleSession != null ->
                            "Recording into row ${channelLabel(selectedChannelIndex)} " +
                                "of \"${pattern.name}\". Tap ■ Done and the row " +
                                "fills with blocks."
                        recordArm ->
                            "Record is ON: press Play and what you play is " +
                                "written into pattern \"${pattern.name}\"."
                        else ->
                            "Tap ● Record My Keys above, play, tap ■ Done — " +
                                "row ${channelLabel(selectedChannelIndex)} fills " +
                                "with blocks. No Play needed first."
                    }
            )
        )
        val restScroll = ScrollView(this)
        preserveScroll(restScroll, "keys:rest")
        restScroll.addView(
            restColumn,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(dp(8), dp(6), dp(8), dp(6))
        column.addView(weightedRow(52, channelButton to 1.7f, soundButton to 1f))
        column.addView(
            weightedRow(
                52,
                octaveDown to 1f, octaveLabel to 0.9f,
                octaveUp to 1f, keySizeButton to 1.5f
            )
        )
        // Big obvious Record My Keys / Done, always above the keys in
        // both rotations (the rest below scrolls, keys stay fixed).
        column.addView(simpleRecordRow(if (landscape) 56 else 68))
        // Fixed height, never weighted: the keys always show.
        column.addView(
            keyboard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(keyboardHeightDp)
            ).apply { setMargins(0, dp(6), 0, 0) }
        )
        column.addView(
            restScroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        return column
    }
    private fun keysNoteOn(midi: Int, velocity: Float) {
        sustainedNotes.remove(midi)
        heldKeys.add(midi)
        // The chosen row's instrument is what sounds while playing.
        player.liveNoteOn(channel.instrument, midi, velocity, selectedChannelIndex)
        val session = simpleSession
        if (session != null) {
            // Record My Keys: capture into the row chosen right now.
            // Works with nothing playing, and while the loop plays.
            session.noteOn(
                midi, velocity,
                selectedChannelIndex.coerceIn(0, pattern.channels.size - 1),
                SystemClock.uptimeMillis()
            )
            refreshSimpleRecordButtons()
            return
        }
        if (stepInputOn) {
            stepInputKey(midi, velocity)
            return
        }
        if (recordArm && player.playing) {
            val length = maxOf(1, pattern.lengthSteps)
            val startStep = floor(player.currentStep).toInt().mod(length)
            recordingNotes[midi] = RecordingNote(
                selectedChannelIndex, startStep,
                // Wrap into the grid: the playhead can be past one
                // grid while Play Vocals loops a longer vocal.
                player.currentStep.mod(length.toDouble()), velocity
            )
        } else if (recordArm && !player.playing) {
            setStatus(
                "Record is ON, but nothing is playing yet. Press Play, then " +
                    "play the keys — or tap ● Record My Keys, which needs no Play."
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
            // Note keeps ringing; a Record My Keys note stays open
            // until sustain lifts (or Done closes it).
            sustainedNotes.add(midi)
            return
        }
        player.liveNoteOff(channel.instrument, midi)
        if (simpleSession != null) {
            simpleSession?.noteOff(midi, SystemClock.uptimeMillis())
            refreshSimpleRecordButtons()
        }
        finishRecordingNote(midi)
    }

    private fun finishRecordingNote(midi: Int) {
        val recorded = recordingNotes.remove(midi) ?: return
        val targetPattern = pattern
        val targetChannel = targetPattern.channels.getOrNull(recorded.channelIndex) ?: return
        val length = maxOf(1, targetPattern.lengthSteps)
        var heldSteps = player.currentStep.mod(length.toDouble()) -
            recorded.startStepFloat
        if (heldSteps < 0) heldSteps += length
        val noteLength = heldSteps.coerceIn(0.25, length.toDouble())
        val layerId = currentPassLayerId ?: run {
            beginOverdubPass("new pass")
            currentPassLayerId!!
        }
        Overdub.recordNote(
            targetPattern, recorded.channelIndex, midi, recorded.velocity,
            recorded.startStepFloat, noteLength, layerId, quantizeStrength
        )
        scheduleAutosave()
        setStatus(
            "Layered ${Names.noteName(midi)} into \"${targetPattern.name}\" " +
                "at step ${recorded.startStep + 1}. Keep playing over it, " +
                "or switch sound for a new layer."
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
                                "Play it — it sounds like the chosen row. " +
                                "Record My Keys records it too."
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

    private fun setMidiKeysSustain(on: Boolean) {
        midiKeysSustain = on
        if (!on && !sustainOn && sustainedNotes.isNotEmpty()) {
            val held = sustainedNotes.toList()
            sustainedNotes.clear()
            for (midi in held) {
                player.liveNoteOff(channel.instrument, midi)
                simpleSession?.noteOff(midi, SystemClock.uptimeMillis())
                finishRecordingNote(midi)
            }
            refreshSimpleRecordButtons()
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
        preserveScroll(scroll, "dialog:midiKeyboard:scroll")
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
                    "you tap Disconnect. It plays the chosen row; the " +
                    "sustain pedal works; Record My Keys records it."
            )
        )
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
        keyboard.onNoteOn = { midi, velocity -> keysNoteOn(midi, velocity) }
        keyboard.onNoteOff = { midi -> keysNoteOff(midi) }
    }

    private fun toggleSustain() {
        sustainOn = !sustainOn
        if (!sustainOn && !midiKeysSustain) {
            for (midi in sustainedNotes) {
                player.liveNoteOff(channel.instrument, midi)
                simpleSession?.noteOff(midi, SystemClock.uptimeMillis())
                finishRecordingNote(midi)
            }
            sustainedNotes.clear()
            refreshSimpleRecordButtons()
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

    private fun openKeyboardPanel() {
        if (!::keyboardPanel.isInitialized) return
        keyboardPanelOpen = true
        // Give the working screen room: BPM row and status row hide while
        // the keyboard is up (BPM is in the control strip).
        bpmRowView.visibility = View.GONE
        statusRowView.visibility = View.GONE
        refreshKeyboardPanel()
        // v2.1: set the target height SYNCHRONOUSLY, before showing.
        // Before, the panel started at height 0 and only grew inside a
        // posted runnable, so it could sit invisible/stuck at 0.
        applyKeyboardPanelHeight(animate = false)
        keyboardPanel.visibility = View.VISIBLE
        keyboardPanel.requestLayout()
        updateTransport()
    }

    private fun closeKeyboardPanel() {
        if (!::keyboardPanel.isInitialized) return
        keyboardPanelOpen = false
        panelKeyboard?.releaseAll()
        bpmRowView.visibility = View.VISIBLE
        statusRowView.visibility =
            if (statusDismissed) View.GONE else View.VISIBLE
        panelAnimator?.cancel()
        val startHeight = keyboardPanel.height
        if (startHeight <= 0) {
            keyboardPanel.visibility = View.GONE
        } else {
            val animator = ValueAnimator.ofInt(startHeight, 0)
            panelAnimator = animator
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
     * Panel height: 1/3 or 1/2 of the screen (control strip included),
     * or Full (working screen hidden, transport and tab bar still
     * visible). The working screen above shrinks to fit.
     *
     * v2.1: the target is applied SYNCHRONOUSLY — never animated up
     * from 0 in a posted runnable — and is at least header + 180dp in
     * both rotations, so the keys inside always keep at least 160dp
     * (see KeyboardLayout). [animate] is kept for call-site clarity;
     * the height is set immediately either way so the panel and its
     * Size buttons are simply there, at full size, on the first frame.
     */
    private fun applyKeyboardPanelHeight(animate: Boolean) {
        if (!::keyboardPanel.isInitialized || !keyboardPanelOpen) return
        panelAnimator?.cancel()
        panelAnimator = null
        val density = resources.displayMetrics.density
        val rootHeightPx = (keyboardPanel.parent as? View)?.height
            ?.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val targetDp = KeyboardLayout.panelTargetHeightDp(
            rootHeightDp = (rootHeightPx / density).roundToInt(),
            fraction = keyboardSizeFraction,
            landscape = landscape
        )
        keyboardPanel.layoutParams.height = dp(targetDp)
        keyboardPanel.requestLayout()
    }

    /** Rebuild the control strip + keys from current state (panel stays up). */
    private fun refreshKeyboardPanel() {
        if (!::keyboardPanel.isInitialized) return
        captureScrollPositions()
        panelKeyboard?.releaseAll()
        keyboardPanel.removeAllViews()
        panelTabButtons.clear()
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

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
        // v2.1 order: Close, Size 1/3-1/2-Full, Octave, Keys count and
        // Key width come FIRST, sized to fit a portrait phone width with
        // no horizontal scrolling — before, the Size buttons were buried
        // far down this scroll strip and looked like they did not exist.
        // Play/Record/BPM/Channel/Sound and the rest follow after.
        val controlsRow = LinearLayout(this)
        controlsRow.orientation = LinearLayout.HORIZONTAL
        controlsRow.gravity = Gravity.CENTER_VERTICAL

        val closeButton = btn("Close ▼", 16f) { closeKeyboardPanel() }
        closeButton.contentDescription = "Close Keys"
        closeButton.setPadding(dp(6), dp(8), dp(6), dp(8))
        controlsRow.addView(control(closeButton, widthDp = 88))

        val sizeLabel = label("Size:", 16f, bold = true)
        sizeLabel.gravity = Gravity.CENTER
        sizeLabel.setPadding(dp(2), dp(8), dp(2), dp(8))
        controlsRow.addView(control(sizeLabel, widthDp = 48))
        val sizes = listOf(
            "1/3" to 1.0 / 3.0,
            "1/2" to 0.5,
            "Full" to 1.0
        )
        for ((sizeName, fraction) in sizes) {
            val sizeButton = btn(sizeName, 16f) {
                keyboardSizeFraction = fraction
                savePreferences()
                refreshKeyboardPanel()
                applyKeyboardPanelHeight(animate = false)
            }
            sizeButton.setPadding(dp(4), dp(8), dp(4), dp(8))
            setButtonActive(
                sizeButton,
                kotlin.math.abs(keyboardSizeFraction - fraction) < 0.01
            )
            controlsRow.addView(control(sizeButton, widthDp = 54))
        }

        val octaveDown = btn("Octave −", 16f) {
            keyboardOctave = (keyboardOctave - 1).coerceIn(1, 6)
            savePreferences()
            refreshKeyboardPanel()
            if (currentTab == Tab.KEYS) refreshContent()
        }
        controlsRow.addView(control(octaveDown))
        val octaveLabel = label("Octave $keyboardOctave", 16f, bold = true)
        octaveLabel.gravity = Gravity.CENTER
        controlsRow.addView(control(octaveLabel))
        val octaveUp = btn("Octave +", 16f) {
            keyboardOctave = (keyboardOctave + 1).coerceIn(1, 6)
            savePreferences()
            refreshKeyboardPanel()
            if (currentTab == Tab.KEYS) refreshContent()
        }
        controlsRow.addView(control(octaveUp))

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
        controlsRow.addView(control(keysCountBtn))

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
        controlsRow.addView(control(keyWidthSlider, widthDp = 310))

        val playBtn = btn(if (player.playing) "Stop" else "Play", 17f) { togglePlay() }
        panelPlayButton = playBtn
        controlsRow.addView(control(playBtn))
        // Pop-up keys get the simple flow: ● Record My Keys / ■ Done.
        // (The top-bar Record still layers over the playing loop.)
        controlsRow.addView(control(simpleRecordButton(17f)))
        controlsRow.addView(control(takeModeButton()))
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
        controlsRow.addView(control(bpmBtn))
        val channelBtn = btn(
            "Row to fill: ${channelLabel(selectedChannelIndex)} ▾", 16f
        ) {
            showRowPicker()
        }
        controlsRow.addView(control(channelBtn))
        val soundBtn = btn("Sound ▾", 16f) {
            showInstrumentChoice(selectedChannelIndex)
        }
        controlsRow.addView(control(soundBtn))
        val shapeBtn = btn("Shape", 16f) { showShapeSound(selectedChannelIndex) }
        controlsRow.addView(control(shapeBtn))

        val scaleLockBtn = btn(
            if (scaleLock) "Scale lock: ON" else "Scale lock: Off", 16f
        ) {
            scaleLock = !scaleLock
            savePreferences()
            refreshKeyboardPanel()
            if (currentTab == Tab.KEYS || currentTab == Tab.PIANO) refreshContent()
        }
        setButtonActive(scaleLockBtn, scaleLock)
        controlsRow.addView(control(scaleLockBtn))
        val rootBtn = btn("Root: ${Names.ROOT_NAMES[rootPc]} ▾", 16f) { showRootChoice() }
        controlsRow.addView(control(rootBtn))
        val scaleBtn = btn("Scale: ${Names.SCALES[scaleIndex].first} ▾", 16f) {
            showScaleChoice()
        }
        controlsRow.addView(control(scaleBtn))
        val sustainBtn = btn(
            if (sustainOn) "Sustain: ON" else "Sustain: Off", 16f
        ) {
            toggleSustain()
            refreshKeyboardPanel()
        }
        setButtonActive(sustainBtn, sustainOn)
        controlsRow.addView(control(sustainBtn))
        val labelsBtn = btn(
            if (showKeyLabels) "Labels: ON" else "Labels: Off", 16f
        ) {
            showKeyLabels = !showKeyLabels
            savePreferences()
            refreshKeyboardPanel()
            if (currentTab == Tab.KEYS) refreshContent()
        }
        setButtonActive(labelsBtn, showKeyLabels)
        controlsRow.addView(control(labelsBtn))

        if (landscape) {
            // One strip row in landscape, so keys and working screen keep
            // their height: controls FIRST (Close + Size visible with no
            // scrolling), then the tab strip, all scrollable.
            val stripRow = LinearLayout(this)
            stripRow.orientation = LinearLayout.HORIZONTAL
            stripRow.gravity = Gravity.CENTER_VERTICAL
            stripRow.addView(controlsRow)
            val divider = label("|", 18f, bold = true)
            stripRow.addView(control(divider))
            stripRow.addView(tabsRow)
            val stripScroll = HorizontalScrollView(this)
            stripScroll.isHorizontalScrollBarEnabled = false
            stripScroll.addView(stripRow)
            preserveScroll(stripScroll, "panel:strip")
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
            preserveScroll(tabsScroll, "panel:tabs")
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
            preserveScroll(controlsScroll, "panel:controls")
            keyboardPanel.addView(
                controlsScroll,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        val keyboard = KeyboardView(this)
        configureKeyboard(keyboard)
        panelKeyboard = keyboard
        keyboard.minimumHeight = dp(KeyboardLayout.PANEL_KEYBOARD_MIN_DP)
        keyboardPanel.addView(
            keyboard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        updateTransport()
    }

    // =====================================================================
    // Piano Roll tab
    // =====================================================================

    private fun buildPianoTab(): View {
        val currentPattern = pattern
        val pianoFullSteps = GridLength.columnsShown(currentPattern.lengthSteps)
        val pageCount = maxOf(1, (pianoFullSteps + pianoVisibleSteps - 1) / pianoVisibleSteps) // full grid always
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
                "${minOf(pianoFullSteps, (pianoPage + 1) * pianoVisibleSteps)} " +
                "of $pianoFullSteps" +
                if (GridLength.isFull(currentPattern.lengthSteps)) " (Full, no loop)"
                else " (starts over at ${currentPattern.lengthSteps + 1})",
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
                pianoPage = 0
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
        roll.fullSteps = pianoFullSteps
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
        roll.noteColor = DarkColors.channelColor(selectedChannelIndex)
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
                btn("Layers / Overdub ▾", 17f) { showLayersDialog() }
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
            auditionKey = null
            savePreferences()
            player.play(true, currentPatternIndex)
            updateTransport()
            setStatus("Playing the whole song from bar 1.")
        }
        val playPatternButton = btn("Play Pattern", 18f) {
            modeSong = false
            auditionKey = null
            savePreferences()
            player.play(false, currentPatternIndex)
            updateTransport()
            setStatus("Playing pattern \"${pattern.name}\" over and over.")
        }
        val clearSongButton = btn("Clear Song", 17f) {
            showConfirm(
                "Clear song?",
                "Take every pattern block out of the song? Patterns and vocals stay saved.",
                "Yes, clear it"
            ) {
                project.blocks.clear()
                scheduleAutosave()
                refreshContent()
                setStatus("Song cleared. Tap squares to place patterns again.")
            }
        }
        val addPatternButton = btn("Add Pattern", 17f) {
            // Under the audio lock: see loadLoop.
            player.withAudioLock {
                project.patterns.add(
                    ProjectFactory.emptyPattern("Pattern ${project.patterns.size + 1}")
                )
            }
            scheduleAutosave()
            refreshContent()
            setStatus(
                "New pattern added — grid is " +
                    "${GridLength.label(GridLength.DEFAULT_STEPS)}. " +
                    "Tap its name to edit it."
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
            if (bar % 4 == 0) barLabel.setTextColor(DarkColors.PURPLE_BRIGHT)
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

        // One row per named vocal track, layered over the music rows.
        val vocalRows = mutableListOf<Pair<Int, List<Button>>>()
        for (track in VocalGridRows.ensureDefaultRows(project).toList()) {
            val vocalRow = LinearLayout(this)
            vocalRow.orientation = LinearLayout.HORIZONTAL
            vocalRow.gravity = Gravity.CENTER_VERTICAL
            val vocalNameButton = btn("🎤 ${track.name}", 16f) {
                selectVocalTrack(track, announce = false)
                showTab(Tab.VOCAL)
            }
            vocalNameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            vocalNameButton.maxLines = 1
            vocalNameButton.ellipsize = TextUtils.TruncateAt.END
            styleButton(vocalNameButton, DarkColors.RED_DARK, DarkColors.RED)
            vocalRow.addView(
                vocalNameButton,
                LinearLayout.LayoutParams(dp(186), dp(56)).apply {
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
            )
            val vocalCells = mutableListOf<Button>()
            for (bar in 0 until SONG_BARS) {
                val cell = btn("", 17f) { tapVocalBar(bar, track.id) }
                vocalCells.add(cell)
                vocalRow.addView(
                    cell,
                    LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )
            }
            vocalRows.add(track.id to vocalCells)
            grid.addView(vocalRow)
        }
        songVocalRows = vocalRows

        // Imported audio clips row.
        val audioRow = LinearLayout(this)
        audioRow.orientation = LinearLayout.HORIZONTAL
        audioRow.gravity = Gravity.CENTER_VERTICAL
        val audioNameButton = btn("Audio Clips", 16f) { showLoadFromMenu() }
        audioNameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        styleButton(audioNameButton, DarkColors.PANEL, DarkColors.MAGENTA)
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
                styleButton(cell, DarkColors.MAGENTA, DarkColors.PURPLE_BRIGHT)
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
        preserveScroll(gridScroll, "song:grid")

        val songBars = try {
            project.songLengthBars()
        } catch (e: Exception) {
            0
        }

        val songViews = mutableListOf<View>(
            row(playSongButton, playPatternButton),
            row(addPatternButton, clearSongButton)
        )
        songViews.addAll(musicVocalMixViews(0))
        songViews.add(
            weightedButtonRow(
                64,
                btn(
                    if (recording) "■ Stop — Keep This Take"
                    else "● Record Vocals Alone (NO music)", 18f
                ) { showRecordVocalsAlone() } to 1f
            )
        )
        songViews.add(
            weightedButtonRow(
                64,
                btn(
                    if (recording) "■ Stop — Keep This Take"
                    else "● Record Over Music", 18f
                ) { showRecordVocalOverMusic() } to 1.3f,
                btn("🎹 Make Music Over Vocal ▾", 17f) {
                    showMakeMusicOverVocal()
                } to 1.2f
            )
        )
        songViews.addAll(listOf(
            hint(
                "Tap a square to place that pattern at that bar; tap again to take it out. " +
                    "Long patterns cover more than one bar. Tap a pattern name to edit it. " +
                    "Tap a vocal track row to move a take to that bar. " +
                    "The Audio Clips row holds sounds loaded from other places. " +
                    "Song length now: $songBars bars. Each vocal track has " +
                    "its own row — tap a square to move a take on that track. " +
                    "Scroll sideways for more bars."
            ),
            gridScroll
        ))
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

    private fun tapVocalBar(bar: Int, trackId: Int) {
        val track = project.vocalTracks.firstOrNull { it.id == trackId }
        if (track != null) selectVocalTrack(track, announce = false)
        vocalStartBar = bar
        val clips = TrackMix.takesOn(project, trackId)
        when {
            clips.isEmpty() -> {
                showChoice(
                    "No takes on \"${track?.name ?: "Vocal"}\" yet",
                    listOf(
                        "Record vocals ALONE from bar ${bar + 1} (NO music plays)",
                        "Record over the music from bar ${bar + 1}",
                        "Go to the Vocals tab"
                    )
                ) { index ->
                    when (index) {
                        0 -> startVocalTake(overMusic = false, punchIn = false)
                        1 -> startVocalTake(overMusic = true, punchIn = false)
                        else -> showTab(Tab.VOCAL)
                    }
                }
            }
            clips.size == 1 -> {
                clips[0].startBar = bar
                refreshSongCells(lastSongBar)
                setStatus(
                    "Take on \"${track?.name ?: "Vocal"}\" moved to bar ${bar + 1}."
                )
                scheduleAutosave()
            }
            else -> {
                showChoice(
                    "Move which take on \"${track?.name ?: "Vocal"}\" to bar ${bar + 1}?",
                    clips.map { clip ->
                        "${clip.fileName} (bar ${clip.startBar + 1}" +
                            (if (clip.mute) ", muted" else "") + ")"
                    }
                ) { index ->
                    clips[index].startBar = bar
                    refreshSongCells(lastSongBar)
                    setStatus("Take moved to bar ${bar + 1}.")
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
                    covered && bar == playheadBar -> DarkColors.RED
                    covered -> DarkColors.PURPLE_BRIGHT
                    bar == playheadBar -> 0xFF4A2A6E.toInt()
                    bar % 4 == 0 -> DarkColors.PANEL
                    else -> DarkColors.PANEL_DARK
                }
                val stroke = if (bar == playheadBar) DarkColors.PLAYHEAD
                else 0xFF3A1C66.toInt()
                styleButton(cell, fill, stroke)
                cell.textSize = 17f
            }
        }
        for ((trackId, cells) in songVocalRows) {
          for ((bar, cell) in cells.withIndex()) {
            val clipCount = project.vocalClips.count {
                it.trackId == trackId && it.startBar == bar
            }
            cell.text = if (clipCount > 1) clipCount.toString()
                else if (clipCount > 0) "V" else ""
            val fill = when {
                clipCount > 0 && bar == playheadBar -> DarkColors.RED
                clipCount > 0 -> DarkColors.RED_DARK
                bar == playheadBar -> 0xFF4A2A6E.toInt()
                bar % 4 == 0 -> DarkColors.PANEL
                else -> DarkColors.PANEL_DARK
            }
            val stroke = if (bar == playheadBar) DarkColors.PLAYHEAD else DarkColors.RED_DARK
            styleButton(cell, fill, stroke)
            cell.textSize = 17f
          }
        }
    }

    // =====================================================================
    // Vocal tab: presets, macro sliders, mic recording, chain playback
    // =====================================================================

    // ---- Music track vs vocal tracks (v2.3) ----
    // Music (pattern blocks + loaded audio) and vocals are separate
    // sides with their own Mute/Solo. Vocals are any number of named
    // tracks layered over the music, each with its own volume, pan,
    // effects and Mute/Solo; takes comp inside a track. Either side
    // can be made while the other plays: record a vocal over the
    // music, or record keys / beatbox / tap blocks over the vocal.

    private fun selectedVocalTrack(): VocalTrack {
        val tracks = VocalGridRows.ensureDefaultRows(project)
        return tracks.firstOrNull { it.id == selectedVocalTrackId }
            ?: tracks.first().also { selectedVocalTrackId = it.id }
    }

    private fun selectVocalTrack(track: VocalTrack, announce: Boolean = true) {
        selectedVocalTrackId = track.id
        vocalPreset = track.preset
        vocalParams = track.params.copy()
        currentUserPresetName = null
        savePreferences()
        if (announce) {
            val takes = TrackMix.takesOn(project, track.id).size
            setStatus(
                "\"${track.name}\" chosen ($takes " +
                    "${if (takes == 1) "take" else "takes"}). New vocal takes " +
                    "record onto this track; the sliders shape this track's sound."
            )
        }
    }

    /**
     * Play both sides, just the music, or just the vocals.
     * Session-only overrides: saved mute/solo, Pattern/Song mode
     * and the pattern/song themselves never change, and nothing
     * here is autosaved. Tapping the same button again stops it.
     */
    private fun playMusicVocals(music: Boolean, vocals: Boolean, fromBar: Int) {
        val key = when {
            music && vocals -> "both"
            music -> "justMusic"
            else -> "justVocals"
        }
        if (player.playing && auditionKey == key) {
            if (vocals) {
                stopAllVocalPlayback()
            } else {
                player.stopTransport()
                auditionKey = null
                updateTransport()
                setStatus("Stopped.")
            }
            return
        }
        val guard = PatternGuard.snapshot(project)
        stopPreview()
        auditionKey = key
        player.playFromBar(
            fromBar, project.stepsPerBar,
            musicOverride = music, vocalsOverride = vocals
        )
        if (PatternGuard.restoreMusicIfChanged(project, guard)) {
            player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
            player.syncLivePattern(pattern)
        }
        updateTransport()
        setStatus(
            when {
                music && vocals ->
                    "Playing music + vocals together from bar ${fromBar + 1}. " +
                        "Tap ■ Stop Vocals to stop just the vocals."
                music ->
                    "Playing just the music from bar ${fromBar + 1}. " +
                        "Vocals are silent for this play only — nothing " +
                        "muted or deleted in your song."
                else ->
                    "Playing just the vocals from bar ${fromBar + 1}. " +
                        "Music is silent for this play only — your " +
                        "pattern did not change. Tap ■ Stop Vocals to stop."
            }
        )
    }

    private fun muteSoloButtons(
        isMuted: () -> Boolean, setMuted: (Boolean) -> Unit,
        isSolo: () -> Boolean, setSolo: (Boolean) -> Unit,
        what: String
    ): Pair<Button, Button> {
        val muteButton = btn(if (isMuted()) "Muted" else "Mute", 16f) { button ->
            setMuted(!isMuted())
            (button as? Button)?.text = if (isMuted()) "Muted" else "Mute"
            setButtonActive(button as Button, isMuted(), danger = true)
            scheduleAutosave()
            setStatus(
                if (isMuted()) "$what muted. Nothing is deleted."
                else "$what back on."
            )
        }
        setButtonActive(muteButton, isMuted(), danger = true)
        val soloButton = btn(if (isSolo()) "Solo ON" else "Solo", 16f) { button ->
            setSolo(!isSolo())
            (button as? Button)?.text = if (isSolo()) "Solo ON" else "Solo"
            setButtonActive(button as Button, isSolo())
            scheduleAutosave()
            setStatus(
                if (isSolo()) "$what solo: only this side plays."
                else "$what solo off."
            )
        }
        setButtonActive(soloButton, isSolo())
        return muteButton to soloButton
    }

    /** Music / Vocals master rows + Play Both / Just Music / Just Vocals. */
    private fun musicVocalMixViews(fromBar: Int): List<View> {
        val views = mutableListOf<View>()
        val (musicMute, musicSolo) = muteSoloButtons(
            { project.musicMute }, { project.musicMute = it },
            { project.musicSolo }, { project.musicSolo = it },
            "Music track"
        )
        views.add(
            weightedButtonRow(
                56,
                label("🎵 Music track", 17f, bold = true) to 1.4f,
                musicMute to 1f, musicSolo to 1f
            )
        )
        val (vocalMute, vocalSolo) = muteSoloButtons(
            { project.vocalMute }, { project.vocalMute = it },
            { project.vocalSolo }, { project.vocalSolo = it },
            "Vocals"
        )
        val trackCount = VocalGridRows.ensureDefaultRows(project).size
        views.add(
            weightedButtonRow(
                56,
                label(
                    "🎤 Vocals ($trackCount " +
                        "${if (trackCount == 1) "track" else "tracks"})",
                    17f, bold = true
                ) to 1.4f,
                vocalMute to 1f, vocalSolo to 1f
            )
        )
        views.add(
            weightedButtonRow(
                64,
                registerVocalButton(
                    "both",
                    btn("▶ Play Both", 17f) {
                        playMusicVocals(true, true, fromBar)
                    }
                ) to 1f,
                registerVocalButton(
                    "justMusic",
                    btn("▶ Just Music", 17f) {
                        playMusicVocals(true, false, fromBar)
                    }
                ) to 1f,
                registerVocalButton(
                    "justVocals",
                    btn("▶ Just Vocals", 17f) {
                        playMusicVocals(false, true, fromBar)
                    }
                ) to 1f
            )
        )
        views.add(weightedButtonRow(72, stopVocalsButton() to 1f))
        return views
    }

    /**
     * Record a new vocal take onto the chosen track while the music
     * (and the other vocal tracks) play. Plain choices, count-in from
     * the shared setting, take auto-added to the song on that track.
     */
    /** True when the tap just stopped a take / cancelled a count-in. */
    private fun vocalRecordTapHandled(): Boolean {
        if (recording) {
            stopRecording(save = true)
            refreshContent()
            return true
        }
        if (vocalCountInPending) {
            vocalCountInToken++
            vocalCountInPending = false
            autoAddVocalTake = false
            refreshContent()
            setStatus("Count-in cancelled. Nothing recorded.")
            return true
        }
        return false
    }

    /**
     * Record Vocals Alone: NO music playback at all. Any playing
     * music stops first, and it is silent by default — count-in /
     * metronome clicks only if turned on for alone recording.
     */
    private fun showRecordVocalsAlone() {
        if (vocalRecordTapHandled()) return
        startVocalTake(overMusic = false, punchIn = false)
    }

    /** Record Over Music: music + other vocal tracks play along. */
    private fun showRecordVocalOverMusic() {
        if (vocalRecordTapHandled()) return
        val track = selectedVocalTrack()
        showChoice(
            "Record over the music onto \"${track.name}\" — how?",
            listOf(
                "Over the music from bar ${vocalStartBar + 1} " +
                    "(count-in, then music + other vocals play)",
                "Over the music right where it is playing now (punch in)",
                "No music — record vocals ALONE instead"
            )
        ) { index ->
            when (index) {
                0 -> startVocalTake(overMusic = true, punchIn = false)
                1 -> startVocalTake(overMusic = true, punchIn = true)
                else -> startVocalTake(overMusic = false, punchIn = false)
            }
        }
    }

    /** Alone-recording click toggles (both start Off = silent). */
    private fun vocalAloneCountInButton(): Button =
        btn(
            "Alone count-in clicks: ${if (vocalAloneCountIn) "On" else "Off"} ▾",
            16f
        ) { button ->
            showChoice(
                "Count-in clicks before recording vocals ALONE? " +
                    "(Off = silent, starts straight away)",
                listOf("Off — silent, start straight away", "On — one bar of clicks first")
            ) { index ->
                vocalAloneCountIn = index == 1
                (button as? Button)?.text =
                    "Alone count-in clicks: ${if (vocalAloneCountIn) "On" else "Off"} ▾"
                savePreferences()
            }
        }

    private fun vocalAloneMetronomeButton(): Button =
        btn(
            "Alone metronome clicks: ${if (vocalAloneMetronome) "On" else "Off"} ▾",
            16f
        ) { button ->
            showChoice(
                "Metronome clicks while recording vocals ALONE? " +
                    "(Off = silent, just your voice)",
                listOf("Off — silent, just my voice", "On — click on every beat")
            ) { index ->
                vocalAloneMetronome = index == 1
                (button as? Button)?.text =
                    "Alone metronome clicks: ${if (vocalAloneMetronome) "On" else "Off"} ▾"
                savePreferences()
            }
        }

    private fun startVocalTake(overMusic: Boolean, punchIn: Boolean) {
        if (recording || beatboxRecording) {
            setStatus("Already recording. Stop that first.")
            return
        }
        if (simpleSession != null) {
            setStatus(
                "Record My Keys is recording. Tap Done first, then record vocals."
            )
            return
        }
        val track = selectedVocalTrack()
        pendingVocalTrackId = track.id
        autoAddVocalTake = true
        // Recording vocals never changes the pattern, the song,
        // mute/solo or Pattern/Song mode. Hearing the music and
        // the other vocal tracks while recording is a session-only
        // playback override (see beginVocalTakeRecording).
        requestMicThen({
            beginVocalTakeRecording(overMusic, punchIn, track)
        }, "your voice")
    }

    private fun beginVocalTakeRecording(
        overMusic: Boolean, punchIn: Boolean, track: VocalTrack
    ) {
        val beatMs = (60000.0 / project.bpm.coerceIn(40.0, 240.0)).toLong()
        val stepsPerBar = project.stepsPerBar.coerceIn(4, 32)
        val plan = VocalRecordModes.plan(
            if (overMusic) VocalRecordMode.OVER_MUSIC else VocalRecordMode.ALONE,
            aloneCountIn = vocalAloneCountIn,
            aloneMetronome = vocalAloneMetronome,
            overMusicCountIn = overdubCountIn
        )
        fun go(
            startBar: Int, playMusic: Boolean,
            startStepOffset: Double = 0.0
        ) {
            val guard = PatternGuard.snapshot(project)
            pendingVocalStartBar = startBar
            pendingVocalStartStepOffset = startStepOffset
            vocalStartBar = startBar
            if (playMusic) {
                auditionKey = "both"
                player.playFromBar(
                    startBar, stepsPerBar,
                    musicOverride = true, vocalsOverride = true
                )
                updateTransport()
            } else if (overMusic && player.playing) {
                // Punch in: hear music + other vocals for this
                // take, saved mute/solo untouched.
                auditionKey = "both"
                player.setAuditionOverrides(music = true, vocals = true)
                updateTransport()
            }
            if (PatternGuard.restoreMusicIfChanged(project, guard)) {
                player.updateProject(project, vocalAudio, clipAudio, sampleAudio)
                player.syncLivePattern(pattern)
            }
            startRecording()
            if (plan.metronomeClicks) startVocalAloneMetronome(beatMs)
            if (currentTab == Tab.VOCAL) refreshContent()
            setStatus(
                "Recording a new take onto \"${track.name}\" at bar " +
                    "${startBar + 1}. " +
                    when {
                        playMusic ->
                            "Music and the other vocal tracks keep playing — " +
                                "headphones on! Tap Stop when you are done."
                        plan.mode == VocalRecordMode.ALONE ->
                            "Vocals ALONE — no music playing" +
                                (if (plan.metronomeClicks) ", metronome clicks on"
                                 else ", silent") +
                                ". Tap Stop when you are done."
                        else -> "Just your voice. Tap Stop when you are done."
                    }
            )
        }
        when {
            overMusic && punchIn && player.playing && modeSong -> {
                // Punch in where the song is: with count-in, wait for
                // the next bar (clicks on the beats left in this bar).
                val currentBar = floor(player.currentStep / stepsPerBar).toInt()
                if (!overdubCountIn) {
                    // Punch in right on the playhead square: the
                    // block lands at bar + step, like other sounds.
                    go(
                        currentBar, playMusic = false,
                        startStepOffset =
                            player.currentStep - currentBar * stepsPerBar
                    )
                } else {
                    val stepsLeft = (currentBar + 1) * stepsPerBar -
                        player.currentStep
                    val msLeft = (stepsLeft * beatMs * 4.0 / stepsPerBar).toLong()
                    val delayMs = if (msLeft < 250) msLeft + 4 * beatMs else msLeft
                    val startBar = currentBar + if (msLeft < 250) 2 else 1
                    countInThen(delayMs, beatMs) { go(startBar, playMusic = false) }
                }
            }
            overMusic -> {
                if (overdubCountIn) {
                    countInThen(4 * beatMs, beatMs) {
                        go(vocalStartBar, playMusic = true)
                    }
                } else {
                    go(vocalStartBar, playMusic = true)
                }
            }
            else -> {
                // ALONE: no music playback, no matter what was
                // playing. Stop the song and any vocal preview
                // first; silent unless alone clicks were turned on.
                if (plan.stopMusicFirst) {
                    if (player.playing) player.stopTransport()
                    stopPreview()
                    updateTransport()
                }
                if (plan.countInClicks) {
                    countInThen(4 * beatMs, beatMs) {
                        go(vocalStartBar, playMusic = false)
                    }
                } else {
                    go(vocalStartBar, playMusic = false)
                }
            }
        }
    }

    /** Count-in clicks, then [go]. Tapping the record button cancels. */
    private fun countInThen(totalMs: Long, beatMs: Long, go: () -> Unit) {
        val token = ++vocalCountInToken
        vocalCountInPending = true
        if (currentTab == Tab.VOCAL) refreshContent()
        setStatus("Count-in… get ready. Headphones on!")
        var at = 0L
        var beat = 0
        while (at < totalMs) {
            val delay = at
            val accent = beat % 4 == 0
            handler.postDelayed({
                if (vocalCountInPending && token == vocalCountInToken) {
                    previewNote(InstrumentId.RIM, if (accent) 84 else 72)
                }
            }, delay)
            at += beatMs
            beat++
        }
        handler.postDelayed({
            if (vocalCountInPending && token == vocalCountInToken) {
                vocalCountInPending = false
                go()
            }
        }, totalMs)
    }

    /** Metronome clicks while recording alone; stops with the take. */
    private fun startVocalAloneMetronome(beatMs: Long) {
        val token = ++vocalAloneMetronomeToken
        var beat = 0
        fun click() {
            if (!recording || token != vocalAloneMetronomeToken) return
            previewNote(InstrumentId.RIM, if (beat % 4 == 0) 84 else 72)
            beat++
            handler.postDelayed({ click() }, beatMs)
        }
        handler.postDelayed({ click() }, beatMs)
    }

    /** Make music over the vocal: keys, beatbox, or tapping blocks. */
    private fun showMakeMusicOverVocal() {
        showChoice(
            "Make music over the vocal — how?",
            listOf(
                "Record My Keys over vocals + music",
                "Beatbox over vocals + music",
                "Tap blocks while vocals + music play"
            )
        ) { index ->
            when (index) {
                0 -> {
                    playMusicVocals(true, true, vocalStartBar)
                    showTab(Tab.KEYS)
                    if (simpleSession == null) startSimpleRecord()
                }
                1 -> {
                    showBeatboxDialog(overSong = true)
                }
                else -> {
                    playMusicVocals(true, true, vocalStartBar)
                    showTab(Tab.PATTERN)
                    setStatus(
                        "Vocals + music playing. Tap blocks to build the " +
                            "music over the vocal — every tap is heard in place."
                    )
                }
            }
        }
    }

    private fun buildVocalTab(): View {
        val views = mutableListOf<View>()
        views.add(label("Vocals — separate tracks over the music", 20f, bold = true))
        val headphones = label(
            "Use headphones when you record, so the music does not leak into the microphone.",
            17f, bold = true
        )
        headphones.setTextColor(DarkColors.RED)
        views.add(headphones)
        // Separate tracks, obvious first: Music vs Vocals, play one
        // over the other, just one, or both. Then the named vocal
        // tracks layered over the music, then the big record button.
        views.add(label("Separate tracks — music and vocals", 18f, bold = true))
        views.addAll(musicVocalMixViews(vocalStartBar))
        views.add(hint(
            "Music and vocals are separate tracks. Mute/Solo each side, " +
                "or Play Both / Just Music / Just Vocals. Nothing is " +
                "deleted by muting. Export Mix and Export Stems are below " +
                "the vocal tracks."
        ))
        views.add(
            weightedButtonRow(
                56,
                registerVocalButton(
                    "justMusic",
                    btn("▶ Just Music", 17f) {
                        playMusicVocals(true, false, vocalStartBar)
                    }
                ) to 1f,
                btn("Sync / Align All To Bar", 17f) {
                    val count = TrackMix.alignAll(project)
                    scheduleAutosave()
                    refreshContent()
                    setStatus(
                        "Synced: music and $count vocal " +
                            "${if (count == 1) "track" else "tracks"} aligned " +
                            "exactly to the bar (timing nudges back to 0)."
                    )
                } to 1.2f
            )
        )
        views.add(label(
            "Music timing: ${project.musicOffsetMs.roundToInt()} ms " +
                "(speed is the BPM, ${project.bpm.roundToInt()})",
            16f, bold = true
        ))
        views.add(
            weightedButtonRow(
                52,
                btn("−1 beat", 16f) {
                    project.musicOffsetMs -= TrackMix.beatMs(project.bpm)
                    scheduleAutosave(); refreshContent()
                } to 1f,
                btn("−10 ms", 16f) {
                    project.musicOffsetMs -= 10.0
                    scheduleAutosave(); refreshContent()
                } to 1f,
                btn("+10 ms", 16f) {
                    project.musicOffsetMs += 10.0
                    scheduleAutosave(); refreshContent()
                } to 1f,
                btn("+1 beat", 16f) {
                    project.musicOffsetMs += TrackMix.beatMs(project.bpm)
                    scheduleAutosave(); refreshContent()
                } to 1f
            )
        )

        views.add(label("Vocal tracks — layered over the music", 18f, bold = true))
        val chosenTrack = selectedVocalTrack()
        for (track in VocalGridRows.ensureDefaultRows(project).toList()) {
            val takes = TrackMix.takesOn(project, track.id)
            val isChosen = track.id == chosenTrack.id
            val selectButton = btn(
                (if (isChosen) "▶ " else "") +
                    "${track.name} (${takes.size} " +
                    "${if (takes.size == 1) "take" else "takes"})",
                17f
            ) {
                selectVocalTrack(track)
                refreshContent()
            }
            selectButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setButtonActive(selectButton, isChosen)
            val playKey = "vocal:${track.id}"
            val playButton = registerVocalButton(
                playKey,
                btn("▶ Play", 16f) {
                    if (player.playing && auditionKey == playKey) {
                        stopAllVocalPlayback()
                    } else {
                        // Hear just this vocal track, from the start
                        // bar. Session-only audition override: saved
                        // mute/solo on every track stays exactly as
                        // she chose it, mode and pattern untouched.
                        val guard = PatternGuard.snapshot(project)
                        stopPreview()
                        auditionKey = playKey
                        player.playFromBar(
                            vocalStartBar, project.stepsPerBar,
                            musicOverride = false, vocalsOverride = true,
                            auditionTrackId = track.id
                        )
                        if (PatternGuard.restoreMusicIfChanged(project, guard)) {
                            player.updateProject(
                                project, vocalAudio, clipAudio, sampleAudio
                            )
                            player.syncLivePattern(pattern)
                        }
                        updateTransport()
                        setStatus(
                            "Playing just \"${track.name}\" from bar " +
                                "${vocalStartBar + 1}. Tap ■ Stop on this " +
                                "track, or ■ Stop Vocals, to stop. " +
                                "Play Both brings everything back."
                        )
                    }
                }
            )
            val (trackMute, trackSolo) = muteSoloButtons(
                { track.mute }, { track.mute = it },
                { track.solo }, { track.solo = it },
                "\"${track.name}\""
            )
            views.add(
                weightedButtonRow(
                    60, selectButton to 1.8f, playButton to 0.9f,
                    trackMute to 0.9f, trackSolo to 0.9f
                )
            )
            val renameTrackButton = btn(
                "✏ Rename Track — ${track.name}", 17f
            ) { renameVocalTrack(track) }
            renameTrackButton.setTypeface(
                renameTrackButton.typeface, Typeface.BOLD
            )
            views.add(weightedButtonRow(60, renameTrackButton to 1f))
        }
        views.add(
            weightedButtonRow(
                56,
                btn("＋ Add Vocal Row", 17f) {
                    val track = VocalGridRows.addVocalRow(project)
                    selectVocalTrack(track, announce = false)
                    scheduleAutosave()
                    refreshContent()
                    setStatus(
                        "\"${track.name}\" added and chosen. Record a take " +
                            "onto it while the music and other vocal tracks play."
                    )
                } to 1.2f,
                btn("Rename Track", 17f) {
                    val track = selectedVocalTrack()
                    showTextInput("Vocal track name", track.name, false) { name ->
                        track.name = name
                        scheduleAutosave()
                        refreshContent()
                        setStatus("Track renamed to \"$name\".")
                    }
                } to 1f,
                btn("✕ Remove Row", 17f) {
                    confirmRemoveVocalRow(selectedVocalTrack())
                } to 1f
            )
        )
        // Chosen track's own volume / pan / timing / speed.
        views.add(label(
            "\"${chosenTrack.name}\" — its own volume, pan, timing, speed",
            17f, bold = true
        ))
        views.add(
            sliderRow(
                "Track volume",
                (chosenTrack.volume * 100).roundToInt(), { "$it%" }
            ) {
                chosenTrack.volume = it / 100f
                scheduleAutosave()
            }
        )
        views.add(
            sliderRow(
                "Track pan",
                ((chosenTrack.pan + 1f) * 50f).roundToInt(),
                { percent ->
                    when {
                        percent < 45 -> "Left ${50 - percent}"
                        percent > 55 -> "Right ${percent - 50}"
                        else -> "Centre"
                    }
                }
            ) { percent ->
                chosenTrack.pan = (percent / 50f - 1f).coerceIn(-1f, 1f)
                scheduleAutosave()
            }
        )
        views.add(label(
            "Timing offset: ${chosenTrack.offsetMs.roundToInt()} ms " +
                "(+ later, − earlier) · Speed: " +
                "${(chosenTrack.speed * 100).roundToInt()}% (pitch kept)",
            16f, bold = true
        ))
        views.add(
            weightedButtonRow(
                52,
                btn("−1 beat", 16f) {
                    chosenTrack.offsetMs -= TrackMix.beatMs(project.bpm)
                    scheduleAutosave(); refreshContent()
                } to 1f,
                btn("−10 ms", 16f) {
                    chosenTrack.offsetMs -= 10.0
                    scheduleAutosave(); refreshContent()
                } to 1f,
                btn("+10 ms", 16f) {
                    chosenTrack.offsetMs += 10.0
                    scheduleAutosave(); refreshContent()
                } to 1f,
                btn("+1 beat", 16f) {
                    chosenTrack.offsetMs += TrackMix.beatMs(project.bpm)
                    scheduleAutosave(); refreshContent()
                } to 1f,
                btn("Align", 16f) {
                    chosenTrack.offsetMs = 0.0
                    scheduleAutosave(); refreshContent()
                    setStatus("\"${chosenTrack.name}\" aligned to the bar.")
                } to 0.9f
            )
        )
        views.add(
            // Slider 0..100 maps to speed 50%..150%, shown honestly.
            sliderRow(
                "Speed % (50 slow — 100 normal — 150 fast)",
                ((chosenTrack.speed * 100) - 50).roundToInt()
                    .coerceIn(0, 100),
                { percent -> "${percent + 50}%" }
            ) { percent ->
                chosenTrack.speed = ((percent + 50) / 100.0)
                    .coerceIn(0.5, 1.5)
                scheduleAutosave()
            }
        )
        views.add(hint(
            "Speed keeps the pitch the same (granular stretch). Far from " +
                "100% can sound grainy — that is honest, not a bug. Timing " +
                "and speed apply from the next Play."
        ))
        views.add(
            weightedButtonRow(
                56,
                btn("Layer All Takes", 17f) {
                    val count = TrackMix.layerAllTakes(project, chosenTrack.id)
                    scheduleAutosave(); refreshContent()
                    setStatus(
                        "All $count takes on \"${chosenTrack.name}\" layered together."
                    )
                } to 1f,
                btn("Export Mix (WAV)", 17f) { exportWav() } to 1f,
                btn("Export Stems ZIP", 17f) { exportStems() } to 1f
            )
        )
        views.add(hint(
            "Export Mix is the whole song as you hear it. Export Stems is " +
                "one WAV per track — Music, each vocal track by name, each " +
                "music row — zipped, all starting at the same time so they " +
                "line up anywhere."
        ))
        views.add(weightedButtonRow(64, mixRecordButtonView() to 1f))
        views.add(hint(
            "Record Whole Mix (bounce): the grid music and ALL vocal " +
                "tracks start playing together and everything you hear " +
                "is recorded. Tap ■ Stop — Save Whole Mix, name it, and " +
                "it lands in My Vocals, ready to export. Up to 5 minutes."
        ))

        // The big obvious record workflow: two clear choices.
        val recordAloneButton = btn(
            when {
                recording -> "■ Stop — Keep This Take"
                vocalCountInPending -> "Count-in… tap to cancel"
                else -> "● Record Vocals Alone (NO music)"
            }, 20f
        ) { showRecordVocalsAlone() }
        recordAloneButton.setTypeface(recordAloneButton.typeface, Typeface.BOLD)
        styleButton(recordAloneButton, DarkColors.RED_DARK, DarkColors.RED)
        recordAloneButton.minHeight = dp(72)
        recordAloneButton.minimumHeight = dp(72)
        views.add(recordAloneButton)
        val recordOverButton = btn(
            when {
                recording -> "■ Stop — Keep This Take"
                vocalCountInPending -> "Count-in… tap to cancel"
                else -> "● Record Over Music"
            }, 20f
        ) { showRecordVocalOverMusic() }
        recordOverButton.setTypeface(recordOverButton.typeface, Typeface.BOLD)
        styleButton(recordOverButton, DarkColors.RED_DARK, DarkColors.RED)
        recordOverButton.minHeight = dp(72)
        recordOverButton.minimumHeight = dp(72)
        views.add(recordOverButton)
        views.add(
            weightedButtonRow(
                56,
                vocalAloneCountInButton() to 1f,
                vocalAloneMetronomeButton() to 1f
            )
        )
        views.add(
            weightedButtonRow(
                60,
                btn("🎹 Make Music Over Vocal ▾", 17f) {
                    showMakeMusicOverVocal()
                } to 1.3f,
                countInButton() to 1f
            )
        )
        views.add(hint(
            "Record Vocals Alone: NO music plays — anything playing " +
                "stops first, and it is silent unless you turn the " +
                "alone count-in / metronome clicks on above. " +
                "Record Over Music: count-in, then the music and your " +
                "other vocal tracks play while you sing. Either way the " +
                "take lands on \"${chosenTrack.name}\" in the song by " +
                "itself — adjust it after with the sliders, or find it " +
                "in My Vocals. Make Music Over Vocal does it the other " +
                "way: keys, beatbox or blocks while the vocal plays."
        ))


        val presetDisplayName = currentUserPresetName
            ?: Names.vocalPreset(vocalPreset)
        val presetButton = btn(
            "\"${selectedVocalTrack().name}\" effects: $presetDisplayName ▾", 18f
        ) {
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
        views.add(vocalMusicMatchButton { refreshContent() })
        views.add(voicePitcherButton())
        // Voice clip editing (3.26), same controls as grid panel.
        for (view in vocalClipEditViews(selectedVocalBlock) {
            refreshContent()
        }) views.add(view)
        val adjustButton = btn("Adjust Voice Sliders", 18f) { showVocalAdjustPanel() }
        views.add(btn("Vocal Rack — Pitch Correction, cleanup, all effects ▾", 18f) {
            showVocalRackDialog()
        })
        views.add(btn("Voice safety — read before screaming", 17f) { showVoiceSafety() })
        views.add(btn(
            "Latency calibration: ${project.vocalLatencyMs.roundToInt()} ms ▾", 17f
        ) { button ->
            showChoice(
                "If vocals land late, nudge them earlier. How much?",
                listOf("0 ms (off)", "50 ms", "100 ms", "150 ms", "200 ms", "300 ms")
            ) { index ->
                project.vocalLatencyMs =
                    listOf(0.0, 50.0, 100.0, 150.0, 200.0, 300.0)[index]
                (button as? Button)?.text =
                    "Latency calibration: ${project.vocalLatencyMs.roundToInt()} ms ▾"
                scheduleAutosave()
                setStatus("Vocal timing nudge set to ${project.vocalLatencyMs.roundToInt()} ms.")
            }
        })
        views.add(hint(
            "Input meter shows while recording: aim for Good level, never TOO LOUD. " +
                "Takes: every recording is kept on its track below — comp with " +
                "Use This Take, or layer them all. Latency calibration nudges " +
                "every vocal earlier if recordings land late."
        ))
        val saveVersionButton = btn("Save My Version", 18f) { saveMyVocalVersion() }
        views.add(row(adjustButton, saveVersionButton))
        views.add(btn("Save Vocals This Way ▾", 18f) { showSaveVocalsThisWay() })
        views.add(btn("My Vocals ▾", 18f) { showMyVocals() })
        views.add(hint(
            "Save Vocals This Way: bake the adjusted vocal as a new clip " +
                "(original kept), save a named preset, or export the " +
                "adjusted vocal WAV."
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

        for (view in vocalStackViews(selectedVocalTrack()) {
            refreshContent()
        }) views.add(view)
        views.add(label("Shape the voice", 18f, bold = true))
        views.addAll(pitchToneSliderViews())
        views.addAll(vocalMacroViews(includeDistortion = true))

        val recordButton = btn(
            when {
                recording -> "■ Stop — Keep This Take"
                vocalCountInPending -> "Count-in… tap to cancel"
                else -> "● Record Vocals Alone (NO music)"
            }, 19f
        ) { showRecordVocalsAlone() }
        styleButton(recordButton, DarkColors.RED_DARK, DarkColors.RED)
        recordButton.minHeight = dp(68)
        views.add(recordButton)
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

        val status = label(
            when {
                recording -> "Recording your voice..."
                lastVocalFile != null -> "Last recording: $lastVocalFile"
                else -> "No vocal recorded yet. Tap ● Record Vocals Alone " +
                    "(NO music) or ● Record Over Music at the top."
            },
            17f
        )
        recordStatusText = status
        views.add(status)

        val playVocalButton = registerVocalButton(
            "preview",
            btn("▶ Play Vocal With Effect", 18f) {
                if (previewPlaying) {
                    stopAllVocalPlayback()
                } else {
                    val fileName = lastVocalFile
                    if (fileName == null) {
                        setStatus(
                            "Record your voice first, then you can hear " +
                                "it with the effect."
                        )
                    } else {
                        playVocalWithChain(
                            fileName, { vocalPreset }, { vocalParams }
                        )
                    }
                }
            }
        )
        views.add(weightedButtonRow(64, playVocalButton to 1f))
        views.add(weightedButtonRow(72, stopVocalsButton() to 1f))
        views.add(hint(
            "Adjust while you listen: press Play Vocal With Effect (it loops), " +
                "then move any slider or change preset — you hear it change " +
                "right away, in the preview and in the song. Your original " +
                "recording is never changed."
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
                savePreferences()
                refreshContent()
            }
        }
        val addToSongButton = btn("Add Vocal to Song", 18f) {
            addVocalToSong()
        }
        views.add(stretchRow(addToSongButton, barButton))
        views.add(
            hint(
                "New takes land in the song by themselves on the chosen " +
                    "track. Add Vocal to Song puts the last recording on " +
                    "\"${selectedVocalTrack().name}\" at the chosen bar."
            )
        )

        views.add(label("Takes in this song — comp and layer", 18f, bold = true))
        if (project.vocalClips.isEmpty()) {
            views.add(hint(
                "None yet. Tap ● Record Vocals Alone (NO music) or " +
                        "● Record Over Music at the top."
            ))
        }
        for ((clipIndex, clip) in project.vocalClips.withIndex()) {
            val clipTrack = TrackMix.trackFor(project, clip)
            views.add(
                label(
                    "${clipIndex + 1}. ${clip.fileName}\n" +
                        "Track \"${clipTrack?.name ?: "Vocal"}\" · bar " +
                        "${clip.startBar + 1} · " +
                        Names.vocalPreset(clipTrack?.preset ?: clip.preset) +
                        when {
                            clip.mute -> " · MUTED (comped out)"
                            clip.solo -> " · SOLO"
                            else -> ""
                        },
                    17f
                )
            )
            val clipPlay = registerVocalButton(
                "clip:${clip.fileName}",
                btn("▶ Play", 17f) {
                    if (previewPlaying && previewFileName == clip.fileName) {
                        stopAllVocalPlayback()
                    } else {
                        // Preview this take; sliders shape its track live.
                        captureVoiceUndo()
                        lastVocalFile = clip.fileName
                        clipTrack?.let { selectVocalTrack(it, announce = false) }
                        vocalPreset = clipTrack?.preset ?: clip.preset
                        vocalParams = (clipTrack?.params ?: clip.params).copy()
                        playVocalWithChain(
                            clip.fileName, { vocalPreset }, { vocalParams }
                        )
                    }
                }
            )
            val clipMove = btn("Move ▾", 17f) {
                showChoice(
                    "Move this vocal to which bar?",
                    (1..SONG_BARS).map { "Bar $it" }
                ) { index ->
                    clip.startBar = index
                    refreshContent()
                    setStatus("Vocal moved to bar ${index + 1}.")
                    scheduleAutosave()
                }
            }
            val (takeMute, takeSolo) = muteSoloButtons(
                { clip.mute }, { clip.mute = it },
                { clip.solo }, { clip.solo = it },
                "This take"
            )
            val useThisButton = btn("Use This Take", 16f) {
                val muted = TrackMix.useThisTake(project, clip)
                scheduleAutosave()
                refreshContent()
                setStatus(
                    "Using this take on \"${clipTrack?.name ?: "Vocal"}\". " +
                        "$muted other ${if (muted == 1) "take" else "takes"} " +
                        "muted, kept safe. Layer All Takes brings them back."
                )
            }
            val moveTrackButton = btn("Track ▾", 16f) {
                val tracks = VocalGridRows.ensureDefaultRows(project)
                showChoice(
                    "Move this take to which vocal track?",
                    tracks.map { track ->
                        (if (track.id == clip.trackId) "▶ " else "") + track.name
                    }
                ) { index ->
                    clip.trackId = tracks[index].id
                    scheduleAutosave()
                    refreshContent()
                    setStatus("Take moved to \"${tracks[index].name}\".")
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
                    scheduleAutosave()
                    refreshContent()
                    setStatus("Vocal taken out of the song.")
                }
            }
            views.add(
                weightedButtonRow(
                    56, clipPlay to 1f, clipMove to 1f, moveTrackButton to 1f,
                    clipDelete to 1f
                )
            )
            views.add(
                weightedButtonRow(
                    56, useThisButton to 1.3f, takeMute to 1f, takeSolo to 1f
                )
            )
            views.add(
                sliderRow(
                    "Take volume",
                    (clip.volume * 100).roundToInt(),
                    { "$it%" }
                ) { clip.volume = it / 100f }
            )
        }

        return scrollColumn(*views.toTypedArray())
    }

    private fun addVocalToSong() {
        val fileName = lastVocalFile
        if (fileName == null) {
            setStatus("Record your voice first, then add it to the song.")
            return
        }
        val track = selectedVocalTrack()
        val existing = project.vocalClips.firstOrNull { it.fileName == fileName }
        if (existing != null) {
            existing.startBar = vocalStartBar
            existing.trackId = track.id
            existing.mute = false
            setStatus(
                "Vocal on \"${track.name}\" at bar ${vocalStartBar + 1}. " +
                    "Play Both to hear it in place."
            )
        } else {
            val audioSeconds = (vocalAudio[fileName]?.size ?: 0)
                .toDouble() / AudioPlayer.SAMPLE_RATE
            project.vocalClips.add(
                VocalClip(
                    fileName, vocalStartBar, track.preset, 0.9f,
                    track.params.copy(), trackId = track.id,
                    durationSteps = if (audioSeconds > 0) {
                        audioSeconds / VocalGridRows.secondsPerStep(project)
                    } else 0.0
                )
            )
            setStatus(
                "Vocal added to \"${track.name}\" at bar ${vocalStartBar + 1}. " +
                    "Play Both to hear it in place."
            )
        }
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
        // Sliders shape the chosen vocal row's own effects and
        // apply IMMEDIATELY (v2.3.6): the engine reads the row's
        // preset + boxes every audio block, so every change is
        // heard right there with the music while it plays — no
        // apply button, no restarting playback. Every block on
        // the row is synced too, so preview, song, save/load and
        // export/stems all carry the same sound. Other vocal
        // rows keep their own sound, untouched.
        val track = selectedVocalTrack()
        // With effect layers, the sliders shape the layer picked
        // with "Adjust This Layer" (the newest one by default).
        if (track.effectStack.isNotEmpty()) {
            if (stackEditIndex !in track.effectStack.indices) {
                stackEditIndex = track.effectStack.lastIndex
            }
            val layer = track.effectStack[stackEditIndex]
            layer.preset = vocalPreset
            layer.params = vocalParams.copy()
            layer.name = currentUserPresetName
                ?: Names.vocalPreset(vocalPreset)
        }
        VocalGridRows.applyPanelSettings(
            project, track, vocalPreset, vocalParams)
        scheduleAutosave()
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

    /**
     * "Save Vocals This Way" (Bunny, Dec 12): keep the sound she just
     * dialled in, three explicit ways — bake it as a new clip in the
     * song (original recording file kept safe), save it as a named
     * voice preset, and/or export the adjusted vocal as a WAV.
     */

    // ---- Vocal effect layers (3.22): change it, then change it MORE ----

    /** Layers to bake/hear: the stack, or the current sound as one layer. */
    private fun currentStackLayers(track: VocalTrack): List<VocalEffectLayer> =
        if (track.effectStack.isNotEmpty()) VocalStack.copyOf(track.effectStack)
        else listOf(
            VocalEffectLayer(
                currentUserPresetName ?: Names.vocalPreset(vocalPreset),
                vocalPreset, vocalParams.copy()
            )
        )

    /**
     * The Effect Layers box, built once and shown in BOTH the grid
     * vocal panel and the Vocals tab. Plain big buttons: add another
     * effect (or a saved preset) on top, move layers up/down,
     * bypass, remove, adjust one layer with the sliders, play the
     * whole stack, and Apply/Bake into a new take. [reopen] redraws
     * whichever panel is showing.
     */
    private fun vocalStackViews(
        track: VocalTrack, reopen: () -> Unit
    ): List<View> {
        val views = mutableListOf<View>()
        views.add(label(
            "🎤 Effect Layers — change your voice, then change it MORE on top",
            19f, bold = true))
        views.add(hint(
            "Layer 1 changes your recording. Layer 2 changes THAT sound. " +
                "Layer 3 changes it again, and so on — the order matters. " +
                "Your original recording is never changed. Play the vocal " +
                "and every layer is heard live, in order, while you tweak."
        ))
        if (track.effectStack.isEmpty()) {
            views.add(hint(
                "No layers yet — you are hearing one sound: " +
                    "${currentUserPresetName ?: Names.vocalPreset(vocalPreset)}. " +
                    "Tap Add Another Effect On Top and that sound becomes " +
                    "Layer 1, with the new effect as Layer 2 on top of it."
            ))
        }
        for ((index, layer) in track.effectStack.withIndex()) {
            val shaping = index == stackEditIndex
            views.add(label(
                "Layer ${index + 1}: ${layer.name}" +
                    (if (layer.bypass) "  (BYPASSED — skipped)" else "") +
                    (if (shaping) "  ← sliders shape this layer" else ""),
                18f, bold = true))
            views.add(row(
                btn("⬆ Move Up (earlier)", 16f) {
                    if (VocalStack.moveLayer(track.effectStack, index, -1)) {
                        if (stackEditIndex == index) stackEditIndex--
                        else if (stackEditIndex == index - 1) stackEditIndex++
                        applyVocalTweaksToClip(); reopen()
                        setStatus("Layer ${index + 1} moved earlier. " +
                            "Order changes the sound — play it and hear.")
                    } else setStatus("That layer is already first.")
                },
                btn("⬇ Move Down (later)", 16f) {
                    if (VocalStack.moveLayer(track.effectStack, index, 1)) {
                        if (stackEditIndex == index) stackEditIndex++
                        else if (stackEditIndex == index + 1) stackEditIndex--
                        applyVocalTweaksToClip(); reopen()
                        setStatus("Layer ${index + 1} moved later, on top " +
                            "of the next one. Play it and hear the change.")
                    } else setStatus("That layer is already last (on top).")
                }
            ))
            views.add(row(
                btn(
                    if (layer.bypass) "▶ Bypass: ON — tap to hear this layer"
                    else "⏸ Bypass This Layer (skip it, keep it)", 16f
                ) {
                    VocalStack.setBypass(
                        track.effectStack, index, !layer.bypass)
                    applyVocalTweaksToClip(); reopen()
                    setStatus(
                        if (layer.bypass)
                            "Layer ${index + 1} bypassed — skipped, but kept " +
                                "in the list. The other layers still play."
                        else "Layer ${index + 1} is back on.")
                },
                btn("🎚 Adjust This Layer With Sliders", 16f) {
                    stackEditIndex = index
                    vocalPreset = layer.preset
                    vocalParams = layer.params.copy()
                    currentUserPresetName =
                        if (layer.name == Names.vocalPreset(layer.preset)) null
                        else layer.name
                    applyVocalTweaksToClip(); reopen()
                    setStatus("The voice sliders now shape Layer " +
                        "${index + 1} (${layer.name}) — heard live.")
                }
            ))
            views.add(btn("✕ Remove Layer ${index + 1} (${layer.name})", 16f) {
                VocalStack.removeLayer(track.effectStack, index)
                if (stackEditIndex >= track.effectStack.size) {
                    stackEditIndex = track.effectStack.lastIndex
                }
                if (track.effectStack.isNotEmpty() &&
                    stackEditIndex in track.effectStack.indices) {
                    val edit = track.effectStack[stackEditIndex]
                    vocalPreset = edit.preset
                    vocalParams = edit.params.copy()
                }
                applyVocalTweaksToClip(); reopen()
                setStatus("Layer removed. Your recording and the other " +
                    "layers are untouched.")
            })
        }
        val addButton = btn("＋ Add Another Effect On Top ▾", 19f) {
            if (track.effectStack.size >= VocalStack.MAX_LAYERS) {
                setStatus("That is ${VocalStack.MAX_LAYERS} layers — " +
                    "plenty. Bake them into a new take, then add more " +
                    "layers on top of the baked take.")
            } else {
                showVocalPresetChoice { preset, params, userName ->
                    // First add: the sound she already has becomes
                    // Layer 1, the new effect goes on top of it.
                    if (track.effectStack.isEmpty()) {
                        VocalStack.addLayer(
                            track.effectStack,
                            currentUserPresetName
                                ?: Names.vocalPreset(vocalPreset),
                            vocalPreset, vocalParams)
                    }
                    val name = userName?.let { "My preset: $it" }
                        ?: Names.vocalPreset(preset)
                    if (!VocalStack.addLayer(
                            track.effectStack, name, preset, params)) {
                        setStatus("Layer list is full — bake first, " +
                            "then add more on the baked take.")
                        return@showVocalPresetChoice
                    }
                    stackEditIndex = track.effectStack.lastIndex
                    vocalPreset = preset
                    vocalParams = params.copy()
                    currentUserPresetName = userName
                    applyVocalTweaksToClip()
                    reopen()
                    setStatus("$name added on top as Layer " +
                        "${track.effectStack.size}. It changes the sound " +
                        "under it. The sliders shape this new layer — " +
                        "play the vocal and tweak it live.")
                }
            }
        }
        addButton.minHeight = dp(64)
        views.add(addButton)
        val pitcherLayerButton = btn(
            "＋ Add Voice Pitcher Layer On Top ▾", 18f) {
            addVoicePitcherLayerOnTop(track, reopen)
        }
        pitcherLayerButton.minHeight = dp(60)
        views.add(pitcherLayerButton)
        views.add(voicePitcherButton())
        views.add(btn("＋ Add Current Sound As A Layer", 17f) {
            val name = currentUserPresetName
                ?: Names.vocalPreset(vocalPreset)
            if (VocalStack.addLayer(
                    track.effectStack, name, vocalPreset, vocalParams)) {
                stackEditIndex = track.effectStack.lastIndex
                applyVocalTweaksToClip(); reopen()
                setStatus("Current sound added as Layer " +
                    "${track.effectStack.size}. Add another effect on " +
                    "top, or bake when it sounds right.")
            } else {
                setStatus("That is ${VocalStack.MAX_LAYERS} layers — " +
                    "bake them into a new take, then add more.")
            }
        })
        views.add(btn("▶ Play Whole Stack (hear every layer)", 18f) {
            val fileName = VocalGridRows.blocksOnRow(project, track.id)
                .firstOrNull { !it.mute }?.fileName ?: lastVocalFile
            if (fileName == null) {
                setStatus("Record your voice first, then play the stack.")
            } else {
                lastVocalFile = fileName
                playVocalWithChain(fileName, { vocalPreset }, { vocalParams })
            }
        })
        val bakeButton = btn(
            "✔ Apply / Bake Layers Into A New Vocal Take", 19f) {
            bakeStackAsNewTake(track, reopen)
        }
        bakeButton.minHeight = dp(68)
        views.add(bakeButton)
        views.add(hint(
            "Bake makes a NEW vocal take with every layer cooked in, " +
                "in order. The original take stays in the song, muted " +
                "so they do not double — unmute it any time. Then add " +
                "more layers on top of the baked take and bake again, " +
                "as many times as you want."
        ))
        return views
    }

    /**
     * Apply/Bake: render the whole stack into a new vocal take on
     * the same row. Original take kept (muted), stack cleared so
     * new layers start fresh on the baked sound.
     */
    private fun bakeStackAsNewTake(track: VocalTrack, reopen: () -> Unit) {
        loadVocalCache()
        val originalClip = VocalGridRows.blocksOnRow(project, track.id)
            .firstOrNull { !it.mute }
            ?: project.vocalClips.firstOrNull { it.fileName == lastVocalFile }
        val fileName = originalClip?.fileName ?: lastVocalFile
        if (fileName == null) {
            setStatus("Record or load a vocal first, add layers, then bake.")
            return
        }
        val input = vocalAudioOnDemand(fileName)
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        val layers = currentStackLayers(track)
        val layerNames = layers.filter { !it.bypass }
            .joinToString(" + ") { it.name }
        setStatus("Baking ${layers.count { !it.bypass }} layer(s) " +
            "into a new vocal take...")
        Thread({
            try {
                val stereo = VocalStack.bake(input, layers, project.bpm)
                val mono = VocalStack.mixDown(stereo)
                handler.post {
                    val bakedName = uniqueMediaName(
                        vocalsDir(), "Baked vocal layers.wav")
                    val bakedBytes = EngineBridge.writeWav(mono, 1)
                    File(vocalsDir(), bakedName).writeBytes(bakedBytes)
                    mirrorVocalToChosenFolder(bakedName, bakedBytes)
                    vocalAudio[bakedName] = mono
                    // Keep the original take's own stack on it, so
                    // unmuting it later hears its layers again.
                    val originalStack = originalClip?.let {
                        VocalStack.copyOf(it.effectStack)
                    }
                    val bakedClip = VocalClip(
                        fileName = bakedName,
                        startBar = originalClip?.startBar ?: vocalStartBar,
                        preset = VocalPreset.CLEAN,
                        volume = originalClip?.volume ?: 0.9f,
                        params = VocalChain.paramsFor(VocalPreset.CLEAN),
                        trackId = track.id,
                        mute = false,
                        solo = originalClip?.solo ?: false,
                        startStepOffset = originalClip?.startStepOffset ?: 0.0,
                        durationSteps = originalClip?.durationSteps ?: 0.0
                    )
                    project.vocalClips.add(bakedClip)
                    if (originalClip != null) originalClip.mute = true
                    // Fresh start on the baked sound.
                    track.effectStack.clear()
                    stackEditIndex = -1
                    vocalPreset = VocalPreset.CLEAN
                    vocalParams = VocalChain.paramsFor(VocalPreset.CLEAN)
                    currentUserPresetName = null
                    lastVocalFile = bakedName
                    selectedVocalBlock = bakedClip
                    applyVocalTweaksToClip()
                    if (originalClip != null && originalStack != null) {
                        originalClip.effectStack.clear()
                        originalClip.effectStack.addAll(originalStack)
                    }
                    refreshPlayerMedia()
                    scheduleAutosave()
                    reopen()
                    setStatus(
                        "Baked into a new take \"$bakedName\" " +
                            "($layerNames). Your original take is kept " +
                            "in the song, muted — unmute it any time, " +
                            "nothing was changed or deleted. Now add " +
                            "more layers on top of the baked take and " +
                            "bake again whenever you want.")
                }
            } catch (e: Exception) {
                handler.post {
                    setStatus("Baking the layers failed: ${e.message}. " +
                        "Your vocal and layers are unchanged.")
                }
            }
        }, "darktonedaw-bake-stack").apply { isDaemon = true }.start()
    }


    private fun showSaveVocalsThisWay() {
        val fileName = lastVocalFile
        if (fileName == null) {
            setStatus("Record or load a vocal first, adjust it, then save it this way.")
            return
        }
        showChoice(
            "Save vocals this way — ${Names.vocalPreset(vocalPreset)}",
            listOf(
                "Bake as a new clip in the song (keep original)",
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
        lastVocalFile = fileName
        bakeStackAsNewTake(selectedVocalTrack()) {
            if (currentTab == Tab.VOCAL) refreshContent()
        }
    }

    private fun exportAdjustedVocalWav(fileName: String) {
        loadVocalCache()
        val input = vocalAudioOnDemand(fileName)
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        val preset = vocalPreset
        val layers = currentStackLayers(selectedVocalTrack())
        runExport("your adjusted vocal WAV") {
            val stereo = VocalStack.bake(input, layers, project.bpm)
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
            holder.vocalClips.add(
                VocalClip(fileName, 0, vocalPreset, 0.9f, vocalParams.copy())
            )
            vocalSidecar(fileName).writeText(EngineBridge.saveProject(holder))
        } catch (e: Exception) {
            // Sidecar is a bonus; the WAV itself is the library entry.
        }
    }

    /** Saved preset/adjustments for a library vocal, if it has them. */
    private fun loadVocalSidecar(fileName: String): Pair<VocalPreset, VocalParams>? {
        val sidecar = vocalSidecar(fileName)
        if (!sidecar.exists()) return null
        return try {
            val clip = EngineBridge.loadProject(sidecar.readText())
                .vocalClips.firstOrNull() ?: return null
            clip.preset to clip.params.copy()
        } catch (e: Exception) {
            null
        }
    }

    private fun myVocalFiles(): List<File> =
        vocalsDir().listFiles { file -> file.name.endsWith(".wav") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    private fun showMyVocals() {
        simpleDialog(
            "My Vocals",
            "Your saved vocal recordings. Preview them live, load one " +
                "into the song with its adjustments, rename, export, or " +
                "delete. Originals are never changed by tweaking."
        ) { controls, dialog ->
            controls.addView(
                stopVocalsButton(),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(72)
                ).apply { setMargins(0, dp(4), 0, dp(8)) }
            )
            controls.addView(btn("Save Current Vocal With A Name", 18f) {
                dialog.dismiss()
                saveCurrentVocalNamed()
            })
            controls.addView(btn("Import a Vocal File ▾", 18f) {
                dialog.dismiss()
                pickImportFile(ImportPurpose.VOCAL_AUDIO)
            })
            if (myVocalFiles().isNotEmpty()) {
                controls.addView(
                    btn("Load ALL Into Song — Play Together", 18f) {
                        dialog.dismiss()
                        loadAllMyVocalsIntoSong()
                    }
                )
                controls.addView(hint(
                    "Load All puts every saved vocal in the song at bar " +
                        "${vocalStartBar + 1}, each on its own named track, " +
                        "so they all play at the same time and each can be " +
                        "muted, soloed, nudged and shaped separately."
                ))
            }
            val files = myVocalFiles()
            if (files.isEmpty()) {
                controls.addView(hint("No vocals saved yet. Record one first."))
            }
            for (file in files) {
                val seconds = try {
                    // Read for the length only; do not retain every
                    // library vocal in memory just for listing it.
                    val audio = vocalAudio[file.name]
                        ?: EngineBridge.readWav(file.readBytes())
                    audio.size / AudioPlayer.SAMPLE_RATE
                } catch (e: Exception) {
                    0
                }
                val saved = loadVocalSidecar(file.name)
                controls.addView(label(
                    "${file.name.removeSuffix(".wav")}  ·  ${seconds}s" +
                        (saved?.let { "  ·  ${Names.vocalPreset(it.first)}" } ?: ""),
                    17f, bold = true
                ))
                val bigRename = btn(
                    "✏ Rename — ${file.name.removeSuffix(".wav")}", 18f
                ) {
                    dialog.dismiss()
                    renameLibraryVocal(file.name)
                }
                bigRename.setTypeface(bigRename.typeface, Typeface.BOLD)
                controls.addView(weightedButtonRow(64, bigRename to 1f))
                controls.addView(row(
                    registerVocalButton(
                        "preview:${file.name}",
                        btn("▶ Preview", 16f) {
                            if (previewPlaying &&
                                previewFileName == file.name
                            ) {
                                stopAllVocalPlayback()
                            } else {
                                previewLibraryVocal(file.name)
                            }
                        }
                    ),
                    btn("Load Into Song", 16f) {
                        dialog.dismiss()
                        loadLibraryVocalIntoSong(file.name)
                    }
                ))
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
        val input = vocalAudioOnDemand(fileName)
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
                val namedBytes = EngineBridge.writeWav(input, 1)
                File(vocalsDir(), newName).writeBytes(namedBytes)
                mirrorVocalToChosenFolder(newName, namedBytes)
                vocalAudio[newName] = input
                lastVocalFile = newName
                saveVocalSidecar(newName)
                setStatus(
                    "Saved in My Vocals as \"$newName\" with its " +
                        "${Names.vocalPreset(vocalPreset)} adjustments."
                )
            } catch (e: Exception) {
                setStatus("Saving the vocal failed: ${e.message}")
            }
        }
    }

    private fun previewLibraryVocal(fileName: String) {
        captureVoiceUndo()
        lastVocalFile = fileName
        loadVocalSidecar(fileName)?.let { (preset, params) ->
            vocalPreset = preset
            vocalParams = params
        }
        playVocalWithChain(fileName, { vocalPreset }, { vocalParams })
    }

    private fun loadLibraryVocalIntoSong(fileName: String) {
        captureVoiceUndo()
        lastVocalFile = fileName
        loadVocalCache()
        val saved = loadVocalSidecar(fileName)
        if (saved != null) {
            vocalPreset = saved.first
            vocalParams = saved.second
        }
        val track = selectedVocalTrack()
        val existing = project.vocalClips.firstOrNull { it.fileName == fileName }
        if (existing != null) {
            existing.startBar = vocalStartBar
            existing.trackId = track.id
            existing.mute = false
            existing.preset = vocalPreset
            existing.params = vocalParams.copy()
        } else {
            project.vocalClips.add(
                VocalClip(
                    fileName, vocalStartBar, vocalPreset, 0.9f,
                    vocalParams.copy(), trackId = track.id
                )
            )
        }
        VocalGridRows.applyPanelSettings(
            project, track, vocalPreset, vocalParams)
        refreshPlayerMedia()
        scheduleAutosave()
        // Stay exactly where she is (grid or Vocals page): scroll
        // and selection stay put, the row is synced both ways.
        refreshContent()
        setStatus(
            "\"${fileName.removeSuffix(".wav")}\" is in the song on " +
                "\"${track.name}\" at bar ${vocalStartBar + 1} with " +
                "its saved adjustments. Tweak the voice boxes while " +
                "it plays to change it live."
        )
    }

    /** Every saved vocal into the song at once, each its own track. */
    private fun loadAllMyVocalsIntoSong() {
        val files = myVocalFiles()
        if (files.isEmpty()) {
            setStatus("No vocals saved yet. Record one first.")
            return
        }
        loadVocalCache()
        var added = 0
        for (file in files) {
            val saved = loadVocalSidecar(file.name)
            val preset = saved?.first ?: vocalPreset
            val params = saved?.second ?: vocalParams.copy()
            val track = TrackMix.addTrack(
                project, file.name.removeSuffix(".wav")
            )
            track.preset = preset
            track.params = params.copy()
            val existing = project.vocalClips.firstOrNull {
                it.fileName == file.name
            }
            if (existing != null) {
                existing.startBar = vocalStartBar
                existing.trackId = track.id
                existing.mute = false
                existing.solo = false
            } else {
                project.vocalClips.add(
                    VocalClip(
                        file.name, vocalStartBar, preset, 0.9f,
                        params.copy(), trackId = track.id
                    )
                )
            }
            added++
        }
        refreshPlayerMedia()
        scheduleAutosave()
        refreshContent()
        playMusicVocals(true, true, vocalStartBar)
        setStatus(
            "$added vocals loaded, each on its own track at bar " +
                "${vocalStartBar + 1}, all playing together with the music. " +
                "Mute/Solo/nudge each track separately."
        )
    }

    /**
     * Rename a saved vocal (file, sidecar, cache, takes in the
     * song follow). Returns the new file name, or null.
     */
    private fun renameVocalFile(fileName: String, requestedName: String): String? {
        val clean = safeFileName(requestedName)
        if (clean.isEmpty()) return null
        val newName = uniqueMediaName(vocalsDir(), "$clean.wav")
        if (newName == fileName) return fileName
        return try {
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
            vocalAudio.remove(fileName)?.let { vocalAudio[newName] = it }
            if (lastVocalFile == fileName) lastVocalFile = newName
            for (clip in project.vocalClips) {
                if (clip.fileName == fileName) clip.fileName = newName
            }
            refreshPlayerMedia()
            scheduleAutosave()
            newName
        } catch (e: Exception) {
            setStatus("Renaming failed: ${e.message}")
            null
        }
    }

    private fun renameLibraryVocal(fileName: String) {
        showTextInput("Rename vocal", fileName.removeSuffix(".wav"), false) { name ->
            val newName = renameVocalFile(fileName, name)
                ?: return@showTextInput
            setStatus("Renamed to \"$newName\". Takes in the song follow it.")
            showMyVocals()
        }
    }

    private fun exportLibraryVocal(file: File) {
        runExport("the vocal \"${file.name}\"") {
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
     * Pitch + Tone, right at the TOP of the vocal adjustments so
     * they are obvious: Pitch moves the whole voice higher/lower
     * (length stays the same), Tone makes it darker/brighter.
     * Both are heard live while the vocal plays — preview and song
     * read the params every block and glide smoothly, no restart.
     */
    private fun pitchToneSliderViews(): List<View> = listOf(
        sliderRow(
            "Pitch",
            ((vocalParams.pitchShift + 12) / 24 * 100).roundToInt(),
            { percent ->
                val semis = (percent / 100.0 * 24 - 12).roundToInt()
                when {
                    semis > 0 -> "+$semis higher"
                    semis < 0 -> "$semis lower"
                    else -> "Normal"
                }
            }
        ) { percent ->
            vocalParams.pitchShift =
                (percent / 100.0 * 24 - 12).roundToInt().toDouble()
            applyVocalTweaksToClip()
        },
        hint(
            "Pitch: left = lower voice, right = higher voice. " +
                "Move it while the vocal plays — heard right away."
        ),
        sliderRow(
            "Formant (voice size)",
            ((vocalParams.formantShift + 6) / 12 * 100).roundToInt(),
            { percent ->
                val semis = (percent / 100.0 * 12 - 6).roundToInt()
                when {
                    semis > 0 -> "+$semis smaller / sharper"
                    semis < 0 -> "$semis bigger / deeper"
                    else -> "Normal size"
                }
            }
        ) { percent ->
            vocalParams.formantShift =
                (percent / 100.0 * 12 - 6).roundToInt().toDouble()
            applyVocalTweaksToClip()
        },
        hint(
            "Formant: separate from Pitch. Pitch moves the note " +
                "higher/lower; Formant changes the size of the voice — " +
                "left = bigger throat, deeper monster; right = smaller, " +
                "sharper shriek. Move both while it plays."
        ),
        sliderRow(
            "Tone",
            ((vocalParams.toneEq + 1) * 50).roundToInt(),
            { percent ->
                when {
                    percent < 25 -> "Much darker"
                    percent < 45 -> "Darker"
                    percent > 75 -> "Much brighter"
                    percent > 55 -> "Brighter"
                    else -> "Original"
                }
            }
        ) { percent ->
            vocalParams.toneEq = (percent / 50f - 1f).coerceIn(-1f, 1f)
            applyVocalTweaksToClip()
        },
        hint(
            "Tone: left = darker and heavier, right = brighter and " +
                "sharper. Move it while the vocal plays — heard right away."
        )
    )

    /**
     * Pop-up adjustment panel for the chosen preset: big sliders with plain
     * labels and values. Opens when a preset is chosen; tweaks apply live
     * to the current vocal clip and to preview playback.
     */
    private fun showVocalAdjustPanel() {
        captureVoiceUndo()
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        val titleName = currentUserPresetName ?: Names.vocalPreset(vocalPreset)
        column.addView(label("Adjust: $titleName", 20f, bold = true))
        column.addView(hint(Names.vocalPresetDescription(vocalPreset)))

        val sliders = LinearLayout(this)
        sliders.orientation = LinearLayout.VERTICAL
        sliders.addView(vocalMusicMatchButton {
            dialog.dismiss()
            showVocalAdjustPanel()
        })
        sliders.addView(voicePitcherButton())
        for (view in pitchToneSliderViews()) sliders.addView(view)
        for (view in vocalMacroViews(includeDistortion = true)) {
            sliders.addView(view)
        }
        val slidersScroll = ScrollView(this)
        preserveScroll(slidersScroll, "dialog:showVocalAdjustPanel:slidersScroll")
        slidersScroll.addView(sliders)
        column.addView(
            slidersScroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val playButton = registerVocalButton(
            "preview",
            btn("▶ Play Vocal With Effect", 18f) {
                if (previewPlaying) {
                    stopAllVocalPlayback()
                } else {
                    val fileName = lastVocalFile
                    if (fileName == null) {
                        setStatus(
                            "Record your voice first, then you can hear " +
                                "it with the effect."
                        )
                    } else {
                        playVocalWithChain(
                            fileName, { vocalPreset }, { vocalParams }
                        )
                    }
                }
            }
        )
        column.addView(
            playButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)).apply {
                setMargins(0, dp(8), 0, dp(6))
            }
        )
        column.addView(
            stopVocalsButton(),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(72)).apply {
                setMargins(0, dp(4), 0, dp(6))
            }
        )
        column.addView(hint(
            "Play the vocal, then move sliders while it loops — every " +
                "change is heard right away."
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
        val closeButton = btn("Close", 18f) {
            dialog.dismiss()
            savePreferences()
            scheduleAutosave()
            if (currentTab == Tab.VOCAL) refreshContent()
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

    private fun requestRecording() {
        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            startRecording()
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
                "DarkToneDAW Lite needs the microphone to record your vocal. " +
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
                    "DarkToneDAW Lite, Permissions."
            )
        }
    }

    private fun startRecording() {
        if (recording) return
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
        recording = true
        recordStartedAt = System.currentTimeMillis()
        recorder.startRecording()
        val thread = Thread({
            val buffer = ShortArray(4096)
            while (recording) {
                val read = try {
                    recorder.read(buffer, 0, buffer.size)
                } catch (e: Exception) {
                    -1
                }
                if (read > 0) {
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
        }, "darktonedaw-record")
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
        vocalAloneMetronomeToken++
        recording = false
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
        if (!save) return

        val chunks: List<ShortArray>
        synchronized(recordedChunks) {
            chunks = recordedChunks.toList()
            recordedChunks.clear()
        }
        val total = chunks.sumOf { it.size }
        if (total == 0) {
            setStatus("Nothing was recorded. Check the microphone and try again.")
            return
        }
        val samples = FloatArray(total)
        var position = 0
        for (chunk in chunks) {
            for (value in chunk) {
                samples[position++] = value / 32768f
            }
        }
        val fileName = "vocal-${System.currentTimeMillis()}.wav"
        var savedSeconds = 0
        var suggestedName: String? = null
        val musicGuard = PatternGuard.snapshot(project)
        try {
            val file = File(vocalsDir(), fileName)
            val takeBytes = EngineBridge.writeWav(samples, 1)
            file.writeBytes(takeBytes)
            mirrorVocalToChosenFolder(fileName, takeBytes)
            vocalAudio[fileName] = samples
            lastVocalFile = fileName
            val seconds = total / AudioPlayer.SAMPLE_RATE
            savedSeconds = seconds
            if (autoAddVocalTake) {
                // New take lands in the song by itself, on its track.
                autoAddVocalTake = false
                val track = project.vocalTracks.firstOrNull {
                    it.id == pendingVocalTrackId
                } ?: selectedVocalTrack()
                val startBar = pendingVocalStartBar ?: vocalStartBar
                // The take lands as a block on the chosen vocal
                // row, as wide on the grid as it is long.
                val durationSteps = total.toDouble() /
                    AudioPlayer.SAMPLE_RATE /
                    VocalGridRows.secondsPerStep(project)
                project.vocalClips.add(
                    VocalClip(
                        fileName, startBar, track.preset, 0.9f,
                        track.params.copy(), trackId = track.id,
                        startStepOffset = pendingVocalStartStepOffset,
                        durationSteps = durationSteps
                    )
                )
                suggestedName = VocalNaming.suggestedTakeName(
                    track.name, TrackMix.takesOn(project, track.id).size
                )
                pendingVocalTrackId = null
                pendingVocalStartBar = null
                pendingVocalStartStepOffset = 0.0
                player.refreshVocals(vocalAudio)
                if (PatternGuard.restoreMusicIfChanged(project, musicGuard)) {
                    player.updateProject(
                        project, vocalAudio, clipAudio, sampleAudio
                    )
                    player.syncLivePattern(pattern)
                }
                // Autosave right now: the take and the exact
                // pattern/song are saved together, never lost.
                flushAutosave()
                if (currentTab == Tab.VOCAL) refreshContent()
                setStatus(
                    "Take kept ($seconds seconds) on \"${track.name}\" at " +
                        "bar ${startBar + 1}. Adjust it with the sliders, " +
                        "record another take over it, or find it in My Vocals."
                )
            } else {
                suggestedName = VocalNaming.suggestedTakeName(
                    selectedVocalTrack().name, 1
                )
                player.refreshVocals(vocalAudio)
                PatternGuard.restoreMusicIfChanged(project, musicGuard)
                flushAutosave()
                setStatus(
                    "Vocal saved ($seconds seconds). Tap Play Vocal With " +
                        "Effect to hear it, or Add Vocal to Song."
                )
            }
        } catch (e: Exception) {
            setStatus("The vocal could not be saved: ${e.message}")
        }
        // Name it right now, while it is fresh: name box + Save.
        // Cancel keeps the automatic name; the big ✏ Rename button
        // in My Vocals (and the track list) renames it any time.
        val suggested = suggestedName
        if (suggested != null) {
            handler.post {
                showTextInput(
                    "Name this vocal take ($savedSeconds seconds) — tap Save",
                    suggested, false
                ) { name ->
                    val nameGuard = PatternGuard.snapshot(project)
                    val target = renameVocalFile(fileName, name)
                    if (target != null) {
                        saveVocalSidecar(target)
                        if (PatternGuard.restoreMusicIfChanged(
                                project, nameGuard
                            )
                        ) {
                            player.updateProject(
                                project, vocalAudio, clipAudio, sampleAudio
                            )
                            player.syncLivePattern(pattern)
                        }
                        flushAutosave()
                        setStatus(
                            "Saved as \"$target\" in My Vocals. Rename it " +
                                "any time with the big ✏ Rename button there."
                        )
                        if (currentTab == Tab.VOCAL) refreshContent()
                    }
                }
            }
        }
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
        paramsProvider: () -> VocalParams
    ) {
        stopPreview()
        loadVocalCache()
        val input = vocalAudioOnDemand(fileName)
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        setStatus(
            "Playing your vocal live — move the sliders while it plays " +
                "and hear the change right away. Tap ■ Stop Vocals to stop."
        )
        previewFileName = fileName
        auditionKey = "preview:$fileName"
        previewPlaying = true
        updateTransport()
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
                var processor = LiveVocalProcessor(presetProvider())
                processor.rawPeak = peak
                var stackProcessor = LiveVocalStackProcessor()
                stackProcessor.rawPeak = peak
                // Hear the whole effect stack when this vocal is on
                // the chosen row; library previews keep single sound.
                fun previewLayers(): List<VocalEffectLayer> {
                    val track = selectedVocalTrack()
                    val onRow = project.vocalClips.any {
                        it.fileName == fileName && it.trackId == track.id
                    }
                    return if (onRow) track.effectStack.toList()
                    else emptyList()
                }
                val block = 1024
                val inBuf = FloatArray(block)
                val outBuf = FloatArray(block * 2)
                val chunk = ShortArray(block * 2)
                var pos = 0
                while (previewPlaying) {
                    val params = paramsProvider()
                    val layers = previewLayers()
                    processor.setPreset(presetProvider())
                    val reverse = if (layers.isEmpty()) params.reverse
                        else VocalStack.reverseFirst(layers)
                    for (i in 0 until block) {
                        val at = pos + i
                        inBuf[i] = if (at in input.indices) {
                            if (reverse) input[input.size - 1 - at]
                            else input[at]
                        } else 0f
                    }
                    if (layers.isEmpty()) {
                        processor.processBlock(
                            inBuf, 0, block, params, project.bpm, outBuf, 0,
                            bypass = vocalBypass
                        )
                    } else {
                        stackProcessor.processBlock(
                            inBuf, 0, block, layers, project.bpm, outBuf, 0,
                            bypassAll = vocalBypass
                        )
                    }
                    for (i in chunk.indices) {
                        val value = outBuf[i].coerceIn(-1f, 1f)
                        chunk[i] = (value * 32767f).toInt().toShort()
                    }
                    track.write(chunk, 0, chunk.size)
                    pos += block
                    val tail = if (layers.isEmpty()) {
                        processor.tailSamples(params)
                    } else stackProcessor.tailSamples(layers)
                    if (pos >= input.size + tail) {
                        if (!vocalLoopPreview) break
                        pos = 0
                        processor = LiveVocalProcessor(presetProvider())
                        processor.rawPeak = peak
                        stackProcessor = LiveVocalStackProcessor()
                        stackProcessor.rawPeak = peak
                    }
                }
            } catch (e: Exception) {
                if (previewPlaying) {
                    handler.post { setStatus("Vocal playback failed: ${e.message}") }
                }
            } finally {
                try { track?.stop() } catch (e: Exception) { }
                try { track?.release() } catch (e: Exception) { }
                if (previewTrack === track) previewTrack = null
                previewPlaying = false
                handler.post {
                    if (!previewPlaying) {
                        previewFileName = null
                        if (auditionKey?.startsWith("preview:") == true) {
                            auditionKey = null
                        }
                        updateTransport()
                    }
                }
            }
        }, "darktonedaw-vocal-preview")
        thread.isDaemon = true
        previewThread = thread
        thread.start()
    }

    private fun stopPreview() {
        previewPlaying = false
        previewFileName = null
        if (auditionKey?.startsWith("preview:") == true) auditionKey = null
        try {
            previewTrack?.pause()
            previewTrack?.flush()
        } catch (e: Exception) {
            // ignore
        }
        // The preview thread releases its own track; do not join on the UI
        // thread (processing may take a moment).
        previewThread = null
        refreshVocalButtons()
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
        box.setBackgroundColor(DarkColors.PANEL_DARK)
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
        styleButton(shapeButton, DarkColors.PANEL, DarkColors.channelColor(selectedChannelIndex))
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
        box.addView(label("One-tap shaping", 17f, bold = true))
        box.addView(
            hint(
                "One-tap shaping styles for this channel. Voice tools " +
                    "(pitch cluster, ring-mod metal, formant, de-ess, gate, " +
                    "telephone, multiband tear, dark rooms) live in the " +
                    "Vocals tab presets. All generic tools, made by us."
            )
        )
        for (macro in com.bunny.darktonedawlite.engine.DarkTools.MACROS) {
            box.addView(btn("✦ ${macro.name}", 16f) {
                macro.apply(chosen)
                scheduleAutosave()
                setStatus("${macro.name} shaping applied to ${channelLabel(selectedChannelIndex)}.")
                refreshContent()
            })
        }
        return box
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
                btn("⧉ Duplicate Row", 17f) { duplicateChannel(selectedChannelIndex) },
                btn("Rename", 17f) { renameChannel(selectedChannelIndex) },
                btn("✕ Remove Row", 17f) { removeChannel(selectedChannelIndex) }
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

        views.add(label("All channels (${pattern.channels.size} rows — no limit, add as many as you want)", 18f, bold = true))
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
            styleButton(channelShapeButton, DarkColors.PANEL, DarkColors.channelColor(index))
            val channelRemoveButton = btn("✕ Remove", 16f) { removeChannel(index) }
            channelRemoveButton.contentDescription =
                "Remove row ${index + 1}, ${eachChannel.displayName()}"
            styleButton(channelRemoveButton, DarkColors.RED_DARK, DarkColors.RED)
            views.add(stretchRow(
                nameButton, channelSoundButton, channelShapeButton,
                channelRemoveButton))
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
    // DJ Decks: dedicated tab, everything else away. Decks play the
    // user's own audio (song render/exports/vocals/samples/clips/
    // recent/files) — free Android has no synth to play, and the
    // project is never touched by anything here.
    // =====================================================================

    private fun djSlider(
        name: String, initialPercent: Int,
        formatValue: (Int) -> String, onChange: (Int) -> Unit
    ): LinearLayout {
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.HORIZONTAL
        layout.gravity = Gravity.CENTER_VERTICAL
        layout.addView(label(name, 15f),
            LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT))
        val valueLabel = label(formatValue(initialPercent.coerceIn(0, 100)), 14f)
        valueLabel.gravity = Gravity.END
        val seek = SeekBar(this)
        seek.max = 100
        seek.progress = initialPercent.coerceIn(0, 100)
        seek.minHeight = dp(48)
        seek.progressTintList = ColorStateList.valueOf(DarkColors.ACCENT)
        seek.thumbTintList = ColorStateList.valueOf(DarkColors.PURPLE_BRIGHT)
        seek.progressBackgroundTintList =
            ColorStateList.valueOf(DarkColors.ACCENT_SOFT)
        seek.setPadding(dp(12), dp(12), dp(12), dp(12))
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                valueLabel.text = formatValue(progress)
                if (fromUser) onChange(progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        layout.addView(seek, LinearLayout.LayoutParams(0, dp(48), 1f))
        layout.addView(valueLabel,
            LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT))
        return layout
    }

    private fun djDeckInfoText(deck: DjDeck): String {
        if (!deck.loaded) return "Deck ${deck.label}: empty — tap Load."
        val bpmText = if (deck.effectiveBpm > 0)
            " • ${"%.1f".format(deck.effectiveBpm)} BPM" else ""
        val loopText = if (deck.loopOn) " • LOOP" else ""
        val state = if (deck.playing) "▶" else "❚❚"
        return "$state Deck ${deck.label}: ${deck.trackName} " +
            "(${deck.sourceKind?.plainWords ?: ""}) " +
            "${"%.1f".format(deck.positionSec)}s / " +
            "${"%.1f".format(deck.durationSec)}s$bpmText$loopText"
    }

    private fun djSay(message: String) {
        djStatusText?.text = message
        setStatus(message)
    }

    /** Save a finished DJ mix recording to exports (Stop or Exit). */
    private fun saveDjMix(mix: FloatArray) {
        if (mix.isEmpty()) {
            djSay("Nothing was recorded — play a deck first.")
            return
        }
        Thread({
            try {
                val file = File(exportsDir(),
                    "dj-mix-${System.currentTimeMillis() / 1000}.wav")
                file.writeBytes(EngineBridge.writeWav(mix, 2))
                handler.post {
                    djSay("DJ mix saved to exports as ${file.name}. " +
                        "Your song project is untouched.")
                }
            } catch (e: Exception) {
                handler.post { djSay("Mix could not be saved: ${e.message}") }
            }
        }, "darktone-dj-mix").apply { isDaemon = true }.start()
    }

    private fun buildDjTab(): View {
        val decks = player.djDecks
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = screenBackground()
        root.setPadding(dp(8), dp(8), dp(8), dp(8))

        // Exit at the very top; everything else is away.
        val exitButton = btn("✕ Exit DJ Decks", 18f) { showTab(Tab.PATTERN) }
        exitButton.contentDescription = "Exit DJ Decks, back to your song"
        val title = label("DJ Decks", 22f, bold = true)
        title.gravity = Gravity.CENTER
        val recordButton = btn(
            if (player.mixCapturing) "■ Stop mix recording" else "● Record mix", 16f
        ) { button ->
            if (player.mixCapturing) {
                val mix = player.stopMixCapture()
                button.text = "● Record mix"
                saveDjMix(mix)
            } else {
                player.startMixCapture()
                button.text = "■ Stop mix recording"
                djSay("Recording your DJ mix — tap again to save it to exports.")
            }
        }
        root.addView(weightedButtonRow(60,
            exitButton to 1.2f, title to 1f, recordButton to 1.2f))
        val status = label(
            "Your song project is untouched here. Load your own " +
                "songs, vocals, samples, clips or exports onto the decks.",
            15f)
        status.setTextColor(DarkColors.MUTED)
        djStatusText = status
        root.addView(status)

        // Controls at the top: one panel per deck.
        val controlsRow = LinearLayout(this)
        controlsRow.orientation = LinearLayout.HORIZONTAL
        for (index in 0..1) {
            controlsRow.addView(buildDjDeckPanel(index),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        val controlsScroll = ScrollView(this)
        controlsScroll.addView(controlsRow)
        preserveScroll(controlsScroll, "tab:DJ-controls")
        root.addView(controlsScroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Crossfader + master between controls and turntables.
        root.addView(djSlider("Crossfader",
            ((decks.crossfader + 1f) * 50).toInt(),
            { p -> when {
                p < 45 -> "◀ A"; p > 55 -> "B ▶"; else -> "A+B"
            } }) { p -> decks.crossfader = p / 50f - 1f })
        root.addView(djSlider("Master",
            (decks.masterVolume / 1.5f * 100).toInt(),
            { p -> "${(p * 1.5).toInt()}%" }) { p ->
            decks.masterVolume = p / 100f * 1.5f
        })

        // Two turntables at the bottom: drag a platter to scratch.
        val plattersRow = LinearLayout(this)
        plattersRow.orientation = LinearLayout.HORIZONTAL
        for (index in 0..1) {
            val platter = DjPlatterView(index)
            djPlatters[index] = platter
            plattersRow.addView(platter,
                LinearLayout.LayoutParams(0, dp(250), 1f)
                    .apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
        }
        root.addView(plattersRow)
        startDjTick()
        return root
    }

    private fun buildDjDeckPanel(index: Int): LinearLayout {
        val decks = player.djDecks
        val deck = decks.deck(index)
        val other = decks.deck(1 - index)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(dp(4), dp(4), dp(4), dp(4))
        val info = label(djDeckInfoText(deck), 15f, bold = true)
        djDeckInfo[index] = info
        column.addView(info)
        column.addView(weightedButtonRow(56,
            btn("Load…", 16f) { showDjLoadMenu(index) } to 1f,
            btn("Eject", 16f) {
                deck.eject(); refreshContent()
                djSay("Deck ${deck.label} emptied. Your song is untouched.")
            } to 0.7f))
        column.addView(weightedButtonRow(60,
            btn(if (deck.playing) "❚❚ Pause" else "▶ Play", 17f) { button ->
                if (deck.togglePlay() || deck.playing) {
                    button.text = "❚❚ Pause"
                } else {
                    button.text = "▶ Play"
                    if (!deck.loaded) djSay("Load a track on Deck ${deck.label} first.")
                }
                djDeckInfo[index]?.text = djDeckInfoText(deck)
            } to 1f,
            btn("Cue", 17f) {
                deck.cue(); refreshContent()
                djSay("Deck ${deck.label} cue at ${"%.1f".format(deck.positionSec)}s.")
            } to 0.8f,
            btn("Sync", 17f) {
                djSay(deck.syncTo(other)); refreshContent()
            } to 0.8f))
        column.addView(weightedButtonRow(52,
            btn("Loop 1", 15f) { deck.loopBeats(1.0); refreshContent() } to 1f,
            btn("Loop 2", 15f) { deck.loopBeats(2.0); refreshContent() } to 1f,
            btn("Loop 4", 15f) { deck.loopBeats(4.0); refreshContent() } to 1f,
            btn("Loop off", 15f) { deck.exitLoop(); refreshContent() } to 1f))
        column.addView(weightedButtonRow(52,
            btn("Cue 1", 15f) { deck.hotCue(0); djSay("Deck ${deck.label} hot cue 1.") } to 1f,
            btn("Cue 2", 15f) { deck.hotCue(1); djSay("Deck ${deck.label} hot cue 2.") } to 1f,
            btn("Cue 3", 15f) { deck.hotCue(2); djSay("Deck ${deck.label} hot cue 3.") } to 1f,
            btn("Cue 4", 15f) { deck.hotCue(3); djSay("Deck ${deck.label} hot cue 4.") } to 1f))
        column.addView(weightedButtonRow(52,
            btn("◀◀", 16f) { deck.seekSeconds(deck.positionSec - 10.0) } to 0.7f,
            btn("BPM −", 15f) {
                deck.bpm = (deck.bpm - 1.0).coerceAtLeast(0.0); refreshContent()
            } to 1f,
            btn("BPM +", 15f) {
                deck.bpm = (if (deck.bpm > 0) deck.bpm else 119.0) + 1.0
                refreshContent()
            } to 1f,
            btn("▶▶", 16f) { deck.seekSeconds(deck.positionSec + 10.0) } to 0.7f))
        column.addView(djSlider("Tempo",
            ((deck.tempoRate - 0.5) * 100).toInt(),
            { p -> "${p + 50}%" }) { p -> deck.tempoRate = 0.5 + p / 100.0 })
        column.addView(djSlider("Pitch",
            ((deck.pitchSemitones + 12.0) / 24.0 * 100).toInt(),
            { p -> "${(p * 24 / 100 - 12)} st" }) { p ->
            deck.pitchSemitones = p / 100.0 * 24.0 - 12.0
        })
        column.addView(djSlider("Volume",
            (deck.volume / 1.5f * 100).toInt(),
            { p -> "${(p * 1.5).toInt()}%" }) { p ->
            deck.volume = p / 100f * 1.5f
        })
        column.addView(djSlider("EQ low",
            ((deck.eqLow + 1f) * 50).toInt(),
            { p -> "${p * 2 - 100}" }) { p -> deck.eqLow = p / 50f - 1f })
        column.addView(djSlider("EQ mid",
            ((deck.eqMid + 1f) * 50).toInt(),
            { p -> "${p * 2 - 100}" }) { p -> deck.eqMid = p / 50f - 1f })
        column.addView(djSlider("EQ high",
            ((deck.eqHigh + 1f) * 50).toInt(),
            { p -> "${p * 2 - 100}" }) { p -> deck.eqHigh = p / 50f - 1f })
        column.addView(djSlider("Filter",
            ((deck.filter + 1f) * 50).toInt(),
            { p -> when {
                p < 45 -> "dark"; p > 55 -> "thin"; else -> "off"
            } }) { p -> deck.filter = p / 50f - 1f })
        return column
    }

    private fun startDjTick() {
        if (djTickRunning) return
        djTickRunning = true
        handler.post(object : Runnable {
            override fun run() {
                if (currentTab != Tab.DJ) {
                    djTickRunning = false
                    return
                }
                for (index in 0..1) {
                    djDeckInfo[index]?.text =
                        djDeckInfoText(player.djDecks.deck(index))
                    djPlatters[index]?.invalidate()
                }
                handler.postDelayed(this, 200)
            }
        })
    }

    /** Load menu: own song/exports/vocals/samples/clips/recent/file. */
    private fun showDjLoadMenu(index: Int) {
        val deck = player.djDecks.deck(index)
        val labels = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()
        labels.add("Your song \"${project.name}\" (rendered, project untouched)")
        actions.add {
            djSay("Rendering your song for Deck ${deck.label}…")
            Thread({
                try {
                    loadMediaCache()
                    val stereo = Engine.renderProject(
                        project, vocalAudio, clipAudio, sampleAudio, bundledSamples)
                    handler.post {
                        val problem = deck.load(
                            project.name, DjSourceKind.SONG, stereo, project.bpm)
                        if (currentTab == Tab.DJ) refreshContent()
                        djSay(problem ?: "Deck ${deck.label}: your song is on the " +
                            "turntable. The project itself is untouched.")
                    }
                } catch (e: Exception) {
                    handler.post { djSay("Song could not be rendered: ${e.message}") }
                }
            }, "darktone-dj-song").apply { isDaemon = true }.start()
        }
        val entries = mutableListOf<DjLibraryEntry>()
        exportsDir().listFiles()?.filter {
            it.isFile && it.name.lowercase().endsWith(".wav")
        }?.forEach { entries.add(DjLibraryEntry(it.name, DjSourceKind.EXPORT, it.absolutePath)) }
        vocalAudio.keys.forEach {
            entries.add(DjLibraryEntry(it, DjSourceKind.VOCAL, it)) }
        sampleAudio.keys.forEach {
            entries.add(DjLibraryEntry(it, DjSourceKind.SAMPLE, it)) }
        clipAudio.keys.forEach {
            entries.add(DjLibraryEntry(it, DjSourceKind.CLIP, it)) }
        saveLoadFolders.allRecents().filter { recent ->
            val name = recent.label.lowercase()
            listOf(".wav", ".mp3", ".m4a", ".ogg", ".flac").any { name.endsWith(it) }
        }.forEach {
            entries.add(DjLibraryEntry(it.label, DjSourceKind.RECENT, it.uri)) }
        for (entry in DjLibrary.tidy(entries)) {
            labels.add(DjLibrary.describe(entry))
            actions.add { loadDjEntry(index, entry) }
        }
        labels.add("Pick a file from your phone…")
        actions.add {
            pickImportFile(if (index == 0) ImportPurpose.DJ_A else ImportPurpose.DJ_B)
        }
        showChoice("Load onto Deck ${deck.label}", labels) { picked ->
            actions.getOrNull(picked)?.invoke()
        }
    }

    private fun loadDjEntry(index: Int, entry: DjLibraryEntry) {
        val deck = player.djDecks.deck(index)
        when (entry.kind) {
            DjSourceKind.VOCAL -> {
                val mono = vocalAudio[entry.key]
                val problem = if (mono == null) "That vocal is not loaded any more."
                    else deck.loadMono(entry.name, entry.kind, mono)
                if (currentTab == Tab.DJ) refreshContent()
                djSay(problem ?: "Deck ${deck.label}: ${entry.name} loaded.")
            }
            DjSourceKind.SAMPLE -> {
                val mono = sampleAudio[entry.key]
                val problem = if (mono == null) "That sample is not loaded any more."
                    else deck.loadMono(entry.name, entry.kind, mono)
                if (currentTab == Tab.DJ) refreshContent()
                djSay(problem ?: "Deck ${deck.label}: ${entry.name} loaded.")
            }
            DjSourceKind.CLIP -> {
                val stereo = clipAudio[entry.key]
                val problem = if (stereo == null) "That clip is not loaded any more."
                    else deck.load(entry.name, entry.kind, stereo)
                if (currentTab == Tab.DJ) refreshContent()
                djSay(problem ?: "Deck ${deck.label}: ${entry.name} loaded.")
            }
            DjSourceKind.EXPORT -> {
                djSay("Loading ${entry.name} onto Deck ${deck.label}…")
                Thread({
                    try {
                        val stereo = AudioTools.decodeWavToStereo48k(
                            File(entry.key).readBytes())
                        handler.post {
                            val problem = deck.load(entry.name, entry.kind, stereo)
                            if (currentTab == Tab.DJ) refreshContent()
                            djSay(problem ?: "Deck ${deck.label}: ${entry.name} loaded.")
                        }
                    } catch (e: Exception) {
                        handler.post { djSay("That export could not be loaded: ${e.message}") }
                    }
                }, "darktone-dj-export").apply { isDaemon = true }.start()
            }
            DjSourceKind.RECENT -> {
                importFromUri(Uri.parse(entry.key),
                    if (index == 0) ImportPurpose.DJ_A else ImportPurpose.DJ_B)
            }
            else -> djSay("That cannot be loaded onto a deck.")
        }
    }

    /** One turntable: spinning vinyl, drag in a circle to scratch. */
    private inner class DjPlatterView(private val deckIndex: Int) : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var lastAngle = 0.0
        private var lastTimeMs = 0L
        private var touching = false

        init {
            contentDescription = "Turntable ${if (deckIndex == 0) "A" else "B"}. " +
                "Drag in a circle to scratch."
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val deck = player.djDecks.deck(deckIndex)
            val cx = width / 2f
            val cy = height / 2f
            val radius = minOf(width, height) / 2f - dp(6)
            if (radius <= 0) return
            paint.style = Paint.Style.FILL
            paint.color = DarkColors.PANEL_DARK
            canvas.drawCircle(cx, cy, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(3).toFloat()
            paint.color = if (deck.playing) DarkColors.PURPLE_BRIGHT else DarkColors.PURPLE
            canvas.drawCircle(cx, cy, radius, paint)
            paint.strokeWidth = dp(1).toFloat()
            paint.color = DarkColors.ACCENT_SOFT
            for (ring in 1..4) {
                canvas.drawCircle(cx, cy, radius * (0.55f + ring * 0.1f), paint)
            }
            // Marker: one revolution = 1.8 s at normal speed (33 rpm).
            val angle = deck.positionSec / 1.8 * 2.0 * Math.PI
            val markerX = cx + (kotlin.math.cos(angle) * radius * 0.88).toFloat()
            val markerY = cy + (kotlin.math.sin(angle) * radius * 0.88).toFloat()
            paint.style = Paint.Style.FILL
            paint.color = DarkColors.PLAYHEAD
            canvas.drawCircle(markerX, markerY, dp(7).toFloat(), paint)
            paint.color = DarkColors.PURPLE
            canvas.drawCircle(cx, cy, radius * 0.34f, paint)
            paint.color = DarkColors.TEXT
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = dp(20).toFloat()
            paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(deck.label, cx, cy + dp(7), paint)
            paint.textSize = dp(12).toFloat()
            paint.typeface = Typeface.DEFAULT
            val name = if (deck.loaded) deck.trackName else "empty"
            canvas.drawText(name.take(22), cx, cy + radius * 0.52f, paint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val deck = player.djDecks.deck(deckIndex)
            val cx = width / 2.0
            val cy = height / 2.0
            val angle = kotlin.math.atan2(event.y - cy, event.x - cx)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touching = true
                    lastAngle = angle
                    lastTimeMs = event.eventTime
                    parent?.requestDisallowInterceptTouchEvent(true)
                    if (deck.loaded) deck.scratch(0.0)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!touching) return true
                    var delta = angle - lastAngle
                    while (delta > Math.PI) delta -= 2 * Math.PI
                    while (delta < -Math.PI) delta += 2 * Math.PI
                    val dt = (event.eventTime - lastTimeMs) / 1000.0
                    if (dt > 0.001 && deck.loaded) {
                        // 33 rpm = 3.49 rad/s at normal speed.
                        deck.scratch((delta / dt) / 3.49)
                    }
                    lastAngle = angle
                    lastTimeMs = event.eventTime
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    touching = false
                    deck.scratch(null)
                    parent?.requestDisallowInterceptTouchEvent(false)
                    performClick()
                }
            }
            return true
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }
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
        views.add(label("Separate tracks — music and vocals", 18f, bold = true))
        views.addAll(musicVocalMixViews(vocalStartBar))
        views.add(
            weightedButtonRow(
                56,
                btn("Export Mix (WAV)", 17f) { exportWav() } to 1f,
                btn("Export Stems ZIP", 17f) { exportStems() } to 1f,
                btn("Sync / Align All", 17f) {
                    TrackMix.alignAll(project)
                    scheduleAutosave(); refreshContent()
                    setStatus("Synced: music and vocal tracks aligned to the bar.")
                } to 1f
            )
        )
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
                    "Volume",
                    (eachChannel.volume * 100).roundToInt(),
                    { "$it%" },
                    onDone = {
                        if (!player.playing) {
                            previewNote(
                                eachChannel.instrument,
                                if (eachChannel.sampleFileName != null) {
                                    eachChannel.sampleRootMidi
                                } else {
                                    eachChannel.instrument.defaultMidi
                                },
                                index
                            )
                        }
                    }
                ) { eachChannel.volume = it / 100f }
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
        val headerArt = com.bunny.darktonedawlite.ui.DarkHeaderView(this)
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
        nameInput.setTextColor(DarkColors.TEXT)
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
        views.add(hint(
            "Saves under the song name above, in your songs folder " +
                "(${saveLoadFolders.folderLabel(SaveKind.SONGS)}). " +
                "The app also autosaves by itself."))
        views.add(btn("Save Song As… (pick the place yourself)", 18f) {
            saveSongAs()
        })

        val loadButton = btn("Load a Saved Song ▾", 18f) { showLoadChoice() }
        views.add(loadButton)

        views.add(label("Load from other places", 19f, bold = true))
        val loadFromButton = btn("Load From Other Places ▾", 18f) { showLoadFromMenu() }
        views.add(loadFromButton)
        views.add(
            hint(
                "Audio files (WAV, MP3, M4A, OGG, FLAC — whatever this phone can decode), " +
                    "MIDI files from other music makers, DarkToneDAW Lite project/stems ZIPs, " +
                    "and one-shot sounds for channels. You can also open or share a file " +
                    "to DarkToneDAW Lite from another app. " +
                    "Only load sounds you have the right to use — your own recordings, " +
                    "or files you bought or were given permission for."
            )
        )
        addSaveLoadSettings(views)

        val beatboxButton = btn("Beatbox It — mouth beat to blocks", 18f) {
            showBeatboxDialog()
        }
        styleButton(beatboxButton, DarkColors.RED_DARK, DarkColors.RED)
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
        val exportWavButton = btn("Export Mix — Whole Song WAV", 18f) { exportWav() }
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
                "Exports go to your exports folder " +
                    "(${saveLoadFolders.folderLabel(SaveKind.EXPORTS)}). " +
                    "If that folder is gone, Downloads is used, and if " +
                    "that is not possible the share sheet opens instead."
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
        val exportStemsButton = btn("Export Stems — Music + Each Vocal Track (ZIP)", 18f) { exportStems() }
        views.add(exportStemsButton)
        views.add(
            hint(
                "Stems: Music together, each named vocal track, vocals " +
                    "all together, and one WAV per music row — zipped, all " +
                    "starting at the same time so they line up anywhere."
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

        views.add(label("Information — channels/rows, no limit", 19f, bold = true))
        views.add(
            hint(
                "Add as many channels/rows as you want — no limit. " +
                    "On the Pattern screen tap ＋ Add Channel and pick a " +
                    "sound; every row also has its own ✕ Remove button " +
                    "(it asks first, and the last row cannot be removed), " +
                    "and ⧉ Duplicate Chosen Row copies a row. New songs " +
                    "still start with 10 rows."
            )
        )
        views.add(label(
            "Information — vocal rows, voice panel + copy/paste", 19f, bold = true))
        views.add(
            hint(
                "Vocals live on the grid: 3 vocal rows under the " +
                    "music rows. Tap a vocal row name, its 🎤 Voice " +
                    "button, or a vocal block and the FULL Vocals-page " +
                    "panel opens right on the grid — all 48 presets, " +
                    "pitch/tone, Cluster/Monster/Grit/Metal/" +
                    "distortion/reverb/EQ, the whole Vocal Rack, " +
                    "volume/pan, Save Vocals This Way and My Vocals, " +
                    "for that row. Every change applies immediately " +
                    "and is heard live with the music while it plays: " +
                    "no apply button, no restarting playback. The " +
                    "record/play buttons and ■ Stop Vocals stay at " +
                    "the top of the panel. Block tools (move, copy, " +
                    "remove, split, trim) are inside the panel. " +
                    "Add or duplicate vocal rows under the " +
                    "grid. To copy grid stuff: turn Select blocks ON above the " +
                    "grid and drag over the squares (hold near an edge and " +
                    "the grid scrolls while the highlight grows; two " +
                    "fingers move the screen; or use Select by numbers), " +
                    "tap Copy, then Paste " +
                    "and tap where it should go. Cut, Duplicate, Delete " +
                    "and Undo are there too. Music notes paste on music " +
                    "rows and vocal blocks on vocal rows."
            )
        )
        views.add(label("Information — MIDI keyboard/controller", 19f, bold = true))
        views.add(
            hint(
                "A MIDI keyboard/controller controls DarkToneDAW Lite. " +
                    "Plug in a USB MIDI keyboard, or pair a Bluetooth MIDI " +
                    "keyboard in Android Bluetooth settings first. Then tap " +
                    "MIDI Keyboard below or on the Keys tab and tap Connect. " +
                    "It plays the chosen row, the sustain pedal works, and " +
                    "MIDI Learn can give one knob the master-volume job. " +
                    "Tap Record My Keys and your MIDI playing records into " +
                    "the row chart, just like the touch keys."
            )
        )
        views.add(midiKeyboardButton())
        views.add(label("Look", 19f, bold = true))
        val themeButton = btn("Theme: ${DarkColors.themeName} ▾", 18f) {
            showChoice("Choose the look", DarkColors.THEMES) { index ->
                DarkColors.applyTheme(DarkColors.THEMES[index])
                savePreferences()
                rebuildUi()
                setStatus("Look changed to ${DarkColors.themeName}.")
            }
        }
        views.add(themeButton)
        views.add(hint("Violet Dark, Blood Red, Toxic Teal, Mono, Cathedral Gold or Ultraviolet. Remembered next time."))
        val aboutButton = btn("About and Licences", 18f) { showAbout() }
        views.add(aboutButton)
        views.add(label("DarkToneDAW Lite — version $VERSION", 16f))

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
        val donateButton = btn("Donate: Cash App \$Zoeflapjacks", 18f) {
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
        styleButton(donateButton, DarkColors.PANEL_DARK, DarkColors.MAGENTA)
        views.add(donateButton)
        views.add(hint("Tap to open Cash App. Long-press to copy the tag."))
        views.add(hint("You can find me Bunny Xoii on Facebook"))

        return scrollColumn(*views.toTypedArray())
    }

    private fun copyDonateTag() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Cash App tag", "\$Zoeflapjacks"))
        setStatus("Cash App tag \$Zoeflapjacks copied.")
    }

    // =====================================================================
    // Where things save and load (3.23): each kind (songs, vocals,
    // exports, load-from) has its OWN folder choice, picked with
    // Android's folder picker (SAF), remembered with persisted
    // permission, plus recent files/folders per kind. No choice =
    // the plain default. A chosen folder that is gone or lost its
    // permission falls back to the plain default with plain words —
    // work is never lost. Songs/vocals always keep an inside copy
    // too, so Load a Saved Song / My Vocals work either way.
    // =====================================================================

    private fun persistSaveLoadFolders() {
        try {
            getSharedPreferences("darktonedaw", Context.MODE_PRIVATE)
                .edit()
                .putString("saveLoadFolders", saveLoadFolders.encode())
                .apply()
        } catch (e: Exception) {
            // Remembering must never crash a save.
        }
    }

    private fun rememberRecent(
        kind: SaveKind, recentKind: RecentKind, uri: String, label: String
    ) {
        saveLoadFolders.addRecent(
            RecentItem(
                recentKind, kind, uri, label,
                System.currentTimeMillis()
            )
        )
        persistSaveLoadFolders()
    }

    /** Does her chosen folder still exist, permission and all? */
    private fun chosenFolderUsable(kind: SaveKind): Boolean {
        val choice = saveLoadFolders.choice(kind) ?: return false
        val treeUri = Uri.parse(choice.uri)
        val permitted = contentResolver.persistedUriPermissions.any {
            it.uri == treeUri && (it.isReadPermission || it.isWritePermission)
        }
        if (!permitted) return false
        return try {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri, DocumentsContract.getTreeDocumentId(treeUri)
            )
            contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null, null, null
            )?.use { it.moveToFirst() } ?: false
        } catch (e: Exception) {
            false
        }
    }

    /** Files sitting in her chosen folder for [kind]: name to uri. */
    private fun listChosenFolder(kind: SaveKind): List<Pair<String, Uri>> {
        val choice = saveLoadFolders.choice(kind) ?: return emptyList()
        if (!chosenFolderUsable(kind)) return emptyList()
        val treeUri = Uri.parse(choice.uri)
        return try {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri, DocumentsContract.getTreeDocumentId(treeUri)
            )
            val out = mutableListOf<Pair<String, Uri>>()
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
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        continue
                    }
                    out.add(
                        name to DocumentsContract
                            .buildDocumentUriUsingTree(treeUri, docId)
                    )
                }
            }
            out.sortedBy { it.first.lowercase() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Write bytes into her chosen folder for [kind]. Songs/exports
     * save over the same name (like Save always has); vocals get a
     * fresh "(2)" name so a take never overwrites another.
     * Throws on failure — callers fall back to the plain default.
     */
    private fun writeToChosenFolder(
        kind: SaveKind, fileName: String, mime: String,
        bytes: ByteArray, overwrite: Boolean
    ): Uri {
        val choice = saveLoadFolders.choice(kind)
            ?: throw IllegalStateException("no folder chosen")
        val treeUri = Uri.parse(choice.uri)
        val existing = listChosenFolder(kind)
        val sameName = existing.firstOrNull {
            it.first.equals(fileName, ignoreCase = true)
        }
        val target: Uri = when {
            sameName != null && overwrite -> sameName.second
            else -> {
                val name = if (sameName != null) {
                    SaveLoadFolders.uniqueName(
                        existing.map { it.first }, fileName)
                } else {
                    fileName
                }
                val treeDocUri = DocumentsContract
                    .buildDocumentUriUsingTree(
                        treeUri,
                        DocumentsContract.getTreeDocumentId(treeUri)
                    )
                DocumentsContract.createDocument(
                    contentResolver, treeDocUri, mime, name
                ) ?: throw IllegalStateException(
                    "Android would not make the file there")
            }
        }
        contentResolver.openOutputStream(target, "wt")?.use { stream ->
            stream.write(bytes)
        } ?: throw IllegalStateException("could not open it for writing")
        return target
    }

    /**
     * Copy a saved thing to her chosen folder (background), then
     * say plainly where it went — or that the folder is gone and
     * the plain default copy is the one that counts.
     */
    private fun mirrorToChosenFolder(
        kind: SaveKind, fileName: String, mime: String,
        bytes: ByteArray, overwrite: Boolean,
        onDone: (String) -> Unit
    ) {
        if (saveLoadFolders.choice(kind) == null) return
        Thread({
            val message = try {
                val decision = saveLoadFolders.decide(
                    kind, chosenFolderUsable(kind))
                if (!decision.useChosenFolder) {
                    decision.fallbackMessage
                        ?: "Using the plain default (${kind.plainDefault})."
                } else {
                    val uri = writeToChosenFolder(
                        kind, fileName, mime, bytes, overwrite)
                    rememberRecent(
                        kind, RecentKind.FILE, uri.toString(), fileName)
                    "Saved \"$fileName\" in your ${kind.title.lowercase()} " +
                        "folder (${decision.folderLabel})."
                }
            } catch (e: Exception) {
                "Your ${kind.title.lowercase()} folder could not be " +
                    "written (${e.message}). Nothing is lost — the " +
                    "copy in the plain default (${kind.plainDefault}) " +
                    "is saved. Pick the folder again in Project → " +
                    "Where things save and load if you want."
            }
            handler.post { onDone(message) }
        }, "darktone-mirror-folder").apply { isDaemon = true }.start()
    }

    private fun mirrorVocalToChosenFolder(fileName: String, bytes: ByteArray) {
        if (saveLoadFolders.choice(SaveKind.VOCALS) == null) {
            rememberRecent(
                SaveKind.VOCALS, RecentKind.FILE,
                Uri.fromFile(File(vocalsDir(), fileName)).toString(),
                fileName
            )
            return
        }
        mirrorToChosenFolder(
            SaveKind.VOCALS, fileName, "audio/wav", bytes,
            overwrite = false
        ) { message -> setStatus(message) }
    }

    /** Where a file picker should start for [kind], if she chose. */
    private fun loadStartUri(kind: SaveKind): Uri? {
        val choice = saveLoadFolders.choice(kind) ?: return null
        if (!chosenFolderUsable(kind)) return null
        return try {
            val treeUri = Uri.parse(choice.uri)
            DocumentsContract.buildDocumentUriUsingTree(
                treeUri, DocumentsContract.getTreeDocumentId(treeUri)
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun pickFolderFor(kind: SaveKind) {
        pendingFolderKind = kind
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        )
        val start = loadStartUri(kind)
        if (start != null && Build.VERSION.SDK_INT >= 26) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, start)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_CHOOSE_FOLDER)
            setStatus(
                "Pick the folder for ${kind.title.lowercase()}. " +
                    "Android will ask you to allow it — tap Use " +
                    "this folder, then Allow."
            )
        } catch (e: Exception) {
            setStatus("No folder picker opened on this phone: ${e.message}")
        }
    }

    private fun onFolderChosen(kind: SaveKind, uri: Uri, flags: Int) {
        val takeFlags = flags and (
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                if (takeFlags != 0) takeFlags
                else Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: Exception) {
            setStatus(
                "Android would not remember that folder, so it " +
                    "cannot be your ${kind.title.lowercase()} folder. " +
                    "Nothing changed — the plain default " +
                    "(${kind.plainDefault}) is still used."
            )
            return
        }
        val label = SaveLoadFolders.prettyFolderLabel(
            uri.toString(), "Chosen folder")
        saveLoadFolders.setChoice(kind, FolderChoice(uri.toString(), label))
        rememberRecent(kind, RecentKind.FOLDER, uri.toString(), label)
        persistSaveLoadFolders()
        if (currentTab == Tab.MENU) refreshContent()
        setStatus(
            "${kind.title} folder is now \"$label\". Remembered — " +
                "${kind.whatGoesThere.lowercase()}."
        )
    }

    private fun clearFolderFor(kind: SaveKind) {
        saveLoadFolders.choice(kind)?.let { choice ->
            try {
                contentResolver.releasePersistableUriPermission(
                    Uri.parse(choice.uri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (e: Exception) {
                // Already gone; clearing our choice is what matters.
            }
        }
        saveLoadFolders.setChoice(kind, null)
        persistSaveLoadFolders()
        if (currentTab == Tab.MENU) refreshContent()
        setStatus(
            "${kind.title} are back to the plain default: " +
                "${kind.plainDefault}."
        )
    }

    /** Big plain settings: one block per kind, in the Project tab. */
    private fun addSaveLoadSettings(views: MutableList<View>) {
        views.add(label("Where things save and load", 20f, bold = true))
        views.add(hint(
            "You choose where each kind of thing goes — songs, " +
                "vocals, exports, and where loading starts. Each " +
                "one remembers its own folder. Choosing nothing is " +
                "fine: the plain defaults always work. If a chosen " +
                "folder is deleted or Android takes permission " +
                "away, the app uses the plain default and tells " +
                "you — nothing is ever lost. Songs and vocals also " +
                "keep a copy inside the app, so Load a Saved Song " +
                "and My Vocals always work."
        ))
        for (kind in SaveKind.values()) {
            views.add(label(kind.title, 19f, bold = true))
            views.add(hint(
                "${kind.whatGoesThere}. Now: " +
                    saveLoadFolders.folderLabel(kind) +
                    if (saveLoadFolders.choice(kind) == null) {
                        " (plain default)"
                    } else {
                        ""
                    }
            ))
            views.add(btn("Choose ${kind.title} Folder…", 18f) {
                pickFolderFor(kind)
            })
            if (saveLoadFolders.choice(kind) != null) {
                views.add(btn(
                    "Use Plain Default for ${kind.title} " +
                        "(${kind.plainDefault})", 17f
                ) { clearFolderFor(kind) })
            }
            val recents = saveLoadFolders.recentsFor(kind)
            if (recents.isNotEmpty()) {
                views.add(label("Recent ${kind.title.lowercase()}", 17f, bold = true))
                for (recent in recents) {
                    val text = if (recent.kind == RecentKind.FOLDER) {
                        "↩ Folder: ${recent.label}"
                    } else {
                        "↩ ${recent.label}"
                    }
                    views.add(btn(text, 17f) {
                        if (recent.kind == RecentKind.FOLDER) {
                            saveLoadFolders.setChoice(
                                kind,
                                FolderChoice(recent.uri, recent.label)
                            )
                            persistSaveLoadFolders()
                            if (chosenFolderUsable(kind)) {
                                refreshContent()
                                setStatus(
                                    "${kind.title} folder is now " +
                                        "\"${recent.label}\" again.")
                            } else {
                                saveLoadFolders.setChoice(kind, null)
                                persistSaveLoadFolders()
                                refreshContent()
                                setStatus(
                                    "That folder is gone, or Android " +
                                        "took permission away. Using " +
                                        "the plain default " +
                                        "(${kind.plainDefault}) — pick " +
                                        "the folder again with Choose " +
                                        "${kind.title} Folder.")
                            }
                        } else {
                            importFromUri(
                                Uri.parse(recent.uri),
                                when (kind) {
                                    SaveKind.VOCALS ->
                                        ImportPurpose.VOCAL_AUDIO
                                    SaveKind.SONGS ->
                                        ImportPurpose.PROJECT_OR_ZIP
                                    else -> ImportPurpose.ANY
                                }
                            )
                        }
                    })
                }
                views.add(btn("Clear Recent ${kind.title}", 16f) {
                    saveLoadFolders.clearRecents(kind)
                    persistSaveLoadFolders()
                    refreshContent()
                    setStatus("Recent ${kind.title.lowercase()} cleared.")
                })
            }
        }
    }

    private fun projectsDir(): File {
        val dir = File(filesDir, "projects")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun safeFileName(name: String): String {
        // Capped so a very long song name can never make a file
        // name the phone refuses; no trailing spaces or dots.
        val cleaned = name.trim().replace(Regex("[^A-Za-z0-9 _-]"), "")
            .trim().take(180).trimEnd(' ', '.')
        return if (cleaned.isEmpty()) "Untitled Song" else cleaned
    }

    private fun saveProjectToFile() {
        try {
            val fileName = safeFileName(project.name) + ".json"
            val json = EngineBridge.saveProject(project)
            val file = File(projectsDir(), fileName)
            file.writeText(json)
            autosave()
            rememberRecent(
                SaveKind.SONGS, RecentKind.FILE,
                Uri.fromFile(file).toString(), fileName
            )
            if (saveLoadFolders.choice(SaveKind.SONGS) == null) {
                setStatus(
                    "Song \"${project.name}\" saved inside the app. " +
                        "Pick a songs folder below if you want your " +
                        "own copy somewhere else too."
                )
            } else {
                setStatus("Song \"${project.name}\" saved. Copying it " +
                    "to your songs folder…")
                mirrorToChosenFolder(
                    SaveKind.SONGS, fileName, "application/json",
                    json.toByteArray(Charsets.UTF_8), overwrite = true
                ) { message -> setStatus(message) }
            }
        } catch (e: Exception) {
            setStatus("The song could not be saved: ${e.message}")
        }
    }

    /** Save Song As…: Android's own file picker, she picks the place. */
    private fun saveSongAs() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.type = "application/json"
        intent.putExtra(
            Intent.EXTRA_TITLE, safeFileName(project.name) + ".json")
        val start = loadStartUri(SaveKind.SONGS)
        if (start != null && Build.VERSION.SDK_INT >= 26) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, start)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_SAVE_SONG_AS)
        } catch (e: Exception) {
            setStatus("No file picker opened on this phone: ${e.message}")
        }
    }

    private fun showLoadChoice() {
        // Inside saved songs, songs in her chosen songs folder,
        // recent song files, and the picker — one big plain list.
        val labels = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()
        val files = projectsDir().listFiles { file -> file.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
        for (file in files) {
            labels.add(file.name.removeSuffix(".json"))
            actions.add {
                try {
                    val loaded = EngineBridge.loadProject(file.readText())
                    rememberRecent(
                        SaveKind.SONGS, RecentKind.FILE,
                        Uri.fromFile(file).toString(), file.name)
                    replaceProject(
                        loaded,
                        "Song \"${loaded.name}\" loaded. Press Play to hear it.")
                } catch (e: Exception) {
                    setStatus("That saved song could not be loaded: ${e.message}")
                }
            }
        }
        for ((name, uri) in listChosenFolder(SaveKind.SONGS)) {
            if (!SaveLoadFolders.isSongFile(name)) continue
            if (files.any { it.name == name }) continue
            labels.add("$name  (your songs folder)")
            actions.add { importFromUri(uri, ImportPurpose.PROJECT_OR_ZIP) }
        }
        for (recent in saveLoadFolders.recentsFor(SaveKind.SONGS)) {
            if (recent.kind != RecentKind.FILE) continue
            if (labels.any { it == recent.label.removeSuffix(".json") }) continue
            labels.add("Recent: ${recent.label}")
            actions.add {
                importFromUri(
                    Uri.parse(recent.uri), ImportPurpose.PROJECT_OR_ZIP)
            }
        }
        labels.add("Pick a song file from anywhere…")
        actions.add { pickImportFile(ImportPurpose.PROJECT_OR_ZIP) }
        if (files.isEmpty() && labels.size == 1) {
            setStatus(
                "No saved songs yet. Tap Save Song first, or pick a " +
                    "song file from anywhere.")
        }
        showChoice("Load which saved song?", labels) { index ->
            actions.getOrNull(index)?.invoke()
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
    private fun runExport(what: String, work: () -> Pair<File, String>) {
        setStatus("Making $what of \"${project.name}\"... this can take a moment.")
        Thread({
            try {
                loadMediaCache()
                val (file, mime) = work()
                lastExportFile = file
                lastExportMime = mime
                // Her chosen exports folder first (3.23); the plain
                // default (Downloads, then share sheet) if there is
                // none, or it is gone / permission was taken away.
                var chosenMessage: String? = null
                var fallbackMessage: String? = null
                if (saveLoadFolders.choice(SaveKind.EXPORTS) != null) {
                    val decision = saveLoadFolders.decide(
                        SaveKind.EXPORTS,
                        chosenFolderUsable(SaveKind.EXPORTS))
                    if (decision.useChosenFolder) {
                        try {
                            val uri = writeToChosenFolder(
                                SaveKind.EXPORTS, file.name, mime,
                                file.readBytes(), overwrite = true)
                            rememberRecent(
                                SaveKind.EXPORTS, RecentKind.FILE,
                                uri.toString(), file.name)
                            chosenMessage =
                                "Saved: ${file.name} — in your exports " +
                                    "folder (${decision.folderLabel})."
                        } catch (e: Exception) {
                            fallbackMessage =
                                "Your exports folder could not be " +
                                    "written (${e.message}). Nothing " +
                                    "is lost — using the plain default " +
                                    "instead."
                        }
                    } else {
                        fallbackMessage = decision.fallbackMessage
                    }
                }
                if (chosenMessage != null) {
                    handler.post { setStatus(chosenMessage!!) }
                } else {
                    val inDownloads = copyToDownloads(file, mime)
                    rememberRecent(
                        SaveKind.EXPORTS, RecentKind.FILE,
                        Uri.fromFile(file).toString(), file.name)
                    handler.post {
                        val prefix = fallbackMessage?.let { "$it " } ?: ""
                        if (inDownloads) {
                            setStatus(
                                prefix + "Saved: ${file.name} — in " +
                                    "your Downloads folder.")
                        } else {
                            setStatus(
                                prefix + "Saved: ${file.name}. Choose " +
                                    "where to send it in the share sheet.")
                            shareFile(file, mime)
                        }
                    }
                }
            } catch (e: Exception) {
                handler.post { setStatus("Export failed: ${e.message}") }
            }
        }, "darktonedaw-export").apply { isDaemon = true }.start()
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
        runExport("a MIDI file of the whole song") {
            val file = File(exportsDir(), safeFileName(project.name) + ".mid")
            file.writeBytes(EngineBridge.midiSong(project))
            file to "audio/midi"
        }
    }

    private fun exportMidiPattern() {
        val patternIndex = currentPatternIndex
        val patternName = pattern.name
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
        runExport("a project file") {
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
                safeFileName(project.name) + ".darktone.zip"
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
            values.put("relative_path", "Download/DarkToneDAW Lite")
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
                .authority("com.bunny.darktonedawlite.exports")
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
        val subject = Uri.encode("DarkToneDAW Lite problem report")
        val body = Uri.encode(
            "What happened:\n\n\n" +
                "---\n" +
                "DarkToneDAW Lite version $VERSION\n" +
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
        // Prune first (v2.3.9): these caches only ever grew, so
        // every song/vocal/clip/sample touched in a long session
        // stayed in memory. Keep only what this song references
        // (plus the newest vocal, which previews rely on); files
        // stay on disk and reload on demand.
        val keepVocals = project.vocalClips.map { it.fileName }.toMutableSet()
        lastVocalFile?.let { keepVocals.add(it) }
        vocalAudio.keys.retainAll(keepVocals)
        clipAudio.keys.retainAll(project.audioClips.map { it.fileName }.toSet())
        sampleAudio.keys.retainAll(
            project.patterns.flatMap { pat ->
                pat.channels.mapNotNull { it.sampleFileName }
            }.toSet()
        )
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
                "Load a DarkToneDAW Lite project or stems ZIP",
                "Load a one-shot sound for a channel",
                "Load audio as a vocal (with vocal presets)"
            )
        ) { index ->
            when (index) {
                0 -> pickImportFile(ImportPurpose.AUDIO_CLIP)
                1 -> pickImportFile(ImportPurpose.MIDI)
                2 -> pickImportFile(ImportPurpose.PROJECT_OR_ZIP)
                3 -> pickImportFile(ImportPurpose.SAMPLE)
                4 -> pickImportFile(ImportPurpose.VOCAL_AUDIO)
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
        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        // Start where she said loads come from (3.23).
        val startKind = when (purpose) {
            ImportPurpose.VOCAL_AUDIO -> SaveKind.VOCALS
            ImportPurpose.PROJECT_OR_ZIP -> SaveKind.SONGS
            else -> SaveKind.LOAD_FROM
        }
        val start = loadStartUri(startKind)
            ?: loadStartUri(SaveKind.LOAD_FROM)
        if (start != null && Build.VERSION.SDK_INT >= 26) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, start)
        }
        intent.type = "*/*"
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
        when (requestCode) {
            REQUEST_CHOOSE_FOLDER -> {
                val uri = data?.data
                if (resultCode != RESULT_OK || uri == null) {
                    setStatus("No folder chosen — nothing changed.")
                    return
                }
                onFolderChosen(pendingFolderKind, uri, data.flags)
                return
            }
            REQUEST_SAVE_SONG_AS -> {
                val uri = data?.data
                if (resultCode != RESULT_OK || uri == null) {
                    setStatus("Nothing was saved there — your song " +
                        "is still autosaved in the app.")
                    return
                }
                try {
                    val json = EngineBridge.saveProject(project)
                    contentResolver.openOutputStream(uri, "wt")
                        ?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("could not open it")
                    // Also keep the inside copy, like Save Song.
                    File(projectsDir(),
                        safeFileName(project.name) + ".json")
                        .writeText(json)
                    autosave()
                    rememberRecent(
                        SaveKind.SONGS, RecentKind.FILE, uri.toString(),
                        displayNameFor(uri))
                    setStatus(
                        "Song \"${project.name}\" saved where you " +
                            "picked (${displayNameFor(uri)}).")
                } catch (e: Exception) {
                    setStatus("The song could not be saved there: " +
                        "${e.message}. It is still autosaved in the app.")
                }
                return
            }
            REQUEST_IMPORT_FILE -> {
                val uri = data?.data
                if (resultCode != RESULT_OK || uri == null) {
                    setStatus("Nothing was loaded.")
                    return
                }
                // Keep permission so Recent can open it again later.
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (e: Exception) {
                    // Picker did not offer it; loading still works now.
                }
                val kind = when (pendingImportPurpose) {
                    ImportPurpose.VOCAL_AUDIO -> SaveKind.VOCALS
                    ImportPurpose.PROJECT_OR_ZIP -> SaveKind.SONGS
                    else -> SaveKind.LOAD_FROM
                }
                rememberRecent(
                    kind, RecentKind.FILE, uri.toString(),
                    displayNameFor(uri))
                if (kind != SaveKind.LOAD_FROM) {
                    rememberRecent(
                        SaveKind.LOAD_FROM, RecentKind.FILE,
                        uri.toString(), displayNameFor(uri))
                }
                importFromUri(uri, pendingImportPurpose)
            }
        }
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
        }, "darktonedaw-import").apply { isDaemon = true }.start()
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
            ImportPurpose.DJ_A, ImportPurpose.DJ_B -> {
                val index = if (purpose == ImportPurpose.DJ_A) 0 else 1
                val deck = player.djDecks.deck(index)
                val problem = deck.load(displayName, DjSourceKind.FILE, stereo)
                if (currentTab == Tab.DJ) refreshContent()
                setStatus(problem ?: "Deck ${deck.label}: \"$displayName\" loaded. " +
                    "Your song project is untouched.")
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
        val existing = project.vocalClips.firstOrNull { it.fileName == fileName }
        if (existing == null) {
            project.vocalClips.add(
                VocalClip(
                    fileName, vocalStartBar, vocalPreset, 0.9f,
                    vocalParams.copy(), trackId = selectedVocalTrack().id
                )
            )
        }
        refreshPlayerMedia()
        scheduleAutosave()
        // Stay exactly where she is (grid panel or Vocals page):
        // scroll and place stay put, the vocal lands on the
        // chosen row at the starts-at bar.
        refreshContent()
        setStatus(
            "\"$displayName\" loaded as a vocal on " +
                "\"${selectedVocalTrack().name}\" at bar ${vocalStartBar + 1} with the " +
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
                    // Under the audio lock: see loadLoop.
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
                "This ZIP holds a whole DarkToneDAW Lite project with ${zip.media.size} audio " +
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
                }, "darktonedaw-zip-import").apply { isDaemon = true }.start()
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
            }, "darktonedaw-stems-import").apply { isDaemon = true }.start()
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
                    "Choose which DarkToneDAW Lite sound plays each track. " +
                    "Drum tracks can split by drum note (kick/snare/hat/clap/pipe)." +
                    if (result.warnings.isEmpty()) ""
                    else "\n\n" + result.warnings.joinToString("\n"),
                17f
            )
        )
        val scrollContent = LinearLayout(this)
        scrollContent.orientation = LinearLayout.VERTICAL
        val trackButtons = HashMap<Int, Button>()
        fun trackButtonText(track: com.bunny.darktonedawlite.engine.MidiTrackImport): String {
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
        preserveScroll(scroll, "dialog:trackButtonText:scroll")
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
        styleButton(loadButton, DarkColors.RED_DARK, DarkColors.RED)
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
                }, "darktonedaw-clip-preview").apply { isDaemon = true }.start()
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
        preserveScroll(scroll, "dialog:changed:scroll")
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
        stopPreview()
        previewPlaying = true
        val thread = Thread({
            try {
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
                previewTrack = track
                track.play()
                handler.post { setStatus("Playing $what.") }
                val chunk = ShortArray(4096)
                var index = 0
                while (previewPlaying && index < stereo.size) {
                    val count = minOf(chunk.size, stereo.size - index)
                    for (i in 0 until count) {
                        chunk[i] = (stereo[index + i].coerceIn(-1f, 1f) * 32767f)
                            .toInt().toShort()
                    }
                    track.write(chunk, 0, count)
                    index += count
                }
                try { track.stop() } catch (e: Exception) { /* ignore */ }
                track.release()
                if (previewTrack === track) previewTrack = null
                previewPlaying = false
            } catch (e: Exception) {
                previewPlaying = false
                handler.post { setStatus("Playback failed: ${e.message}") }
            }
        }, "darktonedaw-preview")
        thread.isDaemon = true
        previewThread = thread
        thread.start()
    }

    // =====================================================================
    // Beatbox it: mouth beat -> sequencer blocks, layered takes, undo.
    // =====================================================================

    private fun showBeatboxDialog(overSong: Boolean = false) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("Beatbox it", 22f, bold = true))
        column.addView(
            label(
                "Make the beat with your mouth and DarkToneDAW Lite fills in the blocks.\n\n" +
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
        preserveScroll(scroll, "dialog:showBeatboxDialog:scroll")
        scroll.addView(controls)
        column.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        val recordButton = btn(
            if (overSong) "● Beatbox Over Vocals + Music" else "Record My Beatbox",
            20f
        ) {
            dialog.dismiss()
            requestMicThen({ recordBeatbox(overSong) }, "your beatboxing")
        }
        styleButton(recordButton, DarkColors.RED_DARK, DarkColors.RED)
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

    private fun requestMicThen(action: () -> Unit, what: String = "your beatboxing") {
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
                "DarkToneDAW Lite needs the microphone to hear $what. " +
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

    /**
     * Count-in clicks (4 beats), then record exactly the chosen bars.
     * With [overSong], vocals + music start playing the moment
     * recording starts, so the beatbox lands over the vocal in time.
     */
    private fun recordBeatbox(overSong: Boolean = false) {
        if (beatboxRecording) return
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
                if (overSong) {
                    // Session-only overrides; saved mute/solo, mode
                    // and the pattern never change for a take.
                    auditionKey = "both"
                    player.playFromBar(
                        vocalStartBar, project.stepsPerBar,
                        musicOverride = true, vocalsOverride = true
                    )
                    handler.post { updateTransport() }
                }
                handler.post {
                    setStatus(
                        if (overSong) {
                            "Beatbox now! Vocals + music playing, recording " +
                                "$bars bar(s) over them..."
                        } else {
                            "Beatbox now! Recording $bars bar(s)..."
                        }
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
            } catch (e: Exception) {
                handler.post {
                    beatboxRecording = false
                    setStatus("Beatbox recording failed: ${e.message}")
                }
            }
        }, "darktonedaw-beatbox")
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
                    chunk[i] = (stereo[index + i].coerceIn(-1f, 1f) * 32767f)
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
            }, "darktonedaw-metronome").apply { isDaemon = true }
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
                // Rows, notes and normalising change the project
                // under the audio lock: see loadLoop.
                val layer = player.withAudioLock {
                    // Make sure every row sound has a channel row
                    // to land on.
                    for (kind in BeatboxKind.values()) {
                        val inst = beatboxRowInstruments[kind] ?: kind.instrument
                        if (pattern.channels.none { it.instrument == inst }) {
                            for (eachPattern in project.patterns) {
                                eachPattern.channels.add(Channel.defaultFor(inst))
                            }
                        }
                    }
                    val applied = Beatbox.applyToPattern(
                        project, pattern, result.hits, bars,
                        strength = beatboxStrength,
                        swing = beatboxSwing,
                        rowInstruments = beatboxRowInstruments
                    )
                    normalizeProject(project)
                    applied
                }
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
        }, "darktonedaw-beatbox-analyse").apply { isDaemon = true }.start()
    }

    private fun showAbout() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.background = screenBackground()
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("About DarkToneDAW Lite", 20f, bold = true))
        val text = label(
            "DarkToneDAW Lite (version $VERSION)\n\n" +
                "FREE DAW for Android — a music maker for goth, industrial and hellektro, " +
                "designed for very low-performance phones: tiny, offline, no account, " +
                "no subscription, no ads. Made to be easy to use: " +
                "big buttons, plain words, and a drop-down menu for every choice.\n\n" +
                "Everything in here was made for this app: all the instrument sounds are " +
                "synthesised in code (no bundled samples, so it stays tiny), " +
                "all loops were composed for DarkToneDAW Lite, " +
                "and all effect and preset names are generic descriptions. " +
                "No other music program's sounds, loops, presets, artwork or names are used.\n\n" +
                "Licences: DarkToneDAW Lite is free and open source (MIT licence). " +
                "The app uses only the Android platform itself — no outside libraries are " +
                "bundled, so there are no third-party licence texts to include. " +
                "Music you make with it is yours.\n\n" +
                "Your songs and vocal recordings stay on this phone unless you export " +
                "or share them yourself. The app sends nothing anywhere on its own.\n\n" +
                "Channels/rows: add as many as you want — no limit " +
                    "(＋ Add Channel on the Pattern screen; ✕ Remove on " +
                    "every row). Vocals have 3 rows on the grid under " +
                    "the music rows, with their own adjustment boxes, " +
                    "and Select blocks / Select by numbers / Copy / Paste " +
                    "highlight squares across " +
                    "music and vocal rows together.\n\n" +
                "MIDI keyboard/controller: plug in USB or pair Bluetooth, " +
                "tap MIDI Keyboard on Keys or in Project Information, then " +
                "Connect. It plays and records through Record My Keys.\n\n" +
                "Loading from other places: you can load your own audio, MIDI, " +
                "project and stems files. Nothing third-party is bundled with the app. " +
                "You are responsible for the rights to whatever you load — only use " +
                "sounds you made, bought, or were given permission to use.",
            17f
        )
        val scroll = ScrollView(this)
        preserveScroll(scroll, "dialog:showAbout:scroll")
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
