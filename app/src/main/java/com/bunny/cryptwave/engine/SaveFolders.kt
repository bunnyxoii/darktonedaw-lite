package com.bunny.cryptwave.engine

/**
 * Where things save (Bunny, Dec 18 2026): she chooses a folder on
 * her phone for each kind of thing — songs, project files, vocals
 * and exports each get their own folder choice. The usual internal
 * copy is always kept too, so nothing is ever lost if a chosen
 * folder goes away (SD card out, folder deleted, permission lost):
 * saving falls back to the usual place and says so in plain words.
 *
 * This file is pure logic (no Android): choices, recent loads,
 * plain words and fallback decisions, so it is unit-testable. The
 * Activity does the actual Storage Access Framework work.
 */
enum class SaveKind(
    val label: String,
    val what: String,
    val usualPlace: String
) {
    SONG(
        "Songs",
        "Save Song (.json song files)",
        "inside StaticBlack DAW, in Load a Saved Song"
    ),
    PROJECT(
        "Project files",
        "Export Project File (ZIP with audio)",
        "Downloads/StaticBlackDAW"
    ),
    VOCALS(
        "Vocals",
        "recorded, baked and named vocals (WAV)",
        "inside StaticBlack DAW, in My Vocals"
    ),
    EXPORTS(
        "Exports",
        "WAV / M4A / MP3 / MIDI / stems exports",
        "Downloads/StaticBlackDAW"
    )
}

/** One chosen folder: the SAF tree URI plus its plain display name. */
data class SaveFolderChoice(
    val treeUri: String = "",
    val displayName: String = ""
) {
    val isChosen: Boolean get() = treeUri.isNotBlank()
}

/** One file she loaded through the picker, remembered for next time. */
data class RecentLoad(
    val uri: String,
    val displayName: String,
    val purpose: String,
    val atMs: Long
)

object SaveFolders {

    // ---- choice encode/decode (round-trips through preferences) ----

    fun encodeChoice(choice: SaveFolderChoice): String =
        escape(choice.treeUri) + "\t" + escape(choice.displayName)

    fun decodeChoice(text: String?): SaveFolderChoice {
        if (text.isNullOrBlank()) return SaveFolderChoice()
        val parts = text.split("\t", limit = 2)
        return SaveFolderChoice(
            treeUri = unescape(parts.getOrElse(0) { "" }),
            displayName = unescape(parts.getOrElse(1) { "" })
        )
    }

    fun encodeChoices(choices: Map<SaveKind, SaveFolderChoice>): String =
        SaveKind.values().joinToString("\n") { kind ->
            kind.name + "\t" + encodeChoice(choices[kind] ?: SaveFolderChoice())
        }

    fun decodeChoices(text: String?): Map<SaveKind, SaveFolderChoice> {
        val out = mutableMapOf<SaveKind, SaveFolderChoice>()
        if (!text.isNullOrBlank()) {
            for (line in text.split("\n")) {
                val parts = line.split("\t", limit = 2)
                val kind = SaveKind.values().firstOrNull { it.name == parts[0] }
                    ?: continue
                out[kind] = decodeChoice(parts.getOrElse(1) { "" })
            }
        }
        for (kind in SaveKind.values()) {
            if (kind !in out) out[kind] = SaveFolderChoice()
        }
        return out
    }

    // ---- plain words ----

    /** Button words, e.g. `Songs save to: My Songs ▾`. */
    fun buttonWords(kind: SaveKind, choice: SaveFolderChoice): String =
        if (choice.isChosen) {
            "${kind.label} save to: ${choice.displayName.ifBlank { "chosen folder" }} ▾"
        } else {
            "${kind.label} save to: usual place ▾"
        }

    /** Where it goes right now, in plain words. */
    fun whereWords(kind: SaveKind, choice: SaveFolderChoice): String =
        if (choice.isChosen) {
            "${kind.what} also save in your folder " +
                "\"${choice.displayName.ifBlank { "chosen folder" }}\". " +
                "The usual copy (${kind.usualPlace}) is kept too."
        } else {
            "${kind.what} save ${kind.usualPlace}."
        }

    /**
     * Plain fallback words when a chosen folder cannot be used.
     * Never scary, never technical: what happened, where the file
     * actually went, and how to fix it.
     */
    fun fallbackWords(kind: SaveKind, choice: SaveFolderChoice): String {
        val name = choice.displayName.ifBlank { "chosen folder" }
        return "Your ${kind.label.lowercase()} folder \"$name\" could not " +
            "be used this time (it may have been moved, deleted, or " +
            "the phone took the permission back), so it was saved " +
            "the usual way instead: ${kind.usualPlace}. Nothing is " +
            "lost. Pick the folder again in Project → Where things " +
            "save whenever you like."
    }

