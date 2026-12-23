package com.example.paperreader

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

interface AppStrings {
    // Навигация и общие диалоги
    val navLibrary: String
    val navReader: String
    val navFavorites: String
    val navBookmarks: String
    val navSettings: String
    val navTheme: String
    val close: String
    val cancel: String
    val done: String
    val delete: String
    val ok: String
    val exitTitle: String
    val exitMessage: String
    val exitConfirm: String
    val exitStay: String

    // Библиотека
    val libraryTitle: String
    val libraryAddBook: String
    val libraryLoading: String
    val libraryAddAudioBook: String
    val libraryHintNormal: String
    val libraryHintEdit: String
    val libraryEmpty: String
    val selectedCount: (Int) -> String
    val bookInfoTitle: String
    val authorPrefix: (String) -> String
    val authorUnknown: String
    val narratorPrefix: (String) -> String
    val tapCoverToChange: String
    val coverUpdated: String
    val pdfSpacingTitle: String
    val pdfWordsStick: String
    val pdfWordsSplit: String
    val pdfApplyReparse: String
    val pdfReparsing: String
    val pdfReparsedToast: String
    val attachAudio: String
    val attachedAudioCount: (Int) -> String
    val actionRead: String
    val actionListen: String
    val dupBookTitle: String
    val dupBookOpen: String
    val dupBookReplace: String
    val addAudioDialogTitle: String
    val addAudioDialogText: String
    val chooseFolder: String
    val chooseFiles: String

    // Читалка (PagedReaderScreen)
    val noBookOpen: String
    val toBookmarks: String
    val tocTitle: String
    val tocEmpty: String
    val tocBeginning: String
    val tocBackToPage: String
    val searchPlaceholder: String
    val btnTranslate: String
    val btnCopy: String
    val copiedToast: String
    val savedToBookmarksToast: String
    val anchorSetToast: String
    val anchorMovedToast: String
    val anchorRemovedToast: String

    // Карточка перевода (TranslationPanel)
    val translating: String
    val sourcePrefix: (String) -> String
    val translationHeader: String
    val translationHeaderEn: String
    val tapToReveal: String
    val nativeDefHeader: String
    val analysisHeader: String
    val moreEllipsis: String
    val collapse: String
    val translateWholeSentence: String

    // Избранное и Закладки
    val favoritesTitle: String
    val bookmarksTitle: String
    val bookmarksHintNormal: String
    val bookmarksHintEdit: String
    val filterAll: (Int) -> String
    val filterByLang: String
    val filterByBook: String
    val favoritesEmpty: String
    val bookmarksEmpty: String
    val exportBtn: String
    val exportWordsTitle: (Int) -> String
    val exportBookmarksTitle: (Int) -> String
    val exportStepSource: String
    val exportStepPeriod: String
    val exportStepSelect: (Int) -> String
    val exportStepFormat: String
    val periodAllTime: String
    val period24h: String
    val period7d: String
    val period30d: String
    val selectWholeList: (Int) -> String
    val selectManually: String
    val selectAll: String
    val deselectAll: String
    val saveToFile: String
    val shareBtn: String

    // Аудиоплеер и аудиокнига
    val audioPlayerTitle: String
    val tabThisBook: String
    val tabGlobalAudio: String
    val tabTtsText: String
    val addFilesBtn: String
    val addFolderBtn: String
    val sortByNameDesc: String
    val clearListDesc: String
    val scanningAudio: String
    val audioListEmpty: String
    val ttsProgressLabel: String
    val fromCurrentPage: String
    val audioAnchorReturnToast: String
    val audioAnchorRemovedToast: String

    // Настройки
    val settingsTitle: String
    val uiLanguageLabel: String
    val secScreenTitle: String
    val switchSerif: String
    val pageBgLabel: String
    val dayModeOnly: String
    val bgPaper: String
    val bgParchment: String
    val bgCream: String
    val bgMint: String
    val bgCustom: String
    val bgCustomHint: String
    val bgVeilLabel: String
    val switchLightTextOnPhoto: String
    val secReadingTitle: String
    val switchVolumeTurn: String
    val switchScrollMode: String
    val switchDragSelection: String
    val switchTranslateOnTap: String
    val switchAutoHideTrans: String
    val switchOpenLastBook: String
    val secAudioTitle: String
    val switchTtsEnabled: String
    val switchShowTranscription: String
    val btnGlobalAudio: String
    val btnTtsVoices: String
    val switchKeepAudioAcrossBooks: String
    val secDictTitle: String
    val btnAddDict: String
    val btnClear: String
    val switchAutoTransDict: String
    val switchAutoAddWords: String
    val backupSectionTitle: String
    val backupSectionDesc: String
    val btnSaveBackup: String
    val btnRestoreBackup: String
    val secAiTitle: String
    val switchMlKit: String
    val switchOnlinePhrase: String
    val switchLiteraryStyle: String
    val aiIdleTimeoutLabel: String
    val neverLabel: String
    val btnChooseModel: String
    val voicesDialogTitle: String
    val voiceSystemDefault: String
    val onlineConsentTitle: String
    val onlineConsentText: String
    val onlineConsentAllow: String
    val onlineConsentDeny: String

    // Диалоги GMS, дубликатов и тосты настроек
    val gmsMissingTitle: String
    val gmsMissingText: String
    val gotIt: String
    val dupBookText: (String, Int) -> String
    val wordsLoadedToast: (Int) -> String
    val aiModelImportedToast: (Long) -> String
    val aiModelImportErrorToast: String
    val backupSavedToast: String
    val backupSaveErrorToast: String
    val backupRestoredToast: (Int, Int, Int, Int) -> String
    val backupInvalidToast: String
    val bgImageErrorToast: String

    // Подзаголовки и детали в Настройках
    val secScreenSubtitle: (Int, Boolean) -> String
    val customBgDesc: String
    val secReadingSubtitle: (Boolean) -> String
    val secAudioSubtitle: (Boolean) -> String
    val secDictSubtitle: (Int, Int) -> String
    val dictFormatHint: String
    val dictReimportBanner: String
    val importingBtn: String
    val userDictClearedToast: String
    val secAiSubtitle: (Boolean, Long, Boolean) -> String
    val gmsNotSupportedToast: String
    val minutesShort: (Int) -> String
    val minUnit: String
    val localAiTitle: (Long) -> String
    val localAiDesc: String
    val copyingBtn: String
    val expandDesc: String
    val collapseDesc: String
    val noVoicesForLangHint: String
    val previewVoiceDesc: String
    val voiceQualityNet: String
    val voiceQualityOffline: String
    val voiceItemLabel: (Int, String, String) -> String

    // Библиотека, Закладки, Избранное (оставшиеся детали)
    val exitEditModeDesc: String
    val coverDesc: String
    val chooseCoverDesc: String
    val audioBookMetaFormat: (Int) -> String
    val textBookMetaFormat: (String, Int) -> String
    val audioProgressLabel: (Int) -> String
    val readingProgressLabel: (Int) -> String
    val pdfReimportRequiredToast: String
    val moveUpDesc: String
    val moveDownDesc: String
    val selectItemDesc: String
    val bookmarksSavedToast: String
    val fileSavedToast: String
    val fileSaveErrorToast: String
    val exportSelectedDesc: String
    val deletedBookTag: (String) -> String
    val shareBookmarksChooser: String
    val shareWordsChooser: String
    val sourceAllChip: String
    val speakDesc: String

