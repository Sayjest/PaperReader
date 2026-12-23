package com.example.paperreader.ui

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.paperreader.LocalAppStrings
import com.example.paperreader.data.BookmarkExporter
import com.example.paperreader.data.BookmarkItem
import com.example.paperreader.data.BookmarksManager
import com.example.paperreader.data.WordLang
import com.example.paperreader.ui.theme.ActiveWordBg
import com.example.paperreader.ui.theme.DeleteBg
import com.example.paperreader.ui.theme.DeleteText
import com.example.paperreader.ui.theme.TextPrimary

@Composable
fun BookmarksScreen(
    existingBookIds: Set<String>,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onNavigateToBookmark: (BookmarkItem) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var bookmarks by remember { mutableStateOf(BookmarksManager.getBookmarks(context)) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedIds.isNotEmpty()

    var filterMode by remember { mutableStateOf("ALL") }
    var selectedLang by remember { mutableStateOf<WordLang?>(null) }
    var selectedBookTitle by remember { mutableStateOf<String?>(null) }

    val uniqueBookTitles = remember(bookmarks) {
        bookmarks.map { it.bookTitle }.distinct()
    }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var presetManualIds by remember { mutableStateOf<Set<String>?>(null) }
    var pendingExportContent by remember { mutableStateOf("") }

    val saveExportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(pendingExportContent.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, strings.bookmarksSavedToast, Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, strings.fileSaveErrorToast, Toast.LENGTH_SHORT).show()
            }
            pendingExportContent = ""
        }
    }

    val filtered = remember(bookmarks, filterMode, selectedLang, selectedBookTitle) {
        when (filterMode) {
            "LANG" -> if (selectedLang == null) bookmarks else bookmarks.filter { it.lang == selectedLang }
            "BOOK" -> if (selectedBookTitle == null) bookmarks else bookmarks.filter { it.bookTitle == selectedBookTitle }
            else -> bookmarks
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selectedIds = emptySet() }) {
                        Icon(Icons.Outlined.Close, contentDescription = strings.cancel, tint = textMain)
                    }
                    Text(strings.selectedCount(selectedIds.size), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = textMain)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(
                        onClick = {
                            presetManualIds = selectedIds
                            showExportDialog = true
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = accentColor,
                            contentColor = textMain
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = strings.exportSelectedDesc, modifier = Modifier.size(18.dp))
                    }
                    Button(
                        onClick = {
                            selectedIds.forEach { BookmarksManager.removeBookmark(context, it) }
                            bookmarks = BookmarksManager.getBookmarks(context)
                            selectedIds = emptySet()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeleteBg, contentColor = DeleteText),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.delete)
                    }
                }
            } else {
                Text(strings.bookmarksTitle, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = textMain)
                if (bookmarks.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = {
                            presetManualIds = null
                            showExportDialog = true
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = accentColor,
                            contentColor = textMain
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Outlined.IosShare, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportBtn, fontSize = 13.sp)
                    }
                }
            }
        }
        Text(
            text = if (isSelectionMode) strings.bookmarksHintEdit else strings.bookmarksHintNormal,
            fontSize = 12.sp,
            color = textMuted,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )

        Row(modifier = Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filterMode == "ALL",
                onClick = { filterMode = "ALL"; selectedLang = null; selectedBookTitle = null },
                label = { Text(strings.filterAll(bookmarks.size)) }
            )
            FilterChip(
                selected = filterMode == "LANG",
                onClick = { filterMode = "LANG"; selectedLang = WordLang.EN },
                label = { Text(strings.filterByLang) }
            )
            FilterChip(
                selected = filterMode == "BOOK",
                onClick = { filterMode = "BOOK"; selectedBookTitle = uniqueBookTitles.firstOrNull() },
                label = { Text(strings.filterByBook) }
            )
        }

        if (filterMode == "LANG") {
            Row(modifier = Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedLang == WordLang.EN, onClick = { selectedLang = WordLang.EN }, label = { Text("English") })
                FilterChip(selected = selectedLang == WordLang.ZH, onClick = { selectedLang = WordLang.ZH }, label = { Text("中文") })
            }
        }

        if (filterMode == "BOOK" && uniqueBookTitles.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uniqueBookTitles.forEach { title ->
                    FilterChip(
                        selected = selectedBookTitle == title,
                        onClick = { selectedBookTitle = title },
                        label = { Text(title, maxLines = 1) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = strings.bookmarksEmpty,
                    color = textMuted,
                    fontSize = 14.sp
                )
            }
        } else {
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(if (isLandscape) 2 else 1),
                verticalItemSpacing = 10.dp,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { item ->
                    val isBookAlive = item.bookId in existingBookIds
                    val isSelected = item.id in selectedIds
                    val cardTextColor = if (isBookAlive) textMain else textMuted
                    val cardBg = when {
                        isSelected -> DeleteBg.copy(alpha = 0.6f)
                        isBookAlive -> Color.Transparent
                        else -> textMuted.copy(alpha = 0.08f)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardBg)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) DeleteText.copy(alpha = 0.5f) else borderColor,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    } else if (isBookAlive) {
                                        onNavigateToBookmark(item)
                                    }
                                },
                                onLongClick = {
                                    selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                }
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isBookAlive) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    tint = if (isBookAlive) textMain else textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBookAlive) item.bookTitle else strings.deletedBookTag(item.bookTitle),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textMuted
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            val annotatedQuote = buildAnnotatedString {
                                val s = item.fullSentence
                                val start = item.highlightStart.coerceIn(0, s.length)
                                val end = item.highlightEnd.coerceIn(start, s.length)
                                append(s.substring(0, start))
                                withStyle(
                                    SpanStyle(
                                        background = if (isBookAlive) ActiveWordBg else textMuted.copy(alpha = 0.25f),
                                        color = if (isBookAlive) TextPrimary else textMuted,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                ) {
                                    append(s.substring(start, end))
                                }
                                append(s.substring(end))
                            }
                            Text(
                                text = annotatedQuote,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                                color = cardTextColor
                            )
                        }

                        if (isSelectionMode) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Icon(
                                imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = strings.selectItemDesc,
                                tint = if (isSelected) DeleteText else textMuted,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        BookmarkExportDialog(
            bookmarks = bookmarks,
            initialManualIds = presetManualIds,
            accentColor = accentColor,
            borderColor = borderColor,
            textMain = textMain,
            textMuted = textMuted,
            onDismiss = {
                showExportDialog = false
                presetManualIds = null
            },
            onSaveToFile = { itemsToExport, format ->
                val (content, fileName) = when (format) {
                    "MD" -> BookmarkExporter.formatAsMarkdown(itemsToExport) to "bookmarks.md"
                    "CSV" -> BookmarkExporter.formatAsCsv(itemsToExport) to "bookmarks.csv"
                    else -> BookmarkExporter.formatAsTxt(itemsToExport) to "bookmarks.txt"
                }
                pendingExportContent = content
                showExportDialog = false
                presetManualIds = null
                saveExportFileLauncher.launch(fileName)
            },
            onShareText = { itemsToExport, format ->
                val content = when (format) {
                    "MD" -> BookmarkExporter.formatAsMarkdown(itemsToExport)
                    "CSV" -> BookmarkExporter.formatAsCsv(itemsToExport)
                    else -> BookmarkExporter.formatAsTxt(itemsToExport)
                }
                showExportDialog = false
                presetManualIds = null
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, content)
                }
                context.startActivity(Intent.createChooser(sendIntent, strings.shareBookmarksChooser))
            }
        )
    }
}

