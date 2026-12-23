package com.knight7.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.knight7.core.Achievement
import com.knight7.core.Chapter
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.secretAchievements
import com.knight7.core.K7
import com.knight7.core.achievements
import com.knight7.core.longestStreak

/** أقسام الأوسمة في «مكتبتي». */
@Composable
fun AchievementsRow(chapters: List<Chapter>, marks: Int) {
    val ctx = LocalContext.current
    Prefs.readVersion
    Stickers.version.collectAsState().value
    Prefs.awardsVersion
    val characters by remember { Repo.characters() }.collectAsState(ListState())
    val earned = Prefs.earned(ctx)
    val done = chapters.count { Awards.isComplete(ctx, it) }
    val pages = chapters.sumOf { (Prefs.furthest(ctx, it.id) + 1).coerceIn(0, it.pageCount) }
    val general = achievements(done, pages, longestStreak(Prefs.readingDays(ctx)), marks, Stickers.list(ctx).size)
        .map { it.keep(earned) }
    val secrets = secretAchievements(characters.list, Awards.found(ctx, characters.list)).map { it.keep(earned) }
    val badges = chapters.sortedBy { it.number }.map {
        Achievement("الفصل ${it.number}", it.title, if (Awards.isComplete(ctx, it)) 1 else 0, 1)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Medals("أوسمة الفصول", badges)
        Medals("أسرار العالم", secrets)
        Medals("أوسمة القارئ", general)
    }
}

@Composable
private fun Medals(title: String, list: List<Achievement>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$title ${list.count { it.done }}/${list.size}", color = K7.Gold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list.sortedByDescending { it.done }) { a ->
                Card(colors = CardDefaults.cardColors(containerColor = K7.PanelHigh)) {
                    Column(
                        Modifier.width(120.dp).padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (a.done) Icons.Default.EmojiEvents else Icons.Default.Lock, null,
                            tint = if (a.done) K7.Gold else K7.Muted,
                        )
                        Text(a.title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        Text(
                            a.hint, style = MaterialTheme.typography.labelSmall, color = K7.Muted,
                            textAlign = TextAlign.Center, minLines = 2, maxLines = 2,
                        )
                        LinearProgressIndicator(progress = { a.progress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