    // Ошибки и дефолты импорта книг (BookManager)
    val errNoFileName: String
    val errNoExtension: String
    val errUnsupportedFormat: (String) -> String
    val errPasswordProtected: String
    val errCorruptedArchive: String
    val errOpenFileFailed: (String) -> String
    val errPdfNoTextLayer: String
    val errEpubNoText: String
    val errEmptyOrEncoding: String
    val defaultAudioBookTitle: String
    val bookFileNotFound: String

    // Аудиоплеер (дополнительные тосты, кнопки и повторы)
    val tracksAddedToast: (Int) -> String
    val folderTracksAddedToast: (Int) -> String
    val noAudioInFolderToast: String
    val sortedByNameToast: String
    val removeTrackDesc: String
    val prevSentenceDesc: String
    val nextSentenceDesc: String
    val stopDesc: String
    val readAloudDesc: String
    val ttsSpeedChip: (String) -> String
    val ttsMovedToPageToast: String
    val prevTrackDesc: String
    val nextTrackDesc: String
    val pauseDesc: String
    val playDesc: String
    val randomChip: String
    val dupTracksTitle: (Int) -> String
    val dupTracksText: String
    val sortByNameAZ: String
    val keepAsIs: String

    // Перемотка, аудиокнига, режимы повтора и дефолты треков
    val rewind15Desc: String
    val forward15Desc: String
    val audioBookNotSelected: String
    val noTracksLabel: String
    val narratedByShort: (String) -> String
    val sortAZDesc: String
    val audioChaptersEmpty: String
    val audioAnchorDesc: String
    val audioAnchorSetToast: (Int, String) -> String
    val repeatOff: String
    val repeatAll: String
    val repeatOne: String
    val defaultTrackTitle: (Int) -> String
    val defaultAudioTrackName: String

    // Оставшиеся строки Читалки, Карточки перевода и Уведомления TTS
    val searchBookDesc: String
    val audioHoldForPlayerDesc: String
    val speakHoldForAutoReadDesc: String
    val clearSelectionDesc: String
    val closeSearchDesc: String
    val illustrationDesc: String
    val exitFullscreenDesc: String
    val fullscreenHintToast: String
    val anchorFirstHintToast: String
    val analyzePhraseDesc: String
    val altTranslationDesc: String
    val addToFavoritesDesc: String
    val detectedPhraseLabel: (String) -> String
    val showTranslationDesc: String
    val hideTranslationDesc: String
    val ttsNotifDefaultTitle: String
    val ttsNotifStatusReading: String
    val ttsNotifStatusPaused: String
    val ttsChannelName: String
    val ttsChannelDesc: String
    val noAudioFilesFoundToast: String
    val failedLoadAudioToast: String
    val audioBookTimeSummary: (String, String, String) -> String
    val timeHoursMinutes: (Long, Long) -> String
    val timeMinutesOnly: (Long) -> String

    // Онбординг и Справка
    val btnHelpOnboarding: String
    val onboardingSkip: String
    val onboardingNext: String
    val onboardingStart: String
    val onbPage1Title: String
    val onbPage1Desc: String
    val onbPage2Title: String
    val onbPage2Desc: String
    val onbPage3Title: String
    val onbPage3Desc: String
    val onbPage4Title: String
    val onbPage4Desc: String
    val onbPage5Title: String
    val onbPage5Desc: String
    val onbPage6Title: String
    val onbPage6Desc: String
    val onbPage7Title: String
    val onbPage7Desc: String

    val mlKitDownloadChannelName: String
    val mlKitDownloadNotifTitle: (String) -> String
    val mlKitDownloadNotifText: String
    val mlKitDownloadToast: String

    // О приложении и лицензии
    val btnAboutApp: String
    val aboutAppTitle: String
    val aboutAppVersion: String
    val aboutAppDesc: String
    val aboutLicensesHeader: String
    val aboutLicensesBody: String

    // Ошибки локальной ИИ-модели
    val aiErrCopy: (String) -> String
    val aiErrModelMissing: String
    val aiErrWrongLanguage: String
    val aiErrAnalysisFailed: String
}
object RuStrings : AppStrings {
    override val navLibrary = "Библиотека"
    override val navReader = "Текущая книга"
    override val navFavorites = "Избранное"
    override val navBookmarks = "Закладки"
    override val navSettings = "Настройки"
    override val navTheme = "Тема"
    override val close = "Закрыть"
    override val cancel = "Отмена"
    override val done = "Готово"
    override val delete = "Удалить"
    override val ok = "Ок"
    override val exitTitle = "Выход из приложения"
    override val exitMessage = "Вы действительно хотите закрыть читалку?"
    override val exitConfirm = "Выйти"
    override val exitStay = "Остаться"

    override val libraryTitle = "Мои книги"
    override val libraryAddBook = "Книга"
    override val libraryLoading = "Загрузка..."
    override val libraryAddAudioBook = "Добавить аудиокнигу"
    override val libraryHintNormal =
        "Нажмите на обложку для инфо • Удерживайте для сортировки/удаления"
    override val libraryHintEdit = "Стрелки меняют порядок • Нажмите для выделения"
    override val libraryEmpty = "Библиотека пуста.\nНажмите «Книга», чтобы загрузить файл."
    override val selectedCount: (Int) -> String = { "Выбрано: $it" }
    override val bookInfoTitle = "О книге"
    override val authorPrefix: (String) -> String = { "Автор: $it" }
    override val authorUnknown = "Автор: не указан"
    override val narratorPrefix: (String) -> String = { "Читает: $it" }
    override val tapCoverToChange = "Нажмите на обложку, чтобы сменить"
    override val coverUpdated = "Обложка обновлена"
    override val pdfSpacingTitle = "Порог пробелов (PDF)"
    override val pdfWordsStick = "Слипаются слова"
    override val pdfWordsSplit = "Рвутся на буквы"
    override val pdfApplyReparse = "Применить к книге"
    override val pdfReparsing = "Пересборка..."
    override val pdfReparsedToast = "Текст PDF пересобран"
    override val attachAudio = "Прикрепить аудио"
    override val attachedAudioCount: (Int) -> String = { "Аудиокнига ($it трек.)" }
    override val actionRead = "Читать"
    override val actionListen = "Слушать"
    override val dupBookTitle = "Книга уже есть в библиотеке"
    override val dupBookOpen = "Открыть"
    override val dupBookReplace = "Заменить"
    override val addAudioDialogTitle = "Добавить аудиокнигу"
    override val addAudioDialogText =
        "Выберите папку с главами или отдельные аудиофайлы. Название папки станет названием книги."
    override val chooseFolder = "Выбрать папку"
    override val chooseFiles = "Выбрать файлы"

    override val noBookOpen = "Нет открытой книги.\nВыберите или загрузите книгу в библиотеке."
    override val toBookmarks = "В закладки"
    override val tocTitle = "Оглавление"
    override val tocEmpty = "В этой книге оглавление не найдено."
    override val tocBeginning = "В начало книги"
    override val tocBackToPage = "Вернуться к странице"
    override val searchPlaceholder = "Найти в книге..."
    override val btnTranslate = "Перевести"
    override val btnCopy = "Копировать"
    override val copiedToast = "Скопировано"
    override val savedToBookmarksToast = "Фрагмент сохранён в закладки"
    override val anchorSetToast = "Закладка места установлена"
    override val anchorMovedToast = "Закладка места передвинута"
    override val anchorRemovedToast = "Закладка места снята"

