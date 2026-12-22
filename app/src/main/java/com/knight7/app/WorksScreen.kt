package com.knight7.app

import com.knight7.core.K7TopBar
import com.knight7.core.K7Notice
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import com.knight7.core.Problem
import com.knight7.core.K7Problem
import com.knight7.core.K7Pending
import androidx.compose.runtime.mutableIntStateOf
import com.knight7.core.GridSkeleton
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.knight7.core.EmptyState
import com.knight7.core.Images
import com.knight7.core.K7
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.Thumb
import com.knight7.core.WORK_TYPES
import com.knight7.core.Work
import com.knight7.core.workPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WorksTab() {
    var retry by remember { mutableIntStateOf(0) }
    val st by remember(retry) { Repo.works() }.collectAsState(ListState())
    var filter by rememberSaveable { mutableStateOf("all") }
    var open by remember { mutableStateOf<Work?>(null) }
    val list = st.list.filter { filter == "all" || it.type == filter }

    Column(Modifier.fillMaxSize()) {
        K7TopBar("الأعمال المرتبطة", logo = true, banner = true)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("all" to "الكل") + WORK_TYPES) { (k, l) ->
                FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(l) })
            }
        }
        when {
            !st.loaded || (st.list.isEmpty() && st.fromCache && st.error == null) ->
                K7Pending({ retry++ }, retryKey = "works") { GridSkeleton() }
            st.error != null -> K7Problem(st.problem ?: Problem.UNKNOWN, onRetry = { retry++ }, retryKey = "works")
            list.isEmpty() -> EmptyState(Icons.Default.Collections, "لا توجد أعمال هنا بعد")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(160.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { w ->
                    Card(onClick = { open = w }, colors = CardDefaults.cardColors(containerColor = K7.Panel)) {
                        Thumb("w_" + w.id, w.thumb, Modifier.fillMaxWidth().height(200.dp))
                        Text(w.title, Modifier.padding(10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    open?.let { WorkDialog(it) { open = null } }
}

@Composable
private fun WorkDialog(w: Work, onClose: () -> Unit) {
    val uri = LocalUriHandler.current
    var retry by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf<Problem?>(null) }
    var linkFailed by remember { mutableStateOf(false) }
    val img by produceState<ImageBitmap?>(null, w.id, retry) {
        failed = null
        value = try {
            withTimeout(30_000) { Repo.blob(workPath(w.id)) }?.let {
                withContext(Dispatchers.Default) { Images.decode(it)?.asImageBitmap() }
                    ?: run { Repo.dropLocal(workPath(w.id)); failed = Problem.IMAGE; null }
            }
        } catch (e: TimeoutCancellationException) {
            failed = Repo.problem(e)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = Repo.problem(e)
            null
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
            K7TopBar(
                w.title, onBack = onClose, backIcon = Icons.Default.Close, backLabel = "إغلاق",
                subtitle = WORK_TYPES.firstOrNull { it.first == w.type }?.second,
            )
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val i = img
                if (i != null) {
                    Image(i, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                } else {
                    Thumb("w_" + w.id, w.thumb, Modifier.fillMaxWidth().height(260.dp))
                }
                failed?.let {
                    K7Notice(
                        it.icon, it.title, "تعرض نسخة مصغرة مؤقتاً.",
                        action = "إعادة المحاولة", onAction = { retry++ },
                    )
                }
                if (w.description.isNotBlank()) Text(w.description)
                if (w.link.isNotBlank()) {
                    Button(onClick = { linkFailed = runCatching { uri.openUri(w.link) }.isFailure }) {
                        Text("فتح الرابط")
                    }
                    if (linkFailed) {
                        Text("نعتذر، تعذر فتح الرابط على هذا الجهاز.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            }
        }
    }
}
