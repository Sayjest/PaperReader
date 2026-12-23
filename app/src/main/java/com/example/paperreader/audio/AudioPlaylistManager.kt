package com.example.paperreader.audio

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.paperreader.AppConfig
import com.example.paperreader.AppStrings
import com.example.paperreader.getCurrentAppStrings
import org.json.JSONArray
import org.json.JSONObject

data class AudioTrackItem(
    val uriString: String,
    val title: String,
    val durationMs: Long = 0L
)

enum class AudioRepeatMode(val code: Int) {
    OFF(0),
    ALL(1),
    ONE(2);

    fun localizedLabel(strings: AppStrings): String = when (this) {
        OFF -> strings.repeatOff
        ALL -> strings.repeatAll
        ONE -> strings.repeatOne
    }

    fun next(): AudioRepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        fun fromCode(code: Int): AudioRepeatMode =
            entries.firstOrNull { it.code == code } ?: OFF
    }
}

data class AudioPlaybackState(
    val tracks: List<AudioTrackItem> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val anchorTrackIndex: Int = -1,
    val anchorPositionMs: Long = 0L,
    val speed: Float = 1.0f,
    val repeatMode: AudioRepeatMode = AudioRepeatMode.OFF,
    val shuffleEnabled: Boolean = false
)

data class AddTracksResult(
    val state: AudioPlaybackState,
    val addedCount: Int,
    val duplicateCount: Int
)

data class AudioFileMeta(
    val trackTitle: String,
    val albumTitle: String = "",
    val author: String = "",
    val narrator: String = "",
    val durationMs: Long = 0L
)

object AudioPlaylistManager {
    private const val PREFS_NAME = AppConfig.PREFS_AUDIO
    const val GLOBAL_SCOPE_ID = "__global_music__"

    private val audioExtensions = setOf(
        "mp3", "m4b", "m4a", "aac", "ogg", "opus", "wav", "flac", "wma"
    )