    override val translating = "Перевод..."
    override val sourcePrefix: (String) -> String = { "Источник: $it" }
    override val translationHeader = "ПЕРЕВОД НА РУССКИЙ"
    override val translationHeaderEn = "ПЕРЕВОД НА АНГЛИЙСКИЙ (ИЗ СЛОВАРЯ)"
    override val tapToReveal = "Нажмите, чтобы показать перевод"
    override val nativeDefHeader = "ТОЛКОВЫЙ СЛОВАРЬ (ОРИГИНАЛ)"
    override val analysisHeader = "РАЗБОР И ТОНКОСТИ"
    override val moreEllipsis = "Ещё…"
    override val collapse = "Свернуть"
    override val translateWholeSentence = "Перевести всё предложение"

    override val favoritesTitle = "Избранные слова"
    override val bookmarksTitle = "Закладки"
    override val bookmarksHintNormal = "Нажмите для перехода • Удерживайте для удаления"
    override val bookmarksHintEdit = "Нажмите на закладки, чтобы выделить ещё"
    override val filterAll: (Int) -> String = { "Все ($it)" }
    override val filterByLang = "По языку"
    override val filterByBook = "По книге"
    override val favoritesEmpty =
        "Список пуст.\nНажимайте на слова при чтении, чтобы добавить их сюда."
    override val bookmarksEmpty =
        "Закладок пока нет.\nУдерживайте палец на слове при чтении, выделите фрагмент и нажмите «В закладки»."
    override val exportBtn = "Экспорт"
    override val exportWordsTitle: (Int) -> String = { "Экспорт слов ($it)" }
    override val exportBookmarksTitle: (Int) -> String = { "Экспорт закладок ($it)" }
    override val exportStepSource = "1. Источник:"
    override val exportStepPeriod = "2. Период добавления:"
    override val exportStepSelect: (Int) -> String = { "3. Отбор ($it найдено):" }
    override val exportStepFormat = "4. Формат:"
    override val periodAllTime = "Всё время"
    override val period24h = "24 ч"
    override val period7d = "7 дней"
    override val period30d = "30 дней"
    override val selectWholeList: (Int) -> String = { "Весь список ($it)" }
    override val selectManually = "Выбрать вручную"
    override val selectAll = "Выбрать все"
    override val deselectAll = "Снять все"
    override val saveToFile = "В файл"
    override val shareBtn = "Поделиться"

    override val audioPlayerTitle = "Аудиоплеер"
    override val tabThisBook = "Эта книга"
    override val tabGlobalAudio = "Общая"
    override val tabTtsText = "Текст (TTS)"
    override val addFilesBtn = "+ Файлы"
    override val addFolderBtn = "+ Папка"
    override val sortByNameDesc = "Сортировать по имени"
    override val clearListDesc = "Очистить список"
    override val scanningAudio = "Сканирование аудио..."
    override val audioListEmpty = "Список пуст.\nНажмите «+ Файлы» или выберите целую «+ Папку»."
    override val ttsProgressLabel = "Прогресс озвучки"
    override val fromCurrentPage = "С текущей страницы"
    override val audioAnchorReturnToast = "Возврат к закладке"
    override val audioAnchorRemovedToast = "Аудиозакладка снята"

    override val settingsTitle = "Настройки"
    override val uiLanguageLabel = "Язык интерфейса"
    override val secScreenTitle = "Экран и шрифт"
    override val switchSerif = "Шрифт с засечками"
    override val pageBgLabel = "Фон страницы"
    override val dayModeOnly = "Только в дневном режиме"
    override val bgPaper = "Бумага"
    override val bgParchment = "Пергамент"
    override val bgCream = "Крем"
    override val bgMint = "Мята"
    override val bgCustom = "Свой"
    override val bgCustomHint = "Удерживайте кружок «Свой», чтобы загрузить другое фото"
    override val bgVeilLabel = "Вуаль"
    override val switchLightTextOnPhoto = "Светлый текст поверх фото"
    override val secReadingTitle = "Чтение и управление"
    override val switchVolumeTurn = "Листать кнопками громкости"
    override val switchScrollMode = "Режим свитка (вертикальная прокрутка)"
    override val switchDragSelection = "Выделение протягиванием (вместо курсоров)"
    override val switchTranslateOnTap = "Перевод при каждом нажатии"
    override val switchAutoHideTrans = "Автоматически убирать перевод"
    override val switchOpenLastBook = "Открывать последнюю книгу при запуске"
    override val secAudioTitle = "Озвучка и транскрипция"
    override val switchTtsEnabled = "Озвучивание (TTS)"
    override val switchShowTranscription = "Транскрипция / Пиньинь"
    override val btnGlobalAudio = "Аудиоплеер и общая музыка"
    override val btnTtsVoices = "Выбор голоса TTS"
    override val switchKeepAudioAcrossBooks = "Не останавливать аудиокнигу при смене книги"
    override val secDictTitle = "Словари и Избранное"
    override val btnAddDict = "Добавить словарь"
    override val btnClear = "Очистить"
    override val switchAutoTransDict = "Автоперевод словаря на русский"
    override val switchAutoAddWords = "Автодобавление переводимых слов"
    override val backupSectionTitle = "Резервная копия данных (JSON)"
    override val backupSectionDesc =
        "Сохраняет настройки, избранные слова, закладки и прогресс чтения всех книг."
    override val btnSaveBackup = "Сохранить"
    override val btnRestoreBackup = "Восстановить"
    override val secAiTitle = "Переводчики и ИИ"
    override val switchMlKit = "Нейропереводчик Google (ML Kit)"
    override val switchOnlinePhrase = "Онлайн-перевод фраз (интернет)"
    override val switchLiteraryStyle = "Художественный стиль ИИ-перевода"
    override val aiIdleTimeoutLabel = "Автовыгрузка ИИ при простое"
    override val neverLabel = "Никогда"
    override val btnChooseModel = "Выбрать модель"
    override val voicesDialogTitle = "Голоса озвучки (TTS)"
    override val voiceSystemDefault = "Системный по умолчанию"
    override val onlineConsentTitle = "Разрешить онлайн-перевод?"
    override val onlineConsentText =
        "При включении этой опции выделенные фразы и предложения будут отправляться по сети в сервис перевода. Одиночные слова, словари, озвучка и локальный ИИ по-прежнему работают 100% офлайн."
    override val onlineConsentAllow = "Разрешить"
    override val onlineConsentDeny = "Оставить офлайн"

