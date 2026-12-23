package com.example.paperreader

import com.example.paperreader.audio.AudioPlaylistManager
import com.example.paperreader.audio.AudioTrackItem
import com.example.paperreader.data.DictionaryEngine
import com.example.paperreader.data.FavoriteExporter
import com.example.paperreader.data.FavoriteWord
import com.example.paperreader.data.TargetLang
import com.example.paperreader.data.WordLang
import com.example.paperreader.reader.BookManager
import com.example.paperreader.reader.cleanHtmlTags
import com.example.paperreader.reader.extractCleanGlobalSentence
import com.example.paperreader.reader.extractSentenceWithBounds
import com.example.paperreader.reader.findWordBounds
import com.example.paperreader.reader.isChapterHeadingLine
import com.example.paperreader.reader.mapDisplayPosToRaw
import com.example.paperreader.reader.mapRawPosToDisplay
import com.example.paperreader.reader.replaceImgTagsWithPlaceholder
import com.example.paperreader.reader.snapRangeToWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaperReaderLogicTest {

    // 1. Определение языка текста (EN, ZH, RU, DE, JA)
    @Test
    fun detectLanguage_recognizesAllSupportedLanguages() {
        assertEquals(WordLang.EN, DictionaryEngine.detectLanguage("The quick brown fox jumps over the lazy dog."))
        assertEquals(WordLang.RU, DictionaryEngine.detectLanguage("Привет, как продвигается чтение книги?"))
        assertEquals(WordLang.ZH, DictionaryEngine.detectLanguage("今天天气很好，我们去读书吧。"))
        assertEquals(WordLang.DE, DictionaryEngine.detectLanguage("Das ist ein schönes Buch über die Geschichte."))
        assertEquals(WordLang.JA, DictionaryEngine.detectLanguage("これは日本語の本です。"))
        assertEquals(WordLang.UNKNOWN, DictionaryEngine.detectLanguage("12345 !!!"))
    }

    // 2. Умный фильтр клика по целевому языку перевода
    @Test
    fun isTargetLanguageWord_filtersTargetLanguageCorrectly() {
        assertTrue(DictionaryEngine.isTargetLanguageWord("книга", TargetLang.RU))
        assertFalse(DictionaryEngine.isTargetLanguageWord("book", TargetLang.RU))

        assertTrue(DictionaryEngine.isTargetLanguageWord("book", TargetLang.EN))
        assertFalse(DictionaryEngine.isTargetLanguageWord("книга", TargetLang.EN))
    }

    // 3. Пиньинь и тоны (числовые и диакритические)
    @Test
    fun parsePinyinSyllables_convertsNumericAndMarkedTones() {
        val numeric = DictionaryEngine.parsePinyinSyllables("ni3 hao3 ma5")
        assertEquals(3, numeric.size)
        assertEquals("nǐ" to 3, numeric[0].text to numeric[0].tone)
        assertEquals("hǎo" to 3, numeric[1].text to numeric[1].tone)
        assertEquals("ma" to 5, numeric[2].text to numeric[2].tone)

        val marked = DictionaryEngine.parsePinyinSyllables("zhōng guó")
        assertEquals(2, marked.size)
        assertEquals("zhōng" to 1, marked[0].text to marked[0].tone)
        assertEquals("guó" to 2, marked[1].text to marked[1].tone)
    }

    // 4. Выделение слов при тапе (включая апострофы, дефисы и отскок от пунктуации)
    @Test
    fun findWordBounds_handlesHyphensApostrophesAndPunctuation() {
        val text = "It's a well-known fact, right?"

        // Клик по "It's"
        val r1 = findWordBounds(text, 1)
        assertNotNull(r1)
        assertEquals("It's", text.substring(r1!!.first, r1.last + 1))

        // Клик по составному слову "well-known"
        val r2 = findWordBounds(text, 10)
        assertNotNull(r2)
        assertEquals("well-known", text.substring(r2!!.first, r2.last + 1))

        // Клик по запятой после "fact" примагничивается к слову "fact"
        val commaIdx = text.indexOf(',')
        val r3 = findWordBounds(text, commaIdx)
        assertNotNull(r3)
        assertEquals("fact", text.substring(r3!!.first, r3.last + 1))

        // Клик в пробел возвращает null
        assertNull(findWordBounds(text, 4))
    }

    // 5. Извлечение границ предложения и очистка служебных тегов
    @Test
    fun extractSentence_returnsExactBoundsAndCleansMarkup() {
        val raw = "First sentence. <<<H>>>Chapter One<<<H>>> Second <<<I>>>italic<<<I>>> sentence! Third."
        val wordPos = raw.indexOf("italic")
        val cleanSentence = extractCleanGlobalSentence(raw, wordPos, wordPos + 6)
        assertEquals("Chapter One Second italic sentence!", cleanSentence)

        val simple = "Hello world. How are you doing today? Fine."
        val qStart = simple.indexOf("are")
        val (sentence, relRange) = extractSentenceWithBounds(simple, qStart, qStart + 3)
        assertEquals("How are you doing today?", sentence)
        assertEquals("are", sentence.substring(relRange.first, relRange.last + 1))
    }

    // 6. Точность маппинга координат между сырым текстом (с тегами) и экранным текстом
    @Test
    fun displayRawPosMapping_isSymmetricWithMarkupAndImages() {
        val raw = "Start <<<I>>>bold-italic<<<I>>> and <<<IMG:cover.jpg>>> end."
        val display = replaceImgTagsWithPlaceholder(raw)
            .replace("<<<I>>>", "")

        val targetWord = "end"
        val rawPos = raw.indexOf(targetWord)
        val dispPos = display.indexOf(targetWord)

        assertEquals(dispPos, mapRawPosToDisplay(raw, rawPos))
        assertEquals(rawPos, mapDisplayPosToRaw(raw, dispPos))
    }

    // 7. Очистка HTML и защита от незакрытых тегов курсива/жирного в EPUB/FB2
    @Test
    fun cleanHtmlTags_closesUnclosedFormattingTagsPerLine() {
        val lt = "\u003C"
        val gt = "\u003E"
        val tagI = "\u003C\u003C\u003CI\u003E\u003E\u003E"

        val brokenHtml = "${lt}p${gt}${lt}i${gt}Unclosed italic line${lt}/p${gt}${lt}p${gt}Normal second paragraph${lt}/p${gt}"
        val cleaned = cleanHtmlTags(brokenHtml)
        val lines = cleaned.lines()

        assertEquals(2, lines.size)
        assertEquals("${tagI}Unclosed italic line${tagI}", lines[0])
        assertEquals("Normal second paragraph", lines[1])
    }

    // 8. Определение заголовков глав и отсеивание обычных предложений
    @Test
    fun isChapterHeadingLine_detectsHeadingsAndRejectsProse() {
        val lt = "\u003C"
        val gt = "\u003E"

        assertTrue(isChapterHeadingLine("Chapter 12: The Return"))
        assertTrue(isChapterHeadingLine("Глава IV. Путь домой"))
        assertTrue(isChapterHeadingLine("第15章 新的开始"))
        assertTrue(isChapterHeadingLine("${gt}${gt} Пролог ${lt}${lt}"))

        // Длинные строки или строки с запятыми не должны попадать в оглавление
        assertFalse(isChapterHeadingLine("Chapter 1, as we all know, was very long."))
        assertFalse(isChapterHeadingLine("He walked slowly down the dark street toward the old castle."))
    }

    // 9. Натуральная сортировка аудиотреков ("Глава 2" перед "Глава 10")
    @Test
    fun audioPlaylist_naturalSortOrdersChaptersProperly() {
        val unsorted = listOf(
            AudioTrackItem("uri://10", "Глава 10"),
            AudioTrackItem("uri://2", "Глава 2"),
            AudioTrackItem("uri://1", "Глава 1")
        )
        assertFalse(AudioPlaylistManager.isSortedByName(unsorted))

        val sorted = listOf(
            AudioTrackItem("uri://1", "Глава 1"),
            AudioTrackItem("uri://2", "Глава 2"),
            AudioTrackItem("uri://10", "Глава 10")
        )
        assertTrue(AudioPlaylistManager.isSortedByName(sorted))
    }

    // 10. Отпечаток книги и экспорт в Anki без HTML-тегов и технических заглушек
    @Test
    fun bookFingerprintAndAnkiExport_workCleanly() {
        val fp1 = BookManager.computeFingerprint("Sample book content for testing fingerprint stability.")
        val fp2 = BookManager.computeFingerprint("Sample book content for testing fingerprint stability.")
        assertEquals(fp1, fp2)

        val words = listOf(
            FavoriteWord(
                word = "ephemeral",
                lang = WordLang.EN,
                transcription = "[ɪˈfemərəl]",
                nativeDefinition = "<b>Lasting</b> for a very short time",
                russianTranslation = "мимолётный, недолговечный",
                bookTitle = "Test Book"
            ),
            FavoriteWord(
                word = "unknownword",
                lang = WordLang.EN,
                transcription = "",
                nativeDefinition = "Толковое определение отсутствует в базе словаря.",
                russianTranslation = "Перевод не найден",
                bookTitle = "Test Book"
            )
        )

        val anki = FavoriteExporter.formatAsAnki(words)
        assertTrue(anki.startsWith("#separator:tab\n#html:false\n"))
        assertFalse(anki.contains("<b>"))
        assertFalse(anki.contains("Толковое определение отсутствует"))
        assertTrue(anki.contains("ephemeral [ɪˈfemərəl]\tмимолётный, недолговечный — Lasting for a very short time [Test Book]"))
    }
}
