package com.knight7.app

import android.content.Context

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("k7", Context.MODE_PRIVATE)

    fun lastPage(c: Context, chapterId: String): Int = sp(c).getInt("p_$chapterId", 0)
    fun setLastPage(c: Context, chapterId: String, page: Int) =
        sp(c).edit().putInt("p_$chapterId", page).apply()

    /** رقم آخر فصل رآه القارئ (-1 = لم يُحدَّد بعد). */
    fun lastSeen(c: Context): Long = sp(c).getLong("seen", -1L)
    fun setLastSeen(c: Context, n: Long) = sp(c).edit().putLong("seen", n).apply()

    fun vertical(c: Context): Boolean = sp(c).getBoolean("vertical", false)
    fun setVertical(c: Context, v: Boolean) = sp(c).edit().putBoolean("vertical", v).apply()
}
