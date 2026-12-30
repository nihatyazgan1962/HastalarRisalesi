package com.nihatyazgan.hastalarrisalesi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Ekran döndürüldüğünde veya kilitlendiğinde sesli okumanın kesilmemesi için
 * MediaPlayer'ı yöneten ve Foreground Service ile destekleyen merkezi denetleyici.
 */
object AudioController {
    var isPlaying by mutableStateOf(false)
        private set
    var currentPos by mutableIntStateOf(0)
        private set
    var duration by mutableIntStateOf(0)
        private set
    var loadedResId by mutableIntStateOf(0)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var startedFromReminder by mutableStateOf(false)
    var reminderFinishedTrigger by mutableIntStateOf(0)
        private set

    private var player: MediaPlayer? = null
    private var currentTitle: String = "Hastalar Risalesi"
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var progressJob: Job? = null

    fun prepare(ctx: Context, resId: Int, title: String, autoPlay: Boolean = false, fromReminder: Boolean = false) {
        if (resId == 0) return
        val appCtx = ctx.applicationContext
        currentTitle = title
        if (fromReminder) {
            startedFromReminder = true
        }

        if (loadedResId == resId && player != null) {
            if (autoPlay && !isPlaying) {
                resume(appCtx)
            }
            return
        }

        releasePlayer(clearReminder = !fromReminder)
        errorMessage = null

        val mp = try {
            val p = MediaPlayer()
            p.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            p.setWakeMode(appCtx, PowerManager.PARTIAL_WAKE_LOCK)
            val afd = appCtx.resources.openRawResourceFd(resId)
            if (afd != null) {
                p.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                p.prepare()
                p
            } else {
                MediaPlayer.create(appCtx, resId)?.also {
                    it.setWakeMode(appCtx, PowerManager.PARTIAL_WAKE_LOCK)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            errorMessage = "Ses başlatılamadı: ${e.localizedMessage}"
            null
        }

        player = mp
        loadedResId = resId
        currentPos = 0

        if (mp != null) {
            duration = mp.duration
            mp.setOnCompletionListener {
                isPlaying = false
                currentPos = 0
                stopProgressLoop()
                AudioService.stopService(appCtx)
                if (startedFromReminder) {
                    startedFromReminder = false
                    reminderFinishedTrigger++
                }
            }
            mp.setOnErrorListener { _, what, extra ->
                isPlaying = false
                errorMessage = "Oynatma hatası (kod: $what, $extra)"
                stopProgressLoop()
                AudioService.stopService(appCtx)
                true
            }
            if (autoPlay) {
                resume(appCtx)
            }
        } else if (errorMessage == null) {
            errorMessage = "Ses dosyası yüklenemedi (resId: $resId)"
        }
    }

    fun toggle(ctx: Context) {
        if (isPlaying) pause(ctx) else resume(ctx)
    }

    fun resume(ctx: Context) {
        val p = player ?: return
        val appCtx = ctx.applicationContext
        try {
            if (!p.isPlaying) {
                p.start()
            }
            isPlaying = true
            startProgressLoop()
            AudioService.startService(appCtx, currentTitle)
        } catch (e: Exception) {
            errorMessage = "Oynatılamadı: ${e.localizedMessage}"
            isPlaying = false
        }
    }

    fun pause(ctx: Context) {
        val appCtx = ctx.applicationContext
        try {
            player?.let {
                if (it.isPlaying) it.pause()
            }
        } catch (_: Exception) {}
        isPlaying = false
        stopProgressLoop()
        AudioService.stopService(appCtx)
    }

    fun seekTo(ms: Int) {
        currentPos = ms
        try {
            player?.seekTo(ms)
        } catch (_: Exception) {}
    }

    fun consumeReminderFinished() {
        reminderFinishedTrigger = 0
    }

    fun stop(ctx: Context) {
        releasePlayer(clearReminder = true)
        AudioService.stopService(ctx.applicationContext)
    }

    private fun releasePlayer(clearReminder: Boolean = true) {
        stopProgressLoop()
        if (clearReminder) {
            startedFromReminder = false
        }
        try {
            player?.stop()
            player?.release()
        } catch (_: Exception) {}
        player = null
        loadedResId = 0
        isPlaying = false
        currentPos = 0
        duration = 0
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isPlaying && player != null) {
                currentPos = try { player?.currentPosition ?: 0 } catch (_: Exception) { 0 }
                delay(350)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }
}

fun rawResIdByName(ctx: Context, name: String?): Int {
    if (name == null) return 0
    val direct = when (name) {
        "deva_1" -> R.raw.deva_1
        "deva_2" -> R.raw.deva_2
        "deva_3" -> R.raw.deva_3
        "deva_4" -> R.raw.deva_4
        "deva_5" -> R.raw.deva_5
        "deva_6" -> R.raw.deva_6
        "deva_7" -> R.raw.deva_7
        "deva_8" -> R.raw.deva_8
        "deva_9" -> R.raw.deva_9
        "deva_10" -> R.raw.deva_10
        "deva_11" -> R.raw.deva_11
        "deva_12" -> R.raw.deva_12
        "deva_13" -> R.raw.deva_13
        "deva_14" -> R.raw.deva_14
        "deva_15" -> R.raw.deva_15
        "deva_16" -> R.raw.deva_16
        "deva_17" -> R.raw.deva_17
        "deva_18" -> R.raw.deva_18
        "deva_19" -> R.raw.deva_19
        "deva_20" -> R.raw.deva_20
        "deva_21" -> R.raw.deva_21
        "deva_22" -> R.raw.deva_22
        "deva_23" -> R.raw.deva_23
        "deva_24" -> R.raw.deva_24
        "deva_25" -> R.raw.deva_25
        else -> 0
    }
    return if (direct != 0) direct else ctx.resources.getIdentifier(name, "raw", ctx.packageName)
}

class AudioService : Service() {
    companion object {
        private const val CHANNEL_ID = "playback_active"
        private const val NOTIF_ID = 2
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_RES_ID = "res_id"
        private const val EXTRA_SECTION_ID = "section_id"
        private const val EXTRA_FROM_REMINDER = "from_reminder"
        private const val ACTION_PLAY_RES = "com.nihatyazgan.hastalarrisalesi.ACTION_PLAY_RES"
        private const val ACTION_STOP = "com.nihatyazgan.hastalarrisalesi.ACTION_STOP"

        fun startService(ctx: Context, title: String) {
            try {
                val intent = Intent(ctx, AudioService::class.java).apply {
                    putExtra(EXTRA_TITLE, title)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ctx.startForegroundService(intent)
                } else {
                    ctx.startService(intent)
                }
            } catch (_: Exception) {
                // Arka plan kısıtlaması durumunda MediaPlayer + WakeLock ile devam eder
            }
        }

        /** Hatırlatma vakti geldiğinde kilitli ekranda doğrudan sesli okumayı başlatır. */
        fun startAndPlay(
            ctx: Context,
            resId: Int,
            title: String,
            fromReminder: Boolean = false,
            sectionId: String? = null
        ) {
            try {
                val intent = Intent(ctx, AudioService::class.java).apply {
                    action = ACTION_PLAY_RES
                    putExtra(EXTRA_RES_ID, resId)
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_FROM_REMINDER, fromReminder)
                    if (sectionId != null) putExtra(EXTRA_SECTION_ID, sectionId)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ctx.startForegroundService(intent)
                } else {
                    ctx.startService(intent)
                }
            } catch (_: Exception) {
                AudioController.prepare(ctx, resId, title, autoPlay = true, fromReminder = fromReminder)
            }
        }

        fun stopService(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, AudioService::class.java))
            } catch (_: Exception) {}
        }
    }

    private var activeSectionId: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AudioController.stop(applicationContext)
            stopSelf()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Hastalar Risalesi"
        intent?.getStringExtra(EXTRA_SECTION_ID)?.let { activeSectionId = it }
        ensureChannel()
        val notification = buildNotification(title)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (_: Exception) {
            stopSelf()
        }

        if (intent?.action == ACTION_PLAY_RES) {
            val resId = intent.getIntExtra(EXTRA_RES_ID, 0)
            val fromReminder = intent.getBooleanExtra(EXTRA_FROM_REMINDER, false)
            if (resId != 0) {
                AudioController.prepare(applicationContext, resId, title, autoPlay = true, fromReminder = fromReminder)
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Sesli Okuma Bildirimi",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(title: String): Notification {
        val secId = activeSectionId ?: Prefs(applicationContext).pendingDailySectionId ?: todaySection().id
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_daily_id", secId)
            putExtra("auto_play", true)
            if (AudioController.startedFromReminder) {
                putExtra("from_reminder", true)
            }
        }
        val pi = PendingIntent.getActivity(
            this,
            10,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = Intent(this, AudioService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            this,
            11,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("🎙️ $title")
            .setContentText("Nazım Gökçek Seslendirmesi • Okumak için dokunun")
            .setContentIntent(pi)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_menu_view, "Aç", pi)
            .addAction(android.R.drawable.ic_media_pause, "Durdur", stopPi)
            .build()
    }
}
