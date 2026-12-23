package com.example.paperreader.data

import android.content.Context
import com.example.paperreader.AppConfig
import com.example.paperreader.SettingsManager
import com.example.paperreader.audio.BookTtsAutoReader
import com.example.paperreader.reader.BookManager
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class WordLang {
    EN, ZH, RU, DE, JA, UNKNOWN;

    companion object {
        fun fromString(raw: String?): WordLang {
            if (raw.isNullOrBlank()) return UNKNOWN
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: UNKNOWN
        }
    }
}

enum class TargetLang(val code: String, val mlKitCode: String, val displayName: String) {
    RU("ru", "ru", "Русский"),
    EN("en", "en", "English");

    companion object {
        fun fromString(raw: String?): TargetLang =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: RU
    }
}

// Слог пиньиня с номером тона (1..5) для раскраски в ваши цвета
data class PinyinSyllable(
    val text: String,
    val tone: Int
)

// Результат перевода одного слова (толковый на языке оригинала + перевод на русский)
data class WordLookupResult(
    val word: String,
    val lang: WordLang,
    val baseForm: String = "",                 // Начальная форма (инфинитив / им. падеж)
    val transcription: String,               // Для английского
    val baseTranscription: String = "",        // Транскрипция начальной формы (толковый блок)
    val pinyinSyllables: List<PinyinSyllable>, // Для китайского (с тонами 1..5)
    val nativeDefinition: String,            // Толковый перевод на оригинальном языке (EN или ZH)
    val russianTranslation: String,          // Перевод на русский
    val detectedPhrase: PhraseLookupResult? = null, // Если слово входит в устойчивую фразу вокруг
    val sourceLabel: String = ""
)

// Результат перевода целой фразы (только на русский + источник перевода)
data class PhraseLookupResult(
    val phrase: String,
    val russianTranslation: String,
    val sourceLabel: String                  // «Словарь идиом» или «Офлайн-перевод (ML Kit)»
)

// Сохранённое слово в Избранном
data class FavoriteWord(
    val word: String,
    val lang: WordLang,
    val transcription: String,
    val nativeDefinition: String,
    val russianTranslation: String,
    val bookTitle: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

object FavoritesManager {
    private const val PREFS_NAME = AppConfig.PREFS_FAVORITES
    private const val KEY_FAVS = "saved_favorites_json"

    fun getFavorites(context: Context): List<FavoriteWord> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_FAVS, "[]") ?: "[]"
        val array = JSONArray(jsonStr)
        val list = mutableListOf<FavoriteWord>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                FavoriteWord(
                    word = obj.getString("word"),
                    lang = WordLang.fromString(obj.optString("lang", "EN")),
                    transcription = obj.optString("transcription", ""),
                    nativeDefinition = obj.optString("nativeDefinition", ""),
                    russianTranslation = obj.optString("russianTranslation", ""),
                    bookTitle = obj.optString("bookTitle", ""),
                    addedAt = obj.optLong("addedAt", 0L)
                )
            )
        }
        return list
    }

    private fun saveAll(context: Context, list: List<FavoriteWord>) {
        val array = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("word", item.word)
                put("lang", item.lang.name)
                put("transcription", item.transcription)
                put("nativeDefinition", item.nativeDefinition)
                put("russianTranslation", item.russianTranslation)
                put("bookTitle", item.bookTitle)
                put("addedAt", item.addedAt)
            }
            array.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVS, array.toString())
            .apply()
    }

    fun isFavorite(context: Context, word: String): Boolean {
        val clean = word.trim().lowercase()
        return getFavorites(context).any { it.word.lowercase() == clean }
    }

    fun addOrUpdate(context: Context, item: FavoriteWord) {
        val current = getFavorites(context).toMutableList()
        val existingBook = current.firstOrNull { it.word.equals(item.word, ignoreCase = true) }?.bookTitle.orEmpty()
        val finalItem = if (item.bookTitle.isBlank() && existingBook.isNotBlank()) {
            item.copy(bookTitle = existingBook)
        } else item
        current.removeAll { it.word.equals(item.word, ignoreCase = true) }
        current.add(0, finalItem)
        saveAll(context, current)
    }

    fun remove(context: Context, word: String) {
        val current = getFavorites(context).toMutableList()
        current.removeAll { it.word.equals(word, ignoreCase = true) }
        saveAll(context, current)
    }
}

