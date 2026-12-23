package com.knight7.core

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID

/** نتيجة الفك: [done] ملفات استُخرجت، [skipped] ملفات مشفرة أو تعذر فكها. */
data class ExtractResult(val done: Int, val skipped: Int)

/**
 * أداة عامة لفك الملفات المضغوطة (ZIP وRAR وRAR5 و7Z وTAR وGZ وBZ2 وXZ وغيرها)
 * إلى مجلد يختاره المستخدم عبر نظام ملفات أندرويد (SAF).
 */
object ArchiveTool {
    private const val MAX_TOTAL = 4L * 1024 * 1024 * 1024
    private const val MAX_FILES = 20000

    private fun copyToCache(c: Context, uri: Uri): File {
        val f = File(c.cacheDir, "tool_" + UUID.randomUUID())
        val input = c.contentResolver.openInputStream(uri) ?: error("تعذر فتح الملف")
        input.use { from -> f.outputStream().use { to -> from.copyTo(to, 64 * 1024) } }
        return f
    }

    /** يحذف المقاطع الخطرة من المسار: «..» و«.» والفارغة، ويستبدل المحارف الممنوعة. */
    private fun safeParts(path: String): List<String> =
        path.replace('\\', '/').split('/')
            .map { it.trim().replace(Regex("[\\u0000-\\u001F:*?\"<>|]"), "_") }
            .filter { it.isNotEmpty() && it != "." && it != ".." }

    /** أسماء الملفات العادية داخل الأرشيف (للمعاينة قبل الفك). */
    suspend fun list(c: Context, uri: Uri): List<String> = withContext(Dispatchers.IO) {
        val src = copyToCache(c, uri)
        val names = ArrayList<String>()
        val archive = Archive.readNew()
        try {
            Archive.setCharset(archive, "UTF-8".toByteArray())
            Archive.readSupportFilterAll(archive)
            Archive.readSupportFormatAll(archive)
            Archive.readOpenFileName(archive, src.absolutePath.toByteArray(), 64L * 1024)
            while (true) {
                ensureActive()
                val entry = Archive.readNextHeader(archive)
                if (entry == 0L) break
                if (ArchiveEntry.filetype(entry) != ArchiveEntry.AE_IFREG) continue
                val name = ArchiveEntry.pathname(entry)?.toString(Charsets.UTF_8) ?: continue
                names += safeParts(name).joinToString("/")
                if (names.size >= MAX_FILES) break
            }
        } finally {
            Archive.readFree(archive)
            src.delete()
        }
        names
    }

    /** يفك كل الملفات إلى [tree] (رابط مجلد من OpenDocumentTree). */
    suspend fun extract(
        c: Context, uri: Uri, tree: Uri, onProgress: (Int) -> Unit,
    ): ExtractResult = withContext(Dispatchers.IO) {
        val resolver = c.contentResolver
        val rootDoc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val dirs = HashMap<String, Uri>()
        dirs[""] = rootDoc

        fun dirFor(parts: List<String>): Uri {
            var key = ""
            var parent = rootDoc
            for (p in parts) {
                key = if (key.isEmpty()) p else "$key/$p"
                parent = dirs.getOrPut(key) {
                    DocumentsContract.createDocument(resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, p)
                        ?: error("تعذر إنشاء المجلد")
                }
            }
            return parent
        }

        val src = copyToCache(c, uri)
        var done = 0
        var skipped = 0
        var total = 0L
        val archive = Archive.readNew()
        try {
            Archive.setCharset(archive, "UTF-8".toByteArray())
            Archive.readSupportFilterAll(archive)
            Archive.readSupportFormatAll(archive)
            Archive.readOpenFileName(archive, src.absolutePath.toByteArray(), 64L * 1024)
            val buffer = ByteBuffer.allocateDirect(64 * 1024)
            val chunk = ByteArray(64 * 1024)
            while (true) {
                ensureActive()
                val entry = Archive.readNextHeader(archive)
                if (entry == 0L) break
                if (ArchiveEntry.filetype(entry) != ArchiveEntry.AE_IFREG) continue
                val raw = ArchiveEntry.pathname(entry)?.toString(Charsets.UTF_8) ?: continue
                val parts = safeParts(raw)
                if (parts.isEmpty()) continue
                if (ArchiveEntry.isEncrypted(entry)) { skipped++; continue }
                if (done + skipped >= MAX_FILES) error("عدد الملفات كبير جداً")
                val parent = dirFor(parts.dropLast(1))
                val doc = DocumentsContract.createDocument(
                    resolver, parent, "application/octet-stream", parts.last()
                ) ?: error("تعذر إنشاء الملف")
                val out = resolver.openOutputStream(doc) ?: error("تعذر الكتابة")
                out.use { to ->
                    while (true) {
                        ensureActive()
                        buffer.clear()
                        Archive.readData(archive, buffer)
                        buffer.flip()
                        val n = buffer.remaining()
                        if (n == 0) break
                        total += n
                        if (total > MAX_TOTAL) error("الحجم بعد الفك كبير جداً")
                        buffer.get(chunk, 0, n)
                        to.write(chunk, 0, n)
                    }
                }
                done++
                onProgress(done)
            }
        } finally {
            Archive.readFree(archive)
            src.delete()
        }
        ExtractResult(done, skipped)
    }

    /** بصمة الملف بصيغة سداسية عشرية، مثل SHA-256 أو MD5. */
    suspend fun hash(c: Context, uri: Uri, algorithm: String): String = withContext(Dispatchers.IO) {
        val md = MessageDigest.getInstance(algorithm)
        val input = c.contentResolver.openInputStream(uri) ?: error("تعذر فتح الملف")
        input.use {
            val buf = ByteArray(64 * 1024)
            while (true) {
                ensureActive()
                val n = it.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }
}
