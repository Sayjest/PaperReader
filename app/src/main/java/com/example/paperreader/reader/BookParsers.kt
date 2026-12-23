package com.example.paperreader.reader

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.net.URLDecoder
import java.util.zip.ZipInputStream

fun parseTxtWithChapters(context: Context, uri: Uri): Triple<String, List<ChapterItem>, BookMeta> {
    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
    if (raw.isBlank()) return Triple("", emptyList(), BookMeta())

    val markedRaw = raw.replace(Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>")) { match ->
        val titleText = cleanHtmlTags(match.groupValues[1]).replace("\n", " ").trim()
        if (titleText.isNotBlank() && titleText.length <= 80) {
            "\n<<<CH_START>>>$titleText<<<CH_END>>>\n"
        } else {
            "\n$titleText\n"
        }
    }

    val sb = StringBuilder()
    val chapters = mutableListOf<ChapterItem>()
    val lines = markedRaw.replace("\r\n", "\n").lines()
    for (i in lines.indices) {
        val trimmed = lines[i].trim()
        if (trimmed.isEmpty()) continue

        if (trimmed.startsWith("<<<CH_START>>>") && trimmed.endsWith("<<<CH_END>>>")) {
            val title = stripHeadingDecorators(trimmed.removePrefix("<<<CH_START>>>").removeSuffix("<<<CH_END>>>"))
            if (title.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append('\u000C')
                chapters.add(ChapterItem(title, sb.length))
                sb.append("<<<H>>>").append(title).append("<<<H>>>\n")
            }
        } else {
            val cleanLine = cleanHtmlTags(trimmed)
            if (cleanLine.isNotEmpty()) {
                val prevEmpty = i == 0 || lines[i - 1].isBlank()
                val nextEmpty = i == lines.lastIndex || lines[i + 1].isBlank()
                val isDefinite = isChapterHeadingLine(cleanLine)
                val isSingleLineHeading = prevEmpty && nextEmpty && isStandaloneShortHeading(cleanLine)

                if (isDefinite) {
                    val headingTitle = stripHeadingDecorators(cleanLine)
                    chapters.add(ChapterItem(headingTitle, sb.length))
                    sb.append("<<<H>>>").append(headingTitle).append("<<<H>>>\n")
                } else if (isSingleLineHeading) {
                    val headingTitle = stripHeadingDecorators(cleanLine)
                    sb.append("<<<H>>>").append(headingTitle).append("<<<H>>>\n")
                } else {
                    sb.append(cleanLine).append("\n")
                }
            }
        }
    }
    return Triple(sb.toString().trim(), chapters, BookMeta())
}

