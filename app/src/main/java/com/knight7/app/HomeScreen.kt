package com.knight7.app

import androidx.compose.ui.text.style.TextAlign
import com.knight7.core.K7TopBar
import com.knight7.core.K7SearchBar
import com.knight7.core.K7TopAction
import androidx.compose.foundation.layout.WindowInsets
import com.knight7.core.K7Net
import androidx.compose.material.icons.filled.Refresh
import com.knight7.core.Problem
import com.knight7.core.K7Problem
import com.knight7.core.K7Pending
import com.knight7.core.LoadingChoice
import com.knight7.core.LoadStyle
import com.knight7.core.K7LogoLoader
import com.knight7.core.K7ProgressRing
import com.knight7.core.ChapterListSkeleton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.knight7.core.Chapter
import com.knight7.core.EmptyState
import com.knight7.core.K7
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.Thumb

@Composable
fun HomeScreen(onOpen: (String, Int) -> Unit) {
    val open: (String) -> Unit = { onOpen(it, -1) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        "الفصول" to Icons.Default.MenuBook,
        "الشخصيات" to Icons.Default.Groups,
        "الأعمال" to Icons.Default.Collections,
        "مكتبتي" to Icons.Default.Bookmark,
        "الإعدادات" to Icons.Default.Settings,
    )
    Scaffold(
        // كل تبويب يرسم شريطه العلوي ويتكفل بحاشية شريط النظام
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, null) }, label = { Text(label) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> ChaptersTab(open, onLibrary = { tab = 3 })
                1 -> CharactersTab(open)
                2 -> WorksTab()
                3 -> LibraryTab(onOpen)
                else -> SettingsTab()
            }
        }
    }
}

// ---------------------------------------------------------------- الفصول

@Composable
private fun ChaptersTab(onOpen: (String) -> Unit, onLibrary: () -> Unit) {
    val ctx = LocalContext.current
    var retry by remember { mutableIntStateOf(0) }
    val st by remember(retry) { Repo.chapters() }.collectAsState(ListState())
    val active by remember { Downloads.active(ctx) }.collectAsState(emptyMap())
    val failed by remember { Downloads.failed(ctx) }.collectAsState(emptyMap())
    val version by Downloads.version.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val next by remember { Repo.nextRelease() }.collectAsState(null)
    var popup by remember { mutableStateOf<Chapter?>(null) }
    var oldestFirst by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var searching by rememberSaveable { mutableStateOf(false) }
    Prefs.readVersion // التصفية وشارة «جديد» تتبع التعليم اليدوي

    val published = st.list.filter { it.published }
    val saved = remember(version) { Downloads.list(ctx).map { it.id }.toSet() }
    val shown = published
        .filter {
            when (filter) {
                1 -> Prefs.furthest(ctx, it.id) + 1 < it.pageCount
                2 -> it.id in saved
                else -> true
            }
        }
        .filter { query.isBlank() || it.title.contains(query.trim(), true) || it.number.toString() == query.trim() }
        .let { if (oldestFirst) it.sortedBy { c -> c.number } else it }

    val latest = published.maxByOrNull { it.number }
    LaunchedEffect(latest?.id) {
        val c = latest ?: return@LaunchedEffect
        val seen = Prefs.popupSeen(ctx)
        if (seen < 0) Prefs.setPopupSeen(ctx, c.number) // أول تشغيل: بلا إعلان
        else if (c.number > seen) popup = c
    }
    popup?.let { c ->
        fun close() {
            Prefs.setPopupSeen(ctx, c.number)
            popup = null
        }
        NewChapterDialog(c, onRead = { close(); onOpen(c.id) }, onClose = { close() })
    }

    // أحدث فصل شاهده القارئ، حتى لا يصله إشعار عن فصل يعرفه
    LaunchedEffect(st.list) {
        val m = published.maxOfOrNull { it.number }
        if (m != null && m > Prefs.lastSeen(ctx)) Prefs.setLastSeen(ctx, m)
    }

    Column(Modifier.fillMaxSize()) {
    if (searching) {
        K7SearchBar(query, { query = it }, "رقم الفصل أو عنوانه", { searching = false; query = "" }, banner = true)
    } else {
        K7TopBar(
            "الفارس 7", logo = true, banner = true,
            subtitle = if (published.isEmpty()) "حرب الملوك" else "حرب الملوك · الفصول: ${published.size}",
        ) {
            K7TopAction(Icons.Default.Search, "بحث", { searching = true })
            K7TopAction(Icons.Default.SwapVert, "الأقدم أولاً", { oldestFirst = !oldestFirst }, active = oldestFirst)
        }
    }
    when {
        !st.loaded || (published.isEmpty() && st.fromCache) && st.error == null -> K7Pending(
            { retry++ }, retryKey = "chapters", secondaryLabel = "فتح مكتبتي", onSecondary = onLibrary,
        ) { ChapterListSkeleton() }
        st.error != null -> K7Problem(
            st.problem ?: Problem.UNKNOWN, onRetry = { retry++ }, retryKey = "chapters",
            secondaryLabel = "فتح مكتبتي", onSecondary = onLibrary,
        )
        published.isEmpty() && next == null -> EmptyState(Icons.Default.MenuBook, "لا توجد فصول بعد")
        else -> LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (published.isNotEmpty() && query.isBlank()) item { Hero(published, onOpen) }
            next?.let { n ->
                // يختفي العداد إن كان الفصل المعلن قد نُشر
                if (query.isBlank() && published.none { it.number == n.number }) item { CountdownCard(n) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("الكل", "غير المقروء", "المنزّل").forEachIndexed { i, label ->
                        FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) })
                    }
                }
            }
            items(shown, key = { it.id }) { c ->
                val why = failed[c.id].takeIf { c.id !in saved && c.id !in active }
                ChapterCard(
                    c, onOpen, isNew = c.id == latest?.id && Prefs.furthest(ctx, c.id) < 0,
                    warning = why?.let { "تعذر التنزيل: ${it.title} · اضغط للمحاولة" },
                ) {
                    val p = active[c.id]
                    when {
                        p != null && !K7Net.online -> IconButton(onClick = { Downloads.remove(ctx, c.id) }) {
                            Icon(Icons.Default.CloudOff, "بانتظار الاتصال · اضغط للإلغاء", tint = K7.Muted)
                        }
                        why != null -> IconButton(onClick = { Downloads.start(ctx, c.id) }) {
                            Icon(
                                Icons.Default.Refresh, "إعادة محاولة التنزيل",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        p != null -> IconButton(onClick = { Downloads.remove(ctx, c.id) }) {
                            K7ProgressRing(p)
                        }
                        c.id in saved -> Icon(
                            Icons.Default.DownloadDone, "منزّل",
                            Modifier.padding(12.dp), tint = K7.Gold
                        )
                        else -> IconButton(onClick = { Downloads.start(ctx, c.id) }) {
                            Icon(Icons.Default.Download, "تنزيل")
                        }
                    }
                }
            }
        }
    }
    }
}

