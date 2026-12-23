package com.example.paperreader.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import android.provider.OpenableColumns
import android.util.JsonReader
import android.util.JsonToken
import com.example.paperreader.AppConfig
import java.io.File
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

data class DbWordRecord(
    val word: String,
    val lang: WordLang,
    val transcription: String,
    val pinyinRaw: String,
    val nativeDef: String,
    val ruTrans: String
)

/**
 * Управляет вшитой базой словарей (prebuilt_dicts.db) из assets/prebuilt_dicts.db.zip.
 * При повышении PREBUILT_DB_VERSION старая вшитая база автоматически заменяется новой.
 */
object PrebuiltDictManager {
    const val PREBUILT_DB_VERSION = 1
    private const val PREBUILT_DB_NAME = "prebuilt_dicts.db"
    private const val PREFS_NAME = AppConfig.PREFS_DB_META
    private const val KEY_INSTALLED_VERSION = "prebuilt_installed_version"

    private var readOnlyDb: SQLiteDatabase? = null

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val installedVer = prefs.getInt(KEY_INSTALLED_VERSION, 0)
        val dbFile = context.getDatabasePath(PREBUILT_DB_NAME)

        if (!dbFile.exists() || dbFile.length() < 50_000L || installedVer < PREBUILT_DB_VERSION) {
            close()
            try {
                val assetList = context.assets.list("") ?: emptyArray()
                if ("prebuilt_dicts.db.zip" in assetList) {
                    dbFile.parentFile?.mkdirs()
                    if (dbFile.exists()) dbFile.delete()
                    File(dbFile.absolutePath + "-wal").delete()
                    File(dbFile.absolutePath + "-shm").delete()

                    context.assets.open("prebuilt_dicts.db.zip").use { rawIn ->
                        ZipInputStream(rawIn).use { zip ->
                            var entry = zip.nextEntry
                            while (entry != null) {
                                if (!entry.isDirectory && entry.name.endsWith(".db")) {
                                    dbFile.outputStream().use { out ->
                                        zip.copyTo(out, bufferSize = 65536)
                                    }
                                    break
                                }
                                entry = zip.nextEntry
                            }
                        }
                    }
                    if (dbFile.exists() && dbFile.length() > 50_000L) {
                        prefs.edit().putInt(KEY_INSTALLED_VERSION, PREBUILT_DB_VERSION).apply()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun getDb(context: Context): SQLiteDatabase? {
        if (readOnlyDb?.isOpen == true) return readOnlyDb
        val dbFile = context.getDatabasePath(PREBUILT_DB_NAME)
        if (!dbFile.exists() || dbFile.length() < 50_000L) return null
        return try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
                .also { readOnlyDb = it }
        } catch (_: Exception) {
            null
        }
    }

    fun getWordCount(context: Context): Int {
        val db = getDb(context) ?: return 0
        return try {
            db.rawQuery("SELECT COUNT(*) FROM dictionary", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        } catch (_: Exception) {
            0
        }
    }

    fun findWord(context: Context, cleanKey: String, lang: WordLang): DbWordRecord? {
        val db = getDb(context) ?: return null
        return try {
            db.rawQuery(
                "SELECT word, lang, transcription, pinyin_raw, native_def, ru_trans FROM dictionary WHERE word = ? AND lang = ? LIMIT 1",
                arrayOf(cleanKey, lang.name)
            ).use { c ->
                if (c.moveToFirst()) {
                    DbWordRecord(
                        word = c.getString(0),
                        lang = WordLang.fromString(c.getString(1)),
                        transcription = c.getString(2).orEmpty(),
                        pinyinRaw = c.getString(3).orEmpty(),
                        nativeDef = c.getString(4).orEmpty(),
                        ruTrans = c.getString(5).orEmpty()
                    )
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun existsZhWord(context: Context, word: String): Boolean {
        val db = getDb(context) ?: return false
        return try {
            db.rawQuery(
                "SELECT 1 FROM dictionary WHERE word = ? AND lang = 'ZH' LIMIT 1",
                arrayOf(word)
            ).use { c -> c.moveToFirst() }
        } catch (_: Exception) {
            false
        }
    }

    fun close() {
        try {
            readOnlyDb?.close()
        } catch (_: Exception) {
        }
        readOnlyDb = null
    }
}

/**
 * Пользовательская база словарей (user_dicts.db).
 * Никогда не удаляется при обновлениях приложения.
 */
class UserDictDb(private val appContext: Context) : SQLiteOpenHelper(appContext, "user_dicts.db", null, 1) {

    companion object {
        const val DICT_PARSER_VERSION = 1
        private const val PREFS_NAME = AppConfig.PREFS_DB_META
        private const val KEY_USER_PARSER_VER = "user_dict_parser_ver"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE dictionary (
                word TEXT NOT NULL,
                lang TEXT NOT NULL,
                transcription TEXT,
                pinyin_raw TEXT,
                native_def TEXT,
                ru_trans TEXT,
                PRIMARY KEY (word, lang)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Запрещено делать DROP TABLE — только безопасные миграции через ALTER TABLE
    }

    fun shouldSuggestReimport(): Boolean {
        if (getUserWordCount() == 0) return false
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedVer = prefs.getInt(KEY_USER_PARSER_VER, DICT_PARSER_VERSION)
        return savedVer < DICT_PARSER_VERSION
    }

    fun dismissReimportNotice() {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_USER_PARSER_VER, DICT_PARSER_VERSION)
            .apply()
    }

    fun getPrebuiltWordCount(): Int = PrebuiltDictManager.getWordCount(appContext)

    fun getUserWordCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM dictionary", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun clearAll() {
        writableDatabase.delete("dictionary", null, null)
        dismissReimportNotice()
    }

    fun findWord(wordKey: String, lang: WordLang): DbWordRecord? {
        val cleanKey = if (lang == WordLang.EN) wordKey.trim().lowercase() else wordKey.trim()
        val prebuiltRec = PrebuiltDictManager.findWord(appContext, cleanKey, lang)
        var userRec: DbWordRecord? = null

        readableDatabase.rawQuery(
            "SELECT word, lang, transcription, pinyin_raw, native_def, ru_trans FROM dictionary WHERE word = ? AND lang = ? LIMIT 1",
            arrayOf(cleanKey, lang.name)
        ).use { c ->
            if (c.moveToFirst()) {
                userRec = DbWordRecord(
                    word = c.getString(0),
                    lang = WordLang.fromString(c.getString(1)),
                    transcription = c.getString(2).orEmpty(),
                    pinyinRaw = c.getString(3).orEmpty(),
                    nativeDef = c.getString(4).orEmpty(),
                    ruTrans = c.getString(5).orEmpty()
                )
            }
        }

        if (prebuiltRec == null) return userRec
        if (userRec == null) return prebuiltRec

        // Объединяем данные из вшитой и пользовательской баз
        val mergedNative = listOf(prebuiltRec.nativeDef, userRec.nativeDef)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("; ")
        val mergedRu = listOf(prebuiltRec.ruTrans, userRec.ruTrans)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("; ")

        return DbWordRecord(
            word = prebuiltRec.word,
            lang = lang,
            transcription = userRec.transcription.ifBlank { prebuiltRec.transcription },
            pinyinRaw = userRec.pinyinRaw.ifBlank { prebuiltRec.pinyinRaw },
            nativeDef = mergedNative,
            ruTrans = mergedRu
        )
    }

    fun existsZhWord(word: String): Boolean {
        if (PrebuiltDictManager.existsZhWord(appContext, word)) return true
        readableDatabase.rawQuery(
            "SELECT 1 FROM dictionary WHERE word = ? AND lang = 'ZH' LIMIT 1",
            arrayOf(word)
        ).use { c ->
            return c.moveToFirst()
        }
    }

    private fun getFileName(context: Context, uri: Uri): String {
        var name = ""
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) name = cursor.getString(idx)
        }
        return name.lowercase()
    }

    fun importFromUri(context: Context, uri: Uri): Int {
        val fileName = getFileName(context, uri)
        val db = writableDatabase
        var importedCount = 0

        val insertIgnoreSql = """
        INSERT OR IGNORE INTO dictionary (word, lang, transcription, pinyin_raw, native_def, ru_trans)
VALUES (?, ?, '', '', '', '')
""".trimIndent()
        val updateMergeSql = """
UPDATE dictionary SET
transcription = CASE WHEN ? != '' THEN ? ELSE transcription END,
pinyin_raw = CASE WHEN ? != '' THEN ? ELSE pinyin_raw END,
native_def = CASE
WHEN ? = '' THEN native_def
WHEN native_def = '' THEN ?
ELSE native_def || '; ' || ?
END,
ru_trans = CASE
WHEN ? = '' THEN ru_trans
WHEN ru_trans = '' THEN ?
ELSE ru_trans || '; ' || ?
END
WHERE word = ? AND lang = ?
""".trimIndent()
        db.beginTransaction()
        try {
            val insertStmt = db.compileStatement(insertIgnoreSql)
            val updateStmt = db.compileStatement(updateMergeSql)
            fun bindAndInsert(rec: DbWordRecord) {
                insertStmt.clearBindings()
                insertStmt.bindString(1, rec.word)
                insertStmt.bindString(2, rec.lang.name)
                insertStmt.executeInsert()
                updateStmt.clearBindings()
                updateStmt.bindString(1, rec.transcription)
                updateStmt.bindString(2, rec.transcription)
                updateStmt.bindString(3, rec.pinyinRaw)
                updateStmt.bindString(4, rec.pinyinRaw)
                updateStmt.bindString(5, rec.nativeDef)
                updateStmt.bindString(6, rec.nativeDef)
                updateStmt.bindString(7, rec.nativeDef)
                updateStmt.bindString(8, rec.ruTrans)
                updateStmt.bindString(9, rec.ruTrans)
                updateStmt.bindString(10, rec.ruTrans)
                updateStmt.bindString(11, rec.word)
                updateStmt.bindString(12, rec.lang.name)
                updateStmt.executeUpdateDelete()
                importedCount++
            }
            if (fileName.endsWith(".json")) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    JsonReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                        reader.isLenient = true
                        when (reader.peek()) {
                            JsonToken.BEGIN_ARRAY -> {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    val rec = parseChineseArrayItem(reader)
                                    if (rec != null) bindAndInsert(rec)
                                }
                                reader.endArray()
                            }
                            JsonToken.BEGIN_OBJECT -> {
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    val topKey = reader.nextName()
                                    if (topKey.equals("synset", ignoreCase = true) && reader.peek() == JsonToken.BEGIN_OBJECT) {
                                        reader.beginObject()
                                        while (reader.hasNext()) {
                                            reader.nextName()
                                            parseSynsetObject(reader).forEach { bindAndInsert(it) }
                                        }
                                        reader.endObject()
                                    } else {
                                        val rec = readJsonValueForKey(reader, topKey)
                                        if (rec != null) bindAndInsert(rec)
                                    }
                                }
                                reader.endObject()
                            }
                            else -> reader.skipValue()
                        }
                    }
                }
            } else {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.useLines { lines ->
                    for (rawLine in lines) {
                        val line = rawLine.trim()
                        if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue
                        val rec = parseTextLine(line) ?: continue
                        bindAndInsert(rec)
                    }
                }
            }
            db.setTransactionSuccessful()
            dismissReimportNotice()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            db.endTransaction()
        }
        return importedCount
    }
    private fun parseSynsetObject(reader: JsonReader): List<DbWordRecord> {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return emptyList()
        }
        val words = mutableListOf<String>()
        val glossParts = mutableListOf<String>()

