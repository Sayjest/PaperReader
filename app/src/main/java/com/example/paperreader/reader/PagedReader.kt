package com.example.paperreader.reader

import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.paperreader.AppConfig
import com.example.paperreader.audio.AudioPlayerDialog
import com.example.paperreader.audio.BookAudioPlayerController
import com.example.paperreader.audio.BookTtsAutoReader
import com.example.paperreader.data.BookmarkItem
import com.example.paperreader.data.BookmarksManager
import com.example.paperreader.data.DictionaryEngine
import com.example.paperreader.data.FavoriteWord
import com.example.paperreader.data.FavoritesManager
import com.example.paperreader.LocalAppStrings
import com.example.paperreader.data.OfflineAiTranslator
import com.example.paperreader.data.PhraseLookupResult
import com.example.paperreader.R
import com.example.paperreader.ReaderSettings
import com.example.paperreader.ui.TranslationPanel
import com.example.paperreader.data.WordLang
import com.example.paperreader.data.WordLookupResult
import com.example.paperreader.ui.theme.ActiveWordBg
import com.example.paperreader.ui.theme.CreamBg
import com.example.paperreader.ui.theme.MintBg
import com.example.paperreader.ui.theme.ParchmentBg
import com.example.paperreader.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PagedReaderScreen(
    book: BookItem?,
    fullText: String,
    settings: ReaderSettings,
    isPhoneLandscape: Boolean = false,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    bgCard: Color,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    highlightQuote: String? = null,
    onClearHighlight: () -> Unit = {},
    onSpeak: (String, WordLang) -> Unit,
    registerVolumeHandler: (((Int) -> Boolean)?) -> Unit,
    onUpdateSettings: (ReaderSettings) -> Unit = {},
    onSaveAnchor: (Int) -> Unit = {},
    onSaveProgress: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    if (book == null || fullText.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(strings.noBookOpen, color = textMuted, fontSize = 15.sp)
        }
        return
    }

    val isCustomBg = !settings.isDarkMode && settings.bgThemeId == "CUSTOM"
    val effectiveTextMain = when {
        settings.isDarkMode -> textMain
        isCustomBg && settings.customBgLightText -> Color(0xFFF9F8F4)
        isCustomBg && !settings.customBgLightText -> Color(0xFF1A1A1A)
        else -> Color(0xFF222222)
    }
    val effectiveTextMuted = when {
        settings.isDarkMode -> textMuted
        isCustomBg && settings.customBgLightText -> Color(0xFFD6D4CE)
        else -> Color(0xFF5C584F)
    }
    val textShadow = if (isCustomBg) {
        Shadow(
            color = if (settings.customBgLightText) Color.Black.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.85f),
            offset = Offset(0f, 1.5f),
            blurRadius = 4f
        )
    } else null

    val fontFamily = if (settings.useSerif) FontFamily.Serif else FontFamily.SansSerif
    val textStyle = remember(settings.fontSize, fontFamily, effectiveTextMain, textShadow) {
        TextStyle(
            fontSize = settings.fontSize.sp,
            lineHeight = (settings.fontSize * 1.45f).sp,
            fontFamily = fontFamily,
            color = effectiveTextMain,
            shadow = textShadow,
            lineBreak = LineBreak.Simple
        )
    }

    var tappedWordRange by remember { mutableStateOf<IntRange?>(null) }
    var searchHighlightGlobalRange by remember { mutableStateOf<IntRange?>(null) }
    var tappedWordGlobalStart by remember { mutableIntStateOf(-1) }
    var globalSelection by remember { mutableStateOf<IntRange?>(null) }
    var isDraggingSelection by remember { mutableStateOf(false) }
    var selectionBarAlignment by remember { mutableStateOf(Alignment.BottomCenter) }
    var selectedSentence by remember { mutableStateOf("") }
    var wordResult by remember { mutableStateOf<WordLookupResult?>(null) }
    var phraseResult by remember { mutableStateOf<PhraseLookupResult?>(null) }
    var phraseAnalysisText by remember { mutableStateOf<String?>(null) }
    var isAnalyzingPhrase by remember { mutableStateOf(false) }
    var analyzeJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(phraseResult) {
        analyzeJob?.cancel()
        analyzeJob = null
        phraseAnalysisText = null
        isAnalyzingPhrase = false
    }

    var isTranslating by remember { mutableStateOf(false) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var anchorCharIndex by remember(book.id) { mutableIntStateOf(book.anchorCharIndex) }

    var anchorOffsetY by rememberSaveable(book.id) { mutableFloatStateOf(160f) }
    var isTocOpen by rememberSaveable { mutableStateOf(false) }
    var isImmersiveHudVisible by remember { mutableStateOf(false) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var pillOffsetY by rememberSaveable { mutableFloatStateOf(0f) }

    LaunchedEffect(isFullscreen) {
        if (!isFullscreen) isImmersiveHudVisible = false
    }

    LaunchedEffect(isImmersiveHudVisible, hudInteractionTick) {
        if (isImmersiveHudVisible) {
            delay(3500L)
            isImmersiveHudVisible = false
        }
    }

    var isAudioDialogOpen by rememberSaveable { mutableStateOf(false) }
    var zoomedImageFile by remember { mutableStateOf<File?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchMatches by remember { mutableStateOf<List<IntRange>>(emptyList()) }
    var currentMatchIdx by remember { mutableIntStateOf(0) }

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val cutoutInsets = if (isFullscreen) WindowInsets.displayCutout else WindowInsets(0, 0, 0, 0)
        val cutoutLeftPx = cutoutInsets.getLeft(density, LayoutDirection.Ltr)
        val cutoutRightPx = cutoutInsets.getRight(density, LayoutDirection.Ltr)
        val cutoutTopPx = cutoutInsets.getTop(density)
        val cutoutBottomPx = cutoutInsets.getBottom(density)

        val effectiveMaxWidth = if (isPhoneLandscape) maxWidth else minOf(maxWidth, 650.dp)
        val horizPadDp = if (isPhoneLandscape && !isFullscreen) 90.dp else 44.dp
        val vertPadDp = when {
            isFullscreen && isPhoneLandscape -> 20.dp
            isFullscreen -> 28.dp
            isPhoneLandscape -> 42.dp
            else -> 78.dp
        }
        val widthPx = (with(density) { (effectiveMaxWidth - horizPadDp).roundToPx() } - cutoutLeftPx - cutoutRightPx).coerceAtLeast(100)
        val heightPx = (with(density) { (maxHeight - vertPadDp).roundToPx() } - cutoutTopPx - cutoutBottomPx).coerceAtLeast(100)
        val maxAnchorY = (constraints.maxHeight.toFloat() - with(density) { 96.dp.toPx() }).coerceAtLeast(60f)
        val maxPillShift = (constraints.maxHeight.toFloat() / 2f - with(density) { 64.dp.toPx() }).coerceAtLeast(40f)
        val cacheKey = "${AppConfig.PAGE_CACHE_VERSION}_${book.id}_${settings.fontSize}_${settings.useSerif}_${widthPx}x$heightPx"

        var pages by remember(cacheKey) { mutableStateOf(PageCache.get(context, cacheKey) ?: emptyList()) }
        var isPaginating by remember(cacheKey) { mutableStateOf(PageCache.get(context, cacheKey) == null) }

        val initialPage = remember(book.id, pages.size) {
            val idx = pages.indexOfLast { it.startCharIndex <= book.currentCharIndex }
            if (idx >= 0) idx else 0
        }
        val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pages.size.coerceAtLeast(1) })
        val scrollBlocks = remember(book.id, settings.isScrollMode) {
            if (settings.isScrollMode) buildScrollBlocks(fullText) else emptyList()
        }
        val initialScrollBlockIdx = remember(book.id, scrollBlocks.size) {
            if (scrollBlocks.isEmpty()) 0
            else scrollBlocks.indexOfLast { it.startCharIndex <= book.currentCharIndex }.coerceAtLeast(0)
        }
        val verticalListState = rememberLazyListState(
            initialFirstVisibleItemIndex = initialScrollBlockIdx
        )
        val firstVisibleBlockIdx by remember { derivedStateOf { verticalListState.firstVisibleItemIndex } }
        val scrollPercent = remember(firstVisibleBlockIdx, scrollBlocks.size) {

        if (scrollBlocks.isEmpty()) 0
            else {
                val curChar = scrollBlocks.getOrNull(verticalListState.firstVisibleItemIndex)?.startCharIndex ?: 0
                ((curChar.toFloat() / fullText.length.coerceAtLeast(1).toFloat()) * 100f)
                    .roundToInt()
                    .coerceIn(0, 100)
            }
        }
        val progressLabel = if (settings.isScrollMode) {
            "$scrollPercent%"
        } else {
            "${pagerState.currentPage + 1}/${pages.size}"
        }
        LaunchedEffect(settings.isScrollMode, firstVisibleBlockIdx, scrollBlocks.size) {
            if (settings.isScrollMode && scrollBlocks.isNotEmpty()) {
                val block = scrollBlocks.getOrNull(verticalListState.firstVisibleItemIndex)
                if (block != null) {
                    onSaveProgress(block.startCharIndex)
                }
                if (settings.autoHideTranslation && highlightQuote == null && !isSearchOpen) {
                    tappedWordRange = null; wordResult = null; phraseResult = null
                }
            }
        }

        val scope = rememberCoroutineScope()

        LaunchedEffect(cacheKey, settings.isScrollMode) {
            if (settings.isScrollMode) {
                isPaginating = false
                return@LaunchedEffect
            }
            val savedCharPos = book.currentCharIndex

            val cached = PageCache.get(context, cacheKey)
            if (cached != null) {
                pages = cached
                isPaginating = false
                val targetIdx = cached.indexOfLast { it.startCharIndex <= savedCharPos }.coerceAtLeast(0)
                pagerState.scrollToPage(targetIdx)
                return@LaunchedEffect
            }

            isPaginating = true
            try {
                val lineHeight = textMeasurer.measure("Ag你好", style = textStyle).size.height.coerceAtLeast(20)
                val linesPerPage = (heightPx / lineHeight).coerceAtLeast(3)
                val charsPerLine = (widthPx / (settings.fontSize * density.density * 0.52f)).toInt().coerceAtLeast(15)
                val exactChunk = (linesPerPage * charsPerLine).coerceAtLeast(100)

                val startPos = savedCharPos.coerceIn(0, (fullText.length - 1).coerceAtLeast(0))
                val quickEnd = (startPos + exactChunk).coerceAtMost(fullText.length)
                pages = listOf(BookPage(fullText.substring(startPos, quickEnd), startPos))

                val computed = withContext(Dispatchers.Default) {
                    exactPaginate(fullText, textMeasurer, textStyle, widthPx, heightPx)
                }
                PageCache.put(context, cacheKey, computed)
                pages = computed

                val targetIdx = computed.indexOfLast { it.startCharIndex <= savedCharPos }.coerceAtLeast(0)
                pagerState.scrollToPage(targetIdx)
            } finally {
                isPaginating = false
            }
        }
        LaunchedEffect(highlightQuote, pages.size) {
            val quote = highlightQuote?.trim()
            if (!quote.isNullOrBlank() && pages.size > 1) {
                var targetPage = pages.indexOfLast { it.startCharIndex <= book.currentCharIndex }.coerceAtLeast(0)
                var pageText = pages.getOrNull(targetPage)?.text.orEmpty()
                var startIdx = pageText.indexOf(quote)
                if (startIdx < 0) {
                    val found = pages.indexOfFirst { it.text.contains(quote) }
                    if (found >= 0) {
                        targetPage = found
                        pageText = pages[found].text
                        startIdx = pageText.indexOf(quote)
                    }
                }
                if (startIdx >= 0) {
                    if (pagerState.currentPage != targetPage) pagerState.scrollToPage(targetPage)
                    tappedWordRange = startIdx until (startIdx + quote.length)
                    delay(3000L)
                    tappedWordRange = null
                    onClearHighlight()
                }
            }
        }

        LaunchedEffect(pagerState.currentPage, pages.size, isPaginating) {
            isImmersiveHudVisible = false
            if (!isPaginating && pages.size > 1) {
                pages.getOrNull(pagerState.currentPage)?.let { page ->
                    val anchorPos = if (pagerState.currentPage == 0) 0 else page.startCharIndex + (page.text.length / 3)
                    onSaveProgress(anchorPos)
                }
            }
            if (settings.autoHideTranslation && highlightQuote == null && !isSearchOpen) {
                tappedWordRange = null; wordResult = null; phraseResult = null
            }
        }

        LaunchedEffect(settings.autoTranslateDictToRu) {
            val currentWord = wordResult?.word
            if (!currentWord.isNullOrBlank() && phraseResult == null) {
                isTranslating = true
                wordResult = DictionaryEngine.lookupWord(
                    context = context,
                    rawWord = currentWord,
                    surroundingContext = selectedSentence,
                    autoTranslateToRu = settings.autoTranslateDictToRu,
                    useOnline = settings.useOnlineTranslator,
                    useGoogleMlKit = settings.useGoogleMlKit
                )
                isTranslating = false
            }
        }

        LaunchedEffect(settings.useGoogleMlKit) {
            if (!settings.useGoogleMlKit) return@LaunchedEffect

            val currentWord = wordResult?.word
            val currentPhrase = phraseResult?.phrase
            if (!currentWord.isNullOrBlank() && phraseResult == null) {
                isTranslating = true
                wordResult = DictionaryEngine.lookupWord(
                    context = context,
                    rawWord = currentWord,
                    surroundingContext = selectedSentence,
                    autoTranslateToRu = settings.autoTranslateDictToRu,
                    useOnline = settings.useOnlineTranslator,
                    useGoogleMlKit = true
                )
                isTranslating = false
            } else if (!currentPhrase.isNullOrBlank() && wordResult == null) {
                isTranslating = true
                phraseResult = DictionaryEngine.translatePhrase(
                    context = context,
                    rawPhrase = currentPhrase,
                    useOnline = settings.useOnlineTranslator,
                    useGoogleMlKit = true,
                    surroundingSentence = selectedSentence,
                    isLiteraryStyle = settings.literaryTranslationStyle,
                    idleTimeoutMinutes = settings.aiIdleTimeoutMinutes
                )
                isTranslating = false
            }
        }

        fun highlightMatchOnPage(targetPage: Int, globalRange: IntRange) {
            searchHighlightGlobalRange = globalRange
        }

        LaunchedEffect(searchQuery, fullText, isPaginating, settings.isScrollMode) {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                searchMatches = emptyList()
                currentMatchIdx = 0
                searchHighlightGlobalRange = null
                return@LaunchedEffect
            }

            val pageNum = q.toIntOrNull()
            if (!settings.isScrollMode && pageNum != null && pageNum in 1..pages.size && pages.isNotEmpty() && !isPaginating) {
                tappedWordRange = null
                searchHighlightGlobalRange = null
                pagerState.scrollToPage(pageNum - 1)
            }

            val found = withContext(Dispatchers.Default) {
                val words = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (words.isEmpty()) return@withContext emptyList()
                val pattern = words.joinToString("\\s+") { Regex.escape(it) }
                val regex = Regex(pattern, RegexOption.IGNORE_CASE)
                regex.findAll(fullText).map { it.range }.toList()
            }
            searchMatches = found
            val safeMatchIdx = currentMatchIdx.coerceIn(0, (found.size - 1).coerceAtLeast(0))
            currentMatchIdx = safeMatchIdx
            if (found.isNotEmpty()) {
                val range = found[safeMatchIdx]
                if (settings.isScrollMode && scrollBlocks.isNotEmpty()) {
                    val targetBlock = scrollBlocks.indexOfLast { it.startCharIndex <= range.first }.coerceAtLeast(0)
                    verticalListState.scrollToItem(targetBlock)
                    searchHighlightGlobalRange = range
                } else if (pageNum == null && pages.isNotEmpty() && !isPaginating) {
                    val targetPage = pages.indexOfLast { it.startCharIndex <= range.first }.coerceAtLeast(0)
                    if (pagerState.currentPage != targetPage) {
                        pagerState.scrollToPage(targetPage)
                    }
                    highlightMatchOnPage(targetPage, range)
                }
            } else {
                searchHighlightGlobalRange = null
            }
        }

        fun jumpToMatch(index: Int) {
            if (searchMatches.isEmpty()) return
            val wrapped = ((index % searchMatches.size) + searchMatches.size) % searchMatches.size
            currentMatchIdx = wrapped
            val range = searchMatches[wrapped]
            scope.launch {
                if (settings.isScrollMode && scrollBlocks.isNotEmpty()) {
                    val targetBlock = scrollBlocks.indexOfLast { it.startCharIndex <= range.first }.coerceAtLeast(0)
                    verticalListState.scrollToItem(targetBlock)
                    searchHighlightGlobalRange = range
                } else if (pages.isNotEmpty()) {
                    val targetPage = pages.indexOfLast { it.startCharIndex <= range.first }.coerceAtLeast(0)
                    pagerState.scrollToPage(targetPage)
                    highlightMatchOnPage(targetPage, range)
                }
            }
        }

        val isTranslationPanelVisible = isTranslating || wordResult != null || phraseResult != null
        val isAudioPlaying = BookAudioPlayerController.isPlaying
        val isAutoReadingThisBook = BookTtsAutoReader.isAutoReading &&
                !BookTtsAutoReader.isPausedForLookup &&
                BookTtsAutoReader.activeBookId == book.id
        val isAnyAudioActive = isAudioPlaying || isAutoReadingThisBook
        val autoReadRange = if (isAutoReadingThisBook) BookTtsAutoReader.currentUtteranceRange else null

        LaunchedEffect(autoReadRange, settings.isScrollMode, scrollBlocks.size) {
            val range = autoReadRange ?: return@LaunchedEffect
            if (settings.isScrollMode && scrollBlocks.isNotEmpty()) {
                val targetBlock = scrollBlocks.indexOfLast { it.startCharIndex <= range.first }.coerceAtLeast(0)
                if (verticalListState.firstVisibleItemIndex != targetBlock) {
                    verticalListState.animateScrollToItem(targetBlock)
                }
            }
        }

        fun handleAudioQuickToggle() {
            if (isAutoReadingThisBook) {
                BookTtsAutoReader.stop(context)
                return
            }
            if (BookTtsAutoReader.isAutoReading && BookTtsAutoReader.isPausedForLookup && BookTtsAutoReader.activeBookId == book.id) {
                BookTtsAutoReader.resumeAfterWordLookup(context)
                return
            }
            if (isAudioPlaying) {
                BookAudioPlayerController.togglePlayPause(context, book.id)
                return
            }

            // Сбрасываем ручное выделение и поиск при запуске воспроизведения,
            // чтобы плашка не мешала и сразу видна была подсветка читаемого текста
            globalSelection = null
            tappedWordRange = null
            isSearchOpen = false

            val lastMode = BookTtsAutoReader.getLastSoundMode(context, book.id)
            if (lastMode == "TTS" && settings.ttsEnabled) {
                val pageStart = pages.getOrNull(pagerState.currentPage)?.startCharIndex ?: book.currentCharIndex
                BookTtsAutoReader.setBookTitle(book.title)
                BookTtsAutoReader.startOrResume(
                    context = context,
                    bookId = book.id,
                    fullText = fullText,
                    fallbackStartCharIndex = pageStart
                )
            } else {
                val started = BookAudioPlayerController.togglePlayPause(context, book.id)
                if (!started) {
                    if (settings.ttsEnabled) {
                        val pageStart = pages.getOrNull(pagerState.currentPage)?.startCharIndex ?: book.currentCharIndex
                        BookTtsAutoReader.setBookTitle(book.title)
                        BookTtsAutoReader.startOrResume(
                            context = context,
                            bookId = book.id,
                            fullText = fullText,
                            fallbackStartCharIndex = pageStart
                        )
                    } else {
                        isAudioDialogOpen = true
                    }
                }
            }
        }


        // Автоматически перелистываем страницу за голосом диктора
        LaunchedEffect(autoReadRange, pages.size, isPaginating) {
            val range = autoReadRange ?: return@LaunchedEffect
            if (pages.isNotEmpty() && !isPaginating) {
                val targetPage = pages.indexOfLast { it.startCharIndex <= range.first }.coerceAtLeast(0)
                if (pagerState.currentPage != targetPage) {
                    pagerState.animateScrollToPage(targetPage)
                }
            }
        }

        // Умная пауза при тапе по слову и возобновление после закрытия карточки перевода
        LaunchedEffect(isTranslationPanelVisible) {
            if (isTranslationPanelVisible) {
                BookTtsAutoReader.pauseForWordLookup()
            } else {
                BookTtsAutoReader.resumeAfterWordLookup(context)
            }
        }
        val isAnyOverlayOpen = isTranslationPanelVisible || isAudioDialogOpen || isTocOpen || isSearchOpen || zoomedImageFile != null
        LaunchedEffect(settings.volumeButtonsTurnPages, isAnyOverlayOpen, pagerState, pages.size) {
            if (settings.volumeButtonsTurnPages && !isAnyOverlayOpen) {
                registerVolumeHandler { delta ->
                    if (settings.isScrollMode) {
                        scope.launch {
                            verticalListState.animateScrollBy(delta * heightPx * 0.72f)
                        }
                        true
                    } else {
                        val target = pagerState.currentPage + delta
                        if (target in 0 until pages.size) {
                            scope.launch { pagerState.animateScrollToPage(target) }
                            true
                        } else false
                    }
                }
            } else {
                registerVolumeHandler(null)
            }
        }

        val hasCustomSelection = globalSelection != null
        val latestSettings by rememberUpdatedState(settings)

        @Composable
        fun VerticalScrollReaderContent(modifier: Modifier = Modifier) {
            LazyColumn(
                state = verticalListState,
                userScrollEnabled = !hasCustomSelection && !isTranslationPanelVisible,
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = modifier.fillMaxWidth()
            ) {
                items(scrollBlocks.size, key = { scrollBlocks[it].startCharIndex }) { idx ->
                    val block = scrollBlocks[idx]
                    val blockStart = block.startCharIndex
                    val blockEnd = blockStart + block.text.length

                    val localSelection = globalSelection?.let { gSel ->
                        val interStart = maxOf(gSel.first, blockStart)
                        val interEnd = minOf(gSel.last, blockEnd - 1)
                        if (interStart <= interEnd) {
                            val dispStart = mapRawPosToDisplay(block.text, interStart - blockStart)
                            val dispEnd = mapRawPosToDisplay(block.text, interEnd - blockStart + 1) - 1
                            if (dispStart <= dispEnd) dispStart..dispEnd else null
                        } else null
                    }

                    val localAutoRead = autoReadRange?.let { aSel ->
                        val interStart = maxOf(aSel.first, blockStart)
                        val interEnd = minOf(aSel.last, blockEnd - 1)
                        if (interStart <= interEnd) {
                            val dispStart = mapRawPosToDisplay(block.text, interStart - blockStart)
                            val dispEnd = mapRawPosToDisplay(block.text, interEnd - blockStart + 1) - 1
                            if (dispStart <= dispEnd) dispStart..dispEnd else null
                        } else null
                    }

                    val localSearchHighlight = searchHighlightGlobalRange?.let { sSel ->
                        val interStart = maxOf(sSel.first, blockStart)
                        val interEnd = minOf(sSel.last, blockEnd - 1)
                        if (interStart <= interEnd) {
                            val dispStart = mapRawPosToDisplay(block.text, interStart - blockStart)
                            val dispEnd = mapRawPosToDisplay(block.text, interEnd - blockStart + 1) - 1
                            if (dispStart <= dispEnd) dispStart..dispEnd else null
                        } else null
                    }

                    val activeTap = when {
                        localSelection != null -> null
                        localSearchHighlight != null -> localSearchHighlight
                        localAutoRead != null -> localAutoRead
                        else -> null
                    }

                    InteractiveSelectablePageText(
                        text = block.text,
                        pageGlobalOffset = blockStart,
                        isCurrentPage = true,
                        isScrollItem = true,
                        style = textStyle,
                        tappedRange = activeTap,
                        localSelectionRange = localSelection,
                        globalSelection = globalSelection,
                        isDragMode = settings.dragSelectionMode,
                        isTranslationOpen = isTranslationPanelVisible,
                        handleColor = effectiveTextMain,
                        onWordTap = { range, word, sentence ->
                            if (isSearchOpen) {
                                isSearchOpen = false
                                searchQuery = ""
                                searchHighlightGlobalRange = null
                            }
                            if (globalSelection != null) {
                                globalSelection = null
                                return@InteractiveSelectablePageText
                            }
                            if (DictionaryEngine.isTargetLanguageWord(word)) {
                                wordResult = null
                                phraseResult = null
                                return@InteractiveSelectablePageText
                            }
                            if (!latestSettings.translateOnTap) return@InteractiveSelectablePageText
                            val rawWordStart = blockStart + mapDisplayPosToRaw(block.text, range.first)
                            val rawWordEnd = blockStart + mapDisplayPosToRaw(block.text, range.last + 1) - 1
                            searchHighlightGlobalRange = rawWordStart..rawWordEnd.coerceAtLeast(rawWordStart)
                            tappedWordGlobalStart = rawWordStart
                            selectedSentence = sentence
                            wordResult = null
                            phraseResult = null
                            isTranslating = true
                            scope.launch {
                                val res = DictionaryEngine.lookupWord(
                                    context = context,
                                    rawWord = word,
                                    surroundingContext = sentence,
                                    autoTranslateToRu = latestSettings.autoTranslateDictToRu,
                                    useOnline = latestSettings.useOnlineTranslator,
                                    useGoogleMlKit = latestSettings.useGoogleMlKit
                                )
                                wordResult = res
                                isTranslating = false
                                if (latestSettings.autoAddWords && res.word.isNotBlank()) {
                                    FavoritesManager.addOrUpdate(
                                        context,
                                        FavoriteWord(
                                            word = res.word,
                                            lang = res.lang,
                                            transcription = res.transcription,
                                            nativeDefinition = res.nativeDefinition,
                                            russianTranslation = res.russianTranslation,
                                            bookTitle = book.title
                                        )
                                    )
                                }
                            }
                        },
                        onDismissTranslation = {
                            tappedWordRange = null
                            searchHighlightGlobalRange = null
                            wordResult = null
                            phraseResult = null
                        },
                        onUpdateGlobalSelection = { newGlobal ->
                            if (isSearchOpen) {
                                isSearchOpen = false
                                searchQuery = ""
                            }
                            if (newGlobal.isEmpty()) {
                                globalSelection = null
                            } else {
                                if (BookTtsAutoReader.isAutoReading) {
                                    BookTtsAutoReader.stop(context)
                                }
                                val rawFirst = if (newGlobal.first >= blockStart) {
                                    blockStart + mapDisplayPosToRaw(block.text, newGlobal.first - blockStart)
                                } else newGlobal.first
                                val rawLast = if (newGlobal.last >= blockStart) {
                                    blockStart + mapDisplayPosToRaw(block.text, newGlobal.last - blockStart + 1) - 1
                                } else newGlobal.last
                                globalSelection = rawFirst..rawLast.coerceAtLeast(rawFirst)
                            }
                            tappedWordRange = null; searchHighlightGlobalRange = null; wordResult = null; phraseResult = null
                        },
                        onExtendGlobalSelection = {},
                        onDragStateChanged = { isDraggingSelection = it },
                        onSelectionPlacementChanged = { selectionBarAlignment = it },
                        onRequestPageFlip = {},
                        bookId = book.id,
                        onImageClick = { file -> zoomedImageFile = file }
                    )
                }
            }
        }

        fun saveSelectionToBookmark() {
            val sel = globalSelection ?: return
            val safeStart = sel.first.coerceIn(0, fullText.length)
            val safeEnd = (sel.last + 1).coerceIn(safeStart, fullText.length)
            if (safeEnd <= safeStart) return

            val sentenceInfo = extractSentenceWithBounds(fullText, safeStart, safeEnd)
            BookmarksManager.addBookmark(
                context,
                BookmarkItem(
                    id = UUID.randomUUID().toString(),
                    bookId = book.id,
                    bookTitle = book.title,
                    fullSentence = sentenceInfo.first,
                    highlightStart = sentenceInfo.second.first,
                    highlightEnd = sentenceInfo.second.last + 1,
                    charIndex = safeStart,
                    lang = DictionaryEngine.detectLanguage(sentenceInfo.first)
                )
            )
            globalSelection = null
            Toast.makeText(context, strings.savedToBookmarksToast, Toast.LENGTH_SHORT).show()
        }
        fun setAnchorAtCurrentPage() {
            val currentPos = if (settings.isScrollMode) {
                scrollBlocks.getOrNull(verticalListState.firstVisibleItemIndex)?.startCharIndex ?: book.currentCharIndex
            } else {
                pages.getOrNull(pagerState.currentPage)?.startCharIndex ?: book.currentCharIndex
            }
            val wasAlreadySet = anchorCharIndex >= 0
            anchorCharIndex = currentPos
            onSaveAnchor(currentPos)

            val prefs = context.getSharedPreferences(AppConfig.PREFS_HINTS, Context.MODE_PRIVATE)
            if (!prefs.getBoolean("anchor_hint_shown", false)) {
                prefs.edit().putBoolean("anchor_hint_shown", true).apply()
                Toast.makeText(
                    context,
                    strings.anchorFirstHintToast,
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(
                    context,
                    if (wasAlreadySet) strings.anchorMovedToast else strings.anchorSetToast,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val latestIsFullscreen by rememberUpdatedState(isFullscreen)
        val latestOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var pinchAccum = 1f
                        var triggered = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size == 2) {
                                pressed.forEach { it.consume() }
                                val dCur = (pressed[0].position - pressed[1].position).getDistance()
                                val dPrev = (pressed[0].previousPosition - pressed[1].previousPosition).getDistance()
                                if (dPrev > 10f && dCur > 10f && !triggered) {
                                    pinchAccum *= (dCur / dPrev)
                                    if (!latestIsFullscreen && pinchAccum > 1.28f) {
                                        triggered = true
                                        latestOnToggleFullscreen()
                                    } else if (latestIsFullscreen && pinchAccum < 0.78f) {
                                        triggered = true
                                        latestOnToggleFullscreen()
                                    }
                                }
                            } else {
                                pinchAccum = 1f
                                triggered = false
                            }
                        }
                    }
                }
        ) {

        ReaderBackgroundLayer(settings = settings, bgCard = bgCard)

            if (isPhoneLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(cutoutInsets)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        if (!isFullscreen) {
                            Text(
                                text = book.title,
                                fontSize = 11.sp,
                                color = effectiveTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        if (settings.isScrollMode) {
                            VerticalScrollReaderContent(modifier = Modifier.weight(1f))
                        } else {
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = !hasCustomSelection && !isTranslationPanelVisible,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) { pageIndex ->
                                val page = pages.getOrNull(pageIndex) ?: BookPage("", 0)
                                val pageStart = page.startCharIndex
                                val pageEnd = pageStart + page.text.length

                                val localSelection = globalSelection?.let { gSel ->
                                    val interStart = maxOf(gSel.first, pageStart)
                                    val interEnd = minOf(gSel.last, pageEnd - 1)
                                    if (interStart <= interEnd) {
                                        val dispStart =
                                            mapRawPosToDisplay(page.text, interStart - pageStart)
                                        val dispEnd =
                                            mapRawPosToDisplay(
                                                page.text,
                                                interEnd - pageStart + 1
                                            ) - 1
                                        if (dispStart <= dispEnd) dispStart..dispEnd else null
                                    } else null
                                }

                                val localAutoRead = autoReadRange?.let { aSel ->
                                    val interStart = maxOf(aSel.first, pageStart)
                                    val interEnd = minOf(aSel.last, pageEnd - 1)
                                    if (interStart <= interEnd) {
                                        val dispStart =
                                            mapRawPosToDisplay(page.text, interStart - pageStart)
                                        val dispEnd =
                                            mapRawPosToDisplay(
                                                page.text,
                                                interEnd - pageStart + 1
                                            ) - 1
                                        if (dispStart <= dispEnd) dispStart..dispEnd else null
                                    } else null
                                }

                                val localSearchHighlight = searchHighlightGlobalRange?.let { sSel ->
                                    val interStart = maxOf(sSel.first, pageStart)
                                    val interEnd = minOf(sSel.last, pageEnd - 1)
                                    if (interStart <= interEnd) {
                                        val dispStart =
                                            mapRawPosToDisplay(page.text, interStart - pageStart)
                                        val dispEnd =
                                            mapRawPosToDisplay(
                                                page.text,
                                                interEnd - pageStart + 1
                                            ) - 1
                                        if (dispStart <= dispEnd) dispStart..dispEnd else null
                                    } else null
                                }

                                val activeTap = when {
                                    localSelection != null -> null
                                    localSearchHighlight != null -> localSearchHighlight
                                    pagerState.currentPage == pageIndex && tappedWordRange != null -> tappedWordRange
                                    else -> localAutoRead
                                }


                                InteractiveSelectablePageText(
                                    text = page.text,
                                    pageGlobalOffset = pageStart,
                                    style = textStyle,
                                    tappedRange = activeTap,
                                    localSelectionRange = localSelection,
                                    globalSelection = globalSelection,
                                    isDragMode = settings.dragSelectionMode,
                                    isTranslationOpen = isTranslationPanelVisible,
                                    handleColor = effectiveTextMain,
                                    onWordTap = { range, word, sentence ->
                                        if (isSearchOpen) {
                                            isSearchOpen = false
                                            searchQuery = ""
                                        }
                                        if (globalSelection != null) {
                                            globalSelection = null
                                            return@InteractiveSelectablePageText
                                        }
                                        if (DictionaryEngine.isTargetLanguageWord(word)) {
                                            tappedWordRange = null
                                            wordResult = null
                                            phraseResult = null
                                            return@InteractiveSelectablePageText
                                        }
                                        if (!latestSettings.translateOnTap) return@InteractiveSelectablePageText
                                        tappedWordRange = range
                                        val rawWordStart =
                                            pageStart + mapDisplayPosToRaw(page.text, range.first)
                                        val rawWordEnd = pageStart + mapDisplayPosToRaw(
                                            page.text,
                                            range.last + 1
                                        )
                                        tappedWordGlobalStart = rawWordStart
                                        selectedSentence = extractCleanGlobalSentence(
                                            fullText,
                                            rawWordStart,
                                            rawWordEnd
                                        )
                                        wordResult = null
                                        phraseResult = null
                                        isTranslating = true
                                        scope.launch {
                                            val res = DictionaryEngine.lookupWord(
                                                context = context,
                                                rawWord = word,
                                                surroundingContext = sentence,
                                                autoTranslateToRu = latestSettings.autoTranslateDictToRu,
                                                useOnline = latestSettings.useOnlineTranslator,
                                                useGoogleMlKit = latestSettings.useGoogleMlKit
                                            )
                                            wordResult = res
                                            isTranslating = false
                                            if (latestSettings.autoAddWords && res.word.isNotBlank()) {
                                                FavoritesManager.addOrUpdate(
                                                    context,
                                                    FavoriteWord(
                                                        word = res.word,
                                                        lang = res.lang,
                                                        transcription = res.transcription,
                                                        nativeDefinition = res.nativeDefinition,
                                                        russianTranslation = res.russianTranslation,
                                                        bookTitle = book.title
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    onDismissTranslation = {
                                        tappedWordRange = null; wordResult = null; phraseResult =
                                        null
                                    },
                                    onUpdateGlobalSelection = { newGlobal ->
                                        if (isSearchOpen) {
                                            isSearchOpen = false
                                            searchQuery = ""
                                        }
                                        if (newGlobal.isEmpty()) {
                                            globalSelection = null
                                        } else {
                                            if (BookTtsAutoReader.isAutoReading) {
                                                BookTtsAutoReader.stop(context)
                                            }
                                            val rawFirst = if (newGlobal.first >= pageStart) {
                                                pageStart + mapDisplayPosToRaw(
                                                    page.text,
                                                    newGlobal.first - pageStart
                                                )
                                            } else {
                                                newGlobal.first
                                            }
                                            val rawLast = if (newGlobal.last >= pageStart) {
                                                pageStart + mapDisplayPosToRaw(
                                                    page.text,
                                                    newGlobal.last - pageStart + 1
                                                ) - 1
                                            } else {
                                                newGlobal.last
                                            }
                                            globalSelection =
                                                rawFirst..rawLast.coerceAtLeast(rawFirst)
                                        }
                                        tappedWordRange = null; wordResult = null; phraseResult =
                                        null
                                    },

                                    onExtendGlobalSelection = { delta ->
                                        val cur = globalSelection
                                        if (cur != null) {
                                            if (delta > 0) {
                                                val newEnd = (cur.last + delta).coerceAtMost(
                                                    (fullText.length - 1).coerceAtLeast(0)
                                                )
                                                globalSelection = cur.first..newEnd
                                            } else {
                                                val newStart = (cur.first + delta).coerceAtLeast(0)
                                                globalSelection = newStart..cur.last
                                            }
                                        }
                                    },
                                    onDragStateChanged = { isDraggingSelection = it },
                                    onSelectionPlacementChanged = { selectionBarAlignment = it },
                                    onRequestPageFlip = { delta ->
                                        val target = pagerState.currentPage + delta
                                        if (target in 0 until pages.size) {
                                            selectionBarAlignment =
                                                if (delta > 0) Alignment.BottomCenter else Alignment.TopCenter
                                            scope.launch { pagerState.scrollToPage(target) }
                                        }
                                    },
                                    bookId = book.id,
                                    onImageClick = { file -> zoomedImageFile = file },
                                    isCurrentPage = (pagerState.currentPage == pageIndex),
                                )

                            }
                        }
                    }

                    if (!isFullscreen) {
                        VerticalDivider(color = borderColor.copy(alpha = 0.6f), thickness = 1.dp)
                        Column(
                            modifier = Modifier
                                .width(56.dp)
                                .fillMaxHeight()
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            val bookmarkIndication =
                                if (hasCustomSelection) LocalIndication.current else null
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = bookmarkIndication,
                                        onClick = {
                                            if (hasCustomSelection) saveSelectionToBookmark()
                                        },
                                        onLongClick = {
                                            if (!hasCustomSelection) setAnchorAtCurrentPage()
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.BookmarkAdd,
                                    contentDescription = strings.toBookmarks,
                                    tint = if (hasCustomSelection) effectiveTextMain else effectiveTextMuted.copy(
                                        alpha = 0.45f
                                    ),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { isTocOpen = true },
                                enabled = book.chapters.isNotEmpty(),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                                    contentDescription = strings.tocTitle,
                                    tint = if (book.chapters.isNotEmpty()) effectiveTextMain else effectiveTextMuted.copy(
                                        alpha = 0.35f
                                    ),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    isSearchOpen = !isSearchOpen
                                    if (!isSearchOpen) {
                                        searchQuery = ""
                                        tappedWordRange = null
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = strings.searchBookDesc,
                                    tint = if (isSearchOpen) effectiveTextMain else effectiveTextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isAnyAudioActive) accentColor.copy(alpha = 0.55f) else Color.Transparent)
                                    .combinedClickable(
                                        onClick = { handleAudioQuickToggle() },
                                        onLongClick = {
                                            tappedWordRange = null; wordResult =
                                            null; phraseResult = null
                                            globalSelection = null; isSearchOpen =
                                            false; searchQuery = ""
                                            isAudioDialogOpen = true
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isAnyAudioActive) Icons.Outlined.Pause else Icons.Outlined.Headphones,
                                    contentDescription = strings.audioHoldForPlayerDesc,
                                    tint = if (isAnyAudioActive) effectiveTextMain else effectiveTextMuted,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {},
                                        onLongClick = onToggleFullscreen
                                    )
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                if (isPaginating && !settings.isScrollMode) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 1.5.dp,
                                        color = effectiveTextMuted
                                    )
                                } else if (settings.isScrollMode) {
                                    Text(
                                        text = "$scrollPercent%",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = effectiveTextMain
                                    )
                                } else {
                                    Text(
                                        text = "${pagerState.currentPage + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = effectiveTextMain
                                    )
                                    Text(
                                        text = "/${pages.size}",
                                        fontSize = 10.sp,
                                        color = effectiveTextMuted
                                    )
                                }
                            }
                        }
                    }
                }

            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 650.dp)
                        .fillMaxSize()
                        .windowInsetsPadding(cutoutInsets)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    if (!isFullscreen) {
                        Text(
                            text = book.title,
                            fontSize = 12.sp,
                            color = effectiveTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    if (settings.isScrollMode) {
                        VerticalScrollReaderContent(modifier = Modifier.weight(1f))
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !hasCustomSelection && !isTranslationPanelVisible,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) { pageIndex ->
                            val page = pages.getOrNull(pageIndex) ?: BookPage("", 0)
                            val pageStart = page.startCharIndex
                            val pageEnd = pageStart + page.text.length

                            val localSelection = globalSelection?.let { gSel ->
                                val interStart = maxOf(gSel.first, pageStart)
                                val interEnd = minOf(gSel.last, pageEnd - 1)
                                if (interStart <= interEnd) {
                                    val dispStart =
                                        mapRawPosToDisplay(page.text, interStart - pageStart)
                                    val dispEnd =
                                        mapRawPosToDisplay(page.text, interEnd - pageStart + 1) - 1
                                    if (dispStart <= dispEnd) dispStart..dispEnd else null
                                } else null
                            }

                            val localAutoRead = autoReadRange?.let { aSel ->
                                val interStart = maxOf(aSel.first, pageStart)
                                val interEnd = minOf(aSel.last, pageEnd - 1)
                                if (interStart <= interEnd) {
                                    val dispStart =
                                        mapRawPosToDisplay(page.text, interStart - pageStart)
                                    val dispEnd =
                                        mapRawPosToDisplay(page.text, interEnd - pageStart + 1) - 1
                                    if (dispStart <= dispEnd) dispStart..dispEnd else null
                                } else null
                            }

                            val localSearchHighlight = searchHighlightGlobalRange?.let { sSel ->
                                val interStart = maxOf(sSel.first, pageStart)
                                val interEnd = minOf(sSel.last, pageEnd - 1)
                                if (interStart <= interEnd) {
                                    val dispStart =
                                        mapRawPosToDisplay(page.text, interStart - pageStart)
                                    val dispEnd =
                                        mapRawPosToDisplay(page.text, interEnd - pageStart + 1) - 1
                                    if (dispStart <= dispEnd) dispStart..dispEnd else null
                                } else null
                            }

                            val activeTap = when {
                                localSelection != null -> null
                                localSearchHighlight != null -> localSearchHighlight
                                pagerState.currentPage == pageIndex && tappedWordRange != null -> tappedWordRange
                                else -> localAutoRead
                            }


                            InteractiveSelectablePageText(
                                text = page.text,
                                pageGlobalOffset = pageStart,
                                style = textStyle,
                                tappedRange = activeTap,
                                localSelectionRange = localSelection,
                                globalSelection = globalSelection,
                                isDragMode = settings.dragSelectionMode,
                                isTranslationOpen = isTranslationPanelVisible,
                                handleColor = effectiveTextMain,
                                onWordTap = { range, word, sentence ->
                                    if (isSearchOpen) {
                                        isSearchOpen = false
                                        searchQuery = ""
                                    }
                                    if (globalSelection != null) {
                                        globalSelection = null
                                        return@InteractiveSelectablePageText
                                    }
                                    if (DictionaryEngine.isTargetLanguageWord(word)) {
                                        tappedWordRange = null
                                        wordResult = null
                                        phraseResult = null
                                        return@InteractiveSelectablePageText
                                    }
                                    if (!latestSettings.translateOnTap) return@InteractiveSelectablePageText
                                    tappedWordRange = range
                                    val rawWordStart = pageStart + mapDisplayPosToRaw(page.text, range.first)
                                    val rawWordEnd = pageStart + mapDisplayPosToRaw(page.text, range.last + 1)
                                    tappedWordGlobalStart = rawWordStart
                                    selectedSentence = extractCleanGlobalSentence(fullText, rawWordStart, rawWordEnd)
                                    phraseResult = null
                                    isTranslating = true
                                    scope.launch {
                                        val res = DictionaryEngine.lookupWord(
                                            context = context,
                                            rawWord = word,
                                            surroundingContext = sentence,
                                            autoTranslateToRu = latestSettings.autoTranslateDictToRu,
                                            useOnline = latestSettings.useOnlineTranslator,
                                            useGoogleMlKit = latestSettings.useGoogleMlKit
                                        )
                                        wordResult = res
                                        isTranslating = false
                                        if (latestSettings.autoAddWords && res.word.isNotBlank()) {
                                            FavoritesManager.addOrUpdate(
                                                context,
                                                FavoriteWord(
                                                    word = res.word,
                                                    lang = res.lang,
                                                    transcription = res.transcription,
                                                    nativeDefinition = res.nativeDefinition,
                                                    russianTranslation = res.russianTranslation,
                                                    bookTitle = book.title
                                                )
                                            )
                                        }
                                    }
                                },
                                onDismissTranslation = {
                                    tappedWordRange = null; wordResult = null; phraseResult = null
                                },
                                onUpdateGlobalSelection = { newGlobal ->
                                    if (isSearchOpen) {
                                        isSearchOpen = false
                                        searchQuery = ""
                                    }
                                    if (newGlobal.isEmpty()) {
                                        globalSelection = null
                                    } else {
                                        if (BookTtsAutoReader.isAutoReading) {
                                            BookTtsAutoReader.stop(context)
                                        }
                                        val rawFirst = if (newGlobal.first >= pageStart) {
                                            pageStart + mapDisplayPosToRaw(
                                                page.text,
                                                newGlobal.first - pageStart
                                            )
                                        } else {
                                            newGlobal.first
                                        }
                                        val rawLast = if (newGlobal.last >= pageStart) {
                                            pageStart + mapDisplayPosToRaw(
                                                page.text,
                                                newGlobal.last - pageStart + 1
                                            ) - 1
                                        } else {
                                            newGlobal.last
                                        }
                                        globalSelection = rawFirst..rawLast.coerceAtLeast(rawFirst)
                                    }
                                    tappedWordRange = null; wordResult = null; phraseResult = null
                                },

                                onExtendGlobalSelection = { delta ->
                                    val cur = globalSelection
                                    if (cur != null) {
                                        if (delta > 0) {
                                            val newEnd = (cur.last + delta).coerceAtMost(
                                                (fullText.length - 1).coerceAtLeast(0)
                                            )
                                            globalSelection = cur.first..newEnd
                                        } else {
                                            val newStart = (cur.first + delta).coerceAtLeast(0)
                                            globalSelection = newStart..cur.last
                                        }
                                    }
                                },
                                onDragStateChanged = { isDraggingSelection = it },
                                onSelectionPlacementChanged = { selectionBarAlignment = it },
                                onRequestPageFlip = { delta ->
                                    val target = pagerState.currentPage + delta
                                    if (target in 0 until pages.size) {
                                        selectionBarAlignment =
                                            if (delta > 0) Alignment.BottomCenter else Alignment.TopCenter
                                        scope.launch { pagerState.scrollToPage(target) }
                                    }
                                },
                                bookId = book.id,
                                onImageClick = { file -> zoomedImageFile = file },
                                isCurrentPage = (pagerState.currentPage == pageIndex),
                            )
                        }
                    }

                    if (!isFullscreen) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        ) {
                            // 1. В закладки (слева)
                            val bookmarkIndication =
                                if (hasCustomSelection) LocalIndication.current else null
                            Row(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = bookmarkIndication,
                                        onClick = {
                                            if (hasCustomSelection) saveSelectionToBookmark()
                                        },
                                        onLongClick = {
                                            if (!hasCustomSelection) setAnchorAtCurrentPage()
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Outlined.BookmarkAdd,
                                    contentDescription = strings.toBookmarks,
                                    tint = if (hasCustomSelection) effectiveTextMain else effectiveTextMuted.copy(
                                        alpha = 0.45f
                                    ),
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    strings.toBookmarks,
                                    fontSize = 11.sp,
                                    color = if (hasCustomSelection) effectiveTextMain else effectiveTextMuted.copy(
                                        alpha = 0.45f
                                    )
                                )
                            }

                            // 2. Центр: Оглавление — Поиск (строго по центру!) — Аудио
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        tappedWordRange = null; wordResult = null; phraseResult =
                                        null; isSearchOpen = false; isTocOpen = true
                                    },
                                    enabled = book.chapters.isNotEmpty(),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                                        contentDescription = strings.tocTitle,
                                        tint = if (book.chapters.isNotEmpty()) effectiveTextMain else effectiveTextMuted.copy(
                                            alpha = 0.35f
                                        ),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val nextOpen = !isSearchOpen
                                        isSearchOpen = nextOpen
                                        if (nextOpen) {
                                            tappedWordRange = null; wordResult =
                                                null; phraseResult = null; globalSelection = null
                                        } else {
                                            searchQuery = ""; tappedWordRange = null
                                        }
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = strings.searchBookDesc,
                                        tint = if (isSearchOpen) effectiveTextMain else effectiveTextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (isAnyAudioActive) accentColor.copy(alpha = 0.55f) else Color.Transparent)
                                        .combinedClickable(
                                            onClick = { handleAudioQuickToggle() },
                                            onLongClick = {
                                                tappedWordRange = null; wordResult =
                                                null; phraseResult = null
                                                globalSelection = null; isSearchOpen =
                                                false; searchQuery = ""
                                                isAudioDialogOpen = true
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isAnyAudioActive) Icons.Outlined.Pause else Icons.Outlined.Headphones,
                                        contentDescription = strings.audioHoldForPlayerDesc,
                                        tint = if (isAnyAudioActive) effectiveTextMain else effectiveTextMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            // 3. Счётчик страниц (справа)
                            Row(
                                modifier = Modifier.align(Alignment.CenterEnd),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isPaginating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.5.dp,
                                        color = effectiveTextMuted
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("...", fontSize = 11.sp, color = effectiveTextMuted)
                                } else {
                                    Text(
                                        text = progressLabel,
                                        fontSize = 11.sp,
                                        color = effectiveTextMuted,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {},
                                                onLongClick = onToggleFullscreen
                                            )
                                            .padding(horizontal = 6.dp, vertical = 4.dp)

                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (hasCustomSelection && !isDraggingSelection) {
                val sel = globalSelection!!
                val selectedFragment = fullText.substring(
                    sel.first.coerceIn(0, fullText.length),
                    (sel.last + 1).coerceIn(0, fullText.length)
                )
                    .replace("<<<H>>>", " ")
                    .replace("<<<I>>>", "")
                    .replace("<<<B>>>", "")
                    .replace(Regex("<<<IMG:[^>]+>>>"), " ")
                    .replace("\u000C", " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()

                Row(
                    modifier = Modifier
                        .align(selectionBarAlignment)
                        .padding(
                            top = if (selectionBarAlignment == Alignment.TopCenter) 34.dp else 0.dp,
                            bottom = if (selectionBarAlignment == Alignment.BottomCenter) 44.dp else 0.dp,
                            end = if (isPhoneLandscape) 58.dp else 0.dp
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgCard)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        if (selectedFragment.isNotBlank()) {
                            val ctxStart = (sel.first - 120).coerceAtLeast(0)
                            val ctxEnd = (sel.last + 120).coerceAtMost(fullText.length)
                            val wideContext = fullText.substring(ctxStart, ctxEnd).trim()
                            globalSelection = null
                            wordResult = null
                            isTranslating = true
                            scope.launch {
                                phraseResult = DictionaryEngine.translatePhrase(
                                    context = context,
                                    rawPhrase = selectedFragment,
                                    useOnline = settings.useOnlineTranslator,
                                    surroundingSentence = wideContext,
                                    isLiteraryStyle = settings.literaryTranslationStyle,
                                    idleTimeoutMinutes = settings.aiIdleTimeoutMinutes
                                )
                                isTranslating = false
                            }
                        }
                    }) {
                        Icon(Icons.Outlined.Translate, null, tint = textMain, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.btnTranslate, fontSize = 13.sp, color = textMain)
                    }

                    TextButton(onClick = {
                        if (selectedFragment.isNotBlank()) {
                            clipboardManager.setText(AnnotatedString(selectedFragment))
                            globalSelection = null
                            Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Outlined.ContentCopy, null, tint = textMain, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.btnCopy, fontSize = 13.sp, color = textMain)
                    }

                    if (settings.ttsEnabled) {
                        val currentSelStart = sel.first
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = {
                                        if (selectedFragment.isNotBlank()) {
                                            val detectedLang = DictionaryEngine.detectLanguage(selectedFragment)
                                            onSpeak(selectedFragment, detectedLang)
                                        }
                                    },
                                    onLongClick = {
                                        globalSelection = null
                                        tappedWordRange = null
                                        wordResult = null
                                        phraseResult = null
                                        BookTtsAutoReader.setBookTitle(book.title)
                                        BookTtsAutoReader.startOrResume(
                                            context = context,
                                            bookId = book.id,
                                            fullText = fullText,
                                            overrideStartCharIndex = currentSelStart
                                        )
                                    }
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
                    }


                    IconButton(onClick = { globalSelection = null }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, strings.clearSelectionDesc, tint = textMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (isTranslationPanelVisible) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(end = if (isPhoneLandscape) 58.dp else 0.dp)
                ) {
                    TranslationPanel(
                        wordResult = wordResult,
                        phraseResult = phraseResult,
                        bookTitle = book.title,
                        isLoading = isTranslating,
                        showTranscription = settings.showTranscription,
                        ttsEnabled = settings.ttsEnabled,
                        blurTranslation = settings.blurWordTranslation,
                        onToggleBlurTranslation = {
                            onUpdateSettings(settings.copy(blurWordTranslation = !settings.blurWordTranslation))
                        },
                        onStartAutoReadFromHere = {
                            val pageStart = pages.getOrNull(pagerState.currentPage)?.startCharIndex
                                ?: book.currentCharIndex
                            val targetStart =
                                if (tappedWordGlobalStart >= 0) tappedWordGlobalStart else pageStart

                            tappedWordRange = null
                            tappedWordGlobalStart = -1
                            wordResult = null
                            phraseResult = null
                            BookTtsAutoReader.setBookTitle(book.title)
                            BookTtsAutoReader.startOrResume(
                                context = context,
                                bookId = book.id,
                                fullText = fullText,
                                overrideStartCharIndex = targetStart,
                                rate = BookTtsAutoReader.getSpeechRate(context, book.id)
                            )
                        },
                        bgCard = bgCard,
                        accentColor = accentColor,
                        borderColor = borderColor,
                        textMain = textMain,
                        textMuted = textMuted,
                        onSpeak = onSpeak,
                        onTranslateSentence = {
                            if (selectedSentence.isNotBlank()) {
                                isTranslating = true
                                wordResult = null
                                scope.launch {
                                    phraseResult = DictionaryEngine.translatePhrase(
                                        context = context,
                                        rawPhrase = selectedSentence,
                                        useOnline = settings.useOnlineTranslator,
                                        surroundingSentence = selectedSentence,
                                        isLiteraryStyle = settings.literaryTranslationStyle,
                                        idleTimeoutMinutes = settings.aiIdleTimeoutMinutes
                                    )
                                    isTranslating = false
                                }
                            }
                        },
                        onRetryAlternative = if (
                            phraseResult != null &&
                            phraseResult?.sourceLabel != "Онлайн-переводчик" &&
                            OfflineAiTranslator.isModelDownloaded(context)
                        ) {
                            {
                                val currentPhrase = phraseResult?.phrase.orEmpty()
                                if (currentPhrase.isNotBlank()) {
                                    isTranslating = true
                                    scope.launch {
                                        phraseResult = DictionaryEngine.translatePhrase(
                                            context = context,
                                            rawPhrase = currentPhrase,
                                            useOnline = false,
                                            isLiteraryStyle = settings.literaryTranslationStyle,
                                            isAlternative = true,
                                            idleTimeoutMinutes = settings.aiIdleTimeoutMinutes
                                        )
                                        isTranslating = false
                                    }
                                }
                            }
                        } else null,
                        onFavoriteChanged = {},
                        onClose = {
                            tappedWordRange = null; wordResult = null; phraseResult = null
                        },
                        phraseAnalysisText = phraseAnalysisText,
                        isAnalyzingPhrase = isAnalyzingPhrase,
                        onAnalyzePhrase = if (phraseResult != null) {
                            {
                                if (phraseAnalysisText != null) {
                                    phraseAnalysisText = null
                                } else {
                                    val targetPhrase = phraseResult?.phrase.orEmpty()
                                    if (targetPhrase.isNotBlank()) {
                                        analyzeJob?.cancel()
                                        isAnalyzingPhrase = true
                                        analyzeJob = scope.launch {
                                            try {
                                                val detectedLang =
                                                    DictionaryEngine.detectLanguage(targetPhrase)
                                                val res = DictionaryEngine.analyzePhraseDetails(
                                                    context = context,
                                                    phrase = targetPhrase,
                                                    lang = detectedLang,
                                                    idleTimeoutMinutes = settings.aiIdleTimeoutMinutes
                                                )
                                                phraseAnalysisText = res
                                            } finally {
                                                isAnalyzingPhrase = false
                                            }
                                        }
                                    }
                                }
                            }
                        } else null
                    )
                }
            }

            if (isSearchOpen) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            start = 12.dp,
                            end = if (isPhoneLandscape) 68.dp else 12.dp,
                            top = 4.dp,
                            bottom = 4.dp
                        )
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgCard)
                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, color = textMain),
                        cursorBrush = SolidColor(textMain),
                        modifier = Modifier.weight(1f),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(strings.searchPlaceholder, fontSize = 14.sp, color = textMuted)
                                }
                                innerTextField()
                            }
                        }
                    )

                    if (searchQuery.isNotBlank()) {
                        Text(
                            text = if (searchMatches.isEmpty()) "0" else "${currentMatchIdx + 1}/${searchMatches.size}",
                            fontSize = 12.sp,
                            color = textMuted,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        IconButton(onClick = { jumpToMatch(currentMatchIdx - 1) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Outlined.KeyboardArrowUp, strings.prevSentenceDesc, tint = textMain, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { jumpToMatch(currentMatchIdx + 1) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Outlined.KeyboardArrowDown, strings.nextSentenceDesc, tint = textMain, modifier = Modifier.size(18.dp))
                        }
                    }

                    IconButton(
                        onClick = { isSearchOpen = false; searchQuery = ""; searchHighlightGlobalRange = null },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Outlined.Close, strings.closeSearchDesc, tint = textMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
            if (isTocOpen) {
                val displayItems = remember(book.chapters, pages.size, isPaginating) {
                    data class TocDisplayItem(val title: String, val targetPage: Int, val charIndex: Int)
                    val grouped = LinkedHashMap<Int, MutableList<ChapterItem>>()
                    for (ch in book.chapters) {
                        val p = if (pages.isNotEmpty()) {
                            pages.indexOfLast { it.startCharIndex <= ch.charIndex }.coerceAtLeast(0)
                        } else 0
                        grouped.getOrPut(p) { mutableListOf() }.add(ch)
                    }
                    val items = grouped.map { (pageIdx, list) ->
                        val title = if (list.size > 1) "${list.first().title}…" else list.first().title
                        TocDisplayItem(title, pageIdx, list.first().charIndex)
                    }
                    if (items.isNotEmpty() && items.first().targetPage > 0) {
                        listOf(TocDisplayItem(strings.tocBeginning, 0, 0)) + items
                    } else {
                        items
                    }
                }

                val activeChapterIdx = displayItems.indexOfLast { it.targetPage <= pagerState.currentPage }.coerceAtLeast(0)
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = (activeChapterIdx - 2).coerceAtLeast(0)
                )


                AlertDialog(
                    onDismissRequest = { isTocOpen = false },
                    containerColor = bgCard,
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.tocTitle, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textMain)
                            IconButton(onClick = { isTocOpen = false }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Outlined.Close, strings.close, tint = textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    text = {
                        if (displayItems.isEmpty()) {
                            Text(strings.tocEmpty, fontSize = 14.sp, color = textMuted)
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 340.dp)
                            ) {
                                items(displayItems.size) { idx ->
                                    val item = displayItems[idx]
                                    val isCurrent = idx == activeChapterIdx

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isCurrent) accentColor.copy(alpha = 0.45f) else Color.Transparent)
                                            .clickable {
                                                isTocOpen = false
                                                scope.launch {
                                                    if (settings.isScrollMode && scrollBlocks.isNotEmpty()) {
                                                        val targetBlock = scrollBlocks.indexOfLast { it.startCharIndex <= item.charIndex }.coerceAtLeast(0)
                                                        verticalListState.scrollToItem(targetBlock)
                                                    } else if (pages.isNotEmpty()) {
                                                        val safePage = item.targetPage.coerceIn(0, pages.lastIndex)
                                                        pagerState.scrollToPage(safePage)
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.title,
                                            fontSize = 14.sp,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                            color = textMain,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        if (pages.size > 1) {
                                            Text(
                                                text = "${item.targetPage + 1}",
                                                fontSize = 12.sp,
                                                color = textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { isTocOpen = false }) {
                            Text(strings.tocBackToPage, color = textMain)
                        }
                    }
                )
            }

            zoomedImageFile?.let { imgFile ->
                val fullBmp = remember(imgFile.absolutePath) {
                    BitmapFactory.decodeFile(imgFile.absolutePath)?.asImageBitmap()
                }
                if (fullBmp != null) {
                    var scale by remember { mutableFloatStateOf(1f) }
                    var offset by remember { mutableStateOf(Offset.Zero) }

                    Dialog(
                        onDismissRequest = { zoomedImageFile = null },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.94f))
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        scale = (scale * zoom).coerceIn(1f, 4f)
                                        offset = if (scale > 1f) offset + pan else Offset.Zero
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = fullBmp,
                                contentDescription = strings.illustrationDesc,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offset.x,
                                        translationY = offset.y
                                    )
                            )
                            IconButton(
                                onClick = { zoomedImageFile = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(16.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = Color.White)
                            }
                        }
                    }
                }
            }

            if (anchorCharIndex >= 0 && pages.isNotEmpty() && !isPaginating) {
                val canShowAnchor = anchorCharIndex >= 0 && (
                        (settings.isScrollMode && scrollBlocks.isNotEmpty()) ||
                                (!settings.isScrollMode && pages.isNotEmpty() && !isPaginating)
                        )
                if (canShowAnchor) {
                    val anchorPage = if (!settings.isScrollMode) {
                        pages.indexOfLast { it.startCharIndex <= anchorCharIndex }.coerceAtLeast(0)
                    } else 0
                    val anchorBlock = if (settings.isScrollMode) {
                        scrollBlocks.indexOfLast { it.startCharIndex <= anchorCharIndex }.coerceAtLeast(0)
                    } else 0
                    val anchorPercent = ((anchorCharIndex.toFloat() / fullText.length.coerceAtLeast(1)) * 100f)
                        .roundToInt()
                        .coerceIn(0, 100)

                    val isOnAnchorSpot = if (settings.isScrollMode) {
                        abs(firstVisibleBlockIdx - anchorBlock) <= 1
                    } else {
                        pagerState.currentPage == anchorPage
                    }

                    Surface(
                        shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
                        color = accentColor,
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = if (isPhoneLandscape && !isFullscreen) 56.dp else 0.dp)
                            .offset { IntOffset(0, anchorOffsetY.coerceIn(48f, maxAnchorY).roundToInt()) }
                            .systemGestureExclusion()
                            .pointerInput(maxAnchorY) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    anchorOffsetY = (anchorOffsetY + dragAmount.y).coerceIn(48f, maxAnchorY)
                                }
                            }
                            .clickable {
                                if (isOnAnchorSpot) {
                                    anchorCharIndex = -1
                                    onSaveAnchor(-1)
                                    Toast.makeText(context, strings.anchorRemovedToast, Toast.LENGTH_SHORT).show()
                                } else {
                                    scope.launch {
                                        if (settings.isScrollMode) {
                                            verticalListState.animateScrollToItem(anchorBlock)
                                        } else {
                                            pagerState.animateScrollToPage(anchorPage)
                                        }
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isOnAnchorSpot) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = strings.toBookmarks,
                                tint = textMain,
                                modifier = Modifier.size(16.dp)
                            )
                            if (!isOnAnchorSpot) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (settings.isScrollMode) "$anchorPercent%" else "${anchorPage + 1}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textMain
                                )
                            }
                        }
                    }
                }
            }

            if (isFullscreen && !isImmersiveHudVisible && !isTranslationPanelVisible) {
                val safePillY = pillOffsetY.coerceIn(-maxPillShift, maxPillShift)

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset { IntOffset(0, safePillY.roundToInt()) }
                        .size(width = 28.dp, height = 80.dp)
                        .systemGestureExclusion()
                        .pointerInput(maxPillShift) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                pillOffsetY = (pillOffsetY + dragAmount.y).coerceIn(-maxPillShift, maxPillShift)
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures {
                                isImmersiveHudVisible = true
                                hudInteractionTick++
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(effectiveTextMuted.copy(alpha = 0.45f))
                    )
                }
            }


            if (isFullscreen && isImmersiveHudVisible && !isTranslationPanelVisible) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(
                            WindowInsets.navigationBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                        )
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = if (isPhoneLandscape) 10.dp else 14.dp
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgCard.copy(alpha = 0.94f))
                        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.any { it.pressed }) {
                                        hudInteractionTick++
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {

                Text(
                        text = progressLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    val hudBookmarkIndication = if (hasCustomSelection) LocalIndication.current else null
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = hudBookmarkIndication,
                                onClick = {
                                    if (hasCustomSelection) {
                                        isImmersiveHudVisible = false
                                        saveSelectionToBookmark()
                                    }
                                },
                                onLongClick = {
                                    if (!hasCustomSelection) {
                                        isImmersiveHudVisible = false
                                        setAnchorAtCurrentPage()
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdd,
                            contentDescription = strings.toBookmarks,
                            tint = if (hasCustomSelection) textMain else textMuted.copy(alpha = 0.45f),
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            isImmersiveHudVisible = false
                            isTocOpen = true
                        },
                        enabled = book.chapters.isNotEmpty(),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, strings.tocTitle, tint = textMain, modifier = Modifier.size(19.dp))
                    }

                    IconButton(
                        onClick = {
                            isImmersiveHudVisible = false
                            isSearchOpen = true
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Outlined.Search, strings.searchBookDesc, tint = textMain, modifier = Modifier.size(19.dp))
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isAnyAudioActive) accentColor.copy(alpha = 0.55f) else Color.Transparent)
                            .combinedClickable(
                                onClick = {
                                    hudInteractionTick++
                                    handleAudioQuickToggle()
                                },
                                onLongClick = {
                                    isImmersiveHudVisible = false
                                    isAudioDialogOpen = true
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isAnyAudioActive) Icons.Outlined.Pause else Icons.Outlined.Headphones,
                            contentDescription = strings.audioHoldForPlayerDesc,
                            tint = textMain,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            isImmersiveHudVisible = false
                            onOpenSettings()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Outlined.Settings, strings.navSettings, tint = textMain, modifier = Modifier.size(19.dp))
                    }

                    IconButton(
                        onClick = {
                            hudInteractionTick++
                            onToggleTheme()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (settings.isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = strings.navTheme,
                            tint = textMain,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            isImmersiveHudVisible = false
                            onToggleFullscreen()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Outlined.FullscreenExit, strings.exitFullscreenDesc, tint = textMain, modifier = Modifier.size(20.dp))
                    }
                }
            }

            if (isAudioDialogOpen) {
                AudioPlayerDialog(
                    currentBook = book,
                    fullBookText = fullText,
                    currentPageStartChar = pages.getOrNull(pagerState.currentPage)?.startCharIndex
                        ?: book.currentCharIndex,
                    ttsEnabled = settings.ttsEnabled,
                    bgCard = bgCard,
                    accentColor = accentColor,
                    borderColor = borderColor,
                    textMain = textMain,
                    textMuted = textMuted,
                    onDismiss = { isAudioDialogOpen = false }
                )
            }
        }
    }
}
@Composable
private fun InteractiveSelectablePageText(
    text: String,
    pageGlobalOffset: Int,
    isCurrentPage: Boolean = true,
    isScrollItem: Boolean = false,
    style: TextStyle,
    tappedRange: IntRange?,
    localSelectionRange: IntRange?,
    globalSelection: IntRange?,
    isDragMode: Boolean,
    isTranslationOpen: Boolean,
    handleColor: Color,
    onWordTap: (IntRange, String, String) -> Unit,
    onDismissTranslation: () -> Unit,
    onUpdateGlobalSelection: (IntRange) -> Unit,
    onExtendGlobalSelection: (Int) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
    onSelectionPlacementChanged: (Alignment) -> Unit,
    onRequestPageFlip: (Int) -> Unit,
    bookId: String,
    onImageClick: (File) -> Unit,
) {
    val strings = LocalAppStrings.current
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var lastAutoFlipTime by remember { mutableLongStateOf(0L) }
    val activeHighlight = localSelectionRange ?: tappedRange

    val styledBase = remember(text, style.fontSize) {
        buildStyledPageText(text, style.fontSize.value)
    }
    val displayText = styledBase.text

    val context = LocalContext.current

    val annotated = remember(styledBase, activeHighlight) {
        buildAnnotatedString {
            append(styledBase)
            if (activeHighlight != null && activeHighlight.first >= 0 && activeHighlight.last < styledBase.length) {
                addStyle(SpanStyle(background = ActiveWordBg, color = TextPrimary), activeHighlight.first, activeHighlight.last + 1)
            }
        }
    }

    val latestGlobalSelection by rememberUpdatedState(globalSelection)
    val latestLocalSelection by rememberUpdatedState(localSelectionRange)
    val latestIsTranslationOpen by rememberUpdatedState(isTranslationOpen)
    val latestOnWordTap by rememberUpdatedState(onWordTap)

    LaunchedEffect(isCurrentPage, localSelectionRange, layoutResult) {
        if (!isCurrentPage || isScrollItem) return@LaunchedEffect
        val layout = layoutResult ?: return@LaunchedEffect
        if (localSelectionRange != null && displayText.isNotEmpty()) {
            val sIdx = localSelectionRange.first.coerceIn(0, displayText.lastIndex)
            val eIdx = localSelectionRange.last.coerceIn(sIdx, displayText.lastIndex)
            val topY = layout.getBoundingBox(sIdx).top
            val bottomY = layout.getBoundingBox(eIdx).bottom
            val h = layout.size.height.toFloat().coerceAtLeast(1f)

            val bottomFree = bottomY < h * 0.76f
            val topFree = topY > h * 0.22f

            val placement = when {
                bottomFree -> Alignment.BottomCenter
                topFree -> Alignment.TopCenter
                else -> Alignment.BottomCenter
            }
            onSelectionPlacementChanged(placement)
        }
    }

    val containerModifier = if (isScrollItem) Modifier.fillMaxWidth() else Modifier.fillMaxSize()
    val textFillModifier = if (isScrollItem) Modifier.fillMaxWidth() else Modifier.fillMaxSize()

    BoxWithConstraints(modifier = containerModifier) {
        val boxHeightPx = constraints.maxHeight.toFloat()

        fun updateSmartBarPlacement(localRange: IntRange?) {
            if (isScrollItem) {
                onSelectionPlacementChanged(Alignment.BottomCenter)
                return
            }
            val layout = layoutResult ?: return
            if (localRange == null || displayText.isEmpty()) {
                onSelectionPlacementChanged(Alignment.BottomCenter)
                return
            }
            val sIdx = localRange.first.coerceIn(0, displayText.lastIndex)
            val eIdx = localRange.last.coerceIn(sIdx, displayText.lastIndex)
            val topY = layout.getBoundingBox(sIdx).top
            val bottomY = layout.getBoundingBox(eIdx).bottom

            val bottomFree = bottomY < boxHeightPx * 0.76f
            val topFree = topY > boxHeightPx * 0.22f

            val placement = when {
                bottomFree -> Alignment.BottomCenter
                topFree -> Alignment.TopCenter
                else -> Alignment.BottomCenter
            }
            onSelectionPlacementChanged(placement)
        }

        val lastVisibleCharIdx = displayText.indexOfLast { !it.isWhitespace() }.coerceAtLeast(0)
        val firstVisibleCharIdx = displayText.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)

        fun checkEdgeAutoFlip(
            reachedStart: Boolean,
            reachedEnd: Boolean,
            dx: Float,
            dy: Float,
            isExtendingRight: Boolean
        ) {
            if (isScrollItem) return
            val now = System.currentTimeMillis()
            if (now - lastAutoFlipTime < 1000L) return

            if (isExtendingRight && reachedEnd && (dx > 2.5f || dy > 2.5f)) {
                lastAutoFlipTime = now
                onExtendGlobalSelection(35)
                onRequestPageFlip(1)
            } else if (!isExtendingRight && reachedStart && (dx < -2.5f || dy < -2.5f)) {
                lastAutoFlipTime = now
                onExtendGlobalSelection(-35)
                onRequestPageFlip(-1)
            }
        }

        var dragPos by remember { mutableStateOf(Offset.Zero) }
        var anchorStartDisp by remember { mutableIntStateOf(-1) }
        var anchorEndDisp by remember { mutableIntStateOf(-1) }

        Text(
            text = annotated,
            style = style,
            onTextLayout = { layoutResult = it },
            modifier = textFillModifier
                .padding(horizontal = 2.dp)
                .pointerInput(isTranslationOpen) {
                if (isTranslationOpen) {
                        var totalDy = 0f
                        detectDragGestures(
                            onDragStart = { totalDy = 0f },
                            onDrag = { change, dragAmount ->
                                totalDy += dragAmount.y
                                if (totalDy > 45f && abs(dragAmount.y) > abs(dragAmount.x)) {
                                    change.consume()
                                    onDismissTranslation()
                                }
                            }
                        )
                    }
                }
                .pointerInput(displayText, isDragMode) {
                    detectTapGestures(
                        onTap = { offset ->
                            val layout = layoutResult ?: return@detectTapGestures
                            val lastLineBottom = if (layout.lineCount > 0) layout.getLineBottom(layout.lineCount - 1) else 0f
                            if (offset.y > lastLineBottom + 12f) {
                                if (latestGlobalSelection != null) {
                                    onUpdateGlobalSelection(IntRange.EMPTY)
                                } else if (latestIsTranslationOpen) {
                                    onDismissTranslation()
                                }
                                return@detectTapGestures
                            }
                            val pos = layout.getOffsetForPosition(offset)

                            if (pos in displayText.indices) {
                                val range = findWordBounds(displayText, pos)
                                if (range != null) {
                                    val word = displayText.substring(range.first, range.last + 1)
                                    val sentence = extractSentenceWithBounds(displayText, range.first, range.last + 1).first
                                    latestOnWordTap(range, word, sentence)
                                } else if (latestGlobalSelection != null) {
                                    onUpdateGlobalSelection(IntRange.EMPTY)
                                } else if (latestIsTranslationOpen) {
                                    onDismissTranslation()
                                }
                            } else if (latestGlobalSelection != null) {
                                onUpdateGlobalSelection(IntRange.EMPTY)
                            } else if (latestIsTranslationOpen) {
                                onDismissTranslation()
                            }
                        },
                        onLongPress = { offset ->
                            if (!isDragMode) {
                                val layout = layoutResult ?: return@detectTapGestures
                                val pos = layout.getOffsetForPosition(offset)
                                if (pos in displayText.indices) {
                                    val initial = findWordBounds(displayText, pos) ?: return@detectTapGestures
                                    updateSmartBarPlacement(initial)
                                    onUpdateGlobalSelection((pageGlobalOffset + initial.first)..(pageGlobalOffset + initial.last))
                                }
                            }
                        }
                    )
                }
                .pointerInput(displayText, isDragMode) {
                    if (isDragMode) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                val layout = layoutResult ?: return@detectDragGesturesAfterLongPress
                                dragPos = startOffset
                                onDragStateChanged(true)
                                val pos = layout.getOffsetForPosition(startOffset).coerceIn(0, (displayText.length - 1).coerceAtLeast(0))

                                val existingLocal = latestLocalSelection
                                if (existingLocal != null) {
                                    val mid = (existingLocal.first + existingLocal.last) / 2
                                    if (pos >= mid) {
                                        anchorStartDisp = existingLocal.first
                                        anchorEndDisp = existingLocal.first
                                    } else {
                                        anchorStartDisp = existingLocal.last
                                        anchorEndDisp = existingLocal.last
                                    }
                                    val rawStart = minOf(anchorStartDisp, pos)
                                    val rawEnd = maxOf(anchorEndDisp, pos)
                                    val snapped = snapRangeToWords(displayText, rawStart..rawEnd)
                                    updateSmartBarPlacement(snapped)
                                    onUpdateGlobalSelection((pageGlobalOffset + snapped.first)..(pageGlobalOffset + snapped.last))
                                } else {
                                    val initial = findWordBounds(displayText, pos) ?: (pos..pos)
                                    anchorStartDisp = initial.first
                                    anchorEndDisp = initial.last
                                    updateSmartBarPlacement(initial)
                                    onUpdateGlobalSelection((pageGlobalOffset + initial.first)..(pageGlobalOffset + initial.last))
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val layout = layoutResult ?: return@detectDragGesturesAfterLongPress
                                dragPos += dragAmount
                                val pos = layout.getOffsetForPosition(dragPos).coerceIn(0, (displayText.length - 1).coerceAtLeast(0))
                                if (anchorStartDisp < 0 || anchorEndDisp < 0) return@detectDragGesturesAfterLongPress
                                val isExtendingLeft = pos < anchorStartDisp
                                val rawStart = minOf(anchorStartDisp, pos)
                                val rawEnd = maxOf(anchorEndDisp, pos)
                                val snapped = snapRangeToWords(displayText, rawStart..rawEnd)
                                updateSmartBarPlacement(snapped)
                                onUpdateGlobalSelection((pageGlobalOffset + snapped.first)..(pageGlobalOffset + snapped.last))
                                checkEdgeAutoFlip(
                                    reachedStart = snapped.first <= firstVisibleCharIdx,
                                    reachedEnd = snapped.last >= lastVisibleCharIdx,
                                    dx = dragAmount.x,
                                    dy = dragAmount.y,
                                    isExtendingRight = !isExtendingLeft
                                )
                            },
                            onDragEnd = {
                                onDragStateChanged(false)
                            },
                            onDragCancel = {
                                onDragStateChanged(false)
                            }
                        )
                    }
                }
        )

        val layout = layoutResult
        if (!isDragMode && localSelectionRange != null && layout != null && displayText.isNotEmpty() && globalSelection != null) {
            val startIdx = localSelectionRange.first.coerceIn(0, displayText.lastIndex)
            val endIdx = localSelectionRange.last.coerceIn(startIdx, displayText.lastIndex)
            val startBox = layout.getBoundingBox(startIdx)
            val endBox = layout.getBoundingBox(endIdx)
            val localDensity = LocalDensity.current
            val bottomZoneThreshold = boxHeightPx - with(localDensity) { 14.dp.toPx() }
            val raiseAboveLine = with(localDensity) { 14.dp.toPx() }
            val leftY = if (startBox.bottom > bottomZoneThreshold) (startBox.top - raiseAboveLine).coerceAtLeast(0f) else startBox.bottom
            val rightY = if (endBox.bottom > bottomZoneThreshold) (endBox.top - raiseAboveLine).coerceAtLeast(0f) else endBox.bottom
            val pageImages = remember(text) {
                val list = mutableListOf<String>()
                var searchFrom = 0
                while (true) {
                    val start = text.indexOf("<<<IMG:", searchFrom)
                    if (start < 0) break
                    val end = text.indexOf(">>>", start + 7)
                    if (end < 0) break
                    list.add(text.substring(start + 7, end))
                    searchFrom = end + 3
                }
                list
            }
            if (pageImages.isNotEmpty()) {
                val imgDir = remember(bookId) { File(context.filesDir, "book_images/$bookId") }
                val imageSlots = remember(text, layout) {
                    val slots = mutableListOf<Pair<String, Rect>>()
                    var searchFrom = 0
                    for (imgName in pageImages) {
                        val idx = displayText.indexOf("\n\n\n\n\n\n\n\n", searchFrom)
                        if (idx >= 0) {
                            val topBox = layout.getBoundingBox(idx)
                            val bottomIdx = (idx + 7).coerceAtMost(displayText.lastIndex)
                            val bottomBox = layout.getBoundingBox(bottomIdx)
                            slots.add(
                                imgName to Rect(
                                    left = 0f,
                                    top = topBox.top,
                                    right = layout.size.width.toFloat(),
                                    bottom = bottomBox.bottom
                                )
                            )
                            searchFrom = idx + 8
                        }
                    }
                    slots
                }
                val imgDensity = LocalDensity.current
                imageSlots.forEach { (imgName, rect) ->
                    val file = remember(imgName) { File(imgDir, imgName) }
                    val bmp = remember(file.absolutePath) {
                        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
                    }
                    if (bmp != null && rect.height > 20f) {
                        val topDp = with(imgDensity) { rect.top.toDp() }
                        val heightDp = with(imgDensity) { rect.height.toDp() }.coerceIn(80.dp, 240.dp)
                        Box(
                            modifier = Modifier
                                .offset(y = topDp)
                                .fillMaxWidth()
                                .height(heightDp)
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onImageClick(file) },
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = strings.illustrationDesc,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
            var fixedGlobalEnd by remember { mutableIntStateOf(-1) }
            var fixedGlobalStart by remember { mutableIntStateOf(-1) }

            SelectionCursorHandle(
                position = Offset(startBox.left, leftY),
                color = handleColor,
                onDragStart = {
                    fixedGlobalEnd = latestGlobalSelection?.last ?: -1
                    onDragStateChanged(true)
                },
                onDragEnd = {
                    fixedGlobalEnd = -1
                    onDragStateChanged(false)
                },
                onDrag = { p ->
                    val endG = if (fixedGlobalEnd >= 0) fixedGlobalEnd else (latestGlobalSelection?.last ?: return@SelectionCursorHandle)
                    val textLineY = if (startBox.bottom > bottomZoneThreshold) p.y + raiseAboveLine else p.y
                    val rawOffset = layout.getOffsetForPosition(Offset(p.x, textLineY))
                        .coerceIn(0, displayText.lastIndex)
                    val snappedStart = findWordBounds(displayText, rawOffset)?.first ?: rawOffset
                    val newGlobalStart = (pageGlobalOffset + snappedStart).coerceAtMost(endG)
                    val localEndBound = (endG - pageGlobalOffset).coerceIn(snappedStart, displayText.lastIndex)
                    updateSmartBarPlacement(snappedStart..localEndBound)
                    onUpdateGlobalSelection(newGlobalStart..endG)
                    val dx = p.x - startBox.left
                    val dy = textLineY - startBox.bottom
                    checkEdgeAutoFlip(
                        reachedStart = snappedStart <= firstVisibleCharIdx,
                        reachedEnd = false,
                        dx = dx,
                        dy = dy,
                        isExtendingRight = false
                    )
                }
            )
            val rightHandleOffsetPx = with(LocalDensity.current) { 4.dp.toPx() }
            SelectionCursorHandle(
                position = Offset(endBox.right + rightHandleOffsetPx, rightY),
                color = handleColor,
                onDragStart = {
                fixedGlobalStart = latestGlobalSelection?.first ?: -1
                    onDragStateChanged(true)
                },
                onDragEnd = {
                    fixedGlobalStart = -1
                    onDragStateChanged(false)
                },
                onDrag = { p ->
                    val startG = if (fixedGlobalStart >= 0) fixedGlobalStart else (latestGlobalSelection?.first ?: return@SelectionCursorHandle)
                    val textLineY = if (endBox.bottom > bottomZoneThreshold) p.y + raiseAboveLine else p.y
                    val rawOffset = layout.getOffsetForPosition(Offset(p.x, textLineY))
                        .coerceIn(0, displayText.lastIndex)
                    val snappedEnd = findWordBounds(displayText, rawOffset)?.last ?: rawOffset
                    val newGlobalEnd = (pageGlobalOffset + snappedEnd).coerceAtLeast(startG)
                    val localStartBound = (startG - pageGlobalOffset).coerceIn(0, snappedEnd)
                    updateSmartBarPlacement(localStartBound..snappedEnd)
                    onUpdateGlobalSelection(startG..newGlobalEnd)
                    val dx = p.x - endBox.right
                    val dy = textLineY - endBox.bottom
                    checkEdgeAutoFlip(
                        reachedStart = false,
                        reachedEnd = snappedEnd >= lastVisibleCharIdx,
                        dx = dx,
                        dy = dy,
                        isExtendingRight = true
                    )
                }
            )
        }
    }
}
@Composable
private fun SelectionCursorHandle(
    position: Offset,
    color: Color,
    onDragStart: () -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDrag: (Offset) -> Unit
) {
    val latestPosition by rememberUpdatedState(position)
    val latestOnDrag by rememberUpdatedState(onDrag)
    Box(
        modifier = Modifier
            .offset { IntOffset((position.x - 26.dp.toPx()).roundToInt(), (position.y - 8.dp.toPx()).roundToInt()) }
            .size(52.dp)
            .systemGestureExclusion()
            .pointerInput(Unit) {

                var dragOffset = Offset.Zero
                detectDragGestures(
                    onDragStart = {
                        dragOffset = latestPosition
                        onDragStart()
                    },
                    onDragEnd = {
                        onDragEnd()
                    },
                    onDragCancel = {
                        onDragEnd()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffset += dragAmount
                        latestOnDrag(dragOffset)
                    }
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(modifier = Modifier.size(18.dp).padding(top = 8.dp)) {
            drawCircle(color = color, radius = size.minDimension / 2f)
        }
    }
}

@Composable
private fun ReaderBackgroundLayer(settings: ReaderSettings, bgCard: Color) {
    val context = LocalContext.current

    if (settings.isDarkMode) {
        Box(modifier = Modifier.fillMaxSize().background(bgCard))
        return
    }

    when (settings.bgThemeId) {
        "PARCHMENT" -> {
            Image(
                painter = painterResource(id = R.drawable.parchment_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.tint(
                    color = Color(0xFFF6D99C),
                    blendMode = BlendMode.Multiply
                ),
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ParchmentBg.copy(alpha = 0.42f))
            )
        }
        "CREAM" -> Box(modifier = Modifier.fillMaxSize().background(CreamBg))
        "MINT" -> Box(modifier = Modifier.fillMaxSize().background(MintBg))
        "CUSTOM" -> {
            val file = remember { File(context.filesDir, "custom_reader_bg.jpg") }
            val customBitmap = remember(settings.bgThemeId, settings.customBgVersion) {
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
            }
            if (customBitmap != null) {
                Image(
                    bitmap = customBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                val veilColor = if (settings.customBgLightText) Color.Black else Color.White
                Box(modifier = Modifier.fillMaxSize().background(veilColor.copy(alpha = settings.customBgOverlayAlpha)))
            } else {
                Box(modifier = Modifier.fillMaxSize().background(bgCard))
            }
        }
        else -> Box(modifier = Modifier.fillMaxSize().background(bgCard))
    }
}