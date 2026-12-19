package com.bunny.darktonedawlite.engine

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Where things save and load (3.23) — pure rules, no Android, so
 * they are unit-tested exactly. The phone side (SAF folder/file
 * pickers, persisted permission) lives in MainActivity and only
 * asks this object: which folder for this kind of thing, what is
 * the plain default, what happens when a chosen folder is gone,
 * and what is recent.
 *
 * Each kind has its OWN folder choice:
 *  - SONGS    where Save Song puts the song/project data
 *  - VOCALS   where recorded / baked / named vocals also go
 *  - EXPORTS  where WAV/M4A/MP3/MIDI/stems/project exports go
 *  - LOAD_FROM where the load file picker starts
 *
 * Choosing none is fine: every kind has a plain default that
 * always works, and a chosen folder that vanished or lost its
 * Android permission falls back to that default with a plain
 * message — work is never lost because a folder went away.
 * The app also always keeps its own inside copy of songs and
 * vocals, so Load a Saved Song / My Vocals keep working either
 * way; a chosen folder is where HER copy goes.
 */
enum class SaveKind(
    val title: String,
    val plainDefault: String,
    val whatGoesThere: String
) {
    SONGS(
        "Songs / projects",
        "Inside the app (Saved Songs)",
        "Save Song puts the song file here"
    ),
    VOCALS(
        "Vocals",
        "Inside the app (My Vocals)",
        "Recorded, baked and named vocals also go here"
    ),
    EXPORTS(
        "Exports",
        "Downloads / DarkToneDAW Lite",
        "WAV, M4A, MP3, MIDI, stems and project exports go here"
    ),
    LOAD_FROM(
        "Load from",
        "Wherever Android's file picker opens",
        "The load file picker starts in this folder"
    )
}

/** A folder she picked: SAF tree uri + plain label to show her. */
data class FolderChoice(val uri: String, val label: String)

enum class RecentKind { FILE, FOLDER }

/** One recent file or folder, remembered per kind. */
data class RecentItem(
    val kind: RecentKind,
    val saveKind: SaveKind,
    val uri: String,
    val label: String,
    val atMillis: Long
)

/** Where a save/load should actually go right now. */
data class FolderDecision(
    val useChosenFolder: Boolean,
    val folderLabel: String,
    /** Plain words when a chosen folder could not be used. */
    val fallbackMessage: String? = null
)

class SaveLoadFolders {
    private val choices = mutableMapOf<SaveKind, FolderChoice>()
    private val recents = mutableListOf<RecentItem>()

    fun choice(kind: SaveKind): FolderChoice? = choices[kind]

    fun setChoice(kind: SaveKind, choice: FolderChoice?) {
        if (choice == null || choice.uri.isBlank()) choices.remove(kind)
        else choices[kind] = choice
    }

    /** Plain label for the settings screen, chosen or default. */
    fun folderLabel(kind: SaveKind): String =
        choices[kind]?.label ?: kind.plainDefault

    /**
     * Decide where this kind goes. [chosenUsable] is the phone's
     * answer to "does that folder still exist and do we still
     * have permission?" — false means gone/revoked: fall back to
     * the plain default and say so in plain words.
     */
    fun decide(kind: SaveKind, chosenUsable: Boolean): FolderDecision {
        val chosen = choices[kind]
            ?: return FolderDecision(false, kind.plainDefault)
        if (chosenUsable) return FolderDecision(true, chosen.label)
        return FolderDecision(
            useChosenFolder = false,
            folderLabel = kind.plainDefault,
            fallbackMessage =
                "Your chosen ${kind.title.lowercase()} folder " +
                    "(\"${chosen.label}\") is gone, or Android took " +
                    "permission away. Nothing is lost — using the " +
                    "plain default (${kind.plainDefault}) instead. " +
                    "Pick the folder again in Project → Where things " +
                    "save and load whenever you want."
        )
    }

    /** Remember a recent file/folder: newest first, no duplicates. */
    fun addRecent(item: RecentItem) {
        if (item.uri.isBlank()) return
        recents.removeAll {
            it.kind == item.kind && it.saveKind == item.saveKind &&
                it.uri == item.uri
        }
        recents.add(0, item)
        // Keep the newest few per kind; older ones fall off.
        val perKind = recents.filter { it.saveKind == item.saveKind }
        if (perKind.size > MAX_RECENT_PER_KIND) {
            val drop = perKind.drop(MAX_RECENT_PER_KIND).toSet()
            recents.removeAll(drop)
        }
        while (recents.size > MAX_RECENT_TOTAL) {
            recents.removeAt(recents.lastIndex)
        }
    }

    fun recentsFor(kind: SaveKind): List<RecentItem> =
        recents.filter { it.saveKind == kind }