    fun loadState(context: Context, scopeId: String): AudioPlaybackState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("state_$scopeId", null) ?: return AudioPlaybackState()
        return try {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("tracks") ?: JSONArray()
            val list = mutableListOf<AudioTrackItem>()
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                list.add(
                    AudioTrackItem(
                        uriString = item.getString("uri"),
                        title = item.optString("title", getCurrentAppStrings(context).defaultTrackTitle(i + 1)),
                        durationMs = item.optLong("durationMs", 0L).coerceAtLeast(0L)
                    )
                )
            }
            AudioPlaybackState(
                tracks = list,
                currentIndex = obj.optInt("currentIndex", 0).coerceIn(0, (list.size - 1).coerceAtLeast(0)),
                positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
                speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(0.5f, 4.0f),
                repeatMode = AudioRepeatMode.fromCode(obj.optInt("repeatMode", 0)),
                shuffleEnabled = obj.optBoolean("shuffleEnabled", false),
                anchorTrackIndex = obj.optInt("anchorTrackIndex", -1),
                anchorPositionMs = obj.optLong("anchorPositionMs", 0L).coerceAtLeast(0L),
                )
        } catch (_: Exception) {
            AudioPlaybackState()
        }
    }

    fun saveState(context: Context, scopeId: String, state: AudioPlaybackState) {
        val arr = JSONArray()
        state.tracks.forEach { t ->
            arr.put(JSONObject().apply {
                put("uri", t.uriString)
                put("title", t.title)
                put("durationMs", t.durationMs)
            })
        }
        val obj = JSONObject().apply {
            put("tracks", arr)
            put("currentIndex", state.currentIndex)
            put("positionMs", state.positionMs)
            put("speed", state.speed.toDouble())
            put("repeatMode", state.repeatMode.code)
            put("shuffleEnabled", state.shuffleEnabled)
            put("anchorTrackIndex", state.anchorTrackIndex)
            put("anchorPositionMs", state.anchorPositionMs)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("state_$scopeId", obj.toString())
            .apply()
    }

    fun addFilesFromUris(
        context: Context,
        scopeId: String,
        uris: List<Uri>,
        sortByName: Boolean = false
    ): AddTracksResult {
        if (uris.isEmpty()) return AddTracksResult(loadState(context, scopeId), 0, 0)
        val current = loadState(context, scopeId)
        val activeUri = current.tracks.getOrNull(current.currentIndex)?.uriString
        val existingUris = current.tracks.map { it.uriString }.toSet()
        val added = mutableListOf<AudioTrackItem>()
        var duplicates = 0

        for (uri in uris) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            val uriStr = uri.toString()
            if (uriStr in existingUris) {
                duplicates++
            } else {
                val rawName = queryDisplayName(context, uri)
                val meta = extractAudioMeta(context, uri, rawName)
                added.add(AudioTrackItem(uriStr, meta.trackTitle, meta.durationMs))
            }
        }

        val sortedNew = added.sortedWith { a, b -> naturalCompare(a.title, b.title) }
        val combined = if (sortByName) {
            (current.tracks + sortedNew).sortedWith { a, b -> naturalCompare(a.title, b.title) }
        } else {
            current.tracks + sortedNew
        }

        val wasEmpty = current.tracks.isEmpty()
        val newIndex = if (wasEmpty || activeUri == null) 0
        else combined.indexOfFirst { it.uriString == activeUri }.coerceAtLeast(0)

        val updated = current.copy(
            tracks = combined,
            currentIndex = newIndex,
            positionMs = if (wasEmpty) 0L else current.positionMs
        )
        saveState(context, scopeId, updated)
        return AddTracksResult(updated, sortedNew.size, duplicates)
    }

    fun addFolderFromTreeUri(
        context: Context,
        scopeId: String,
        treeUri: Uri,
        sortByName: Boolean = false
    ): AddTracksResult {
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }

        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: return AddTracksResult(loadState(context, scopeId), 0, 0)
        val foundFiles = mutableListOf<AudioTrackItem>()

        fun scanDir(dir: DocumentFile, depth: Int = 0) {
            if (depth > 4) return
            val children = dir.listFiles()
            for (doc in children) {
                if (doc.isDirectory) {
                    scanDir(doc, depth + 1)
                } else if (doc.isFile) {
                    val name = doc.name.orEmpty()
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val mime = doc.type.orEmpty().lowercase()
                    if (ext in audioExtensions || mime.startsWith("audio/")) {
                        val meta = extractAudioMeta(context, doc.uri, name)
                        foundFiles.add(
                            AudioTrackItem(
                                uriString = doc.uri.toString(),
                                title = meta.trackTitle,
                                meta.durationMs
                            )
                        )
                    }
                }
            }
        }

        scanDir(root)
        if (foundFiles.isEmpty()) return AddTracksResult(loadState(context, scopeId), 0, 0)

        val current = loadState(context, scopeId)
        val activeUri = current.tracks.getOrNull(current.currentIndex)?.uriString
        val existingUris = current.tracks.map { it.uriString }.toSet()

        val uniqueNew = foundFiles
            .filter { it.uriString !in existingUris }
            .sortedWith { a, b -> naturalCompare(a.title, b.title) }
        val duplicates = foundFiles.size - uniqueNew.size

        val combined = if (sortByName) {
            (current.tracks + uniqueNew).sortedWith { a, b -> naturalCompare(a.title, b.title) }
        } else {
            current.tracks + uniqueNew
        }

        val wasEmpty = current.tracks.isEmpty()
        val newIndex = if (wasEmpty || activeUri == null) 0
        else combined.indexOfFirst { it.uriString == activeUri }.coerceAtLeast(0)

        val updated = current.copy(
            tracks = combined,
            currentIndex = newIndex,
            positionMs = if (wasEmpty) 0L else current.positionMs
        )
        saveState(context, scopeId, updated)
        return AddTracksResult(updated, uniqueNew.size, duplicates)
    }

    fun sortTracksByName(context: Context, scopeId: String): AudioPlaybackState {
        val current = loadState(context, scopeId)
        if (current.tracks.size < 2) return current
        val activeUri = current.tracks.getOrNull(current.currentIndex)?.uriString
        val sorted = current.tracks.sortedWith { a, b -> naturalCompare(a.title, b.title) }
        val newIndex = if (activeUri == null) 0
        else sorted.indexOfFirst { it.uriString == activeUri }.coerceAtLeast(0)
        val updated = current.copy(tracks = sorted, currentIndex = newIndex)
        saveState(context, scopeId, updated)
        return updated
    }

    fun removeTrackAt(context: Context, scopeId: String, index: Int): AudioPlaybackState {
        val current = loadState(context, scopeId)
        if (index !in current.tracks.indices) return current
        val mutable = current.tracks.toMutableList().apply { removeAt(index) }
        val newIdx = when {
            mutable.isEmpty() -> 0
            index < current.currentIndex -> (current.currentIndex - 1).coerceAtLeast(0)
            index == current.currentIndex -> current.currentIndex.coerceAtMost(mutable.lastIndex)
            else -> current.currentIndex
        }
        val newPos = if (index == current.currentIndex) 0L else current.positionMs
        val updated = current.copy(tracks = mutable, currentIndex = newIdx, positionMs = newPos)
        saveState(context, scopeId, updated)
        return updated
    }

    fun clearTracks(context: Context, scopeId: String): AudioPlaybackState {
        val current = loadState(context, scopeId)
        val updated = current.copy(tracks = emptyList(), currentIndex = 0, positionMs = 0L)
        saveState(context, scopeId, updated)
        return updated
    }

    fun ensureTrackDurations(context: Context, scopeId: String): AudioPlaybackState {
        val current = loadState(context, scopeId)
        if (current.tracks.isEmpty() || current.tracks.all { it.durationMs > 0L }) return current
        var changed = false
        val updatedTracks = current.tracks.map { track ->
            if (track.durationMs > 0L) track
            else {
                val meta = extractAudioMeta(context, Uri.parse(track.uriString), track.title)
                if (meta.durationMs > 0L) {
                    changed = true
                    track.copy(durationMs = meta.durationMs)
                } else track
            }
        }
        return if (changed) {
            val updated = current.copy(tracks = updatedTracks)
            saveState(context, scopeId, updated)
            updated
        } else current
    }

    fun isSortedByName(tracks: List<AudioTrackItem>): Boolean {
        if (tracks.size < 2) return true
        for (i in 0 until tracks.lastIndex) {
            if (naturalCompare(tracks[i].title, tracks[i + 1].title) > 0) {
                return false
            }
        }
        return true
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        var name = ""
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) {
                    name = c.getString(idx).orEmpty()
                }
            }
        } catch (_: Exception) {
        }
        if (name.isBlank()) name = uri.lastPathSegment.orEmpty()
        return name.substringBeforeLast('.').ifBlank { getCurrentAppStrings(context).defaultAudioTrackName }
    }

    fun extractAudioMeta(context: Context, uri: Uri, fallbackFileName: String): AudioFileMeta {
        val cleanFileName = fallbackFileName.substringBeforeLast('.').trim()
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()
                .orEmpty()
            val metaAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()
                .orEmpty()
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L) ?: 0L
            val rawArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim().orEmpty()
            val rawWriter = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_WRITER)?.trim().orEmpty()
            val rawAuthorTag = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_AUTHOR)?.trim().orEmpty()
            val rawComposer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)?.trim().orEmpty()
            val rawAlbumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)?.trim().orEmpty()

            // В аудиокнигах автор чаще всего записан в Artist / Writer / Author
            val detectedAuthor = listOf(rawArtist, rawWriter, rawAuthorTag, rawAlbumArtist, rawComposer)
                .firstOrNull { it.isNotBlank() }
                .orEmpty()

            // Чтец обычно записан в Composer или AlbumArtist (если он отличается от автора)
            val detectedNarrator = listOf(rawComposer, rawAlbumArtist, rawArtist)
                .firstOrNull { it.isNotBlank() && !it.equals(detectedAuthor, ignoreCase = true) }
                .orEmpty()

            val finalTrackTitle = when {
                metaTitle.isBlank() -> cleanFileName.ifBlank { "Аудиотрек" }
                cleanFileName.isNotBlank() && !metaTitle.equals(cleanFileName, ignoreCase = true) -> {
                    if (cleanFileName.all { it.isDigit() || it in "-_. " }) "$cleanFileName — $metaTitle"
                    else metaTitle
                }
                else -> metaTitle
            }
            AudioFileMeta(
                trackTitle = finalTrackTitle,
                albumTitle = metaAlbum,
                author = detectedAuthor,
                narrator = detectedNarrator,
                durationMs = durMs
            )
        } catch (_: Exception) {
            AudioFileMeta(trackTitle = cleanFileName.ifBlank { "Аудиотрек" })
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    // Натуральная сортировка: "Глава 2" идёт перед "Глава 10"
    private fun naturalCompare(s1: String, s2: String): Int {
        var i1 = 0
        var i2 = 0
        while (i1 < s1.length && i2 < s2.length) {
            val c1 = s1[i1]
            val c2 = s2[i2]
            if (c1.isDigit() && c2.isDigit()) {
                var end1 = i1
                while (end1 < s1.length && s1[end1].isDigit()) end1++
                var end2 = i2
                while (end2 < s2.length && s2[end2].isDigit()) end2++
                val num1 = s1.substring(i1, end1).toBigIntegerOrNull()
                val num2 = s2.substring(i2, end2).toBigIntegerOrNull()
                if (num1 != null && num2 != null && num1 != num2) {
                    return num1.compareTo(num2)
                }
                i1 = end1
                i2 = end2
            } else {
                val diff = c1.lowercaseChar().compareTo(c2.lowercaseChar())
                if (diff != 0) return diff
                i1++
                i2++
            }
        }
        return s1.length.compareTo(s2.length)
    }
}