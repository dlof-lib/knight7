package com.knight7.core

data class Chapter(
    val id: String,
    val number: Long,
    val title: String,
    val summary: String,
    val pageCount: Int,
    val cover: ByteArray?,
    val published: Boolean,
    val authorNote: String = "",
    /** عدد صفحات «الجناح» الإضافية (0 = لا جناح، والمقصود 3). */
    val wingCount: Int = 0,
    /** عنوان الجناح (اختياري)، مثل «ماضي عمر». */
    val wingTitle: String = "",
    /** رقم المجلد (الجزء) الذي ينتمي إليه الفصل: المجلد 1، المجلد 2… */
    val volume: Int = 1,
)

data class Work(
    val id: String,
    val type: String,
    val title: String,
    val description: String,
    val link: String,
    val thumb: ByteArray?,
)

data class ListState<T>(
    val list: List<T> = emptyList(),
    val loaded: Boolean = false,
    val error: String? = null,
    val fromCache: Boolean = false,
    val problem: Problem? = null,
)

data class LatestMeta(val number: Long, val title: String)

val WORK_TYPES = listOf(
    "character" to "شخصيات",
    "cover" to "أغلفة",
    "video" to "فيديو",
    "info" to "معلومات",
    "other" to "أخرى",
)

data class Character(
    val id: String,
    val name: String,
    val nickname: String,
    val role: String,
    val faction: String,
    val bio: String,
    val abilities: String,
    val chapters: List<Long>,
    val thumb: ByteArray?,
) {
    val firstChapter: Long? get() = chapters.minOrNull()
}

val CHARACTER_ROLES = listOf(
    "hero" to "أبطال",
    "king" to "ملوك",
    "ally" to "حلفاء",
    "villain" to "أعداء",
    "other" to "آخرون",
)

/** يحوّل نصاً مثل "1، 3-5" إلى أرقام الفصول. */
fun parseChapterList(text: String): List<Long> =
    text.split(',', '،', ' ').flatMap { part ->
        val bounds = part.trim().split('-')
        val from = bounds.firstOrNull()?.toLongOrNull()
        val to = bounds.lastOrNull()?.toLongOrNull()
        if (from == null || to == null || to < from || to - from > 500) emptyList()
        else (from..to).toList()
    }.distinct().sorted()

/** موعد الفصل القادم وإعلانه (المستند meta/next). */
data class NextRelease(
    val number: Long,
    val title: String,
    val note: String,
    val releaseAt: Long,
    val monthly: Boolean,
    val announce: Boolean,
    val teaser: ByteArray?,
)
