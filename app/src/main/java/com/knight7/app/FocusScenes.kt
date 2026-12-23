package com.knight7.app

/**
 * اللوحات التي يدخل فيها «وضع التركيز» تلقائياً (مشاهد القتال).
 * المفتاح: رقم الفصل. القيمة: نطاقات أرقام الصفحات كما يراها القارئ (تبدأ من 1).
 * عدّل الأرقام ليوافق ترتيب صفحات فصلك، وأضف سطراً لكل فصل جديد.
 */
object FocusScenes {
    private val scenes: Map<Long, List<IntRange>> = mapOf(
        // الفصل 1: تركيز عمر، سبيد سبيم، التفادي، قتال حمزة
        1L to listOf(25..28),
    )

    fun has(chapter: Long, pageIndex: Int): Boolean =
        scenes[chapter]?.any { (pageIndex + 1) in it } == true
}
