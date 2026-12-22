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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
        .putExtra(Intent.EXTRA_TEXT, "أقرأ الفصل ${c.number}: ${c.title} من «الفارس 7: حرب الملوك»")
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

/** تأكيد قبل تنزيل كل الفصول. [missing] هي الفصول غير المنزّلة. */
@Composable
fun DownloadAllDialog(missing: List<Chapter>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تنزيل كل الفصول") },
        text = {
            Text(
                if (missing.isEmpty()) "كل الفصول منزّلة على جهازك."
                else "سيتم تنزيل ${missing.size} فصلاً (${missing.sumOf { it.pageCount }} صفحة). يُفضّل استخدام الواي فاي."
            )
        },
        confirmButton = {
            if (missing.isNotEmpty()) {
                TextButton(onClick = { missing.forEach { Downloads.start(ctx, it.id) }; onClose() }) { Text("تنزيل") }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(if (missing.isEmpty()) "حسناً" else "إلغاء") } },
    )
}

/** بطاقة إحصاءات القراءة أعلى «مكتبتي». */
@Composable
fun ReadingStats(chapters: List<Chapter>) {
    val ctx = LocalContext.current
    Prefs.readVersion // إعادة الرسم عند تغيير حالة القراءة
    val done = chapters.count { it.pageCount > 0 && Prefs.furthest(ctx, it.id) + 1 >= it.pageCount }
    val pages = chapters.sumOf { (Prefs.furthest(ctx, it.id) + 1).coerceIn(0, it.pageCount) }
    val streak = readingStreak(Prefs.readingDays(ctx), LocalDate.now().toEpochDay())
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Stat("فصول مكتملة", "$done/${chapters.size}", Modifier.weight(1f))
        Stat("صفحات مقروءة", "$pages", Modifier.weight(1f))
        Stat("أيام متتالية", "$streak", Modifier.weight(1f))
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
