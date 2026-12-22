package com.knight7.app

object Config {
    // ضع هنا UID حسابك (من Firebase Console > Authentication) — نفس القيمة الموجودة في firestore.rules.
    // إن تركته فارغاً فأي حساب مسجّل يُعامل كمدير داخل التطبيق (الحماية الفعلية تكون من قواعد Firestore).
    const val ADMIN_UID = ""

    const val PAGE_MAX_WIDTH = 1600
    const val PAGE_MAX_BYTES = 850_000   // حد مستند Firestore 1MiB
    const val THUMB_WIDTH = 360
    const val THUMB_MAX_BYTES = 45_000
}

data class Chapter(
    val id: String,
    val number: Long,
    val title: String,
    val summary: String,
    val pageCount: Int,
    val cover: ByteArray?,
    val published: Boolean,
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
)

data class UploadState(
    val busy: Boolean = false,
    val message: String = "",
    val successSeq: Int = 0,
)

data class LatestMeta(val number: Long, val title: String)

val WORK_TYPES = listOf(
    "character" to "شخصيات",
    "cover" to "أغلفة",
    "video" to "فيديو",
    "info" to "معلومات",
    "other" to "أخرى",
)
