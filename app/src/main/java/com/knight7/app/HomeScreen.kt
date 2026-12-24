package com.knight7.app

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.filled.Share
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.OpenInNew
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
import androidx.compose.material.icons.filled.Send
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.knight7.core.Chapter
import androidx.compose.material.icons.filled.Folder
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
    var collapsed by rememberSaveable { mutableStateOf("") } // أرقام المجلدات المطوية، مفصولة بفواصل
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
            // المجلدات: الأحدث أولاً (أو الأقدم أولاً مع زر الترتيب). عند البحث تُعرض الفصول مسطّحة.
            val groups = shown.groupBy { it.volume }.toSortedMap(if (oldestFirst) compareBy<Int> { it } else compareByDescending<Int> { it })
            val grouped = query.isBlank()
            val folded = collapsed.split(',').mapNotNull { it.toIntOrNull() }.toSet()
            val rows = groups.flatMap { (v, list) ->
                if (!grouped) list.map { VolumeRow.Item(it) }
                else listOf<VolumeRow>(VolumeRow.Header(v, list)) + (if (v in folded) emptyList() else list.map { VolumeRow.Item(it) })
            }
            items(rows, key = { if (it is VolumeRow.Item) it.c.id else "v${(it as VolumeRow.Header).v}" }) { row ->
                if (row is VolumeRow.Header) {
                    VolumeHeader(row.v, row.list, row.v in folded) {
                        val set = if (row.v in folded) folded - row.v else folded + row.v
                        collapsed = set.joinToString(",")
                    }
                    return@items
                }
                val c = (row as VolumeRow.Item).c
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${c.pageCount} صفحة", style = MaterialTheme.typography.labelSmall, color = K7.Muted)
                    if (c.wingCount > 0) {
                        Row(
                            Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp))
                                .border(1.dp, K7.Gold, RoundedCornerShape(10.dp))
                                .background(K7.Gold.copy(alpha = 0.12f))
                                .padding(horizontal = 7.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Folder, null, Modifier.size(12.dp), tint = K7.Gold)
                            Text(
                                " " + c.wingTitle.ifBlank { "جناح" }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall, color = K7.Gold,
                            )
                        }
                    }
                }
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
    var volumeKeys by remember { mutableStateOf(Prefs.volumeKeys(ctx)) }
    var haptic by remember { mutableStateOf(Prefs.haptic(ctx)) }
    var notifyNew by remember { mutableStateOf(Prefs.notifyChapters(ctx)) }
    var preAlert by remember { mutableStateOf(Prefs.preAlert(ctx)) }
    var refresh by remember { mutableIntStateOf(0) }
    var taps by remember { mutableIntStateOf(0) }
    var toolsOn by remember { mutableStateOf(Prefs.toolsUnlocked(ctx)) }
    var showTools by remember { mutableStateOf(false) }
    if (showTools) HiddenToolsDialog { showTools = false }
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
        SettingSwitch("تقليب الصفحات بأزرار الصوت (الخفض = التالية)", volumeKeys) { volumeKeys = it; Prefs.setVolumeKeys(ctx, it) }
        SettingSwitch("اهتزاز خفيف عند تقليب الصفحة", haptic) { haptic = it; Prefs.setHaptic(ctx, it) }
        SettingSwitch("إشعار عند صدور فصل جديد", notifyNew) { notifyNew = it; Prefs.setNotifyChapters(ctx, it) }
        SettingSwitch("تنبيه قبل نزول الفصل القادم بساعة", preAlert) { preAlert = it; Prefs.setPreAlert(ctx, it) }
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
        AuthorLinks()
        Text(
            "مساحة الصفحات المحفوظة: $mb م.ب", color = K7.Muted,
            // سر: 7 ضغطات متتالية تفتح الأدوات المخفية
            modifier = Modifier.clickable {
                if (toolsOn) return@clickable
                taps++
                if (taps >= 7) {
                    toolsOn = true; Prefs.setToolsUnlocked(ctx, true)
                    Toast.makeText(ctx, "🔓 فُتحت الأدوات المخفية", Toast.LENGTH_SHORT).show()
                    showTools = true
                }
            },
        )
        if (toolsOn) Button(onClick = { showTools = true }) { Text("🔓 الأدوات المخفية") }
        BackupSection()
        OutlinedButton(onClick = { Downloads.clearCache(ctx); refresh++ }) {
            Text("مسح الذاكرة المؤقتة (تبقى التنزيلات)")
        }
    }
    }
}

