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
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.text.InputType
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
import com.bunny.darktonedawlite.engine.AudioClip
import com.bunny.darktonedawlite.engine.AudioTools
import com.bunny.darktonedawlite.engine.Beatbox
import com.bunny.darktonedawlite.engine.BeatboxKind
import com.bunny.darktonedawlite.engine.Block
import com.bunny.darktonedawlite.engine.Channel
import com.bunny.darktonedawlite.engine.DemoProject
import com.bunny.darktonedawlite.engine.Engine
import com.bunny.darktonedawlite.engine.InstrumentId
import com.bunny.darktonedawlite.engine.ImportDetect
import com.bunny.darktonedawlite.engine.ImportKind
import com.bunny.darktonedawlite.engine.ImportLimits
import com.bunny.darktonedawlite.engine.Loops
import com.bunny.darktonedawlite.engine.MidiExport
import com.bunny.darktonedawlite.engine.MidiImport
import com.bunny.darktonedawlite.engine.MidiImportResult
import com.bunny.darktonedawlite.engine.NoteEvent
import com.bunny.darktonedawlite.engine.Pattern
import com.bunny.darktonedawlite.engine.Project
import com.bunny.darktonedawlite.engine.ProjectIO
import com.bunny.darktonedawlite.engine.UserVocalPreset
import com.bunny.darktonedawlite.engine.VocalChain
import com.bunny.darktonedawlite.engine.VocalClip
import com.bunny.darktonedawlite.engine.VocalParams
import com.bunny.darktonedawlite.engine.VocalPreset
import com.bunny.darktonedawlite.engine.WavIO
import com.bunny.darktonedawlite.engine.ZipImport
import com.bunny.darktonedawlite.engine.ZipImportResult
import com.bunny.darktonedawlite.engine.referencedMedia
import com.bunny.darktonedawlite.ui.AudioDecoder
import com.bunny.darktonedawlite.ui.AudioPlayer
import com.bunny.darktonedawlite.ui.CryptColors
import com.bunny.darktonedawlite.ui.ExportEncoders
import com.bunny.darktonedawlite.ui.KeyboardView
import com.bunny.darktonedawlite.ui.Names
import com.bunny.darktonedawlite.ui.PianoRollView
import com.bunny.darktonedawlite.ui.ProjectFactory
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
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
        samples: Map<String, FloatArray> = emptyMap()
    ): FloatArray = Engine.renderProject(project, vocals, clips, samples)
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
        samples: Map<String, FloatArray> = emptyMap()
    ): Map<String, FloatArray> {
        val usedPatterns = if (project.blocks.isEmpty()) {
            project.patterns
        } else {
            project.blocks.mapNotNull { project.patterns.getOrNull(it.patternIndex) }
        }
        val instruments = InstrumentId.values().filter { instrument ->
            usedPatterns.any { pattern ->
                pattern.channels.any { channel ->
                    channel.instrument == instrument && channel.notes.isNotEmpty()
                }
            }
        }
        val stems = linkedMapOf<String, FloatArray>()
        for (instrument in instruments) {
            stems[instrument.displayName] =
                Engine.renderStem(project, instrument, vocals, clips, samples)
        }
        if (project.vocalClips.isNotEmpty()) {
            stems["Vocals"] = Engine.renderVocalStem(project, vocals, clips, samples)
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
        private const val VERSION = "1.0"
        private const val REQUEST_RECORD_AUDIO = 41
        private const val REQUEST_IMPORT_FILE = 42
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
    private var pendingSampleChannelIndex: Int? = null
    private var pendingMicAction: (() -> Unit)? = null
    private var beatboxBars = 1
    private var beatboxStrength = 1f
    private var beatboxSwing = 0f
    private var beatboxMetronome = true
    private var beatboxKeepClip = true
    @Volatile private var beatboxRecording = false
    private var lastBeatboxLayerId: Int? = null
    private val beatboxRowInstruments = mutableMapOf<BeatboxKind, InstrumentId>()
    private var currentTab: Tab = Tab.PATTERN
    private var currentPatternIndex = 0
    private var selectedChannelIndex = 5 // Hellektro Bass by default
    private var modeSong = false
    private var recordArm = false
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
    private var vocalStartBar = 0

    // Recording (mic)
    @Volatile private var recording = false
    private var audioRecord: AudioRecord? = null
    private var recordThread: Thread? = null
    private val recordedChunks = mutableListOf<ShortArray>()
    @Volatile private var recordedSamples = 0
    private var recordStartedAt = 0L

    // Vocal preview playback
    @Volatile private var previewPlaying = false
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
    private var stepButtons: Array<Array<Button?>> = emptyArray()
    private var stepChannelButtons: Array<Button?> = emptyArray()
    private var lastPlayheadColumn = -2
    private var songCellButtons: List<List<Button>> = emptyList()
    private var songVocalButtons: List<Button> = emptyList()
    private var lastSongBar = -2
    private var pianoView: PianoRollView? = null
    private var keyboardView: KeyboardView? = null
    private var recordStatusText: TextView? = null
    private lateinit var bpmRowView: LinearLayout
    private lateinit var statusRowView: LinearLayout
    private lateinit var keyboardPanel: LinearLayout
    private lateinit var keysToggleButton: Button
    private var panelKeyboard: KeyboardView? = null
    private var panelPlayButton: Button? = null
    private var panelRecordButton: Button? = null
    private val panelTabButtons = mutableMapOf<Tab, Button>()

    private val handler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            pollPlayhead()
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
        player = AudioPlayer(project, vocalAudio, clipAudio, sampleAudio)
        player.syncLivePattern(pattern)
        player.setPattern(currentPatternIndex)
        player.setMode(modeSong, currentPatternIndex)
        buildRootLayout()
        showTab(Tab.PATTERN)
        setStatus(
            "Welcome to DarkToneDAW Lite. Press Play to hear \"${project.name}\". " +
                "Tap Loops for ready-made patterns, Keys to play, Vocal to record your voice, " +
                    "or Load from other places in the Project tab."
        )
        handleImportIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotation mid-song: activity is NOT recreated (manifest
        // configChanges), so project, tab, playhead, playback and any
        // vocal recording carry on. Just relayout for the new shape.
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
        player.startThread()
        handler.removeCallbacks(pollRunnable)
        handler.post(pollRunnable)
        updateTransport()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(pollRunnable)
        if (recording) stopRecording(save = true)
        stopPreview()
        keyboardView?.releaseAll()
        panelKeyboard?.releaseAll()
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

    override fun onDestroy() {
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

    private fun buttonBackground(fill: Int, stroke: Int): GradientDrawable {
        val drawable = GradientDrawable()
        drawable.shape = GradientDrawable.RECTANGLE
        drawable.cornerRadius = dp(10).toFloat()
        drawable.setColor(fill)
        drawable.setStroke(dp(2), stroke)
        return drawable
    }

    private fun styleButton(button: Button, fill: Int, stroke: Int, textColor: Int = CryptColors.TEXT) {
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
        scroll.setBackgroundColor(CryptColors.BG)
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
        column.setBackgroundColor(CryptColors.BG)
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

    private fun showConfirm(
        title: String,
        message: String,
        confirmText: String,
        onConfirm: () -> Unit
    ) {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setBackgroundColor(CryptColors.BG)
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
        column.setBackgroundColor(CryptColors.BG)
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
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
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
        if (::statusText.isInitialized) statusText.text = message
    }

    // =====================================================================
    // Root layout: transport (always visible) + tabs + content + status
    // =====================================================================

    private fun buildRootLayout() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(CryptColors.BG)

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

        // Transport row 2: BPM and pattern picker, reachable from everywhere.
        val bpmDown = btn("BPM −", 17f) { changeBpm(-1) }
        bpmDown.setOnLongClickListener { changeBpm(-5); true }
        bpmButton = btn("140 BPM", 18f) {
            showTextInput("Tempo in BPM (40 to 240)", project.bpm.roundToInt().toString(), true) { text ->
                val value = text.toIntOrNull()
                if (value != null) {
                    project.bpm = value.coerceIn(40, 240).toDouble()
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
        root.addView(tabsScroll)

        contentFrame = FrameLayout(this)
        contentFrame.setBackgroundColor(CryptColors.BG)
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
        keyboardPanel.setBackgroundColor(CryptColors.PANEL_DARK)
        keyboardPanel.visibility = View.GONE
        root.addView(
            keyboardPanel,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0)
        )

        setContentView(root)
        updateTransport()
    }

    private fun showTab(tab: Tab) {
        if (currentTab == Tab.KEYS && tab != Tab.KEYS) {
            keyboardView?.releaseAll()
        }
        currentTab = tab
        for ((eachTab, button) in tabButtons) {
            setButtonActive(button, eachTab == tab)
        }
        stepButtons = emptyArray()
        stepChannelButtons = emptyArray()
        songCellButtons = emptyList()
        songVocalButtons = emptyList()
        pianoView = null
        keyboardView = null
        recordStatusText = null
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
        scheduleAutosave()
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
            styleButton(playButton, CryptColors.RED, CryptColors.RED)
        } else {
            playButton.text = "Play"
            styleButton(playButton, CryptColors.PURPLE, CryptColors.PURPLE_BRIGHT)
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
                styleButton(button, CryptColors.RED, CryptColors.RED)
            } else {
                styleButton(button, CryptColors.PURPLE, CryptColors.PURPLE_BRIGHT)
            }
        }
        panelRecordButton?.let { button ->
            button.text = if (recordArm) "Record: ON" else "Record: Off"
            setButtonActive(button, recordArm, danger = true)
        }
    }

    private fun togglePlay() {
        if (player.playing) {
            player.stopTransport()
            recordingNotes.clear()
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
            setStatus(if (modeSong) "Play will play the whole song." else "Play will repeat the current pattern.")
        }
    }

    private fun toggleRecordArm() {
        recordArm = !recordArm
        updateTransport()
        setStatus(
            if (recordArm) {
                "Record is ON. Press Play, go to Keys, and what you play is written into " +
                    "pattern \"${pattern.name}\" for the ${Names.instrument(channel.instrument)} channel."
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
            "${index + 1}. ${eachPattern.name} (${eachPattern.lengthSteps} steps)"
        }
        showChoice("Choose a pattern", options) { index ->
            selectPattern(index)
            if (currentTab == Tab.PATTERN || currentTab == Tab.PIANO || currentTab == Tab.SONG) {
                refreshContent()
            }
        }
    }

    private fun selectPattern(index: Int) {
        currentPatternIndex = index.coerceIn(0, project.patterns.size - 1)
        stepPage = 0
        pianoPage = 0
        player.setPattern(currentPatternIndex)
        updateTransport()
        setStatus("Pattern \"${pattern.name}\" chosen.")
    }

    private fun showChannelChoice(onPicked: (() -> Unit)? = null) {
        val options = pattern.channels.mapIndexed { index, eachChannel ->
            "${index + 1}. ${Names.instrument(eachChannel.instrument)}" +
                if (index == selectedChannelIndex) "  (chosen now)" else ""
        }
        showChoice("Choose a channel", options) { index ->
            selectedChannelIndex = index
            setStatus(
                "${Names.instrument(channel.instrument)} channel chosen. " +
                    "Keys, Piano Roll and Mixer now work on this channel."
            )
            if (onPicked != null) onPicked() else refreshContent()
        }
    }

    /** Visible instrument drop-down — swapping a channel's sound, notes stay. */
    private fun showInstrumentChoice(channelIndex: Int) {
        val target = pattern.channels[channelIndex]
        val options = InstrumentId.values().map { instrument ->
            Names.instrument(instrument) +
                if (instrument == target.instrument) "  (sound now)" else ""
        }
        showChoice(
            "Choose the sound for channel ${channelIndex + 1} (notes stay the same)",
            options
        ) { index ->
            target.instrument = InstrumentId.values()[index]
            selectedChannelIndex = channelIndex
            setStatus(
                "Channel ${channelIndex + 1} now sounds like " +
                    "${Names.instrument(target.instrument)}. The notes did not change."
            )
            refreshContent()
            previewNote(target.instrument, ProjectFactory.defaultMidi(target.instrument))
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
    private fun previewNote(instrument: InstrumentId, midi: Int) {
        player.liveNoteOn(instrument, midi, 0.9f)
        handler.postDelayed({ player.liveNoteOff(instrument, midi) }, 450)
    }

    // =====================================================================
    // Project helpers: normalise, autosave, preferences, vocal cache
    // =====================================================================

    private fun normalizeProject(target: Project) {
        if (target.patterns.isEmpty()) {
            target.patterns.add(ProjectFactory.emptyPattern("Pattern 1", 16))
        }
        for (eachPattern in target.patterns) {
            eachPattern.lengthSteps = eachPattern.lengthSteps.coerceIn(16, 64)
            val instruments = InstrumentId.values()
            while (eachPattern.channels.size < instruments.size) {
                eachPattern.channels.add(
                    ProjectFactory.defaultChannel(instruments[eachPattern.channels.size])
                )
            }
            while (eachPattern.channels.size > instruments.size) {
                eachPattern.channels.removeAt(eachPattern.channels.size - 1)
            }
        }
        target.blocks.removeAll { it.patternIndex !in target.patterns.indices }
        target.bpm = target.bpm.coerceIn(40.0, 240.0)
        currentPatternIndex = currentPatternIndex.coerceIn(0, target.patterns.size - 1)
        selectedChannelIndex = selectedChannelIndex.coerceIn(0, 9)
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

    private fun autosave() {
        try {
            autosaveFile().writeText(EngineBridge.saveProject(project))
            if (::savedText.isInitialized) savedText.text = "Saved ✓"
        } catch (e: Exception) {
            // Autosave must never crash the app on the way out.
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
        handler.postDelayed(autosaveRunnable, 800)
    }

    private fun replaceProject(newProject: Project, message: String) {
        if (player.playing) player.stopTransport()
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

    private fun restorePreferences() {
        val prefs = getSharedPreferences("darktonedawlite", Context.MODE_PRIVATE)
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
        selectedChannelIndex = prefs.getInt("selectedChannel", 5).coerceIn(0, 9)
        currentPatternIndex = prefs.getInt("currentPattern", 0).coerceAtLeast(0)
        modeSong = prefs.getBoolean("modeSong", false)
        vocalStartBar = prefs.getInt("vocalStartBar", 0).coerceIn(0, 31)
        currentUserPresetName = prefs.getString("currentUserPresetName", null)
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
            getSharedPreferences("darktonedawlite", Context.MODE_PRIVATE).edit()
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
                .putInt("currentPattern", currentPatternIndex)
                .putBoolean("modeSong", modeSong)
                .putInt("vocalStartBar", vocalStartBar)
                .putString("currentUserPresetName", currentUserPresetName)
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
        if (recording) {
            val seconds = (System.currentTimeMillis() - recordStartedAt) / 1000
            recordStatusText?.text =
                "Recording your voice... $seconds seconds. Tap Stop Recording when you are done."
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
        val step = player.currentStep
        if (currentTab == Tab.PATTERN && stepButtons.isNotEmpty()) {
            val stepInPattern = floor(step).toInt().mod(maxOf(1, pattern.lengthSteps))
            val column = if (stepInPattern / 16 == stepPage) stepInPattern % 16 else -1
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
        val pageCount = maxOf(1, (currentPattern.lengthSteps + 15) / 16)
        stepPage = stepPage.coerceIn(0, pageCount - 1)

        val patternChoiceButton = btn("Pattern: ${currentPattern.name} ▾", 17f) {
            showPatternChoice()
        }
        val addPatternButton = btn("Add Pattern", 17f) {
            val newPattern = ProjectFactory.emptyPattern(
                "Pattern ${project.patterns.size + 1}", 16
            )
            project.patterns.add(newPattern)
            selectPattern(project.patterns.size - 1)
            refreshContent()
            setStatus("New empty pattern added. Tap squares to put notes in, or load a loop from the Loops tab.")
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

        val lengthButton = btn("Length: ${currentPattern.lengthSteps} steps ▾", 17f) {
            showChoice(
                "How long is this pattern? (16 steps = 1 bar)",
                listOf("16 steps (1 bar)", "32 steps (2 bars)", "64 steps (4 bars)")
            ) { index ->
                currentPattern.lengthSteps = listOf(16, 32, 64)[index]
                stepPage = 0
                refreshContent()
                setStatus("Pattern is now ${currentPattern.lengthSteps} steps long.")
            }
        }
        val pageDownButton = btn("◀ Steps", 17f) {
            if (stepPage > 0) {
                stepPage--
                refreshContent()
            }
        }
        val pageLabel = label(
            "Steps ${stepPage * 16 + 1}–${minOf(currentPattern.lengthSteps, stepPage * 16 + 16)}",
            17f, bold = true
        )
        pageLabel.gravity = Gravity.CENTER
        val pageUpButton = btn("Steps ▶", 17f) {
            if (stepPage < pageCount - 1) {
                stepPage++
                refreshContent()
            }
        }
        val clearButton = btn("Clear Pattern", 17f) {
            showConfirm(
                "Clear pattern?",
                "Take every note out of \"${currentPattern.name}\"? The sounds stay chosen.",
                "Yes, clear it"
            ) {
                for (eachChannel in currentPattern.channels) eachChannel.notes.clear()
                refreshContent()
                setStatus("Pattern cleared. Tap squares to build it back up.")
            }
        }

        // Step grid: rows = channels, columns = 16 steps on this page.
        val grid = LinearLayout(this)
        grid.orientation = LinearLayout.VERTICAL

        // Header row with step numbers.
        val headerRow = LinearLayout(this)
        headerRow.orientation = LinearLayout.HORIZONTAL
        headerRow.gravity = Gravity.CENTER_VERTICAL
        val headerSpacer = label("Channel", 16f, bold = true)
        headerRow.addView(headerSpacer, LinearLayout.LayoutParams(dp(246), dp(44)))
        for (column in 0 until 16) {
            val stepNumber = stepPage * 16 + column + 1
            val numberLabel = label(
                if (stepNumber <= currentPattern.lengthSteps) stepNumber.toString() else "",
                15f
            )
            numberLabel.gravity = Gravity.CENTER
            if ((stepNumber - 1) % 4 == 0) {
                numberLabel.setTextColor(CryptColors.PURPLE_BRIGHT)
            }
            headerRow.addView(numberLabel, LinearLayout.LayoutParams(dp(56), dp(44)))
        }
        grid.addView(headerRow)

        stepButtons = Array(currentPattern.channels.size) { arrayOfNulls<Button>(16) }
        stepChannelButtons = arrayOfNulls(currentPattern.channels.size)
        for ((rowIndex, eachChannel) in currentPattern.channels.withIndex()) {
            val gridRow = LinearLayout(this)
            gridRow.orientation = LinearLayout.HORIZONTAL
            gridRow.gravity = Gravity.CENTER_VERTICAL

            val nameButton = btn(
                (if (rowIndex == selectedChannelIndex) "▶ " else "") +
                    Names.instrument(eachChannel.instrument),
                16f
            ) {
                selectedChannelIndex = rowIndex
                refreshContent()
                setStatus(
                    "${Names.instrument(eachChannel.instrument)} channel chosen. " +
                        "Keys, Piano Roll and Mixer now work on this channel."
                )
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            // Bonus only: long-press also opens the sound menu. The visible
            // "Sound ▾" button next to it is the main way.
            nameButton.setOnLongClickListener {
                showInstrumentChoice(rowIndex)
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

            for (column in 0 until 16) {
                val stepIndex = stepPage * 16 + column
                val stepButton = btn("", 20f) {
                    toggleStep(rowIndex, stepIndex)
                }
                stepButtons[rowIndex][column] = stepButton
                gridRow.addView(
                    stepButton,
                    LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )
            }
            grid.addView(gridRow)
        }
        val gridScroll = HorizontalScrollView(this)
        gridScroll.addView(grid)

        val beatboxButton = btn("Beatbox It — mouth beat to blocks", 18f) {
            showBeatboxDialog()
        }
        styleButton(beatboxButton, CryptColors.RED_DARK, CryptColors.RED)
        val loadButton = btn("Load From Other Places ▾", 17f) { showLoadFromMenu() }
        val view = scrollColumn(
            stretchRow(patternChoiceButton, addPatternButton),
            row(beatboxButton, loadButton),
            row(renameButton, deleteButton, lengthButton),
            row(pageDownButton, pageLabel, pageUpButton, clearButton),
            hint(
                "Tap a square to turn a note on or off. Tap a channel name to choose it. " +
                    "\"Sound ▾\" changes that channel's instrument — the notes stay, so loops " +
                    "can wear any sounds you like. Scroll the grid sideways if it does not fit."
            ),
            gridScroll
        )
        refreshStepColors(-1)
        return view
    }

    private fun toggleStep(channelIndex: Int, stepIndex: Int) {
        val targetPattern = pattern
        if (stepIndex >= targetPattern.lengthSteps) {
            setStatus("That step is past the end of this pattern. Make the pattern longer first.")
            return
        }
        val targetChannel = targetPattern.channels[channelIndex]
        selectedChannelIndex = channelIndex
        val existing = targetChannel.notes.filter { it.startStep == stepIndex.toDouble() }
        if (existing.isNotEmpty()) {
            targetChannel.notes.removeAll(existing)
            setStatus("Note off: ${Names.instrument(targetChannel.instrument)}, step ${stepIndex + 1}.")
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
            setStatus("Note on: ${Names.instrument(targetChannel.instrument)}, step ${stepIndex + 1}.")
            if (!player.playing) previewNote(targetChannel.instrument, midi)
        }
        refreshStepColors(lastPlayheadColumn)
        scheduleAutosave()
        // Keep the chosen-channel marker fresh without rebuilding the grid.
        for ((index, button) in stepChannelButtons.withIndex()) {
            if (button != null) {
                val eachChannel = targetPattern.channels[index]
                button.text = (if (index == selectedChannelIndex) "▶ " else "") +
                    Names.instrument(eachChannel.instrument)
                setButtonActive(button, index == selectedChannelIndex)
            }
        }
    }

    private fun refreshStepColors(playheadColumn: Int) {
        if (stepButtons.isEmpty()) return
        val currentPattern = pattern
        for (rowIndex in stepButtons.indices) {
            val eachChannel = currentPattern.channels.getOrNull(rowIndex) ?: continue
            val nameButton = stepChannelButtons.getOrNull(rowIndex)
            if (nameButton != null) {
                setButtonActive(nameButton, rowIndex == selectedChannelIndex)
            }
            for (column in 0 until 16) {
                val button = stepButtons[rowIndex].getOrNull(column) ?: continue
                val stepIndex = stepPage * 16 + column
                val active = eachChannel.notes.any { it.startStep == stepIndex.toDouble() }
                val isPlayhead = column == playheadColumn
                val beyond = stepIndex >= currentPattern.lengthSteps
                button.text = if (active) "●" else ""
                val fill = when {
                    beyond -> CryptColors.BG
                    active && isPlayhead -> CryptColors.RED
                    active -> CryptColors.PURPLE_BRIGHT
                    isPlayhead -> 0xFF4A2A6E.toInt()
                    stepIndex % 4 == 0 -> CryptColors.PANEL
                    else -> CryptColors.PANEL_DARK
                }
                val stroke = when {
                    isPlayhead -> CryptColors.PLAYHEAD
                    active -> CryptColors.MAGENTA
                    else -> 0xFF3A1C66.toInt()
                }
                styleButton(button, fill, stroke)
                button.textSize = 20f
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
        normalizePatternChannels(loop)
        if (replace) {
            project.patterns[currentPatternIndex] = loop
            player.setPattern(currentPatternIndex)
            updateTransport()
            showTab(Tab.PATTERN)
            setStatus("\"${loop.name}\" replaced the current pattern. Edit it however you like.")
        } else {
            project.patterns.add(loop)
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
        val instruments = InstrumentId.values()
        while (target.channels.size < instruments.size) {
            target.channels.add(ProjectFactory.defaultChannel(instruments[target.channels.size]))
        }
        while (target.channels.size > instruments.size) {
            target.channels.removeAt(target.channels.size - 1)
        }
        target.lengthSteps = target.lengthSteps.coerceIn(16, 64)
    }

    // =====================================================================
    // Keys tab: wide live keyboard, records into the pattern when armed
    // =====================================================================

    private fun buildKeysTab(): View {
        val channelButton = btn("Channel: ${Names.instrument(channel.instrument)} ▾", 17f) {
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

        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(dp(8), dp(8), dp(8), dp(8))
        column.addView(stretchRow(channelButton, soundButton))
        column.addView(row(octaveDown, octaveLabel, octaveUp, keySizeButton))
        column.addView(row(scaleLockButton, rootButton, scaleButton, sustainButton))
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
        column.addView(row(popUpButton, labelsButton))
        column.addView(
            hint(
                "Play low on a key for louder, high on a key for softer. " +
                    if (recordArm) {
                        "Record is ON: press Play and what you play is written into " +
                            "pattern \"${pattern.name}\"."
                    } else {
                        "Turn Record ON (top bar) and press Play to write what you play " +
                            "into the pattern."
                    }
            )
        )
        column.addView(
            keyboard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { setMargins(0, dp(6), 0, 0) }
        )
        keyboard.minimumHeight = dp(300)
        return column
    }

    private fun keysNoteOn(midi: Int, velocity: Float) {
        sustainedNotes.remove(midi)
        player.liveNoteOn(channel.instrument, midi, velocity)
        if (recordArm && player.playing) {
            val length = maxOf(1, pattern.lengthSteps)
            val startStep = floor(player.currentStep).toInt().mod(length)
            recordingNotes[midi] = RecordingNote(
                selectedChannelIndex, startStep, player.currentStep, velocity
            )
        } else if (recordArm && !player.playing) {
            setStatus("Record is ON, but nothing is playing yet. Press Play, then play the keys.")
        }
    }

    private fun keysNoteOff(midi: Int) {
        if (sustainOn) {
            sustainedNotes.add(midi)
            return
        }
        player.liveNoteOff(channel.instrument, midi)
        finishRecordingNote(midi)
    }

    private fun finishRecordingNote(midi: Int) {
        val recorded = recordingNotes.remove(midi) ?: return
        val targetPattern = pattern
        val targetChannel = targetPattern.channels.getOrNull(recorded.channelIndex) ?: return
        val length = maxOf(1, targetPattern.lengthSteps)
        var heldSteps = player.currentStep - recorded.startStepFloat
        if (heldSteps < 0) heldSteps += length
        val noteLength = heldSteps.coerceIn(1.0, length.toDouble())
        // Replace any note already starting on that step with this pitch.
        targetChannel.notes.removeAll {
            it.midi == midi && it.startStep == recorded.startStep.toDouble()
        }
        targetChannel.notes.add(
            NoteEvent(recorded.startStep.toDouble(), noteLength, midi, recorded.velocity)
        )
        scheduleAutosave()
        setStatus(
            "Recorded ${Names.noteName(midi)} into \"${targetPattern.name}\" " +
                "at step ${recorded.startStep + 1}."
        )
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
        if (!sustainOn) {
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

    private fun openKeyboardPanel() {
        if (!::keyboardPanel.isInitialized) return
        keyboardPanelOpen = true
        // Give the working screen room: BPM row and status row hide while
        // the keyboard is up (BPM is in the control strip).
        bpmRowView.visibility = View.GONE
        statusRowView.visibility = View.GONE
        refreshKeyboardPanel()
        keyboardPanel.visibility = View.VISIBLE
        keyboardPanel.layoutParams.height = 0
        keyboardPanel.requestLayout()
        keyboardPanel.post { applyKeyboardPanelHeight(animate = true) }
        updateTransport()
    }

    private fun closeKeyboardPanel() {
        if (!::keyboardPanel.isInitialized) return
        keyboardPanelOpen = false
        panelKeyboard?.releaseAll()
        bpmRowView.visibility = View.VISIBLE
        statusRowView.visibility = View.VISIBLE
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
     * Panel height: 1/3 or 1/2 of the screen (control strip included, keys
     * keep at least 84dp), or Full (working screen hidden, transport and
     * tab bar still visible). The working screen above shrinks to fit.
     */
    private fun applyKeyboardPanelHeight(animate: Boolean) {
        if (!::keyboardPanel.isInitialized || !keyboardPanelOpen) return
        val rootHeight = (keyboardPanel.parent as? View)?.height
            ?.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val landscape =
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val headerHeight = dp(if (landscape) 64 else 124)
        val target = if (keyboardSizeFraction >= 0.99) {
            rootHeight - dp(124)
        } else {
            maxOf(
                (rootHeight * keyboardSizeFraction).toInt(),
                headerHeight + dp(84)
            )
        }.coerceAtLeast(dp(140))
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
        val controlsRow = LinearLayout(this)
        controlsRow.orientation = LinearLayout.HORIZONTAL
        controlsRow.gravity = Gravity.CENTER_VERTICAL

        val closeButton = btn("Close Keys ▼", 16f) { closeKeyboardPanel() }
        controlsRow.addView(control(closeButton))
        val playBtn = btn(if (player.playing) "Stop" else "Play", 17f) { togglePlay() }
        panelPlayButton = playBtn
        controlsRow.addView(control(playBtn))
        val recordBtn = btn(
            if (recordArm) "Record: ON" else "Record: Off", 16f
        ) { toggleRecordArm() }
        panelRecordButton = recordBtn
        controlsRow.addView(control(recordBtn))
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
        val channelBtn = btn("Channel: ${Names.instrument(channel.instrument)} ▾", 16f) {
            showChannelChoice()
        }
        controlsRow.addView(control(channelBtn))
        val soundBtn = btn("Sound: ${Names.instrument(channel.instrument)} ▾", 16f) {
            showInstrumentChoice(selectedChannelIndex)
        }
        controlsRow.addView(control(soundBtn))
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

        val sizeLabel = label("Size:", 16f, bold = true)
        controlsRow.addView(control(sizeLabel))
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
                applyKeyboardPanelHeight(animate = true)
            }
            setButtonActive(
                sizeButton,
                kotlin.math.abs(keyboardSizeFraction - fraction) < 0.01
            )
            controlsRow.addView(control(sizeButton))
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
        controlsRow.addView(control(keyWidthSlider, widthDp = 330))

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

        val keyboard = KeyboardView(this)
        configureKeyboard(keyboard)
        panelKeyboard = keyboard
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
        val pageCount = maxOf(1, (currentPattern.lengthSteps + pianoVisibleSteps - 1) / pianoVisibleSteps)
        pianoPage = pianoPage.coerceIn(0, pageCount - 1)

        val channelButton = btn("Channel: ${Names.instrument(channel.instrument)} ▾", 17f) {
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
                "${minOf(currentPattern.lengthSteps, (pianoPage + 1) * pianoVisibleSteps)}",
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
        roll.topMidi = pianoTopMidi
        roll.rootPc = rootPc
        roll.scaleIntervals = Names.SCALES[scaleIndex].second
        roll.newNoteLength = pianoNoteLength
        roll.onChanged = {
            scheduleAutosave()
            setStatus(
                "${Names.instrument(channel.instrument)} in \"${currentPattern.name}\": " +
                    "${channel.notes.size} notes."
            )
        }
        roll.onPreviewNote = { midi ->
            if (!player.playing) previewNote(channel.instrument, midi)
        }
        pianoView = roll

        return scrollColumn(
            stretchRow(channelButton, soundButton),
            row(rootButton, scaleButton),
            row(pageDown, pageLabel, pageUp, zoomButton),
            row(lowerButton, higherButton, noteLengthButton, clearChannelButton),
            hint(
                "Tap an empty square to add a note. Tap a note to delete it. " +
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
        val clearSongButton = btn("Clear Song", 17f) {
            showConfirm(
                "Clear song?",
                "Take every pattern block out of the song? Patterns and vocals stay saved.",
                "Yes, clear it"
            ) {
                project.blocks.clear()
                refreshContent()
                setStatus("Song cleared. Tap squares to place patterns again.")
            }
        }
        val addPatternButton = btn("Add Pattern", 17f) {
            project.patterns.add(
                ProjectFactory.emptyPattern("Pattern ${project.patterns.size + 1}", 16)
            )
            refreshContent()
            setStatus("New pattern added. Tap its name to edit it.")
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
        views.add(label("Vocal — the hellektro voice", 20f, bold = true))
        val headphones = label(
            "Use headphones when you record, so the music does not leak into the microphone.",
            17f, bold = true
        )
        headphones.setTextColor(CryptColors.RED)
        views.add(headphones)

        val presetDisplayName = currentUserPresetName
            ?: Names.vocalPreset(vocalPreset)
        val presetButton = btn("Vocal preset: $presetDisplayName ▾", 18f) {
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
        val adjustButton = btn("Adjust Voice Sliders", 18f) { showVocalAdjustPanel() }
        val saveVersionButton = btn("Save My Version", 18f) { saveMyVocalVersion() }
        views.add(row(adjustButton, saveVersionButton))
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

        val recordButton = btn(
            if (recording) "Stop Recording" else "Record My Voice", 19f
        ) {
            if (recording) {
                stopRecording(save = true)
                refreshContent()
            } else {
                requestRecording()
            }
        }
        styleButton(recordButton, CryptColors.RED_DARK, CryptColors.RED)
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
                else -> "No vocal recorded yet. Press Play first if you want to sing " +
                    "over the music, then tap Record My Voice."
            },
            17f
        )
        recordStatusText = status
        views.add(status)

        val playVocalButton = btn("Play Vocal With Effect", 18f) {
            val fileName = lastVocalFile
            if (fileName == null) {
                setStatus("Record your voice first, then you can hear it with the effect.")
            } else {
                playVocalWithChain(fileName, vocalPreset, vocalParams)
            }
        }
        val stopPreviewButton = btn("Stop Vocal", 18f) {
            stopPreview()
            setStatus("Vocal playback stopped.")
        }
        views.add(row(playVocalButton, stopPreviewButton))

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
                "Tip: press Play (Song mode) and record while the song plays, " +
                    "so your vocal lands in time. Then Add Vocal to Song."
            )
        )

        views.add(label("Vocals in this song", 18f, bold = true))
        if (project.vocalClips.isEmpty()) {
            views.add(hint("None yet. Record, then tap Add Vocal to Song."))
        }
        for ((clipIndex, clip) in project.vocalClips.withIndex()) {
            views.add(
                label(
                    "${clipIndex + 1}. ${clip.fileName}\n" +
                        "Starts at bar ${clip.startBar + 1} · ${Names.vocalPreset(clip.preset)}",
                    17f
                )
            )
            val clipPlay = btn("Play", 17f) {
                val params = try {
                    EngineBridge.clipParams(clip).copy()
                } catch (e: Exception) {
                    try {
                        EngineBridge.vocalParams(clip.preset)
                    } catch (e2: Exception) {
                        vocalParams
                    }
                }
                playVocalWithChain(clip.fileName, clip.preset, params)
            }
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
            val clipPreset = btn("Preset ▾", 17f) {
                showVocalPresetChoice { preset, params, userName ->
                    clip.preset = preset
                    try {
                        EngineBridge.setClipParams(clip, params.copy())
                    } catch (e: Exception) {
                        // ignore
                    }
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
            views.add(row(clipPlay, clipMove, clipPreset, clipDelete))
            views.add(
                sliderRow(
                    "Vocal volume",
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
        val existing = project.vocalClips.firstOrNull { it.fileName == fileName }
        if (existing != null) {
            existing.startBar = vocalStartBar
            existing.preset = vocalPreset
            setStatus(
                "Vocal updated in the song: starts at bar ${vocalStartBar + 1}, " +
                    "${Names.vocalPreset(vocalPreset)} preset."
            )
        } else {
            project.vocalClips.add(VocalClip(fileName, vocalStartBar, vocalPreset, 0.9f))
            setStatus(
                "Vocal added to the song at bar ${vocalStartBar + 1} with the " +
                    "${Names.vocalPreset(vocalPreset)} preset. Play the Song to hear it in place."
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

    /** Slider tweaks land on the current clip too, so the song uses them. */
    private fun applyVocalTweaksToClip() {
        val clip = currentVocalClip() ?: return
        clip.preset = vocalPreset
        try {
            EngineBridge.setClipParams(clip, vocalParams.copy())
        } catch (e: Exception) {
            // ignore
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
    private fun showVocalAdjustPanel() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setBackgroundColor(CryptColors.BG)
        column.setPadding(dp(14), dp(14), dp(14), dp(14))
        val titleName = currentUserPresetName ?: Names.vocalPreset(vocalPreset)
        column.addView(label("Adjust: $titleName", 20f, bold = true))
        column.addView(hint(Names.vocalPresetDescription(vocalPreset)))

        val sliders = LinearLayout(this)
        sliders.orientation = LinearLayout.VERTICAL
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
        val slidersScroll = ScrollView(this)
        slidersScroll.addView(sliders)
        column.addView(
            slidersScroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val playButton = btn("Play Vocal With Effect", 18f) {
            val fileName = lastVocalFile
            if (fileName == null) {
                setStatus("Record your voice first, then you can hear it with the effect.")
            } else {
                playVocalWithChain(fileName, vocalPreset, vocalParams)
            }
        }
        column.addView(
            playButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)).apply {
                setMargins(0, dp(8), 0, dp(6))
            }
        )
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
        column.setBackgroundColor(CryptColors.BG)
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
        try {
            val file = File(vocalsDir(), fileName)
            file.writeBytes(EngineBridge.writeWav(samples, 1))
            vocalAudio[fileName] = samples
            lastVocalFile = fileName
            player.refreshVocals(vocalAudio)
            val seconds = total / AudioPlayer.SAMPLE_RATE
            setStatus(
                "Vocal saved ($seconds seconds). Tap Play Vocal With Effect to hear it, " +
                    "or Add Vocal to Song."
            )
        } catch (e: Exception) {
            setStatus("The vocal could not be saved: ${e.message}")
        }
    }

    // ---- Vocal preview through the effect chain ----

    private fun playVocalWithChain(fileName: String, preset: VocalPreset, params: VocalParams) {
        stopPreview()
        loadVocalCache()
        val input = vocalAudio[fileName]
        if (input == null) {
            setStatus("That vocal recording could not be found on the phone.")
            return
        }
        // Copy macro values so slider moves during playback do not affect it.
        val paramsCopy = params.copy()
        setStatus("Making the ${Names.vocalPreset(preset)} voice...")
        previewPlaying = true
        val thread = Thread({
            try {
                val stereo = EngineBridge.processVocal(input, preset, paramsCopy, project.bpm)
                if (!previewPlaying) return@Thread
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
                handler.post {
                    setStatus("Playing your vocal with the ${Names.vocalPreset(preset)} effect.")
                }
                val chunk = ShortArray(4096)
                var index = 0
                while (previewPlaying && index < stereo.size) {
                    val count = minOf(chunk.size, stereo.size - index)
                    for (i in 0 until count) {
                        val value = stereo[index + i].coerceIn(-1f, 1f)
                        chunk[i] = (value * 32767f).toInt().toShort()
                    }
                    track.write(chunk, 0, count)
                    index += count
                }
                // Let the tail play out if we finished naturally.
                if (previewPlaying) {
                    try {
                        Thread.sleep(400)
                    } catch (e: InterruptedException) {
                        // ignore
                    }
                }
                try {
                    track.stop()
                } catch (e: Exception) {
                    // ignore
                }
                track.release()
                if (previewTrack === track) previewTrack = null
                previewPlaying = false
            } catch (e: Exception) {
                previewPlaying = false
                handler.post { setStatus("Vocal playback failed: ${e.message}") }
            }
        }, "darktonedaw-vocal-preview")
        thread.isDaemon = true
        previewThread = thread
        thread.start()
    }

    private fun stopPreview() {
        previewPlaying = false
        try {
            previewTrack?.pause()
            previewTrack?.flush()
        } catch (e: Exception) {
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
                "Effects for: ${Names.instrument(chosen.instrument)}",
                18f, bold = true
            )
        )
        val soundButton = btn("Change sound ▾", 17f) {
            showInstrumentChoice(selectedChannelIndex)
        }
        box.addView(soundButton)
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
        return box
    }

    private fun buildEffectsTab(): View {
        val channelButton = btn("Channel: ${Names.instrument(channel.instrument)} ▾", 18f) {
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
        views.add(label("Chosen channel: ${Names.instrument(chosen.instrument)}", 18f, bold = true))
        val channelButton = btn("Choose channel ▾", 17f) { showChannelChoice() }
        val soundButton = btn("Instrument: ${Names.instrument(chosen.instrument)} ▾", 17f) {
            showInstrumentChoice(selectedChannelIndex)
        }
        views.add(row(channelButton, soundButton))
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
                else ProjectFactory.defaultMidi(chosen.instrument)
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

        views.add(label("All channels", 18f, bold = true))
        views.add(hint("Tap a channel to choose it. Sound ▾ changes its instrument."))
        for ((index, eachChannel) in pattern.channels.withIndex()) {
            val nameButton = btn(
                (if (index == selectedChannelIndex) "▶ " else "") +
                    "${index + 1}. ${Names.instrument(eachChannel.instrument)}" +
                    if (eachChannel.sampleFileName != null) {
                        " — loaded: ${eachChannel.sampleDisplayName}"
                    } else "",
                17f
            ) {
                selectedChannelIndex = index
                refreshContent()
                setStatus("${Names.instrument(eachChannel.instrument)} channel chosen.")
            }
            nameButton.gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setButtonActive(nameButton, index == selectedChannelIndex)
            val channelSoundButton = btn("Sound ▾", 16f) { showInstrumentChoice(index) }
            views.add(stretchRow(nameButton, channelSoundButton))
        }
        return scrollColumn(*views.toTypedArray())
    }

    // =====================================================================
    // Mixer tab
    // =====================================================================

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
                    Names.instrument(eachChannel.instrument),
                17f
            ) {
                selectedChannelIndex = index
                for ((buttonIndex, button) in channelNameButtons.withIndex()) {
                    val other = pattern.channels[buttonIndex]
                    button.text = (if (buttonIndex == selectedChannelIndex) "▶ " else "") +
                        Names.instrument(other.instrument)
                    setButtonActive(button, buttonIndex == selectedChannelIndex)
                }
                fxContainer.removeAllViews()
                fxContainer.addView(buildSelectedChannelFxBox())
                setStatus(
                    "${Names.instrument(eachChannel.instrument)} chosen. " +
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
                    { "$it%" }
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
        views.add(label("Menu — your project", 20f, bold = true))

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

        views.add(label("Load from other places", 19f, bold = true))
        val loadFromButton = btn("Load From Other Places ▾", 18f) { showLoadFromMenu() }
        views.add(loadFromButton)
        views.add(
            hint(
                "Audio files (WAV, MP3, M4A, OGG, FLAC — whatever this phone can decode), " +
                    "MIDI files from other music makers, DarkToneDAW project/stems ZIPs, " +
                    "and one-shot sounds for channels. You can also open or share a file " +
                    "to DarkToneDAW Lite from another app. " +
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
                "Exports are saved to Downloads. If that is not possible on this " +
                    "phone, the share sheet opens instead."
            )
        )

        views.add(label("Export — edit in other music makers", 19f, bold = true))
        val exportMidiSongButton = btn("Export MIDI Song", 18f) { exportMidiSong() }
        views.add(exportMidiSongButton)
        views.add(
            hint("MIDI song: all the notes of the whole song, for other music makers.")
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

        val aboutButton = btn("About and Licences", 18f) { showAbout() }
        views.add(aboutButton)
        views.add(label("DarkToneDAW Lite version $VERSION", 16f))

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

    private fun safeFileName(name: String): String {
        val cleaned = name.trim().replace(Regex("[^A-Za-z0-9 _-]"), "").trim()
        return if (cleaned.isEmpty()) "Untitled Song" else cleaned
    }

    private fun saveProjectToFile() {
        try {
            val file = File(projectsDir(), safeFileName(project.name) + ".json")
            file.writeText(EngineBridge.saveProject(project))
            autosave()
            setStatus("Song \"${project.name}\" saved.")
        } catch (e: Exception) {
            setStatus("The song could not be saved: ${e.message}")
        }
    }

    private fun showLoadChoice() {
        val files = projectsDir().listFiles { file -> file.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
        if (files.isEmpty()) {
            setStatus("No saved songs yet. Tap Save Song first.")
            return
        }
        showChoice(
            "Load which saved song?",
            files.map { it.name.removeSuffix(".json") }
        ) { index ->
            val file = files[index]
            try {
                val loaded = EngineBridge.loadProject(file.readText())
                replaceProject(loaded, "Song \"${loaded.name}\" loaded. Press Play to hear it.")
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
    private fun runExport(what: String, work: () -> Pair<File, String>) {
        setStatus("Making $what of \"${project.name}\"... this can take a moment.")
        Thread({
            try {
                loadMediaCache()
                val (file, mime) = work()
                lastExportFile = file
                lastExportMime = mime
                val inDownloads = copyToDownloads(file, mime)
                handler.post {
                    if (inDownloads) {
                        setStatus("Saved: ${file.name} — in your Downloads folder.")
                    } else {
                        setStatus(
                            "Saved: ${file.name}. Choose where to send it in the share sheet."
                        )
                        shareFile(file, mime)
                    }
                }
            } catch (e: Exception) {
                handler.post { setStatus("Export failed: ${e.message}") }
            }
        }, "darktonedaw-export").apply { isDaemon = true }.start()
    }

    private fun renderSongPcm(): FloatArray =
        EngineBridge.renderSong(project, vocalAudio, clipAudio, sampleAudio)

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
            val stems = EngineBridge.renderStems(project, vocalAudio, clipAudio, sampleAudio)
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
                "Load a DarkToneDAW project or stems ZIP",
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
        if (requestCode != REQUEST_IMPORT_FILE) return
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) {
            setStatus("Nothing was loaded.")
            return
        }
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
        column.setBackgroundColor(CryptColors.BG)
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
                VocalClip(fileName, vocalStartBar, vocalPreset, 0.9f, vocalParams.copy())
            )
        }
        refreshPlayerMedia()
        scheduleAutosave()
        showTab(Tab.VOCAL)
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
                    project.patterns.add(chopped)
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
                "This ZIP holds a whole DarkToneDAW project with ${zip.media.size} audio " +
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
        column.setBackgroundColor(CryptColors.BG)
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("MIDI file: \"$displayName\"", 20f, bold = true))
        val bars = maxOf(1, kotlin.math.ceil(result.durationSteps / 16.0).toInt())
        column.addView(
            label(
                "${result.totalNotes} notes, ${result.tracks.size} track(s), about $bars bar(s), " +
                    "tempo ${result.bpm.roundToInt()} BPM.\n" +
                    "Choose which DarkToneDAW sound plays each track. " +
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
        column.setBackgroundColor(CryptColors.BG)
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

    private fun showBeatboxDialog() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setBackgroundColor(CryptColors.BG)
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("Beatbox it", 22f, bold = true))
        column.addView(
            label(
                "Make the beat with your mouth and DarkToneDAW fills in the blocks.\n\n" +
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
                showChoice(
                    "${kind.displayName} hits play as...",
                    InstrumentId.values().map { Names.instrument(it) }
                ) { index ->
                    val chosen = InstrumentId.values()[index]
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
        column.setBackgroundColor(CryptColors.BG)
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("Using the microphone", 20f, bold = true))
        column.addView(
            label(
                "DarkToneDAW Lite needs the microphone to hear your beatboxing. " +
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
                handler.post {
                    setStatus("Beatbox now! Recording $bars bar(s)...")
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
        }, "darktonedaw-beatbox-analyse").apply { isDaemon = true }.start()
    }

    private fun showAbout() {
        val dialog = Dialog(this)
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        column.setBackgroundColor(CryptColors.BG)
        column.setPadding(dp(16), dp(16), dp(16), dp(16))
        column.addView(label("About DarkToneDAW Lite", 20f, bold = true))
        val text = label(
            "DarkToneDAW Lite version $VERSION\n\n" +
                "FREE lite edition, designed for very low-performance phones: tiny (about 1 MB), " +
                "fast, offline, no account and no subscription. A music maker for goth, " +
                "industrial, hellektro and emo metal, made to be easy to use: " +
                "big buttons, plain words, and a drop-down menu for every choice.\n\n" +
                "Everything in here was made for this app: all the instrument sounds are " +
                "synthesised in code (no samples), all loops were composed for DarkToneDAW " +
                "Studio, and all effect and preset names are generic descriptions. " +
                "No other music program's sounds, loops, presets, artwork or names are used.\n\n" +
                "Licences: DarkToneDAW Lite is free and open source (MIT licence). Its code " +
                "and sounds are the work of its maker. " +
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
