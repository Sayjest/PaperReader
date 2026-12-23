package com.example.paperreader.audio

import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.paperreader.AppStrings
import com.example.paperreader.LocalAppStrings
import com.example.paperreader.formatDurationMs
import com.example.paperreader.reader.BookItem
import com.example.paperreader.reader.BookManager
import com.example.paperreader.ui.theme.ActiveWordBg
import com.example.paperreader.ui.theme.DeleteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

@Composable
fun AudioBookScreen(
    book: BookItem?,
    bgCard: Color,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (book == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(strings.audioBookNotSelected, color = textMuted, fontSize = 15.sp)
        }
        return
    }

    var savedState by remember(book.id) {
        mutableStateOf(AudioPlaylistManager.loadState(context, book.id))
    }
    var isScanning by remember { mutableStateOf(false) }

    LaunchedEffect(book.id) {
        savedState = AudioPlaylistManager.loadState(context, book.id)
        if (!BookAudioPlayerController.isPlaying && BookAudioPlayerController.activeScopeId != book.id) {
            BookAudioPlayerController.loadScopeIntoPlayer(context, book.id, autoPlay = false)
        }
        val enriched = withContext(Dispatchers.IO) {
            AudioPlaylistManager.ensureTrackDurations(context, book.id)
        }
        if (enriched.tracks != savedState.tracks) {
            savedState = enriched
        }
    }

    val isThisBookActive = BookAudioPlayerController.activeScopeId == book.id
    val tracks = if (isThisBookActive && BookAudioPlayerController.tracks.isNotEmpty()) {
        BookAudioPlayerController.tracks
    } else {
        savedState.tracks
    }
    val currentIdx = if (isThisBookActive) BookAudioPlayerController.currentTrackIndex else savedState.currentIndex
    val currentPos = if (isThisBookActive) BookAudioPlayerController.currentPositionMs else savedState.positionMs
    val totalDur = if (isThisBookActive) BookAudioPlayerController.durationMs else 0L
    val speed = if (isThisBookActive) BookAudioPlayerController.playbackSpeed else savedState.speed
    val repeatMode = if (isThisBookActive) BookAudioPlayerController.repeatMode else savedState.repeatMode
    val shuffleOn = if (isThisBookActive) BookAudioPlayerController.shuffleEnabled else savedState.shuffleEnabled
    val isPlayingNow = isThisBookActive && BookAudioPlayerController.isPlaying

    val multiFilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            isScanning = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    AudioPlaylistManager.addFilesFromUris(context, book.id, uris, sortByName = false)
                }
                savedState = res.state
                if (res.addedCount > 0) {
                    BookAudioPlayerController.loadScopeIntoPlayer(context, book.id, autoPlay = false)
                }
                isScanning = false
                Toast.makeText(context, strings.tracksAddedToast(res.addedCount), Toast.LENGTH_SHORT).show()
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
                    AudioPlaylistManager.addFolderFromTreeUri(context, book.id, treeUri, sortByName = false)
                }
                savedState = res.state
                if (res.addedCount > 0) {
                    BookAudioPlayerController.loadScopeIntoPlayer(context, book.id, autoPlay = false)
                }
                isScanning = false
                Toast.makeText(context, strings.folderTracksAddedToast(res.addedCount), Toast.LENGTH_SHORT).show()
            }
        }
    }

    @Composable
    fun PlayerControlsBlock(modifier: Modifier = Modifier) {
        var sliderDragMs by remember(book.id) { mutableStateOf<Long?>(null) }
        val effectivePosMs = sliderDragMs ?: currentPos
        val currentTrackTitle = tracks.getOrNull(currentIdx)?.title ?: strings.noTracksLabel
        val sliderFraction = if (isThisBookActive && totalDur > 0L && tracks.isNotEmpty()) {
            (effectivePosMs.toFloat() / totalDur.toFloat()).coerceIn(0f, 1f)
        } else 0f

        Column(
            modifier = modifier.verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val coverFile = remember(book.id) { BookManager.getBookCoverFile(context, book.id) }
            val coverBmp = remember(coverFile?.absolutePath) {
                coverFile?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }
            }
            val coverSize = if (isLandscape) 68.dp else 136.dp

            Box(
                modifier = Modifier
                    .size(coverSize)
                    .clip(RoundedCornerShape(18.dp))
                    .background(accentColor.copy(alpha = 0.55f))
                    .border(1.dp, borderColor, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (coverBmp != null) {
                    Image(
                        bitmap = coverBmp,
                        contentDescription = strings.coverDesc,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Headphones,
                        contentDescription = null,
                        tint = textMain,
                        modifier = Modifier.size(if (isLandscape) 38.dp else 48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))

            Text(
                text = book.title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = textMain,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            val credits = listOfNotNull(
                book.author.takeIf { it.isNotBlank() },
                book.narrator.takeIf { it.isNotBlank() }?.let { strings.narratedByShort(it) }
            ).joinToString(" • ")

            if (credits.isNotBlank()) {
                Text(
                    text = credits,
                    fontSize = 12.sp,
                    color = textMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (tracks.isNotEmpty()) {
                Text(
                    text = currentTrackTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = textMain.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Slider(
                value = sliderFraction,
                onValueChange = { fraction ->
                    if (isThisBookActive && totalDur > 0L) {
                        sliderDragMs = (fraction * totalDur).toLong()
                    }
                },
                onValueChangeFinished = {
                    sliderDragMs?.let { BookAudioPlayerController.seekTo(it) }
                    sliderDragMs = null
                },
                enabled = tracks.isNotEmpty() && isThisBookActive && totalDur > 0L,
                modifier = Modifier.fillMaxWidth().height(28.dp),
                colors = SliderDefaults.colors(thumbColor = textMain, activeTrackColor = accentColor)
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shownPos = if (isThisBookActive && tracks.isNotEmpty()) effectivePosMs else 0L
                val shownDur = if (isThisBookActive && tracks.isNotEmpty() && totalDur > 0L) formatDurationMs(
                    totalDur
                ) else "--:--"
                Text(formatDurationMs(shownPos), fontSize = 11.sp, color = textMuted)
                Text(shownDur, fontSize = 11.sp, color = textMuted)
            }

            val totalBookMs = remember(tracks, totalDur, currentIdx) {
                tracks.mapIndexed { idx, t ->
                    when {
                        t.durationMs > 0L -> t.durationMs
                        isThisBookActive && idx == currentIdx && totalDur > 0L -> totalDur
                        else -> 0L
                    }
                }.sum()
            }
            if (totalBookMs > 0L) {
                val elapsedBookMs = remember(tracks, currentIdx, effectivePosMs, totalDur) {
                    val prevSum = tracks.take(currentIdx.coerceIn(0, tracks.size)).sumOf { it.durationMs }
                    val curTrackDur = tracks.getOrNull(currentIdx)?.durationMs?.takeIf { it > 0L } ?: totalDur
                    val clampedCur = if (curTrackDur > 0L) effectivePosMs.coerceIn(0L, curTrackDur) else effectivePosMs
                    (prevSum + clampedCur).coerceIn(0L, totalBookMs)
                }
                val remainingBookMs = (totalBookMs - elapsedBookMs).coerceAtLeast(0L)
                Text(
                    text = strings.audioBookTimeSummary(
                        formatHumanDuration(elapsedBookMs, strings),
                        formatHumanDuration(remainingBookMs, strings),
                        formatHumanDuration(totalBookMs, strings)
                    ),
                    fontSize = 11.sp,
                    color = textMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = if (isLandscape) 2.dp else 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (isThisBookActive) BookAudioPlayerController.skipPrevious() },
                    enabled = tracks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = strings.prevTrackDesc, tint = textMain)
                }

                IconButton(
                    onClick = { if (isThisBookActive) BookAudioPlayerController.seekBy(-15_000L) },
                    enabled = tracks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.Replay10, contentDescription = strings.rewind15Desc, tint = textMain)
                }

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .clickable(enabled = tracks.isNotEmpty()) {
                            if (BookAudioPlayerController.activeScopeId != book.id) {
                                BookAudioPlayerController.loadScopeIntoPlayer(context, book.id, autoPlay = true)
                            } else {
                                BookAudioPlayerController.togglePlayPause(context, book.id)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlayingNow) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlayingNow) strings.pauseDesc else strings.actionListen,
                        tint = textMain,
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(
                    onClick = { if (isThisBookActive) BookAudioPlayerController.seekBy(15_000L) },
                    enabled = tracks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.Forward10, contentDescription = strings.forward15Desc, tint = textMain)
                }
                IconButton(
                    onClick = { if (isThisBookActive) BookAudioPlayerController.skipNext() },
                    enabled = tracks.isNotEmpty()
                ) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = strings.nextTrackDesc, tint = textMain)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val speeds = listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f, 3.5f, 4.0f)

                FilterChip(
                    selected = speed != 1.0f,
                    onClick = {
                        val nextIdx = (speeds.indexOfFirst { abs(it - speed) < 0.05f } + 1) % speeds.size
                        val newSpeed = speeds[nextIdx]
                        if (isThisBookActive) {
                            BookAudioPlayerController.setSpeed(newSpeed)
                        } else {
                            val updated = savedState.copy(speed = newSpeed)
                            AudioPlaylistManager.saveState(context, book.id, updated)
                            savedState = updated
                        }
                    },
                    label = { Text(String.format(Locale.US, "%.2gx", speed), fontSize = 11.sp) }
                )
                FilterChip(
                    selected = repeatMode != AudioRepeatMode.OFF,
                    onClick = {
                        if (isThisBookActive) {
                            BookAudioPlayerController.cycleRepeatMode()
                        } else {
                            val updated = savedState.copy(repeatMode = savedState.repeatMode.next())
                            AudioPlaylistManager.saveState(context, book.id, updated)
                            savedState = updated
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
                    selected = shuffleOn,
                    onClick = {
                        if (isThisBookActive) {
                            BookAudioPlayerController.toggleShuffle()
                        } else {
                            val updated = savedState.copy(shuffleEnabled = !savedState.shuffleEnabled)
                            AudioPlaylistManager.saveState(context, book.id, updated)
                            savedState = updated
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
                val hasAudioAnchor = savedState.anchorTrackIndex in tracks.indices
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasAudioAnchor) accentColor.copy(alpha = 0.65f) else Color.Transparent,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .combinedClickable(
                            onClick = {
                                if (hasAudioAnchor) {
                                    // Возвращаемся на закреплённый момент и снимаем якорь
                                    val targetIdx = savedState.anchorTrackIndex
                                    val targetMs = savedState.anchorPositionMs
                                    val cleared = savedState.copy(anchorTrackIndex = -1, anchorPositionMs = 0L)
                                    AudioPlaylistManager.saveState(context, book.id, cleared)
                                    savedState = cleared
                                    BookAudioPlayerController.seekToTrackAndPosition(context, book.id, targetIdx, targetMs)
                                    Toast.makeText(context, strings.audioAnchorReturnToast, Toast.LENGTH_SHORT).show()
                                } else if (tracks.isNotEmpty()) {
                                    // Ставим якорь на текущую секунду
                                    val anchored = savedState.copy(
                                        currentIndex = currentIdx,
                                        positionMs = currentPos,
                                        anchorTrackIndex = currentIdx,
                                        anchorPositionMs = currentPos
                                    )
                                    AudioPlaylistManager.saveState(context, book.id, anchored)
                                    savedState = anchored
                                    Toast.makeText(
                                        context,
                                        strings.audioAnchorSetToast(currentIdx + 1,
                                            formatDurationMs(currentPos)
                                        ),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onLongClick = {
                                if (hasAudioAnchor) {
                                    val cleared = savedState.copy(anchorTrackIndex = -1, anchorPositionMs = 0L)
                                    AudioPlaylistManager.saveState(context, book.id, cleared)
                                    savedState = cleared
                                    Toast.makeText(context, strings.audioAnchorRemovedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (hasAudioAnchor) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkAdd,
                            contentDescription = strings.audioAnchorDesc,
                            tint = textMain,
                            modifier = Modifier.size(15.dp)
                        )
                        if (hasAudioAnchor) {
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${savedState.anchorTrackIndex + 1}•${
                                    formatDurationMs(
                                        savedState.anchorPositionMs
                                    )
                                }",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textMain,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
    @Composable
    fun ChaptersListBlock(modifier: Modifier = Modifier) {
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
                if (!AudioPlaylistManager.isSortedByName(tracks)) {
                    IconButton(
                        onClick = {
                            savedState = BookAudioPlayerController.applySortedTracks(context, book.id)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Outlined.SortByAlpha, contentDescription = strings.sortAZDesc, tint = textMain, modifier = Modifier.size(20.dp))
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
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = textMain)
                    }
                } else if (tracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = strings.audioChaptersEmpty,
                            fontSize = 13.sp,
                            color = textMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    val chaptersListState = rememberLazyListState()
                    LaunchedEffect(currentIdx, tracks.size) {
                        if (currentIdx in tracks.indices) {
                            chaptersListState.animateScrollToItem((currentIdx - 1).coerceAtLeast(0))
                        }
                    }

                    LazyColumn(
                        state = chaptersListState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(tracks) { idx, track ->
                            val isCurrent = idx == currentIdx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCurrent) ActiveWordBg.copy(alpha = 0.65f) else Color.Transparent)
                                    .clickable {
                                        if (BookAudioPlayerController.activeScopeId != book.id) {
                                            val updated = savedState.copy(currentIndex = idx, positionMs = 0L)
                                            AudioPlaylistManager.saveState(context, book.id, updated)
                                            savedState = updated
                                            BookAudioPlayerController.loadScopeIntoPlayer(context, book.id, autoPlay = true)
                                        } else {
                                            BookAudioPlayerController.playTrackAt(idx)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    fontSize = 12.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) textMain else textMuted,
                                    modifier = Modifier.width(28.dp)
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
                                        savedState = BookAudioPlayerController.removeTrackSmoothly(context, book.id, idx)
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = strings.removeTrackDesc, tint = DeleteText.copy(alpha = 0.75f), modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (isLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(bgCard)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PlayerControlsBlock(modifier = Modifier.weight(1f).fillMaxHeight())
            VerticalDivider(color = borderColor.copy(alpha = 0.6f), thickness = 1.dp)
            ChaptersListBlock(modifier = Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgCard)
                .padding(16.dp)
        ) {
            PlayerControlsBlock(modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(12.dp))
            ChaptersListBlock(modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
}

private fun formatHumanDuration(ms: Long, strings: AppStrings): String {
    val totalMin = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMin / 60L
    val mins = totalMin % 60L
    return if (hours > 0L) strings.timeHoursMinutes(hours, mins) else strings.timeMinutesOnly(mins)
}
