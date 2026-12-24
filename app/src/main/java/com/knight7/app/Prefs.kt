package com.knight7.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import java.time.LocalDate
import android.content.Context

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("k7", Context.MODE_PRIVATE)

    fun lastPage(c: Context, chapterId: String): Int = sp(c).getInt("p_$chapterId", 0)
    fun furthest(c: Context, chapterId: String): Int = sp(c).getInt("f_$chapterId", -1)
    fun lastChapter(c: Context): String? = sp(c).getString("last_chapter", null)

    /** يتغير عند تعليم فصل يدوياً حتى تعيد الواجهة رسم حالته. */
    var readVersion by mutableIntStateOf(0)
        private set

    fun setRead(c: Context, chapterId: String, pageCount: Int, read: Boolean) {
        val edit = sp(c).edit().remove("p_$chapterId")
        if (read) edit.putInt("f_$chapterId", (pageCount - 1).coerceAtLeast(0)) else edit.remove("f_$chapterId")
        edit.apply()
        readVersion++
    }

    /** يتغير عند نيل وسام أو كشف سر. */
    var awardsVersion by mutableIntStateOf(0)
        private set

    fun earned(c: Context): Set<String> = sp(c).getStringSet("earned", emptySet()).orEmpty()

    /** يعيد true إن أضيف شيء جديد. */
    fun earn(c: Context, ids: Collection<String>): Boolean {
        val old = earned(c)
        if (old.containsAll(ids)) return false
        sp(c).edit().putStringSet("earned", old + ids).apply()
        awardsVersion++
        return true
    }

    /** وضع المؤلف: إظهار ملاحظاته بعد قراءة الفصل. */
    fun authorMode(c: Context): Boolean = sp(c).getBoolean("author_mode", true)
    fun setAuthorMode(c: Context, v: Boolean) = sp(c).edit().putBoolean("author_mode", v).apply()

    /** حسابات المؤلف التي فتحها القارئ. */
    fun visitedLinks(c: Context): Set<String> = sp(c).getStringSet("visited", emptySet()).orEmpty()
    fun visitLink(c: Context, url: String) =
        sp(c).edit().putStringSet("visited", visitedLinks(c) + url).apply()

    fun readingDays(c: Context): Set<Long> =
        sp(c).getStringSet("days", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    private fun markToday(c: Context) {
        val today = LocalDate.now().toEpochDay().toString()
        val days = sp(c).getStringSet("days", emptySet()).orEmpty()
        if (today !in days) sp(c).edit().putStringSet("days", days + today).apply()
    }

    fun saveProgress(c: Context, chapterId: String, page: Int) {
        markToday(c)
        sp(c).edit()
            .putInt("p_$chapterId", page)
            .putInt("f_$chapterId", maxOf(page, furthest(c, chapterId)))
            .apply()
        // الملفات المستوردة لا تأخذ مكان «تابع القراءة» للفصول الرسمية
        if (!isLocalBook(chapterId)) sp(c).edit().putString("last_chapter", chapterId).apply()
    }

    /** دفء الصفحة للقراءة الليلية من 0 إلى 0.35 */
    fun warm(c: Context): Float = sp(c).getFloat("warm", 0f)
    fun setWarm(c: Context, v: Float) = sp(c).edit().putFloat("warm", v).apply()

    /** رقم آخر فصل رآه القارئ (-1 = لم يُحدَّد بعد). */
    fun lastSeen(c: Context): Long = sp(c).getLong("seen", -1L)
    fun setLastSeen(c: Context, n: Long) = sp(c).edit().putLong("seen", n).apply()

    /** آخر فصل عُرض إعلانه داخل التطبيق (-1 = أول تشغيل). */
    fun popupSeen(c: Context): Long = sp(c).getLong("popup", -1L)
    fun setPopupSeen(c: Context, n: Long) = sp(c).edit().putLong("popup", n).apply()

    fun announced(c: Context): String = sp(c).getString("announced", "") ?: ""
    fun setAnnounced(c: Context, key: String) = sp(c).edit().putString("announced", key).apply()

    fun vertical(c: Context): Boolean = sp(c).getBoolean("vertical", false)
    fun setVertical(c: Context, v: Boolean) = sp(c).edit().putBoolean("vertical", v).apply()

    /** true = يمين ← يسار (أسلوب المانجا). */
    fun rtl(c: Context): Boolean = sp(c).getBoolean("rtl", true)
    fun setRtl(c: Context, v: Boolean) = sp(c).edit().putBoolean("rtl", v).apply()

    fun keepOn(c: Context): Boolean = sp(c).getBoolean("keep_on", true)
    fun setKeepOn(c: Context, v: Boolean) = sp(c).edit().putBoolean("keep_on", v).apply()

    fun tapZones(c: Context): Boolean = sp(c).getBoolean("tap_zones", true)
    fun setTapZones(c: Context, v: Boolean) = sp(c).edit().putBoolean("tap_zones", v).apply()

    /** تعتيم الصفحة من 0 إلى 0.7 */
    fun dim(c: Context): Float = sp(c).getFloat("dim", 0f)
    fun setDim(c: Context, v: Float) = sp(c).edit().putFloat("dim", v).apply()

    /** وضع التركيز (على طريقة عمر): إخفاء الأشرطة وتظليل الأطراف. */
    fun focus(c: Context): Boolean = sp(c).getBoolean("focus", false)
    fun setFocus(c: Context, v: Boolean) = sp(c).edit().putBoolean("focus", v).apply()

    /** دخول وضع التركيز تلقائياً في لوحات القتال المحددة. */
    fun autoFocus(c: Context): Boolean = sp(c).getBoolean("auto_focus", true)
    fun setAutoFocus(c: Context, v: Boolean) = sp(c).edit().putBoolean("auto_focus", v).apply()

    /** الأدوات المخفية: تُفتح بسر في الإعدادات وتبقى مفتوحة. */
    fun toolsUnlocked(c: Context): Boolean = sp(c).getBoolean("tools", false)
    fun setToolsUnlocked(c: Context, v: Boolean) = sp(c).edit().putBoolean("tools", v).apply()

    /** إشعار عند صدور فصل جديد (مفعّل افتراضياً). */
    fun notifyChapters(c: Context): Boolean = sp(c).getBoolean("notify_chapters", true)
    fun setNotifyChapters(c: Context, v: Boolean) = sp(c).edit().putBoolean("notify_chapters", v).apply()

    /** تنبيه قبل نزول الفصل بساعة (اختياري). */
    fun preAlert(c: Context): Boolean = sp(c).getBoolean("pre_alert", false)
    fun setPreAlert(c: Context, v: Boolean) = sp(c).edit().putBoolean("pre_alert", v).apply()
    fun preAnnounced(c: Context): String = sp(c).getString("pre_announced", "") ?: ""
    fun setPreAnnounced(c: Context, v: String) = sp(c).edit().putString("pre_announced", v).apply()

    /** تقليب الصفحات بأزرار الصوت (مغلق افتراضياً). */
    fun volumeKeys(c: Context): Boolean = sp(c).getBoolean("volume_keys", false)
    fun setVolumeKeys(c: Context, v: Boolean) = sp(c).edit().putBoolean("volume_keys", v).apply()

    /** اهتزاز خفيف عند تقليب الصفحة (مغلق افتراضياً). */
    fun haptic(c: Context): Boolean = sp(c).getBoolean("haptic", false)
    fun setHaptic(c: Context, v: Boolean) = sp(c).edit().putBoolean("haptic", v).apply()

    /** مجموع وقت القراءة الفعلي بالثواني (والتطبيق في المقدمة فقط). */
    fun readSeconds(c: Context): Long = sp(c).getLong("read_seconds", 0L)
    fun addReadSeconds(c: Context, s: Int) = sp(c).edit().putLong("read_seconds", readSeconds(c) + s).apply()

    /** هدف القراءة الأسبوعي بعدد الأيام (3 أو 5 أو 7). */
    /** الأجنحة التي فتحها القارئ، وما سُئل عنه عند آخر صفحة. */
    fun wingOpened(c: Context, chapterId: String): Boolean =
        sp(c).getStringSet("wings_opened", emptySet())!!.contains(chapterId)
    fun markWingOpened(c: Context, chapterId: String) {
        val s = sp(c).getStringSet("wings_opened", emptySet())!!.toMutableSet().apply { add(chapterId) }
        sp(c).edit().putStringSet("wings_opened", s).apply()
        readVersion++
    }
    fun wingPrompted(c: Context, chapterId: String): Boolean =
        sp(c).getStringSet("wings_prompted", emptySet())!!.contains(chapterId)
    fun markWingPrompted(c: Context, chapterId: String) {
        val s = sp(c).getStringSet("wings_prompted", emptySet())!!.toMutableSet().apply { add(chapterId) }
        sp(c).edit().putStringSet("wings_prompted", s).apply()
    }

    fun weeklyGoal(c: Context): Int = sp(c).getInt("weekly_goal", 5)
    fun setWeeklyGoal(c: Context, v: Int) = sp(c).edit().putInt("weekly_goal", v).apply()

    fun background(c: Context): Int = sp(c).getInt("bg", 0)
    fun setBackground(c: Context, v: Int) = sp(c).edit().putInt("bg", v).apply()

    /** سرعة التمرير التلقائي (dp في الثانية). */
    fun scrollSpeed(c: Context): Float = sp(c).getFloat("speed", 60f)
    fun setScrollSpeed(c: Context, v: Float) = sp(c).edit().putFloat("speed", v).apply()

    /** تذكير الراحة بالدقائق (0 = متوقف). */
    fun restMinutes(c: Context): Int = sp(c).getInt("rest", 0)
    fun setRestMinutes(c: Context, v: Int) = sp(c).edit().putInt("rest", v).apply()

    /** اتجاه الشاشة أثناء القراءة: 0 تلقائي، 1 طولي، 2 عرضي. */
    fun orientation(c: Context): Int = sp(c).getInt("orientation", 0)
    fun setOrientation(c: Context, v: Int) = sp(c).edit().putInt("orientation", v).apply()

    fun dailyReminder(c: Context): Boolean = sp(c).getBoolean("daily", false)
    fun setDailyReminder(c: Context, v: Boolean) = sp(c).edit().putBoolean("daily", v).apply()

    /** أعلى رقم فصل فتحه القارئ (لمنع حرق الشخصيات). */
    fun reached(c: Context): Long = sp(c).getLong("reached", 1L)
    fun setReached(c: Context, n: Long) {
        if (n > reached(c)) sp(c).edit().putLong("reached", n).apply()
    }

    fun spoilerGuard(c: Context): Boolean = sp(c).getBoolean("spoiler", true)
    fun setSpoilerGuard(c: Context, v: Boolean) = sp(c).edit().putBoolean("spoiler", v).apply()

    fun bookmarks(c: Context): List<Bookmark> =
        sp(c).getStringSet("marks", emptySet()).orEmpty().mapNotNull { s ->
            val p = s.split('|')
            val number = p.getOrNull(1)?.toLongOrNull()
            val page = p.getOrNull(2)?.toIntOrNull()
            if (number == null || page == null) null else Bookmark(p[0], number, page)
        }.sortedWith(compareBy<Bookmark> { it.number }.thenBy { it.page })

    fun toggleBookmark(c: Context, b: Bookmark) {
        val set = sp(c).getStringSet("marks", emptySet()).orEmpty().toMutableSet()
        val key = "${b.chapterId}|${b.number}|${b.page}"
        if (!set.remove(key)) set.add(key)
        sp(c).edit().putStringSet("marks", set).apply()
    }
}

data class Bookmark(val chapterId: String, val number: Long, val page: Int)
