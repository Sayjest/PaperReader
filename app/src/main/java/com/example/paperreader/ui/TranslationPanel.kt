package com.example.paperreader.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.paperreader.LocalAppStrings
import com.example.paperreader.data.DictionaryEngine
import com.example.paperreader.data.FavoriteWord
import com.example.paperreader.data.FavoritesManager
import com.example.paperreader.data.PhraseLookupResult
import com.example.paperreader.data.WordLang
import com.example.paperreader.data.WordLookupResult
import com.example.paperreader.ui.theme.*

fun getToneColor(tone: Int): Color = when (tone) {
    1 -> Tone1Red
    2 -> Tone2Green
    3 -> Tone3Blue
    4 -> Tone4Purple
    else -> Tone5Gray
}

@Composable
fun TranslationPanel(
    wordResult: WordLookupResult?,
    phraseResult: PhraseLookupResult?,
    bookTitle: String = "",
    isLoading: Boolean,
    showTranscription: Boolean,
    ttsEnabled: Boolean,
    blurTranslation: Boolean = false,
    onToggleBlurTranslation: () -> Unit = {},
    onStartAutoReadFromHere: () -> Unit = {},
    bgCard: Color,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onSpeak: (String, WordLang) -> Unit,
    onTranslateSentence: () -> Unit,
    onRetryAlternative: (() -> Unit)? = null,
    onFavoriteChanged: () -> Unit,
    onClose: () -> Unit,
    phraseAnalysisText: String? = null,
    isAnalyzingPhrase: Boolean = false,
    onAnalyzePhrase: (() -> Unit)? = null,
    ) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var isFav by remember(wordResult?.word) {
        mutableStateOf(wordResult?.let { FavoritesManager.isFavorite(context, it.word) } ?: false)
    }
    var isDefExpanded by remember(wordResult?.word) { mutableStateOf(false) }
    var isPanelExpanded by remember(wordResult?.word, phraseResult?.phrase, phraseAnalysisText != null) {
        mutableStateOf(false)
    }
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val maxPanelHeight = when {
        isPanelExpanded && phraseAnalysisText != null -> (screenHeightDp * 0.88f).dp
        phraseAnalysisText != null -> (screenHeightDp * 0.56f).dp.coerceIn(240.dp, 400.dp)
        else -> (screenHeightDp * 0.46f).dp.coerceIn(200.dp, 320.dp)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxPanelHeight)
            .animateContentSize()
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(bgCard)
            .border(1.dp, borderColor, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = if (phraseAnalysisText != null) 4.dp else 14.dp,
                bottom = 14.dp
            )
    ) {
        if (phraseAnalysisText != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .pointerInput(Unit) {
                        var totalDy = 0f
                        detectDragGestures(
                            onDragStart = { totalDy = 0f },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                totalDy += dragAmount.y
                            },
                            onDragEnd = {
                                if (totalDy < -25f) {
                                    isPanelExpanded = true
                                } else if (totalDy > 25f) {
                                    if (isPanelExpanded) {
                                        isPanelExpanded = false
                                    } else {
                                        onClose()
                                    }
                                }
                            }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { isPanelExpanded = !isPanelExpanded },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(textMuted.copy(alpha = 0.42f))
                )
            }
        }

        if (isLoading) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = textMain)
                Spacer(modifier = Modifier.width(12.dp))
                Text(strings.translating, color = textMuted, fontSize = 14.sp)
            }
            return@Column
        }

        // Вариант 1: Перевод выделенного куска текста или целого предложения
        if (phraseResult != null && wordResult == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.sourcePrefix(phraseResult.sourceLabel),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = FavoriteText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(FavoriteBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
                if (onAnalyzePhrase != null) {
                    IconButton(
                        onClick = onAnalyzePhrase,
                        enabled = !isAnalyzingPhrase,
                        modifier = Modifier.size(30.dp)
                    ) {
                        if (isAnalyzingPhrase) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = textMain)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = strings.analyzePhraseDesc,
                                tint = if (phraseAnalysisText != null) textMain else textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (ttsEnabled && phraseResult.phrase.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = {
                                        val lang = DictionaryEngine.detectLanguage(phraseResult.phrase)
                                        onSpeak(phraseResult.phrase, lang)
                                    },
                                    onLongClick = onStartAutoReadFromHere
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = strings.speakHoldForAutoReadDesc,
                                tint = textMain,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (onRetryAlternative != null) {
                        IconButton(onClick = onRetryAlternative, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = strings.altTranslationDesc,
                                tint = textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = textMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 6.dp)
            ) {
                Text(text = phraseResult.phrase, fontSize = 14.sp, color = textMuted, fontStyle = FontStyle.Italic)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = phraseResult.russianTranslation, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = textMain)

                if (phraseAnalysisText != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = borderColor.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.analysisHeader,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMuted,
                        letterSpacing = 0.8.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val formattedAnalysis = remember(phraseAnalysisText) {
                        buildAnnotatedString {
                            val lines = phraseAnalysisText.replace("**", "").lines()
                            lines.forEachIndexed { idx, rawLine ->
                                if (idx > 0) append("\n")
                                val line = rawLine.trim()
                                val colonIdx = line.indexOf(':')
                                if (colonIdx in 1..42) {
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = textMain)) {
                                        append(line.substring(0, colonIdx + 1))
                                    }
                                    append(line.substring(colonIdx + 1))
                                } else {
                                    append(line)
                                }
                            }
                        }
                    }
                    Text(
                        text = formattedAnalysis,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = textMain
                    )
                }
            }
            return@Column
        }

        // Вариант 2: Перевод отдельного слова
        val item = wordResult ?: return@Column
        val isNotFound = item.russianTranslation.startsWith("Перевод слова не найден")

        // 1. Фиксированная верхняя шапка (никогда не уезжает при прокрутке)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.word,
                        fontSize = if (item.word.length > 14) 17.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMain,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showTranscription) {
                        Spacer(modifier = Modifier.width(10.dp))
                        if (item.pinyinSyllables.isNotEmpty()) {
                            val annotated = buildAnnotatedString {
                                item.pinyinSyllables.forEachIndexed { idx, syl ->
                                    if (idx > 0) append(" ")
                                    withStyle(SpanStyle(color = getToneColor(syl.tone), fontWeight = FontWeight.SemiBold)) { append(syl.text) }
                                }
                            }
                            Text(text = annotated, fontSize = 15.sp)
                        } else if (item.transcription.isNotBlank()) {
                            Text(text = item.transcription, fontSize = 14.sp, color = textMuted)
                        }
                    }
                }
            }

            if (ttsEnabled) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = { onSpeak(item.word, item.lang) },
                            onLongClick = onStartAutoReadFromHere
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = strings.speakHoldForAutoReadDesc,
                        tint = textMain,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isFav) FavoriteBg else Color.Transparent)
                    .clickable {
                        if (isFav) {
                            FavoritesManager.remove(context, item.word)
                            isFav = false
                        } else {
                            FavoritesManager.addOrUpdate(
                                context,
                                FavoriteWord(
                                    word = item.word,
                                    lang = item.lang,
                                    transcription = item.transcription,
                                    nativeDefinition = item.nativeDefinition,
                                    russianTranslation = item.russianTranslation,
                                    bookTitle = bookTitle
                                )
                            )
                            isFav = true
                        }
                        onFavoriteChanged()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                    contentDescription = strings.addToFavoritesDesc,
                    tint = if (isFav) FavoriteText else textMain,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = textMuted, modifier = Modifier.size(18.dp))
            }
        }

        // 2. Прокручиваемая средняя часть (перевод + компактный толковый словарь)
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp)
        ) {
            item.detectedPhrase?.let { idiom ->
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(ActiveWordBg.copy(alpha = 0.7f)).padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.detectedPhraseLabel(idiom.phrase), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Text(strings.sourcePrefix(idiom.sourceLabel), fontSize = 10.sp, color = FavoriteText)
                    }
                    Text(idiom.russianTranslation, fontSize = 14.sp, color = TextPrimary, modifier = Modifier.padding(top = 2.dp))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            val isFallbackEn = item.russianTranslation.startsWith("[EN] ")
            val displayTranslation = if (isFallbackEn) item.russianTranslation.removePrefix("[EN] ") else item.russianTranslation

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isFallbackEn) strings.translationHeaderEn else strings.translationHeader,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFallbackEn) FavoriteText else textMuted
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (blurTranslation) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (blurTranslation) strings.showTranslationDesc else strings.hideTranslationDesc,
                        tint = textMuted.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .clickable { onToggleBlurTranslation() }
                    )
                }
                if (item.sourceLabel.isNotBlank()) {
                    Text(
                        text = item.sourceLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = FavoriteText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(FavoriteBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            val isAnyNotFound = isNotFound || item.russianTranslation == "Перевод не найден"
            val effectiveBlur = blurTranslation && !isAnyNotFound
            val supportsNativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (effectiveBlur) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable(enabled = !isAnyNotFound) { onToggleBlurTranslation() }
                    .padding(horizontal = if (effectiveBlur) 8.dp else 0.dp, vertical = if (effectiveBlur) 6.dp else 2.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = displayTranslation,
                    fontSize = if (isAnyNotFound) 14.sp else 17.sp,
                    fontWeight = if (isAnyNotFound) FontWeight.Normal else FontWeight.Medium,
                    color = when {
                        effectiveBlur && !supportsNativeBlur -> Color.Transparent
                        isAnyNotFound -> textMuted
                        else -> textMain
                    },
                    modifier = if (effectiveBlur && supportsNativeBlur) Modifier.blur(10.dp) else Modifier
                )
                if (effectiveBlur) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = textMain.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.tapToReveal,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = textMain.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            if (item.nativeDefinition.isNotBlank() || item.baseForm.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                val isLongDef = if (item.lang == WordLang.ZH) item.nativeDefinition.length > 55 else item.nativeDefinition.length > 140

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.nativeDefHeader, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = textMuted)
                    if (isLongDef) {
                        Text(
                            text = if (isDefExpanded) strings.collapse else strings.moreEllipsis,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FavoriteText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { isDefExpanded = !isDefExpanded }
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Text(
                        text = item.baseForm.ifBlank { item.word },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textMain
                    )
                    if (item.pinyinSyllables.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val annotated = buildAnnotatedString {
                            item.pinyinSyllables.forEachIndexed { idx, syl ->
                                if (idx > 0) append(" ")
                                withStyle(SpanStyle(color = getToneColor(syl.tone), fontWeight = FontWeight.SemiBold)) {
                                    append(syl.text)
                                }
                            }
                        }
                        Text(text = annotated, fontSize = 14.sp)
                    } else if (item.baseTranscription.isNotBlank() || item.transcription.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.baseTranscription.ifBlank { item.transcription },
                            fontSize = 13.sp,
                            color = textMuted
                        )
                    }
                }
                if (item.nativeDefinition.isNotBlank()) {
                    Text(
                        text = item.nativeDefinition,
                        fontSize = 13.sp,
                        color = textMain.copy(alpha = 0.85f),
                        lineHeight = 18.sp,
                        maxLines = if (isDefExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .clickable(enabled = isLongDef) { isDefExpanded = !isDefExpanded }
                    )
                }
            }
        }
        // 3. Фиксированная нижняя кнопка (всегда на виду, не убегает)
        Spacer(modifier = Modifier.height(8.dp))
        if (isNotFound) {
            Button(
                onClick = onTranslateSentence,
                modifier = Modifier.fillMaxWidth().height(38.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Translate,
                    contentDescription = null,
                    tint = textMain,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.translateWholeSentence,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textMain
                )
            }
        } else {
            OutlinedButton(
                onClick = onTranslateSentence,
                modifier = Modifier.fillMaxWidth().height(38.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, borderColor),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Translate,
                    contentDescription = null,
                    tint = textMain,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.translateWholeSentence,
                    fontSize = 13.sp,
                    color = textMain
                )
            }
        }
    }
}
