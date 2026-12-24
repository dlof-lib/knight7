package com.knight7.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.knight7.core.K7
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.WORK_TYPES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun <T> List<T>.swap(a: Int, b: Int): List<T> =
    toMutableList().also { val t = it[a]; it[a] = it[b]; it[b] = t }

@Composable
fun NewChapterForm() {
    val ctx = LocalContext.current
    val job by AdminRepo.job.collectAsState()
    val chapters by remember { Repo.chapters() }.collectAsState(ListState())
    var number by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var summary by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var volume by rememberSaveable { mutableStateOf("") }
    var publish by rememberSaveable { mutableStateOf(true) }
    var picked by rememberSaveable { mutableStateOf(listOf<Uri>()) }
    var seenSeq by rememberSaveable { mutableIntStateOf(job.successSeq) }

    val maxNum = chapters.list.maxOfOrNull { it.number } ?: 0L
    val lastVolume = chapters.list.maxByOrNull { it.number }?.volume ?: 1
    LaunchedEffect(lastVolume, chapters.loaded) { if (volume.isBlank() && chapters.loaded) volume = lastVolume.toString() }
    LaunchedEffect(maxNum) { if (number.isBlank() && chapters.loaded) number = (maxNum + 1).toString() }
    LaunchedEffect(job.successSeq) {
        if (job.successSeq > seenSeq) {
            seenSeq = job.successSeq
            title = ""; summary = ""; note = ""; picked = emptyList(); number = (maxNum + 1).toString()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        picked = (picked + uris).distinct()
    }
    val file by FileImport.state.collectAsState()
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) FileImport.start(ctx, uri)
    }
    // الملف المفكوك يحل محل الصفحات المختارة، ويقترح اسمه عنواناً
    LaunchedEffect(file.pages) {
        if (file.pages.isNotEmpty()) {
            picked = file.pages
            if (title.isBlank()) title = file.name.substringBeforeLast('.')
            FileImport.consume()
        }
    }
    val num = number.toLongOrNull()
    val duplicate = chapters.list.any { it.number == num }
    val cmyk by produceState(emptyList<String>(), picked) {
        value = withContext(Dispatchers.IO) {
            picked.filter { Encoder.isCmyk(ctx, it) }.map { Encoder.displayName(ctx, it) }
        }
    }
    val canSend = !job.busy && !file.running && num != null && !duplicate && title.isNotBlank() && picked.isNotEmpty()

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(
                number, { number = it.filter { ch -> ch.isDigit() } }, label = { Text("رقم الفصل") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = duplicate,
                supportingText = { if (duplicate) Text("يوجد فصل بهذا الرقم") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                volume, { volume = it.filter { ch -> ch.isDigit() }.take(3) }, label = { Text("المجلد (الجزء)") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text("مثال: 1 للمجلد الأول") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                title, { title = it }, label = { Text("عنوان الفصل") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                summary, { summary = it }, label = { Text("لمحة (اختياري)") }, minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                note, { note = it }, label = { Text("ملاحظة المؤلف (تظهر بعد قراءة الفصل)") }, minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            FileImportCard(file, enabled = !job.busy && !file.running) { filePicker.launch(arrayOf("*/*")) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picker.launch("image/*") }) { Text("إضافة صفحات") }
                OutlinedButton(
                    enabled = picked.size > 1,
                    onClick = { picked = picked.sortedBy { naturalKey(Encoder.displayName(ctx, it)) } }
                ) { Text("ترتيب بالاسم") }
                TextButton(enabled = picked.isNotEmpty(), onClick = { picked = emptyList() }) { Text("مسح") }
            }
        }
        item { Text("${picked.size} صفحة — الغلاف من الصفحة الأولى", color = K7.Muted) }
        if (cmyk.isNotEmpty()) item {
            Text(
                "تنبيه ألوان: هذه الملفات بنظام CMYK، صدّرها بنظام RGB (sRGB) ثم أعد اختيارها:\n" +
                    cmyk.joinToString("، "),
                color = MaterialTheme.colorScheme.error
            )
        }
        itemsIndexed(picked, key = { _, u -> u.toString() }) { i, u ->
            val bmp = rememberPreview(u, 140)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", Modifier.size(28.dp), color = K7.Crimson)
                if (bmp != null) Image(bmp, null, Modifier.size(48.dp, 60.dp), contentScale = ContentScale.Crop)
                Text(
                    Encoder.displayName(ctx, u), Modifier.weight(1f).padding(horizontal = 8.dp), maxLines = 1,
                    style = MaterialTheme.typography.bodySmall
                )
                IconButton(onClick = { picked = picked.swap(i, i - 1) }, enabled = i > 0) {
                    Icon(Icons.Default.KeyboardArrowUp, "أعلى")
                }
                IconButton(onClick = { picked = picked.swap(i, i + 1) }, enabled = i < picked.lastIndex) {
                    Icon(Icons.Default.KeyboardArrowDown, "أسفل")
                }
                IconButton(onClick = { picked = picked.filterIndexed { k, _ -> k != i } }) {
                    Icon(Icons.Default.Close, "إزالة")
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("نشر للقراء فوراً", Modifier.weight(1f))
                Switch(checked = publish, onCheckedChange = { publish = it })
            }
        }
        item {
            Button(
                enabled = canSend,
                onClick = {
                    AdminRepo.uploadChapter(ctx, num!!, title.trim(), summary.trim(), picked, publish, note.trim(), volume.toIntOrNull()?.coerceAtLeast(1) ?: 1)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (publish) "نشر الفصل" else "حفظ كمسودة") }
        }
    }
}

@Composable
fun rememberPreview(uri: Uri?, width: Int): ImageBitmap? {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, uri) {
        value = if (uri == null) null else withContext(Dispatchers.Default) {
            runCatching { Encoder.load(ctx, uri, width).asImageBitmap() }.getOrNull()
        }
    }
    return bmp
}

@Composable
fun NewWorkForm() {
    val ctx = LocalContext.current
    val job by AdminRepo.job.collectAsState()
    var type by rememberSaveable { mutableStateOf("cover") }
    var title by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var link by rememberSaveable { mutableStateOf("") }
    var uri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var seenSeq by rememberSaveable { mutableIntStateOf(job.successSeq) }

    LaunchedEffect(job.successSeq) {
        if (job.successSeq > seenSeq) {
            seenSeq = job.successSeq
            title = ""; desc = ""; link = ""; uri = null
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) uri = it }
    val preview = rememberPreview(uri, 500)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(WORK_TYPES.filter { it.first != "character" }) { (k, l) ->
                FilterChip(selected = type == k, onClick = { type = k }, label = { Text(l) })
            }
        }
        OutlinedTextField(
            title, { title = it }, label = { Text("العنوان") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            desc, { desc = it }, label = { Text("الوصف (اختياري)") }, minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            link, { link = it }, label = { Text("رابط (يوتيوب مثلاً — اختياري)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(onClick = { picker.launch("image/*") }) {
            Text(if (uri == null) "اختيار الصورة" else "تغيير الصورة")
        }
        preview?.let { Image(it, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
        Button(
            enabled = !job.busy && title.isNotBlank() && uri != null,
            onClick = { AdminRepo.uploadWork(ctx, type, title.trim(), desc.trim(), link.trim(), uri!!) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("رفع العمل") }
    }
}
