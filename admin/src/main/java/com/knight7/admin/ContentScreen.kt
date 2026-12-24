package com.knight7.admin

import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import com.knight7.core.K7Notice
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.knight7.core.Chapter
import com.knight7.core.K7
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.Thumb
import com.knight7.core.Work

@Composable
fun ContentTab() {
    var retry by remember { mutableIntStateOf(0) }
    val chapters by remember(retry) { Repo.chapters() }.collectAsState(ListState())
    val works by remember(retry) { Repo.works() }.collectAsState(ListState())
    val characters by remember(retry) { Repo.characters() }.collectAsState(ListState())
    val job by AdminRepo.job.collectAsState()
    var edit by remember { mutableStateOf<Chapter?>(null) }
    var delChapter by remember { mutableStateOf<Chapter?>(null) }
    var delWork by remember { mutableStateOf<Work?>(null) }
    var preview by remember { mutableStateOf<Chapter?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val shown = chapters.list.filter {
        when (filter) {
            1 -> it.published
            2 -> !it.published
            3 -> it.authorNote.isBlank()
            else -> true
        } &&
            (query.isBlank() || it.title.contains(query.trim(), true) || it.number.toString() == query.trim())
    }
    val numbers = chapters.list.map { it.number }

    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("منشور", chapters.list.count { it.published }, Modifier.weight(1f))
                Stat("مسودات", chapters.list.count { !it.published }, Modifier.weight(1f))
                Stat("صفحات", chapters.list.sumOf { it.pageCount }, Modifier.weight(1f))
                Stat("أعمال", works.list.size, Modifier.weight(1f))
            }
        }
        (chapters.problem ?: works.problem)?.let { p ->
            item {
                K7Notice(
                    p.icon, p.title, p.body, accent = MaterialTheme.colorScheme.error,
                    action = "إعادة المحاولة", onAction = { retry++ },
                )
            }
        }
        item { SecretsSummary(characters.list) }
        item { Text("الفصول", style = MaterialTheme.typography.titleMedium, color = K7.Crimson) }
        item { ContentTools(query, { query = it }, filter, { filter = it }, numbers) }
        if (shown.isEmpty() && chapters.list.isNotEmpty()) item { Text("لا توجد فصول مطابقة", color = K7.Muted) }
        items(shown, key = { "c" + it.id }) { c ->
            Card(colors = CardDefaults.cardColors(containerColor = K7.Panel)) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Thumb(
                        "c_" + c.id, c.cover,
                        Modifier.size(48.dp, 64.dp).clip(MaterialTheme.shapes.small).clickable { preview = c },
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text("الفصل ${c.number}: ${c.title}", maxLines = 2)
                        Text(
                            "المجلد ${c.volume} · ${c.pageCount} صفحة · " + (if (c.published) "منشور" else "مسودة") + " · اضغط الغلاف للمعاينة",
                            style = MaterialTheme.typography.labelSmall, color = K7.Muted
                        )
                        val cast = characters.list.count { c.number in it.chapters }
                        Text(
                            (if (c.authorNote.isBlank()) "بلا ملاحظة" else "✍️ فيه ملاحظة") + " · الشخصيات: $cast",
                            style = MaterialTheme.typography.labelSmall, color = K7.Gold
                        )
                    }
                    IconButton(enabled = !job.busy, onClick = { AdminRepo.setPublished(c, !c.published) }) {
                        Icon(
                            if (c.published) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            if (c.published) "إخفاء" else "نشر"
                        )
                    }
                    IconButton(enabled = !job.busy, onClick = { edit = c }) { Icon(Icons.Default.Edit, "تعديل") }
                    IconButton(enabled = !job.busy, onClick = { delChapter = c }) { Icon(Icons.Default.Delete, "حذف") }
                }
            }
        }
        item { Text("الأعمال", style = MaterialTheme.typography.titleMedium, color = K7.Crimson) }
        items(works.list, key = { "w" + it.id }) { w ->
            Card(colors = CardDefaults.cardColors(containerColor = K7.Panel)) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Thumb("w_" + w.id, w.thumb, Modifier.size(48.dp).clip(MaterialTheme.shapes.small))
                    Text(w.title, Modifier.weight(1f).padding(horizontal = 10.dp))
                    IconButton(enabled = !job.busy, onClick = { delWork = w }) { Icon(Icons.Default.Delete, "حذف") }
                }
            }
        }
    }

    preview?.let { c -> ChapterPreview(c) { preview = null } }
    edit?.let { c ->
        EditDialog(c, chapters.list, onClose = { edit = null })
    }
    delChapter?.let { c ->
        Confirm("حذف الفصل ${c.number} وكل صفحاته نهائياً؟", { delChapter = null }) { AdminRepo.deleteChapter(c) }
    }
    delWork?.let { w ->
        Confirm("حذف \"${w.title}\"؟", { delWork = null }) { AdminRepo.deleteWork(w) }
    }
}

@Composable
private fun Stat(label: String, value: Int, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = K7.PanelHigh)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", style = MaterialTheme.typography.titleLarge, color = K7.Gold)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun EditDialog(c: Chapter, all: List<Chapter>, onClose: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var volume by remember { mutableStateOf(c.volume.toString()) }
    var wingTitle by remember { mutableStateOf(c.wingTitle) }
    var wingPick by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    val wingPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()
    ) { wingPick = it.take(com.knight7.core.WING_PAGES) }
    var number by remember { mutableStateOf(c.number.toString()) }
    var title by remember { mutableStateOf(c.title) }
    var summary by remember { mutableStateOf(c.summary) }
    var note by remember { mutableStateOf(c.authorNote) }
    val value = number.toLongOrNull()
    val duplicate = all.any { it.id != c.id && it.number == value }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تعديل الفصل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    number, { number = it.filter { ch -> ch.isDigit() } }, label = { Text("الرقم") },
                    isError = duplicate, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    volume, { volume = it.filter { ch -> ch.isDigit() }.take(3) }, label = { Text("المجلد (الجزء)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(title, { title = it }, label = { Text("العنوان") }, singleLine = true)
                OutlinedTextField(summary, { summary = it }, label = { Text("اللمحة") }, minLines = 2)
                OutlinedTextField(note, { note = it }, label = { Text("ملاحظة المؤلف") }, minLines = 3, maxLines = 6)
                Text(
                    "الجناح: " + if (c.wingCount > 0) "مرفوع (${c.wingCount} صفحات)" else "لا يوجد",
                    style = MaterialTheme.typography.labelLarge
                )
                OutlinedTextField(wingTitle, { wingTitle = it }, label = { Text("عنوان الجناح (اختياري)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { wingPicker.launch("image/*") }) {
                        Text(if (wingPick.isEmpty()) "اختيار 3 صور" else "المختار: ${wingPick.size} من 3")
                    }
                    if (wingPick.size == com.knight7.core.WING_PAGES) {
                        TextButton(onClick = { AdminRepo.uploadWing(ctx, c, wingPick, wingTitle.trim()); onClose() }) { Text("رفع الجناح") }
                    }
                    if (c.wingCount > 0) {
                        TextButton(onClick = { AdminRepo.removeWing(c); onClose() }) { Text("حذف الجناح") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = value != null && !duplicate && title.isNotBlank(),
                onClick = { AdminRepo.editChapter(c, value!!, title.trim(), summary.trim(), note.trim(), volume.toIntOrNull()?.coerceAtLeast(1) ?: 1); onClose() }
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

@Composable
private fun Confirm(text: String, onClose: () -> Unit, onYes: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تأكيد") },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onYes(); onClose() }) { Text("حذف") } },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}