fun parseFb2WithChapters(context: Context, uri: Uri, bookId: String): Triple<String, List<ChapterItem>, BookMeta> {
    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
    val titleInfo = raw.substringAfter("<title-info>", "").substringBefore("</title-info>", "")
    val bookTitle = cleanHtmlTags(titleInfo.substringAfter("<book-title>", "").substringBefore("</book-title>", "")).trim()
    val firstName = cleanHtmlTags(titleInfo.substringAfter("<first-name>", "").substringBefore("</first-name>", "")).trim()
    val lastName = cleanHtmlTags(titleInfo.substringAfter("<last-name>", "").substringBefore("</last-name>", "")).trim()
    val author = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")

    // 1. Извлекаем встроенные картинки <binary id="...">Base64</binary>
    val imgDir = File(context.filesDir, "book_images/$bookId")
    val binaryRegex = Regex("(?is)<binary\\b[^>]*\\bid\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</binary>")
    binaryRegex.findAll(raw).forEach { match ->
        val imgId = match.groupValues[1].trim()
        val base64Clean = match.groupValues[2].replace(Regex("\\s+"), "")
        if (imgId.isNotBlank() && base64Clean.isNotBlank()) {
            try {
                val bytes = Base64.decode(base64Clean, Base64.DEFAULT)
                if (bytes.size > 200) {
                    imgDir.mkdirs()
                    val safeFileName = imgId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    File(imgDir, safeFileName).writeBytes(bytes)
                    if (imgId.contains("cover", ignoreCase = true) || BookManager.getBookCoverFile(context, bookId) == null) {
                        BookManager.saveBookCoverBytes(context, bookId, bytes)
                    }
                }
            } catch (_: Exception) { }
        }
    }

    val body = raw.substringAfter("<body>", raw).substringBefore("</body>", raw)
    val chapters = mutableListOf<ChapterItem>()
    val markedBody = body
        .replace(Regex("(?is)<image\\b[^>]*href\\s*=\\s*[\"']#?([^\"']+)[\"'][^>]*/?>")) { match ->
            val safeFileName = match.groupValues[1].trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
            "\n<<<IMG:$safeFileName>>>\n"
        }
        .replace(Regex("(?is)<title>(.*?)</title>")) { match ->
            val titleText = cleanHtmlTags(match.groupValues[1]).replace("\n", " ").trim()
            if (titleText.isNotBlank() && titleText.length <= 80) "\n<<<CH_START>>>$titleText<<<CH_END>>>\n"
            else "\n$titleText\n"
        }

    val cleaned = cleanHtmlTags(markedBody)
    val finalSb = StringBuilder()
    cleaned.lines().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.startsWith("<<<CH_START>>>") && trimmed.endsWith("<<<CH_END>>>")) {
            val title = stripHeadingDecorators(trimmed.removePrefix("<<<CH_START>>>").removeSuffix("<<<CH_END>>>"))
            if (title.isNotEmpty()) {
                chapters.add(ChapterItem(title, finalSb.length))
                finalSb.append("<<<H>>>").append(title).append("<<<H>>>\n")
            }
        } else if (trimmed.startsWith("<<<IMG:") && trimmed.endsWith(">>>")) {
            finalSb.append(trimmed).append("\n")
        } else if (trimmed.isNotEmpty()) {
            if (isChapterHeadingLine(trimmed)) {
                val headingTitle = stripHeadingDecorators(trimmed)
                chapters.add(ChapterItem(headingTitle, finalSb.length))
                finalSb.append("<<<H>>>").append(headingTitle).append("<<<H>>>\n")
            } else {
                finalSb.append(trimmed).append("\n")
            }
        }
    }
    return Triple(finalSb.toString().trim(), chapters, BookMeta(bookTitle, author))
}

