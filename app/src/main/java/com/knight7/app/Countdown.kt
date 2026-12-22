package com.knight7.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.knight7.core.Chapter
import com.knight7.core.K7
import com.knight7.core.NextRelease
import com.knight7.core.Thumb
import com.knight7.core.formatRelease
import com.knight7.core.rememberThumb
import kotlinx.coroutines.delay

/** الوقت الحالي، يتحدث كل ثانية. */
@Composable
fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000 - value % 1000)
        }
    }
    return now
}

@Composable
fun CountdownCard(next: NextRelease) {
    val left = (next.releaseAt - rememberNow()).coerceAtLeast(0) / 1000
    val teaser = rememberThumb("next_${next.number}_${next.teaser?.size ?: 0}", next.teaser)
    Card(colors = CardDefaults.cardColors(containerColor = K7.Panel)) {
        if (teaser != null) {
            Image(teaser, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("الفصل القادم", color = K7.Gold)
            Text(
                "الفصل ${next.number}" + if (next.title.isNotBlank()) ": ${next.title}" else "",
                style = MaterialTheme.typography.titleLarge
            )
            if (next.note.isNotBlank()) Text(next.note, color = K7.Muted)
            if (left > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeBox(left / 86_400, "يوم")
                    TimeBox(left / 3_600 % 24, "ساعة")
                    TimeBox(left / 60 % 60, "دقيقة")
                    TimeBox(left % 60, "ثانية")
                }
                Text(formatRelease(next.releaseAt), style = MaterialTheme.typography.labelMedium, color = K7.Muted)
            } else {
                Text("حان الموعد! ترقّبوا النشر", color = K7.Crimson, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun TimeBox(value: Long, label: String) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).background(K7.PanelHigh).padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value.toString().padStart(2, '0'), style = MaterialTheme.typography.headlineSmall, color = K7.Crimson)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** إعلان يظهر مرة واحدة عند نزول فصل جديد. */
@Composable
fun NewChapterDialog(c: Chapter, onRead: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("نزل فصل جديد!", color = K7.Gold) },
        text = {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Thumb("c_" + c.id, c.cover, Modifier.fillMaxWidth(0.6f).padding(4.dp).aspectRatio(0.72f))
                Text("الفصل ${c.number}: ${c.title}", style = MaterialTheme.typography.titleMedium)
            }
        },
        confirmButton = { Button(onClick = onRead) { Text("اقرأ الآن") } },
        dismissButton = { TextButton(onClick = onClose) { Text("لاحقاً") } },
    )
}
