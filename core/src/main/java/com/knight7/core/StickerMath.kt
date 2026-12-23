package com.knight7.core

/** مربع القص من الصورة الأصلية بوحدة البكسل. */
data class CropSquare(val left: Float, val top: Float, val side: Float) {
    val centerX: Float get() = left + side / 2
    val centerY: Float get() = top + side / 2
}

/** يحسب مربع القص ويبقيه داخل الصورة. التكبير 1 يعني أكبر مربع ممكن. */
fun cropSquare(width: Int, height: Int, zoom: Float, centerX: Float, centerY: Float): CropSquare {
    val side = minOf(width, height) / zoom.coerceIn(1f, 8f)
    val left = (centerX - side / 2).coerceIn(0f, maxOf(0f, width - side))
    val top = (centerY - side / 2).coerceIn(0f, maxOf(0f, height - side))
    return CropSquare(left, top, side)
}

/** حدود واتساب: من 3 إلى 30 ملصقاً في الحزمة الواحدة. */
const val PACK_MIN = 3
const val PACK_MAX = 30

fun <T> stickerPacks(all: List<T>): List<List<T>> = all.chunked(PACK_MAX)
