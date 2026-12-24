package com.knight7.app

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.knight7.core.Chapter
import com.knight7.core.K7
import com.knight7.core.readingStreak
import java.time.LocalDate

fun shareChapter(context: Context, c: Chapter) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, ShareKit.chapterText(c))
    runCatching { context.startActivity(Intent.createChooser(send, "مشاركة الفصل")) }
}

/** زر ⋮ على بطاقة الفصل: تعليم كمقروء أو غير مقروء، ومشاركة. */
@Composable
fun ChapterMenu(c: Chapter, done: Boolean) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, "خيارات الفصل", tint = K7.Muted) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(if (done) "تعليم كغير مقروء" else "تعليم كمقروء") },
                leadingIcon = { Icon(if (done) Icons.Default.RemoveDone else Icons.Default.CheckCircle, null) },
                onClick = { open = false; Prefs.setRead(ctx, c.id, c.pageCount, !done) },
            )
            DropdownMenuItem(
                text = { Text("مشاركة") },
                leadingIcon = { Icon(Icons.Default.Share, null) },
                onClick = { open = false; shareChapter(ctx, c) },
            )
        }
    }
}

/** بطاقة إحصاءات القراءة أعلى «مكتبتي»، مع وقت القراءة وهدف الأسبوع. */
@Composable
fun ReadingStats(chapters: List<Chapter>) {
    val ctx = LocalContext.current
    Prefs.readVersion // إعادة الرسم عند تغيير حالة القراءة
    val done = chapters.count { it.pageCount > 0 && Prefs.furthest(ctx, it.id) + 1 >= it.pageCount }
    val pages = chapters.sumOf { (Prefs.furthest(ctx, it.id) + 1).coerceIn(0, it.pageCount) }
    val today = LocalDate.now().toEpochDay()
    val streak = readingStreak(Prefs.readingDays(ctx), today)
    val secs = Prefs.readSeconds(ctx)
    val time = if (secs >= 3600) "${secs / 3600} س ${(secs % 3600) / 60} د" else "${secs / 60} د"
    var goal by remember { mutableIntStateOf(Prefs.weeklyGoal(ctx)) }
    val week = Prefs.readingDays(ctx).count { it in (today - 6)..today }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("فصول مكتملة", "$done/${chapters.size}", Modifier.weight(1f))
            Stat("صفحات مقروءة", "$pages", Modifier.weight(1f))
            Stat("أيام متتالية", "$streak", Modifier.weight(1f))
            Stat("وقت القراءة", time, Modifier.weight(1f))
        }
        val wings = chapters.filter { it.wingCount > 0 }
        if (wings.isNotEmpty()) {
            val opened = wings.count { Prefs.wingOpened(ctx, it.id) }
            Stat("📁 الأجنحة المفتوحة", "$opened/${wings.size}", Modifier.fillMaxWidth())
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = K7.PanelHigh)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (week >= goal) "🎉 حققت هدف الأسبوع: $week من $goal أيام" else "هدف الأسبوع: $week من $goal أيام",
                    color = K7.Gold,
                )
                LinearProgressIndicator(
                    progress = { (week.toFloat() / goal).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = K7.Gold,
                    trackColor = K7.Panel,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("الهدف:", style = MaterialTheme.typography.labelSmall)
                    listOf(3, 5, 7).forEach { g ->
                        FilterChip(
                            selected = goal == g,
                            onClick = { goal = g; Prefs.setWeeklyGoal(ctx, g) },
                            label = { Text("$g أيام") },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = K7.PanelHigh)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = K7.Gold)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}
