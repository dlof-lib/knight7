package com.knight7.core

data class Achievement(val title: String, val hint: String, val current: Int, val goal: Int) {
    val done: Boolean get() = current >= goal
    val progress: Float get() = (current.toFloat() / goal).coerceIn(0f, 1f)

    /** الوسام الذي ناله القارئ مرة لا يُسحب منه، ولو أضيف محتوى جديد. */
    fun keep(earned: Set<String>) = if (title in earned) copy(current = goal) else this
}

/** أطول سلسلة أيام قراءة متتالية، حتى لا يضيع الوسام بعد انقطاع السلسلة. */
fun longestStreak(days: Set<Long>): Int {
    var best = 0
    for (day in days) {
        if (day - 1 in days) continue // ليس بداية سلسلة
        var length = 1
        while (day + length in days) length++
        best = maxOf(best, length)
    }
    return best
}

/** أوسمة القارئ، تُحسب من بياناته على الجهاز فقط. */
fun achievements(chapters: Int, pages: Int, streak: Int, marks: Int, stickers: Int): List<Achievement> = listOf(
    Achievement("البداية", "أكمل أول فصل", chapters, 1),
    Achievement("المحارب", "أكمل 10 فصول", chapters, 10),
    Achievement("الفارس", "أكمل 25 فصلاً", chapters, 25),
    Achievement("القارئ النهم", "اقرأ 500 صفحة", pages, 500),
    Achievement("المواظب", "اقرأ 7 أيام متتالية", streak, 7),
    Achievement("الوفي", "اقرأ 30 يوماً متتالياً", streak, 30),
    Achievement("الجامع", "احفظ 10 علامات", marks, 10),
    Achievement("صانع الملصقات", "اصنع 5 ملصقات", stickers, 5),
)

/** أوسمة أسرار العالم: كل ملف شخصية سرّ. [found] معرّفات الشخصيات المكتشفة. */
fun secretAchievements(all: List<Character>, found: Set<String>): List<Achievement> {
    fun group(title: String, hint: String, role: String?): Achievement? {
        val members = all.filter { role == null || it.role == role }
        if (members.isEmpty()) return null
        return Achievement(title, hint, members.count { it.id in found }, members.size)
    }
    return listOfNotNull(
        Achievement("أول الأسرار", "افتح ملف أول شخصية", found.size, 1),
        Achievement("كاشف الأسرار", "اكشف 5 ملفات", found.size, 5),
        group("عصبة الأبطال", "اكشف كل الأبطال", "hero"),
        group("مجلس الملوك", "اكشف كل الملوك", "king"),
        group("صائد الأعداء", "اكشف كل الأعداء", "villain"),
        group("حافظ أسرار العالم", "اكشف كل الملفات", null),
    )
}
