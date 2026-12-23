package com.knight7.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.knight7.core.K7
import com.knight7.core.K7Notice
import com.knight7.core.Thumb

/** «ملفاتي»: استيراد القصص المصورة من الجهاز وقراءتها. */
@Composable
fun ImportShelf(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val state by Imports.state.collectAsState()
    val version by Imports.version.collectAsState()
    val books = remember(version) { Imports.books(ctx) }
    var deleting by remember { mutableStateOf<LocalBook?>(null) }
    // أنواع MIME لهذه الملفات غير موثوقة، فنعرض كل الملفات ونفحص المحتوى
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        Imports.start(ctx, it)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("ملفاتي", color = K7.Gold)
        Button(
            onClick = { picker.launch(arrayOf("*/*")) }, enabled = !state.running,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.FileOpen, null, Modifier.padding(end = 8.dp).size(18.dp))
            Text("استيراد قصة مصورة")
        }
        Text(
            "CBZ · CBR · CB7 · CBT · PDF · EPUB", style = MaterialTheme.typography.labelSmall,
            color = K7.Muted, modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (state.running) {
            Card(colors = CardDefaults.cardColors(containerColor = K7.PanelHigh)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("جاري استيراد ${state.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (state.total > 0) {
                        LinearProgressIndicator(
                            progress = { state.done.toFloat() / state.total }, modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (state.total > 0) "صفحة ${state.done} من ${state.total}" else "صفحات: ${state.done}",
                            Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = K7.Muted,
                        )
                        TextButton(onClick = { Imports.cancel() }) { Text("إلغاء") }
                    }
                }
            }
        }
        state.failures.firstOrNull()?.let { (name, error) ->
            val more = state.failures.size - 1
            K7Notice(
                Icons.Default.ErrorOutline, error.title,
                "$name: ${error.body}" + if (more > 0) " (وتعذر استيراد $more غيره)" else "",
                accent = MaterialTheme.colorScheme.error,
                action = "حسناً", onAction = { Imports.dismiss() },
            )
        }
        books.forEach { b -> BookCard(b, onOpen) { deleting = b } }
    }

    deleting?.let { b ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف \"${b.title}\"؟") },
            text = { Text("يُحذف من التطبيق فقط، ويبقى الملف الأصلي على جهازك.") },
            confirmButton = { TextButton(onClick = { Imports.delete(ctx, b.id); deleting = null }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun BookCard(b: LocalBook, onOpen: (String) -> Unit, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    val cover = remember(b.id) { Imports.cover(ctx, b.id) }
    val read = (Prefs.furthest(ctx, b.id) + 1).coerceIn(0, b.pageCount)
    Card(onClick = { onOpen(b.id) }, colors = CardDefaults.cardColors(containerColor = K7.Panel)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(b.id, cover, Modifier.size(64.dp, 86.dp).clip(RoundedCornerShape(10.dp)))
            Column(
                Modifier.weight(1f).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(b.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${b.format} · ${b.pageCount} صفحة", style = MaterialTheme.typography.labelSmall, color = K7.Muted)
                if (read > 0) {
                    LinearProgressIndicator(
                        progress = { read.toFloat() / b.pageCount.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "حذف الملف") }
        }
    }
}
