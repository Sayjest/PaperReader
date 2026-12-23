package com.example.paperreader.audio

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.example.paperreader.reader.BookManager
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BookAudioService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()

        // Включаем точную перемотку для MP3 с переменным битрейтом (VBR) без Xing-заголовка
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this, extractorsFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}

object BookAudioPlayerController {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var appContext: Context? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var progressJob: Job? = null

    var activeScopeId by mutableStateOf(AudioPlaylistManager.GLOBAL_SCOPE_ID)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var currentTrackIndex by mutableIntStateOf(0)
        private set
    var currentPositionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var playbackSpeed by mutableFloatStateOf(1.0f)
        private set
    var repeatMode by mutableStateOf(AudioRepeatMode.OFF)
        private set
    var shuffleEnabled by mutableStateOf(false)
        private set
    var tracks by mutableStateOf<List<AudioTrackItem>>(emptyList())
        private set

    fun init(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val sessionToken = SessionToken(ctx, ComponentName(ctx, BookAudioService::class.java))
        val future = MediaController.Builder(ctx, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val ctrl = future.get()
                controller = ctrl
                attachPlayerListener(ctrl)
                // Если экран книги уже запросил загрузку до подключения сервиса — подгружаем треки с сохранённой позиции
                if (activeScopeId != AudioPlaylistManager.GLOBAL_SCOPE_ID || tracks.isNotEmpty()) {
                    loadScopeIntoPlayer(ctx, activeScopeId, autoPlay = false)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, MoreExecutors.directExecutor())
    }

    private fun attachPlayerListener(ctrl: MediaController) {
        ctrl.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) startProgressTicker() else {
                    stopProgressTicker()
                    persistCurrentPosition()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentTrackIndex = ctrl.currentMediaItemIndex.coerceAtLeast(0)
                durationMs = ctrl.duration.coerceAtLeast(0L)
                persistCurrentPosition()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    durationMs = ctrl.duration.coerceAtLeast(0L)
                }
            }
        })
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var ticks = 0
            while (true) {
                val ctrl = controller
                if (ctrl != null && ctrl.isPlaying) {
                    currentPositionMs = ctrl.currentPosition.coerceAtLeast(0L)
                    durationMs = ctrl.duration.coerceAtLeast(0L)
                    currentTrackIndex = ctrl.currentMediaItemIndex.coerceAtLeast(0)
                    ticks++
                    if (ticks % 3 == 0) {
                        persistCurrentPosition()
                    }
                }
                delay(500L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    fun persistCurrentPosition() {
        val ctx = appContext ?: return
        val ctrl = controller ?: return
        if (tracks.isEmpty() || ctrl.mediaItemCount == 0 || ctrl.playbackState == Player.STATE_IDLE) return
        val idx = ctrl.currentMediaItemIndex.coerceIn(0, tracks.lastIndex)
        val pos = ctrl.currentPosition.coerceAtLeast(0L)
        val saved = AudioPlaylistManager.loadState(ctx, activeScopeId)
        AudioPlaylistManager.saveState(
            ctx,
            activeScopeId,
            saved.copy(
                currentIndex = idx,
                positionMs = pos,
                speed = playbackSpeed,
                repeatMode = repeatMode,
                shuffleEnabled = shuffleEnabled
            )
        )
    }

    fun onBookOpened(context: Context, newBookId: String, keepPlayingAcrossBooks: Boolean = false) {
        init(context)
        val ctrl = controller
        val hasLoadedItems = ctrl != null && ctrl.mediaItemCount > 0
        if (activeScopeId == newBookId && hasLoadedItems) return

        if (activeScopeId != AudioPlaylistManager.GLOBAL_SCOPE_ID && activeScopeId != newBookId) {
            if (isPlaying && keepPlayingAcrossBooks) return
            ctrl?.pause()
            persistCurrentPosition()
        }

        val newBookTracks = AudioPlaylistManager.loadState(context, newBookId).tracks
        if (newBookTracks.isNotEmpty()) {
            loadScopeIntoPlayer(context, newBookId, autoPlay = false)
        } else if (!isPlaying) {
            activeScopeId = AudioPlaylistManager.GLOBAL_SCOPE_ID
            tracks = emptyList()
            currentTrackIndex = 0
            currentPositionMs = 0L
            durationMs = 0L
            ctrl?.stop()
            ctrl?.clearMediaItems()
        }
    }

    fun loadScopeIntoPlayer(context: Context, scopeId: String, autoPlay: Boolean = false) {
        init(context)
        val ctx = context.applicationContext
        if (activeScopeId != scopeId && controller != null && tracks.isNotEmpty()) {
            persistCurrentPosition()
        }
        activeScopeId = scopeId
        val st = AudioPlaylistManager.loadState(ctx, scopeId)
        tracks = st.tracks
        currentTrackIndex = st.currentIndex
        currentPositionMs = st.positionMs
        playbackSpeed = st.speed
        repeatMode = st.repeatMode
        shuffleEnabled = st.shuffleEnabled

        val ctrl = controller ?: return
        if (st.tracks.isEmpty()) {
            ctrl.stop()
            ctrl.clearMediaItems()
            currentTrackIndex = 0
            currentPositionMs = 0L
            durationMs = 0L
            isPlaying = false
            return
        }

        val bookObj = if (scopeId != AudioPlaylistManager.GLOBAL_SCOPE_ID) {
            BookManager.getBooks(ctx).firstOrNull { it.id == scopeId }
        } else null
        val bookCoverFile = bookObj?.let { BookManager.getBookCoverFile(ctx, it.id) }
        val bookCoverBytes = bookCoverFile?.let {
            try { it.readBytes() } catch (_: Exception) { null }
        }

        val mediaItems = st.tracks.map { t ->
            val trackUri = Uri.parse(t.uriString)
            val artBytes = bookCoverBytes ?: extractEmbeddedCoverBytes(ctx, trackUri)
            val metaBuilder = MediaMetadata.Builder()
                .setTitle(t.title)
                .apply {
                    if (bookObj != null) {
                        setAlbumTitle(bookObj.title)
                        if (bookObj.author.isNotBlank()) setArtist(bookObj.author)
                    }
                    if (artBytes != null && artBytes.isNotEmpty()) {
                        setArtworkData(artBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    }
                }
            MediaItem.Builder()
                .setUri(trackUri)
                .setMediaMetadata(metaBuilder.build())
                .build()
        }

        val safeIdx = st.currentIndex.coerceIn(0, mediaItems.lastIndex)
        ctrl.setMediaItems(mediaItems, safeIdx, st.positionMs)
        ctrl.setPlaybackSpeed(st.speed)
        ctrl.shuffleModeEnabled = st.shuffleEnabled
        ctrl.repeatMode = when (st.repeatMode) {
            AudioRepeatMode.OFF -> Player.REPEAT_MODE_OFF
            AudioRepeatMode.ALL -> Player.REPEAT_MODE_ALL
            AudioRepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        ctrl.prepare()
        val initialTrackUri = st.tracks.getOrNull(safeIdx)?.uriString
        if (initialTrackUri != null) {
            scope.launch(Dispatchers.IO) {
                val metaDur = readTrackDurationMs(ctx, Uri.parse(initialTrackUri))
                if (metaDur > 0L) {
                    withContext(Dispatchers.Main) {
                        if (durationMs <= 0L) durationMs = metaDur
                    }
                }
            }
        }

        if (autoPlay) {
            BookTtsAutoReader.stop(ctx)
        }
    }

    // Удаляем трек из очереди без перезапуска и заикания текущего трека
    fun removeTrackSmoothly(context: Context, scopeId: String, index: Int): AudioPlaybackState {
        val updated = AudioPlaylistManager.removeTrackAt(context, scopeId, index)
        if (activeScopeId != scopeId) return updated

        tracks = updated.tracks
        val ctrl = controller ?: return updated

        if (updated.tracks.isEmpty()) {
            ctrl.stop()
            ctrl.clearMediaItems()
            currentTrackIndex = 0
            currentPositionMs = 0L
            durationMs = 0L
            isPlaying = false
            return updated
        }
        if (index in 0 until ctrl.mediaItemCount) {
            val wasPlaying = ctrl.isPlaying
            val removingCurrent = index == ctrl.currentMediaItemIndex
            ctrl.removeMediaItem(index)
            currentTrackIndex = ctrl.currentMediaItemIndex.coerceIn(0, updated.tracks.lastIndex)
            if (removingCurrent) {
                currentPositionMs = 0L
                if (wasPlaying) ctrl.play()
            }
        }
        return updated
    }
    fun togglePlayPause(context: Context, preferredBookId: String?): Boolean {
        init(context)
        val ctrl = controller
        if (ctrl != null && ctrl.isPlaying) {
            ctrl.pause()
            persistCurrentPosition()
            return true
        }

        // Если сейчас в плеере висит привязанная озвучка ДРУГОЙ книги (на паузе),
        // не возобновляем её при нажатии Play в новой книге — переключаемся на новую книгу или общую музыку.
        val isStaleOtherBook = activeScopeId != AudioPlaylistManager.GLOBAL_SCOPE_ID &&
                !preferredBookId.isNullOrBlank() &&
                activeScopeId != preferredBookId

        val targetScope = when {
            !isStaleOtherBook && tracks.isNotEmpty() -> activeScopeId
            !preferredBookId.isNullOrBlank() && AudioPlaylistManager.loadState(context, preferredBookId).tracks.isNotEmpty() -> preferredBookId
            AudioPlaylistManager.loadState(context, AudioPlaylistManager.GLOBAL_SCOPE_ID).tracks.isNotEmpty() -> AudioPlaylistManager.GLOBAL_SCOPE_ID
            else -> return false
        }

        // Если запускаем привязанное аудио книги — запоминаем режим "AUDIO" для этой книги
        if (targetScope != AudioPlaylistManager.GLOBAL_SCOPE_ID) {
            BookTtsAutoReader.setLastSoundMode(context.applicationContext, targetScope, "AUDIO")
        }

        if (ctrl == null || ctrl.mediaItemCount == 0 || activeScopeId != targetScope) {
            loadScopeIntoPlayer(context, targetScope, autoPlay = true)
        } else {
            ctrl.play()
        }
        return true
    }


    fun playTrackAt(index: Int) {
        val ctx = appContext ?: return
        val ctrl = controller
        if (ctrl == null || ctrl.mediaItemCount == 0) {
            val saved = AudioPlaylistManager.loadState(ctx, activeScopeId)
            if (index !in saved.tracks.indices) return
            AudioPlaylistManager.saveState(ctx, activeScopeId, saved.copy(currentIndex = index, positionMs = 0L))
            loadScopeIntoPlayer(ctx, activeScopeId, autoPlay = true)
            return
        }
        if (index !in tracks.indices) return
        if (activeScopeId != AudioPlaylistManager.GLOBAL_SCOPE_ID) {
            BookTtsAutoReader.setLastSoundMode(ctx, activeScopeId, "AUDIO")
        }
        currentTrackIndex = index
        currentPositionMs = 0L
        ctrl.seekTo(index, 0L)
        ctrl.play()
    }

    fun seekTo(positionMs: Long) {
        val ctrl = controller ?: return
        if (durationMs <= 0L) return
        val maxSafe = (durationMs - 500L).coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, maxSafe)
        currentPositionMs = clamped
        ctrl.seekTo(clamped)
        persistCurrentPosition()
    }

    fun seekBy(deltaMs: Long) {
        val ctrl = controller ?: return
        seekTo(ctrl.currentPosition + deltaMs)
    }
    fun skipNext() {
        val ctrl = controller ?: return
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
            ctrl.play()
        }
    }
    fun skipPrevious() {
        val ctrl = controller ?: return
        if (ctrl.currentPosition > 4000L) {
            ctrl.seekTo(0L)
        } else if (ctrl.hasPreviousMediaItem()) {
            ctrl.seekToPreviousMediaItem()
            ctrl.play()
        }
    }
    fun setSpeed(speed: Float) {
        playbackSpeed = speed
        controller?.setPlaybackSpeed(speed)
        persistCurrentPosition()
    }
    fun cycleRepeatMode() {
        val next = repeatMode.next()
        repeatMode = next
        controller?.repeatMode = when (next) {
            AudioRepeatMode.OFF -> Player.REPEAT_MODE_OFF
            AudioRepeatMode.ALL -> Player.REPEAT_MODE_ALL
            AudioRepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        persistCurrentPosition()
    }
    fun toggleShuffle() {
        val next = !shuffleEnabled
        shuffleEnabled = next
        controller?.shuffleModeEnabled = next
        persistCurrentPosition()
    }
    fun duckForTts() {
        val ctrl = controller ?: return
        if (!ctrl.isPlaying) return
        scope.launch {
            ctrl.volume = 0.15f
            delay(2200L)
            ctrl.volume = 1.0f
        }
    }
    fun applySortedTracks(context: Context, scopeId: String): AudioPlaybackState {
        val updated = AudioPlaylistManager.sortTracksByName(context, scopeId)
        if (activeScopeId == scopeId) {
            val wasPlaying = isPlaying
            loadScopeIntoPlayer(context, scopeId, autoPlay = wasPlaying)
        }
        return updated
    }

    fun seekToTrackAndPosition(context: Context, scopeId: String, trackIndex: Int, posMs: Long) {
        init(context)
        val saved = AudioPlaylistManager.loadState(context, scopeId)
        if (trackIndex !in saved.tracks.indices) return
        val updated = saved.copy(currentIndex = trackIndex, positionMs = posMs.coerceAtLeast(0L))
        AudioPlaylistManager.saveState(context, scopeId, updated)
        if (activeScopeId != scopeId || controller == null || controller?.mediaItemCount == 0) {
            loadScopeIntoPlayer(context, scopeId, autoPlay = isPlaying)
        } else {
            currentTrackIndex = trackIndex
            currentPositionMs = posMs.coerceAtLeast(0L)
            controller?.seekTo(trackIndex, posMs.coerceAtLeast(0L))
        }
    }

    fun clearSessionForTts() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying || ctrl.playWhenReady) {
            ctrl.pause()
            persistCurrentPosition()
        }
        isPlaying = false
        ctrl.stop()
        ctrl.clearMediaItems()
    }

    fun refreshActiveBookMetadata(context: Context, bookId: String) {
        if (activeScopeId == bookId && !isPlaying) {
            loadScopeIntoPlayer(context, bookId, autoPlay = false)
        }
    }

    private fun readTrackDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun extractEmbeddedCoverBytes(context: Context, uri: Uri): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }
}