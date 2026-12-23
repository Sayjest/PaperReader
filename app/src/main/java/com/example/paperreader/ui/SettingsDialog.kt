package com.example.paperreader.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.paperreader.LocalAppStrings
import com.example.paperreader.ReaderSettings
import com.example.paperreader.SettingsManager
import com.example.paperreader.audio.AudioPlayerDialog
import com.example.paperreader.audio.AudioPlaylistManager
import com.example.paperreader.audio.BookTtsAutoReader
import com.example.paperreader.data.BackupManager
import com.example.paperreader.data.DictionaryEngine
import com.example.paperreader.data.OfflineAiTranslator
import com.example.paperreader.data.WordLang
import com.example.paperreader.ui.theme.CardBg
import com.example.paperreader.ui.theme.CreamBg
import com.example.paperreader.ui.theme.DeleteText
import com.example.paperreader.ui.theme.FavoriteBg
import com.example.paperreader.ui.theme.FavoriteText
import com.example.paperreader.ui.theme.MintBg
import com.example.paperreader.ui.theme.ParchmentBg
import com.example.paperreader.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    settings: ReaderSettings,
    bgCard: Color,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onUpdate: (ReaderSettings) -> Unit,
    onDismiss: () -> Unit,
    onOpenOnboarding: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { DictionaryEngine.getDb(context) }

    var prebuiltCount by remember { mutableIntStateOf(db.getPrebuiltWordCount()) }
    var userCount by remember { mutableIntStateOf(db.getUserWordCount()) }
    var showReimportBanner by remember { mutableStateOf(db.shouldSuggestReimport()) }
    var isImportingDict by remember { mutableStateOf(false) }

    var aiSizeMb by remember { mutableLongStateOf(OfflineAiTranslator.getModelSizeMb(context)) }
    var isImportingAi by remember { mutableStateOf(false) }

    var showGlobalAudioDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    var showVoicePickerDialog by rememberSaveable { mutableStateOf(false) }
    var showOnlineConsentDialog by rememberSaveable { mutableStateOf(false) }

    var hasCustomBgFile by remember {
        mutableStateOf(File(context.filesDir, "custom_reader_bg.jpg").exists())
    }
    val strings = LocalAppStrings.current

    // 0 = Экран, 1 = Чтение, 2 = Озвучка, 3 = Словари, 4 = Переводчики и ИИ
    var expandedSection by rememberSaveable { mutableIntStateOf(0) }

    val dictPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isImportingDict = true
            scope.launch {
                val added = withContext(Dispatchers.IO) { db.importFromUri(context, uri) }
                prebuiltCount = db.getPrebuiltWordCount()
                userCount = db.getUserWordCount()
                showReimportBanner = false
                isImportingDict = false
                Toast.makeText(context, strings.wordsLoadedToast(added), Toast.LENGTH_LONG).show()
            }
        }
    }

    val aiModelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isImportingAi = true
            scope.launch {
                val ok = OfflineAiTranslator.importModelFromUri(context, uri)
                aiSizeMb = OfflineAiTranslator.getModelSizeMb(context)
                isImportingAi = false
                if (ok) {
                    onUpdate(settings.copy(useHeavyAiTranslator = true))
                    Toast.makeText(
                        context,
                        strings.aiModelImportedToast(aiSizeMb),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(context, strings.aiModelImportErrorToast, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        val json = BackupManager.createBackupJson(context)
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                Toast.makeText(
                    context,
                    if (ok) strings.backupSavedToast else strings.backupSaveErrorToast,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val stats = withContext(Dispatchers.IO) {
                    try {
                        val json = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                        BackupManager.restoreFromBackupJson(context, json)
                    } catch (_: Exception) {
                        null
                    }
                }
                if (stats != null) {
                    onUpdate(SettingsManager.load(context))
                    Toast.makeText(
                        context,
                        strings.backupRestoredToast(stats.wordsAdded, stats.bookmarksAdded, stats.booksMatched, stats.booksQueuedForFuture),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(context, strings.backupInvalidToast, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val bgImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    try {
                        val target = File(context.filesDir, "custom_reader_bg.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                        target.exists() && target.length() > 0L
                    } catch (_: Exception) {
                        false
                    }
                }
                if (saved) {
                    hasCustomBgFile = true
                    onUpdate(settings.copy(bgThemeId = "CUSTOM", customBgVersion = settings.customBgVersion + 1))
                } else {
                    Toast.makeText(context, strings.bgImageErrorToast, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val dialogHeight = (screenHeightDp * 0.82f).dp.coerceAtMost(520.dp)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(dialogHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(bgCard)
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.settingsTitle, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = textMain)
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = textMuted, modifier = Modifier.size(18.dp))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.uiLanguageLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textMain)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = settings.uiLanguage == "RU",
                            onClick = { onUpdate(settings.copy(uiLanguage = "RU")) },
                            label = { Text("Русский", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = settings.uiLanguage == "EN",
                            onClick = { onUpdate(settings.copy(uiLanguage = "EN")) },
                            label = { Text("English", fontSize = 12.sp) }
                        )
                    }
                }

                // СЕКЦИЯ 1: Экран и шрифт
                SettingsAccordionSection(
                    title = strings.secScreenTitle,
                    subtitle = strings.secScreenSubtitle(settings.fontSize.roundToInt(), settings.useSerif),
                    icon = Icons.Outlined.FormatSize,
                    isExpanded = expandedSection == 0,
                    accentColor = accentColor,
                    borderColor = borderColor,
                    textMain = textMain,
                    textMuted = textMuted,
                    onToggle = { expandedSection = if (expandedSection == 0) -1 else 0 }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.BrightnessLow, null, tint = textMuted, modifier = Modifier.size(20.dp))
                        Slider(
                            value = settings.brightness,
                            onValueChange = { onUpdate(settings.copy(brightness = it)) },
                            valueRange = 0.05f..1f,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(thumbColor = textMain, activeTrackColor = accentColor)
                        )
                        Icon(Icons.Outlined.BrightnessHigh, null, tint = textMuted, modifier = Modifier.size(20.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("A", fontSize = 14.sp, color = textMuted)
                        Slider(
                            value = settings.fontSize,
                            onValueChange = { onUpdate(settings.copy(fontSize = it)) },
                            valueRange = 14f..30f,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(thumbColor = textMain, activeTrackColor = accentColor)
                        )
                        Text("A", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = textMain)
                    }

                    SettingSwitchRow(strings.switchSerif, settings.useSerif, textMain, accentColor) {
                        onUpdate(settings.copy(useSerif = it))
                    }

                    HorizontalDivider(color = borderColor.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.pageBgLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = textMain)
                        if (settings.isDarkMode) {
                            Text(strings.dayModeOnly, fontSize = 11.sp, color = textMuted)
                        }
                    }

                    val bgOptions = listOf(
                        Triple("PAPER", strings.bgPaper, CardBg),
                        Triple("PARCHMENT", strings.bgParchment, ParchmentBg),
                        Triple("CREAM", strings.bgCream, CreamBg),
                        Triple("MINT", strings.bgMint, MintBg),
                        Triple("CUSTOM", strings.bgCustom, accentColor)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        bgOptions.forEach { (id, label, swatchColor) ->
                            val isSelected = !settings.isDarkMode && settings.bgThemeId == id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        enabled = !settings.isDarkMode,
                                        onClick = {
                                            if (id == "CUSTOM") {
                                                if (hasCustomBgFile) {
                                                    onUpdate(settings.copy(bgThemeId = "CUSTOM"))
                                                } else {
                                                    bgImagePicker.launch(arrayOf("image/*"))
                                                }
                                            } else {
                                                onUpdate(settings.copy(bgThemeId = id))
                                            }
                                        },
                                        onLongClick = {
                                            if (id == "CUSTOM") {
                                                bgImagePicker.launch(arrayOf("image/*"))
                                            }
                                        }
                                    )
                                    .padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (settings.isDarkMode) swatchColor.copy(alpha = 0.35f) else swatchColor)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) textMain else borderColor,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (id == "CUSTOM") {
                                        Icon(
                                            imageVector = Icons.Outlined.Wallpaper,
                                            contentDescription = strings.customBgDesc,
                                            tint = if (settings.isDarkMode) textMuted else textMain,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = TextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (settings.isDarkMode) textMuted.copy(alpha = 0.5f) else textMain
                                )
                            }
                        }
                    }

                    if (!settings.isDarkMode && hasCustomBgFile) {
                        Text(
                            text = strings.bgCustomHint,
                            fontSize = 10.sp,
                            color = textMuted,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    // Настройки контраста и цвета букв для режима «Хамелеон»
                    if (!settings.isDarkMode && settings.bgThemeId == "CUSTOM") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(strings.bgVeilLabel, fontSize = 12.sp, color = textMuted, modifier = Modifier.width(42.dp))
                            Slider(
                                value = settings.customBgOverlayAlpha,
                                onValueChange = { onUpdate(settings.copy(customBgOverlayAlpha = it)) },
                                valueRange = 0.40f..0.92f,
                                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                                colors = SliderDefaults.colors(thumbColor = textMain, activeTrackColor = accentColor)
                            )
                            Text("${(settings.customBgOverlayAlpha * 100).roundToInt()}%", fontSize = 11.sp, color = textMuted)
                        }
                        SettingSwitchRow(strings.switchLightTextOnPhoto, settings.customBgLightText, textMain, accentColor) {
                            onUpdate(settings.copy(customBgLightText = it))
                        }
                    }
                }

                // СЕКЦИЯ 2: Чтение и управление
                SettingsAccordionSection(
                    title = strings.secReadingTitle,
                    subtitle = strings.secReadingSubtitle(settings.dragSelectionMode),
                    icon = Icons.Outlined.TouchApp,
                    isExpanded = expandedSection == 1,
                    accentColor = accentColor,
                    borderColor = borderColor,
                    textMain = textMain,
                    textMuted = textMuted,
                    onToggle = { expandedSection = if (expandedSection == 1) -1 else 1 }
                ) {
                    SettingSwitchRow(strings.switchVolumeTurn, settings.volumeButtonsTurnPages, textMain, accentColor) {
                        onUpdate(settings.copy(volumeButtonsTurnPages = it))
                    }
                    SettingSwitchRow(strings.switchScrollMode, settings.isScrollMode, textMain, accentColor) {
                        onUpdate(settings.copy(isScrollMode = it))
                    }
                    SettingSwitchRow(strings.switchDragSelection, settings.dragSelectionMode, textMain, accentColor) {
                        onUpdate(settings.copy(dragSelectionMode = it))
                    }
                    SettingSwitchRow(strings.switchTranslateOnTap, settings.translateOnTap, textMain, accentColor) {
                        onUpdate(settings.copy(translateOnTap = it))
                    }
                    SettingSwitchRow(strings.switchAutoHideTrans, settings.autoHideTranslation, textMain, accentColor) {
                        onUpdate(settings.copy(autoHideTranslation = it))
                    }
                    SettingSwitchRow(strings.switchOpenLastBook, settings.openLastBookOnStart, textMain, accentColor) {
                        onUpdate(settings.copy(openLastBookOnStart = it))
                    }
                }

                // СЕКЦИЯ 3: Озвучка и транскрипция
                SettingsAccordionSection(
                    title = strings.secAudioTitle,
                    subtitle = strings.secAudioSubtitle(settings.ttsEnabled),
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    isExpanded = expandedSection == 2,
                    accentColor = accentColor,
                    borderColor = borderColor,
                    textMain = textMain,
                    textMuted = textMuted,
                    onToggle = { expandedSection = if (expandedSection == 2) -1 else 2 }
                ) {
                    SettingSwitchRow(strings.switchTtsEnabled, settings.ttsEnabled, textMain, accentColor) {
                        onUpdate(settings.copy(ttsEnabled = it))
                    }
                    SettingSwitchRow(strings.switchShowTranscription, settings.showTranscription, textMain, accentColor) {
                        onUpdate(settings.copy(showTranscription = it))
                    }
                    OutlinedButton(
                        onClick = { showGlobalAudioDialog = true },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.Headphones, contentDescription = null, tint = textMain, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnGlobalAudio, fontSize = 13.sp, color = textMain)
                    }
                    OutlinedButton(
                        onClick = {
                            BookTtsAutoReader.init(context)
                            showVoicePickerDialog = true
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, tint = textMain, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.btnTtsVoices, fontSize = 13.sp, color = textMain)
                    }
                    if (showGlobalAudioDialog) {
                        AudioPlayerDialog(
                            currentBook = null,
                            initialScopeId = AudioPlaylistManager.GLOBAL_SCOPE_ID,
                            bgCard = bgCard,
                            accentColor = accentColor,
                            borderColor = borderColor,
                            textMain = textMain,
                            textMuted = textMuted,
                            onDismiss = { showGlobalAudioDialog = false }
                        )
                    }
                    SettingSwitchRow(strings.switchKeepAudioAcrossBooks, settings.keepBookAudioAcrossBooks, textMain, accentColor) {
                        onUpdate(settings.copy(keepBookAudioAcrossBooks = it))
                    }
                }

                // СЕКЦИЯ 4: Словари и Избранное
                SettingsAccordionSection(
                    title = strings.secDictTitle,
                    subtitle = strings.secDictSubtitle(prebuiltCount, userCount),
                    icon = Icons.Outlined.Book,
                    isExpanded = expandedSection == 3,
                    accentColor = accentColor,
                    borderColor = borderColor,
                    textMain = textMain,
                    textMuted = textMuted,
                    onToggle = { expandedSection = if (expandedSection == 3) -1 else 3 }
                ) {
                    Text(
                        text = strings.dictFormatHint,
                        fontSize = 11.sp,
                        color = textMuted,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    if (showReimportBanner) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(FavoriteBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.dictReimportBanner,
                                fontSize = 11.sp,
                                color = FavoriteText,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            TextButton(
                                onClick = {
                                    db.dismissReimportNotice()
                                    showReimportBanner = false
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text(strings.ok, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FavoriteText)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { dictPicker.launch(arrayOf("*/*")) },
                            enabled = !isImportingDict,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(if (isImportingDict) strings.importingBtn else strings.btnAddDict, fontSize = 12.sp)
                        }
                        if (userCount > 0) {
                            OutlinedButton(
                                onClick = {
                                    db.clearAll()
                                    userCount = 0
                                    showReimportBanner = false
                                    Toast.makeText(context, strings.userDictClearedToast, Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DeleteText)
                            ) {
                                Text(strings.btnClear, fontSize = 12.sp, color = DeleteText)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingSwitchRow(strings.switchAutoTransDict, settings.autoTranslateDictToRu, textMain, accentColor) {
                        onUpdate(settings.copy(autoTranslateDictToRu = it))
                    }
                    SettingSwitchRow(strings.switchAutoAddWords, settings.autoAddWords, textMain, accentColor) {
                        onUpdate(settings.copy(autoAddWords = it))
                    }
                    HorizontalDivider(color = borderColor.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        text = strings.backupSectionTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textMain
                    )
                    Text(
                        text = strings.backupSectionDesc,
                        fontSize = 11.sp,
                        color = textMuted,
                        modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                exportBackupLauncher.launch("paper_reader_backup_$dateTag.json")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(strings.btnSaveBackup, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.DownloadForOffline, contentDescription = null, tint = textMain, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(strings.btnRestoreBackup, fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
                // СЕКЦИЯ 5: Переводчики и ИИ (Offline / Online)
                SettingsAccordionSection(
                    title = strings.secAiTitle,
                    subtitle = strings.secAiSubtitle(settings.useOnlineTranslator, aiSizeMb, settings.useGoogleMlKit),
                    icon = Icons.Outlined.Translate,
                    isExpanded = expandedSection == 4,
                    accentColor = accentColor,
                    borderColor = borderColor,
                    textMain = textMain,
                    textMuted = textMuted,
                    onToggle = { expandedSection = if (expandedSection == 4) -1 else 4 }
                ) {
                    SettingSwitchRow(strings.switchMlKit, settings.useGoogleMlKit, textMain, accentColor) { wantEnable ->
                        if (wantEnable) {
                            if (DictionaryEngine.isGoogleMlKitSupported(context)) {
                                onUpdate(settings.copy(useGoogleMlKit = true))
                            } else {
                                Toast.makeText(context, strings.gmsNotSupportedToast, Toast.LENGTH_LONG).show()
                            }
                        } else {
                            onUpdate(settings.copy(useGoogleMlKit = false))
                        }
                    }
                    SettingSwitchRow(strings.switchOnlinePhrase, settings.useOnlineTranslator, textMain, accentColor) { wantEnable ->
                        if (wantEnable && !settings.onlineConsentGiven) {
                            showOnlineConsentDialog = true
                        } else {
                            onUpdate(settings.copy(useOnlineTranslator = wantEnable))
                        }
                    }
                    SettingSwitchRow(strings.switchLiteraryStyle, settings.literaryTranslationStyle, textMain, accentColor) {
                        onUpdate(settings.copy(literaryTranslationStyle = it))
                    }
                    val timeoutSteps = listOf(1 to "1", 3 to "3", 10 to "10", 0 to "∞")
                    val currentIdx = timeoutSteps.indexOfFirst { it.first == settings.aiIdleTimeoutMinutes }.coerceAtLeast(0)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.aiIdleTimeoutLabel, fontSize = 13.sp, color = textMain)
                        Text(
                            text = if (settings.aiIdleTimeoutMinutes == 0) strings.neverLabel else strings.minutesShort(settings.aiIdleTimeoutMinutes),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textMuted
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(strings.minUnit, fontSize = 12.sp, color = textMuted, modifier = Modifier.padding(end = 12.dp, top = 2.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp)
                                    .pointerInput(timeoutSteps) {
                                        detectTapGestures { offset ->
                                            val padPx = 12.dp.toPx()
                                            val usableWidth = (size.width - padPx * 2).coerceAtLeast(1f)
                                            val stepWidth = usableWidth / (timeoutSteps.size - 1)
                                            val clickedIdx = ((offset.x - padPx) / stepWidth)
                                                .roundToInt()
                                                .coerceIn(0, timeoutSteps.lastIndex)
                                            onUpdate(settings.copy(aiIdleTimeoutMinutes = timeoutSteps[clickedIdx].first))
                                        }
                                    }
                            ) {
                                val startX = 12.dp.toPx()
                                val endX = size.width - startX
                                val centerY = size.height / 2f
                                val stepX = (endX - startX) / (timeoutSteps.size - 1)
                                val activeEndX = startX + stepX * currentIdx
                                drawLine(
                                    color = borderColor,
                                    start = Offset(startX, centerY),
                                    end = Offset(endX, centerY),
                                    strokeWidth = 2.dp.toPx()
                                )
                                if (currentIdx > 0) {
                                    drawLine(
                                        color = textMain,
                                        start = Offset(startX, centerY),
                                        end = Offset(activeEndX, centerY),
                                        strokeWidth = 2.5.dp.toPx()
                                    )
                                }
                                timeoutSteps.forEachIndexed { idx, _ ->
                                    val cx = startX + stepX * idx
                                    val isSelected = idx == currentIdx
                                    val radius = if (isSelected) 8.dp.toPx() else 5.dp.toPx()
                                    drawCircle(
                                        color = if (isSelected) textMain else bgCard,
                                        radius = radius,
                                        center = Offset(cx, centerY)
                                    )
                                    drawCircle(
                                        color = if (idx <= currentIdx) textMain else borderColor,
                                        radius = radius,
                                        center = Offset(cx, centerY),
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                timeoutSteps.forEachIndexed { idx, (mins, label) ->
                                    val isSelected = idx == currentIdx
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) textMain else textMuted,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .width(20.dp)
                                            .clickable { onUpdate(settings.copy(aiIdleTimeoutMinutes = mins)) }
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = borderColor, modifier = Modifier.padding(vertical = 6.dp))
                    Text(
                        text = strings.localAiTitle(aiSizeMb),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textMain
                    )
                    Text(
                        text = strings.localAiDesc,
                        fontSize = 11.sp,
                        color = textMuted,
                        modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { aiModelPicker.launch(arrayOf("*/*")) },
                            enabled = !isImportingAi,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (isImportingAi) strings.copyingBtn else strings.btnChooseModel,
                                fontSize = 12.sp,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (aiSizeMb > 0) {
                            OutlinedButton(
                                onClick = {
                                    OfflineAiTranslator.deleteModel(context)
                                    aiSizeMb = 0L
                                    onUpdate(settings.copy(useHeavyAiTranslator = false))
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DeleteText)
                            ) {
                                Text(strings.delete, fontSize = 12.sp, color = DeleteText)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onOpenOnboarding,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, contentDescription = null, tint = textMain, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.btnHelpOnboarding, fontSize = 13.sp, color = textMain)
                }
                OutlinedButton(
                    onClick = { showAboutDialog = true },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = textMain, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.btnAboutApp, fontSize = 13.sp, color = textMain)
                }

            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = textMain),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(strings.done)
            }
        }
    }
    if (showOnlineConsentDialog) {
        AlertDialog(
            onDismissRequest = { showOnlineConsentDialog = false },
            containerColor = bgCard,
            title = {
                Text(strings.onlineConsentTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textMain)
            },
            text = {
                Text(
                    text = strings.onlineConsentText,
                    fontSize = 14.sp,
                    color = textMuted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showOnlineConsentDialog = false
                    onUpdate(settings.copy(useOnlineTranslator = true, onlineConsentGiven = true))
                }) {
                    Text(strings.onlineConsentAllow, color = textMain, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOnlineConsentDialog = false }) {
                    Text(strings.onlineConsentDeny, color = textMuted)
                }
            }
        )
    }
    if (showAboutDialog) {
        val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            modifier = Modifier.widthIn(max = 520.dp),
            containerColor = bgCard,
            title = {
                Column {
                    Text(
                        text = strings.aboutAppTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMain
                    )
                    Text(
                        text = strings.aboutAppVersion,
                        fontSize = 12.sp,
                        color = textMuted
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = if (isLandscape) 180.dp else 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.aboutAppDesc,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = textMain
                    )
                    HorizontalDivider(color = borderColor)
                    Text(
                        text = strings.aboutLicensesHeader,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMain
                    )
                    Text(
                        text = strings.aboutLicensesBody,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = textMuted
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(strings.close, color = textMain, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
    if (showVoicePickerDialog) {
        TtsVoicePickerDialog(
            bgCard = bgCard,
            accentColor = accentColor,
            borderColor = borderColor,
            textMain = textMain,
            textMuted = textMuted,
            onDismiss = { showVoicePickerDialog = false }
        )
    }
}
@Composable
private fun SettingsAccordionSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isExpanded: Boolean,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .background(if (isExpanded) accentColor.copy(alpha = 0.14f) else Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = textMain, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textMain)
                if (!isExpanded && subtitle.isNotBlank()) {
                    Text(text = subtitle, fontSize = 11.sp, color = textMuted, maxLines = 1)
                }
            }
            Icon(
                imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                contentDescription = if (isExpanded) strings.collapseDesc else strings.expandDesc,
                tint = textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        if (isExpanded) {
            HorizontalDivider(color = borderColor.copy(alpha = 0.6f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                content()
            }
        }
    }
}
@Composable
fun SettingSwitchRow(label: String, checked: Boolean, textMain: Color, accentColor: Color, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, fontSize = 14.sp, color = textMain, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = textMain, checkedTrackColor = accentColor))
    }
}
fun extractTopImageTint(
    context: Context,
    veilAlpha: Float,
    isLightText: Boolean
): Color? {
    val file = File(context.filesDir, "custom_reader_bg.jpg")
    if (!file.exists()) return null
    return try {
        val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
        val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val topRows = (bmp.height * 0.15f).toInt().coerceIn(1, bmp.height)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        for (y in 0 until topRows) {
            for (x in 0 until bmp.width) {
                val px = bmp.getPixel(x, y)
                rSum += android.graphics.Color.red(px)
                gSum += android.graphics.Color.green(px)
                bSum += android.graphics.Color.blue(px)
                count++
            }
        }
        bmp.recycle()
        if (count == 0L) return null

        val avgR = (rSum / count).toFloat()
        val avgG = (gSum / count).toFloat()
        val avgB = (bSum / count).toFloat()

        // Смешиваем средний цвет верха картинки с цветом вуали (чёрной или белой)
        val veilTarget = if (isLightText) 0f else 255f
        val finalR = (avgR * (1f - veilAlpha) + veilTarget * veilAlpha).toInt().coerceIn(0, 255)
        val finalG = (avgG * (1f - veilAlpha) + veilTarget * veilAlpha).toInt().coerceIn(0, 255)
        val finalB = (avgB * (1f - veilAlpha) + veilTarget * veilAlpha).toInt().coerceIn(0, 255)
        Color(finalR, finalG, finalB)
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun TtsVoicePickerDialog(
    bgCard: Color,
    accentColor: Color,
    borderColor: Color,
    textMain: Color,
    textMuted: Color,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isLandscape = LocalConfiguration.current.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
    val langs = listOf(
        WordLang.EN to "English",
        WordLang.ZH to "中文",
        WordLang.RU to "Русский",
        WordLang.DE to "Deutsch",
        WordLang.JA to "日本語"
    )
    var selectedLang by remember { mutableStateOf(WordLang.EN) }
    var voicesList by remember(selectedLang) {
        mutableStateOf(BookTtsAutoReader.getAvailableVoicesForLang(selectedLang))
    }
    var selectedVoiceName by remember(selectedLang) {
        mutableStateOf(BookTtsAutoReader.getSelectedVoiceName(context, selectedLang))
    }

    DisposableEffect(Unit) {
        onDispose {
            BookTtsAutoReader.stopPreview()
        }
    }

    LaunchedEffect(selectedLang) {
        BookTtsAutoReader.init(context)
        delay(250L)
        voicesList = BookTtsAutoReader.getAvailableVoicesForLang(selectedLang)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = bgCard,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.voicesDialogTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textMain)
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = strings.close, tint = textMuted, modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    langs.forEach { (lang, label) ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = { selectedLang = lang },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                if (voicesList.isEmpty()) {
                    Text(
                        text = strings.noVoicesForLangHint,
                        fontSize = 13.sp,
                        color = textMuted,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    val selectedIdxInList = remember(voicesList, selectedVoiceName) {
                        if (selectedVoiceName.isNullOrBlank()) 0
                        else {
                            val idx = voicesList.indexOfFirst { it.name == selectedVoiceName }
                            if (idx >= 0) idx + 1 else 0 // +1 т.к. 0-й элемент — "Системный по умолчанию"
                        }
                    }
                    val listState = rememberLazyListState()

                    LaunchedEffect(selectedLang, voicesList.size, selectedIdxInList) {
                        val targetScrollIdx = (selectedIdxInList - 1).coerceAtLeast(0)
                        listState.scrollToItem(targetScrollIdx)
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = if (isLandscape) 135.dp else 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Элемент 0: "Системный по умолчанию"
                        item(key = "default_voice") {
                            val isDefault = selectedVoiceName.isNullOrBlank()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isDefault) accentColor.copy(alpha = 0.45f) else Color.Transparent)
                                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedVoiceName = null
                                        BookTtsAutoReader.setSelectedVoiceName(context, selectedLang, null)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.voiceSystemDefault, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = textMain, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { BookTtsAutoReader.previewVoice(context, selectedLang, null) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = strings.previewVoiceDesc, tint = textMain, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Остальные голоса
                        items(voicesList.size, key = { voicesList[it].name }) { idx ->
                            val voice = voicesList[idx]
                            val isSelected = selectedVoiceName == voice.name
                            val qualityTag = if (voice.isNetworkConnectionRequired) strings.voiceQualityNet else strings.voiceQualityOffline
                            val friendlyLabel = strings.voiceItemLabel(idx + 1, voice.locale.displayCountry.ifBlank { voice.locale.language }, qualityTag)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) accentColor.copy(alpha = 0.45f) else Color.Transparent)
                                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedVoiceName = voice.name
                                        BookTtsAutoReader.setSelectedVoiceName(context, selectedLang, voice.name)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(friendlyLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = textMain)
                                    Text(voice.name, fontSize = 10.sp, color = textMuted, maxLines = 1)
                                }
                                IconButton(
                                    onClick = { BookTtsAutoReader.previewVoice(context, selectedLang, voice.name) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = strings.previewVoiceDesc, tint = textMain, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.done, color = textMain, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}