package com.knight7.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.UUID
import java.util.zip.ZipFile

private const val MAX_PAGES = 3000
private const val MAX_ENTRY = 60L * 1024 * 1024
private const val MAX_TOTAL = 2L * 1024 * 1024 * 1024
private const val MIN_FREE = 100L * 1024 * 1024

enum class ImportError(val title: String, val body: String) {
    LONG_CHAPTER("الفصل طويل جداً", "الحد 400 صفحة للفصل الواحد. قسّمه إلى جزأين."),
    UNSUPPORTED("صيغة غير مدعومة", "المدعوم: CBZ وCBR وCB7 وCBT وPDF وEPUB."),
    DAMAGED("تعذر فتح الملف", "نعتذر، يبدو الملف تالفاً أو مضغوطاً بطريقة غير مدعومة."),
    LOCKED("الملف محمي بكلمة مرور", "نعتذر، لا يمكن استيراد الملفات المشفرة."),
    EMPTY("لا توجد صور في الملف", "يجب أن يحتوي على صفحات مصورة. كتب EPUB النصية غير مدعومة."),
    TOO_BIG("الملف كبير جداً", "الحد 3000 صفحة و2 جيجابايت بعد الفك."),
    STORAGE("لا توجد مساحة كافية", "نعتذر، احذف بعض الملفات ثم أعد المحاولة."),
}

class ImportFailure(val error: ImportError) : Exception()

/** يفك CBZ/CBR/CB7/CBT/PDF/EPUB إلى ملفات صور مرقمة 0000 و0001… */
object ComicExtractor {
    fun reason(e: Throwable): ImportError = when {
        e is ImportFailure -> e.error
        e is SecurityException -> ImportError.LOCKED // PdfRenderer مع ملف محمي
        generateSequence(e) { it.cause }.take(6).any { it.message?.contains("ENOSPC") == true } -> ImportError.STORAGE
        e.message?.contains("passphrase", true) == true || e.message?.contains("encrypt", true) == true ->
            ImportError.LOCKED
        else -> ImportError.DAMAGED
    }

