package com.knight7.core

/**
 * مهلات متصاعدة لإعادة المحاولة التلقائية: 5 ثم 10 ثم 20 ثم 40 ثم 60 ثانية، ثم نتوقف.
 * العدّاد محفوظ خارج الواجهة لأن شاشة المشكلة تختفي أثناء كل محاولة.
 */
object RetryPolicy {
    private val delays = intArrayOf(5, 10, 20, 40, 60)

    /** بعد هذه المدة دون محاولات نعتبرها مشكلة جديدة. */
    const val FORGET_MS = 3 * 60_000L

    private val memory = HashMap<String, Pair<Int, Long>>()

    fun attempts(key: String, now: Long): Int {
        val (count, last) = memory[key] ?: return 0
        return if (now - last > FORGET_MS) 0 else count
    }

    /** الثواني قبل المحاولة التالية، أو null إن استُنفدت المحاولات. */
    fun nextDelay(key: String, now: Long): Int? = delays.getOrNull(attempts(key, now))

    fun used(key: String, now: Long) {
        memory[key] = attempts(key, now) + 1 to now
    }

    fun reset(key: String) {
        memory.remove(key)
    }
}
