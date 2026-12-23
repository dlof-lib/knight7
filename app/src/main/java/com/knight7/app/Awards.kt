package com.knight7.app

import android.content.Context
import android.widget.Toast
import com.knight7.core.Chapter
import com.knight7.core.Character
import com.knight7.core.achievements
import com.knight7.core.secretAchievements

/** منح الأوسمة لحظة استحقاقها وتنبيه القارئ. */
object Awards {
    fun chapterKey(id: String) = "ch_$id"
    fun secretKey(id: String) = "sec_$id"

    fun isComplete(c: Context, ch: Chapter): Boolean =
        chapterKey(ch.id) in Prefs.earned(c) ||
            (ch.pageCount > 0 && Prefs.furthest(c, ch.id) + 1 >= ch.pageCount)

    fun found(c: Context, all: List<Character>): Set<String> {
        val earned = Prefs.earned(c)
        return all.filter { secretKey(it.id) in earned }.map { it.id }.toSet()
    }

    /** [wasRead] = كان مقروءاً قبل هذه اللحظة، فيُسجَّل بصمت. */
    fun chapterFinished(c: Context, ch: Chapter, published: List<Chapter>, wasRead: Boolean) {
        if (!Prefs.earn(c, listOf(chapterKey(ch.id))) || wasRead) return
        val count = published.count { isComplete(c, it) }
        val milestones = achievements(count, 0, 0, 0, 0).filter { it.done }
        Prefs.earn(c, milestones.map { it.title })
        announce(c, listOf("وسام الفصل ${ch.number}") + milestones.filter { it.goal == count }.map { it.title })
    }

    fun discover(c: Context, character: Character, all: List<Character>) {
        // لا يُحتسب ملف شخصية لم يصل القارئ إلى فصلها، حتى لو كان منع الحرق متوقفاً
        if ((character.firstChapter ?: 0L) > Prefs.reached(c)) return
        val before = secretAchievements(all, found(c, all)).filter { it.done }.map { it.title }.toSet()
        if (!Prefs.earn(c, listOf(secretKey(character.id)))) return
        val after = secretAchievements(all, found(c, all)).filter { it.done }.map { it.title }
        Prefs.earn(c, after)
        announce(c, listOf("سر جديد: ${character.name}") + (after - before).map { "وسام $it" })
    }

    private fun announce(c: Context, lines: List<String>) =
        Toast.makeText(c.applicationContext, "🏅 " + lines.joinToString("\n"), Toast.LENGTH_LONG).show()
}
