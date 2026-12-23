package com.example.paperreader.data

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.example.paperreader.AppConfig
import com.example.paperreader.getCurrentAppStrings
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

object OfflineAiTranslator {
    private const val MODEL_DIR = "ai_models"
    private const val MODEL_FILE_NAME = "translator_model.litertlm"

    private var engineInstance: Engine? = null
    private val idleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var idleUnloadJob: Job? = null
    private var lastUsedElapsedMs: Long = 0L
    private val inferenceMutex = Mutex()
    var lastErrorMessage: String? = null

    private fun closeEngine() {
        idleUnloadJob?.cancel()
        idleUnloadJob = null
        lastUsedElapsedMs = 0L
        try {
            engineInstance?.close()
        } catch (_: Exception) {
        }
        engineInstance = null
    }

    private fun scheduleIdleUnload(timeoutMinutes: Int, remainingMsOverride: Long? = null) {
        idleUnloadJob?.cancel()
        if (engineInstance == null || timeoutMinutes <= 0) return

        val totalAllowedMs = timeoutMinutes * 60_000L
        val delayMs = (remainingMsOverride ?: totalAllowedMs).coerceAtLeast(0L)
        if (delayMs == 0L) {
            closeEngine()
            return
        }

        idleUnloadJob = idleScope.launch {
            delay(delayMs)
            val elapsed = SystemClock.elapsedRealtime() - lastUsedElapsedMs
            if (lastUsedElapsedMs > 0L && elapsed >= totalAllowedMs - 500L) {
                closeEngine()
            } else if (lastUsedElapsedMs > 0L) {
                scheduleIdleUnload(timeoutMinutes, totalAllowedMs - elapsed)
            }
        }
    }

    fun onTimeoutSettingChanged(newTimeoutMinutes: Int) {
        if (engineInstance == null) return
        if (newTimeoutMinutes <= 0) {
            idleUnloadJob?.cancel()
            idleUnloadJob = null
            return
        }
        val elapsed = if (lastUsedElapsedMs > 0L) SystemClock.elapsedRealtime() - lastUsedElapsedMs else 0L
        val remaining = newTimeoutMinutes * 60_000L - elapsed
        scheduleIdleUnload(newTimeoutMinutes, remaining)
    }

    fun checkIdleExpiration(timeoutMinutes: Int) {
        if (engineInstance == null || timeoutMinutes <= 0 || lastUsedElapsedMs <= 0L) return
        val elapsed = SystemClock.elapsedRealtime() - lastUsedElapsedMs
        val remaining = timeoutMinutes * 60_000L - elapsed
        scheduleIdleUnload(timeoutMinutes, remaining)
    }


    fun getModelFile(context: Context): File {
        val dir = File(context.filesDir, MODEL_DIR).apply { mkdirs() }
        return File(dir, MODEL_FILE_NAME)
    }

    fun isModelDownloaded(context: Context): Boolean {
        val f = getModelFile(context)
        return f.exists() && f.length() > AppConfig.AI_MIN_MODEL_BYTES
    }

    fun getModelSizeMb(context: Context): Long {
        val f = getModelFile(context)
        return if (f.exists()) f.length() / (1024 * 1024) else 0L
    }

    suspend fun importModelFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            closeEngine()
            val dir = File(context.filesDir, MODEL_DIR).apply { mkdirs() }
            // Удаляем старые файлы прежних форматов, чтобы не занимали место
            dir.listFiles()?.forEach { it.delete() }

