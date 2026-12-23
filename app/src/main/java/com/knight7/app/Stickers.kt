package com.knight7.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.knight7.core.CropSquare
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.File

enum class StickerShape(val label: String) { ROUNDED("مربع"), CIRCLE("دائرة") }

/** ملصقات القارئ: ملفات WebP بمقاس 512×512 وأقل من 100 ك.ب كما يطلب واتساب. */
object Stickers {
    private const val SIZE = 512
    private const val MAX_BYTES = 100 * 1024

    private val changes = MutableStateFlow(0)
    val version = changes.asStateFlow()

    fun dir(c: Context): File = File(c.filesDir, "stickers").apply { mkdirs() }

    /** من الأقدم للأحدث، حتى تبقى حزم واتساب ثابتة عند الإضافة. */
    fun list(c: Context): List<File> =
        dir(c).listFiles { f -> f.name.endsWith(".webp") }.orEmpty().sortedBy { it.name }

    fun delete(c: Context, file: File) {
        file.delete()
        changes.value++
    }

    fun save(c: Context, bitmap: Bitmap): Boolean {
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        val bytes = sequenceOf(90, 75, 60, 45, 30, 15).map { quality ->
            ByteArrayOutputStream().also { bitmap.compress(format, quality, it) }.toByteArray()
        }.firstOrNull { it.size <= MAX_BYTES } ?: return false
        return runCatching {
            File(dir(c), "s${System.currentTimeMillis()}.webp").writeBytes(bytes)
            changes.value++
        }.isSuccess
    }

    /** أيقونة الحزمة 96×96 بصيغة PNG. */
    fun tray(c: Context, first: File): File {
        val out = File(c.cacheDir, "tray_${first.nameWithoutExtension}.png")
        if (!out.exists()) {
            val source = BitmapFactory.decodeFile(first.path)
            val small = Bitmap.createScaledBitmap(source, 96, 96, true)
            out.outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return out
    }

    /** يرسم الملصق: إطار أبيض حول الصورة المقصوصة ونص اختياري أسفلها. تُستعمل للمعاينة والحفظ معاً. */
    fun render(source: Bitmap, crop: CropSquare, shape: StickerShape, text: String): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        fun outline(inset: Float): Path {
            val r = RectF(inset, inset, SIZE - inset, SIZE - inset)
            return Path().apply {
                if (shape == StickerShape.CIRCLE) addOval(r, Path.Direction.CW)
                else addRoundRect(r, 56f - inset, 56f - inset, Path.Direction.CW)
            }
        }
        paint.color = Color.WHITE
        canvas.drawPath(outline(16f), paint)
        canvas.save()
        canvas.clipPath(outline(30f))
        val src = Rect(
            crop.left.toInt(), crop.top.toInt(),
            (crop.left + crop.side).toInt(), (crop.top + crop.side).toInt(),
        )
        canvas.drawBitmap(source, src, RectF(30f, 30f, SIZE - 30f, SIZE - 30f), paint)
        canvas.restore()

        if (text.isNotBlank()) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 58f
                typeface = Typeface.DEFAULT_BOLD
            }
            val width = SIZE - 40
            fun layout() = StaticLayout.Builder.obtain(text.trim(), 0, text.trim().length, tp, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(20f, SIZE - layout().height - 14f)
            tp.style = Paint.Style.STROKE
            tp.strokeWidth = 14f
            tp.strokeJoin = Paint.Join.ROUND
            tp.color = Color.BLACK
            layout().draw(canvas)
            tp.style = Paint.Style.FILL
            tp.color = Color.WHITE
            layout().draw(canvas)
            canvas.restore()
        }
        return out
    }
}

/** مشاركة ملف داخل التطبيق مع تطبيق آخر عبر رابط مؤقت. */
fun shareFile(context: Context, file: File, mime: String, title: String, text: String? = null) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (text != null) send.putExtra(Intent.EXTRA_TEXT, text)
        send.clipData = android.content.ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, title))
    }
}
