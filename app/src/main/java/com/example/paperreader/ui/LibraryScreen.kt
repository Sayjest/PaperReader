package com.example.paperreader.ui

import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.example.paperreader.LocalAppStrings
import com.example.paperreader.audio.AudioPlayerDialog
import com.example.paperreader.audio.AudioPlaylistManager
import com.example.paperreader.audio.BookAudioPlayerController
import com.example.paperreader.reader.BookItem
import com.example.paperreader.reader.BookManager
import com.example.paperreader.ui.theme.ActiveWordBg
import com.example.paperreader.ui.theme.DeleteBg
import com.example.paperreader.ui.theme.DeleteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun LibraryScreen(
    books: List<BookItem>,
    activeBookId: String?,
    isImporting: Boolean,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onAddBookClick: () -> Unit,
    onOpenBook: (BookItem) -> Unit,
    onDeleteBooks: (Set<String>) -> Unit,
    onReorderBooks: (List<BookItem>) -> Unit,
    onAddAudioBookClick: () -> Unit,
    onBooksUpdated: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var isEditMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var inspectedBookId by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var coverRefreshTick by remember { mutableIntStateOf(0) }
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetId = inspectedBookId
        if (uri != null && targetId != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    BookManager.saveBookCoverFromUri(context, targetId, uri)
                }
                if (ok) {
                    BookAudioPlayerController.refreshActiveBookMetadata(context, targetId)
                    coverRefreshTick++
                    onBooksUpdated()
                    Toast.makeText(context, strings.coverUpdated, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    var audioConfigBookId by rememberSaveable { mutableStateOf<String?>(null) }
    val inspectedBook = books.find { it.id == inspectedBookId }
    val audioConfigBook = books.find { it.id == audioConfigBookId }
    var recentlyMovedBookId by remember { mutableStateOf<String?>(null) }
    var scrollFollowBookId by remember { mutableStateOf<String?>(null) }
    var scrollTrigger by remember { mutableIntStateOf(0) }

    val scrollState = rememberScrollState()
    val itemBounds =
        remember { mutableStateMapOf<String, Pair<Float, Float>>() } // id -> (topY, height)
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(recentlyMovedBookId) {
        if (recentlyMovedBookId != null) {
            delay(450L)
            recentlyMovedBookId = null
        }
    }

    LaunchedEffect(scrollTrigger) {
        val targetId = scrollFollowBookId ?: return@LaunchedEffect
        withFrameNanos { }
        val (topY, heightPx) = itemBounds[targetId] ?: return@LaunchedEffect
        val currentScroll = scrollState.value.toFloat()
        val bottomY = topY + heightPx

        if (topY < currentScroll) {
            scrollState.scrollTo((topY - 12f).toInt().coerceAtLeast(0))
        } else if (viewportHeightPx > 0f && bottomY > currentScroll + viewportHeightPx) {
            scrollState.scrollTo((bottomY - viewportHeightPx + 12f).toInt().coerceAtLeast(0))
        }
        scrollFollowBookId = null
    }

    fun moveBook(fromIdx: Int, toIdx: Int) {
        if (fromIdx !in books.indices || toIdx !in books.indices) return
        val mutable = books.toMutableList()
        val item = mutable.removeAt(fromIdx)
        mutable.add(toIdx, item)
        recentlyMovedBookId = item.id
        scrollFollowBookId = item.id
        scrollTrigger++
        onReorderBooks(mutable)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isEditMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { isEditMode = false; selectedIds = emptySet() }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = strings.exitEditModeDesc,
                            tint = textMain
                        )
                    }
                    Text(
                        strings.selectedCount(selectedIds.size),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textMain
                    )
                }
                Button(
                    onClick = {
                        onDeleteBooks(selectedIds)
                        selectedIds = emptySet()
                    },
                    enabled = selectedIds.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeleteBg,
                        contentColor = DeleteText,
                        disabledContainerColor = borderColor.copy(alpha = 0.35f),
                        disabledContentColor = textMuted.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.delete)
                }
            } else {
                Text(
                    strings.libraryTitle,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textMain
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = onAddAudioBookClick,
                        enabled = !isImporting,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = accentColor.copy(alpha = 0.7f),
                            contentColor = textMain
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Outlined.Headphones, contentDescription = strings.libraryAddAudioBook, modifier = Modifier.size(20.dp))
                    }
                    Button(
                        onClick = onAddBookClick,
                        enabled = !isImporting,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isImporting) strings.libraryLoading else strings.libraryAddBook)
                    }
                }
            }
        }
        Text(
            text = if (isEditMode) strings.libraryHintEdit else strings.libraryHintNormal,
            fontSize = 12.sp,
            color = textMuted,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
        )

        if (books.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    strings.libraryEmpty,
                    color = textMuted,
                    fontSize = 15.sp
                )
            }
        } else {
            val isLandscape =
                LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { viewportHeightPx = it.size.height.toFloat() }
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        val leftCol = books.withIndex().filter { it.index % 2 == 0 }
                        val rightCol = books.withIndex().filter { it.index % 2 == 1 }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            leftCol.forEach { (idx, book) ->
                                BookCardItem(
                                    book = book,
                                    currentIndex = idx,
                                    totalBooks = books.size,
                                    activeBookId = activeBookId,
                                    isEditMode = isEditMode,
                                    isSelected = book.id in selectedIds,
                                    isJustMoved = book.id == recentlyMovedBookId,
                                    accentColor = accentColor,
                                    borderColor = borderColor,
                                    textMain = textMain,
                                    textMuted = textMuted,
                                    onPositioned = { top, h -> itemBounds[book.id] = top to h },
                                    onInspect = { inspectedBookId = book.id },
                                    onClick = {
                                        if (isEditMode) {
                                            selectedIds =
                                                if (book.id in selectedIds) selectedIds - book.id else selectedIds + book.id
                                        } else {
                                            onOpenBook(book)
                                        }
                                    },
                                    onLongClick = { if (!isEditMode) isEditMode = true },
                                    onMoveUp = { moveBook(idx, idx - 1) },
                                    onMoveDown = { moveBook(idx, idx + 1) },
                                    modifier = Modifier.fillMaxWidth(),
                                    coverRefreshTick = coverRefreshTick
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rightCol.forEach { (idx, book) ->
                                BookCardItem(
                                    book = book,
                                    currentIndex = idx,
                                    totalBooks = books.size,
                                    activeBookId = activeBookId,
                                    isEditMode = isEditMode,
                                    isSelected = book.id in selectedIds,
                                    isJustMoved = book.id == recentlyMovedBookId,
                                    accentColor = accentColor,
                                    borderColor = borderColor,
                                    textMain = textMain,
                                    textMuted = textMuted,
                                    onPositioned = { top, h -> itemBounds[book.id] = top to h },
                                    onInspect = { inspectedBookId = book.id },
                                    onClick = {
                                        if (isEditMode) {
                                            selectedIds =
                                                if (book.id in selectedIds) selectedIds - book.id else selectedIds + book.id
                                        } else {
                                            onOpenBook(book)
                                        }
                                    },
                                    onLongClick = { if (!isEditMode) isEditMode = true },
                                    onMoveUp = { moveBook(idx, idx - 1) },
                                    onMoveDown = { moveBook(idx, idx + 1) },
                                    modifier = Modifier.fillMaxWidth(),
                                    coverRefreshTick = coverRefreshTick
                                )
                            }
                        }
                    }
                } else {
                    books.forEachIndexed { idx, book ->
                        BookCardItem(
                            book = book,
                            currentIndex = idx,
                            totalBooks = books.size,
                            activeBookId = activeBookId,
                            isEditMode = isEditMode,
                            isSelected = book.id in selectedIds,
                            isJustMoved = book.id == recentlyMovedBookId,
                            accentColor = accentColor,
                            borderColor = borderColor,
                            textMain = textMain,
                            textMuted = textMuted,
                            onPositioned = { top, h -> itemBounds[book.id] = top to h },
                            onInspect = { inspectedBookId = book.id },
                            onClick = {
                                if (isEditMode) {
                                    selectedIds =
                                        if (book.id in selectedIds) selectedIds - book.id else selectedIds + book.id
                                } else {
                                    onOpenBook(book)
                                }
                            },
                            onLongClick = { if (!isEditMode) isEditMode = true },
                            onMoveUp = { moveBook(idx, idx - 1) },
                            onMoveDown = { moveBook(idx, idx + 1) },
                            modifier = Modifier.fillMaxWidth(),
                            coverRefreshTick = coverRefreshTick
                        )
                    }
                }
            }
        }
    }

    inspectedBook?.let { infoBook ->
        val audioState = remember(infoBook.id, audioConfigBookId) {
            AudioPlaylistManager.loadState(context, infoBook.id)
        }
        val attachedCount = audioState.tracks.size

        val progressPercent = if (infoBook.isAudioOnly) {
            val isActive = BookAudioPlayerController.activeScopeId == infoBook.id
            val total = if (isActive && BookAudioPlayerController.tracks.isNotEmpty()) {
                BookAudioPlayerController.tracks.size
            } else {
                audioState.tracks.size
            }
            val idx = if (isActive) BookAudioPlayerController.currentTrackIndex else audioState.currentIndex
            val pos = if (isActive) BookAudioPlayerController.currentPositionMs else audioState.positionMs
            val dur = if (isActive) BookAudioPlayerController.durationMs else 0L

            if (total > 0) {
                val trackFraction = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
                (((idx + trackFraction) / total.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
            } else 0
        } else {
            (infoBook.progressFraction * 100).roundToInt()
        }

        val isDialogLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        AlertDialog(
            onDismissRequest = { inspectedBookId = null },
            modifier = Modifier.widthIn(max = 520.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    strings.bookInfoTitle,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = textMain
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val infoCoverFile = remember(infoBook.id, coverRefreshTick) {
                        BookManager.getBookCoverFile(context, infoBook.id)
                    }
                    val infoCoverBmp = remember(infoCoverFile?.absolutePath, coverRefreshTick) {
                        infoCoverFile?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (isDialogLandscape) 56.dp else 68.dp)
                                .height(if (isDialogLandscape) 76.dp else 92.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accentColor.copy(alpha = 0.45f))
                                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                .clickable { coverPicker.launch(arrayOf("image/*")) },
                            contentAlignment = Alignment.Center
                        ) {
                        if (infoCoverBmp != null) {
                            Image(
                                bitmap = infoCoverBmp,
                                contentDescription = strings.coverDesc,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            } else {
                                Icon(
                                    imageVector = if (infoBook.isAudioOnly) Icons.Outlined.Headphones else Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = strings.chooseCoverDesc,
                                    tint = textMain,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                infoBook.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textMain
                            )
                            Text(
                                text = if (infoBook.author.isNotBlank()) strings.authorPrefix(infoBook.author) else strings.authorUnknown,
                                fontSize = 13.sp,
                                color = if (infoBook.author.isNotBlank()) textMain else textMuted
                            )
                            Text(
                                text = strings.tapCoverToChange,
                                fontSize = 11.sp,
                                color = textMuted
                            )
                        }
                    }
                    if (infoBook.narrator.isNotBlank()) {
                        Text(
                            text = strings.narratorPrefix(infoBook.narrator),
                            fontSize = 14.sp,
                            color = textMain
                        )
                    }
                    Text(
                        text = if (infoBook.isAudioOnly) {
                            strings.audioBookMetaFormat(attachedCount)
                        } else {
                            strings.textBookMetaFormat(infoBook.format, infoBook.chapters.size)
                        },
                        fontSize = 13.sp,
                        color = textMuted
                    )
                    Text(
                        text = if (infoBook.isAudioOnly) strings.audioProgressLabel(progressPercent) else strings.readingProgressLabel(progressPercent),
                        fontSize = 13.sp,
                        color = textMuted
                    )
                    if (infoBook.format == "PDF") {
                        var sliderTol by remember(infoBook.id) { mutableFloatStateOf(infoBook.pdfSpacingTolerance) }
                        var isReparsing by remember { mutableStateOf(false) }

                        HorizontalDivider(color = borderColor.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.pdfSpacingTitle, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = textMain)
                            Text(String.format(Locale.US, "%.2f", sliderTol), fontSize = 11.sp, color = textMuted)
                        }
                        Slider(
                            value = sliderTol,
                            onValueChange = { sliderTol = it },
                            valueRange = 0.08f..0.38f,
                            modifier = Modifier.fillMaxWidth().height(28.dp),
                            colors = SliderDefaults.colors(thumbColor = textMain, activeTrackColor = accentColor)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.pdfWordsStick, fontSize = 10.sp, color = textMuted)
                            Text(strings.pdfWordsSplit, fontSize = 10.sp, color = textMuted)
                        }
                        if (abs(sliderTol - infoBook.pdfSpacingTolerance) > 0.005f) {
                            Button(
                                onClick = {
                                    isReparsing = true
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            BookManager.reparsePdfBook(context, infoBook.id, sliderTol)
                                        }
                                        isReparsing = false
                                        if (ok) {
                                            onBooksUpdated()
                                            Toast.makeText(context, strings.pdfReparsedToast, Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, strings.pdfReimportRequiredToast, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                enabled = !isReparsing,
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                            ) {
                                Text(if (isReparsing) strings.pdfReparsing else strings.pdfApplyReparse, fontSize = 12.sp)
                            }
                        }
                    }
                    if (!infoBook.isAudioOnly) {
                        OutlinedButton(
                            onClick = {
                                val targetId = infoBook.id
                                inspectedBookId = null
                                audioConfigBookId = targetId
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Headphones,
                                contentDescription = null,
                                tint = textMain,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (attachedCount > 0) strings.attachedAudioCount(attachedCount) else strings.attachAudio,
                                fontSize = 13.sp,
                                color = textMain
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    inspectedBookId = null
                    onOpenBook(infoBook)
                }) {
                    Text(
                        text = if (infoBook.isAudioOnly) strings.actionListen else strings.actionRead,
                        color = textMain,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedBookId = null }) {
                    Text(strings.close, color = textMuted)
                }
            }
        )
    }

    audioConfigBook?.let { targetBook ->
        AudioPlayerDialog(
            currentBook = targetBook,
            initialScopeId = targetBook.id,
            bgCard = MaterialTheme.colorScheme.surface,
            accentColor = accentColor,
            borderColor = borderColor,
            textMain = textMain,
            textMuted = textMuted,
            onDismiss = { audioConfigBookId = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookCardItem(
    book: BookItem,
    coverRefreshTick: Int = 0,
    currentIndex: Int,
    totalBooks: Int,
    activeBookId: String?,
    isEditMode: Boolean,
    isSelected: Boolean,
    isJustMoved: Boolean,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onPositioned: (Float, Float) -> Unit,
    onInspect: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isCurrent = book.id == activeBookId
    val liveTrackIdx = if (BookAudioPlayerController.activeScopeId == book.id) {
        BookAudioPlayerController.currentTrackIndex
    } else -1
    val audioState = remember(book.id, book.isAudioOnly, liveTrackIdx) {
        if (book.isAudioOnly) AudioPlaylistManager.loadState(context, book.id) else null
    }

    val progress = if (book.isAudioOnly && audioState != null && audioState.tracks.isNotEmpty()) {
        (audioState.currentIndex.toFloat() / audioState.tracks.size.toFloat()).coerceIn(0f, 1f)
    } else {
        book.progressFraction
    }
    val subtitleLabel = if (book.isAudioOnly && audioState != null) {
        val total = audioState.tracks.size
        val cur = if (total > 0) (audioState.currentIndex + 1).coerceAtMost(total) else 0
        "$cur/$total • AUDIO"
    } else {
        "${(progress * 100).roundToInt()}% • ${book.format}"
    }
    val cardBg = when {
        isSelected -> DeleteBg.copy(alpha = 0.6f)
        isJustMoved -> accentColor.copy(alpha = 0.55f)
        isCurrent -> ActiveWordBg.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .onGloballyPositioned { coords ->
                onPositioned(coords.positionInParent().y, coords.size.height.toFloat())
            }
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(
                width = if (isSelected || isJustMoved) 1.5.dp else 1.dp,
                color = when {
                    isSelected -> DeleteText.copy(alpha = 0.5f)
                    isJustMoved -> textMain.copy(alpha = 0.45f)
                    else -> borderColor
                },
                shape = RoundedCornerShape(12.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val coverFile = remember(book.id, coverRefreshTick) { BookManager.getBookCoverFile(context, book.id) }
        val coverBmp = remember(coverFile?.absolutePath, coverRefreshTick) {
            coverFile?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }
        }

        Box(
            modifier = Modifier
                .width(44.dp)
                .height(58.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accentColor.copy(alpha = 0.45f))
                .border(1.dp, borderColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .clickable(onClick = onInspect),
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
                    imageVector = if (book.isAudioOnly) Icons.Outlined.Headphones else Icons.Outlined.Book,
                    contentDescription = strings.bookInfoTitle,
                    tint = textMain,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(book.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = textMain, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = textMain,
                    trackColor = borderColor,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(subtitleLabel, fontSize = 11.sp, color = textMuted)
            }
        }
        if (isEditMode) {
            Spacer(modifier = Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(
                            enabled = currentIndex > 0,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onMoveUp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.KeyboardArrowUp,
                        contentDescription = strings.moveUpDesc,
                        tint = if (currentIndex > 0) textMain else textMuted.copy(alpha = 0.25f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(
                            enabled = currentIndex < totalBooks - 1,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onMoveDown
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.KeyboardArrowDown,
                        contentDescription = strings.moveDownDesc,
                        tint = if (currentIndex < totalBooks - 1) textMain else textMuted.copy(alpha = 0.25f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = strings.selectItemDesc,
                tint = if (isSelected) DeleteText else textMuted,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}