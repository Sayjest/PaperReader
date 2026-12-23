package com.example.paperreader

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.paperreader.audio.AudioBookScreen
import com.example.paperreader.audio.BookAudioPlayerController
import com.example.paperreader.audio.BookTtsAutoReader
import com.example.paperreader.data.DictionaryEngine
import com.example.paperreader.data.OfflineAiTranslator
import com.example.paperreader.data.TargetLang
import com.example.paperreader.reader.BookManager
import com.example.paperreader.reader.ImportBookResult
import com.example.paperreader.reader.PagedReaderScreen
import com.example.paperreader.ui.BookmarksScreen
import com.example.paperreader.ui.FavoritesScreen
import com.example.paperreader.ui.LibraryScreen
import com.example.paperreader.ui.OnboardingDialog
import com.example.paperreader.ui.SettingsDialog
import com.example.paperreader.ui.extractTopImageTint
import com.example.paperreader.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ScreenTab { LIBRARY, READER, FAVORITES, BOOKMARKS }

data class ReaderSettings(
    val brightness: Float = 0.5f,
    val fontSize: Float = 19f,
    val useSerif: Boolean = true,
    val showTranscription: Boolean = true,
    val ttsEnabled: Boolean = true,
    val volumeButtonsTurnPages: Boolean = true,
    val autoHideTranslation: Boolean = true,
    val autoAddWords: Boolean = false,
    val translateOnTap: Boolean = true,
    val autoTranslateDictToRu: Boolean = true,
    val dragSelectionMode: Boolean = false, // false = курсоры, true = протягивание пальцем
    val useHeavyAiTranslator: Boolean = false,
    val useOnlineTranslator: Boolean = false, // true = прямой онлайн-перевод фраз в карточке
    val literaryTranslationStyle: Boolean = true, // true = художественный, false = точный/технический
    val aiIdleTimeoutMinutes: Int = 3, // 0 = никогда, 1 / 3 / 10 минут
    val isDarkMode: Boolean = false,
    val useGoogleMlKit: Boolean = true,
    val gmsCheckedOnFirstLaunch: Boolean = false,
    val bgThemeId: String = "PAPER",          // "PAPER", "PARCHMENT", "CREAM", "MINT", "CUSTOM"
    val customBgOverlayAlpha: Float = 0.72f,  // Плотность вуали поверх своей картинки (0.45..0.92)
    val customBgLightText: Boolean = false,    // true = белый текст с тенью, false = тёмный текст с тенью
    val openLastBookOnStart: Boolean = true,
    val blurWordTranslation: Boolean = false,
    val customBgVersion: Int = 0,
    val keepBookAudioAcrossBooks: Boolean = false,
    val isScrollMode: Boolean = false,
    val onlineConsentGiven: Boolean = false,
    val uiLanguage: String = "RU", // "RU" или "EN"
    val targetTranslationLang: TargetLang = TargetLang.RU,
    val onboardingShown: Boolean = false
)

object SettingsManager {
    private const val PREFS_NAME = AppConfig.PREFS_SETTINGS

    fun load(context: android.content.Context): ReaderSettings {
        val p = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        return ReaderSettings(
            brightness = p.getFloat("brightness", 0.5f),
            fontSize = p.getFloat("fontSize", 19f),
            useSerif = p.getBoolean("useSerif", true),
            showTranscription = p.getBoolean("showTranscription", true),
            ttsEnabled = p.getBoolean("ttsEnabled", true),
            volumeButtonsTurnPages = p.getBoolean("volumeButtonsTurnPages", true),
            autoHideTranslation = p.getBoolean("autoHideTranslation", true),
            autoAddWords = p.getBoolean("autoAddWords", false),
            translateOnTap = p.getBoolean("translateOnTap", true),
            autoTranslateDictToRu = p.getBoolean("autoTranslateDictToRu", true),
            dragSelectionMode = p.getBoolean("dragSelectionMode", false),
            useHeavyAiTranslator = p.getBoolean("useHeavyAiTranslator", false),
            useOnlineTranslator = p.getBoolean("useOnlineTranslator", false),
            literaryTranslationStyle = p.getBoolean("literaryTranslationStyle", true),
            aiIdleTimeoutMinutes = p.getInt("aiIdleTimeoutMinutes", 3),
            isDarkMode = p.getBoolean("isDarkMode", false),
            bgThemeId = p.getString("bgThemeId", "PAPER") ?: "PAPER",
            customBgOverlayAlpha = p.getFloat("customBgOverlayAlpha", 0.72f),
            customBgLightText = p.getBoolean("customBgLightText", false),
            openLastBookOnStart = p.getBoolean("openLastBookOnStart", true),
            blurWordTranslation = p.getBoolean("blurWordTranslation", false),
            keepBookAudioAcrossBooks = p.getBoolean("keepBookAudioAcrossBooks", false),
            isScrollMode = p.getBoolean("isScrollMode", false),
            onlineConsentGiven = p.getBoolean("onlineConsentGiven", false),
            uiLanguage = p.getString("uiLanguage", "RU") ?: "RU",
            targetTranslationLang = TargetLang.fromString(p.getString("targetTranslationLang", "RU")),
            onboardingShown = p.getBoolean("onboardingShown", false),
            useGoogleMlKit = p.getBoolean("useGoogleMlKit", false)
        )
    }