// Закладка (полное предложение + точные границы выделенного фрагмента)
data class BookmarkItem(
    val id: String,
    val bookId: String,
    val bookTitle: String,
    val fullSentence: String,
    val highlightStart: Int,
    val highlightEnd: Int,
    val charIndex: Int,
    val lang: WordLang,
    val createdAt: Long = System.currentTimeMillis()
)

object BookmarksManager {
    private const val PREFS_NAME = AppConfig.PREFS_BOOKMARKS
    private const val KEY_BOOKMARKS = "saved_bookmarks_json"

    fun getBookmarks(context: Context): List<BookmarkItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_BOOKMARKS, "[]") ?: "[]"
        val array = JSONArray(jsonStr)
        val list = mutableListOf<BookmarkItem>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val sentence = obj.optString("fullSentence", obj.optString("quoteText", ""))
            list.add(
                BookmarkItem(
                    id = obj.getString("id"),
                    bookId = obj.getString("bookId"),
                    bookTitle = obj.getString("bookTitle"),
                    fullSentence = sentence,
                    highlightStart = obj.optInt("highlightStart", 0),
                    highlightEnd = obj.optInt("highlightEnd", sentence.length),
                    charIndex = obj.optInt("charIndex", 0),
                    lang = WordLang.fromString(obj.optString("lang", "EN")),
                    createdAt = obj.optLong("createdAt", 0L)
                )
            )
        }
        return list
    }

    private fun saveAll(context: Context, list: List<BookmarkItem>) {
        val array = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("bookId", item.bookId)
                put("bookTitle", item.bookTitle)
                put("fullSentence", item.fullSentence)
                put("highlightStart", item.highlightStart)
                put("highlightEnd", item.highlightEnd)
                put("charIndex", item.charIndex)
                put("lang", item.lang.name)
                put("createdAt", item.createdAt)
            }
            array.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BOOKMARKS, array.toString())
            .apply()
    }

    fun addBookmark(context: Context, item: BookmarkItem) {
        val current = getBookmarks(context).toMutableList()
        current.add(0, item)
        saveAll(context, current)
    }

    fun removeBookmark(context: Context, id: String) {
        val current = getBookmarks(context).toMutableList()
        current.removeAll { it.id == id }
        saveAll(context, current)
    }

    fun rebindBookId(context: Context, oldBookId: String, newBookId: String, newBookTitle: String) {
        if (oldBookId.isBlank() || newBookId.isBlank() || oldBookId == newBookId) return
        val current = getBookmarks(context)
        var changed = false
        val updated = current.map { item ->
            if (item.bookId == oldBookId) {
                changed = true
                item.copy(bookId = newBookId, bookTitle = newBookTitle)
            } else item
        }
        if (changed) {
            saveAll(context, updated)
        }
    }
}

object BookmarkExporter {

    fun formatAsTxt(items: List<BookmarkItem>): String {
        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        return items.joinToString("\n\n----------------------------------------\n\n") { item ->
            val dateStr = if (item.createdAt > 0L) sdf.format(Date(item.createdAt)) else ""
            val s = item.fullSentence
            val start = item.highlightStart.coerceIn(0, s.length)
            val end = item.highlightEnd.coerceIn(start, s.length)
            val markedSentence = buildString {
                append(s.substring(0, start))
                if (end > start) {
                    append("[").append(s.substring(start, end)).append("]")
                }
                append(s.substring(end))
            }
            buildString {
                append("Книга: ${item.bookTitle}")
                if (dateStr.isNotBlank()) append(" ($dateStr)")
                append("\n")
                append(markedSentence)
            }
        }
    }

    fun formatAsMarkdown(items: List<BookmarkItem>): String {
        val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        val grouped = items.groupBy { it.bookTitle }
        return buildString {
            append("# Закладки PaperReader\n\n")
            grouped.forEach { (bookTitle, bookItems) ->
                append("## $bookTitle\n\n")
                bookItems.forEach { item ->
                    val s = item.fullSentence
                    val start = item.highlightStart.coerceIn(0, s.length)
                    val end = item.highlightEnd.coerceIn(start, s.length)
                    val marked = buildString {
                        append(s.substring(0, start))
                        if (end > start) {
                            append("**").append(s.substring(start, end)).append("**")
                        }
                        append(s.substring(end))
                    }
                    val dateTag = if (item.createdAt > 0L) " *(${sdf.format(Date(item.createdAt))})*" else ""
                    append("> $marked$dateTag\n\n")
                }
            }
        }.trim()
    }

