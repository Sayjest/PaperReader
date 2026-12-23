package com.example.paperreader.reader

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.example.paperreader.data.DictionaryEngine
import java.io.File
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

data class BookPage(val text: String, val startCharIndex: Int)

data class ScrollBlock(val text: String, val startCharIndex: Int)

object PageCache {
    private var lastKey: String = ""
    private var cachedPages: List<BookPage> = emptyList()

    fun get(context: Context, key: String): List<BookPage>? {
        if (key == lastKey && cachedPages.isNotEmpty()) return cachedPages
        val file = getCacheFile(context, key)
        if (!file.exists()) return null
        return try {
            val loaded = mutableListOf<BookPage>()
            file.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val sep = line.indexOf('|')
                    if (sep > 0) {
                        val start = line.substring(0, sep).toIntOrNull() ?: 0
                        val unescapedText = line.substring(sep + 1).replace("\\n", "\n").replace("\\\\", "\\")
                        loaded.add(BookPage(unescapedText, start))
                    }
                }
            }
            if (loaded.isNotEmpty()) {
                lastKey = key
                cachedPages = loaded
                loaded
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun put(context: Context, key: String, pages: List<BookPage>) {
        lastKey = key
        cachedPages = pages
        try {
            val file = getCacheFile(context, key)
            file.bufferedWriter().use { out ->
                pages.forEach { page ->
                    val escapedText = page.text.replace("\\", "\\\\").replace("\n", "\\n")
                    out.write("${page.startCharIndex}|$escapedText\n")
                }
            }
        } catch (_: Exception) {
        }
    }

    fun clearForBook(context: Context, bookId: String) {
        if (lastKey.contains(bookId)) {
            lastKey = ""
            cachedPages = emptyList()
        }
        val dir = File(context.filesDir, "page_cache")
        dir.listFiles()?.filter { it.name.contains(bookId) }?.forEach { it.delete() }
    }

    private fun getCacheFile(context: Context, key: String): File {
        val dir = File(context.filesDir, "page_cache").apply { mkdirs() }
        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "$safeName.cache")
    }
}

fun findWordBounds(text: String, pos: Int): IntRange? {
    if (text.isEmpty() || pos !in text.indices) return null
    fun isWordChar(c: Char): Boolean {
        val code = c.code
        return c.isLetterOrDigit() ||
                code in 0x4E00..0x9FFF ||
                code in 0x3400..0x4DBF ||
                code in 0x3040..0x30FF
    }
    var targetPos = pos
    if (!isWordChar(text[targetPos]) && !text[targetPos].isWhitespace()) {
        if (targetPos > 0 && isWordChar(text[targetPos - 1])) {
            targetPos -= 1
        } else {
            var right = targetPos + 1
            while (right <= text.lastIndex && text[right] != '\n' && !isWordChar(text[right])) {
                right++
            }
            if (right <= text.lastIndex && text[right] != '\n' && isWordChar(text[right])) {
                targetPos = right
            } else {
                var left = targetPos - 1
                while (left >= 0 && text[left] != '\n' && !isWordChar(text[left])) {
                    left--
                }
                if (left >= 0 && text[left] != '\n' && isWordChar(text[left])) {
                    targetPos = left
                } else {
                    return null
                }
            }
        }
    }
    val ch = text[targetPos]
    val code = ch.code
    if (code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF) {
        for (wordLen in 4 downTo 2) {
            val minStart = (targetPos - wordLen + 1).coerceAtLeast(0)
            val maxStart = targetPos.coerceAtMost(text.length - wordLen)
            for (s in minStart..maxStart) {
                val candidate = text.substring(s, s + wordLen)
                if (candidate.all { it.code in 0x4E00..0x9FFF || it.code in 0x3400..0x4DBF }) {
                    if (DictionaryEngine.wordExistsInDb(candidate)) {
                        return s..(s + wordLen - 1)
                    }
                }
            }
        }
        return targetPos..targetPos
    }
    if (!isWordChar(ch)) return null
    var start = targetPos
    while (start > 0 && (isWordChar(text[start - 1]) || ((text[start - 1] == '\'' || text[start - 1] == '’' || text[start - 1] == '-') && start - 2 >= 0 && isWordChar(text[start - 2])))) {
        start--
    }
    var end = targetPos
    while (end < text.lastIndex && (isWordChar(text[end + 1]) || ((text[end + 1] == '\'' || text[end + 1] == '’' || text[end + 1] == '-') && end + 2 <= text.lastIndex && isWordChar(text[end + 2])))) {
        end++
    }
    return start..end
}

