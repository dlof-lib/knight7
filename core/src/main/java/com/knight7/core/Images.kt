package com.knight7.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Images {
    private const val MAX_PIXELS = 12_000_000L

    /**
     * فك الصورة بألوان كاملة (ARGB_8888 / sRGB).
     * الإصدار السابق استخدم RGB_565 (16-bit) وهو سبب تشوه الألوان وتقطع التدرجات.
     */
    fun decode(bytes: ByteArray, maxPixels: Long = MAX_PIXELS): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth.toLong() * bounds.outHeight / (sample * sample) > maxPixels) sample *= 2
        val o = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    }

    internal val thumbs = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
}

/** صورة مصغرة تُفك خارج خيط الواجهة وتُحفظ في الذاكرة. */
@Composable
fun rememberThumb(key: String, bytes: ByteArray?): ImageBitmap? {
    val image by produceState(Images.thumbs.get(key)?.asImageBitmap(), key, bytes) {
        if (bytes != null) {
            val bmp = Images.thumbs.get(key) ?: withContext(Dispatchers.Default) { Images.decode(bytes) }
            if (bmp != null) {
                Images.thumbs.put(key, bmp)
                value = bmp.asImageBitmap()
            }
        }
    }
    return image
}