    fun allRecents(): List<RecentItem> = recents.toList()

    fun clearRecents(kind: SaveKind? = null) {
        if (kind == null) recents.clear()
        else recents.removeAll { it.saveKind == kind }
    }

    // ---- Remembering across restarts (one prefs string) ----

    fun encode(): String {
        val lines = mutableListOf<String>()
        for ((kind, choice) in choices) {
            lines.add("C\t${kind.name}\t${esc(choice.uri)}\t${esc(choice.label)}")
        }
        for (item in recents) {
            lines.add(
                "R\t${item.kind.name}\t${item.saveKind.name}\t" +
                    "${esc(item.uri)}\t${esc(item.label)}\t${item.atMillis}"
            )
        }
        return lines.joinToString("\n")
    }

    companion object {
        const val MAX_RECENT_PER_KIND = 8
        const val MAX_RECENT_TOTAL = 32

        fun decode(text: String?): SaveLoadFolders {
            val store = SaveLoadFolders()
            if (text.isNullOrBlank()) return store
            // Recents were encoded newest-first; add oldest-first
            // so addRecent's newest-first order ends up the same.
            val recentLines = mutableListOf<RecentItem>()
            for (line in text.split("\n")) {
                val parts = line.split("\t")
                try {
                    when (parts.getOrNull(0)) {
                        "C" -> {
                            val kind = SaveKind.valueOf(parts[1])
                            store.setChoice(
                                kind,
                                FolderChoice(unesc(parts[2]), unesc(parts[3]))
                            )
                        }
                        "R" -> recentLines.add(
                            RecentItem(
                                RecentKind.valueOf(parts[1]),
                                SaveKind.valueOf(parts[2]),
                                unesc(parts[3]),
                                unesc(parts[4]),
                                parts.getOrNull(5)?.toLongOrNull() ?: 0L
                            )
                        )
                    }
                } catch (e: Exception) {
                    // One broken line never loses the rest.
                }
            }
            for (item in recentLines.asReversed()) store.addRecent(item)
            return store
        }

        private fun esc(s: String): String =
            URLEncoder.encode(s, "UTF-8")

        private fun unesc(s: String): String =
            URLDecoder.decode(s, "UTF-8")

        /**
         * Plain folder label from a SAF tree uri, e.g.
         * ".../tree/primary%3AMusic%2FDarkTone" -> "Music/DarkTone".
         * Falls back to [fallback] when nothing readable is there.
         */
        fun prettyFolderLabel(treeUri: String, fallback: String): String {
            val tail = treeUri.substringAfterLast("/tree/", "")
                .substringBefore("/document/")
                .ifEmpty { treeUri.substringAfterLast('/') }
            val decoded = try {
                URLDecoder.decode(tail, "UTF-8")
            } catch (e: Exception) {
                tail
            }
            val path = decoded.substringAfter(':', decoded).trim('/')
            return when {
                path.isEmpty() && ':' in decoded -> "Phone storage"
                path.isEmpty() -> fallback
                ':' !in decoded && '/' !in decoded &&
                    decoded.length > 40 -> fallback
                else -> path
            }
        }

        fun mimeFor(fileName: String): String =
            when (fileName.substringAfterLast('.', "").lowercase()) {
                "wav" -> "audio/wav"
                "m4a" -> "audio/mp4"
                "mp3" -> "audio/mpeg"
                "mid", "midi" -> "audio/midi"
                "json" -> "application/json"
                "zip" -> "application/zip"
                else -> "application/octet-stream"
            }

        fun isSongFile(name: String): Boolean {
            val lower = name.lowercase()
            return lower.endsWith(".json") || lower.endsWith(".darktone.zip") ||
                lower.endsWith(".zip")
        }

        fun isVocalFile(name: String): Boolean =
            name.lowercase().endsWith(".wav")

        fun isExportFile(name: String): Boolean =
            name.substringAfterLast('.', "").lowercase() in
                setOf("wav", "m4a", "mp3", "mid", "midi", "zip", "json")

        /**
         * A name that does not clash in the chosen folder:
         * "take.wav" -> "take (2).wav". Used for vocals (a new
         * take never overwrites an old one). Songs/exports save
         * over the same name on purpose, like Save always has.
         */
        fun uniqueName(existing: Collection<String>, desired: String): String {
            val taken = existing.map { it.lowercase() }.toSet()
            if (desired.lowercase() !in taken) return desired
            val dot = desired.lastIndexOf('.')
            val base = if (dot > 0) desired.substring(0, dot) else desired
            val ext = if (dot > 0) desired.substring(dot) else ""
            var n = 2
            while ("$base ($n)$ext".lowercase() in taken) n++
            return "$base ($n)$ext"
        }
    }
}
