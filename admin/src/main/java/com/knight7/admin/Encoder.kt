package com.knight7.admin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.DataInputStream

/** ضغط الصور قبل الرفع مع الحفاظ على الألوان قدر الإمكان ضمن حد مستند Firestore. */
object Encoder {
    private const val PAGE_MAX_WIDTH = 1600
    private const val PAGE_MAX_BYTES = 950_000 // حد المستند 1MiB
    private const val THUMB_WIDTH = 420
    private const val THUMB_MAX_BYTES = 70_000

    fun load(context: Context, uri: Uri, maxW: Int): Bitmap {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxW) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
        }
        var bmp = cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("تعذر قراءة الصورة")

        val degrees = runCatching {
            cr.openInputStream(uri)!!.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrDefault(0f)
        if (degrees != 0f) {
            val m = Matrix().apply { postRotate(degrees) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        return if (bmp.width > maxW) scale(bmp, maxW.toFloat() / bmp.width) else bmp
    }

    private fun scale(b: Bitmap, f: Float) = Bitmap.createScaledBitmap(
        b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true
    )

    private fun flatten(b: Bitmap): Bitmap {
        if (!b.hasAlpha()) return b
        val o = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        Canvas(o).apply { drawColor(Color.WHITE); drawBitmap(b, 0f, 0f, null) }
        return o
    }

    private fun Bitmap.encode(format: Bitmap.CompressFormat, q: Int): ByteArray =
        ByteArrayOutputStream().also { compress(format, q, it) }.toByteArray()

    /**
     * WebP بلا فقد إن اتسع (ألوان مطابقة للأصل)، وإلا JPEG بجودة لا تقل عن 80؛
     * وعند الحاجة نصغّر الأبعاد بدل خفض الجودة.
     */
    private fun fit(src: Bitmap, maxBytes: Int): ByteArray {
        var bmp = flatten(src)
        if (Build.VERSION.SDK_INT >= 30) {
            val lossless = bmp.encode(Bitmap.CompressFormat.WEBP_LOSSLESS, 80)
            if (lossless.size <= maxBytes) return lossless
        }
        while (true) {
            for (q in intArrayOf(95, 90, 85, 80)) {
                val out = bmp.encode(Bitmap.CompressFormat.JPEG, q)
                if (out.size <= maxBytes) return out
            }
            if (bmp.width <= 64) return bmp.encode(Bitmap.CompressFormat.JPEG, 70)
            bmp = scale(bmp, 0.88f)
        }
    }

    fun page(context: Context, uri: Uri): ByteArray = fit(load(context, uri, PAGE_MAX_WIDTH), PAGE_MAX_BYTES)

    fun thumb(context: Context, uri: Uri): ByteArray = fit(load(context, uri, THUMB_WIDTH), THUMB_MAX_BYTES)

    fun banner(context: Context, uri: Uri): ByteArray = fit(load(context, uri, 900), 250_000)

    /** صورة حساب: قص مربع من المنتصف ثم 512 بكسل على الأكثر. */
    fun avatar(context: Context, uri: Uri): ByteArray {
        val src = load(context, uri, 1024)
        val side = minOf(src.width, src.height)
        var square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        if (side > 512) square = Bitmap.createScaledBitmap(square, 512, 512, true)
        return fit(square, 120_000)
    }

    /** ملفات JPEG بنظام CMYK (للطباعة) تظهر بألوان خاطئة على كثير من الأجهزة. */
    fun isCmyk(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)!!.use { stream ->
            val s = DataInputStream(stream.buffered())
            if (s.readUnsignedShort() != 0xFFD8) return@use false
            while (true) {
                var marker = s.readUnsignedByte()
                if (marker != 0xFF) return@use false
                while (marker == 0xFF) marker = s.readUnsignedByte()
                val length = s.readUnsignedShort()
                if (marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                    s.skipBytes(5) // الدقة + الارتفاع + العرض
                    return@use s.readUnsignedByte() == 4
                }
                if (marker == 0xDA) return@use false
                var left = length - 2
                while (left > 0) {
                    val skipped = s.skipBytes(left)
                    if (skipped <= 0) return@use false
                    left -= skipped
                }
            }
            @Suppress("UNREACHABLE_CODE")
            false
        }
    }.getOrDefault(false)

    fun displayName(ctx: Context, uri: Uri): String {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(0) ?: ""
        }
        return uri.lastPathSegment ?: ""
    }
}

/** مفتاح ترتيب طبيعي: 2 قبل 10. */
fun naturalKey(s: String): String =
    Regex("\\d+").replace(s.lowercase()) { it.value.padStart(8, '0') }
