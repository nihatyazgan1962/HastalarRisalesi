package com.nihatyazgan.hastalarrisalesi

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import java.util.Calendar

object Notifier {
    const val CHANNEL = "daily_alarm"
    private const val WORK_PREFIX = "daily_note_"
    private const val LEGACY_WORK = "daily_note"

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Günlük teselli notu", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    /** Günlük 3 hatırlatma vakti için saat ve dakika bazlı tam zamanlı alarmları planlar. */
    fun scheduleAll(ctx: Context, prefs: Prefs) {
        cancelLegacyWork(ctx)
        if (!prefs.notif) {
            cancel(ctx)
            return
        }
        for (slot in 1..3) {
            if (prefs.isReminderEnabled(slot)) {
                scheduleSlot(ctx, slot, prefs.getReminderHour(slot), prefs.getReminderMinute(slot))
            } else {
                cancelSlot(ctx, slot)
            }
        }
    }

    /** Belirli bir hatırlatma yuvasını saat ve dakikaya göre tam zamanlı planlar. */
    fun scheduleSlot(ctx: Context, slot: Int, hour: Int, minute: Int) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }

        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = slotPendingIntent(ctx, slot)
        val showPi = PendingIntent.getActivity(
            ctx,
            300 + slot,
            Intent(ctx, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) {
                // setAlarmClock Doze modunda bile gecikmesiz tam saniyesinde çalar
                am.setAlarmClock(AlarmManager.AlarmClockInfo(target.timeInMillis, showPi), pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
            }
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
            }
        }
    }

    /** Geriye dönük uyumluluk için tekli planlama. */
    fun schedule(ctx: Context, hour: Int) {
        scheduleAll(ctx, Prefs(ctx).apply { setReminderTime(1, hour, getReminderMinute(1)) })
    }

    fun cancel(ctx: Context) {
        cancelLegacyWork(ctx)
        for (slot in 1..3) {
            cancelSlot(ctx, slot)
        }
    }

    private fun cancelSlot(ctx: Context, slot: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(slotPendingIntent(ctx, slot))
    }

    private fun cancelLegacyWork(ctx: Context) {
        try {
            val wm = WorkManager.getInstance(ctx)
            wm.cancelUniqueWork(LEGACY_WORK)
            for (slot in 1..3) {
                wm.cancelUniqueWork("$WORK_PREFIX$slot")
            }
        } catch (_: Exception) {}
    }

    private fun slotPendingIntent(ctx: Context, slot: Int): PendingIntent {
        val intent = Intent(ctx, ReminderReceiver::class.java).apply {
            putExtra("slot", slot)
        }
        return PendingIntent.getBroadcast(
            ctx,
            200 + slot,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getIntExtra("slot", 1)
        val prefs = Prefs(context)

        // Kısa süreli wake lock ile cihaz uykudayken servisin sorunsuz başlamasını sağla
        val pm = context.getSystemService(PowerManager::class.java)
        val wl = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HastalarRisalesi:ReminderWake")
        try {
            wl?.acquire(10_000L)
        } catch (_: Exception) {}

        try {
            // Bir sonraki gün için aynı saat ve dakikayı yeniden planla
            if (prefs.notif && prefs.isReminderEnabled(slot)) {
                Notifier.scheduleSlot(context, slot, prefs.getReminderHour(slot), prefs.getReminderMinute(slot))
            }

            // Her teselli bildiriminde sırayla farklı bir deva seç (25 devayı sırayla dolaşır)
            val audioSections = sections.filter { it.audioRes != null }
            val s = if (audioSections.isNotEmpty()) {
                val nextIndex = (prefs.lastReminderDevaIndex + 1) % audioSections.size
                prefs.lastReminderDevaIndex = nextIndex
                audioSections[nextIndex]
            } else {
                todaySection()
            }

            prefs.lastSectionId = s.id
            prefs.pendingDailySectionId = s.id
            prefs.pendingDailyAutoPlay = false

            // Bildirim gelir gelmez sesli okumayı başlat (kilitli ekranda da çalar)
            val resId = rawResIdByName(context, s.audioRes)
            if (resId != 0) {
                AudioService.startAndPlay(context, resId, s.title, fromReminder = true, sectionId = s.id)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_daily_id", s.id)
                putExtra("auto_play", true)
                putExtra("from_reminder", true)
            }
            val pi = PendingIntent.getActivity(
                context, slot, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            // Bildirim izni varsa günlük teselli bildirimini göster (kullanıcı tıklayınca açılır)
            val hasNotifPerm = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (hasNotifPerm) {
                Notifier.ensureChannel(context)
                val n = NotificationCompat.Builder(context, Notifier.CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("Günün teselli notu ($slot/3)")
                    .setContentText(s.title)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(s.body.take(140)))
                    .setContentIntent(pi)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setAutoCancel(true)
                    .build()
                context.getSystemService(NotificationManager::class.java)?.notify(100 + slot, n)
            }
        } finally {
            try {
                if (wl?.isHeld == true) wl.release()
            } catch (_: Exception) {}
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = Prefs(context)
            if (prefs.notif) {
                Notifier.scheduleAll(context, prefs)
            }
        }
    }
}
