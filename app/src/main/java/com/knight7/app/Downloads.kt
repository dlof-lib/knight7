package com.knight7.app

import com.knight7.core.Problem
import com.knight7.core.problemOf
import android.content.Context
import android.util.Base64
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.knight7.core.Chapter
import com.knight7.core.Repo
import com.knight7.core.pagePath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.File

/** الفصول المنزّلة: ملف وصف لكل فصل، وصفحاته في Repo.savedDir(). */
object Downloads {
    private const val TAG = "download"
    private const val ID_TAG = "chapter:"

    /** يتغير عند اكتمال تنزيل أو حذفه لتحديث الواجهة. */
    val version = MutableStateFlow(0)

    private fun dir(c: Context) = File(c.filesDir, "downloads")
    private fun file(c: Context, id: String) = File(dir(c), "$id.json")

    fun get(c: Context, id: String): Chapter? = runCatching { parse(file(c, id).readText()) }.getOrNull()

    fun list(c: Context): List<Chapter> =
        dir(c).listFiles()
            ?.mapNotNull { runCatching { parse(it.readText()) }.getOrNull() }
            ?.sortedByDescending { it.number }
            ?: emptyList()

    private fun parse(s: String): Chapter {
        val j = JSONObject(s)
        val cover = j.optString("cover")
        return Chapter(
            id = j.getString("id"),
            number = j.getLong("number"),
            title = j.getString("title"),
            summary = j.optString("summary"),
            pageCount = j.getInt("pageCount"),
            cover = if (cover.isEmpty()) null else Base64.decode(cover, Base64.NO_WRAP),
            published = true,
            authorNote = j.optString("authorNote"),
        )
    }

    fun save(c: Context, ch: Chapter) {
        val j = JSONObject()
            .put("id", ch.id)
            .put("number", ch.number)
            .put("title", ch.title)
            .put("summary", ch.summary)
            .put("authorNote", ch.authorNote)
            .put("pageCount", ch.pageCount)
            .put("cover", ch.cover?.let { Base64.encodeToString(it, Base64.NO_WRAP) } ?: "")
        dir(c).mkdirs()
        file(c, ch.id).writeText(j.toString())
        version.value++
    }

    fun start(c: Context, id: String) {
        val req = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(Data.Builder().putString("id", id).build())
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(TAG)
            .addTag(ID_TAG + id)
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork("dl_$id", ExistingWorkPolicy.KEEP, req)
    }

    fun remove(c: Context, id: String) {
        WorkManager.getInstance(c).cancelUniqueWork("dl_$id")
        file(c, id).delete()
        Repo.deleteLocalChapter(id)
        version.value++
    }

    /** التنزيلات الجارية: معرّف الفصل ← النسبة (0..1). */
    fun active(c: Context): Flow<Map<String, Float>> =
        WorkManager.getInstance(c).getWorkInfosByTagFlow(TAG).map { infos ->
            infos.filter { !it.state.isFinished }.mapNotNull { info: WorkInfo ->
                val id = info.tags.firstOrNull { it.startsWith(ID_TAG) }?.removePrefix(ID_TAG)
                if (id == null) null else id to info.progress.getFloat("p", 0f)
            }.toMap()
        }

    /** التنزيلات التي فشلت: معرّف الفصل ← السبب. */
    fun failed(c: Context): Flow<Map<String, Problem>> =
        WorkManager.getInstance(c).getWorkInfosByTagFlow(TAG).map { infos ->
            infos.filter { it.state == WorkInfo.State.FAILED }.mapNotNull { info: WorkInfo ->
                val id = info.tags.firstOrNull { it.startsWith(ID_TAG) }?.removePrefix(ID_TAG)
                val why = info.outputData.getString("why")
                if (id == null) null else id to (Problem.entries.firstOrNull { it.name == why } ?: Problem.UNKNOWN)
            }.toMap()
        }

    /** يحذف كل ما ليس ضمن فصل منزّل. */
    fun clearCache(c: Context) {
        Repo.cacheDir().deleteRecursively()
        val keep = list(c).map { "chapters_${it.id}_" }
        Repo.savedDir().listFiles()
            ?.filter { f -> keep.none { f.name.startsWith(it) } }
            ?.forEach { it.delete() }
    }

    fun size(): Long = Repo.savedDir().listFiles()?.sumOf { it.length() } ?: 0L
}

class DownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Repo.init(applicationContext)
        val id = inputData.getString("id") ?: return Result.failure()
        return try {
            val ch = Repo.chapter(id)
            for (i in 0 until ch.pageCount) {
                Repo.blob(pagePath(id, i), permanent = true) ?: error("صفحة مفقودة")
                setProgress(Data.Builder().putFloat("p", (i + 1f) / ch.pageCount).build())
            }
            Downloads.save(applicationContext, ch)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val why = when (e) {
                is IllegalStateException -> Problem.NOT_FOUND
                else -> problemOf(applicationContext, e)
            }
            // هذه لا تُحل بإعادة المحاولة
            val hopeless = why == Problem.STORAGE || why == Problem.NOT_FOUND || why == Problem.DENIED
            if (!hopeless && runAttemptCount < 3) Result.retry()
            else Result.failure(Data.Builder().putString("why", why.name).build())
        }
    }
}