    override val gmsMissingTitle = "Сервисы Google не найдены"
    override val gmsMissingText =
        "На этом устройстве недоступны Google Play Services (GMS). Вшитые словари, озвучка и локальная ИИ-модель работают полностью, а нейропереводчик Google ML Kit автоматически отключён."
    override val gotIt = "Понятно"
    override val dupBookText: (String, Int) -> String = { title, pct -> "«$title» уже добавлена (прочитано $pct%). Открыть её или заменить файл и поднять наверх?" }
    override val wordsLoadedToast: (Int) -> String = { "Загружено слов: $it" }
    override val aiModelImportedToast: (Long) -> String = { "Модель подключена ($it МБ). Исходный файл из «Загрузок» можно удалить." }
    override val aiModelImportErrorToast = "Ошибка загрузки файла модели"
    override val backupSavedToast = "Резервная копия сохранена"
    override val backupSaveErrorToast = "Ошибка сохранения копии"
    override val backupRestoredToast: (Int, Int, Int, Int) -> String = { w, b, m, q -> "Восстановлено: слов +$w, закладок +$b, книг $m (в ожидании $q)" }
    override val backupInvalidToast = "Неверный или повреждённый файл копии"
    override val bgImageErrorToast = "Не удалось загрузить изображение"

    override val secScreenSubtitle: (Int, Boolean) -> String = { size, serif -> "$size sp • ${if (serif) "с засечками" else "без засечек"}" }
    override val customBgDesc = "Свой фон"
    override val secReadingSubtitle: (Boolean) -> String = { drag -> if (drag) "Выделение протягиванием" else "Выделение курсорами" }
    override val secAudioSubtitle: (Boolean) -> String = { tts -> if (tts) "TTS включён" else "TTS выключен" }
    override val secDictSubtitle: (Int, Int) -> String = { pre, usr -> "Вшито: $pre • Своих: $usr" }
    override val dictFormatHint =
        "Формат: слово [Tab] транскрипция [Tab] смысл [Tab] перевод или CC-CEDICT"
    override val dictReimportBanner =
        "Парсер словарей обновлён — свои файлы можно перезалить для новых функций."
    override val importingBtn = "Импорт..."
    override val userDictClearedToast = "Пользовательская база очищена"
    override val secAiSubtitle: (Boolean, Long, Boolean) -> String = { online, aiMb, mlKit ->
            val mode = when {
                online -> "Онлайн фразы"
                aiMb > 0 -> "ИИ ($aiMb МБ)"
                else -> "Офлайн"
            }
            "$mode • ML Kit: ${if (mlKit) "вкл" else "выкл"}"
        }
    override val gmsNotSupportedToast =
        "Сервисы Google не найдены или не поддерживаются на этом устройстве"
    override val minutesShort: (Int) -> String = { "$it мин" }
    override val minUnit = "мин"
    override val localAiTitle: (Long) -> String = { aiMb -> if (aiMb > 0) "Локальная ИИ-модель ($aiMb МБ)" else "Локальная ИИ-модель" }
    override val localAiDesc =
        "Формат .litertlm (Gemma / Qwen). После импорта исходник из «Загрузок» можно удалить."
    override val copyingBtn = "Копирование..."
    override val expandDesc = "Развернуть"
    override val collapseDesc = "Свернуть"
    override val noVoicesForLangHint =
        "Для этого языка в системе пока не найдены отдельные голоса (используется голос по умолчанию или нужно скачать языковой пакет в настройках синтеза речи Android)."
    override val previewVoiceDesc = "Прослушать"
    override val voiceQualityNet = "сеть"
    override val voiceQualityOffline = "офлайн"
    override val voiceItemLabel: (Int, String, String) -> String = { idx, region, quality -> "Голос $idx ($region • $quality)" }

    override val exitEditModeDesc = "Выйти из режима"
    override val coverDesc = "Обложка"
    override val chooseCoverDesc = "Выбрать обложку"
    override val audioBookMetaFormat: (Int) -> String = { count -> "Формат: AUDIO • Треков в книге: $count" }
    override val textBookMetaFormat: (String, Int) -> String = { fmt, chCount -> "Формат: $fmt • Глав в оглавлении: $chCount" }
    override val audioProgressLabel: (Int) -> String = { "Прогресс прослушивания: $it%" }
    override val readingProgressLabel: (Int) -> String = { "Прогресс чтения: $it%" }
    override val pdfReimportRequiredToast = "Переимпортируйте PDF один раз, чтобы настроить пробелы"
    override val moveUpDesc = "Выше"
    override val moveDownDesc = "Ниже"
    override val selectItemDesc = "Выделить"
    override val bookmarksSavedToast = "Закладки сохранены"
    override val fileSavedToast = "Файл сохранён"
    override val fileSaveErrorToast = "Ошибка сохранения файла"
    override val exportSelectedDesc = "Экспорт выбранных"
    override val deletedBookTag: (String) -> String = { "$it (удалена)" }
    override val shareBookmarksChooser = "Поделиться закладками"
    override val shareWordsChooser = "Поделиться словами"
    override val sourceAllChip = "Все"
    override val speakDesc = "Озвучить"

    override val errNoFileName = "Не удалось получить имя файла"
    override val errNoExtension = "без расширения"
    override val errUnsupportedFormat: (String) -> String = { ext -> "Формат $ext не поддерживается. Выберите .epub, .fb2, .pdf или .txt" }
    override val errPasswordProtected = "Файл защищён паролем или шифрованием"
    override val errCorruptedArchive = "Архив книги повреждён или не скачан до конца"
    override val errOpenFileFailed: (String) -> String = { cls -> "Не удалось открыть файл ($cls)" }
    override val errPdfNoTextLayer = "В этом PDF нет текстового слоя (это скан или картинки)"
    override val errEpubNoText = "В EPUB не найден текст (возможно, файл защищён DRM или повреждён)"
    override val errEmptyOrEncoding = "Файл пуст или имеет неподдерживаемую кодировку"
    override val defaultAudioBookTitle = "Аудиокнига"
    override val bookFileNotFound = "Файл книги не найден."

    override val tracksAddedToast: (Int) -> String = { "Добавлено треков: $it" }
    override val folderTracksAddedToast: (Int) -> String = { "Из папки добавлено файлов: $it" }
    override val noAudioInFolderToast = "Аудиофайлов в папке не найдено"
    override val sortedByNameToast = "Отсортировано по имени"
    override val removeTrackDesc = "Убрать"
    override val prevSentenceDesc = "Предыдущее предложение"
    override val nextSentenceDesc = "Следующее предложение"
    override val stopDesc = "Остановить"
    override val readAloudDesc = "Читать вслух"
    override val ttsSpeedChip: (String) -> String = { "Скорость $it" }
    override val ttsMovedToPageToast = "Позиция чтения перенесена на текущую страницу"
    override val prevTrackDesc = "Предыдущий"
    override val nextTrackDesc = "Следующий"
    override val pauseDesc = "Пауза"
    override val playDesc = "Воспроизвести"
    override val randomChip = "Рандом"
    override val dupTracksTitle: (Int) -> String = { "Найдены повторы ($it)" }
    override val dupTracksText =
        "Часть выбранных треков уже есть в списке (дубли пропущены). Выстроить весь плейлист по имени или оставить текущий порядок?"
    override val sortByNameAZ = "По имени (А–Я)"
    override val keepAsIs = "Оставить как есть"