    fun formatAsCsv(items: List<BookmarkItem>): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        fun esc(v: String): String = "\"" + v.replace("\"", "\"\"").replace("\n", " ") + "\""

        return buildString {
            append("\uFEFF") // UTF-8 BOM для корректного открытия в Excel
            append("Book;Language;Highlight;Sentence;Date\n")
            items.forEach { item ->
                val s = item.fullSentence
                val start = item.highlightStart.coerceIn(0, s.length)
                val end = item.highlightEnd.coerceIn(start, s.length)
                val highlight = s.substring(start, end).ifBlank { s }
                val dateStr = if (item.createdAt > 0L) sdf.format(Date(item.createdAt)) else ""
                append(
                    listOf(
                        esc(item.bookTitle),
                        esc(item.lang.name),
                        esc(highlight),
                        esc(s),
                        esc(dateStr)
                    ).joinToString(";")
                )
                append("\n")
            }
        }
    }
}

object FavoriteExporter {

    private fun cleanField(s: String): String =
        s.replace("\t", " ")
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun isJunkMeta(s: String): Boolean {
        val low = cleanField(s).lowercase()
        return low.isBlank() ||
                low == "[...]" ||
                low == "[…]" ||
                low.startsWith("word form:") ||
                low.contains("not in basic") ||
                low.contains("on-device model") ||
                low.contains("толковое определение отсутствует") ||
                low.contains("не загружен") ||
                low.contains("перевод не найден") ||
                low.contains("перевод слова не найден")
    }

    fun formatAsAnki(items: List<FavoriteWord>): String {
        val header = "#separator:tab\n#html:false\n"
        val rows = items.joinToString("\n") { item ->
            val trans = item.transcription.takeIf { !isJunkMeta(it) }?.let { " ${cleanField(it)}" }.orEmpty()
            val front = "${cleanField(item.word)}$trans"

            val def = item.nativeDefinition.takeIf { !isJunkMeta(it) }?.let { " — ${cleanField(it)}" }.orEmpty()
            val bookTag = item.bookTitle.takeIf { it.isNotBlank() }?.let { " [${cleanField(it)}]" }.orEmpty()
            val back = "${cleanField(item.russianTranslation)}$def$bookTag"

            "$front\t$back"
        }
        return header + rows
    }

    fun formatAsCsv(items: List<FavoriteWord>): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        fun esc(v: String): String = "\"" + v.replace("\"", "\"\"").replace("\n", " ").trim() + "\""

        return buildString {
            append("\uFEFF")
            append("Word;Language;Transcription;Translation;Definition;Book;Date\n")
            items.forEach { item ->
                val cleanTrans = if (isJunkMeta(item.transcription)) "" else cleanField(item.transcription)
                val cleanDef = if (isJunkMeta(item.nativeDefinition)) "" else cleanField(item.nativeDefinition)
                val dateStr = if (item.addedAt > 0L) sdf.format(Date(item.addedAt)) else ""
                append(
                    listOf(
                        esc(cleanField(item.word)),
                        esc(item.lang.name),
                        esc(cleanTrans),
                        esc(cleanField(item.russianTranslation)),
                        esc(cleanDef),
                        esc(cleanField(item.bookTitle)),
                        esc(dateStr)
                    ).joinToString(";")
                )
                append("\n")
            }
        }
    }

    fun formatAsTxt(items: List<FavoriteWord>): String {
        return items.joinToString("\n\n") { item ->
            val cleanTrans = if (isJunkMeta(item.transcription)) "" else cleanField(item.transcription)
            val cleanDef = if (isJunkMeta(item.nativeDefinition)) "" else cleanField(item.nativeDefinition)

            buildString {
                append(cleanField(item.word))
                if (cleanTrans.isNotBlank()) append("  $cleanTrans")
                append("\n→ ${cleanField(item.russianTranslation)}")
                if (cleanDef.isNotBlank()) append("\n($cleanDef)")
                if (item.bookTitle.isNotBlank()) append("\n[Книга: ${cleanField(item.bookTitle)}]")
            }
        }
    }
}

