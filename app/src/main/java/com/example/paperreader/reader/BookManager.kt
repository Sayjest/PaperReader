package com.example.paperreader.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.paperreader.AppConfig
import com.example.paperreader.audio.AudioPlaylistManager
import com.example.paperreader.data.BookmarksManager
import com.example.paperreader.getCurrentAppStrings
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ChapterItem(
    val title: String,
    val charIndex: Int
)

data class BookMeta(
    val title: String = "",
    val author: String = ""
)

sealed class ImportBookResult {
    data class Success(val book: BookItem) : ImportBookResult()
    data class Duplicate(val existingBook: BookItem, val pendingUri: Uri) : ImportBookResult()
    data class Failed(val reason: String) : ImportBookResult()
}

data class BookItem(
    val id: String,
    val title: String,
    val author: String = "",
    val narrator: String = "",
    val format: String,
    val filePath: String,
    val currentCharIndex: Int = 0,
    val anchorCharIndex: Int = -1,
    val totalLength: Int = 1,
    val chapters: List<ChapterItem> = emptyList(),
    val fingerprint: String = "",
    val isAudioOnly: Boolean = false,
    val pdfSpacingTolerance: Float = 0.16f
) {
    val progress: Float
        get() {
            if (totalLength <= 0) return 0f
            val p = currentCharIndex.toFloat() / totalLength.toFloat()
            return p.coerceIn(0f, 1f)
        }

    val progressFraction: Float
        get() = progress
}

object BookManager {
    private const val PREFS_NAME = AppConfig.PREFS_BOOKS
    private const val KEY_BOOKS = "saved_books_json"

    private val junkAuthors = setOf(
        "administrator", "admin", "user", "unknown", "default", "owner", "microsoft word", "calibre", "pc"
    )

    private fun cleanAuthorName(raw: String): String {
        val t = raw.trim()
        if (t.isBlank() || t.lowercase() in junkAuthors) return ""
        return t
    }

    fun computeFingerprint(text: String): String {
        val head = text.take(1000).hashCode()
        val tail = text.takeLast(1000).hashCode()
        return "${text.length}_${head}_$tail"
    }

    fun saveBooksOrder(context: Context, orderedBooks: List<BookItem>) {
        saveBooks(context, orderedBooks)
    }

    fun queueRestoredProgress(context: Context, fingerprint: String, charIndex: Int, oldBookId: String) {
        if (fingerprint.isBlank()) return
        if (charIndex > 0) saveDeletedProgress(context, fingerprint, charIndex)
        if (oldBookId.isNotBlank()) saveDeletedBookId(context, fingerprint, oldBookId)
    }

    private fun saveDeletedProgress(context: Context, fingerprint: String, charIndex: Int) {
        if (fingerprint.isBlank() || charIndex <= 0) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("hist_$fingerprint", charIndex)
            .apply()
    }

    private fun getSavedProgressForFingerprint(context: Context, fingerprint: String): Int {
        if (fingerprint.isBlank()) return 0
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt("hist_$fingerprint", 0)
    }