            val target = File(dir, MODEL_FILE_NAME)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 65536)
                }
            }
            lastErrorMessage = null
            isModelDownloaded(context)
        } catch (e: Exception) {
            lastErrorMessage = getCurrentAppStrings(context).aiErrCopy(e.message.orEmpty())
            false
        }
    }

    fun deleteModel(context: Context) {
        closeEngine()
        val dir = File(context.filesDir, MODEL_DIR)
        File(dir, MODEL_FILE_NAME).delete()
        File(dir, "translator_model.task").delete()
        File(dir, "translator_model.bin").delete()
        lastErrorMessage = null
    }

    suspend fun translateLiteraryPhrase(
        context: Context,
        phrase: String,
        lang: WordLang,
        surroundingSentence: String = "",
        isLiterary: Boolean = true,
        isAlternative: Boolean = false,
        idleTimeoutMinutes: Int = 3,
        targetLang: TargetLang = TargetLang.RU
    ): String? = withContext(Dispatchers.IO) {
    if (!isModelDownloaded(context)) {
            lastErrorMessage = getCurrentAppStrings(context).aiErrModelMissing
            return@withContext null
        }

        inferenceMutex.withLock {
            try {
                if (engineInstance == null) {
                    val config = EngineConfig(
                        modelPath = getModelFile(context).absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = context.cacheDir.absolutePath
                    )
                    val engine = Engine(config)
                    engine.initialize()
                    engineInstance = engine
                }

                val hasCyrillicInput =
                    phrase.any { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
                val sourceName = when {
                    lang == WordLang.ZH -> "Chinese"
                    lang == WordLang.DE -> "German"
                    lang == WordLang.JA -> "Japanese"
                    hasCyrillicInput -> "the original foreign language (preserving any existing Russian context)"
                    else -> "the source language (e.g. English, German, French, etc.)"
                }
                val cleanPhrase = phrase.replace(Regex("\\s+"), " ").trim()

                val targetName = if (targetLang == TargetLang.EN) "English" else "Russian"
                val prompt = when {
                    isAlternative -> buildString {
                        append("You are a master literary editor and translator from $sourceName to $targetName. ")
                        append("The user disliked a stiff, literal translation of the text below. ")
                        append("Rewrite it into vivid, expressive, idiomatic $targetName that conveys the true subtext, irony, or figurative meaning instead of translating word-for-word.\n")
                        append("Examples of natural, non-literal adaptation:\n")
                        if (lang == WordLang.ZH) {
                            append("- '他这是画蛇添足。' -> 'Он просто перестарался и всё испортил.'\n")
                            append("- '别放在心上。' -> 'Не бери в голову.'\n")
                        } else {
                            append("- 'He is barking up the wrong tree.' -> 'Он копает совсем не в ту сторону.'\n")
                            append("- 'Are they a dead end too?' -> 'Они тоже безнадёжны?'\n")
                            append("- 'It is not really my cup of tea.' -> 'Это, честно говоря, совсем не по мне.'\n")
                        }
                        append("Now provide ONLY the expressive $targetName translation for the text below (no notes, no quotes):\n\n")
                        append(cleanPhrase)
                    }

                    isLiterary -> buildString {
                        append("You are an experienced literary translator translating fiction from $sourceName into vivid, natural $targetName.\n")
                        append("Rules:\n")
                        append("1. NEVER translate idioms, metaphors, or colloquial expressions word-for-word (no literal calques).\n")
                        if (targetLang == TargetLang.EN) {
                            append("2. Adapt figurative phrases and cultural references so they sound completely natural in idiomatic English.\n")
                            append("3. Preserve natural literary dialogue punctuation.\n")
                        } else {
                            append("2. Adapt figurative phrases to sound completely natural in Russian (for example, 'dead end' referring to beings/creatures means 'тупиковая ветвь / безнадёжны', 'coachman' means 'кучер').\n")
                            append("3. Preserve literary dialogue punctuation (using Russian em-dashes '—').\n")
                        }
                        append("4. Output ONLY the $targetName translation without any explanations, notes, or surrounding quotes.\n\n")
                        append("Text to translate:\n$cleanPhrase")
                    }
                    else -> buildString {
                        append("You are a precise technical and professional translator from $sourceName to $targetName.\n")
                        append("Rules:\n")
                        append("1. Translate accurately, strictly preserving all terminology, facts, and exact meanings without literary embellishment.\n")
                        append("2. Use formal, clear $targetName suitable for technical documentation, articles, and instructions.\n")
                        append("3. Output ONLY the $targetName translation without any explanations, notes, or surrounding quotes.\n\n")
                        append("Text to translate:\n$cleanPhrase")
                    }
                }
                // Создаём чистую сессию диалога для каждого перевода (без смешивания истории)
                val rawResponse = engineInstance!!.createConversation().use { conversation ->
                    conversation.sendMessage(Message.of(prompt)).toString()
                }

                val cleanedResponse = rawResponse
                    .replace("\\n", "\n")
                    .lines()
                    .map {
                        it.removePrefix("Перевод:")
                            .removePrefix("Translation:")
                            .removePrefix("Russian:")
                            .trim(' ', '"', '«', '»')
                    }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" ")

                val hasValidTargetText = if (targetLang == TargetLang.EN) {
                    cleanedResponse.any { it in 'a'..'z' || it in 'A'..'Z' }
                } else {
                    cleanedResponse.any { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }
                }

                lastUsedElapsedMs = SystemClock.elapsedRealtime()
                if (cleanedResponse.isNotBlank() && hasValidTargetText) {
                    lastErrorMessage = null
                    scheduleIdleUnload(idleTimeoutMinutes)
                    cleanedResponse
                } else {
                    lastErrorMessage = getCurrentAppStrings(context).aiErrWrongLanguage
                    scheduleIdleUnload(idleTimeoutMinutes)
                    null
                }
            } catch (e: Exception) {
                e.printStackTrace()
                lastErrorMessage = e.localizedMessage ?: e.javaClass.simpleName
                null
            }
        }
    }

    suspend fun analyzeSentenceGrammar(
        context: Context,
        sentence: String,
        lang: WordLang,
        idleTimeoutMinutes: Int = 5,
        targetLang: TargetLang = TargetLang.RU
    ): String? = withContext(Dispatchers.IO) {
        if (!isModelDownloaded(context)) return@withContext null
        val cleanSentence = sentence.trim().take(600)
        if (cleanSentence.isBlank()) return@withContext null

        val langName = when (lang) {
            WordLang.EN -> "английского"
            WordLang.ZH -> "китайского"
            WordLang.DE -> "немецкого"
            WordLang.JA -> "японского"
            WordLang.RU -> "русского"
            WordLang.UNKNOWN -> "иностранного"
        }

        val prompt = if (targetLang == TargetLang.EN) {
            val srcLangEn = when (lang) {
                WordLang.EN -> "English"
                WordLang.ZH -> "Chinese"
                WordLang.DE -> "German"
                WordLang.JA -> "Japanese"
                WordLang.RU -> "Russian"
                WordLang.UNKNOWN -> "foreign"
            }
            """
You are an experienced linguist and editor. Provide a lively, insightful breakdown of this $srcLangEn sentence in English for an intermediate/advanced learner.
Strict rules:
1. DO NOT repeat the sentence itself and DO NOT state textbook basics (like "SVO word order" or "past tense").
2. Highlight 2–4 genuinely interesting nuances:
   • Idioms, phrasal verbs, or set expressions and their figurative meaning in context.
   • Subtle grammatical constructions, inversions, subjunctive mood (or for Chinese: measure words, resultative/directional complements, particles 了/着/过/把/被).
   • Nuances of vocabulary choice.
3. If there are no idioms, do not invent them — focus only on grammar and vocabulary.
4. Format: strictly 2–4 short paragraphs. Start each bullet with "• Short title: explanation" (NO Markdown symbols like *, **, or #).

Sentence: "$cleanSentence"

Analysis:
""".trimIndent()
        } else {
            """
Ты опытный лингвист и редактор. Сделай живой, глубокий разбор этого предложения с $langName языка для человека, который уже знает базу и хочет уловить тонкости.
Строгие правила:
1. НЕ повторяй само предложение и НЕ пиши банальности из учебника (не пиши про «порядок слов субъект-объект-действие», «прошедшее время» или «соединено союзом and»).
2. Выдели 2–4 самых интересных момента, которые реально помогают понять текст глубже:
   • Идиомы, фразовые глаголы, устойчивые обороты и их переносный смысл в контексте.
   • Неочевидные грамматические конструкции, инверсии, сослагательное наклонение (или для китайского — счётные слова, модификаторы результата/направления, частицы 了/着/过/把/被).
   • Тонкие оттенки лексики (почему выбрано именно это слово, а не синоним).
3. Если в предложении нет идиом — не выдумывай их, разбери только грамматику и лексику.
4. Формат ответа: строго 2–4 коротких абзаца. Каждый пункт начинай с «• Короткий заголовок: текст разбора» (НЕ пиши слова «Название:» или «Объяснение:» и не используй символы Markdown вроде *, ** и #).

Предложение: "$cleanSentence"

Разбор:
""".trimIndent()
        }

        inferenceMutex.withLock {
            try {
                if (engineInstance == null) {
                    val config = EngineConfig(
                        modelPath = getModelFile(context).absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = context.cacheDir.absolutePath
                    )
                    val engine = Engine(config)
                    engine.initialize()
                    engineInstance = engine
                }

                val rawResponse = engineInstance!!.createConversation().use { conversation ->
                    conversation.sendMessage(Message.of(prompt)).toString()
                }
                val cleaned = rawResponse
                    .replace("\\n", "\n")
                    .replace("**", "")
                    .replace("*", "")
                    .replace("### ", "")
                    .replace("## ", "")
                    .lines()
                    .map { line ->
                        var t = line.trim()
                        if (t.startsWith("- ")) t = "• " + t.removePrefix("- ").trim()
                        t = t.replace(Regex("^•\\s*Название:\\s*", RegexOption.IGNORE_CASE), "• ")
                            .replace(Regex("^Объяснение:\\s*", RegexOption.IGNORE_CASE), "")
                        t
                    }
                    .filter { it.isNotBlank() && !it.startsWith("Разбор предложения") }
                    .joinToString("\n")
                    .removePrefix("Разбор:")
                    .removePrefix("Analysis:")
                    .trim()

                lastUsedElapsedMs = SystemClock.elapsedRealtime()
                scheduleIdleUnload(idleTimeoutMinutes)
                if (cleaned.isNotBlank()) cleaned else null
            } catch (e: Exception) {
                e.printStackTrace()
                lastErrorMessage = e.localizedMessage ?: getCurrentAppStrings(context).aiErrAnalysisFailed
                null
            }
        }
    }
}