/** لكل منصة طابعها: خلفية البطاقة، وشكل خانة الأيقونة، ووصف قصير. */
private class AuthorLink(
    val name: String, val handle: String, val url: String, val icon: ImageVector,
    val caption: String, val background: Brush, val badge: Shape,
    /** يُفتح خارج التطبيق (تطبيق تيليغرام) بدل المتصفح المدمج. */
    val external: Boolean = false,
)

private val AUTHOR_LINKS = listOf(
    AuthorLink(
        "Telegram", "@COMICKNIGHT7", "https://t.me/COMICKNIGHT7", Icons.Default.Send,
        "القناة الرسمية: الفصول والإعلانات",
        Brush.linearGradient(listOf(Color(0xFF2AABEE), Color(0xFF1B6CA8))),
        CircleShape, external = true,
    ),
    AuthorLink(
        "Instagram", "@ab.oxo.pro", "https://www.instagram.com/ab.oxo.pro", Icons.Default.PhotoCamera,
        "الرسومات والكواليس",
        Brush.linearGradient(listOf(Color(0xFF515BD4), Color(0xFFB62D8E), Color(0xFFD9592B))),
        RoundedCornerShape(14.dp),
    ),
    AuthorLink(
        "X", "@aboo_2007", "https://x.com/aboo_2007", Icons.Default.AlternateEmail,
        "الأخبار أولاً بأول",
        Brush.linearGradient(listOf(Color.Black, Color(0xFF26292D))),
        CircleShape,
    ),
    AuthorLink(
        "YouTube", "@2AN0", "https://www.youtube.com/@2AN0", Icons.Default.Videocam,
        "المقاطع والإعلانات",
        Brush.linearGradient(listOf(Color(0xFFC4001A), Color(0xFF4A0009))),
        RoundedCornerShape(8.dp),
    ),
)

