package com.example.paperreader.ui

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.example.paperreader.LocalAppStrings
import com.example.paperreader.data.FavoriteExporter
import com.example.paperreader.data.FavoriteWord
import com.example.paperreader.data.FavoritesManager
import com.example.paperreader.data.WordLang
import com.example.paperreader.ui.theme.DeleteBg
import com.example.paperreader.ui.theme.DeleteText

@Composable
fun FavoritesScreen(
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onSpeak: (String, WordLang) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var favorites by remember { mutableStateOf(FavoritesManager.getFavorites(context)) }
    var filterLang by remember { mutableStateOf<WordLang?>(null) }
    val filtered = remember(favorites, filterLang) {
        if (filterLang == null) favorites else favorites.filter { it.lang == filterLang }
    }

    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var pendingExportContent by remember { mutableStateOf("") }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(pendingExportContent.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, strings.fileSavedToast, Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, strings.fileSaveErrorToast, Toast.LENGTH_SHORT).show()
            }
            pendingExportContent = ""
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.favoritesTitle, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = textMain)
            if (favorites.isNotEmpty()) {
                FilledTonalButton(
                    onClick = { showExportDialog = true },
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
        Row(modifier = Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = filterLang == null, onClick = { filterLang = null }, label = { Text(strings.filterAll(favorites.size)) })
            FilterChip(selected = filterLang == WordLang.EN, onClick = { filterLang = WordLang.EN }, label = { Text("English") })
            FilterChip(selected = filterLang == WordLang.ZH, onClick = { filterLang = WordLang.ZH }, label = { Text("中文") })
        }
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.favoritesEmpty, color = textMuted, fontSize = 14.sp)
            }
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(if (isLandscape) 2 else 1),
                verticalItemSpacing = 10.dp,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.word }) { fav ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(fav.word, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textMain)
                                if (fav.transcription.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(fav.transcription, fontSize = 13.sp, color = textMuted)
                                }
                            }
                            Text(fav.russianTranslation, fontSize = 14.sp, color = textMain, modifier = Modifier.padding(top = 2.dp))
                            if (fav.nativeDefinition.isNotBlank()) {
                                Text(fav.nativeDefinition, fontSize = 12.sp, color = textMuted, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
                            }
                            if (fav.bookTitle.isNotBlank()) {
                                Text(fav.bookTitle, fontSize = 10.sp, color = textMuted.copy(alpha = 0.75f), maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                            }
                        }
                        IconButton(onClick = { onSpeak(fav.word, fav.lang) }) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = strings.speakDesc, tint = textMain, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(DeleteBg)
                                .clickable {
                                    FavoritesManager.remove(context, fav.word)
                                    favorites = FavoritesManager.getFavorites(context)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = strings.delete, tint = DeleteText, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        FavoriteExportDialog(
            favorites = favorites,
            accentColor = accentColor,
            borderColor = borderColor,
            textMain = textMain,
            textMuted = textMuted,
            onDismiss = { showExportDialog = false },
            onSaveToFile = { list, format ->
                val (content, name) = when (format) {
                    "ANKI" -> FavoriteExporter.formatAsAnki(list) to "anki_cards.txt"
                    "CSV" -> FavoriteExporter.formatAsCsv(list) to "favorites.csv"
                    else -> FavoriteExporter.formatAsTxt(list) to "favorites.txt"
                }
                pendingExportContent = content
                showExportDialog = false
                saveFileLauncher.launch(name)
            },
            onShareText = { list, format ->
                val content = when (format) {
                    "ANKI" -> FavoriteExporter.formatAsAnki(list)
                    "CSV" -> FavoriteExporter.formatAsCsv(list)
                    else -> FavoriteExporter.formatAsTxt(list)
                }
                showExportDialog = false
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, content)
                }
                context.startActivity(Intent.createChooser(sendIntent, strings.shareWordsChooser))
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteExportDialog(
    favorites: List<FavoriteWord>,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onDismiss: () -> Unit,
    onSaveToFile: (List<FavoriteWord>, String) -> Unit,
    onShareText: (List<FavoriteWord>, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Уровень 1: Источник (ALL / BOOK / LANG)
    var sourceMode by remember { mutableStateOf("ALL") }
    var selectedLang by remember { mutableStateOf(WordLang.EN) }
    val uniqueBooks = remember(favorites) { favorites.mapNotNull { it.bookTitle.takeIf { t -> t.isNotBlank() } }.distinct() }
    var selectedBook by remember { mutableStateOf(uniqueBooks.firstOrNull().orEmpty()) }

    // Уровень 2: Период (0 = всё время, 1 = 24ч, 7 = 7дн, 30 = 30дн)
    var periodDays by remember { mutableIntStateOf(0) }

    // Промежуточный отфильтрованный список (Источник + Период)
    val baseFiltered = remember(favorites, sourceMode, selectedLang, selectedBook, periodDays) {
        val bySource = when (sourceMode) {
            "LANG" -> favorites.filter { it.lang == selectedLang }
            "BOOK" -> favorites.filter { it.bookTitle == selectedBook }
            else -> favorites
        }
        if (periodDays <= 0) bySource
        else {
            val cutoff = System.currentTimeMillis() - periodDays * 24L * 60L * 60L * 1000L
            bySource.filter { it.addedAt >= cutoff }
        }
    }

    // Уровень 3: Отбор (false = весь отфильтрованный список, true = ручной отбор внутри него)
    var isManualPick by remember { mutableStateOf(false) }
    var manualSelectedWords by remember(baseFiltered) {
        mutableStateOf(baseFiltered.map { it.word }.toSet())
    }

    val finalItems = remember(baseFiltered, isManualPick, manualSelectedWords) {
        if (!isManualPick) baseFiltered else baseFiltered.filter { it.word in manualSelectedWords }
    }

    var exportFormat by remember { mutableStateOf("ANKI") } // ANKI, CSV, TXT

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.exportWordsTitle(finalItems.size), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textMain)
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
                // Уровень 1: Источник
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

                // Уровень 2: Период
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

                // Уровень 3: Весь срез или ручной отбор из среза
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
                            onClick = { manualSelectedWords = baseFiltered.map { it.word }.toSet() },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) { Text(strings.selectAll, fontSize = 11.sp, color = textMain) }
                        TextButton(
                            onClick = { manualSelectedWords = emptySet() },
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
                            val checked = item.word in manualSelectedWords
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        manualSelectedWords = if (checked) manualSelectedWords - item.word else manualSelectedWords + item.word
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
                                Text(
                                    text = "${item.word} — ${item.russianTranslation}",
                                    fontSize = 12.sp,
                                    color = textMain,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = borderColor.copy(alpha = 0.6f))
                Text(strings.exportStepFormat, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = exportFormat == "ANKI", onClick = { exportFormat = "ANKI" }, label = { Text("Anki", fontSize = 12.sp) })
                    FilterChip(selected = exportFormat == "CSV", onClick = { exportFormat = "CSV" }, label = { Text("CSV", fontSize = 12.sp) })
                    FilterChip(selected = exportFormat == "TXT", onClick = { exportFormat = "TXT" }, label = { Text("TXT", fontSize = 12.sp) })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveToFile(finalItems, exportFormat) },
                enabled = finalItems.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(strings.saveToFile, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onShareText(finalItems, exportFormat) },
                enabled = finalItems.isNotEmpty()
            ) {
                Text(strings.shareBtn, fontSize = 13.sp, color = textMain)
            }
        }
    )
}