    override val rewind15Desc = "-15 сек"
    override val forward15Desc = "+15 сек"
    override val audioBookNotSelected = "Аудиокнига не выбрана."
    override val noTracksLabel = "Нет треков"
    override val narratedByShort: (String) -> String = { "чит. $it" }
    override val sortAZDesc = "Сортировать А–Я"
    override val audioChaptersEmpty = "Список глав пуст.\nДобавьте аудиофайлы или папку."
    override val audioAnchorDesc = "Закладка в аудио"
    override val audioAnchorSetToast: (Int, String) -> String = { trackNum, time -> "Закладка: $trackNum трек • $time" }
    override val repeatOff = "Без повтора"
    override val repeatAll = "Повтор списка"
    override val repeatOne = "Повтор трека"
    override val defaultTrackTitle: (Int) -> String = { "Трек $it" }
    override val defaultAudioTrackName = "Аудиотрек"

    override val searchBookDesc = "Поиск по книге"
    override val audioHoldForPlayerDesc = "Аудио (удерживайте для плеера)"
    override val speakHoldForAutoReadDesc = "Озвучить (удерживайте для авточтения)"
    override val clearSelectionDesc = "Снять выделение"
    override val closeSearchDesc = "Закрыть поиск"
    override val illustrationDesc = "Иллюстрация"
    override val exitFullscreenDesc = "Выйти из полноэкранного режима"
    override val fullscreenHintToast = "Нажмите на линию справа или сведите два пальца для выхода"
    override val anchorFirstHintToast =
        "Место закреплено. Нажмите на флажок, чтобы вернуться сюда или снять его"
    override val analyzePhraseDesc = "Разбор фразы"
    override val altTranslationDesc = "Другой вариант перевода"
    override val addToFavoritesDesc = "В избранное"
    override val detectedPhraseLabel: (String) -> String = { "Фраза: «$it»" }
    override val showTranslationDesc = "Показать перевод"
    override val hideTranslationDesc = "Скрыть перевод"
    override val ttsNotifDefaultTitle = "Чтение вслух"
    override val ttsNotifStatusReading = "Чтение вслух"
    override val ttsNotifStatusPaused = "На паузе"
    override val ttsChannelName = "Чтение книги вслух (TTS)"
    override val ttsChannelDesc = "Управление фоновой озвучкой текста"
    override val noAudioFilesFoundToast = "Аудиофайлы в папке не найдены"
    override val failedLoadAudioToast = "Не удалось загрузить аудиофайлы"
    override val audioBookTimeSummary: (String, String, String) -> String = { elapsed, left, total ->
        "Прошло: $elapsed • Осталось: $left (Всего: $total)"
    }
    override val timeHoursMinutes: (Long, Long) -> String = { h, m -> "$h ч $m мин" }
    override val timeMinutesOnly: (Long) -> String = { m -> "$m мин" }

    override val btnHelpOnboarding = "Справка и обзор возможностей"
    override val onboardingSkip = "Пропустить"
    override val onboardingNext = "Далее"
    override val onboardingStart = "Начать чтение"
    override val onbPage1Title = "Ваша офлайн-библиотека"
    override val onbPage1Desc = "Загружайте книги в форматах EPUB, FB2, PDF, TXT и аудиокниги. Читайте постранично или свитком, настраивайте шрифт, фон страницы, полноэкранный режим и ставьте закладку-якорь на важное место."
    override val onbPage2Title = "Перевод по нажатию и словари"
    override val onbPage2Desc = "Коснитесь любого слова в тексте, чтобы увидеть транскрипцию (или пиньинь с тонами), толковый словарь и перевод. Удерживайте палец, чтобы выделить фразу, сохранить цитату в закладки или озвучить."
    override val onbPage3Title = "Локальный ИИ и разбор тонкостей"
    override val onbPage3Desc = "Литературный перевод фраз и кнопка разбора грамматики и идиом работают через единую локальную нейросеть (.litertlm), подключаемую в Настройках (скорость зависит от объёма модели и мощности телефона). Также встроен офлайн-переводчик Google ML Kit — при самом первом переводе он однократно скачивает языковой пакет (~30 МБ) и далее работает без сети."
    override val onbPage4Title = "Аудиокниги, озвучка и Anki"
    override val onbPage4Desc = "Слушайте аудиокниги или фоновую озвучку текста (TTS) с управлением из шторки и выбором голосов (EN, ZH, RU, DE, JA). Выгружайте сохранённые слова в Anki, CSV и TXT или делайте полную резервную копию."
    override val onbPage5Title = "Полноэкранный режим и жесты"
    override val onbPage5Desc = "Сведите или разведите два пальца (щипок) или удерживайте счётчик страниц, чтобы скрыть панели. В полноэкранном режиме нажмите на тонкую полоску справа для вызова быстрого меню, а в Настройках можно включить листание кнопками громкости."
    override val onbPage6Title = "Закладки-якоря в тексте и аудио"
    override val onbPage6Desc = "Удерживайте кнопку «В закладки» при чтении, чтобы поставить перетаскиваемый флажок-якорь на текущую страницу — удобно, если нужно заглянуть вперёд или в оглавление. В аудиокниге такой же флажок запоминает точную секунду главы."
    override val onbPage7Title = "Темы, свой фон и бэкап"
    override val onbPage7Desc = "Выбирайте бумажные оттенки или загрузите своё фото в теме «Свой» — верхняя панель сама подстроится под его цвет. В Настройках также можно настроить порог пробелов для PDF и сохранить полную резервную копию в JSON."

    override val mlKitDownloadChannelName = "Загрузка языковых пакетов"
    override val mlKitDownloadNotifTitle = { langCode: String -> "Загрузка офлайн-словаря ML Kit ($langCode)..." }
    override val mlKitDownloadNotifText = "Разовая загрузка (~30 МБ). Далее перевод будет работать без сети."
    override val mlKitDownloadToast = "Скачивается офлайн-пакет ML Kit (~30 МБ)..."

    override val btnAboutApp = "О приложении и лицензии"
    override val aboutAppTitle = "PaperReader"
    override val aboutAppVersion = "Версия 1.0.0"
    override val aboutAppDesc = "Офлайн-читалка для книг и аудиокниг с цветным пиньинем, встроенными словарями, фоновым озвучиванием (TTS) и локальным ИИ-разбором текста."
    override val aboutLicensesHeader = "Используемые открытые компоненты и словари"
    override val aboutLicensesBody = "• CC-CEDICT (MDBG) — китайско-английский словарь (CC BY-SA 4.0)\n" +
            "• Open English WordNet — английский толковый словарь (CC BY 4.0)\n" +
            "• PdfBox-Android (TomRoush) — чтение и парсинг PDF (Apache License 2.0)\n" +
            "• Google AI Edge LiteRT-LM — локальный запуск языковых моделей (Apache License 2.0)\n" +
            "• Google ML Kit Translate — офлайн-перевод текста (Google APIs Terms of Service)\n" +
            "• AndroidX Media3 & Jetpack Compose — аудиоплеер и интерфейс (Apache License 2.0)"

    override val aiErrCopy = { msg: String -> "Ошибка копирования: $msg" }
    override val aiErrModelMissing = "Файл модели .litertlm не найден"
    override val aiErrWrongLanguage = "Модель вернула ответ не на выбранном языке"
    override val aiErrAnalysisFailed = "Ошибка анализа ИИ"
}

object EnStrings : AppStrings {
    override val navLibrary = "Library"
    override val navReader = "Current Book"
    override val navFavorites = "Favorites"
    override val navBookmarks = "Bookmarks"
    override val navSettings = "Settings"
    override val navTheme = "Theme"
    override val close = "Close"
    override val cancel = "Cancel"
    override val done = "Done"
    override val delete = "Delete"
    override val ok = "OK"
    override val exitTitle = "Exit App"
    override val exitMessage = "Do you really want to close the reader?"
    override val exitConfirm = "Exit"
    override val exitStay = "Stay"

