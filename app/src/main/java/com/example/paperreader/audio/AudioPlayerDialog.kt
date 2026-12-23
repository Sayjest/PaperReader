package com.example.paperreader.audio

import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.paperreader.LocalAppStrings
import com.example.paperreader.formatDurationMs
import com.example.paperreader.reader.BookItem
import com.example.paperreader.ui.theme.ActiveWordBg
import com.example.paperreader.ui.theme.DeleteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

@Composable
fun AudioPlayerDialog(
    currentBook: BookItem?,
    fullBookText: String = "",
    currentPageStartChar: Int = 0,
    ttsEnabled: Boolean = true,
    initialScopeId: String? = null,
    bgCard: Color,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val bookScopeId = currentBook?.id
    val globalScopeId = AudioPlaylistManager.GLOBAL_SCOPE_ID
    val ttsScopeId = "__tts_auto_read__"

    var selectedTabScope by rememberSaveable {
        mutableStateOf(
            when {
                initialScopeId != null -> initialScopeId
                bookScopeId != null && BookTtsAutoReader.isAutoReading && BookTtsAutoReader.activeBookId == bookScopeId -> ttsScopeId
                BookAudioPlayerController.isPlaying -> BookAudioPlayerController.activeScopeId
                bookScopeId != null -> bookScopeId
                else -> globalScopeId
            }
        )
    }

    var tabState by remember(selectedTabScope) {
        mutableStateOf(AudioPlaylistManager.loadState(context, selectedTabScope))
    }
    var isScanning by remember { mutableStateOf(false) }
    var duplicatePromptCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedTabScope) {
        tabState = AudioPlaylistManager.loadState(context, selectedTabScope)
        if (!BookAudioPlayerController.isPlaying && BookAudioPlayerController.activeScopeId != selectedTabScope) {
            BookAudioPlayerController.loadScopeIntoPlayer(context, selectedTabScope, autoPlay = false)
        }
    }

    val isThisTabActiveInPlayer = BookAudioPlayerController.activeScopeId == selectedTabScope
    val displayTracks = if (isThisTabActiveInPlayer && BookAudioPlayerController.tracks.isNotEmpty()) {
        BookAudioPlayerController.tracks
    } else {
        tabState.tracks
    }
    val currentIdx = if (isThisTabActiveInPlayer) BookAudioPlayerController.currentTrackIndex else tabState.currentIndex
    val currentPos = if (isThisTabActiveInPlayer) BookAudioPlayerController.currentPositionMs else tabState.positionMs
    val totalDur = if (isThisTabActiveInPlayer) BookAudioPlayerController.durationMs else 0L
    val speed = if (isThisTabActiveInPlayer) BookAudioPlayerController.playbackSpeed else tabState.speed
    val repeatMode = if (isThisTabActiveInPlayer) BookAudioPlayerController.repeatMode else tabState.repeatMode
    val shuffleOn = if (isThisTabActiveInPlayer) BookAudioPlayerController.shuffleEnabled else tabState.shuffleEnabled
    val isPlayingNow = isThisTabActiveInPlayer && BookAudioPlayerController.isPlaying

    val multiFilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            isScanning = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    AudioPlaylistManager.addFilesFromUris(context, selectedTabScope, uris, sortByName = false)
                }
                tabState = res.state
                if (res.addedCount > 0) {
                    BookAudioPlayerController.loadScopeIntoPlayer(context, selectedTabScope, autoPlay = false)
                }
                isScanning = false
                if (res.duplicateCount > 0) {
                    duplicatePromptCount = res.duplicateCount
                } else {
                    Toast.makeText(context, strings.tracksAddedToast(res.addedCount), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            isScanning = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    AudioPlaylistManager.addFolderFromTreeUri(context, selectedTabScope, treeUri, sortByName = false)
                }
                tabState = res.state
                if (res.addedCount > 0) {
                    BookAudioPlayerController.loadScopeIntoPlayer(context, selectedTabScope, autoPlay = false)
                }
                isScanning = false
                if (res.duplicateCount > 0) {
                    duplicatePromptCount = res.duplicateCount
                } else {
                    Toast.makeText(
                        context,
                        if (res.addedCount > 0) strings.folderTracksAddedToast(res.addedCount) else strings.noAudioInFolderToast,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    @Composable
    fun TrackListSection(modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { multiFilesPicker.launch(arrayOf("audio/*")) },
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.addFilesBtn, fontSize = 12.sp)
                }

                Button(
                    onClick = { folderPicker.launch(null) },
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.addFolderBtn, fontSize = 12.sp)
                }

                val isAlreadySorted = remember(displayTracks) {
                    AudioPlaylistManager.isSortedByName(displayTracks)
                }

                if (!isAlreadySorted) {
                    IconButton(
                        onClick = {
                            tabState = BookAudioPlayerController.applySortedTracks(context, selectedTabScope)
                            Toast.makeText(context, strings.sortedByNameToast, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Outlined.SortByAlpha,
                            contentDescription = strings.sortByNameDesc,
                            tint = textMain,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (displayTracks.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            tabState = AudioPlaylistManager.clearTracks(context, selectedTabScope)
                            if (BookAudioPlayerController.activeScopeId == selectedTabScope) {
                                BookAudioPlayerController.loadScopeIntoPlayer(context, selectedTabScope, autoPlay = false)
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = strings.clearListDesc, tint = DeleteText, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(6.dp)
            ) {
                if (isScanning) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = textMain)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.scanningAudio, fontSize = 13.sp, color = textMuted)
                        }
                    }
                } else if (displayTracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = strings.audioListEmpty,
                            fontSize = 13.sp,
                            color = textMuted,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    val chaptersListState = rememberLazyListState()
                    LaunchedEffect(currentIdx, displayTracks.size) {
                        if (currentIdx in displayTracks.indices) {
                            chaptersListState.animateScrollToItem((currentIdx - 1).coerceAtLeast(0))
                        }
                    }

                    LazyColumn(
                        state = chaptersListState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                    itemsIndexed(displayTracks) { idx, track ->
                            val isCurrent = idx == currentIdx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCurrent) ActiveWordBg.copy(alpha = 0.65f) else Color.Transparent)
                                    .clickable {
                                        if (BookAudioPlayerController.activeScopeId != selectedTabScope) {
                                            val updated = tabState.copy(currentIndex = idx, positionMs = 0L)
                                            AudioPlaylistManager.saveState(context, selectedTabScope, updated)
                                            tabState = updated
                                            BookAudioPlayerController.loadScopeIntoPlayer(context, selectedTabScope, autoPlay = true)
                                        } else {
                                            BookAudioPlayerController.playTrackAt(idx)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    fontSize = 12.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) textMain else textMuted,
                                    modifier = Modifier.width(26.dp)
                                )
                                Text(
                                    text = track.title,
                                    fontSize = 13.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    color = textMain,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        tabState = BookAudioPlayerController.removeTrackSmoothly(context, selectedTabScope, idx)
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = strings.removeTrackDesc, tint = textMuted, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    @Composable
    fun TtsAutoReadSection(modifier: Modifier = Modifier) {
        val targetBookId = bookScopeId ?: return
        var savedPos by remember(targetBookId, BookTtsAutoReader.currentUtteranceRange) {
            mutableIntStateOf(
                if (BookTtsAutoReader.isAutoReading && BookTtsAutoReader.activeBookId == targetBookId) {
                    BookTtsAutoReader.currentUtteranceRange?.first ?: BookTtsAutoReader.getSavedCharIndex(context, targetBookId)
                } else {
                    BookTtsAutoReader.getSavedCharIndex(context, targetBookId)
                }
            )
        }
        var ttsSpeed by remember { mutableFloatStateOf(BookTtsAutoReader.getSpeechRate(context, targetBookId)) }
        val isReadingNow = BookTtsAutoReader.isAutoReading &&
                !BookTtsAutoReader.isPausedForLookup &&
                BookTtsAutoReader.activeBookId == targetBookId
        val totalChars = fullBookText.length.coerceAtLeast(1)
        val progressFraction = (savedPos.toFloat() / totalChars.toFloat()).coerceIn(0f, 1f)
        val snippet = remember(savedPos, fullBookText) {
            BookTtsAutoReader.getPreviewSnippet(context, targetBookId, fullBookText)
        }

        Column(
            modifier = modifier.padding(top = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Прогресс и фрагмент текста, с которого продолжится чтение
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.ttsProgressLabel, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = textMuted)
                    Text("${(progressFraction * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textMain)
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color = textMain,
                    trackColor = borderColor,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
                if (snippet.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "«$snippet»",
                        fontSize = 13.sp,
                        color = textMain,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Кнопки управления: Пред. предложение / Play-Pause / След. предложение
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        BookTtsAutoReader.skipSentence(context, targetBookId, fullBookText, forward = false)
                        savedPos = BookTtsAutoReader.getSavedCharIndex(context, targetBookId)
                    },
                    enabled = fullBookText.isNotBlank()
                ) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = strings.prevSentenceDesc, tint = textMain)
                }

                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .clickable(enabled = fullBookText.isNotBlank()) {
                            if (isReadingNow) {
                                BookTtsAutoReader.stop(context)
                            } else {
                                BookTtsAutoReader.setBookTitle(currentBook.title)
                                BookTtsAutoReader.startOrResume(
                                    context = context,
                                    bookId = targetBookId,
                                    fullText = fullBookText,
                                    fallbackStartCharIndex = currentPageStartChar,
                                    rate = ttsSpeed
                                )
                            }
                        },

                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isReadingNow) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isReadingNow) strings.stopDesc else strings.readAloudDesc,
                        tint = textMain,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = {
                        BookTtsAutoReader.skipSentence(context, targetBookId, fullBookText, forward = true)
                        savedPos = BookTtsAutoReader.getSavedCharIndex(context, targetBookId)
                    },
                    enabled = fullBookText.isNotBlank()
                ) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = strings.nextSentenceDesc, tint = textMain)
                }
            }

            // Нижний ряд: Скорость речи и кнопка "С текущей страницы"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val ttsSpeeds = listOf(0.7f, 0.85f, 1.0f, 1.2f, 1.4f, 1.6f)
                FilterChip(
                    selected = abs(ttsSpeed - 1.0f) > 0.05f,
                    onClick = {
                        val nextIdx = (ttsSpeeds.indexOfFirst { abs(it - ttsSpeed) < 0.05f } + 1) % ttsSpeeds.size
                        val nextSpeed = ttsSpeeds[nextIdx]
                        ttsSpeed = nextSpeed
                        BookTtsAutoReader.setSpeechRate(context, nextSpeed, targetBookId)
                    },
                    label = { Text(strings.ttsSpeedChip(String.format(Locale.US, "%.2gx", ttsSpeed)), fontSize = 11.sp) }
                )

                TextButton(
                    onClick = {
                        BookTtsAutoReader.saveSavedCharIndex(context, targetBookId, currentPageStartChar)
                        savedPos = currentPageStartChar
                        if (isReadingNow) {
                            BookTtsAutoReader.setBookTitle(currentBook.title)
                            BookTtsAutoReader.startOrResume(
                                context = context,
                                bookId = targetBookId,
                                fullText = fullBookText,
                                overrideStartCharIndex = currentPageStartChar,
                                rate = ttsSpeed
                            )
                        }
                        Toast.makeText(context, strings.ttsMovedToPageToast, Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(strings.fromCurrentPage, fontSize = 12.sp, color = textMain)
                }
            }
        }
    }
    @Composable
    fun ControlsSection(modifier: Modifier = Modifier) {
        var sliderDragMs by remember(selectedTabScope) { mutableStateOf<Long?>(null) }
        val effectivePosMs = sliderDragMs ?: currentPos
        val currentTrackTitle = displayTracks.getOrNull(currentIdx)?.title.orEmpty()

        val sliderFraction = if (isThisTabActiveInPlayer && totalDur > 0L && displayTracks.isNotEmpty()) {
            (effectivePosMs.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.Center
        ) {
            if (isLandscape && currentTrackTitle.isNotBlank()) {
                Text(
                    text = currentTrackTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textMain,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Slider(
                value = sliderFraction,
                onValueChange = { fraction ->
                    if (isThisTabActiveInPlayer && totalDur > 0L) {
                        sliderDragMs = (fraction * totalDur).toLong()
                    }
                },
                onValueChangeFinished = {
                    sliderDragMs?.let { target ->
                        BookAudioPlayerController.seekTo(target)
                    }
                    sliderDragMs = null
                },
                enabled = displayTracks.isNotEmpty() && isThisTabActiveInPlayer && totalDur > 0L,
                modifier = Modifier.fillMaxWidth().height(28.dp),
                colors = SliderDefaults.colors(thumbColor = textMain, activeTrackColor = accentColor)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shownPos = if (isThisTabActiveInPlayer && displayTracks.isNotEmpty()) effectivePosMs else 0L
                val shownDur = if (isThisTabActiveInPlayer && displayTracks.isNotEmpty() && totalDur > 0L) formatDurationMs(
                    totalDur
                ) else "--:--"
                Text(formatDurationMs(shownPos), fontSize = 11.sp, color = textMuted)
                Text(shownDur, fontSize = 11.sp, color = textMuted)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (isThisTabActiveInPlayer) BookAudioPlayerController.skipPrevious() },
                    enabled = displayTracks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = strings.prevTrackDesc, tint = textMain)
                }

                IconButton(
                    onClick = { if (isThisTabActiveInPlayer) BookAudioPlayerController.seekBy(-15_000L) },
                    enabled = displayTracks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.Replay10, contentDescription = strings.rewind15Desc, tint = textMain)
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .clickable(enabled = displayTracks.isNotEmpty()) {
                            if (BookAudioPlayerController.activeScopeId != selectedTabScope) {
                                BookAudioPlayerController.loadScopeIntoPlayer(context, selectedTabScope, autoPlay = true)
                            } else {
                                BookAudioPlayerController.togglePlayPause(context, bookScopeId)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlayingNow) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlayingNow) strings.pauseDesc else strings.playDesc,
                        tint = textMain,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = { if (isThisTabActiveInPlayer) BookAudioPlayerController.seekBy(15_000L) },
                    enabled = displayTracks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.Forward10, contentDescription = strings.forward15Desc, tint = textMain)
                }

                IconButton(
                    onClick = { if (isThisTabActiveInPlayer) BookAudioPlayerController.skipNext() },
                    enabled = displayTracks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = strings.nextTrackDesc, tint = textMain)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                val speeds = listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f, 3.5f, 4.0f)

                FilterChip(
                    modifier = Modifier.align(Alignment.CenterStart),
                    selected = speed != 1.0f,
                    onClick = {
                        val nextIdx = (speeds.indexOfFirst { abs(it - speed) < 0.05f } + 1) % speeds.size
                        val newSpeed = speeds[nextIdx]
                        if (isThisTabActiveInPlayer) {
                            BookAudioPlayerController.setSpeed(newSpeed)
                        } else {
                            val updated = tabState.copy(speed = newSpeed)
                            AudioPlaylistManager.saveState(context, selectedTabScope, updated)
                            tabState = updated
                        }
                    },
                    label = { Text(String.format(Locale.US, "%.2gx", speed), fontSize = 11.sp) }
                )

                FilterChip(
                    modifier = Modifier.align(Alignment.Center),
                    selected = repeatMode != AudioRepeatMode.OFF,
                    onClick = {
                        if (isThisTabActiveInPlayer) {
                            BookAudioPlayerController.cycleRepeatMode()
                        } else {
                            val updated = tabState.copy(repeatMode = tabState.repeatMode.next())
                            AudioPlaylistManager.saveState(context, selectedTabScope, updated)
                            tabState = updated
                        }
                    },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (repeatMode == AudioRepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(repeatMode.localizedLabel(strings), fontSize = 10.sp, maxLines = 1)
                        }
                    }
                )

                FilterChip(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    selected = shuffleOn,
                    onClick = {
                        if (isThisTabActiveInPlayer) {
                            BookAudioPlayerController.toggleShuffle()
                        } else {
                            val updated = tabState.copy(shuffleEnabled = !tabState.shuffleEnabled)
                            AudioPlaylistManager.saveState(context, selectedTabScope, updated)
                            tabState = updated
                        }
                    },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Shuffle, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(strings.randomChip, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                )
            }
        }
    }

    val screenHeightDp = configuration.screenHeightDp
    val dialogHeight = if (isLandscape) (screenHeightDp * 0.90f).dp.coerceIn(260.dp, 420.dp)
    else (screenHeightDp * 0.85f).dp.coerceIn(360.dp, 560.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.92f else 0.94f)
                .widthIn(max = if (isLandscape) 760.dp else 540.dp)
                .height(dialogHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(bgCard)
                .border(1.dp, borderColor, RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Headphones, contentDescription = null, tint = textMain, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.audioPlayerTitle, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = textMain)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = textMuted, modifier = Modifier.size(18.dp))
                }
            }
            if (bookScopeId != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedTabScope == bookScopeId,
                        onClick = { selectedTabScope = bookScopeId },
                        label = { Text(strings.tabThisBook, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedTabScope == globalScopeId,
                        onClick = { selectedTabScope = globalScopeId },
                        label = { Text(strings.tabGlobalAudio, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                    if (ttsEnabled && fullBookText.isNotBlank()) {
                        FilterChip(
                            selected = selectedTabScope == ttsScopeId,
                            onClick = { selectedTabScope = ttsScopeId },
                            label = { Text(strings.tabTtsText, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            if (selectedTabScope == ttsScopeId && bookScopeId != null) {
                TtsAutoReadSection(modifier = Modifier.weight(1f).fillMaxWidth())
            } else if (isLandscape) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TrackListSection(modifier = Modifier.weight(1f).fillMaxHeight())
                    VerticalDivider(color = borderColor.copy(alpha = 0.6f), thickness = 1.dp)
                    ControlsSection(modifier = Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                TrackListSection(modifier = Modifier.weight(1f).fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                ControlsSection(modifier = Modifier.fillMaxWidth())
            }
        }
    }
    if (duplicatePromptCount > 0) {
        AlertDialog(
            onDismissRequest = { duplicatePromptCount = 0 },
            containerColor = bgCard,
            title = {
                Text(strings.dupTracksTitle(duplicatePromptCount), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textMain)
            },
            text = {
                Text(
                    text = strings.dupTracksText,
                    fontSize = 14.sp,
                    color = textMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    duplicatePromptCount = 0
                    tabState = BookAudioPlayerController.applySortedTracks(context, selectedTabScope)
                }) {
                    Text(strings.sortByNameAZ, color = textMain, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicatePromptCount = 0 }) {
                    Text(strings.keepAsIs, color = textMuted)
                }
            }
        )
    }
}
