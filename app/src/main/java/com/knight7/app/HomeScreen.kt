package com.knight7.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(onOpen: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Home, null) }, label = { Text("الفصول") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Star, null) }, label = { Text("الأعمال") }
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 },
                    icon = { Icon(Icons.Default.Lock, null) }, label = { Text("الإدارة") }
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).statusBarsPadding().fillMaxSize()) {
            when (tab) {
                0 -> ChaptersTab(onOpen)
                1 -> WorksTab()
                else -> AdminTab()
            }
        }
    }
}

// ---------------------------------------------------------------- الفصول

@Composable
private fun ChaptersTab(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val st by remember { Repo.chapters() }.collectAsState(ListState())
    val user by remember { Repo.authFlow() }.collectAsState(Repo.user)
    val admin = Repo.isAdmin(user)
    val list = st.list.filter { it.published || admin }

    // نسجّل أحدث فصل شاهده القارئ حتى لا يصله إشعار عن فصل يعرفه
    LaunchedEffect(st.list) {
        val m = st.list.filter { it.published }.maxOfOrNull { it.number }
        if (m != null && m > Prefs.lastSeen(ctx)) Prefs.setLastSeen(ctx, m)
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            "الفارس 7", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
        )
        Text(
            "حرب الملوك", style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
        )
        when {
            !st.loaded -> CenterBox { CircularProgressIndicator() }
            st.error != null -> CenterBox { Text(st.error ?: "", color = MaterialTheme.colorScheme.error) }
            list.isEmpty() -> CenterBox { Text("لا توجد فصول بعد") }
            else -> LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { ChapterCard(it, onOpen) }
            }
        }
    }
}

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun ChapterCard(c: Chapter, onOpen: (String) -> Unit) {
    val img = remember(c.cover) { c.cover?.let { ImageUtils.decode(it)?.asImageBitmap() } }
    Card(
        onClick = { onOpen(c.id) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(100.dp, 117.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF222222))
            ) {
                if (img != null) {
                    Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "الفصل ${c.number}", color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(c.title, style = MaterialTheme.typography.titleMedium)
                if (c.summary.isNotBlank()) {
                    Text(
                        c.summary, style = MaterialTheme.typography.bodySmall, maxLines = 3,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "${c.pageCount} صفحة" + if (!c.published) " · غير منشور" else "",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

// ---------------------------------------------------------------- الأعمال

@Composable
private fun WorksTab() {
    val st by remember { Repo.works() }.collectAsState(ListState())
    var filter by rememberSaveable { mutableStateOf("all") }
    var open by remember { mutableStateOf<Work?>(null) }
    val list = st.list.filter { filter == "all" || it.type == filter }

    Column(Modifier.fillMaxSize()) {
        Text(
            "الأعمال المرتبطة", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("all" to "الكل") + WORK_TYPES) { (k, l) ->
                FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(l) })
            }
        }
        when {
            !st.loaded -> CenterBox { CircularProgressIndicator() }
            st.error != null -> CenterBox { Text(st.error ?: "", color = MaterialTheme.colorScheme.error) }
            list.isEmpty() -> CenterBox { Text("لا توجد أعمال هنا بعد") }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { w -> WorkCard(w) { open = w } }
            }
        }
    }
    open?.let { WorkDialog(it) { open = null } }
}

@Composable
private fun WorkCard(w: Work, onClick: () -> Unit) {
    val img = remember(w.thumb) { w.thumb?.let { ImageUtils.decode(it)?.asImageBitmap() } }
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(140.dp).background(Color(0xFF222222))) {
                if (img != null) {
                    Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Text(
                w.title, modifier = Modifier.padding(8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun WorkDialog(w: Work, onClose: () -> Unit) {
    val uri = LocalUriHandler.current
    val img by produceState<ImageBitmap?>(null, w.id) {
        value = try {
            Repo.blob("works/${w.id}/files/main")?.let {
                withContext(Dispatchers.Default) { ImageUtils.decode(it)?.asImageBitmap() }
            }
        } catch (e: Exception) {
            null
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Column(
                Modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, null) }
                    Text(w.title, style = MaterialTheme.typography.titleLarge)
                }
                val i = img
                if (i != null) {
                    Image(i, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                } else {
                    CircularProgressIndicator()
                }
                if (w.description.isNotBlank()) Text(w.description)
                if (w.link.isNotBlank()) {
                    Button(onClick = { runCatching { uri.openUri(w.link) } }) { Text("فتح الرابط") }
                }
            }
        }
    }
}
