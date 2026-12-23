package com.knight7.app

import com.knight7.core.ComicExtractor
import com.knight7.core.ImportError
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.knight7.core.Chapter
import com.knight7.core.Repo
import com.knight7.core.pagePath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

private const val LOCAL = "local_"
fun isLocalBook(id: String) = id.startsWith(LOCAL)

/** صفحة من فصل رسمي أو من ملف استورده القارئ. */
suspend fun pageBytes(context: Context, chapterId: String, index: Int): ByteArray? =
    if (isLocalBook(chapterId)) {
        withContext(Dispatchers.IO) { Imports.page(context, chapterId, index).takeIf { it.exists() }?.readBytes() }
    } else {
        Repo.blob(pagePath(chapterId, index))
    }

data class LocalBook(val id: String, val title: String, val format: String, val pageCount: Int, val added: Long) {
    fun toChapter() = Chapter(id, 0, title, "", pageCount, null, true)
}

data class ImportState(
    val running: Boolean = false,
    val name: String = "",
    val done: Int = 0,
    val total: Int = 0, // 0 = العدد غير معروف بعد
    val failures: List<Pair<String, ImportError>> = emptyList(),
)

/** استيراد القصص المصورة إلى مساحة التطبيق. لا يُرفع شيء إلى الإنترنت. */
object Imports {
    val state = MutableStateFlow(ImportState())
    val version = MutableStateFlow(0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    // خارج النسخ الاحتياطي: الملفات كبيرة وتتجاوز حده
    private fun root(c: Context) = File(c.noBackupFilesDir, "imports")
    private fun dir(c: Context, id: String) = File(root(c), id)
    fun page(c: Context, id: String, index: Int) = ComicExtractor.pageFile(dir(c, id), index)
    fun cover(c: Context, id: String): ByteArray? = File(dir(c, id), "cover.jpg").takeIf { it.exists() }?.readBytes()

    fun book(c: Context, id: String): LocalBook? = runCatching {
        val j = JSONObject(File(dir(c, id), "book.json").readText())
        LocalBook(id, j.getString("title"), j.getString("format"), j.getInt("pageCount"), j.getLong("added"))
    }.getOrNull()

    fun books(c: Context): List<LocalBook> =
        root(c).list().orEmpty().filter { isLocalBook(it) }.mapNotNull { book(c, it) }.sortedByDescending { it.added }

    fun delete(c: Context, id: String) {
        dir(c, id).deleteRecursively()
        Prefs.bookmarks(c).filter { it.chapterId == id }.forEach { Prefs.toggleBookmark(c, it) }
        version.value++
    }

    fun start(context: Context, uris: List<Uri>) {
        if (state.value.running || uris.isEmpty()) return
        val c = context.applicationContext
        state.value = ImportState(running = true)
        job = scope.launch {
            val failures = mutableListOf<Pair<String, ImportError>>()
            try {
                withContext(Dispatchers.IO) {
                    // بقايا استيراد قُطع بإغلاق التطبيق
                    root(c).listFiles()?.filter { it.name.startsWith("tmp_") }?.forEach { it.deleteRecursively() }
                }
                for (uri in uris) {
                    var name = "ملف"
                    try {
                        withContext(Dispatchers.IO) {
                            name = ComicExtractor.displayName(c, uri)
                            state.value = ImportState(running = true, name = name)
                            importOne(c, uri, name)
                        }
                        version.value++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) { // يشمل نفاد الذاكرة وأخطاء المكتبة الأصلية
                        failures += name to ComicExtractor.reason(e)
                    }
                }
            } finally {
                state.value = ImportState(failures = failures)
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    fun dismiss() {
        if (!state.value.running) state.value = ImportState()
    }

    private fun progress(done: Int, total: Int) {
        state.value = state.value.copy(done = done, total = total)
    }

    private suspend fun importOne(c: Context, uri: Uri, name: String) {
        val id = LOCAL + UUID.randomUUID().toString().replace("-", "")
        val tmp = File(root(c), "tmp_$id")
        try {
            if (!tmp.mkdirs()) throw IOException("mkdir")
            val count = ComicExtractor.extract(c, uri, name, tmp, ::progress)
            val ext = name.substringAfterLast('.', "").lowercase()
            makeCover(File(tmp, "0000"), File(tmp, "cover.jpg"))
            val format = if (ext in setOf("cbz", "cbr", "cb7", "cbt", "pdf", "epub", "zip", "rar", "7z", "tar")) ext else "comic"
            File(tmp, "book.json").writeText(
                JSONObject()
                    .put("title", name.substringBeforeLast('.').ifBlank { name })
                    .put("format", format.uppercase())
                    .put("pageCount", count)
                    .put("added", System.currentTimeMillis())
                    .toString()
            )
            if (!tmp.renameTo(dir(c, id))) throw IOException("rename")
        } finally {
            tmp.deleteRecursively() // لا أثر لها بعد النجاح لأنها أعيدت تسميتها
        }
    }

    private fun makeCover(first: File, out: File) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(first.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 360) sample *= 2
        val bmp = BitmapFactory.decodeFile(first.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return // الغلاف اختياري
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
    }
}