    fun savedInFolderWords(kind: SaveKind, choice: SaveFolderChoice): String =
        "also saved in your ${kind.label.lowercase()} folder " +
            "\"${choice.displayName.ifBlank { "chosen folder" }}\""

    // ---- fallback decision ----

    enum class Decision { CHOSEN_FOLDER, USUAL_PLACE, FALLBACK_USUAL }

    /**
     * Decide where a save goes. No folder chosen: usual place, no
     * fuss. Folder chosen but permission/write failed: fall back
     * to the usual place and say so plainly.
     */
    fun decide(
        choice: SaveFolderChoice,
        permissionOk: Boolean,
        writeOk: Boolean
    ): Decision = when {
        !choice.isChosen -> Decision.USUAL_PLACE
        permissionOk && writeOk -> Decision.CHOSEN_FOLDER
        else -> Decision.FALLBACK_USUAL
    }

    // ---- file names ----

    /** MIME type for a file we save, by extension. */
    fun mimeFor(fileName: String): String =
        when (fileName.substringAfterLast('.', "").lowercase()) {
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "mid", "midi" -> "audio/midi"
            "json" -> "application/json"
            "zip" -> "application/zip"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }

    /**
     * Next free name in a folder: "song.wav", then "song (2).wav".
     * Saving the same song again updates its own file (same name);
     * this is for when a different file already owns the name.
     */
    fun nextFreeName(wanted: String, existing: Set<String>): String {
        if (wanted !in existing) return wanted
        val dot = wanted.lastIndexOf('.')
        val base = if (dot > 0) wanted.substring(0, dot) else wanted
        val ext = if (dot > 0) wanted.substring(dot) else ""
        var n = 2
        while ("$base ($n)$ext" in existing) n++
        return "$base ($n)$ext"
    }

    /**
     * Plain folder name from a SAF tree URI, for when the provider
     * does not hand back a display name:
     * ".../tree/primary%3AMusic%2FMy%20Songs" -> "My Songs".
     */
    fun displayNameFromTreeUri(treeUri: String): String {
        var tail = treeUri.substringAfterLast("/tree/", treeUri)
        tail = tail.substringBefore('?')
        val decoded = percentDecode(tail)
        val name = decoded.substringAfterLast('/').substringAfterLast(':')
            .trim()
        return name.ifBlank { "chosen folder" }
    }

    private fun percentDecode(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '%' && i + 2 < text.length) {
                val hex = text.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    out.append(hex.toChar())
                    i += 3
                    continue
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }

    // ---- escaping (tabs/newlines/backslashes survive round-trip) ----

    fun escape(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\t", "\\t")
        .replace("\n", "\\n")
        .replace("\r", "\\r")

    fun unescape(text: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                when (text[i + 1]) {
                    't' -> { out.append('\t'); i += 2; continue }
                    'n' -> { out.append('\n'); i += 2; continue }
                    'r' -> { out.append('\r'); i += 2; continue }
                    '\\' -> { out.append('\\'); i += 2; continue }
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }
}

/**
 * Recent loads: the load picker remembers where she last loaded
 * from (it opens there next time) and the last few files, so
 * loading the same thing again is one tap.
 */
object RecentLoads {
    const val MAX = 10

    /** Newest first, same file only once, capped at [MAX]. */
    fun add(list: List<RecentLoad>, item: RecentLoad): List<RecentLoad> =
        (listOf(item) + list.filter { it.uri != item.uri }).take(MAX)

    fun encode(list: List<RecentLoad>): String = list.joinToString("\n") {
        listOf(
            SaveFolders.escape(it.uri),
            SaveFolders.escape(it.displayName),
            SaveFolders.escape(it.purpose),
            it.atMs.toString()
        ).joinToString("\t")
    }

    fun decode(text: String?): List<RecentLoad> {
        if (text.isNullOrBlank()) return emptyList()
        return text.split("\n").mapNotNull { line ->
            val parts = line.split("\t")
            if (parts.size < 4) return@mapNotNull null
            val uri = SaveFolders.unescape(parts[0])
            if (uri.isBlank()) return@mapNotNull null
            RecentLoad(
                uri = uri,
                displayName = SaveFolders.unescape(parts[1]),
                purpose = SaveFolders.unescape(parts[2]),
                atMs = parts[3].toLongOrNull() ?: 0L
            )
        }.take(MAX)
    }

    /**
     * Where the picker should open by default: the last file loaded
     * for this same purpose, else the last file loaded at all,
     * else null (phone's own default).
     */
    fun initialUriFor(list: List<RecentLoad>, purpose: String): String? =
        list.firstOrNull { it.purpose == purpose }?.uri
            ?: list.firstOrNull()?.uri
}