object BackupManager {

    fun createBackupJson(context: Context): String {
        val root = JSONObject()
        root.put("backupVersion", 1)
        root.put("createdAt", System.currentTimeMillis())

        // 1. Настройки
        val s = SettingsManager.load(context)
        val settingsObj = JSONObject().apply {
            put("brightness", s.brightness.toDouble())
            put("fontSize", s.fontSize.toDouble())
            put("useSerif", s.useSerif)
            put("showTranscription", s.showTranscription)
            put("ttsEnabled", s.ttsEnabled)
            put("volumeButtonsTurnPages", s.volumeButtonsTurnPages)
            put("autoHideTranslation", s.autoHideTranslation)
            put("autoAddWords", s.autoAddWords)
            put("translateOnTap", s.translateOnTap)
            put("autoTranslateDictToRu", s.autoTranslateDictToRu)
            put("dragSelectionMode", s.dragSelectionMode)
            put("useHeavyAiTranslator", s.useHeavyAiTranslator)
            put("useOnlineTranslator", s.useOnlineTranslator)
            put("literaryTranslationStyle", s.literaryTranslationStyle)
            put("aiIdleTimeoutMinutes", s.aiIdleTimeoutMinutes)
            put("isDarkMode", s.isDarkMode)
            put("bgThemeId", s.bgThemeId)
            put("customBgOverlayAlpha", s.customBgOverlayAlpha.toDouble())
            put("customBgLightText", s.customBgLightText)
            put("openLastBookOnStart", s.openLastBookOnStart)
            put("blurWordTranslation", s.blurWordTranslation)
            put("keepBookAudioAcrossBooks", s.keepBookAudioAcrossBooks)
            put("isScrollMode", s.isScrollMode)
            put("uiLanguage", s.uiLanguage)
            put("targetTranslationLang", s.targetTranslationLang.name)
            put("ttsSpeechRate", BookTtsAutoReader.getSpeechRate(context).toDouble())
        }
        val voicesObj = JSONObject()
        WordLang.entries.forEach { lang ->
            val vName = BookTtsAutoReader.getSelectedVoiceName(context, lang)
            if (!vName.isNullOrBlank()) voicesObj.put(lang.name, vName)
        }
        settingsObj.put("ttsVoices", voicesObj)
        root.put("settings", settingsObj)

        // 2. Избранные слова
        val favArr = JSONArray()
        FavoritesManager.getFavorites(context).forEach { item ->
            favArr.put(JSONObject().apply {
                put("word", item.word)
                put("lang", item.lang.name)
                put("transcription", item.transcription)
                put("nativeDefinition", item.nativeDefinition)
                put("russianTranslation", item.russianTranslation)
                put("bookTitle", item.bookTitle)
                put("addedAt", item.addedAt)
            })
        }
        root.put("favorites", favArr)

        // 3. Закладки-цитаты
        val bmArr = JSONArray()
        BookmarksManager.getBookmarks(context).forEach { bm ->
            bmArr.put(JSONObject().apply {
                put("id", bm.id)
                put("bookId", bm.bookId)
                put("bookTitle", bm.bookTitle)
                put("fullSentence", bm.fullSentence)
                put("highlightStart", bm.highlightStart)
                put("highlightEnd", bm.highlightEnd)
                put("charIndex", bm.charIndex)
                put("lang", bm.lang.name)
                put("createdAt", bm.createdAt)
            })
        }
        root.put("bookmarks", bmArr)

        // 4. Прогресс книг (по fingerprint, чтобы сработало даже на новом устройстве)
        val booksArr = JSONArray()
        BookManager.getBooks(context).forEachIndexed { idx, b ->
            booksArr.put(JSONObject().apply {
                put("id", b.id)
                put("title", b.title)
                put("fingerprint", b.fingerprint)
                put("currentCharIndex", b.currentCharIndex)
                put("anchorCharIndex", b.anchorCharIndex)
                put("orderIndex", idx)
            })
        }
        root.put("booksProgress", booksArr)

        return root.toString(2)
    }

