package com.knight7.app

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * صورة الحساب تُستخرج من رابطه، وتُحفظ على الجهاز:
 * - تيليغرام ويوتيوب: من صفحة الحساب نفسها (وسم og:image)، ثم unavatar.io احتياطاً.
 * - إنستغرام وX: من خدمة unavatar.io لأن صفحاتهما تطلب تسجيل الدخول أو JavaScript.
 * تُحدَّث مرة كل يوم، وتغيير الرابط يجلب صورة الرابط الجديد.
 */
object AccountPhotos {
    private const val FRESH_MS = 24 * 60 * 60 * 1000L
    private const val RETRY_MS = 6 * 60 * 60 * 1000L
    private const val MAX_PAGE = 2_000_000
    private const val MAX_IMAGE = 3_000_000
    private val lock = Mutex()

    private fun file(c: Context, link: String) =
        File(File(c.filesDir, "avatars"), Integer.toHexString(link.hashCode()) + ".img")

    /** النسخة المحفوظة، دون اتصال بالشبكة. */
    suspend fun cached(c: Context, link: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { file(c, link).takeIf { it.exists() }?.readBytes() }.getOrNull()
    }

    /** يجلب صورة جديدة إن قدمت المحفوظة. يعيد null إن لم يلزم أو تعذر، فتبقى القديمة. */
    suspend fun refresh(c: Context, link: String): ByteArray? = withContext(Dispatchers.IO) {
        lock.withLock {
            val target = file(c, link)
            val failed = File(target.path + ".failed")
            val now = System.currentTimeMillis()
            if (target.exists() && now - target.lastModified() < FRESH_MS) return@withLock null
            if (failed.exists() && now - failed.lastModified() < RETRY_MS) return@withLock null
            target.parentFile?.mkdirs()

            var answered = false
            for (source in sources(link)) {
                try {
                    val bytes = source() ?: run { answered = true; null } ?: continue
                    val tmp = File(target.path + ".tmp")
                    tmp.writeBytes(bytes)
                    if (!tmp.renameTo(target)) tmp.delete()
                    failed.delete()
                    return@withLock bytes
                } catch (e: IOException) {
                    // انقطاع الشبكة: نعيد المحاولة في المرة القادمة
                } catch (e: RuntimeException) {
                    answered = true
                }
            }
            // الخادم ردّ دون صورة: ننتظر قبل السؤال من جديد حتى لا نستهلك الحصة اليومية
            if (answered) runCatching { failed.writeText("") }
            null
        }
    }

    /** مصادر الصورة بالترتيب حسب نطاق الرابط. */
    private fun sources(link: String): List<() -> ByteArray?> {
        val uri = Uri.parse(link)
        val host = uri.host.orEmpty().removePrefix("www.")
        val user = uri.pathSegments.firstOrNull()?.removePrefix("@") ?: return emptyList()
        fun service(name: String): () -> ByteArray? = { image("https://unavatar.io/$name/$user?fallback=false") }
        val page: () -> ByteArray? = { ogImage(link)?.let(::image) }
        return when (host) {
            "t.me" -> listOf(page, service("telegram"))
            "youtube.com" -> listOf(page, service("youtube"))
            "instagram.com" -> listOf(service("instagram"))
            "x.com", "twitter.com" -> listOf(service("x"))
            else -> listOf(page)
        }
    }

    private fun ogImage(page: String): String? {
        val html = String(download(page, MAX_PAGE) ?: return null, Charsets.UTF_8)
        val url = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""")
            .find(html)?.groupValues?.get(1)?.replace("&amp;", "&") ?: return null
        // شعار تيليغرام العام يعني أن القناة بلا صورة
        return url.takeIf { it.startsWith("https://") && "t_logo" !in it }
    }

    private fun image(url: String): ByteArray? {
        val bytes = download(url, MAX_IMAGE) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        return bytes.takeIf { bounds.outWidth > 0 && bounds.outHeight > 0 }
    }

    /** null = رد غير ناجح أو أكبر من الحد. */
    private fun download(url: String, max: Int): ByteArray? {
        val con = URL(url).openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 10_000
            con.readTimeout = 10_000
            con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Knight7")
            con.setRequestProperty("Accept-Language", "en")
            if (con.responseCode != 200) return null
            val out = ByteArrayOutputStream()
            con.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (out.size() + n > max) return null
                    out.write(buffer, 0, n)
                }
            }
            return out.toByteArray()
        } finally {
            con.disconnect()
        }
    }
}

/** صورة الرابط: المحفوظة فوراً ثم الأحدث إن وُجدت. */
@Composable
fun rememberLinkPhoto(link: String): ByteArray? {
    val context = LocalContext.current.applicationContext
    val bytes by produceState<ByteArray?>(null, link) {
        value = AccountPhotos.cached(context, link)
        AccountPhotos.refresh(context, link)?.let { value = it }
    }
    return bytes
}
