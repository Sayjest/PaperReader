package com.example.paperreader.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.paperreader.AppConfig
import com.example.paperreader.data.DictionaryEngine
import com.example.paperreader.data.WordLang
import java.util.Locale

object BookTtsAutoReader {
    private const val PREFS_NAME = AppConfig.PREFS_TTS

    private var tts: TextToSpeech? = null
    private var isReady = false
    private var isInitializing = false
    private var pendingStartTask: (() -> Unit)? = null
    private var sessionToken = 0

    private var currentBookId: String? = null
    private var bookText: String = ""
    private var speechRate: Float = 1.0f
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentBookTitle: String = ""

    var isAutoReading by mutableStateOf(false)
        private set
    var isPausedForLookup by mutableStateOf(false)
        private set
    var activeBookId by mutableStateOf<String?>(null)
        private set
    var currentUtteranceRange by mutableStateOf<IntRange?>(null)
        private set

    fun init(context: Context) {
        if (tts != null || isInitializing) return
        isInitializing = true
        val appCtx = context.applicationContext
        tts = TextToSpeech(appCtx) { status ->
            mainHandler.post {
                isInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    isReady = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId != null && utteranceId.startsWith("auto_")) {
                                val parts = utteranceId.removePrefix("auto_").split("_")
                                val token = parts.getOrNull(0)?.toIntOrNull() ?: return
                                val nextStart = parts.getOrNull(1)?.toIntOrNull() ?: return
                                mainHandler.post {
                                    if (token == sessionToken && isAutoReading && !isPausedForLookup) {
                                        saveSavedCharIndex(appCtx, currentBookId, nextStart)
                                        speakNextChunk(appCtx, nextStart)
                                    }
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId != null && utteranceId.startsWith("auto_")) {
                                val parts = utteranceId.removePrefix("auto_").split("_")
                                val token = parts.getOrNull(0)?.toIntOrNull() ?: return
                                mainHandler.post {
                                    if (token == sessionToken) {
                                        isAutoReading = false
                                        currentUtteranceRange = null
                                    }
                                }
                            }
                        }
                    })
                    val task = pendingStartTask
                    pendingStartTask = null
                    task?.invoke()
                } else {
                    isReady = false
                    pendingStartTask = null
                }
            }
        }
    }

    fun getLastSoundMode(context: Context, bookId: String?): String {
        if (bookId.isNullOrBlank()) return "AUDIO"
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("last_mode_$bookId", "AUDIO") ?: "AUDIO"
    }

    fun setLastSoundMode(context: Context, bookId: String?, mode: String) {
        if (bookId.isNullOrBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("last_mode_$bookId", mode)
            .apply()
    }

    fun getSavedCharIndex(context: Context, bookId: String?): Int {
        if (bookId.isNullOrBlank()) return 0
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt("tts_pos_$bookId", 0)
    }

    fun saveSavedCharIndex(context: Context, bookId: String?, charIndex: Int) {
        if (bookId.isNullOrBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("tts_pos_$bookId", charIndex.coerceAtLeast(0))
            .apply()
    }
    fun getSpeechRate(context: Context, bookId: String? = currentBookId): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = if (!bookId.isNullOrBlank() && prefs.contains("tts_speech_rate_$bookId")) {
            prefs.getFloat("tts_speech_rate_$bookId", 1.0f)
        } else {
            prefs.getFloat("tts_speech_rate", 1.0f)
        }
        return raw.coerceIn(0.6f, 2.0f)
    }

    fun setSpeechRate(context: Context, rate: Float, bookId: String? = currentBookId) {
        val clamped = rate.coerceIn(0.6f, 2.0f)
        speechRate = clamped
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putFloat("tts_speech_rate", clamped)
        if (!bookId.isNullOrBlank()) {
            editor.putFloat("tts_speech_rate_$bookId", clamped)
        }
        editor.apply()
        tts?.setSpeechRate(clamped)
        if (isAutoReading && !isPausedForLookup) {
            sessionToken++
            tts?.stop()
            val curPos = currentUtteranceRange?.first ?: getSavedCharIndex(context, currentBookId)
            speakNextChunk(context.applicationContext, curPos)
        }
    }

    fun getPreviewSnippet(context: Context, bookId: String, fullText: String): String {
        if (fullText.isBlank()) return ""
        val pos = (currentUtteranceRange?.first ?: getSavedCharIndex(context, bookId))
            .coerceIn(0, (fullText.length - 1).coerceAtLeast(0))
        val slice = fullText.substring(pos, (pos + 160).coerceAtMost(fullText.length))
        val cleaned = cleanForSpeech(slice)
        return if (cleaned.length >= 155) "$cleaned…" else cleaned
    }

    fun skipSentence(context: Context, bookId: String, fullText: String, forward: Boolean) {
        if (fullText.isBlank()) return
        sessionToken++
        tts?.stop()
        val curPos = (currentUtteranceRange?.first ?: getSavedCharIndex(context, bookId))
            .coerceIn(0, (fullText.length - 1).coerceAtLeast(0))
        val delimiters = setOf('.', '!', '?', '。', '！', '？', '\n')

        val newPos = if (forward) {
            var p = curPos
            while (p < fullText.length && fullText[p] !in delimiters) p++
            while (p < fullText.length && (fullText[p] in delimiters || fullText[p].isWhitespace())) p++
            p.coerceIn(0, (fullText.length - 1).coerceAtLeast(0))
        } else {
            var p = (curPos - 2).coerceAtLeast(0)
            while (p > 0 && (fullText[p] in delimiters || fullText[p].isWhitespace())) p--
            while (p > 0 && fullText[p - 1] !in delimiters) p--
            while (p < curPos && fullText[p].isWhitespace()) p++
            p.coerceIn(0, (fullText.length - 1).coerceAtLeast(0))
        }

        saveSavedCharIndex(context, bookId, newPos)
        if (isAutoReading && activeBookId == bookId) {
            speakNextChunk(context.applicationContext, newPos)
        } else {
            currentUtteranceRange = newPos..newPos
        }
    }

    fun startOrResume(
        context: Context,
        bookId: String,
        fullText: String,
        fallbackStartCharIndex: Int = 0,
        overrideStartCharIndex: Int? = null,
        rate: Float? = null
    ) {
        if (fullText.isBlank()) return
        val appCtx = context.applicationContext
        val actualRate = rate ?: getSpeechRate(appCtx, bookId)

        val execute = {
            BookAudioPlayerController.clearSessionForTts()
            sessionToken++
            tts?.stop()
            setLastSoundMode(appCtx, bookId, "TTS")
            currentBookId = bookId
            activeBookId = bookId
            bookText = fullText
            speechRate = actualRate
            isPausedForLookup = false
            isAutoReading = true

            val startPos = when {
                overrideStartCharIndex != null -> {
                    saveSavedCharIndex(appCtx, bookId, overrideStartCharIndex)
                    overrideStartCharIndex
                }
                else -> {
                    val saved = getSavedCharIndex(appCtx, bookId)
                    if (saved > 0 && saved < fullText.length) saved else fallbackStartCharIndex
                }
            }.coerceIn(0, (fullText.length - 1).coerceAtLeast(0))

            TtsAutoReadService.syncNotification(
                context = appCtx,
                bookTitle = currentBookTitle,
                isPaused = false,
                bookId = bookId
            )

            speakNextChunk(appCtx, startPos)
        }

        if (isReady && tts != null) {
            execute()
        } else {
            pendingStartTask = execute
            init(appCtx)
        }
    }

    fun stop(context: Context) {
        sessionToken++
        pendingStartTask = null
        isAutoReading = false
        isPausedForLookup = false
        currentUtteranceRange?.first?.let { pos ->
            saveSavedCharIndex(context, currentBookId, pos)
        }
        currentUtteranceRange = null
        tts?.stop()
        TtsAutoReadService.stopService(context)
    }

    fun pauseForWordLookup() {
        if (isAutoReading && !isPausedForLookup) {
            sessionToken++
            isPausedForLookup = true
            tts?.stop()
        }
    }

    fun resumeAfterWordLookup(context: Context) {
        if (isAutoReading && isPausedForLookup) {
            sessionToken++
            isPausedForLookup = false
            val resumePos = currentUtteranceRange?.first
                ?: getSavedCharIndex(context, currentBookId)
            TtsAutoReadService.syncNotification(
                context = context,
                bookTitle = currentBookTitle,
                isPaused = false,
                bookId = currentBookId
            )
            speakNextChunk(context.applicationContext, resumePos)
        }
    }
    fun speakSingleFragment(context: Context, text: String, lang: WordLang, rate: Float? = null) {
        if (text.isBlank()) return
        val appCtx = context.applicationContext
        val actualRate = rate ?: getSpeechRate(appCtx)

        val execute = {
            BookAudioPlayerController.duckForTts()
            applyVoiceAndLocale(appCtx, lang)
            tts?.setSpeechRate(actualRate)
            val cleanText = cleanForSpeech(text)
            if (cleanText.isNotBlank()) {
                tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "single_tts")
            }
        }

        if (isReady && tts != null) {
            execute()
        } else {
            pendingStartTask = execute
            init(appCtx)
        }
    }

    fun setBookTitle(title: String) {
        currentBookTitle = title
    }

    fun togglePauseFromNotification(context: Context) {
        val appCtx = context.applicationContext
        if (!isAutoReading) return
        if (isPausedForLookup) {
            resumeAfterWordLookup(appCtx)
        } else {
            pauseForWordLookup()
            TtsAutoReadService.syncNotification(appCtx, currentBookTitle, isPaused = true, bookId = currentBookId)
        }
    }

    fun skipFromNotification(context: Context, forward: Boolean) {
        val bId = currentBookId ?: return
        if (bookText.isBlank()) return
        skipSentence(context.applicationContext, bId, bookText, forward)
    }

    fun getLocaleForLang(lang: WordLang): Locale = when (lang) {
        WordLang.ZH -> Locale.SIMPLIFIED_CHINESE
        WordLang.RU -> Locale("ru", "RU")
        WordLang.DE -> Locale.GERMAN
        WordLang.JA -> Locale.JAPANESE
        else -> Locale.US
    }

    fun getSelectedVoiceName(context: Context, lang: WordLang): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("tts_voice_${lang.name}", null)
    }

    fun setSelectedVoiceName(context: Context, lang: WordLang, voiceName: String?) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (voiceName.isNullOrBlank()) {
            editor.remove("tts_voice_${lang.name}")
        } else {
            editor.putString("tts_voice_${lang.name}", voiceName)
        }
        editor.apply()
    }

    fun getAvailableVoicesForLang(lang: WordLang): List<Voice> {
        val engine = tts ?: return emptyList()
        val targetLocale = getLocaleForLang(lang)
        val voices = try {
            engine.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        return voices
            .filter { v ->
                v.locale.language.equals(targetLocale.language, ignoreCase = true) && !v.isNetworkConnectionRequired
            }
            .ifEmpty {
                voices.filter { v -> v.locale.language.equals(targetLocale.language, ignoreCase = true) }
            }
            .sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
    }

    private fun applyVoiceAndLocale(context: Context, lang: WordLang) {
        val engine = tts ?: return
        val locale = getLocaleForLang(lang)
        engine.language = locale
        val savedVoiceName = getSelectedVoiceName(context, lang)
        if (!savedVoiceName.isNullOrBlank()) {
            val matchedVoice = try {
                engine.voices?.firstOrNull { it.name == savedVoiceName }
            } catch (_: Exception) {
                null
            }
            if (matchedVoice != null) {
                engine.voice = matchedVoice
            }
        } else {
            try {
                engine.defaultVoice?.let { engine.voice = it }
            } catch (_: Exception) {
            }
        }
    }

    fun previewVoice(context: Context, lang: WordLang, voiceName: String?) {
        val appCtx = context.applicationContext
        val sampleText = when (lang) {
            WordLang.EN -> "Hello! This is a voice preview for reading English books."
            WordLang.ZH -> "你好！这是中文朗读语音的试听效果。"
            WordLang.RU -> "Привет! Так звучит выбранный голос для чтения книг."
            WordLang.DE -> "Hallo! Dies ist eine Stimmprobe zum Vorlesen deutscher Bücher."
            WordLang.JA -> "こんにちは！これは日本語の音声読み上げのテストです。"
            WordLang.UNKNOWN -> "Hello! Voice preview."
        }
        val execute = {
            BookAudioPlayerController.duckForTts()
            val engine = tts
            if (engine != null) {
                engine.language = getLocaleForLang(lang)
                if (!voiceName.isNullOrBlank()) {
                    val v = try { engine.voices?.firstOrNull { it.name == voiceName } } catch (_: Exception) { null }
                    if (v != null) engine.voice = v
                } else {
                    try { engine.defaultVoice?.let { engine.voice = it } } catch (_: Exception) {}
                }
                engine.setSpeechRate(getSpeechRate(appCtx))
                engine.speak(sampleText, TextToSpeech.QUEUE_FLUSH, null, "preview_tts")
            }
        }
        if (isReady && tts != null) execute() else {
            pendingStartTask = execute
            init(appCtx)
        }
    }

    fun stopPreview() {
        if (!isAutoReading) {
            pendingStartTask = null
            tts?.stop()
        }
    }

    private fun cleanForSpeech(raw: String): String {
        var s = raw
        while (true) {
            val start = s.indexOf("<<<IMG:")
            if (start < 0) break
            val end = s.indexOf(">>>", start + 7)
            s = if (end >= 0) s.removeRange(start, end + 3) else s.removeRange(start, start + 7)
        }
        return s
            .replace("<<<H>>>", " ")
            .replace("<<<I>>>", "")
            .replace("<<<B>>>", "")
            .replace("\u000C", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun speakNextChunk(context: Context, fromIndex: Int) {
        if (!isAutoReading || isPausedForLookup) return
        var cursor = fromIndex.coerceIn(0, bookText.length)
        while (cursor < bookText.length && (bookText[cursor].isWhitespace() || bookText[cursor] == '\u000C')) {
            cursor++
        }
        if (cursor >= bookText.length) {
            isAutoReading = false
            currentUtteranceRange = null
            saveSavedCharIndex(context, currentBookId, 0)
            TtsAutoReadService.stopService(context)
            return
        }

        val sentenceEnds = setOf('.', '!', '?', '。', '！', '？')
        val closingQuotes = setOf('"', '”', '’', '\'', '»', ')', '」', '』')
        var end = cursor
        var hitBoundary = false
        while (end < bookText.length && (end - cursor) < 450) {
            val ch = bookText[end]
            if (ch == '\n' && end + 1 < bookText.length && bookText[end + 1] == '\n') {
                hitBoundary = true
                break
            }
            end++
            if (ch in sentenceEnds) {
                while (end < bookText.length && bookText[end] in closingQuotes) {
                    end++
                }
                hitBoundary = true
                break
            }
        }

        if (!hitBoundary && end < bookText.length) {
            val lastSpace = bookText.lastIndexOf(' ', end)
            if (lastSpace > cursor + 20) {
                end = lastSpace + 1
            }
        }

        val rawSlice = bookText.substring(cursor, end)
        val cleanSlice = cleanForSpeech(rawSlice)

        if (cleanSlice.isBlank()) {
            saveSavedCharIndex(context, currentBookId, end)
            speakNextChunk(context, end)
            return
        }

        currentUtteranceRange = cursor until end
        saveSavedCharIndex(context, currentBookId, cursor)

        try {
            val lang = DictionaryEngine.detectLanguage(cleanSlice)
            applyVoiceAndLocale(context, lang)
            tts?.setSpeechRate(speechRate)
            val currentToken = sessionToken
            val utteranceKey = "auto_" + currentToken + "_" + end
            val res = tts?.speak(cleanSlice, TextToSpeech.QUEUE_FLUSH, null, utteranceKey)
            if (res == TextToSpeech.ERROR) {
                isAutoReading = false
                currentUtteranceRange = null
            }
        } catch (_: Exception) {
            isAutoReading = false
            currentUtteranceRange = null
        }
    }

    fun shutdown() {
        sessionToken++
        pendingStartTask = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
        isInitializing = false
    }
}