fun parseEpubWithChapters(context: Context, uri: Uri, bookId: String): Triple<String, List<ChapterItem>, BookMeta> {
    val zipEntries = LinkedHashMap<String, String>()

    val imgDir = File(context.filesDir, "book_images/$bookId")
    val savedImagesMap = mutableMapOf<String, String>() // zipPath -> safeFileName

    context.contentResolver.openInputStream(uri)?.use { input ->
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name
                    val lower = name.lowercase()
                    when {
                        lower.endsWith(".html") || lower.endsWith(".xhtml") || lower.endsWith(".htm") || lower.endsWith(".opf") -> {
                            zipEntries[name] = zip.bufferedReader().readText()
                        }
                        lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") -> {
                            val bytes = zip.readBytes()
                            if (bytes.size > 200) {
                                imgDir.mkdirs()
                                val safeName = name.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                File(imgDir, safeName).writeBytes(bytes)
                                savedImagesMap[name] = safeName
                                if (lower.contains("cover") || BookManager.getBookCoverFile(context, bookId) == null) {
                                    BookManager.saveBookCoverBytes(context, bookId, bytes)
                                }
                            }
                        }
                    }
                }
                entry = zip.nextEntry
            }
        }
    }

    if (zipEntries.isEmpty()) return Triple("", emptyList(), BookMeta())

    val orderedHtmlPaths = mutableListOf<String>()
    val opfEntry = zipEntries.entries.firstOrNull { it.key.lowercase().endsWith(".opf") }
    var metaTitle = ""
    var metaAuthor = ""

    if (opfEntry != null) {
        val opfPath = opfEntry.key
        val opfDir = if (opfPath.contains('/')) opfPath.substringBeforeLast('/') + "/" else ""
        val opfContent = opfEntry.value

        metaTitle = Regex("(?is)<dc:title[^>]*>(.*?)</dc:title>").find(opfContent)?.groupValues?.get(1)?.let { cleanHtmlTags(it) }.orEmpty()
        metaAuthor = Regex("(?is)<dc:creator[^>]*>(.*?)</dc:creator>").find(opfContent)?.groupValues?.get(1)?.let { cleanHtmlTags(it) }.orEmpty()

        val idToHref = mutableMapOf<String, String>()
        val itemRegex = Regex("(?is)<item\\b([^>]+)>")
        val idAttrRegex = Regex("(?i)\\bid\\s*=\\s*[\"']([^\"']+)[\"']")
        val hrefAttrRegex = Regex("(?i)\\bhref\\s*=\\s*[\"']([^\"']+)[\"']")

        itemRegex.findAll(opfContent).forEach { match ->
            val attrs = match.groupValues[1]
            val id = idAttrRegex.find(attrs)?.groupValues?.get(1)
            val href = hrefAttrRegex.find(attrs)?.groupValues?.get(1)?.substringBefore('#')
            if (id != null && href != null) {
                val decodedHref = URLDecoder.decode(href, "UTF-8")
                idToHref[id] = opfDir + decodedHref
            }
        }

        val itemrefRegex = Regex("(?is)<itemref\\b([^>]+)>")
        val idrefAttrRegex = Regex("(?i)\\bidref\\s*=\\s*[\"']([^\"']+)[\"']")
        itemrefRegex.findAll(opfContent).forEach { match ->
            val idref = idrefAttrRegex.find(match.groupValues[1])?.groupValues?.get(1)
            val fullPath = idref?.let { idToHref[it] }
            if (fullPath != null) {
                val matchedKey = zipEntries.keys.firstOrNull {
                    it.equals(fullPath, ignoreCase = true) || it.endsWith("/$fullPath", ignoreCase = true)
                }
                if (matchedKey != null && matchedKey !in orderedHtmlPaths) {
                    orderedHtmlPaths.add(matchedKey)
                }
            }
        }
    }

    if (orderedHtmlPaths.isEmpty()) {
        orderedHtmlPaths.addAll(
            zipEntries.keys
                .filter { it.lowercase().endsWith(".html") || it.lowercase().endsWith(".xhtml") || it.lowercase().endsWith(".htm") }
                .sorted()
        )
    }

    val markedPages = mutableListOf<String>()
    var hasTagChapters = false

    fun extractHeadingCandidate(innerHtml: String): String {
        val linkCount = Regex("(?i)<a\\b").findAll(innerHtml).count()
        if (linkCount > 1) {
            return "\n" + cleanHtmlTags(innerHtml) + "\n"
        }
        val titleText = cleanHtmlTags(innerHtml)
            .replace(TAG_I, "")
            .replace(TAG_B, "")
            .replace("\n", " ")
            .trim()
        return if (titleText.isNotBlank() && titleText.length <= 65 && !titleText.contains(',')) {
            hasTagChapters = true
            "\n<<<CH_START>>>$titleText<<<CH_END>>>\n"
        } else {
            "\n$titleText\n"
        }
    }

    for (path in orderedHtmlPaths) {
        val content = zipEntries[path] ?: continue
        val lowerPath = path.lowercase()
        if (lowerPath.endsWith("nav.xhtml") || lowerPath.endsWith("toc.xhtml") || lowerPath.contains("contents")) continue

        val body = content.substringAfter("<body", content).substringAfter(">", content).substringBefore("</body>", content)

        // Отсеиваем файлы-оглавления по высокой плотности ссылок
        val plainTotalLen = cleanHtmlTags(body).length
        val linksMatches = Regex("(?is)<a\\b[^>]*>(.*?)</a>").findAll(body).toList()
        val linksTextLen = linksMatches.sumOf { cleanHtmlTags(it.groupValues[1]).length }
        if (linksMatches.size >= 5 && plainTotalLen > 0 && (linksTextLen.toFloat() / plainTotalLen) > 0.45f) {
            continue
        }

        val bodyWithImgs = body.replace(Regex("(?is)<(?:img|image)\\b[^>]*?(?:src|href)\\s*=\\s*[\"']([^\"'#]+)[\"'][^>]*>")) { match ->
            val rawSrc = URLDecoder.decode(match.groupValues[1], "UTF-8").removePrefix("./")
            val fileNameOnly = rawSrc.substringAfterLast('/')
            val safeName = savedImagesMap.entries.firstOrNull {
                it.key.endsWith(rawSrc, ignoreCase = true) || it.key.endsWith("/$fileNameOnly", ignoreCase = true)
            }?.value
            if (safeName != null) "\n<<<IMG:$safeName>>>\n" else ""
        }

        val markedBody = bodyWithImgs
            .replace(Regex("(?is)<h[1-4][^>]*>(.*?)</h[1-4]>")) { extractHeadingCandidate(it.groupValues[1]) }
            .replace(Regex("(?is)<(?:p|div)[^>]*class\\s*=\\s*[\"'][^\"']*(?:title|chapter|heading|head)[^\"']*[\"'][^>]*>(.*?)</(?:p|div)>")) {
                extractHeadingCandidate(it.groupValues[1])
            }

        markedPages.add(cleanHtmlTags(markedBody))
    }


    val rawCandidates = mutableListOf<Pair<String, Boolean>>()
    for (cleaned in markedPages) {
        cleaned.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("<<<CH_START>>>") && trimmed.endsWith("<<<CH_END>>>")) {
                val title = trimmed.removePrefix("<<<CH_START>>>").removeSuffix("<<<CH_END>>>").trim()
                if (title.isNotEmpty()) rawCandidates.add(title to true)
            } else if (trimmed.startsWith("<<<IMG:") && trimmed.endsWith(">>>")) {
                rawCandidates.add(trimmed to false)
            } else if (trimmed.isNotEmpty()) {
                val isFallbackCh = !hasTagChapters && isChapterHeadingLine(trimmed)
                rawCandidates.add(trimmed to isFallbackCh)
            }
        }
    }

    val finalSb = StringBuilder()
    val chapters = mutableListOf<ChapterItem>()

    for (i in rawCandidates.indices) {
        val (textLine, isChapter) = rawCandidates[i]
        if (isChapter) {
            var charsUntilNext = 0
            for (j in (i + 1) until rawCandidates.size) {
                if (rawCandidates[j].second) break
                charsUntilNext += rawCandidates[j].first.length
            }
            val isExplicitHeading = isChapterHeadingLine(textLine)
            if (charsUntilNext >= 80 || isExplicitHeading) {
                if (finalSb.isNotEmpty()) finalSb.append('\u000C')
                chapters.add(ChapterItem(textLine, finalSb.length))
                finalSb.append("<<<H>>>").append(textLine).append("<<<H>>>\n")
            } else {
                finalSb.append("<<<H>>>").append(textLine).append("<<<H>>>\n")
            }
        } else {
            finalSb.append(textLine).append("\n")
        }
    }


    return Triple(finalSb.toString().trim(), chapters, BookMeta(metaTitle, metaAuthor))
}