    data class RestoreStats(
        val wordsAdded: Int,
        val bookmarksAdded: Int,
        val booksMatched: Int,
        val booksQueuedForFuture: Int
    )

    fun restoreFromBackupJson(context: Context, jsonStr: String): RestoreStats? {
        return try {
            val root = JSONObject(jsonStr)
            if (!root.has("backupVersion")) return null

            // 1. Восстанавливаем настройки
            val sObj = root.optJSONObject("settings")
            if (sObj != null) {
                val cur = SettingsManager.load(context)
                val restoredSettings = cur.copy(
                    brightness = sObj.optDouble("brightness", cur.brightness.toDouble()).toFloat(),
                    fontSize = sObj.optDouble("fontSize", cur.fontSize.toDouble()).toFloat(),
                    useSerif = sObj.optBoolean("useSerif", cur.useSerif),
                    showTranscription = sObj.optBoolean("showTranscription", cur.showTranscription),
                    ttsEnabled = sObj.optBoolean("ttsEnabled", cur.ttsEnabled),
                    volumeButtonsTurnPages = sObj.optBoolean("volumeButtonsTurnPages", cur.volumeButtonsTurnPages),
                    autoHideTranslation = sObj.optBoolean("autoHideTranslation", cur.autoHideTranslation),
                    autoAddWords = sObj.optBoolean("autoAddWords", cur.autoAddWords),
                    translateOnTap = sObj.optBoolean("translateOnTap", cur.translateOnTap),
                    autoTranslateDictToRu = sObj.optBoolean("autoTranslateDictToRu", cur.autoTranslateDictToRu),
                    dragSelectionMode = sObj.optBoolean("dragSelectionMode", cur.dragSelectionMode),
                    useHeavyAiTranslator = sObj.optBoolean("useHeavyAiTranslator", cur.useHeavyAiTranslator),
                    useOnlineTranslator = sObj.optBoolean("useOnlineTranslator", cur.useOnlineTranslator),
                    literaryTranslationStyle = sObj.optBoolean("literaryTranslationStyle", cur.literaryTranslationStyle),
                    aiIdleTimeoutMinutes = sObj.optInt("aiIdleTimeoutMinutes", cur.aiIdleTimeoutMinutes),
                    isDarkMode = sObj.optBoolean("isDarkMode", cur.isDarkMode),
                    bgThemeId = sObj.optString("bgThemeId", cur.bgThemeId),
                    customBgOverlayAlpha = sObj.optDouble("customBgOverlayAlpha", cur.customBgOverlayAlpha.toDouble()).toFloat(),
                    customBgLightText = sObj.optBoolean("customBgLightText", cur.customBgLightText),
                    openLastBookOnStart = sObj.optBoolean("openLastBookOnStart", cur.openLastBookOnStart),
                    blurWordTranslation = sObj.optBoolean("blurWordTranslation", cur.blurWordTranslation),
                    keepBookAudioAcrossBooks = sObj.optBoolean("keepBookAudioAcrossBooks", cur.keepBookAudioAcrossBooks),
                    isScrollMode = sObj.optBoolean("isScrollMode", cur.isScrollMode),
                    uiLanguage = sObj.optString("uiLanguage", cur.uiLanguage),
                    targetTranslationLang = TargetLang.fromString(sObj.optString("targetTranslationLang", cur.targetTranslationLang.name))
                )
                SettingsManager.save(context, restoredSettings)
                val savedRate = sObj.optDouble("ttsSpeechRate", 1.0).toFloat()
                BookTtsAutoReader.setSpeechRate(context, savedRate)
                val voicesObj = sObj.optJSONObject("ttsVoices")
                if (voicesObj != null) {
                    WordLang.entries.forEach { lang ->
                        val v = voicesObj.optString(lang.name, "")
                        if (v.isNotBlank()) BookTtsAutoReader.setSelectedVoiceName(context, lang, v)
                    }
                }
            }

            // 2. Восстанавливаем избранные слова (без дублей)
            var wordsAdded = 0
            val existingFavKeys = FavoritesManager.getFavorites(context).map { it.word.lowercase() }.toMutableSet()
            val favArr = root.optJSONArray("favorites")
            if (favArr != null) {
                for (i in (favArr.length() - 1) downTo 0) {
                    val o = favArr.getJSONObject(i)
                    val w = o.optString("word", "").trim()
                    if (w.isNotBlank() && w.lowercase() !in existingFavKeys) {
                        existingFavKeys.add(w.lowercase())
                        FavoritesManager.addOrUpdate(
                            context,
                            FavoriteWord(
                                word = w,
                                lang = WordLang.fromString(o.optString("lang", "EN")),
                                transcription = o.optString("transcription", ""),
                                nativeDefinition = o.optString("nativeDefinition", ""),
                                russianTranslation = o.optString("russianTranslation", ""),
                                bookTitle = o.optString("bookTitle", ""),
                                addedAt = o.optLong("addedAt", System.currentTimeMillis())
                            )
                        )
                        wordsAdded++
                    }
                }
            }

            // 3. Восстанавливаем закладки (без дублей по id/тексту)
            var bookmarksAdded = 0
            val existingBm = BookmarksManager.getBookmarks(context)
            val existingBmIds = existingBm.map { it.id }.toMutableSet()
            val existingBmHashes = existingBm.map { "${it.bookTitle}|${it.fullSentence}|${it.charIndex}" }.toMutableSet()
            val bmArr = root.optJSONArray("bookmarks")
            if (bmArr != null) {
                for (i in (bmArr.length() - 1) downTo 0) {
                    val o = bmArr.getJSONObject(i)
                    val bmId = o.optString("id", "")
                    val bTitle = o.optString("bookTitle", "")
                    val sentence = o.optString("fullSentence", "")
                    val cIdx = o.optInt("charIndex", 0)
                    val hash = "$bTitle|$sentence|$cIdx"
                    if (bmId !in existingBmIds && hash !in existingBmHashes && sentence.isNotBlank()) {
                        existingBmIds.add(bmId)
                        existingBmHashes.add(hash)
                        BookmarksManager.addBookmark(
                            context,
                            BookmarkItem(
                                id = bmId.ifBlank { UUID.randomUUID().toString() },
                                bookId = o.optString("bookId", ""),
                                bookTitle = bTitle,
                                fullSentence = sentence,
                                highlightStart = o.optInt("highlightStart", 0),
                                highlightEnd = o.optInt("highlightEnd", sentence.length),
                                charIndex = cIdx,
                                lang = WordLang.fromString(o.optString("lang", "EN")),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                        bookmarksAdded++
                    }
                }
            }

            // 4. Восстанавливаем прогресс чтения книг
            var booksMatched = 0
            var booksQueued = 0
            val currentBooks = BookManager.getBooks(context)
            val booksArr = root.optJSONArray("booksProgress")
            if (booksArr != null) {
                for (i in 0 until booksArr.length()) {
                    val o = booksArr.getJSONObject(i)
                    val oldId = o.optString("id", "")
                    val fp = o.optString("fingerprint", "")
                    val charPos = o.optInt("currentCharIndex", 0)
                    val anchorPos = o.optInt("anchorCharIndex", -1)

                    val localBook = currentBooks.firstOrNull {
                        (fp.isNotBlank() && it.fingerprint == fp) || (oldId.isNotBlank() && it.id == oldId)
                    }
                    if (localBook != null) {
                        val safePos = charPos.coerceIn(0, (localBook.totalLength - 1).coerceAtLeast(0))
                        BookManager.updateBookProgress(context, localBook.id, safePos)
                        if (anchorPos >= 0) {
                            BookManager.updateBookAnchor(context, localBook.id, anchorPos.coerceIn(0, (localBook.totalLength - 1).coerceAtLeast(0)))
                        }
                        if (oldId.isNotBlank() && oldId != localBook.id) {
                            BookmarksManager.rebindBookId(context, oldId, localBook.id, localBook.title)
                        }
                        booksMatched++
                    } else if (fp.isNotBlank()) {
                        // Если книга ещё не загружена на это устройство — кладём в историю, чтобы подхватилась при импорте!
                        BookManager.queueRestoredProgress(context, fp, charPos, oldId)
                        booksQueued++
                    }
                }
            }

            RestoreStats(wordsAdded, bookmarksAdded, booksMatched, booksQueued)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
