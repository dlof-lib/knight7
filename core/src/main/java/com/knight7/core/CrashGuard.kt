package com.knight7.core

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString

/**
 * يسجل الخلل غير المتوقع على الجهاز فقط (لا يُرسل شيئاً)، ثم يترك النظام يغلق التطبيق
 * كالمعتاد. عند الفتح التالي تظهر شاشة اعتذار.
 */
object CrashGuard {
    private fun prefs(c: Context) = c.getSharedPreferences("k7_crash", Context.MODE_PRIVATE)

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val report = "Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                    error.stackTraceToString().take(4000)
                // commit لا apply: العملية على وشك الانتهاء
                prefs(app).edit().putString("report", report).commit()
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun pending(c: Context): String? = prefs(c).getString("report", null)
    fun clear(c: Context) = prefs(c).edit().remove("report").apply()
}

/** يعرض شاشة الاعتذار مرة واحدة إن توقف التطبيق سابقاً، ثم [content]. */
@Composable
fun K7CrashGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var report by remember { mutableStateOf(CrashGuard.pending(ctx)) }
    var copied by remember { mutableStateOf(false) }
    val text = report
    if (text == null) {
        content()
    } else {
        K7Problem(
            Problem.CRASH,
            Modifier.background(K7.Ink).safeDrawingPadding(),
            retryLabel = "متابعة",
            onRetry = { CrashGuard.clear(ctx); report = null },
            secondaryLabel = if (copied) "نُسخت التفاصيل ✓" else "نسخ تفاصيل الخطأ",
            onSecondary = { clipboard.setText(AnnotatedString(text)); copied = true },
        )
    }
}