fun parsePdfFileWithChapters(
    context: Context,
    pdfFile: File,
    spacingTol: Float = 0.16f
): Triple<String, List<ChapterItem>, BookMeta> {
    PDFBoxResourceLoader.init(context.applicationContext)
    var pdfTitle = ""
    var pdfAuthor = ""
    val raw = PDDocument.load(pdfFile).use { doc ->
        pdfTitle = doc.documentInformation?.title?.trim().orEmpty()
        pdfAuthor = doc.documentInformation?.author?.trim().orEmpty()
        val stripper = PDFTextStripper().apply {
            spacingTolerance = spacingTol
            averageCharTolerance = (spacingTol * 0.95f).coerceAtLeast(0.06f)
        }
        val sbPages = StringBuilder()
        for (pageIndex in 1..doc.numberOfPages) {
            stripper.startPage = pageIndex
            stripper.endPage = pageIndex
            val pageText = stripper.getText(doc).trim()
            if (pageText.isNotEmpty()) {
                sbPages.append(pageText).append("\n")
            }
            val pdPage = doc.getPage(pageIndex - 1)
            val hasImage = pdPage.resources?.xObjectNames?.any { name ->
                try {
                    pdPage.resources.isImageXObject(name)
                } catch (_: Exception) {
                    false
                }
            } == true
            if (hasImage) {
                sbPages.append("\n<<<IMG:pdf_img>>>\n")
            }
        }
        sbPages.toString()
    }
    if (raw.isBlank()) return Triple("", emptyList(), BookMeta())

    val protectedLines = raw.replace("\r\n", "\n").lines().joinToString("\n") { line ->
        val trimmed = line.trim()
        if (isChapterHeadingLine(trimmed)) {
            "\n\n<<<CH_START>>>$trimmed<<<CH_END>>>\n\n"
        } else {
            line
        }
    }

    val normalized = protectedLines
        .replace(Regex("-\\n\\s*"), "")
        .replace(Regex("([.!?…\"'»”])\\s*\\n+\\s*(?=[A-ZА-ЯЁ0-9\"'«“—–-])"), "$1\n\n")
        .replace(Regex("\\n{2,}"), "<<<PARA>>>")
        .replace(Regex("\\s*\\n\\s*"), " ")
        .replace("<<<PARA>>>", "\n")
        .replace("<<<IMG:pdf_img>>>", "\n<<<IMG:pdf_img>>>\n")
        .replace(Regex(" {2,}"), " ")
        .trim()

    val chapters = mutableListOf<ChapterItem>()
    val finalSb = StringBuilder()
    normalized.lines().forEach { line ->
        val trimmed = line.trim()
        if (trimmed.startsWith("<<<CH_START>>>") && trimmed.endsWith("<<<CH_END>>>")) {
            val title = trimmed.removePrefix("<<<CH_START>>>").removeSuffix("<<<CH_END>>>").trim()
            if (title.isNotEmpty()) {
                chapters.add(ChapterItem(title, finalSb.length))
                finalSb.append("<<<H>>>").append(title).append("<<<H>>>\n")
            }
        } else if (trimmed.isNotEmpty()) {
            finalSb.append(trimmed).append("\n")
        }
    }

    return Triple(finalSb.toString().trim(), chapters, BookMeta(pdfTitle, pdfAuthor))
}

