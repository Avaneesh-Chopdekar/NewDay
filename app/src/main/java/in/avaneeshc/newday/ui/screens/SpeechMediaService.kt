package `in`.avaneeshc.newday.ui.screens

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import `in`.avaneeshc.newday.R

class SpeechMediaService : Service() {
    private var mediaController: MediaController? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val command = intent?.action ?: return START_NOT_STICKY
        readSessionToken(intent)

        when (command) {
            ACTION_PLAY -> {
                showNotification(intent, isPlaying = true, foreground = true)
                mediaController?.transportControls?.play()
            }
            ACTION_PAUSE -> mediaController?.transportControls?.pause()
            ACTION_PREVIOUS -> mediaController?.transportControls?.skipToPrevious()
            ACTION_NEXT -> mediaController?.transportControls?.skipToNext()
            ACTION_UPDATE -> {
                val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, false) == true
                val isForeground = intent?.getBooleanExtra(EXTRA_IS_FOREGROUND, false) == true
                showNotification(intent, isPlaying, foreground = isForeground)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        mediaController = null
        super.onDestroy()
    }

    private fun readSessionToken(intent: Intent?) {
        val token = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_SESSION_TOKEN, MediaSession.Token::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_SESSION_TOKEN)
        } ?: return
        mediaController = MediaController(this, token)
    }

    private fun showNotification(intent: Intent?, isPlaying: Boolean, foreground: Boolean) {
        createNotificationChannel()
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank {
            getString(R.string.app_name)
        }
        val page = intent?.getIntExtra(EXTRA_PAGE, 0) ?: 0
        val playPauseAction = if (isPlaying) ACTION_PAUSE else ACTION_PLAY
        val playPauseTitle = if (isPlaying) "Pause" else "Play"
        val playPauseIcon = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }
        builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(if (page > 0) "Page $page" else "Reading aloud")
            .setLargeIcon(
                mediaController?.metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            )
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(foreground)
            .addAction(
                android.R.drawable.ic_media_previous,
                "Previous page",
                actionPendingIntent(ACTION_PREVIOUS, REQUEST_PREVIOUS, title, page)
            )
            .addAction(
                playPauseIcon,
                playPauseTitle,
                actionPendingIntent(playPauseAction, REQUEST_PLAY_PAUSE, title, page)
            )
            .addAction(
                android.R.drawable.ic_media_next,
                "Next page",
                actionPendingIntent(ACTION_NEXT, REQUEST_NEXT, title, page)
            )
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaController?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        mediaController?.sessionActivity?.let(builder::setContentIntent)

        val notification = builder.build()
        if (foreground) {
            startForeground(NOTIFICATION_ID, notification)
        } else {
            getSystemService(NotificationManager::class.java).notify(
                NOTIFICATION_ID,
                notification
            )
            stopForeground(STOP_FOREGROUND_DETACH)
        }

    }

    private fun actionPendingIntent(
        action: String,
        requestCode: Int,
        title: String,
        page: Int
    ): PendingIntent {
        val actionIntent = Intent(this, SpeechMediaService::class.java)
            .setAction(action)
            .putExtra(EXTRA_SESSION_TOKEN, mediaController?.sessionToken)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_PAGE, page)
            .putExtra(EXTRA_IS_PLAYING, action == ACTION_PLAY)
        return PendingIntent.getService(
            this,
            requestCode,
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "speech_playback"
        private const val NOTIFICATION_ID = 401
        private const val REQUEST_PREVIOUS = 1
        private const val REQUEST_PLAY_PAUSE = 2
        private const val REQUEST_NEXT = 3
        private const val EXTRA_SESSION_TOKEN = "session_token"
        private const val EXTRA_IS_PLAYING = "is_playing"
        private const val EXTRA_IS_FOREGROUND = "is_foreground"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_PAGE = "page"
        private const val ACTION_UPDATE = "in.avaneeshc.newday.action.UPDATE_SPEECH"
        private const val ACTION_PLAY = "in.avaneeshc.newday.action.PLAY_SPEECH"
        private const val ACTION_PAUSE = "in.avaneeshc.newday.action.PAUSE_SPEECH"
        private const val ACTION_PREVIOUS = "in.avaneeshc.newday.action.PREVIOUS_PAGE"
        private const val ACTION_NEXT = "in.avaneeshc.newday.action.NEXT_PAGE"

        fun update(
            context: Context,
            sessionToken: MediaSession.Token,
            title: String,
            page: Int,
            isPlaying: Boolean,
            isForeground: Boolean
        ) {
            val intent = serviceIntent(context, ACTION_UPDATE, sessionToken, title, page)
                .putExtra(EXTRA_IS_PLAYING, isPlaying)
                .putExtra(EXTRA_IS_FOREGROUND, isForeground)
            startService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SpeechMediaService::class.java))
        }

        private fun serviceIntent(
            context: Context,
            action: String,
            sessionToken: MediaSession.Token,
            title: String,
            page: Int
        ) = Intent(context, SpeechMediaService::class.java)
            .setAction(action)
            .putExtra(EXTRA_SESSION_TOKEN, sessionToken)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_PAGE, page)

        private fun startService(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                intent.getBooleanExtra(EXTRA_IS_FOREGROUND, false)
            ) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