@Composable
private fun BookmarkExportDialog(
    bookmarks: List<BookmarkItem>,
    initialManualIds: Set<String>?,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onDismiss: () -> Unit,
    onSaveToFile: (List<BookmarkItem>, String) -> Unit,
    onShareText: (List<BookmarkItem>, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var sourceMode by remember { mutableStateOf("ALL") }
    var selectedLang by remember { mutableStateOf(WordLang.EN) }
    val uniqueBooks = remember(bookmarks) { bookmarks.map { it.bookTitle }.distinct() }
    var selectedBook by remember { mutableStateOf(uniqueBooks.firstOrNull().orEmpty()) }
    var periodDays by remember { mutableIntStateOf(0) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val baseFiltered = remember(bookmarks, sourceMode, selectedLang, selectedBook, periodDays) {
        val bySource = when (sourceMode) {
            "LANG" -> bookmarks.filter { it.lang == selectedLang }
            "BOOK" -> bookmarks.filter { it.bookTitle == selectedBook }
            else -> bookmarks
        }
        if (periodDays <= 0) bySource
        else {
            val cutoff = System.currentTimeMillis() - periodDays * 24L * 60L * 60L * 1000L
            bySource.filter { it.createdAt >= cutoff }
        }
    }

    var isManualPick by remember { mutableStateOf(initialManualIds != null) }
    var manualSelectedIds by remember(baseFiltered) {
        mutableStateOf(initialManualIds ?: baseFiltered.map { it.id }.toSet())
    }

    val itemsToExport = remember(baseFiltered, isManualPick, manualSelectedIds) {
        if (!isManualPick) baseFiltered else baseFiltered.filter { it.id in manualSelectedIds }
    }

    var exportFormat by remember { mutableStateOf("TXT") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.exportBookmarksTitle(itemsToExport.size), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textMain)
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = textMuted, modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(strings.exportStepSource, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = sourceMode == "ALL", onClick = { sourceMode = "ALL" }, label = { Text(strings.sourceAllChip, fontSize = 12.sp) })
                    if (uniqueBooks.isNotEmpty()) {
                        FilterChip(selected = sourceMode == "BOOK", onClick = { sourceMode = "BOOK" }, label = { Text(strings.filterByBook, fontSize = 12.sp) })
                    }
                    FilterChip(selected = sourceMode == "LANG", onClick = { sourceMode = "LANG" }, label = { Text(strings.filterByLang, fontSize = 12.sp) })
                }

                if (sourceMode == "LANG") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedLang == WordLang.EN, onClick = { selectedLang = WordLang.EN }, label = { Text("English", fontSize = 12.sp) })
                        FilterChip(selected = selectedLang == WordLang.ZH, onClick = { selectedLang = WordLang.ZH }, label = { Text("中文", fontSize = 12.sp) })
                        FilterChip(selected = selectedLang == WordLang.RU, onClick = { selectedLang = WordLang.RU }, label = { Text("Русский", fontSize = 12.sp) })
                    }
                } else if (sourceMode == "BOOK" && uniqueBooks.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uniqueBooks.forEach { title ->
                            FilterChip(
                                selected = selectedBook == title,
                                onClick = { selectedBook = title },
                                label = { Text(title, maxLines = 1, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                Text(strings.exportStepPeriod, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textMuted)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = periodDays == 0, onClick = { periodDays = 0 }, label = { Text(strings.periodAllTime, fontSize = 12.sp) })
                    FilterChip(selected = periodDays == 1, onClick = { periodDays = 1 }, label = { Text(strings.period24h, fontSize = 12.sp) })
                    FilterChip(selected = periodDays == 7, onClick = { periodDays = 7 }, label = { Text(strings.period7d, fontSize = 12.sp) })
                    FilterChip(selected = periodDays == 30, onClick = { periodDays = 30 }, label = { Text(strings.period30d, fontSize = 12.sp) })
                }

                Text(strings.exportStepSelect(baseFiltered.size), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !isManualPick,
                        onClick = { isManualPick = false },
                        label = { Text(strings.selectWholeList(baseFiltered.size), fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = isManualPick,
                        onClick = { isManualPick = true },
                        enabled = baseFiltered.isNotEmpty(),
                        label = { Text(strings.selectManually, fontSize = 12.sp) }
                    )
                }

                if (isManualPick && baseFiltered.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(
                            onClick = { manualSelectedIds = baseFiltered.map { it.id }.toSet() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) { Text(strings.selectAll, fontSize = 11.sp, color = textMain) }
                        TextButton(
                            onClick = { manualSelectedIds = emptySet() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) { Text(strings.deselectAll, fontSize = 11.sp, color = textMuted) }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = if (isLandscape) 95.dp else 150.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                            .padding(4.dp)
                    ) {
                        items(baseFiltered.size) { idx ->
                            val item = baseFiltered[idx]
                            val checked = item.id in manualSelectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        manualSelectedIds = if (checked) manualSelectedIds - item.id else manualSelectedIds + item.id
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (checked) textMain else textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.fullSentence, fontSize = 12.sp, color = textMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.bookTitle, fontSize = 10.sp, color = textMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = borderColor.copy(alpha = 0.6f))
                Text(strings.exportStepFormat, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = exportFormat == "TXT", onClick = { exportFormat = "TXT" }, label = { Text("TXT", fontSize = 12.sp) })
                    FilterChip(selected = exportFormat == "MD", onClick = { exportFormat = "MD" }, label = { Text("Markdown", fontSize = 12.sp) })
                    FilterChip(selected = exportFormat == "CSV", onClick = { exportFormat = "CSV" }, label = { Text("CSV (Excel)", fontSize = 12.sp) })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveToFile(itemsToExport, exportFormat) },
                enabled = itemsToExport.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(strings.saveToFile, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onShareText(itemsToExport, exportFormat) },
                enabled = itemsToExport.isNotEmpty()
            ) {
                Text(strings.shareBtn, fontSize = 13.sp, color = textMain)
            }
        }
    )
}