    fun getBooks(context: Context): List<BookItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_BOOKS, "[]") ?: "[]"
        val array = JSONArray(jsonStr)
        val list = mutableListOf<BookItem>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val path = obj.getString("filePath")
            val isAudio = obj.optBoolean("isAudioOnly", false)
            val file = File(path)
            if (isAudio || file.exists()) {
                val savedLen = obj.optInt("totalLength", 0)
                val actualLen = when {
                    isAudio -> savedLen.coerceAtLeast(1)
                    savedLen > 0 -> savedLen
                    else -> file.readText().length.coerceAtLeast(1)
                }

                val chaptersList = mutableListOf<ChapterItem>()
                val chArray = obj.optJSONArray("chapters")
                if (chArray != null) {
                    for (j in 0 until chArray.length()) {
                        val chObj = chArray.getJSONObject(j)
                        chaptersList.add(
                            ChapterItem(
                                title = chObj.getString("title"),
                                charIndex = chObj.getInt("charIndex")
                            )
                        )
                    }
                }

                list.add(
                    BookItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        author = cleanAuthorName(obj.optString("author", "")),
                        format = obj.getString("format"),
                        filePath = path,
                        currentCharIndex = obj.optInt("currentCharIndex", 0),
                        anchorCharIndex = obj.optInt("anchorCharIndex", -1),
                        totalLength = actualLen,
                        chapters = chaptersList,
                        fingerprint = obj.optString("fingerprint", ""),
                        isAudioOnly = isAudio,
                        narrator = cleanAuthorName(obj.optString("narrator", "")),
                        pdfSpacingTolerance = obj.optDouble("pdfSpacingTolerance", 0.16).toFloat()
                    )
                )
            }
        }
        return list
    }

    private fun saveBooks(context: Context, books: List<BookItem>) {
        val array = JSONArray()
        books.forEach { book ->
            val chArray = JSONArray()
            book.chapters.forEach { ch ->
                chArray.put(JSONObject().apply {
                    put("title", ch.title)
                    put("charIndex", ch.charIndex)
                })
            }
            val obj = JSONObject().apply {
                put("id", book.id)
                put("title", book.title)
                put("author", book.author)
                put("format", book.format)
                put("filePath", book.filePath)
                put("currentCharIndex", book.currentCharIndex)
                put("anchorCharIndex", book.anchorCharIndex)
                put("totalLength", book.totalLength)
                put("chapters", chArray)
                put("fingerprint", book.fingerprint)
                put("isAudioOnly", book.isAudioOnly)
                put("narrator", book.narrator)
                put("pdfSpacingTolerance", book.pdfSpacingTolerance.toDouble())
            }
            array.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BOOKS, array.toString())
            .apply()
    }

    fun updateBookProgress(context: Context, bookId: String, charIndex: Int) {
        val current = getBooks(context).toMutableList()
        val idx = current.indexOfFirst { it.id == bookId }
        if (idx >= 0) {
            current[idx] = current[idx].copy(currentCharIndex = charIndex)
            saveBooks(context, current)
        }
    }

    fun updateBookAnchor(context: Context, bookId: String, anchorCharIndex: Int) {
        val current = getBooks(context).toMutableList()
        val idx = current.indexOfFirst { it.id == bookId }
        if (idx >= 0) {
            current[idx] = current[idx].copy(
                anchorCharIndex = anchorCharIndex,
                currentCharIndex = if (anchorCharIndex >= 0) anchorCharIndex else current[idx].currentCharIndex
            )
            saveBooks(context, current)
        }
    }

    fun importBook(context: Context, uri: Uri, forceReplaceExisting: Boolean = false): ImportBookResult {
        val strings = getCurrentAppStrings(context)
        val fileName = getFileName(context, uri)
            ?: return ImportBookResult.Failed(strings.errNoFileName)
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext !in listOf("txt", "fb2", "epub", "pdf")) {
            val shownExt = if (ext.isNotBlank()) ".$ext" else strings.errNoExtension
            return ImportBookResult.Failed(strings.errUnsupportedFormat(shownExt))
        }

        val id = UUID.randomUUID().toString()
        val booksDir = File(context.filesDir, "books").apply { mkdirs() }
        var parseErrorReason: String? = null

        val (extractedText, detectedChapters, meta) = try {
            when (ext) {
                "txt" -> parseTxtWithChapters(context, uri)
                "fb2" -> parseFb2WithChapters(context, uri, id)
                "epub" -> parseEpubWithChapters(context, uri, id)
                "pdf" -> {
                    val savedPdf = File(booksDir, "$id.pdf")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        savedPdf.outputStream().use { output -> input.copyTo(output) }
                    }
                    parsePdfFileWithChapters(context, savedPdf, 0.16f)
                }
                else -> Triple("", emptyList(), BookMeta())
            }
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase()
            parseErrorReason = when {
                "password" in msg || "encrypted" in msg || "decrypt" in msg ->
                    strings.errPasswordProtected
                "zip" in msg || "eof" in msg ->
                    strings.errCorruptedArchive
                else ->
                    strings.errOpenFileFailed(e.javaClass.simpleName)
            }
            Triple("", emptyList(), BookMeta())
        }

        if (extractedText.isBlank()) {
            val reason = parseErrorReason ?: when (ext) {
                "pdf" -> strings.errPdfNoTextLayer
                "epub" -> strings.errEpubNoText
                else -> strings.errEmptyOrEncoding
            }
            return ImportBookResult.Failed(reason)
        }

        val fp = computeFingerprint(extractedText)
        val current = getBooks(context).toMutableList()
        val existing = current.firstOrNull {
            (it.fingerprint.isNotBlank() && it.fingerprint == fp) ||
                    (it.fingerprint.isBlank() && it.totalLength == extractedText.length)
        }

        if (existing != null && !forceReplaceExisting) {
            return ImportBookResult.Duplicate(existing, uri)
        }

        val fallbackTitle = fileName.substringBeforeLast('.').replace('_', ' ').trim()
        val finalTitle = meta.title.ifBlank { fallbackTitle }
        val cleanAuthor = cleanAuthorName(meta.author)

        // Если заменяем существующую книгу — удаляем старый файл и ставим обновлённую книгу на самый верх
        var restoredCharIndex = getSavedProgressForFingerprint(context, fp).coerceIn(0, extractedText.lastIndex)
        if (existing != null) {
            File(existing.filePath).delete()
            current.removeAll { it.id == existing.id }
            restoredCharIndex = 0
        }

        val savedFile = File(booksDir, "$id.txt")
        savedFile.writeText(extractedText)

        val newBook = BookItem(
            id = id,
            title = finalTitle,
            author = cleanAuthor,
            format = ext.uppercase(),
            filePath = savedFile.absolutePath,
            currentCharIndex = restoredCharIndex,
            totalLength = extractedText.length.coerceAtLeast(1),
            chapters = detectedChapters,
            fingerprint = fp
        )

        current.add(0, newBook)
        saveBooks(context, current)
        val oldId = existing?.id ?: getSavedBookIdForFingerprint(context, fp)
        if (oldId != null) {
            BookmarksManager.rebindBookId(context, oldId, newBook.id, newBook.title)
        }
        return ImportBookResult.Success(newBook)
    }

    fun importAudioBookFromFolder(context: Context, treeUri: Uri): BookItem? {
        val id = UUID.randomUUID().toString()
        val res = AudioPlaylistManager.addFolderFromTreeUri(context, id, treeUri, sortByName = true)
        if (res.addedCount == 0) return null

        val firstTrack = res.state.tracks.firstOrNull()
        val firstMeta = firstTrack?.let {
            AudioPlaylistManager.extractAudioMeta(context, Uri.parse(it.uriString), it.title)
        }

        val folderName = DocumentFile.fromTreeUri(context, treeUri)
            ?.name
            ?.replace('_', ' ')
            ?.trim()
            .orEmpty()

        val bookTitle = firstMeta?.albumTitle?.takeIf { it.isNotBlank() }
            ?: folderName.takeIf { it.isNotBlank() }
            ?: firstTrack?.title?.substringAfter(" — ")?.takeIf { it.isNotBlank() }
            ?: getCurrentAppStrings(context).defaultAudioBookTitle

        val bookAuthor = cleanAuthorName(firstMeta?.author.orEmpty())
        val bookNarrator = cleanAuthorName(firstMeta?.narrator.orEmpty())

        extractAudioBookCover(context, id, firstTrack?.let { Uri.parse(it.uriString) }, treeUri)

        val newBook = BookItem(
            id = id,
            title = bookTitle,
            author = bookAuthor,
            format = "AUDIO",
            filePath = "",
            totalLength = res.state.tracks.size.coerceAtLeast(1),
            isAudioOnly = true,
            narrator = bookNarrator
        )
        val current = getBooks(context).toMutableList()
        current.add(0, newBook)
        saveBooks(context, current)
        return newBook
    }

    fun importAudioBookFromFiles(context: Context, uris: List<Uri>): BookItem? {
        if (uris.isEmpty()) return null
        val id = UUID.randomUUID().toString()
        val res = AudioPlaylistManager.addFilesFromUris(context, id, uris, sortByName = true)
        if (res.addedCount == 0) return null

        val firstTrack = res.state.tracks.firstOrNull()
        val firstMeta = firstTrack?.let {
            AudioPlaylistManager.extractAudioMeta(context, Uri.parse(it.uriString), it.title)
        }

        val bookTitle = firstMeta?.albumTitle?.takeIf { it.isNotBlank() }
            ?: firstTrack?.title?.substringAfter(" — ")?.takeIf { it.isNotBlank() }
            ?: getCurrentAppStrings(context).defaultAudioBookTitle

        val bookAuthor = cleanAuthorName(firstMeta?.author.orEmpty())
        val bookNarrator = cleanAuthorName(firstMeta?.narrator.orEmpty())

        extractAudioBookCover(context, id, firstTrack?.let { Uri.parse(it.uriString) }, null)

        val newBook = BookItem(
            id = id,
            title = bookTitle,
            author = bookAuthor,
            format = "AUDIO",
            filePath = "",
            totalLength = res.state.tracks.size.coerceAtLeast(1),
            isAudioOnly = true,
            narrator = bookNarrator
        )
        val current = getBooks(context).toMutableList()
        current.add(0, newBook)
        saveBooks(context, current)
        return newBook
    }

    fun deleteBooks(context: Context, bookIds: Set<String>) {
        val current = getBooks(context).toMutableList()
        current.filter { it.id in bookIds }.forEach { book ->
            saveDeletedProgress(context, book.fingerprint, book.currentCharIndex)
            saveDeletedBookId(context, book.fingerprint, book.id)
            if (book.filePath.isNotBlank()) {
                File(book.filePath).delete()
            }
            File(context.filesDir, "books/${book.id}.pdf").delete()
            File(context.filesDir, "book_covers/${book.id}.jpg").delete()
            File(context.filesDir, "book_images/${book.id}").deleteRecursively()
            AudioPlaylistManager.clearTracks(context, book.id)
        }
        current.removeAll { it.id in bookIds }
        saveBooks(context, current)
    }

    fun readBookText(context: Context, book: BookItem): String {
        if (book.isAudioOnly || book.filePath.isBlank()) return ""
        val file = File(book.filePath)
        return if (file.exists()) file.readText() else getCurrentAppStrings(context).bookFileNotFound
    }

    fun getBookCoverFile(context: Context, bookId: String): File? {
        val coverDir = File(context.filesDir, "book_covers")
        val direct = File(coverDir, "$bookId.jpg")
        if (direct.exists() && direct.length() > 100L) return direct

        // 1. Фоллбэк для ранее загруженных EPUB/FB2
        val imgDir = File(context.filesDir, "book_images/$bookId")
        if (imgDir.exists() && imgDir.isDirectory) {
            val imgs = imgDir.listFiles()?.filter { it.isFile && it.length() > 1000L }.orEmpty()
            val candidate = imgs.firstOrNull { it.name.contains("cover", ignoreCase = true) }
                ?: imgs.minByOrNull { it.name }
            if (candidate != null) return candidate
        }

        // 2. Фоллбэк для ранее загруженных аудиокниг: вытаскиваем обложку из первых треков
        val audioTracks = AudioPlaylistManager.loadState(context, bookId).tracks
        if (audioTracks.isNotEmpty()) {
            for (track in audioTracks.take(3)) {
                extractAudioBookCover(context, bookId, Uri.parse(track.uriString), null)
                if (direct.exists() && direct.length() > 100L) return direct
            }
        }
        return null
    }

    fun saveBookCoverBytes(context: Context, bookId: String, rawBytes: ByteArray): Boolean {
        if (rawBytes.size < 100) return false
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            val maxDim = maxOf(opts.outWidth, opts.outHeight)
            val sample = if (maxDim > AppConfig.MAX_COVER_DIMENSION_PX) (maxDim / AppConfig.MAX_COVER_DIMENSION_PX).coerceAtLeast(1) else 1

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return false

            val coverDir = File(context.filesDir, "book_covers").apply { mkdirs() }
            val outFile = File(coverDir, "$bookId.jpg")
            outFile.outputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, AppConfig.COVER_JPEG_QUALITY, out)
            }
            bmp.recycle()
            outFile.exists() && outFile.length() > 100L
        } catch (_: Exception) {
            false
        }
    }

    fun saveBookCoverFromUri(context: Context, bookId: String, uri: Uri): Boolean {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
            saveBookCoverBytes(context, bookId, bytes)
        } catch (_: Exception) {
            false
        }
    }

    private fun saveDeletedBookId(context: Context, fingerprint: String, oldBookId: String) {
        if (fingerprint.isBlank() || oldBookId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("hist_id_$fingerprint", oldBookId)
            .apply()
    }

    private fun getSavedBookIdForFingerprint(context: Context, fingerprint: String): String? {
        if (fingerprint.isBlank()) return null
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("hist_id_$fingerprint", null)
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIndex >= 0) {
                name = cursor.getString(nameIndex)
            }
        }
        return name ?: uri.lastPathSegment
    }

    private fun extractAudioBookCover(
        context: Context,
        bookId: String,
        firstTrackUri: Uri?,
        folderTreeUri: Uri? = null
    ) {
        if (firstTrackUri != null) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, firstTrackUri)
                val picBytes = retriever.embeddedPicture
                if (picBytes != null && picBytes.isNotEmpty()) {
                    if (saveBookCoverBytes(context, bookId, picBytes)) return
                }
            } catch (_: Exception) {
            } finally {
                try { retriever.release() } catch (_: Exception) {}
            }
        }
        if (folderTreeUri != null) {
            try {
                val root = DocumentFile.fromTreeUri(context, folderTreeUri)
                val coverDoc = root?.listFiles()?.firstOrNull { doc ->
                    val n = doc.name.orEmpty().lowercase()
                    doc.isFile && (n.startsWith("cover.") || n.startsWith("folder.") || n.endsWith(".jpg") || n.endsWith(".png"))
                }
                if (coverDoc != null) {
                    saveBookCoverFromUri(context, bookId, coverDoc.uri)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun reparsePdfBook(context: Context, bookId: String, newTolerance: Float): Boolean {
        val current = getBooks(context).toMutableList()
        val idx = current.indexOfFirst { it.id == bookId }
        if (idx < 0) return false
        val book = current[idx]
        val pdfFile = File(context.filesDir, "books/${book.id}.pdf")
        if (!pdfFile.exists()) return false

        val (newText, newChapters, _) = parsePdfFileWithChapters(context, pdfFile, newTolerance)
        if (newText.isBlank()) return false

        File(book.filePath).writeText(newText)
        val newCharPos = book.currentCharIndex.coerceIn(0, (newText.length - 1).coerceAtLeast(0))
        current[idx] = book.copy(
            currentCharIndex = newCharPos,
            totalLength = newText.length.coerceAtLeast(1),
            chapters = newChapters,
            pdfSpacingTolerance = newTolerance
        )
        saveBooks(context, current)
        PageCache.clearForBook(context, book.id)
        return true
    }
}