        reader.beginObject()
        while (reader.hasNext()) {
            val keyName = reader.nextName().lowercase()
            when (keyName) {
                "word", "words", "lemma" -> {
                    when (reader.peek()) {
                        JsonToken.BEGIN_ARRAY -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                if (reader.peek() == JsonToken.STRING) words.add(reader.nextString().trim())
                                else reader.skipValue()
                            }
                            reader.endArray()
                        }
                        JsonToken.STRING -> words.add(reader.nextString().trim())
                        else -> reader.skipValue()
                    }
                }
                "gloss", "definition", "meaning", "def", "text" -> {
                    when (reader.peek()) {
                        JsonToken.STRING -> glossParts.add(reader.nextString().trim())
                        JsonToken.BEGIN_ARRAY -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                if (reader.peek() == JsonToken.STRING) glossParts.add(reader.nextString().trim())
                                else reader.skipValue()
                            }
                            reader.endArray()
                        }
                        else -> reader.skipValue()
                    }
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        val fullGloss = glossParts.filter { it.isNotBlank() }.joinToString("; ")
        if (words.isEmpty() || fullGloss.isBlank()) return emptyList()

        return words.mapNotNull { raw ->
            val clean = raw.lowercase().replace('_', ' ').trim()
            if (clean.isBlank()) null
            else DbWordRecord(clean, WordLang.EN, "", "", fullGloss, "")
        }
    }
    private fun parseChineseArrayItem(reader: JsonReader): DbWordRecord? {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }
        var wordText = ""
        var pinyinText = ""
        var explanationText = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName().lowercase()) {
                "ci", "word", "idiom" -> {
                    if (reader.peek() == JsonToken.STRING) wordText = reader.nextString().trim()
                    else reader.skipValue()
                }
                "pinyin" -> {
                    if (reader.peek() == JsonToken.STRING) pinyinText = reader.nextString().trim()
                    else reader.skipValue()
                }
                "explanation", "definition", "meaning" -> {
                    if (reader.peek() == JsonToken.STRING) explanationText = reader.nextString().trim()
                    else reader.skipValue()
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        if (wordText.isBlank()) return null
        val cleanDef = explanationText.replace(Regex("\\s*\\n\\s*"), " ").trim()
        return DbWordRecord(
            word = wordText,
            lang = WordLang.ZH,
            transcription = pinyinText,
            pinyinRaw = pinyinText,
            nativeDef = cleanDef,
            ruTrans = ""
        )
    }
    private fun readJsonValueForKey(reader: JsonReader, rawKey: String): DbWordRecord? {
        val cleanWord = rawKey.trim()
        val lang = DictionaryEngine.detectLanguage(cleanWord)
        if (lang == WordLang.UNKNOWN) {
            reader.skipValue()
            return null
        }
        val key = if (lang == WordLang.EN) cleanWord.lowercase() else cleanWord
        return if (reader.peek() == JsonToken.STRING) {
            val def = reader.nextString().trim()
            if (def.isBlank()) null else DbWordRecord(key, lang, "", "", def, "")
        } else {
            reader.skipValue()
            null
        }
    }
    private fun parseTextLine(line: String): DbWordRecord? {
        if (line.contains('\t')) {
            val parts = line.split('\t')
            if (parts.size >= 2) {
                val rawWord = parts[0].trim()
                val lang = DictionaryEngine.detectLanguage(rawWord)
                if (lang == WordLang.UNKNOWN) return null
                val key = if (lang == WordLang.EN) rawWord.lowercase() else rawWord
                val trans = parts.getOrNull(1)?.trim().orEmpty()
                val nativeDef = if (parts.size >= 4) parts[2].trim() else ""
                val ruTrans = if (parts.size >= 4) parts[3].trim() else parts.getOrNull(2)?.trim().orEmpty()
                return DbWordRecord(key, lang, trans, if (lang == WordLang.ZH) trans else "", nativeDef, ruTrans)
            }
        }
        val cedictRegex = Regex("^\\S+\\s+(\\S+)\\s+\\[([^\\]]+)\\]\\s+/(.+)/$")
        val match = cedictRegex.find(line)
        if (match != null) {
            val simplified = match.groupValues[1]
            val pinyin = match.groupValues[2]
            val defs = match.groupValues[3].replace("/", "; ")
            return DbWordRecord(simplified, WordLang.ZH, pinyin, pinyin, "", defs)
        }
        return null
    }
}