package com.knight7.core

/** أرقام ناقصة بين أول فصل وآخره (بحد أقصى [limit]). */
fun missingNumbers(numbers: List<Long>, limit: Int = 10): List<Long> {
    val have = numbers.toSortedSet()
    if (have.isEmpty()) return emptyList()
    return generateSequence(have.first()) { it + 1 }.takeWhile { it < have.last() }
        .filter { it !in have }.take(limit).toList()
}

fun duplicateNumbers(numbers: List<Long>): List<Long> =
    numbers.groupBy { it }.filter { it.value.size > 1 }.keys.sorted()
