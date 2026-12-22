package com.knight7.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** شكل التحميل الذي اختاره القارئ، محفوظ على الجهاز. */
object LoadingChoice {
    var style by mutableStateOf(LoadStyle.DRAW)
        private set

    private fun prefs(c: Context) = c.getSharedPreferences("k7_loading", Context.MODE_PRIVATE)

    fun init(c: Context) {
        val saved = prefs(c).getString("style", null)
        style = LoadStyle.entries.firstOrNull { it.name == saved } ?: LoadStyle.DRAW
    }

    fun set(c: Context, value: LoadStyle) {
        style = value
        prefs(c).edit().putString("style", value.name).apply()
    }
}
