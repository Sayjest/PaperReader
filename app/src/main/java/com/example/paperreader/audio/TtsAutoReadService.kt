package com.example.paperreader.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.paperreader.MainActivity
import com.example.paperreader.R
import com.example.paperreader.getCurrentAppStrings
import com.example.paperreader.reader.BookManager

class TtsAutoReadService : Service() {

    companion object {
        const val CHANNEL_ID = "paper_reader_tts_channel"
        const val NOTIFICATION_ID = 2042

        const val ACTION_START_OR_UPDATE = "com.example.paperreader.TTS_UPDATE"
        const val ACTION_TOGGLE_PAUSE = "com.example.paperreader.TTS_TOGGLE_PAUSE"
        const val ACTION_PREV_SENTENCE = "com.example.paperreader.TTS_PREV"
        const val ACTION_NEXT_SENTENCE = "com.example.paperreader.TTS_NEXT"
        const val ACTION_STOP = "com.example.paperreader.TTS_STOP"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_IS_PAUSED = "extra_is_paused"
        private const val EXTRA_BOOK_ID = "extra_book_id"

        fun syncNotification(
            context: Context,
            bookTitle: String,
            isPaused: Boolean,
            bookId: String? = null
        ) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, TtsAutoReadService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_TITLE, bookTitle.ifBlank { getCurrentAppStrings(appCtx).ttsNotifDefaultTitle })
                putExtra(EXTRA_IS_PAUSED, isPaused)
                putExtra(EXTRA_BOOK_ID, bookId.orEmpty())
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (_: Exception) {
            }
        }

        fun stopService(context: Context) {
            val appCtx = context.applicationContext
            try {
                appCtx.stopService(Intent(appCtx, TtsAutoReadService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                BookTtsAutoReader.togglePauseFromNotification(applicationContext)
            }
            ACTION_PREV_SENTENCE -> {
                BookTtsAutoReader.skipFromNotification(applicationContext, forward = false)
            }
            ACTION_NEXT_SENTENCE -> {
                BookTtsAutoReader.skipFromNotification(applicationContext, forward = true)
            }
            ACTION_STOP -> {
                BookTtsAutoReader.stop(applicationContext)
                stopSelf()
            }
            ACTION_START_OR_UPDATE, null -> {
                val title = intent?.getStringExtra(EXTRA_TITLE) ?: getCurrentAppStrings(this).ttsNotifDefaultTitle
                val isPaused = intent?.getBooleanExtra(EXTRA_IS_PAUSED, false) ?: false
                val bookId = intent?.getStringExtra(EXTRA_BOOK_ID)
                val notification = buildNotification(title, isPaused, bookId)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        val strings = getCurrentAppStrings(this)
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                strings.ttsChannelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = strings.ttsChannelDesc
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, isPaused: Boolean, bookId: String? = null): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionPending(action: String, reqCode: Int): PendingIntent {
            val i = Intent(this, TtsAutoReadService::class.java).apply { this.action = action }
            return PendingIntent.getService(
                this,
                reqCode,
                i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val coverBmp = if (!bookId.isNullOrBlank()) {
            BookManager.getBookCoverFile(this, bookId)?.let { file ->
                try {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                } catch (_: Exception) {
                    null
                }
            }
        } else null

        val pausePlayIcon = if (isPaused) R.drawable.ic_tts_play else R.drawable.ic_tts_pause

        val strings = getCurrentAppStrings(this)
        val compactView = RemoteViews(packageName, R.layout.notification_tts_compact).apply {
            setTextViewText(R.id.tts_notif_status, if (isPaused) strings.ttsNotifStatusPaused else strings.ttsNotifStatusReading)
            setImageViewResource(R.id.tts_btn_pause, pausePlayIcon)
            setOnClickPendingIntent(R.id.tts_btn_prev, actionPending(ACTION_PREV_SENTENCE, 1))
            setOnClickPendingIntent(R.id.tts_btn_pause, actionPending(ACTION_TOGGLE_PAUSE, 2))
            setOnClickPendingIntent(R.id.tts_btn_next, actionPending(ACTION_NEXT_SENTENCE, 3))
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setLargeIcon(coverBmp)
            .setContentTitle(title)
            .setContentText(if (isPaused) strings.ttsNotifStatusPaused else strings.ttsNotifStatusReading)
            .setContentIntent(contentPending)
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(compactView)
            .build()
    }
}