    override val libraryTitle = "My Books"
    override val libraryAddBook = "Book"
    override val libraryLoading = "Loading..."
    override val libraryAddAudioBook = "Add Audiobook"
    override val libraryHintNormal = "Tap cover for info • Hold to reorder or delete"
    override val libraryHintEdit = "Arrows reorder • Tap to select"
    override val libraryEmpty = "Your library is empty.\nTap «Book» to import a file."
    override val selectedCount: (Int) -> String = { "Selected: $it" }
    override val bookInfoTitle = "Book Info"
    override val authorPrefix: (String) -> String = { "Author: $it" }
    override val authorUnknown = "Author: unknown"
    override val narratorPrefix: (String) -> String = { "Narrator: $it" }
    override val tapCoverToChange = "Tap cover to change"
    override val coverUpdated = "Cover updated"
    override val pdfSpacingTitle = "Word spacing threshold (PDF)"
    override val pdfWordsStick = "Words merge"
    override val pdfWordsSplit = "Words split"
    override val pdfApplyReparse = "Apply to book"
    override val pdfReparsing = "Reparsing..."
    override val pdfReparsedToast = "PDF text rebuilt"
    override val attachAudio = "Attach audio"
    override val attachedAudioCount: (Int) -> String = { "Audiobook ($it tracks)" }
    override val actionRead = "Read"
    override val actionListen = "Listen"
    override val dupBookTitle = "Book already in library"
    override val dupBookOpen = "Open"
    override val dupBookReplace = "Replace"
    override val addAudioDialogTitle = "Add Audiobook"
    override val addAudioDialogText =
        "Select a folder with chapters or individual audio files. The folder name will be used as the title."
    override val chooseFolder = "Choose Folder"
    override val chooseFiles = "Choose Files"

    override val noBookOpen = "No book open.\nSelect or import a book in the library."
    override val toBookmarks = "Bookmark"
    override val tocTitle = "Table of Contents"
    override val tocEmpty = "No chapters found in this book."
    override val tocBeginning = "Beginning of book"
    override val tocBackToPage = "Back to page"
    override val searchPlaceholder = "Search in book..."
    override val btnTranslate = "Translate"
    override val btnCopy = "Copy"
    override val copiedToast = "Copied"
    override val savedToBookmarksToast = "Fragment saved to bookmarks"
    override val anchorSetToast = "Reading anchor set"
    override val anchorMovedToast = "Reading anchor moved"
    override val anchorRemovedToast = "Reading anchor removed"

    override val translating = "Translating..."
    override val sourcePrefix: (String) -> String = { "Source: $it" }
    override val translationHeader = "TRANSLATION"
    override val translationHeaderEn = "ENGLISH DEFINITION (DICTIONARY)"
    override val tapToReveal = "Tap to reveal translation"
    override val nativeDefHeader = "MONOLINGUAL DEFINITION"
    override val analysisHeader = "GRAMMAR & NUANCES"
    override val moreEllipsis = "More…"
    override val collapse = "Collapse"
    override val translateWholeSentence = "Translate whole sentence"

    override val favoritesTitle = "Favorite Words"
    override val bookmarksTitle = "Bookmarks"
    override val bookmarksHintNormal = "Tap to jump • Hold to delete"
    override val bookmarksHintEdit = "Tap bookmarks to select more"
    override val filterAll: (Int) -> String = { "All ($it)" }
    override val filterByLang = "By language"
    override val filterByBook = "By book"
    override val favoritesEmpty = "List is empty.\nTap words while reading to save them here."
    override val bookmarksEmpty =
        "No bookmarks yet.\nLong-press a word while reading, select a passage and tap «Bookmark»."
    override val exportBtn = "Export"
    override val exportWordsTitle: (Int) -> String = { "Export Words ($it)" }
    override val exportBookmarksTitle: (Int) -> String = { "Export Bookmarks ($it)" }
    override val exportStepSource = "1. Source:"
    override val exportStepPeriod = "2. Date added:"
    override val exportStepSelect: (Int) -> String = { "3. Selection ($it found):" }
    override val exportStepFormat = "4. Format:"
    override val periodAllTime = "All time"
    override val period24h = "24 h"
    override val period7d = "7 days"
    override val period30d = "30 days"
    override val selectWholeList: (Int) -> String = { "Whole list ($it)" }
    override val selectManually = "Pick manually"
    override val selectAll = "Select all"
    override val deselectAll = "Deselect all"
    override val saveToFile = "Save file"
    override val shareBtn = "Share"

    override val audioPlayerTitle = "Audio Player"
    override val tabThisBook = "This Book"
    override val tabGlobalAudio = "General"
    override val tabTtsText = "Text (TTS)"
    override val addFilesBtn = "+ Files"
    override val addFolderBtn = "+ Folder"
    override val sortByNameDesc = "Sort by name"
    override val clearListDesc = "Clear list"
    override val scanningAudio = "Scanning audio..."
    override val audioListEmpty = "List is empty.\nTap «+ Files» or pick a whole «+ Folder»."
    override val ttsProgressLabel = "TTS Progress"
    override val fromCurrentPage = "From current page"
    override val audioAnchorReturnToast = "Returned to audio bookmark"
    override val audioAnchorRemovedToast = "Audio bookmark removed"

    override val settingsTitle = "Settings"
    override val uiLanguageLabel = "Interface language"
    override val secScreenTitle = "Screen & Font"
    override val switchSerif = "Serif font"
    override val pageBgLabel = "Page background"
    override val dayModeOnly = "Day mode only"
    override val bgPaper = "Paper"
    override val bgParchment = "Parchment"
    override val bgCream = "Cream"
    override val bgMint = "Mint"
    override val bgCustom = "Custom"
    override val bgCustomHint = "Long-press «Custom» to pick another photo"
    override val bgVeilLabel = "Veil"
    override val switchLightTextOnPhoto = "Light text over photo"
    override val secReadingTitle = "Reading & Controls"
    override val switchVolumeTurn = "Turn pages with volume keys"
    override val switchScrollMode = "Scroll mode (vertical scrolling)"
    override val switchDragSelection = "Drag selection (instead of handles)"
    override val switchTranslateOnTap = "Translate on every tap"
    override val switchAutoHideTrans = "Auto-hide translation"
    override val switchOpenLastBook = "Open last book on startup"
    override val secAudioTitle = "Audio & Transcription"
    override val switchTtsEnabled = "Text-to-Speech (TTS)"
    override val switchShowTranscription = "Transcription / Pinyin"
    override val btnGlobalAudio = "Audio player & music"
    override val btnTtsVoices = "TTS voice selection"
    override val switchKeepAudioAcrossBooks = "Keep audiobook playing across books"
    override val secDictTitle = "Dictionaries & Favorites"
    override val btnAddDict = "Add dictionary"
    override val btnClear = "Clear"
    override val switchAutoTransDict = "Auto-translate dictionary entries"
    override val switchAutoAddWords = "Auto-save tapped words"
    override val backupSectionTitle = "Data Backup (JSON)"
    override val backupSectionDesc =
        "Saves settings, favorite words, bookmarks, and reading progress for all books."
    override val btnSaveBackup = "Save"
    override val btnRestoreBackup = "Restore"
    override val secAiTitle = "Translators & AI"
    override val switchMlKit = "Google Neural Translator (ML Kit)"
    override val switchOnlinePhrase = "Online phrase translation (Internet)"
    override val switchLiteraryStyle = "Literary AI translation style"
    override val aiIdleTimeoutLabel = "Unload AI after idle"
    override val neverLabel = "Never"
    override val btnChooseModel = "Select model"
    override val voicesDialogTitle = "TTS Voices"
    override val voiceSystemDefault = "System default"
    override val onlineConsentTitle = "Allow online translation?"
    override val onlineConsentText =
        "When enabled, selected phrases and sentences will be sent online to a translation service. Single words, dictionaries, TTS, and local AI remain 100% offline."
    override val onlineConsentAllow = "Allow"
    override val onlineConsentDeny = "Keep offline"

