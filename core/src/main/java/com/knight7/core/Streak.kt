package com.knight7.core

/**
 * عدد أيام القراءة المتتالية. [days] أيام القراءة كأرقام (epoch day).
 * لا تنقطع السلسلة إن لم يقرأ اليوم بعد وكان قد قرأ أمس.
 */
fun readingStreak(days: Set<Long>, today: Long): Int {
    var day = if (today in days) today else today - 1
    var count = 0
    while (day in days) {
        count++
        day--
    }
    return count
}
