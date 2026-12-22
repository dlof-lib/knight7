package com.knight7.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import java.io.ByteArrayOutputStream

object ImageUtils {

    /** يقرأ الصورة ويصغّرها بحيث لا يزيد عرضها عن maxW. */
    fun load(context: Context, uri: Uri, maxW: Int): Bitmap {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxW) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("تعذر قراءة الصورة")
        return if (bmp.width > maxW) {
            Bitmap.createScaledBitmap(bmp, maxW, (bmp.height * maxW.toFloat() / bmp.width).toInt(), true)
        } else bmp
    }

    /** صفحة كاملة: JPEG بحجم لا يتجاوز الحد المسموح لمستند Firestore. */
    fun compress(context: Context, uri: Uri): ByteArray =
        encode(load(context, uri, Config.PAGE_MAX_WIDTH), Config.PAGE_MAX_BYTES, 88)

    /** صورة مصغرة صغيرة تُخزَّن داخل مستند الفصل/العمل. */
    fun thumb(context: Context, uri: Uri): ByteArray =
        encode(load(context, uri, Config.THUMB_WIDTH), Config.THUMB_MAX_BYTES, 80)

    fun decode(bytes: ByteArray): Bitmap? {
        val o = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    }

    private fun flatten(b: Bitmap): Bitmap {
        if (!b.hasAlpha()) return b
        val o = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        Canvas(o).apply { drawColor(Color.WHITE); drawBitmap(b, 0f, 0f, null) }
        return o
    }

    private fun encode(src: Bitmap, maxBytes: Int, startQ: Int): ByteArray {
        var bmp = flatten(src)
        var q = startQ
        while (true) {
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, q, out)
            if (out.size() <= maxBytes || bmp.width <= 64) return out.toByteArray()
            if (q > 50) {
                q -= 10
            } else {
                bmp = Bitmap.createScaledBitmap(
                    bmp, (bmp.width * 0.85f).toInt(), (bmp.height * 0.85f).toInt(), true
                )
                q = startQ - 10
            }
        }
    }
}

/** مفتاح ترتيب طبيعي: 2 قبل 10. */
fun naturalKey(s: String): String =
    Regex("\\d+").replace(s.lowercase()) { it.value.padStart(8, '0') }
