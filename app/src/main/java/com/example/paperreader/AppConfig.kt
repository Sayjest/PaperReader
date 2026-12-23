package com.example.paperreader

import java.util.Locale

object AppConfig {
    // Имена SharedPreferences
    const val PREFS_SETTINGS = "paper_reader_settings"
    const val PREFS_BOOKS = "paper_reader_books"
    const val PREFS_FAVORITES = "paper_reader_favorites"
    const val PREFS_BOOKMARKS = "paper_reader_bookmarks"
    const val PREFS_AUDIO = "paper_reader_audio"
    const val PREFS_TTS = "paper_reader_tts_pos"
    const val PREFS_DB_META = "paper_reader_db_meta"
    const val PREFS_HINTS = "paper_reader_hints"

    // Версии и лимиты
    const val PAGE_CACHE_VERSION = "v13"
    const val MAX_COVER_DIMENSION_PX = 600
    const val COVER_JPEG_QUALITY = 85
    const val AI_MIN_MODEL_BYTES = 50_000_000L
    const val ONLINE_TRANSLATE_TIMEOUT_MS = 5500
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