fun snapRangeToWords(text: String, rawRange: IntRange): IntRange {
    if (text.isEmpty()) return rawRange
    val s = rawRange.first.coerceIn(0, text.lastIndex)
    val e = rawRange.last.coerceIn(s, text.lastIndex)

    fun isZh(c: Char): Boolean = c.code in 0x4E00..0x9FFF || c.code in 0x3400..0x4DBF

    val snappedStart = if (isZh(text[s])) s else (findWordBounds(text, s)?.first ?: s)
    var snappedEnd = if (isZh(text[e])) e else (findWordBounds(text, e)?.last ?: e)

    val trailingPunct = setOf('.', '!', '?', '。', '！', '？', '\'', '’', '"', '”', ',', ';', ':', '，', '、', '」', '』')
    while (snappedEnd + 1 <= text.lastIndex && text[snappedEnd + 1] in trailingPunct) {
        snappedEnd++
    }
    return snappedStart..snappedEnd
}

fun extractSentenceWithBounds(text: String, selStart: Int, selEndExclusive: Int): Pair<String, IntRange> {
    val delimiters = setOf('.', '!', '?', '。', '！', '？', '\n')
    var start = selStart.coerceIn(0, text.length)
    while (start > 0 && text[start - 1] !in delimiters) start--
    while (start < selStart && text[start].isWhitespace()) start++
    var end = (selEndExclusive - 1).coerceIn(start, (text.length - 1).coerceAtLeast(0))
    while (end < text.lastIndex && text[end] !in delimiters) end++
    val endExclusive = (end + 1).coerceAtMost(text.length)
    val sentence = text.substring(start, endExclusive).trim()
    val relStart = (selStart - start).coerceIn(0, sentence.length)
    val relEnd = (selEndExclusive - start - 1).coerceIn(relStart, (sentence.length - 1).coerceAtLeast(0))
    return sentence to (relStart..relEnd)
}

