package com.knight7.app

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** تذكير مسائي، فقط إن لم يقرأ القارئ اليوم. لا يحتاج إنترنت. */
class ReadingReminder(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        val today = LocalDate.now().toEpochDay()
        // قد يؤخر النظام المهمة إلى الصباح، فلا نزعج خارج المساء
        if (Prefs.dailyReminder(c) && today !in Prefs.readingDays(c) && LocalDateTime.now().hour in 18..22) {
            Notifier.show(c, 1003, "وقت المغامرة", "لم تقرأ اليوم بعد. تابع من حيث توقفت.")
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "daily_reading"

        fun schedule(c: Context, on: Boolean) {
            val work = WorkManager.getInstance(c)
            if (!on) {
                work.cancelUniqueWork(NAME)
                return
            }
            val now = LocalDateTime.now()
            var at = now.toLocalDate().atTime(20, 0)
            if (!at.isAfter(now)) at = at.plusDays(1)
            val request = PeriodicWorkRequestBuilder<ReadingReminder>(24, TimeUnit.HOURS)
                .setInitialDelay(Duration.between(now, at).toMillis(), TimeUnit.MILLISECONDS)
                .build()
            work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
