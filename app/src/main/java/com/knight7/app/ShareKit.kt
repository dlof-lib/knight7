package com.knight7.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.knight7.core.Chapter
import java.io.File

/** أدوات المشاركة: نصوص غنية، وبطاقة صفحة بشعار، وتنظيف الملفات المؤقتة. */
object ShareKit {
    private const val SERIES = "الفارس 7: حرب الملوك"
    private const val TAG = "#الفارس_7"
    private const val CARD_WIDTH = 1080
    private const val FOOTER = 150
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** نص مشاركة الفصل: العنوان ومقتطف قصير من الملخص. */
    fun chapterText(c: Chapter): String = buildString {
        append("📖 «").append(SERIES).append("»\n")
        append("الفصل ").append(c.number)
        if (c.title.isNotBlank()) append(": ").append(c.title)
        val blurb = c.summary.trim().replace(Regex("\\s+"), " ")
        if (blurb.isNotEmpty()) {
            append("\n\n")
            append(if (blurb.length > 140) blurb.take(140).trimEnd() + "…" else blurb)
        }
        append("\n\n").append(TAG)
    }

    /** وصف قصير يُرفق مع الصورة (يظهر كتعليق في واتساب وتيليجرام). */
    fun pageCaption(number: Long, page: Int, total: Int): String = buildString {
        append("«").append(SERIES).append("»")
        if (number > 0) append(" · الفصل ").append(number)
        if (total > 0) append(" · صفحة ").append(page).append(" من ").append(total)
        append("\n").append(TAG)
    }

    /** ملف مؤقت باسم فريد داخل مجلد share (مسجّل في FileProvider)، وتُحذف القديمة. */
    fun newFile(ctx: Context, prefix: String, ext: String = "jpg"): File {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val now = System.currentTimeMillis()
        dir.listFiles()?.forEach { if (now - it.lastModified() > DAY_MS) it.delete() }
        return File(dir, "$prefix-$now.$ext")
    }

    /** الصفحة بعرض 1080 مع شريط سفلي داكن فيه اسم السلسلة ورقم الفصل والصفحة. */
    fun buildCard(page: Bitmap, number: Long, page1: Int, total: Int): Bitmap {
        val w = CARD_WIDTH
        val h = (page.height.toFloat() * w / page.width).toInt().coerceIn(1, 6000)
        val out = Bitmap.createBitmap(w, h + FOOTER, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.parseColor("#0D0B0C"))
        val src = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        c.drawBitmap(page, null, android.graphics.Rect(0, 0, w, h), src)

        val line = Paint().apply { color = Color.parseColor("#E5383B") }
        c.drawRect(0f, h.toFloat(), w.toFloat(), h + 6f, line)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFC857")
            textSize = 50f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.RIGHT
        }
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5EFE6")
            textSize = 34f
            textAlign = Paint.Align.RIGHT
        }
        c.drawText(SERIES, w - 40f, h + 66f, title)
        val where = buildString {
            if (number > 0) append("الفصل ").append(number)
            if (total > 0) {
                if (isNotEmpty()) append(" · ")
                append("صفحة ").append(page1).append(" من ").append(total)
            }
        }
        if (where.isNotEmpty()) c.drawText(where, w - 40f, h + 116f, sub)
        return out
    }
}