    fun displayName(c: Context, uri: Uri): String {
        c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0)?.let { n -> return n }
        }
        return uri.lastPathSegment ?: "ملف"
    }

    /** يعيد عدد الصفحات المستخرجة إلى [folder] (يجب أن يكون موجوداً وفارغاً). */
    suspend fun extract(c: Context, uri: Uri, name: String, folder: File, onProgress: (Int, Int) -> Unit): Int =
        withContext(Dispatchers.IO) {
            val source = File(c.cacheDir, "import_" + UUID.randomUUID())
            try {
                val input = c.contentResolver.openInputStream(uri) ?: throw ImportFailure(ImportError.DAMAGED)
                input.use { from ->
                    source.outputStream().use { to ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            ensureActive()
                            val n = from.read(buffer)
                            if (n < 0) break
                            total += n
                            check(folder, total)
                            to.write(buffer, 0, n)
                        }
                    }
                }
                val head = ByteArray(4)
                source.inputStream().use { it.read(head) }
                val ext = name.substringAfterLast('.', "").lowercase()
                val count = when (Comics.sniff(head)) {
                    Comics.Kind.PDF -> pdf(source, folder, onProgress)
                    Comics.Kind.ZIP -> if (ext == "epub") epub(source, folder, onProgress) else archive(source, folder, onProgress)
                    Comics.Kind.OTHER -> archive(source, folder, onProgress)
                }
                if (count == 0) throw ImportFailure(ImportError.EMPTY)
                count
            } finally {
                source.delete()
            }
        }

    private fun check(folder: File, total: Long) {
        if (total > MAX_TOTAL) throw ImportFailure(ImportError.TOO_BIG)
        if (folder.usableSpace < MIN_FREE) throw ImportFailure(ImportError.STORAGE)
    }

    fun pageFile(folder: File, index: Int) = File(folder, "%04d".format(java.util.Locale.ROOT, index))

    /** CBZ وCBR وCB7 وCBT. الأسماء داخل الملف للترتيب فقط، ولا تُستخدم مساراتٍ على الجهاز. */
    private fun CoroutineScope.archive(source: File, folder: File, progress: (Int, Int) -> Unit): Int {
        val pages = mutableListOf<Pair<String, File>>()
        val archive = Archive.readNew()
        try {
            Archive.setCharset(archive, "UTF-8".toByteArray())
            Archive.readSupportFilterAll(archive)
            Archive.readSupportFormatAll(archive)
            Archive.readOpenFileName(archive, source.absolutePath.toByteArray(), 64L * 1024)
            val buffer = ByteBuffer.allocateDirect(64 * 1024)
            val chunk = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                ensureActive()
                val entry = Archive.readNextHeader(archive)
                if (entry == 0L) break
                val name = ArchiveEntry.pathname(entry)?.toString(Charsets.UTF_8) ?: continue
                if (ArchiveEntry.filetype(entry) != ArchiveEntry.AE_IFREG || !Comics.isPage(name)) continue
                if (ArchiveEntry.isEncrypted(entry)) throw ImportFailure(ImportError.LOCKED)
                if (pages.size >= MAX_PAGES) throw ImportFailure(ImportError.TOO_BIG)
                val out = File(folder, "e${pages.size}")
                var size = 0L
                out.outputStream().use { to ->
                    while (true) {
                        ensureActive()
                        buffer.clear()
                        Archive.readData(archive, buffer)
                        buffer.flip()
                        val n = buffer.remaining()
                        if (n == 0) break
                        size += n
                        total += n
                        if (size > MAX_ENTRY) throw ImportFailure(ImportError.TOO_BIG)
                        check(folder, total)
                        buffer.get(chunk, 0, n)
                        to.write(chunk, 0, n)
                    }
                }
                pages += name to out
                progress(pages.size, 0)
            }
        } finally {
            Archive.readFree(archive)
        }
        pages.sortedWith { a, b -> Comics.naturalOrder.compare(a.first, b.first) }
            .forEachIndexed { i, (_, file) -> if (!file.renameTo(pageFile(folder, i))) throw IOException("rename") }
        return pages.size
    }

    private fun CoroutineScope.epub(source: File, folder: File, progress: (Int, Int) -> Unit): Int = ZipFile(source).use { zip ->
        // بعض الملفات بلا فهرس سليم، فنعود إلى ترتيب الأسماء
        val names = Comics.epubPages(zip).ifEmpty {
            zip.entries().asSequence().map { it.name }.filter { Comics.isPage(it) }
                .sortedWith(Comics.naturalOrder).toList()
        }
        if (names.size > MAX_PAGES) throw ImportFailure(ImportError.TOO_BIG)
        var total = 0L
        names.forEachIndexed { i, name ->
            ensureActive()
            val entry = zip.getEntry(name) ?: throw ImportFailure(ImportError.DAMAGED)
            var size = 0L
            zip.getInputStream(entry).use { from ->
                pageFile(folder, i).outputStream().use { to ->
                    val chunk = ByteArray(64 * 1024)
                    while (true) {
                        val n = from.read(chunk)
                        if (n < 0) break
                        size += n
                        total += n
                        if (size > MAX_ENTRY) throw ImportFailure(ImportError.TOO_BIG)
                        check(folder, total)
                        to.write(chunk, 0, n)
                    }
                }
            }
            progress(i + 1, names.size)
        }
        names.size
    }

    private fun CoroutineScope.pdf(source: File, folder: File, progress: (Int, Int) -> Unit): Int =
        ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                if (renderer.pageCount > MAX_PAGES) throw ImportFailure(ImportError.TOO_BIG)
                var total = 0L
                for (i in 0 until renderer.pageCount) {
                    ensureActive()
                    renderer.openPage(i).use { p ->
                        var scale = 1600f / p.width
                        if (p.height * scale > 4096f) scale = 4096f / p.height
                        val bmp = Bitmap.createBitmap(
                            (p.width * scale).toInt().coerceAtLeast(1),
                            (p.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888,
                        )
                        bmp.eraseColor(Color.WHITE) // صفحات PDF شفافة الخلفية
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val out = pageFile(folder, i)
                        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                        bmp.recycle()
                        total += out.length()
                        check(folder, total)
                    }
                    progress(i + 1, renderer.pageCount)
                }
                renderer.pageCount
            }
        }
}