    fun save(context: android.content.Context, s: ReaderSettings) {
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .putFloat("brightness", s.brightness)
            .putFloat("fontSize", s.fontSize)
            .putBoolean("useSerif", s.useSerif)
            .putBoolean("showTranscription", s.showTranscription)
            .putBoolean("ttsEnabled", s.ttsEnabled)
            .putBoolean("volumeButtonsTurnPages", s.volumeButtonsTurnPages)
            .putBoolean("autoHideTranslation", s.autoHideTranslation)
            .putBoolean("autoAddWords", s.autoAddWords)
            .putBoolean("translateOnTap", s.translateOnTap)
            .putBoolean("autoTranslateDictToRu", s.autoTranslateDictToRu)
            .putBoolean("dragSelectionMode", s.dragSelectionMode)
            .putBoolean("useHeavyAiTranslator", s.useHeavyAiTranslator)
            .putBoolean("useOnlineTranslator", s.useOnlineTranslator)
            .putBoolean("literaryTranslationStyle", s.literaryTranslationStyle)
            .putInt("aiIdleTimeoutMinutes", s.aiIdleTimeoutMinutes)
            .putBoolean("isDarkMode", s.isDarkMode)
            .putBoolean("useGoogleMlKit", s.useGoogleMlKit)
            .putBoolean("gmsCheckedOnFirstLaunch", s.gmsCheckedOnFirstLaunch)
            .putString("bgThemeId", s.bgThemeId)
            .putFloat("customBgOverlayAlpha", s.customBgOverlayAlpha)
            .putBoolean("customBgLightText", s.customBgLightText)
            .putBoolean("openLastBookOnStart", s.openLastBookOnStart)
            .putBoolean("blurWordTranslation", s.blurWordTranslation)
            .putBoolean("keepBookAudioAcrossBooks", s.keepBookAudioAcrossBooks)
            .putBoolean("isScrollMode", s.isScrollMode)
            .putBoolean("onlineConsentGiven", s.onlineConsentGiven)
            .putString("uiLanguage", s.uiLanguage)
            .putString("targetTranslationLang", s.targetTranslationLang.name)
            .putBoolean("onboardingShown", s.onboardingShown)
            .apply()
    }

    fun getLastActiveBookId(context: android.content.Context): String? {
        return context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getString("last_active_book_id", null)
    }

    fun setLastActiveBookId(context: android.content.Context, bookId: String?) {
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString("last_active_book_id", bookId)
            .apply()
    }
}

