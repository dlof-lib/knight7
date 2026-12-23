package com.knight7.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.knight7.core.ArchiveTool
import com.knight7.core.ComicExtractor
import com.knight7.core.Comics
import com.knight7.core.K7
import com.knight7.core.K7TopBar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * الأدوات المخفية: تُفتح بالضغط 7 مرات على سطر «مساحة الصفحات المحفوظة» في الإعدادات.
 * 1) فك الملفات المضغوطة  2) تحويل صور إلى CBZ  3) بصمة ملف (SHA-256 وMD5).
 */
@Composable
fun HiddenToolsDialog(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
                K7TopBar(
                    "الأدوات المخفية", subtitle = "للهاتف · تعمل دون إنترنت",
                    onBack = onClose, backIcon = Icons.Default.Close, backLabel = "إغلاق",
                )
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExtractTool()
                    CbzTool()
                    HashTool()
                }
            }
        }
    }
}

@Composable
private fun ToolCard(title: String, desc: String, icon: ImageVector, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = K7.Panel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = K7.Gold, modifier = Modifier.size(24.dp))
                Text(title, color = K7.Paper, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
            }
            Text(desc, color = K7.Muted)
            content()
        }
    }
}

// ---------------------------------------------------------------- فك الضغط

@Composable
private fun ExtractTool() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<Uri?>(null) }
    var names by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        val src = source
        if (tree == null || src == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            status = "جاري الفك…"
            status = try {
                val r = ArchiveTool.extract(ctx, src, tree) { n -> status = "تم فك $n ملف…" }
                "تم فك ${r.done} ملف" + if (r.skipped > 0) " · تخطّينا ${r.skipped} (مشفرة)" else ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "فشل الفك: ${e.localizedMessage ?: "ملف تالف أو غير مدعوم"}"
            }
            busy = false
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        source = uri
        names = emptyList()
        busy = true
        scope.launch {
            status = "جاري قراءة الملف…"
            try {
                names = ArchiveTool.list(ctx, uri)
                status = if (names.isEmpty()) "لا ملفات داخل الأرشيف" else "${names.size} ملف داخل الأرشيف"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                source = null
                status = "تعذر فتح الملف: ${e.localizedMessage ?: "غير مدعوم"}"
            }
            busy = false
        }
    }

    ToolCard(
        "فك الملفات المضغوطة",
        "ZIP وRAR وRAR5 و7Z وTAR وGZ وغيرها. اختر الملف ثم المجلد الذي تريد الفك إليه.",
        Icons.Default.FolderZip,
    ) {
        Button(enabled = !busy, onClick = { pickFile.launch(arrayOf("*/*")) }) { Text("اختيار ملف مضغوط") }
        if (names.isNotEmpty()) {
            Text(
                names.take(6).joinToString("\n") { "• $it" } + if (names.size > 6) "\n… و${names.size - 6} غيرها" else "",
                color = K7.Paper,
            )
            Button(enabled = !busy, onClick = { pickTree.launch(null) }) { Text("اختيار مجلد الوجهة وفك الكل") }
        }
        if (status.isNotEmpty()) Text(status, color = K7.Gold)
    }
}

// ---------------------------------------------------------------- صور إلى CBZ

@Composable
private fun CbzTool() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var images by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { out ->
        if (out == null || images.isEmpty()) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            status = try {
                val sorted = withContext(Dispatchers.IO) {
                    images.map { ComicExtractor.displayName(ctx, it) to it }
                        .sortedWith { a, b -> Comics.naturalOrder.compare(a.first, b.first) }
                }
                withContext(Dispatchers.IO) {
                    val stream = ctx.contentResolver.openOutputStream(out) ?: error("تعذر الكتابة")
                    ZipOutputStream(stream.buffered()).use { zip ->
                        zip.setLevel(0) // الصور مضغوطة أصلاً
                        sorted.forEachIndexed { i, (name, uri) ->
                            val ext = name.substringAfterLast('.', "jpg").lowercase().take(5)
                            zip.putNextEntry(ZipEntry("%04d.%s".format(java.util.Locale.ROOT, i + 1, ext)))
                            ctx.contentResolver.openInputStream(uri)?.use { it.copyTo(zip, 64 * 1024) }
                            zip.closeEntry()
                        }
                    }
                }
                "تم إنشاء ملف CBZ من ${sorted.size} صورة"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "فشل الإنشاء: ${e.localizedMessage ?: "خطأ غير معروف"}"
            }
            busy = false
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { list ->
        if (list.isEmpty()) return@rememberLauncherForActivityResult
        images = list
        status = "${list.size} صورة محددة، وتُرتَّب بأسمائها"
    }

    ToolCard(
        "صور إلى CBZ",
        "اجمع صور فصل في ملف CBZ واحد يفتحه أي قارئ مانغا، ويمكنك استيراده في «مكتبتي».",
        Icons.Default.PhotoLibrary,
    ) {
        Button(enabled = !busy, onClick = { pick.launch(arrayOf("image/*")) }) { Text("اختيار الصور") }
        if (images.isNotEmpty()) {
            OutlinedButton(enabled = !busy, onClick = { create.launch("KNIGHT7.cbz") }) { Text("حفظ كملف CBZ") }
        }
        if (status.isNotEmpty()) Text(status, color = K7.Gold)
    }
}

// ---------------------------------------------------------------- بصمة الملف

@Composable
private fun HashTool() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var sha by remember { mutableStateOf("") }
    var md5 by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        sha = ""; md5 = ""
        scope.launch {
            status = "جاري الحساب…"
            try {
                sha = ArchiveTool.hash(ctx, uri, "SHA-256")
                md5 = ArchiveTool.hash(ctx, uri, "MD5")
                status = "تم. اضغط النسخ ثم قارنها ببصمة الموقع الأصلي."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "تعذر قراءة الملف"
            }
            busy = false
        }
    }

    ToolCard(
        "بصمة الملف",
        "تحقق أن ملفاً حمّلته سليم وغير معدّل، بمقارنة بصمته ببصمة مصدره.",
        Icons.Default.Fingerprint,
    ) {
        Button(enabled = !busy, onClick = { pick.launch(arrayOf("*/*")) }) { Text("اختيار ملف") }
        if (sha.isNotEmpty()) {
            Text("SHA-256\n\u2066$sha\u2069", color = K7.Paper)
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(sha)) }) { Text("نسخ SHA-256") }
            Text("MD5\n\u2066$md5\u2069", color = K7.Paper)
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(md5)) }) { Text("نسخ MD5") }
        }
        if (status.isNotEmpty()) Text(status, color = K7.Gold)
    }
}
