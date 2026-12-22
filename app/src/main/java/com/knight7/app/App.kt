package com.knight7.app

import com.knight7.core.CrashGuard
import com.knight7.core.K7Net
import com.knight7.core.LoadingChoice
import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.knight7.core.Repo
import com.knight7.core.formatRelease
import java.util.concurrent.TimeUnit

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
        K7Net.start(this)
        Repo.init(this)
        LoadingChoice.init(this)
        Notifier.ensureChannel(this)
        // فحص كل ساعة (قراءة مستند واحد) — مجاني بدون Cloud Functions
        val req = PeriodicWorkRequestBuilder<NewChapterWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork("new_chapter", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

class NewChapterWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        Repo.init(ctx)
        val meta = Repo.latestMeta()
        if (meta != null) {
            val seen = Prefs.lastSeen(ctx)
            if (seen < 0) {
                Prefs.setLastSeen(ctx, meta.number) // أول تشغيل: نحدد الأساس فقط
            } else if (meta.number > seen) {
                Notifier.show(ctx, 1001, "فصل جديد من الفارس 7", "الفصل ${meta.number}: ${meta.title}")
                Prefs.setLastSeen(ctx, meta.number)
            }
        }
        val next = Repo.nextReleaseFromServer() ?: return Result.success()
        val wait = next.releaseAt - System.currentTimeMillis()
        if (wait <= 0) return Result.success()
        val key = "${next.number}|${next.releaseAt}"
        if (next.announce && key != Prefs.announced(ctx)) {
            val shown = Notifier.show(
                ctx, 1002, "إعلان: الفصل ${next.number} قادم",
                next.note.ifBlank { formatRelease(next.releaseAt) }
            )
            if (shown) Prefs.setAnnounced(ctx, key)
        }
        // فحص إضافي بعد موعد النزول بدقائق ليصل التنبيه أسرع
        val check = OneTimeWorkRequestBuilder<NewChapterWorker>()
            .setInitialDelay(wait + 5 * 60_000L, TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("release_check", ExistingWorkPolicy.REPLACE, check)
        return Result.success()
    }
}

object Notifier {
    private const val CHANNEL = "chapters"

    fun ensureChannel(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "الفصول الجديدة", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    /** يعيد false إن لم يُسمح بالإشعارات. */
    @SuppressLint("MissingPermission")
    fun show(c: Context, id: Int, title: String, text: String): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return false
        ensureChannel(c)
        val pi = PendingIntent.getActivity(
            c, 0,
            Intent(c, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(c).notify(id, n)
        return true
    }
}