fun extractCleanGlobalSentence(fullText: String, selStart: Int, selEndExclusive: Int): String {
    val rawSentence = extractSentenceWithBounds(fullText, selStart, selEndExclusive).first
    return replaceImgTagsWithPlaceholder(rawSentence)
        .replace(IMG_PLACEHOLDER, " ")
        .replace("<<<H>>>", " ")
        .replace("<<<I>>>", "")
        .replace("<<<B>>>", "")
        .replace("\u000C", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

suspend fun exactPaginate(
    text: String,
    textMeasurer: TextMeasurer,
    style: TextStyle,
    maxWidthPx: Int,
    maxHeightPx: Int
): List<BookPage> {
    val result = ArrayList<BookPage>()
    var cursor = 0
    val len = text.length
    val constraints = Constraints(maxWidth = maxWidthPx)
    val sampleLayout = textMeasurer.measure(AnnotatedString("Ag你好\nAg你好"), style = style, constraints = constraints)
    val singleLineHeight = (sampleLayout.size.height / 2).coerceAtLeast(20)
    val safeMaxHeight = (maxHeightPx - 26).coerceAtLeast(60)
    val approxChars = ((safeMaxHeight / singleLineHeight) * (maxWidthPx / (style.fontSize.value * 0.55f)))
        .toInt()
        .coerceIn(150, 12000)

    fun isCjkChar(c: Char): Boolean {
        val code = c.code
        return code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF ||
                code in 0x3040..0x30FF || code in 0xAC00..0xD7AF
    }

    fun isNonCjkWordChar(c: Char): Boolean {
        return !isCjkChar(c) && (c.isLetterOrDigit() || c == '\'' || c == '’' || c == '-')
    }

    val closingPunctuation = setOf(
        '.', ',', '!', '?', ';', ':', '…',
        '"', '\'', '”', '’', '»', ')', ']', '}',
        '—', '–', '-',
        '。', '，', '！', '？', '；', '：', '、', '」', '』', '）', '】', '》'
    )

    val ctx = currentCoroutineContext()
    var pageCounter = 0

    while (cursor < len) {
        if (!ctx.isActive) return emptyList()
        if (++pageCounter % 25 == 0) kotlinx.coroutines.yield()

        while (cursor < len && (text[cursor].isWhitespace() || text[cursor] == '\u000C')) {
            cursor++
        }
        if (cursor >= len) break

        var low = (cursor + 1).coerceAtMost(len)
        var high = (cursor + (approxChars * 1.45).toInt()).coerceAtMost(len)
        val nextPageBreak = text.indexOf('\u000C', cursor)
        var hitManualBreak = false
        if (nextPageBreak in cursor until high) {
            high = nextPageBreak
            hitManualBreak = true
        }

        var bestEnd = low
        while (low <= high) {
            val mid = (low + high) / 2
            val rawSlice = text.substring(cursor, mid)
            // Быстрая очистка маркеров для замера высоты без тяжёлого AnnotatedString на каждом шаге
            val fastMeasureText = replaceImgTagsWithPlaceholder(rawSlice)
                .replace("<<<H>>>", "")
                .replace("<<<I>>>", "")
                .replace("<<<B>>>", "")
            val measuredHeight = textMeasurer.measure(
                AnnotatedString(fastMeasureText),
                style = style,
                constraints = constraints
            ).size.height
            if (measuredHeight <= safeMaxHeight) {
                bestEnd = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }

        var finalEnd = bestEnd
        if (!(hitManualBreak && finalEnd == nextPageBreak) && finalEnd < len) {
            val prevChar = text[finalEnd - 1]
            val nextChar = text[finalEnd]

            val breaksNonCjkWord = isNonCjkWordChar(prevChar) && isNonCjkWordChar(nextChar)
            val orphansClosingPunct = nextChar in closingPunctuation
            val leavesOpeningPunct = prevChar in setOf('«', '“', '"', '\'', '(', '[', '{', '—', '–')

            if (breaksNonCjkWord || orphansClosingPunct || leavesOpeningPunct) {
                var brk = finalEnd - 1
                while (brk > cursor + 10 && !text[brk].isWhitespace()) {
                    brk--
                }
                if (brk > cursor + 10 && text[brk].isWhitespace()) {
                    finalEnd = brk + 1
                }
            }
        }

        val pageSlice = text.substring(cursor, finalEnd).replace("\u000C", "").trim()
        if (pageSlice.isNotEmpty()) {
            result.add(BookPage(pageSlice, cursor))
        }
        cursor = finalEnd
    }
    return result.ifEmpty { listOf(BookPage(text.replace("\u000C", ""), 0)) }
}


private const val IMG_PLACEHOLDER = "[ Изображение ]"

fun replaceImgTagsWithPlaceholder(raw: String): String {
    if (!raw.contains("<<<IMG:")) return raw
    val sb = StringBuilder(raw.length)
    var idx = 0
    while (idx < raw.length) {
        val start = raw.indexOf("<<<IMG:", idx)
        if (start < 0) {
            sb.append(raw, idx, raw.length)
            break
        }
        sb.append(raw, idx, start)
        val end = raw.indexOf(">>>", start + 7)
        if (end >= 0) {
            sb.append(IMG_PLACEHOLDER)
            idx = end + 3
        } else {
            sb.append(raw, start, raw.length)
            break
        }
    }
    return sb.toString()
}

fun buildStyledPageText(rawText: String, baseFontSize: Float): AnnotatedString {
    val prepared = replaceImgTagsWithPlaceholder(rawText)
    if (!prepared.contains("<<<H>>>") &&
        !prepared.contains(IMG_PLACEHOLDER) &&
        !prepared.contains("<<<I>>>") &&
        !prepared.contains("<<<B>>>")
    ) {
        return AnnotatedString(prepared)
    }
    return buildAnnotatedString {
        var cursor = 0
        var isItalic = false
        var isBold = false

        while (cursor < prepared.length) {
            val nextH = prepared.indexOf("<<<H>>>", cursor)
            val nextI = prepared.indexOf("<<<I>>>", cursor)
            val nextB = prepared.indexOf("<<<B>>>", cursor)
            val nextImg = prepared.indexOf(IMG_PLACEHOLDER, cursor)

            val candidates = listOf(nextH, nextI, nextB, nextImg).filter { it >= 0 }
            val nextTagPos = candidates.minOrNull() ?: -1

            if (nextTagPos < 0) {
                val tail = prepared.substring(cursor)
                if (isItalic || isBold) {
                    withStyle(
                        SpanStyle(
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
                        )
                    ) { append(tail) }
                } else {
                    append(tail)
                }
                break
            }

            if (nextTagPos > cursor) {
                val chunk = prepared.substring(cursor, nextTagPos)
                if (isItalic || isBold) {
                    withStyle(
                        SpanStyle(
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
                        )
                    ) { append(chunk) }
                } else {
                    append(chunk)
                }
            }

            when (nextTagPos) {
                nextI -> {
                    isItalic = !isItalic
                    cursor = nextI + 7
                }
                nextB -> {
                    isBold = !isBold
                    cursor = nextB + 7
                }
                nextH -> {
                    val endH = prepared.indexOf("<<<H>>>", nextH + 7)
                    if (endH >= 0) {
                        val headingText = prepared.substring(nextH + 7, endH)
                            .replace("<<<I>>>", "")
                            .replace("<<<B>>>", "")
                        withStyle(
                            ParagraphStyle(
                                textAlign = TextAlign.Center
                            )
                        ) {
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (baseFontSize + 2f).sp
                                )
                            ) {
                                append(headingText)
                            }
                        }
                        cursor = endH + 7
                    } else {
                        append(prepared.substring(nextH))
                        break
                    }
                }
                else -> {
                    withStyle(
                        ParagraphStyle(
                            textAlign = TextAlign.Center
                        )
                    ) {
                        withStyle(
                            SpanStyle(
                                color = Color.Gray,
                                fontSize = (baseFontSize - 2f).coerceAtLeast(12f).sp
                            )
                        ) {
                            append(IMG_PLACEHOLDER)
                        }
                    }
                    cursor = nextImg + IMG_PLACEHOLDER.length
                }
            }
        }
    }
}

fun mapDisplayPosToRaw(rawText: String, displayPos: Int): Int {
    if (displayPos <= 0 || rawText.isEmpty()) return 0
    var rawIdx = 0
    var dispIdx = 0
    while (rawIdx < rawText.length && dispIdx < displayPos) {
        when {
            rawText.startsWith("<<<H>>>", rawIdx) ||
                    rawText.startsWith("<<<I>>>", rawIdx) ||
                    rawText.startsWith("<<<B>>>", rawIdx) -> rawIdx += 7
            rawText.startsWith("<<<IMG:", rawIdx) -> {
                val endTag = rawText.indexOf(">>>", rawIdx + 7)
                if (endTag >= 0) {
                    rawIdx = endTag + 3
                    dispIdx += IMG_PLACEHOLDER.length
                } else {
                    rawIdx++; dispIdx++
                }
            }
            else -> {
                rawIdx++; dispIdx++
            }
        }
    }
    return rawIdx.coerceIn(0, rawText.length)
}

fun mapRawPosToDisplay(rawText: String, rawPos: Int): Int {
    if (rawPos <= 0 || rawText.isEmpty()) return 0
    var rawIdx = 0
    var dispIdx = 0
    val targetRaw = rawPos.coerceAtMost(rawText.length)
    while (rawIdx < targetRaw) {
        when {
            rawText.startsWith("<<<H>>>", rawIdx) ||
                    rawText.startsWith("<<<I>>>", rawIdx) ||
                    rawText.startsWith("<<<B>>>", rawIdx) -> rawIdx += 7
            rawText.startsWith("<<<IMG:", rawIdx) -> {
                val endTag = rawText.indexOf(">>>", rawIdx + 7)
                if (endTag >= 0) {
                    rawIdx = endTag + 3
                    dispIdx += IMG_PLACEHOLDER.length
                } else {
                    rawIdx++; dispIdx++
                }
            }
            else -> {
                rawIdx++; dispIdx++
            }
        }
    }
    return dispIdx
}

fun buildScrollBlocks(fullText: String): List<ScrollBlock> {
    if (fullText.isEmpty()) return emptyList()
    val result = ArrayList<ScrollBlock>()
    var cursor = 0
    val len = fullText.length

    while (cursor < len) {
        while (cursor < len && (fullText[cursor] == '\n' || fullText[cursor] == '\r' || fullText[cursor] == '\u000C')) {
            cursor++
        }
        if (cursor >= len) break

        var nextBreak = fullText.indexOf('\n', cursor)
        if (nextBreak < 0) nextBreak = len

        // Если абзац слишком длинный (> 900 символов), делим по ближайшему концу предложения
        if (nextBreak - cursor > 900) {
            val searchLimit = (cursor + 900).coerceAtMost(len)
            var splitPos = -1
            for (i in searchLimit downTo (cursor + 300)) {
                if (fullText[i] in setOf('.', '!', '?', '。', '！', '？')) {
                    splitPos = i + 1
                    break
                }
            }
            nextBreak = if (splitPos > cursor) splitPos else searchLimit
        }

        val slice = fullText.substring(cursor, nextBreak).replace("\u000C", "").trimEnd()
        if (slice.isNotBlank()) {
            result.add(ScrollBlock(slice, cursor))
        }
        cursor = nextBreak
    }
    return result
}