    override val gmsMissingTitle = "Google Services Not Found"
    override val gmsMissingText =
        "Google Play Services (GMS) are unavailable on this device. Built-in dictionaries, TTS, and local AI work fully, while Google ML Kit translation has been disabled automatically."
    override val gotIt = "Got it"
    override val dupBookText: (String, Int) -> String = { title, pct -> "«$title» is already in your library ($pct% read). Open it or replace the file and move it to the top?" }
    override val wordsLoadedToast: (Int) -> String = { "Words imported: $it" }
    override val aiModelImportedToast: (Long) -> String = { "Model connected ($it MB). You can delete the original file from Downloads." }
    override val aiModelImportErrorToast = "Failed to import model file"
    override val backupSavedToast = "Backup saved"
    override val backupSaveErrorToast = "Failed to save backup"
    override val backupRestoredToast: (Int, Int, Int, Int) -> String = { w, b, m, q -> "Restored: words +$w, bookmarks +$b, books $m (queued $q)" }
    override val backupInvalidToast = "Invalid or corrupted backup file"
    override val bgImageErrorToast = "Failed to load image"

    override val secScreenSubtitle: (Int, Boolean) -> String = { size, serif -> "$size sp • ${if (serif) "serif" else "sans-serif"}" }
    override val customBgDesc = "Custom background"
    override val secReadingSubtitle: (Boolean) -> String = { drag -> if (drag) "Drag selection" else "Cursor handles" }
    override val secAudioSubtitle: (Boolean) -> String = { tts -> if (tts) "TTS enabled" else "TTS disabled" }
    override val secDictSubtitle: (Int, Int) -> String = { pre, usr -> "Built-in: $pre • Custom: $usr" }
    override val dictFormatHint =
        "Format: word [Tab] transcription [Tab] definition [Tab] translation or CC-CEDICT"
    override val dictReimportBanner =
        "Dictionary parser updated — re-import your custom files for new features."
    override val importingBtn = "Importing..."
    override val userDictClearedToast = "Custom dictionary cleared"
    override val secAiSubtitle: (Boolean, Long, Boolean) -> String = { online, aiMb, mlKit ->
            val mode = when {
                online -> "Online phrases"
                aiMb > 0 -> "AI ($aiMb MB)"
                else -> "Offline"
            }
            "$mode • ML Kit: ${if (mlKit) "on" else "off"}"
        }
    override val gmsNotSupportedToast =
        "Google Play Services not found or unsupported on this device"
    override val minutesShort: (Int) -> String = { "$it min" }
    override val minUnit = "min"
    override val localAiTitle: (Long) -> String = { aiMb -> if (aiMb > 0) "Local AI Model ($aiMb MB)" else "Local AI Model" }
    override val localAiDesc =
        "Format .litertlm (Gemma / Qwen). After import, you can delete the source file from Downloads."
    override val copyingBtn = "Copying..."
    override val expandDesc = "Expand"
    override val collapseDesc = "Collapse"
    override val noVoicesForLangHint =
        "No separate voices found for this language (system default will be used, or download voice data in Android TTS settings)."
    override val previewVoiceDesc = "Preview"
    override val voiceQualityNet = "online"
    override val voiceQualityOffline = "offline"
    override val voiceItemLabel: (Int, String, String) -> String = { idx, region, quality -> "Voice $idx ($region • $quality)" }

    override val exitEditModeDesc = "Exit edit mode"
    override val coverDesc = "Cover"
    override val chooseCoverDesc = "Choose cover"
    override val audioBookMetaFormat: (Int) -> String = { count -> "Format: AUDIO • Tracks in book: $count" }
    override val textBookMetaFormat: (String, Int) -> String = { fmt, chCount -> "Format: $fmt • Chapters in TOC: $chCount" }
    override val audioProgressLabel: (Int) -> String = { "Listening progress: $it%" }
    override val readingProgressLabel: (Int) -> String = { "Reading progress: $it%" }
    override val pdfReimportRequiredToast = "Re-import this PDF once to adjust word spacing"
    override val moveUpDesc = "Move up"
    override val moveDownDesc = "Move down"
    override val selectItemDesc = "Select"
    override val bookmarksSavedToast = "Bookmarks saved"
    override val fileSavedToast = "File saved"
    override val fileSaveErrorToast = "Failed to save file"
    override val exportSelectedDesc = "Export selected"
    override val deletedBookTag: (String) -> String = { "$it (deleted)" }
    override val shareBookmarksChooser = "Share bookmarks"
    override val shareWordsChooser = "Share words"
    override val sourceAllChip = "All"
    override val speakDesc = "Speak"

    override val errNoFileName = "Could not retrieve file name"
    override val errNoExtension = "without extension"
    override val errUnsupportedFormat: (String) -> String = { ext -> "Format $ext is not supported. Choose .epub, .fb2, .pdf, or .txt" }
    override val errPasswordProtected = "File is password-protected or encrypted"
    override val errCorruptedArchive = "Book archive is corrupted or incomplete"
    override val errOpenFileFailed: (String) -> String = { cls -> "Failed to open file ($cls)" }
    override val errPdfNoTextLayer = "This PDF has no text layer (it is a scan or images)"
    override val errEpubNoText =
        "No text found in EPUB (the file may be DRM-protected or corrupted)"
    override val errEmptyOrEncoding = "File is empty or uses an unsupported encoding"
    override val defaultAudioBookTitle = "Audiobook"
    override val bookFileNotFound = "Book file not found."

    override val tracksAddedToast: (Int) -> String = { "Tracks added: $it" }
    override val folderTracksAddedToast: (Int) -> String = { "Files added from folder: $it" }
    override val noAudioInFolderToast = "No audio files found in folder"
    override val sortedByNameToast = "Sorted by name"
    override val removeTrackDesc = "Remove"
    override val prevSentenceDesc = "Previous sentence"
    override val nextSentenceDesc = "Next sentence"
    override val stopDesc = "Stop"
    override val readAloudDesc = "Read aloud"
    override val ttsSpeedChip: (String) -> String = { "Speed $it" }
    override val ttsMovedToPageToast = "Reading position moved to current page"
    override val prevTrackDesc = "Previous"
    override val nextTrackDesc = "Next"
    override val pauseDesc = "Pause"
    override val playDesc = "Play"
    override val randomChip = "Shuffle"
    override val dupTracksTitle: (Int) -> String = { "Duplicates found ($it)" }
    override val dupTracksText =
        "Some selected tracks are already in the list (duplicates skipped). Sort the entire playlist by name or keep the current order?"
    override val sortByNameAZ = "By name (A–Z)"
    override val keepAsIs = "Keep as is"

