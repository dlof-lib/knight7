package com.knight7.admin

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.knight7.core.ComicExtractor
import com.knight7.core.ImportError
import com.knight7.core.K7
import com.knight7.core.K7Notice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class FileImportState(
    val running: Boolean = false,
    val name: String = "",
    val done: Int = 0,
    val total: Int = 0,
    val error: ImportError? = null,
    val pages: List<Uri> = emptyList(), // جاهزة ليأخذها نموذج الفصل
)

/** يفك ملف الفصل إلى صفحات على الجهاز، ثم يرفعها النموذج كأي صور مختارة. */
object FileImport {
    val state = MutableStateFlow(FileImportState())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    fun start(context: Context, uri: Uri) {
        if (state.value.running) return
        val c = context.applicationContext
        AdminRepo.dismiss() // إعادة محاولة قديمة قد تشير إلى صفحات سنحذفها
        state.value = FileImportState(running = true)
        job = scope.launch {
            val root = File(c.noBackupFilesDir, "chapter_import")
            val folder = File(root, UUID.randomUUID().toString())
            try {
                root.deleteRecursively()
                check(folder.mkdirs()) { "mkdir" }
                val name = ComicExtractor.displayName(c, uri)
                state.value = FileImportState(running = true, name = name)
                val count = ComicExtractor.extract(c, uri, name, folder) { done, total ->
                    state.value = state.value.copy(done = done, total = total)
                }
                // قائمة أطول قد تتجاوز حد حفظ حالة الشاشة في أندرويد
                if (count > 400) {
                    folder.deleteRecursively()
                    state.value = FileImportState(error = ImportError.LONG_CHAPTER)
                    return@launch
                }
                val pages = (0 until count).map { Uri.fromFile(ComicExtractor.pageFile(folder, it)) }
                state.value = FileImportState(name = name, pages = pages)
            } catch (e: CancellationException) {
                folder.deleteRecursively()
                state.value = FileImportState()
                throw e
            } catch (e: Throwable) {
                folder.deleteRecursively()
                state.value = FileImportState(error = ComicExtractor.reason(e))
            }
        }
    }

    fun cancel() {
        job?.cancel()
    }

    fun consume() {
        state.value = FileImportState()
    }
}

@Composable
fun FileImportCard(file: FileImportState, enabled: Boolean, onPick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = onPick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.FolderZip, null, Modifier.padding(end = 8.dp).size(18.dp))
            Text("فصل كامل من ملف واحد")
        }
        Text(
            "CBZ · CBR · CB7 · CBT · PDF · EPUB", style = MaterialTheme.typography.labelSmall, color = K7.Muted,
        )
        if (file.running) {
            if (file.total > 0) {
                LinearProgressIndicator(
                    progress = { file.done.toFloat() / file.total }, modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            Text("جاري فك ${file.name} · صفحات: ${file.done}", style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { FileImport.cancel() }) { Text("إلغاء") }
        }
        file.error?.let {
            K7Notice(
                Icons.Default.ErrorOutline, it.title, it.body, accent = MaterialTheme.colorScheme.error,
                action = "حسناً", onAction = { FileImport.consume() },
            )
        }
    }
}