@Composable
private fun AuthorLinks() {
    val ctx = LocalContext.current
    var visited by remember { mutableStateOf(Prefs.visitedLinks(ctx)) }
    Card(
        colors = CardDefaults.cardColors(containerColor = K7.Panel),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(K7.Gold, K7.Crimson))),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("تابع المؤلف", style = MaterialTheme.typography.titleLarge, color = K7.Gold)
                    Text("اضغط للفتح داخل التطبيق · اضغط مطولاً للنسخ", style = MaterialTheme.typography.bodySmall, color = K7.Muted)
                }
                IconButton(onClick = {
                    val text = AUTHOR_LINKS.joinToString("\n") { "${it.name}: ${it.url}" }
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    runCatching { ctx.startActivity(Intent.createChooser(send, "مشاركة حسابات المؤلف")) }
                }) { Icon(Icons.Default.Share, "مشاركة الحسابات", tint = K7.Gold) }
            }
            Spacer(Modifier.height(4.dp))
            AUTHOR_LINKS.forEach { link ->
                AuthorRow(link, link.url in visited) {
                    Prefs.visitLink(ctx, link.url)
                    visited = visited + link.url
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AuthorRow(link: AuthorLink, visited: Boolean, onOpened: () -> Unit) {
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var web by remember { mutableStateOf(false) }
    if (web) SocialWebDialog(link.name, link.url) { web = false }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp))
            .background(link.background)
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = source,
                indication = LocalIndication.current,
                onClickLabel = "فتح ${link.name}",
                onLongClickLabel = "نسخ الرابط",
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    clipboard.setText(AnnotatedString(link.url))
                    Toast.makeText(ctx, "نُسخ رابط ${link.name}", Toast.LENGTH_SHORT).show()
                },
                // يُفتح داخل التطبيق (متصفح مدمج)، ويمكن الانتقال للمتصفح من الشريط العلوي
                onClick = {
                    onOpened()
                    if (link.external) {
                        try { uri.openUri(link.url) } catch (e: Exception) {
                            Toast.makeText(ctx, "تعذر فتح الرابط", Toast.LENGTH_SHORT).show()
                        }
                    } else web = true
                },
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(link.badge).background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Icon(link.icon, null, tint = Color.White) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(link.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
            // المعرّف لاتيني: نثبّت اتجاهه حتى لا تنتقل @ إلى آخره
            Text("\u2066${link.handle}\u2069", style = MaterialTheme.typography.bodySmall, color = Color.White)
            Text(link.caption, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
        }
        Icon(
            if (visited) Icons.Default.CheckCircle else Icons.Default.OpenInNew,
            if (visited) "زرته" else null, Modifier.size(20.dp), tint = Color.White,
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}


private sealed class VolumeRow {
    class Header(val v: Int, val list: List<Chapter>) : VolumeRow()
    class Item(val c: Chapter) : VolumeRow()
}

/** عناوين اختيارية للمجلدات؛ عدّلها كما تشاء. */
object VolumeTitles {
    val titles: Map<Int, String> = mapOf(1 to "حرب الملوك")
}

/** رأس مجلد: أغلفة متراصة، رقم كبير، عنوان، شريط تقدم، وسام عند الإكمال. */
@Composable
private fun VolumeHeader(volume: Int, chapters: List<Chapter>, folded: Boolean, onToggle: () -> Unit) {
    val ctx = LocalContext.current
    Prefs.readVersion
    val done = chapters.count { it.pageCount > 0 && Prefs.furthest(ctx, it.id) + 1 >= it.pageCount }
    val complete = done == chapters.size && chapters.isNotEmpty()
    val progress by androidx.compose.animation.core.animateFloatAsState(
        if (chapters.isEmpty()) 0f else done.toFloat() / chapters.size, label = "vol"
    )
    val turn by androidx.compose.animation.core.animateFloatAsState(if (folded) 0f else 90f, label = "turn")
    val covers = chapters.sortedBy { it.number }.take(3)
    Card(
        onClick = onToggle,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (complete) K7.Gold else K7.Crimson.copy(alpha = 0.5f)),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(K7.Crimson.copy(alpha = 0.35f), K7.PanelHigh, K7.Panel)
                    )
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // أغلفة متراصة كأنها كتب على رف
            Box(Modifier.size(78.dp, 96.dp)) {
                covers.forEachIndexed { i, c ->
                    Thumb(
                        "c_" + c.id, c.cover,
                        Modifier.size(54.dp, 76.dp)
                            .align(Alignment.CenterStart)
                            .padding(start = (i * 12).dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, K7.Ink, RoundedCornerShape(8.dp))
                    )
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("المجلد", style = MaterialTheme.typography.labelMedium, color = K7.Muted)
                    Text(
                        " $volume", color = K7.Gold, fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    if (complete) {
                        Text(
                            "  مكتمل ✓", color = K7.Ink, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(K7.Gold)
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                VolumeTitles.titles[volume]?.let {
                    Text(it, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                LinearProgressIndicator(
                    progress = { progress }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                    color = K7.Gold, trackColor = K7.Panel,
                )
                Text(
                    "${chapters.size} فصل · مقروء $done من ${chapters.size}",
                    style = MaterialTheme.typography.labelSmall, color = K7.Muted
                )
            }
            Icon(
                Icons.Default.KeyboardArrowLeft, if (folded) "فتح" else "طي",
                Modifier.size(28.dp).rotate(-turn), tint = K7.Gold,
            )
        }
    }
}