/** بطاقة كبيرة: متابعة القراءة، أو أحدث فصل. */
@Composable
private fun Hero(chapters: List<Chapter>, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val last = Prefs.lastChapter(ctx)?.let { id -> chapters.firstOrNull { it.id == id } }
    val latest = chapters.maxByOrNull { it.number } ?: return
    val c = last ?: latest
    Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(20.dp))) {
        Thumb("c_" + c.id, c.cover, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, K7.Ink.copy(alpha = 0.96f)))
            )
        )
        Column(
            Modifier.align(Alignment.BottomStart).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(if (last != null) "تابع القراءة" else "أحدث فصل", color = K7.Gold)
            Text(
                "الفصل ${c.number}: ${c.title}", style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Button(onClick = { onOpen(c.id) }) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text("اقرأ الآن")
            }
        }
    }
}

@Composable
private fun ChapterCard(
    c: Chapter, onOpen: (String) -> Unit, isNew: Boolean = false, warning: String? = null,
    trailing: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    Prefs.readVersion
    val read = Prefs.furthest(ctx, c.id) + 1
    val done = c.pageCount > 0 && read >= c.pageCount
    Card(
        onClick = { onOpen(c.id) },
        colors = CardDefaults.cardColors(containerColor = K7.Panel)
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb("c_" + c.id, c.cover, Modifier.size(76.dp, 100.dp).clip(RoundedCornerShape(10.dp)))
            Column(
                Modifier.weight(1f).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("الفصل ${c.number}", color = K7.Crimson, fontWeight = FontWeight.Bold)
                    if (isNew) {
                        Text(
                            "جديد", color = K7.Ink, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(6.dp))
                                .background(K7.Gold).padding(horizontal = 6.dp)
                        )
                    }
                    if (done) {
                        Icon(
                            Icons.Default.CheckCircle, "مقروء",
                            Modifier.padding(start = 6.dp).size(16.dp), tint = K7.Gold
                        )
                    }
                }
                Text(c.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (c.summary.isNotBlank()) {
                    Text(
                        c.summary, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, color = K7.Muted
                    )
                }
                Text("${c.pageCount} صفحة", style = MaterialTheme.typography.labelSmall, color = K7.Muted)
                if (warning != null) {
                    Text(warning, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                if (read > 0 && !done) {
                    LinearProgressIndicator(
                        progress = { read.toFloat() / c.pageCount.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ChapterMenu(c, done)
                trailing()
            }
        }
    }
}

// ---------------------------------------------------------------- مكتبتي

@Composable
private fun LibraryTab(onOpen: (String, Int) -> Unit) {
    val ctx = LocalContext.current
    val version by Downloads.version.collectAsState()
    val active by remember { Downloads.active(ctx) }.collectAsState(emptyMap())
    val list = remember(version) { Downloads.list(ctx) }
    var marks by remember { mutableStateOf(Prefs.bookmarks(ctx)) }
    val all by remember { Repo.chapters() }.collectAsState(ListState())
    val published = all.list.filter { it.published }

    Column(Modifier.fillMaxSize()) {
    K7TopBar("مكتبتي", logo = true, banner = true, subtitle = "التنزيلات: ${list.size} · العلامات: ${marks.size}")
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (published.isNotEmpty()) item { ReadingStats(published) }
        if (published.isNotEmpty()) item { AchievementsRow(published, marks.size) }
        item { StickerShelf() }
        item { ImportShelf { onOpen(it, -1) } }
        if (list.isEmpty() && active.isEmpty() && marks.isEmpty()) item {
            Text(
                "تظهر هنا الفصول المنزّلة والصفحات التي تحفظ لها علامة",
                Modifier.fillMaxWidth().padding(32.dp), color = K7.Muted, textAlign = TextAlign.Center,
            )
        }
        if (marks.isNotEmpty()) item { Text("العلامات المرجعية", color = K7.Gold) }
        items(marks, key = { "m_${it.chapterId}_${it.page}" }) { m ->
            Card(
                onClick = { onOpen(m.chapterId, m.page) },
                colors = CardDefaults.cardColors(containerColor = K7.Panel)
            ) {
                Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bookmark, null, tint = K7.Gold)
                    val book = if (isLocalBook(m.chapterId)) Imports.book(ctx, m.chapterId)?.title ?: "ملف" else null
                    Text(
                        "${book ?: "الفصل ${m.number}"} · صفحة ${m.page + 1}", Modifier.weight(1f).padding(12.dp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { Prefs.toggleBookmark(ctx, m); marks = Prefs.bookmarks(ctx) }) {
                        Icon(Icons.Default.Delete, "حذف العلامة")
                    }
                }
            }
        }
        if (list.isNotEmpty() || active.isNotEmpty()) item { Text("التنزيلات", color = K7.Gold) }
        if (active.isNotEmpty()) item { Text("جاري تنزيل ${active.size} …", color = K7.Muted) }
        items(list, key = { it.id }) { c ->
            ChapterCard(c, { onOpen(it, -1) }) {
                IconButton(onClick = { Downloads.remove(ctx, c.id) }) {
                    Icon(Icons.Default.Delete, "حذف التنزيل")
                }
            }
        }
    }
    }
}

// ---------------------------------------------------------------- الإعدادات

@Composable
private fun SettingsTab() {
    val ctx = LocalContext.current
    var vertical by remember { mutableStateOf(Prefs.vertical(ctx)) }
    var rtl by remember { mutableStateOf(Prefs.rtl(ctx)) }
    var keepOn by remember { mutableStateOf(Prefs.keepOn(ctx)) }
    var tapZones by remember { mutableStateOf(Prefs.tapZones(ctx)) }
    var spoiler by remember { mutableStateOf(Prefs.spoilerGuard(ctx)) }
    var daily by remember { mutableStateOf(Prefs.dailyReminder(ctx)) }
    var refresh by remember { mutableIntStateOf(0) }
    val mb = remember(refresh) { Downloads.size() / (1024 * 1024) }

    Column(Modifier.fillMaxSize()) {
    K7TopBar("الإعدادات", logo = true, banner = true)
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingSwitch("قراءة عمودية (تمرير متصل)", vertical) { vertical = it; Prefs.setVertical(ctx, it) }
        SettingSwitch("اتجاه المانجا (يمين ← يسار)", rtl) { rtl = it; Prefs.setRtl(ctx, it) }
        SettingSwitch("إبقاء الشاشة مضاءة أثناء القراءة", keepOn) { keepOn = it; Prefs.setKeepOn(ctx, it) }
        SettingSwitch("تقليب الصفحة بلمس الحافة", tapZones) { tapZones = it; Prefs.setTapZones(ctx, it) }
        SettingSwitch("إخفاء الشخصيات التي لم تصل إليها (منع الحرق)", spoiler) {
            spoiler = it; Prefs.setSpoilerGuard(ctx, it)
        }
        SettingSwitch("تذكير يومي بالقراءة (مساءً)", daily) {
            daily = it; Prefs.setDailyReminder(ctx, it); ReadingReminder.schedule(ctx, it)
        }
        Text("شكل التحميل")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LoadStyle.entries.forEach { s ->
                FilterChip(
                    selected = LoadingChoice.style == s,
                    onClick = { LoadingChoice.set(ctx, s) },
                    label = { Text(s.label) }
                )
            }
        }
        K7LogoLoader(96.dp, Modifier.align(Alignment.CenterHorizontally), LoadingChoice.style)
        Spacer(Modifier.height(8.dp))
        Text("مساحة الصفحات المحفوظة: $mb م.ب", color = K7.Muted)
        OutlinedButton(onClick = { Downloads.clearCache(ctx); refresh++ }) {
            Text("مسح الذاكرة المؤقتة (تبقى التنزيلات)")
        }
    }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