private val TAG_I = "\u003C\u003C\u003CI\u003E\u003E\u003E"
private val TAG_B = "\u003C\u003C\u003CB\u003E\u003E\u003E"

fun stripHeadingDecorators(line: String): String {
    return line.trim()
        .trimStart('\u003E', '\u003C', '*', '=', '~', '•', '—', '–', '-', ' ')
        .trimEnd('\u003E', '\u003C', '*', '=', '~', '•', '—', '–', '-', ' ')
        .trim()
}

fun isChapterHeadingLine(line: String): Boolean {
    val cleaned = stripHeadingDecorators(line)
    if (cleaned.isEmpty() || cleaned.length > 65) return false
    if (cleaned.contains(',') || cleaned.startsWith("«") || cleaned.startsWith("\"")) {
        return false
    }

    val patterns = listOf(
        Regex("^(chapter|part|book|act|prologue|epilogue|preface|introduction)(\\s+.*)?$", RegexOption.IGNORE_CASE),
        Regex("^(глава|часть|книга|акт|пролог|эпилог|предисловие|введение)(\\s+.*)?$", RegexOption.IGNORE_CASE),
        Regex("^第\\d+[章节回卷部篇集].*$"),
        Regex("^第[一二三四五六七八九十百千零〇两]+[章节回卷部篇集].*$"),
        Regex("^(序章|序言|前言|楔子|尾声|后记|番外).{0,25}$"),
        Regex("^[IVXLCDM]+\\.?$"),
        Regex("^\\d{1,3}\\.?$")
    )
    return patterns.any { it.matches(cleaned) }
}

private fun isStandaloneShortHeading(line: String): Boolean {
    val t = stripHeadingDecorators(line)
    if (t.length !in 2..48) return false
    if (t.endsWith(",") || t.endsWith(";") || t.endsWith(":") || t.endsWith("—") || t.endsWith("-")) return false
    if (t.startsWith("«") || t.startsWith("“") || t.startsWith("\"")) return false
    if (t.first().isLowerCase()) return false
    return t.split(Regex("\\s+")).size <= 7
}

fun cleanHtmlTags(html: String): String {
    val openTag = "\u003C"
    val closeTag = "\u003E"
    // 1. Сначала заменяем <i> и <b> на временные безопасные токены без угловых скобок
    val tmpI = "\uE001"
    val tmpB = "\uE002"
    val withMarkers = html
        .replace(Regex("(?i)${openTag}br\\s*/?${closeTag}"), "\n")
        .replace(Regex("(?i)${openTag}/p${closeTag}"), "\n")
        .replace(Regex("(?i)${openTag}/?(?:i|em|emphasis)(?:\\s[^${closeTag}]*)?${closeTag}"), tmpI)
        .replace(Regex("(?i)${openTag}/?(?:b|strong)(?:\\s[^${closeTag}]*)?${closeTag}"), tmpB)
        // 2. Теперь вырезаем все остальные HTML-теги — временные токены не пострадают
        .replace(Regex("${openTag}[^${closeTag}]+${closeTag}"), "")
        .replace("&nbsp;", " ")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&lt;", openTag)
        .replace("&gt;", closeTag)
        // 3. Возвращаем наши маркеры форматирования
        .replace(tmpI, TAG_I)
        .replace(tmpB, TAG_B)
        .replace(Regex("\n{2,}"), "\n")
        .trim()

    return withMarkers.lines().joinToString("\n") { line ->
        var fixed = line
        if (fixed.split(TAG_I).size % 2 == 0) fixed += TAG_I
        if (fixed.split(TAG_B).size % 2 == 0) fixed += TAG_B
        fixed
    }
}