class MainActivity : ComponentActivity() {
    var onVolumePageTurn: ((Int) -> Boolean)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PaperReaderApp(registerVolumeHandler = { onVolumePageTurn = it })
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val handler = onVolumePageTurn
        if (handler != null) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && handler(1)) return true
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP && handler(-1)) return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
fun PaperReaderApp(registerVolumeHandler: (((Int) -> Boolean)?) -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        DictionaryEngine.initDb(context)
        BookAudioPlayerController.init(context)
        BookTtsAutoReader.init(context)
    }

    DisposableEffect(Unit) {
        onDispose {
            BookTtsAutoReader.shutdown()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var showSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showGmsMissingDialog by remember { mutableStateOf(false) }

    var settings by remember { mutableStateOf(SettingsManager.load(context)) }
    fun updateSettings(newSettings: ReaderSettings) {
        val oldTimeout = settings.aiIdleTimeoutMinutes
        settings = newSettings
        SettingsManager.save(context, newSettings)
        if (oldTimeout != newSettings.aiIdleTimeoutMinutes) {
            OfflineAiTranslator.onTimeoutSettingChanged(newSettings.aiIdleTimeoutMinutes)
        }
    }

    var showOnboardingDialog by rememberSaveable { mutableStateOf(!settings.onboardingShown) }
    var isFullGuideMode by rememberSaveable { mutableStateOf(false) }

    val appStrings = remember(settings.uiLanguage) { getStringsForCode(settings.uiLanguage) }
    CompositionLocalProvider(LocalAppStrings provides appStrings) {
        val strings = LocalAppStrings.current
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, settings.aiIdleTimeoutMinutes) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    OfflineAiTranslator.checkIdleExpiration(settings.aiIdleTimeoutMinutes)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        LaunchedEffect(Unit) {
            if (!settings.gmsCheckedOnFirstLaunch) {
                val gmsOk = DictionaryEngine.isGoogleMlKitSupported(context)
                updateSettings(
                    settings.copy(
                        useGoogleMlKit = gmsOk,
                        gmsCheckedOnFirstLaunch = true
                    )
                )
                if (!gmsOk) {
                    showGmsMissingDialog = true
                }
            }
        }

        var books by remember {
            val rawBooks = BookManager.getBooks(context)
            if (settings.openLastBookOnStart) {
                val savedId = SettingsManager.getLastActiveBookId(context)
                val target = rawBooks.find { it.id == savedId } ?: rawBooks.firstOrNull()
                if (target != null && !target.isAudioOnly && target.anchorCharIndex >= 0) {
                    BookManager.updateBookAnchor(context, target.id, -1)
                    BookManager.updateBookProgress(context, target.id, target.anchorCharIndex)
                    mutableStateOf(BookManager.getBooks(context))
                } else {
                    mutableStateOf(rawBooks)
                }
            } else {
                mutableStateOf(rawBooks)
            }
        }
        // При старте решаем: открыть последнюю книгу или экран Библиотеки
        var currentTabName by rememberSaveable {
            val startInReader = settings.openLastBookOnStart && books.isNotEmpty()
            mutableStateOf(if (startInReader) ScreenTab.READER.name else ScreenTab.LIBRARY.name)
        }
        val currentTab =
            ScreenTab.entries.firstOrNull { it.name == currentTabName } ?: ScreenTab.LIBRARY

        fun setTab(tab: ScreenTab) {
            currentTabName = tab.name
        }

        val view = androidx.compose.ui.platform.LocalView.current

        var isFullscreen by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(currentTab) {
            if (currentTab != ScreenTab.READER && isFullscreen) {
                isFullscreen = false
            }
        }

        var activeBookId by rememberSaveable {
            val savedId = SettingsManager.getLastActiveBookId(context)
            val initialId = if (settings.openLastBookOnStart) {
                books.find { it.id == savedId }?.id ?: books.firstOrNull()?.id
            } else null
            mutableStateOf(initialId)
        }
        var activeBook by remember(activeBookId, books) {
            mutableStateOf(books.find { it.id == activeBookId })
        }
        var highlightQuote by remember { mutableStateOf<String?>(null) }
        var activeBookText by remember {
            mutableStateOf(activeBook?.let {
                BookManager.readBookText(
                    context,
                    it
                )
            } ?: "")
        }
        var isImporting by remember { mutableStateOf(false) }

        var showExitDialog by rememberSaveable { mutableStateOf(false) }
        var duplicateBookDialogData by remember { mutableStateOf<ImportBookResult.Duplicate?>(null) }

        val effectiveFullscreen =
            isFullscreen && currentTab == ScreenTab.READER && activeBook?.isAudioOnly != true
        LaunchedEffect(effectiveFullscreen) {
            val window = (context as? Activity)?.window ?: return@LaunchedEffect
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
            if (effectiveFullscreen) {
                controller.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }

        var lastBackPressTime by remember { mutableLongStateOf(0L) }
        BackHandler(enabled = true) {
            val now = System.currentTimeMillis()
            // Если нажали "Назад" дважды подряд быстрее чем за 800 мс — сразу выходим из любого экрана
            if (now - lastBackPressTime < 800L) {
                showExitDialog = false
                (context as? Activity)?.finish()
                return@BackHandler
            }
            lastBackPressTime = now

            when {
                showExitDialog -> {
                    showExitDialog = false
                    (context as? Activity)?.finish()
                }

                showSettingsDialog -> showSettingsDialog = false
                effectiveFullscreen -> isFullscreen = false
                currentTab != ScreenTab.LIBRARY -> {
                    books = BookManager.getBooks(context)
                    setTab(ScreenTab.LIBRARY)
                }

                else -> {
                    showExitDialog = true
                }
            }

        }

        val filePickerLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
                if (uri != null) {
                    isImporting = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            BookManager.importBook(
                                context,
                                uri,
                                forceReplaceExisting = false
                            )
                        }
                        isImporting = false
                        when (result) {
                            is ImportBookResult.Success -> {
                                books = BookManager.getBooks(context)
                                activeBookId = result.book.id
                                SettingsManager.setLastActiveBookId(context, result.book.id)
                                activeBookText = BookManager.readBookText(context, result.book)
                                setTab(ScreenTab.READER)
                            }

                            is ImportBookResult.Duplicate -> {
                                duplicateBookDialogData = result
                            }

                            is ImportBookResult.Failed -> {
                                Toast.makeText(context, result.reason, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }

        var showAddAudioBookDialog by rememberSaveable { mutableStateOf(false) }

        val audioBookFolderPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree()
        ) { treeUri: Uri? ->
            if (treeUri != null) {
                isImporting = true
                scope.launch {
                    val created = withContext(Dispatchers.IO) {
                        BookManager.importAudioBookFromFolder(context, treeUri)
                    }
                    isImporting = false
                    if (created != null) {
                        books = BookManager.getBooks(context)
                        activeBookId = created.id
                        SettingsManager.setLastActiveBookId(context, created.id)
                        activeBookText = ""
                        BookAudioPlayerController.onBookOpened(context, created.id)
                        setTab(ScreenTab.READER)
                    } else {
                        Toast.makeText(context, strings.noAudioFilesFoundToast, Toast.LENGTH_SHORT)
                            .show()
                    }
                }
            }
        }

        val audioBookFilesPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments()
        ) { uris: List<Uri> ->
            if (uris.isNotEmpty()) {
                isImporting = true
                scope.launch {
                    val created = withContext(Dispatchers.IO) {
                        BookManager.importAudioBookFromFiles(context, uris)
                    }
                    isImporting = false
                    if (created != null) {
                        books = BookManager.getBooks(context)
                        activeBookId = created.id
                        SettingsManager.setLastActiveBookId(context, created.id)
                        activeBookText = ""
                        BookAudioPlayerController.onBookOpened(context, created.id)
                        setTab(ScreenTab.READER)
                    } else {
                        Toast.makeText(
                            context,
                            strings.failedLoadAudioToast,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }

        LaunchedEffect(settings.brightness) {
            val window = (context as? Activity)?.window
            val lp = window?.attributes
            lp?.screenBrightness = settings.brightness
            window?.attributes = lp
        }

        val useDarkStatusBarIcons =
            !settings.isDarkMode && !(settings.bgThemeId == "CUSTOM" && settings.customBgLightText)
        LaunchedEffect(useDarkStatusBarIcons) {
            val window = (context as? Activity)?.window ?: return@LaunchedEffect
            androidx.core.view.WindowCompat.getInsetsController(
                window,
                view
            ).isAppearanceLightStatusBars = useDarkStatusBarIcons
        }

        val customTopColor = remember(
            settings.bgThemeId,
            settings.customBgOverlayAlpha,
            settings.customBgLightText,
            settings.isDarkMode,
            settings.customBgVersion
        ) {
            if (!settings.isDarkMode && settings.bgThemeId == "CUSTOM") {
                extractTopImageTint(
                    context = context,
                    veilAlpha = settings.customBgOverlayAlpha,
                    isLightText = settings.customBgLightText
                )
            } else null
        }


        val bgMain = when {
            settings.isDarkMode -> DarkPageBg
            settings.bgThemeId == "PARCHMENT" -> ParchmentBar
            settings.bgThemeId == "CREAM" -> CreamBar
            settings.bgThemeId == "MINT" -> MintBar
            settings.bgThemeId == "CUSTOM" && customTopColor != null -> customTopColor
            else -> PageBg
        }
        val bgCard = if (settings.isDarkMode) DarkCardBg else CardBg
        val topNavBg = when {
            settings.isDarkMode -> DarkCardBg
            settings.bgThemeId == "PARCHMENT" -> ParchmentBar
            settings.bgThemeId == "CREAM" -> CreamBar
            settings.bgThemeId == "MINT" -> MintBar
            settings.bgThemeId == "CUSTOM" && customTopColor != null -> customTopColor
            else -> CardBg
        }
        val topNavIconTint = when {
            settings.isDarkMode -> DarkTextPrimary
            settings.bgThemeId == "CUSTOM" && settings.customBgLightText -> Color(0xFFF9F8F4)
            else -> TextPrimary
        }
        val accentColor = if (settings.isDarkMode) DarkAccent else AccentSand
        val borderColor = if (settings.isDarkMode) DarkBorder else BorderLight
        val textMain = if (settings.isDarkMode) DarkTextPrimary else TextPrimary
        val textMuted = if (settings.isDarkMode) DarkTextMuted else TextMuted

        val safeNonImeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val activeInsets = if (effectiveFullscreen) WindowInsets(0, 0, 0, 0) else safeNonImeInsets
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        val isLandscape =
            configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val isTablet = configuration.smallestScreenWidthDp >= 600
        val isPhoneLandscape = isLandscape && !isTablet

        val latestTab by rememberUpdatedState(currentTab)
        val latestBooks by rememberUpdatedState(books)
        val latestActiveBook by rememberUpdatedState(activeBook)
        val latestActiveBookText by rememberUpdatedState(activeBookText)
        val latestIsImporting by rememberUpdatedState(isImporting)
        val latestSettings by rememberUpdatedState(settings)
        val latestEffectiveFullscreen by rememberUpdatedState(effectiveFullscreen)
        val latestIsPhoneLandscape by rememberUpdatedState(isPhoneLandscape)
        val latestHighlightQuote by rememberUpdatedState(highlightQuote)
        val latestBgCard by rememberUpdatedState(bgCard)
        val latestAccentColor by rememberUpdatedState(accentColor)
        val latestBorderColor by rememberUpdatedState(borderColor)
        val latestTextMain by rememberUpdatedState(textMain)
        val latestTextMuted by rememberUpdatedState(textMuted)

        val movableScreenContent = remember {
            movableContentOf { mod: Modifier ->
                Box(modifier = mod.fillMaxSize().background(latestBgCard)) {
                    when (latestTab) {
                        ScreenTab.LIBRARY -> {
                            LaunchedEffect(Unit) { registerVolumeHandler(null) }
                            LibraryScreen(
                                books = latestBooks,
                                activeBookId = latestActiveBook?.id,
                                isImporting = latestIsImporting,
                                accentColor = latestAccentColor,
                                borderColor = latestBorderColor,
                                textMain = latestTextMain,
                                textMuted = latestTextMuted,
                                onAddBookClick = {
                                    filePickerLauncher.launch(
                                        arrayOf(
                                            "application/epub+zip",
                                            "application/pdf",
                                            "text/plain",
                                            "text/xml",
                                            "application/xml",
                                            "application/x-fictionbook+xml",
                                            "application/octet-stream"
                                        )
                                    )
                                },
                                onAddAudioBookClick = { showAddAudioBookDialog = true },
                                onOpenBook = { book ->
                                    if (BookTtsAutoReader.isAutoReading && BookTtsAutoReader.activeBookId != book.id) {
                                        BookTtsAutoReader.stop(context)
                                    }
                                    val effectiveBook =
                                        if (!book.isAudioOnly && book.anchorCharIndex >= 0) {
                                            BookManager.updateBookAnchor(context, book.id, -1)
                                            BookManager.updateBookProgress(
                                                context,
                                                book.id,
                                                book.anchorCharIndex
                                            )
                                            book.copy(
                                                currentCharIndex = book.anchorCharIndex,
                                                anchorCharIndex = -1
                                            )
                                        } else book
                                    books = BookManager.getBooks(context)
                                    activeBookId = effectiveBook.id
                                    SettingsManager.setLastActiveBookId(context, effectiveBook.id)
                                    activeBookText =
                                        BookManager.readBookText(context, effectiveBook)
                                    BookAudioPlayerController.onBookOpened(
                                        context,
                                        effectiveBook.id,
                                        latestSettings.keepBookAudioAcrossBooks
                                    )
                                    setTab(ScreenTab.READER)
                                },
                                onDeleteBooks = { ids ->
                                    if (BookTtsAutoReader.isAutoReading && BookTtsAutoReader.activeBookId in ids) {
                                        BookTtsAutoReader.stop(context)
                                    }
                                    BookManager.deleteBooks(context, ids)
                                    books = BookManager.getBooks(context)
                                    if (activeBookId in ids) {
                                        val nextBook = books.firstOrNull()
                                        activeBookId = nextBook?.id
                                        SettingsManager.setLastActiveBookId(context, nextBook?.id)
                                        activeBookText =
                                            nextBook?.let { BookManager.readBookText(context, it) }
                                                ?: ""
                                    }
                                },
                                onReorderBooks = { reordered ->
                                    books = reordered
                                    BookManager.saveBooksOrder(context, reordered)
                                },
                                onBooksUpdated = {
                                    books = BookManager.getBooks(context)
                                    latestActiveBook?.let { cur ->
                                        val fresh = books.find { it.id == cur.id }
                                        if (fresh != null) {
                                            activeBook = fresh
                                            activeBookText =
                                                BookManager.readBookText(context, fresh)
                                        }
                                    }
                                }
                            )
                        }

                        ScreenTab.READER -> if (latestActiveBook?.isAudioOnly == true) {
                            LaunchedEffect(Unit) { registerVolumeHandler(null) }
                            AudioBookScreen(
                                book = latestActiveBook,
                                bgCard = latestBgCard,
                                accentColor = latestAccentColor,
                                borderColor = latestBorderColor,
                                textMain = latestTextMain,
                                textMuted = latestTextMuted
                            )
                        } else {
                            PagedReaderScreen(
                                book = latestActiveBook,
                                fullText = latestActiveBookText,
                                settings = latestSettings,
                                isPhoneLandscape = latestIsPhoneLandscape,
                                isFullscreen = latestEffectiveFullscreen,
                                onToggleFullscreen = {
                                    val next = !isFullscreen
                                    isFullscreen = next
                                    if (next) {
                                        val prefs = context.getSharedPreferences(
                                            AppConfig.PREFS_HINTS,
                                            Context.MODE_PRIVATE
                                        )
                                        if (!prefs.getBoolean("fullscreen_hint_shown", false)) {
                                            prefs.edit().putBoolean("fullscreen_hint_shown", true)
                                                .apply()
                                            Toast.makeText(
                                                context,
                                                strings.fullscreenHintToast,
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                },
                                onOpenSettings = { showSettingsDialog = true },
                                onToggleTheme = { updateSettings(latestSettings.copy(isDarkMode = !latestSettings.isDarkMode)) },
                                bgCard = latestBgCard,
                                accentColor = latestAccentColor,
                                borderColor = latestBorderColor,
                                textMain = latestTextMain,
                                textMuted = latestTextMuted,
                                highlightQuote = latestHighlightQuote,
                                onClearHighlight = { highlightQuote = null },
                                onSpeak = { word, lang ->
                                    BookTtsAutoReader.speakSingleFragment(
                                        context,
                                        word,
                                        lang
                                    )
                                },
                                registerVolumeHandler = registerVolumeHandler,
                                onUpdateSettings = { updateSettings(it) },
                                onSaveAnchor = { anchorIdx ->
                                    latestActiveBook?.let { current ->
                                        BookManager.updateBookAnchor(context, current.id, anchorIdx)
                                        activeBook = current.copy(
                                            anchorCharIndex = anchorIdx,
                                            currentCharIndex = if (anchorIdx >= 0) anchorIdx else current.currentCharIndex
                                        )
                                    }
                                },
                                onSaveProgress = { charIndex ->
                                    latestActiveBook?.let { current ->
                                        BookManager.updateBookProgress(
                                            context,
                                            current.id,
                                            charIndex
                                        )
                                        activeBook = current.copy(currentCharIndex = charIndex)
                                    }
                                }
                            )
                        }

                        ScreenTab.FAVORITES -> {
                            LaunchedEffect(Unit) { registerVolumeHandler(null) }
                            FavoritesScreen(
                                accentColor = latestAccentColor,
                                borderColor = latestBorderColor,
                                textMain = latestTextMain,
                                textMuted = latestTextMuted,
                                onSpeak = { word, lang ->
                                    BookTtsAutoReader.speakSingleFragment(
                                        context,
                                        word,
                                        lang
                                    )
                                }
                            )
                        }

                        ScreenTab.BOOKMARKS -> {
                            LaunchedEffect(Unit) { registerVolumeHandler(null) }
                            BookmarksScreen(
                                existingBookIds = latestBooks.map { it.id }.toSet(),
                                accentColor = latestAccentColor,
                                borderColor = latestBorderColor,
                                textMain = latestTextMain,
                                textMuted = latestTextMuted,
                                onNavigateToBookmark = { bookmark ->
                                    val targetBook = latestBooks.find { it.id == bookmark.bookId }
                                    if (targetBook != null) {
                                        BookManager.updateBookProgress(
                                            context,
                                            targetBook.id,
                                            bookmark.charIndex
                                        )
                                        books = BookManager.getBooks(context)
                                        activeBookId = targetBook.id
                                        SettingsManager.setLastActiveBookId(context, targetBook.id)
                                        activeBookText =
                                            BookManager.readBookText(context, targetBook)
                                        val s = bookmark.fullSentence
                                        val start = bookmark.highlightStart.coerceIn(0, s.length)
                                        val end = bookmark.highlightEnd.coerceIn(start, s.length)
                                        highlightQuote = s.substring(start, end).ifBlank { s }
                                        setTab(ScreenTab.READER)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (isPhoneLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgMain)
                        .windowInsetsPadding(activeInsets)
                ) {
                    if (!effectiveFullscreen) {
                        SideNavBar(
                            currentTab = currentTab,
                            isDarkMode = settings.isDarkMode,
                            bgColor = topNavBg,
                            accentColor = accentColor,
                            borderColor = borderColor,
                            iconTint = topNavIconTint,
                            onSelectTab = { tab ->
                                if (tab == ScreenTab.LIBRARY) books = BookManager.getBooks(context)
                                setTab(tab)
                            },
                            onOpenSettings = { showSettingsDialog = true },
                            onToggleTheme = { updateSettings(settings.copy(isDarkMode = !settings.isDarkMode)) }
                        )
                    }
                    movableScreenContent(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgMain)
                        .windowInsetsPadding(activeInsets)
                ) {
                    if (!effectiveFullscreen) {
                        TopNavBar(
                            currentTab = currentTab,
                            isDarkMode = settings.isDarkMode,
                            bgColor = topNavBg,
                            accentColor = accentColor,
                            borderColor = borderColor,
                            iconTint = topNavIconTint,
                            onSelectTab = { tab ->
                                if (tab == ScreenTab.LIBRARY) books = BookManager.getBooks(context)
                                setTab(tab)
                            },
                            onOpenSettings = { showSettingsDialog = true },
                            onToggleTheme = { updateSettings(settings.copy(isDarkMode = !settings.isDarkMode)) }
                        )
                    }
                    movableScreenContent(Modifier.weight(1f))
                }
            }

            if (showOnboardingDialog) {
                OnboardingDialog(
                    isFullGuide = isFullGuideMode,
                    bgCard = bgCard,
                    accentColor = accentColor,
                    borderColor = borderColor,
                    textMain = textMain,
                    textMuted = textMuted,
                    onFinish = {
                        showOnboardingDialog = false
                        isFullGuideMode = false
                        if (!settings.onboardingShown) {
                            updateSettings(settings.copy(onboardingShown = true))
                        }
                    }
                )
            }

        if (showSettingsDialog) {
            SettingsDialog(
                settings = settings,
                bgCard = bgCard,
                accentColor = accentColor,
                borderColor = borderColor,
                textMain = textMain,
                textMuted = textMuted,
                onUpdate = { updateSettings(it) },
                onDismiss = {
                    showSettingsDialog = false
                    val freshBooks = BookManager.getBooks(context)
                    books = freshBooks
                    activeBook?.let { cur ->
                        freshBooks.find { it.id == cur.id }?.let { freshCur ->
                            activeBook = freshCur
                        }
                    }
                },
                onOpenOnboarding = {
                    showSettingsDialog = false
                    isFullGuideMode = true
                    showOnboardingDialog = true
                }
            )
        }

        if (showExitDialog) {
            AlertDialog(
                onDismissRequest = { showExitDialog = false },
                containerColor = bgCard,
                title = {
                    Text(
                        text = strings.exitTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textMain
                    )
                },
                text = {
                    Text(
                        text = strings.exitMessage,
                        fontSize = 14.sp,
                        color = textMuted
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showExitDialog = false
                        (context as? Activity)?.finish()
                    }) {
                        Text(strings.exitConfirm, color = DeleteText, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExitDialog = false }) {
                        Text(strings.exitStay, color = textMain)
                    }
                }
            )
        }

        if (showAddAudioBookDialog) {
            AlertDialog(
                onDismissRequest = { showAddAudioBookDialog = false },
                containerColor = bgCard,
                title = {
                    Text(
                        strings.addAudioDialogTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMain
                    )
                },
                text = {
                    Text(
                        text = strings.addAudioDialogText,
                        fontSize = 14.sp,
                        color = textMuted
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showAddAudioBookDialog = false
                        audioBookFolderPicker.launch(null)
                    }) {
                        Text(strings.chooseFolder, color = textMain, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showAddAudioBookDialog = false
                        audioBookFilesPicker.launch(arrayOf("audio/*"))
                    }) {
                        Text(strings.chooseFiles, color = textMain)
                    }
                }
            )
        }

        if (showGmsMissingDialog) {
            AlertDialog(
                onDismissRequest = { showGmsMissingDialog = false },
                containerColor = bgCard,
                title = {
                    Text(
                        text = strings.gmsMissingTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textMain
                    )
                },
                text = {
                    Text(
                        text = strings.gmsMissingText,
                        fontSize = 14.sp,
                        color = textMuted
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showGmsMissingDialog = false }) {
                        Text(strings.gotIt, color = textMain, fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }

        duplicateBookDialogData?.let { dup ->
            AlertDialog(
                onDismissRequest = { duplicateBookDialogData = null },
                containerColor = bgCard,
                title = {
                    Text(
                        strings.dupBookTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMain
                    )
                },
                text = {
                    Text(
                        text = strings.dupBookText(dup.existingBook.title, (dup.existingBook.progressFraction * 100).toInt()),
                        fontSize = 14.sp,
                        color = textMuted
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val target = dup.existingBook
                        duplicateBookDialogData = null
                        activeBookId = target.id
                        SettingsManager.setLastActiveBookId(context, target.id)
                        activeBookText = BookManager.readBookText(context, target)
                        setTab(ScreenTab.READER)
                    }) {
                        Text(strings.dupBookOpen, color = textMain, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        val uri = dup.pendingUri
                        duplicateBookDialogData = null
                        isImporting = true
                        scope.launch {
                            val replaced = withContext(Dispatchers.IO) {
                                BookManager.importBook(
                                    context,
                                    uri,
                                    forceReplaceExisting = true
                                )
                            }
                            isImporting = false
                            if (replaced is ImportBookResult.Success) {
                                books = BookManager.getBooks(context)
                                activeBookId = replaced.book.id
                                SettingsManager.setLastActiveBookId(context, replaced.book.id)
                                activeBookText = BookManager.readBookText(context, replaced.book)
                                setTab(ScreenTab.READER)
                            }
                        }
                    }) {
                        Text(strings.dupBookReplace, color = DeleteText)
                    }
                }
            )
        }
    }
}


@Composable
fun TopNavBar(
    currentTab: ScreenTab,
    isDarkMode: Boolean,
    bgColor: Color,
    accentColor: Color,
    borderColor: Color,
    iconTint: Color,
    onSelectTab: (ScreenTab) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxWidth().background(bgColor)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavIconButton(Icons.AutoMirrored.Outlined.LibraryBooks, strings.navLibrary, currentTab == ScreenTab.LIBRARY, accentColor, iconTint) { onSelectTab(ScreenTab.LIBRARY) }
            NavIconButton(Icons.AutoMirrored.Outlined.MenuBook, strings.navReader, currentTab == ScreenTab.READER, accentColor, iconTint) { onSelectTab(ScreenTab.READER) }
            NavIconButton(Icons.Outlined.StarOutline, strings.navFavorites, currentTab == ScreenTab.FAVORITES, accentColor, iconTint) { onSelectTab(ScreenTab.FAVORITES) }
            NavIconButton(Icons.Outlined.BookmarkBorder, strings.navBookmarks, currentTab == ScreenTab.BOOKMARKS, accentColor, iconTint) { onSelectTab(ScreenTab.BOOKMARKS) }
            NavIconButton(Icons.Outlined.Settings, strings.navSettings, false, accentColor, iconTint, onOpenSettings)
            NavIconButton(if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, strings.navTheme, false, accentColor, iconTint, onToggleTheme)
        }
        HorizontalDivider(color = borderColor, thickness = 1.dp)
    }
}

@Composable
fun SideNavBar(
    currentTab: ScreenTab,
    isDarkMode: Boolean,
    bgColor: Color,
    accentColor: Color,
    borderColor: Color,
    iconTint: Color,
    onSelectTab: (ScreenTab) -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val strings = LocalAppStrings.current
    Row(modifier = Modifier.fillMaxHeight().background(bgColor)) {
        Column(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 6.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NavIconButton(Icons.AutoMirrored.Outlined.LibraryBooks, strings.navLibrary, currentTab == ScreenTab.LIBRARY, accentColor, iconTint) { onSelectTab(ScreenTab.LIBRARY) }
            NavIconButton(Icons.AutoMirrored.Outlined.MenuBook, strings.navReader, currentTab == ScreenTab.READER, accentColor, iconTint) { onSelectTab(ScreenTab.READER) }
            NavIconButton(Icons.Outlined.StarOutline, strings.navFavorites, currentTab == ScreenTab.FAVORITES, accentColor, iconTint) { onSelectTab(ScreenTab.FAVORITES) }
            NavIconButton(Icons.Outlined.BookmarkBorder, strings.navBookmarks, currentTab == ScreenTab.BOOKMARKS, accentColor, iconTint) { onSelectTab(ScreenTab.BOOKMARKS) }
            NavIconButton(Icons.Outlined.Settings, strings.navSettings, false, accentColor, iconTint, onOpenSettings)
            NavIconButton(if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, strings.navTheme, false, accentColor, iconTint, onToggleTheme)
        }
        VerticalDivider(color = borderColor, thickness = 1.dp)
    }
}

@Composable
fun NavIconButton(icon: ImageVector, contentDesc: String, isSelected: Boolean, accentColor: Color, iconTint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(if (isSelected) accentColor else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = contentDesc, tint = iconTint, modifier = Modifier.size(22.dp))
    }
}