    override val rewind15Desc = "-15 sec"
    override val forward15Desc = "+15 sec"
    override val audioBookNotSelected = "No audiobook selected."
    override val noTracksLabel = "No tracks"
    override val narratedByShort: (String) -> String = { "narr. $it" }
    override val sortAZDesc = "Sort A–Z"
    override val audioChaptersEmpty = "Chapter list is empty.\nAdd audio files or a folder."
    override val audioAnchorDesc = "Audio bookmark"
    override val audioAnchorSetToast: (Int, String) -> String = { trackNum, time -> "Bookmark: track $trackNum • $time" }
    override val repeatOff = "No repeat"
    override val repeatAll = "Repeat list"
    override val repeatOne = "Repeat track"
    override val defaultTrackTitle: (Int) -> String = { "Track $it" }
    override val defaultAudioTrackName = "Audio track"

    override val searchBookDesc = "Search in book"
    override val audioHoldForPlayerDesc = "Audio (hold for player)"
    override val speakHoldForAutoReadDesc = "Speak (hold for auto-read)"
    override val clearSelectionDesc = "Clear selection"
    override val closeSearchDesc = "Close search"
    override val illustrationDesc = "Illustration"
    override val exitFullscreenDesc = "Exit fullscreen mode"
    override val fullscreenHintToast = "Tap the side line or pinch in to exit"
    override val anchorFirstHintToast = "Position pinned. Tap the flag to return here or remove it"
    override val analyzePhraseDesc = "Analyze phrase"
    override val altTranslationDesc = "Alternative translation"
    override val addToFavoritesDesc = "Add to favorites"
    override val detectedPhraseLabel: (String) -> String = { "Phrase: «$it»" }
    override val showTranslationDesc = "Show translation"
    override val hideTranslationDesc = "Hide translation"
    override val ttsNotifDefaultTitle = "Read Aloud"
    override val ttsNotifStatusReading = "Reading aloud"
    override val ttsNotifStatusPaused = "Paused"
    override val ttsChannelName = "Book Read Aloud (TTS)"
    override val ttsChannelDesc = "Background text-to-speech playback controls"
    override val noAudioFilesFoundToast = "No audio files found in folder"
    override val failedLoadAudioToast = "Failed to load audio files"
    override val audioBookTimeSummary: (String, String, String) -> String = { elapsed, left, total ->
        "Elapsed: $elapsed • Left: $left (Total: $total)"
    }
    override val timeHoursMinutes: (Long, Long) -> String = { h, m -> "${h}h ${m}m" }
    override val timeMinutesOnly: (Long) -> String = { m -> "${m}m" }

    override val btnHelpOnboarding = "Help & Feature Guide"
    override val onboardingSkip = "Skip"
    override val onboardingNext = "Next"
    override val onboardingStart = "Start Reading"
    override val onbPage1Title = "Your Offline Library"
    override val onbPage1Desc = "Import books in EPUB, FB2, PDF, TXT, and audiobooks. Read page-by-page or in scroll mode, customize fonts, page backgrounds, fullscreen mode, and pin a reading anchor to return to key passages."
    override val onbPage2Title = "Instant Tap Translation"
    override val onbPage2Desc = "Tap any word to see its transcription (or color-coded Pinyin), monolingual definition, and translation. Long-press to select phrases, save quotes to bookmarks, or listen aloud."
    override val onbPage3Title = "Local AI & Grammar Insights"
    override val onbPage3Desc = "Literary phrase translation and the grammar & idiom breakdown button are powered by a single on-device AI model (.litertlm) configured in Settings (speed depends on model size and device hardware). Built-in Google ML Kit also downloads a one-time offline language pack (~30 MB) on first translation and works offline afterward."
    override val onbPage4Title = "Audiobooks, TTS & Anki Export"
    override val onbPage4Desc = "Listen to audiobooks or background text-to-speech with lockscreen controls and custom voices (EN, ZH, RU, DE, JA). Export saved vocabulary to Anki, CSV, and TXT or create full JSON backups."
    override val onbPage5Title = "Fullscreen Mode & Gestures"
    override val onbPage5Desc = "Pinch the screen or long-press the page counter to hide all bars. Tap the subtle edge pill on the right to summon quick controls, and enable volume-button page turning in Settings."
    override val onbPage6Title = "Text & Audio Reading Anchors"
    override val onbPage6Desc = "Long-press the Bookmark button while reading to pin a draggable flag to your current spot before jumping elsewhere. In audiobooks, the bookmark button pins the exact second of a chapter."
    override val onbPage7Title = "Themes, Custom Photo & Backup"
    override val onbPage7Desc = "Pick paper tints or upload your own wallpaper in the «Custom» theme—the top bar adapts its color automatically. You can also fine-tune PDF word spacing and export full JSON backups in Settings."

    override val mlKitDownloadChannelName = "Language Pack Downloads"
    override val mlKitDownloadNotifTitle = { langCode: String -> "Downloading ML Kit offline pack ($langCode)..." }
    override val mlKitDownloadNotifText = "One-time download (~30 MB). Translation will work offline afterward."
    override val mlKitDownloadToast = "Downloading offline ML Kit pack (~30 MB)..."

    override val btnAboutApp = "About & Open Source Licenses"
    override val aboutAppTitle = "PaperReader"
    override val aboutAppVersion = "Version 1.0.0"
    override val aboutAppDesc = "Offline-first book and audiobook reader with color-coded Pinyin, built-in dictionaries, background TTS read-aloud, and on-device AI grammar insights."
    override val aboutLicensesHeader = "Open Source Components & Dictionaries"
    override val aboutLicensesBody = "• CC-CEDICT (MDBG) — Chinese-English Dictionary (CC BY-SA 4.0)\n" +
            "• Open English WordNet — English Lexical Database (CC BY 4.0)\n" +
            "• PdfBox-Android (TomRoush) — PDF parsing engine (Apache License 2.0)\n" +
            "• Google AI Edge LiteRT-LM — On-device LLM inference (Apache License 2.0)\n" +
            "• Google ML Kit Translate — Offline text translation (Google APIs Terms of Service)\n" +
            "• AndroidX Media3 & Jetpack Compose — Audio playback & UI (Apache License 2.0)"

    override val aiErrCopy = { msg: String -> "Copy error: $msg" }
    override val aiErrModelMissing = "Model file .litertlm not found"
    override val aiErrWrongLanguage = "Model returned a response in the wrong language"
    override val aiErrAnalysisFailed = "AI analysis error"
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { RuStrings }

fun getStringsForCode(code: String): AppStrings =
    if (code.equals("EN", ignoreCase = true)) EnStrings else RuStrings

fun getCurrentAppStrings(context: Context): AppStrings {
    val langCode = context.getSharedPreferences(AppConfig.PREFS_SETTINGS, Context.MODE_PRIVATE)
        .getString("uiLanguage", "RU") ?: "RU"
    return getStringsForCode(langCode)
}
