package com.knight7.app

import android.content.pm.ActivityInfo
import kotlinx.coroutines.delay
import com.knight7.core.K7TopBar
import com.knight7.core.K7TopAction
import com.knight7.core.problemOf
import com.knight7.core.isOnline
import com.knight7.core.Problem
import com.knight7.core.K7Problem
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import com.knight7.core.K7Loader
import com.knight7.core.K7Loading
import android.app.Activity
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.knight7.core.Chapter
import androidx.compose.material.icons.filled.Folder
import com.knight7.core.Images
import com.knight7.core.K7
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.pagePath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(chapterId: String, startPage: Int, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var chapter by remember { mutableStateOf<Chapter?>(null) }
    var problem by remember { mutableStateOf<Problem?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var next by remember { mutableStateOf<Chapter?>(null) }
    var previous by remember { mutableStateOf<Chapter?>(null) }

    LaunchedEffect(chapterId, retry) {
        problem = null
        try {
            chapter = if (isLocalBook(chapterId)) {
                Imports.book(ctx, chapterId)?.toChapter() ?: error("الملف محذوف")
            } else {
                Downloads.get(ctx, chapterId) ?: withTimeout(20_000) { Repo.chapter(chapterId) }
            }
        } catch (e: TimeoutCancellationException) {
            problem = if (isOnline(ctx)) Problem.SLOW else Problem.OFFLINE
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            problem = Problem.NOT_FOUND
        } catch (e: Exception) {
            problem = problemOf(ctx, e)
        }
    }
    LaunchedEffect(chapter?.number) {
        val number = chapter?.number ?: return@LaunchedEffect
        if (isLocalBook(chapterId)) return@LaunchedEffect
        Prefs.setReached(ctx, number)
        val online = Repo.chapters().first().list.filter { it.published }
        val all = (online + Downloads.list(ctx)).distinctBy { it.id }
        next = all.filter { it.number > number }.minByOrNull { it.number }
        previous = all.filter { it.number < number }.maxByOrNull { it.number }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val c = chapter
        when {
            c != null -> ReaderContent(c, startPage, previous, next, onBack, onOpen)
            problem != null -> K7Problem(
                problem ?: Problem.UNKNOWN, Modifier.align(Alignment.Center),
                onRetry = { retry++ }, onBack = onBack, retryKey = "reader-$chapterId",
            )
            else -> K7Loading(onRetry = { retry++ }, onBack = onBack)
        }
    }
}

@Composable
private fun ImmersiveMode(showBars: Boolean) {
    val view = LocalView.current
    val ctx = LocalContext.current
    DisposableEffect(showBars) {
        val window = (ctx as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (showBars) controller?.show(WindowInsetsCompat.Type.systemBars())
        else controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    DisposableEffect(Unit) {
        view.keepScreenOn = Prefs.keepOn(ctx)
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun ScreenOrientation(mode: Int) {
    val ctx = LocalContext.current
    DisposableEffect(mode) {
        val activity = ctx as? Activity
        activity?.requestedOrientation = when (mode) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        // عند مغادرة القارئ يعود التطبيق لاتجاه الجهاز (ولا نغيّره أثناء إعادة إنشاء الشاشة بالتدوير)
        onDispose {
            if (activity?.isChangingConfigurations == false) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
}

private val BACKGROUNDS = listOf("أسود" to Color.Black, "رمادي" to Color(0xFF3A3A3A), "ورقي" to K7.Paper)

@Composable
private fun ReaderContent(
    c: Chapter, startPage: Int, previous: Chapter?, next: Chapter?,
    onBack: () -> Unit, onOpen: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val n = c.pageCount.coerceAtLeast(1)
    val local = isLocalBook(c.id)
    var vertical by remember { mutableStateOf(Prefs.vertical(ctx)) }
    var rtl by remember { mutableStateOf(Prefs.rtl(ctx)) }
    var tapZones by remember { mutableStateOf(Prefs.tapZones(ctx)) }
    var dim by remember { mutableFloatStateOf(Prefs.dim(ctx)) }
    var warm by remember { mutableFloatStateOf(Prefs.warm(ctx)) }
    var background by remember { mutableIntStateOf(Prefs.background(ctx).coerceIn(0, BACKGROUNDS.lastIndex)) }
    var speed by remember { mutableFloatStateOf(Prefs.scrollSpeed(ctx)) }
    var auto by remember { mutableStateOf(false) }
    var bars by remember { mutableStateOf(!Prefs.focus(ctx)) }
    var current by remember {
        mutableIntStateOf((if (startPage >= 0) startPage else Prefs.lastPage(ctx, c.id)).coerceIn(0, n - 1))
    }
    var zoomed by remember { mutableStateOf(false) }
    var marks by remember { mutableStateOf(Prefs.bookmarks(ctx)) }
    var showSettings by remember { mutableStateOf(false) }
    var showPages by remember { mutableStateOf(false) }
    var showCast by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    var showWing by remember { mutableStateOf(false) }
    var focus by remember { mutableStateOf(Prefs.focus(ctx)) }
    var autoFocus by remember { mutableStateOf(Prefs.autoFocus(ctx)) }
    val inScene = !local && FocusScenes.has(c.number, current)
    val focusOn = focus || (autoFocus && inScene)
    LaunchedEffect(autoFocus && inScene) { if (autoFocus && inScene) bars = false }
    val release by remember { Repo.nextRelease() }.collectAsState(null)
    ImmersiveMode(bars)
    var orientation by remember { mutableIntStateOf(Prefs.orientation(ctx)) }
    var rest by remember { mutableIntStateOf(Prefs.restMinutes(ctx)) }
    var restNow by remember { mutableStateOf(false) }
    ScreenOrientation(orientation)
    val view = LocalView.current
    LaunchedEffect(rest) {
        if (rest <= 0) return@LaunchedEffect
        var minutes = 0
        while (isActive) {
            delay(60_000)
            if (!view.hasWindowFocus()) continue // لا نحسب الوقت والتطبيق في الخلفية
            if (++minutes >= rest) {
                minutes = 0
                auto = false
                restNow = true
            }
        }
    }

    val marked = marks.any { it.chapterId == c.id && it.page == current }
    val pager: PagerState = rememberPagerState(initialPage = current, pageCount = { n })
    val lazy: LazyListState = rememberLazyListState(initialFirstVisibleItemIndex = current)

    val allChapters by remember { Repo.chapters() }.collectAsState(ListState())

    var authorMode by remember { mutableStateOf(Prefs.authorMode(ctx)) }
    var showNote by remember { mutableStateOf(false) }
    // النسخة الحية أولاً: الملاحظة قد تُضاف أو تُعدَّل بعد تنزيل الفصل
    val note = (allChapters.list.firstOrNull { it.id == c.id } ?: c).authorNote
    val hasNote = authorMode && note.isNotBlank()

    fun onPage(p: Int) {
        current = p
        val finished = !local && c.pageCount > 0 && p == n - 1
        val wasRead = finished && Prefs.furthest(ctx, c.id) >= n - 1
        Prefs.saveProgress(ctx, c.id, p)
        if (finished) Awards.chapterFinished(ctx, c, allChapters.list.filter { it.published }, wasRead)
    }

    fun jump(p: Int) {
        val target = p.coerceIn(0, n - 1)
        current = target
        scope.launch { if (vertical) lazy.scrollToItem(target) else pager.scrollToPage(target) }
    }

    /** x: موضع اللمسة أفقياً من 0 (اليسار) إلى 1 (اليمين). */
    fun tap(x: Float) {
        val forwardSide = if (rtl) x < 0.28f else x > 0.72f
        val backSide = if (rtl) x > 0.72f else x < 0.28f
        when {
            tapZones && !vertical && !zoomed && forwardSide && current < n - 1 ->
                scope.launch { pager.animateScrollToPage(current + 1) }
            tapZones && !vertical && !zoomed && backSide && current > 0 ->
                scope.launch { pager.animateScrollToPage(current - 1) }
            else -> bars = !bars
        }
    }

    // وقت القراءة الفعلي: كل 10 ثوانٍ والنافذة في المقدمة
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(10_000)
            if (view.hasWindowFocus()) Prefs.addReadSeconds(ctx, 10)
        }
    }

    // أزرار الصوت: الخفض = التالية، الرفع = السابقة (تعمل في الوضع الأفقي فقط)
    DisposableEffect(Unit) {
        ReaderKeys.handler = { forward ->
            if (!vertical && !zoomed) {
                val t = current + if (forward) 1 else -1
                if (t in 0 until n) scope.launch { pager.animateScrollToPage(t) }
            }
        }
        onDispose { ReaderKeys.handler = null }
    }

    LaunchedEffect(vertical) {
        if (vertical) {
            lazy.scrollToItem(current)
            snapshotFlow {
                // آخر صفحة قد لا تصبح أول عنصر ظاهر، فنعتبرها مقروءة عند بلوغ النهاية
                if (!lazy.canScrollForward && lazy.layoutInfo.totalItemsCount > 0) n - 1
                else lazy.firstVisibleItemIndex.coerceAtMost(n - 1)
            }.collect { onPage(it) }
        } else {
            auto = false
            pager.scrollToPage(current)
            var lastTick = current
            snapshotFlow { pager.currentPage }.collect { p ->
                if (p != lastTick) {
                    lastTick = p
                    if (Prefs.haptic(ctx)) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                }
                onPage(p)
                zoomed = false
                for (j in p + 1..minOf(p + 2, n - 1)) launch { runCatching { pageBytes(ctx, c.id, j) } }
            }
        }
    }

    LaunchedEffect(auto, speed) {
        if (!auto) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (isActive && auto) {
            val now = withFrameNanos { it }
            val pixels = with(density) { speed.dp.toPx() } * ((now - last) / 1_000_000_000f)
            last = now
            try {
                lazy.scrollBy(pixels)
            } catch (e: CancellationException) {
                if (!isActive) throw e // لمس المستخدم يوقف الخطوة فقط
            }
            if (!lazy.canScrollForward) auto = false
        }
    }

    Box(Modifier.fillMaxSize().background(BACKGROUNDS[background].second)) {
        if (vertical) {
            LazyColumn(state = lazy, modifier = Modifier.fillMaxSize()) {
                items(n) { i ->
                    PageImage(c.id, i, zoom = false, isCurrent = true, onTap = { tap(it) }, onZoom = {})
                }
                if (hasNote) item { NoteButton(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) { showNote = true } }
                if (next != null) item {
                    Button(
                        onClick = { onOpen(next.id) },
                        modifier = Modifier.fillMaxWidth().padding(20.dp).navigationBarsPadding()
                    ) { Text("الفصل التالي: ${next.number}") }
                }
            }
        } else {
            val dir = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !zoomed,
                ) { i ->
                    PageImage(
                        c.id, i, zoom = true, isCurrent = pager.currentPage == i,
                        onTap = { tap(it) },
                        onZoom = { if (pager.currentPage == i) zoomed = it },
                    )
                }
            }
        }

        if (warm > 0f) Box(Modifier.fillMaxSize().background(Color(0xFFFF8A00).copy(alpha = warm)))
        // طبقة التعتيم لا تستقبل اللمس
        if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        // وضع التركيز: تظليل الأطراف ليبقى النظر على مركز الصفحة
        AnimatedVisibility(visible = focusOn, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        0.55f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.8f),
                    )
                )
            )
        }

        if (hasNote && !vertical && !bars && current == n - 1) {
            NoteButton(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) { showNote = true }
        }

        AnimatedVisibility(visible = bars, modifier = Modifier.align(Alignment.TopCenter)) {
            K7TopBar(
                c.title, subtitle = if (local) "ملف مستورد" else "الفصل ${c.number}",
                onBack = onBack, background = Color(0xF2181416),
            ) {
                K7TopAction(
                    if (marked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "علامة مرجعية",
                    { Prefs.toggleBookmark(ctx, Bookmark(c.id, c.number, current)); marks = Prefs.bookmarks(ctx) },
                    active = marked,
                )
                if (!local && c.wingCount > 0) K7TopAction(
                    Icons.Default.Folder, "جناح الفصل", { showWing = true },
                    active = current >= n - 1,
                )
                if (!local) K7TopAction(Icons.Default.Bolt, "مصطلحات الفصل", { showTerms = true })
                if (!local) K7TopAction(Icons.Default.Groups, "شخصيات الفصل", { showCast = true })
                K7TopAction(Icons.Default.Tune, "خيارات القراءة", { showSettings = true })
            }
        }

        AnimatedVisibility(visible = bars, modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier.fillMaxWidth().background(Color(0xE60D0B0C)).navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showPages = true }) {
                        Icon(Icons.Default.GridView, "كل الصفحات", tint = Color.White)
                    }
                    Text("${current + 1} / $n", color = Color.White, modifier = Modifier.padding(horizontal = 12.dp))
                    PageActions(c.id, current, c.number, c.pageCount)
                    if (vertical) {
                        IconButton(onClick = { auto = !auto; if (auto) bars = false }) {
                            Icon(
                                if (auto) Icons.Default.Pause else Icons.Default.PlayArrow,
                                "تمرير تلقائي", tint = K7.Gold
                            )
                        }
                    }
                }
                if (n > 1) {
                    val dir = if (rtl || vertical) LayoutDirection.Rtl else LayoutDirection.Ltr
                    CompositionLocalProvider(LocalLayoutDirection provides dir) {
                        Slider(
                            value = current.toFloat(),
                            valueRange = 0f..(n - 1).toFloat(),
                            onValueChange = { jump(it.roundToInt()) },
                        )
                    }
                }
                if (hasNote && current == n - 1) NoteButton { showNote = true }
                val upcoming = release
                if (!local && next == null && upcoming != null && upcoming.number > c.number && current == n - 1) {
                    val days = (upcoming.releaseAt - System.currentTimeMillis()).coerceAtLeast(0) / 86_400_000
                    Text(
                        if (days > 0) "الفصل ${upcoming.number} بعد $days يوم" else "الفصل ${upcoming.number} قريباً جداً",
                        color = K7.Gold
                    )
                }
                if (!local) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(enabled = previous != null, onClick = { previous?.let { onOpen(it.id) } }) {
                        Text("الفصل السابق")
                    }
                    TextButton(enabled = next != null, onClick = { next?.let { onOpen(it.id) } }) {
                        Text("الفصل التالي")
                    }
                }
            }
        }
    }

    if (restNow) {
        AlertDialog(
            onDismissRequest = { restNow = false },
            title = { Text("استرح قليلاً") },
            text = { Text("تقرأ منذ $rest دقيقة. أرح عينيك وانظر بعيداً لحظات، وصفحتك محفوظة.") },
            confirmButton = { TextButton(onClick = { restNow = false }) { Text("متابعة") } },
        )
    }
    if (showPages) {
        PageGrid(c.id, n, current, onPick = { jump(it); showPages = false }, onClose = { showPages = false })
    }
    if (showCast) ChapterCast(c.number) { showCast = false }
    if (showTerms) CodexDialog(c.number) { showTerms = false }
    var wingPrompt by remember { mutableStateOf(false) }
    LaunchedEffect(current, c.wingCount) {
        if (!local && c.wingCount > 0 && current >= n - 1 && !Prefs.wingPrompted(ctx, c.id)) {
            Prefs.markWingPrompted(ctx, c.id)
            wingPrompt = true
        }
    }
    if (wingPrompt) WingUnlockDialog(c, onOpen = { wingPrompt = false; showWing = true }, onClose = { wingPrompt = false })
    if (showWing) {
        val open = current >= n - 1 || Prefs.furthest(ctx, c.id) >= n - 1
        WingDialog(c, open, pagesLeft = (n - 1 - current).coerceAtLeast(0)) { showWing = false }
    }
    if (showNote) {
        AlertDialog(
            onDismissRequest = { showNote = false },
            title = { Text("ملاحظة المؤلف · الفصل ${c.number}") },
            text = { Text(note, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { showNote = false }) { Text("إغلاق") } },
        )
    }
    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("خيارات القراءة") },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("تم") } },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Option("وضع المؤلف (ملاحظاته بعد الفصل)", authorMode) { authorMode = it; Prefs.setAuthorMode(ctx, it) }
                    Option("وضع التركيز (تظليل الأطراف وإخفاء الأشرطة)", focus) {
                        focus = it; Prefs.setFocus(ctx, it)
                        if (it) { bars = false; showSettings = false }
                    }
                    Option("تركيز تلقائي في لوحات القتال", autoFocus) { autoFocus = it; Prefs.setAutoFocus(ctx, it) }
                    Option("قراءة عمودية", vertical) { vertical = it; zoomed = false; Prefs.setVertical(ctx, it) }
                    Option("اتجاه المانجا (يمين ← يسار)", rtl) { rtl = it; Prefs.setRtl(ctx, it) }
                    Option("تقليب بلمس الحافة", tapZones) { tapZones = it; Prefs.setTapZones(ctx, it) }
                    Text("الخلفية")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BACKGROUNDS.forEachIndexed { i, (label, _) ->
                            FilterChip(
                                selected = background == i,
                                onClick = { background = i; Prefs.setBackground(ctx, i) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text("فلتر دافئ للقراءة الليلية")
                    Slider(value = warm, valueRange = 0f..0.35f, onValueChange = { warm = it; Prefs.setWarm(ctx, it) })
                    Text("تعتيم الشاشة")
                    Slider(value = dim, valueRange = 0f..0.7f, onValueChange = { dim = it; Prefs.setDim(ctx, it) })
                    Text("اتجاه الشاشة")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("تلقائي", "طولي", "عرضي").forEachIndexed { i, label ->
                            FilterChip(
                                selected = orientation == i,
                                onClick = { orientation = i; Prefs.setOrientation(ctx, i) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text("ذكّرني بالراحة (دقائق)")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 20, 40, 60).forEach { m ->
                            FilterChip(
                                selected = rest == m,
                                onClick = { rest = m; Prefs.setRestMinutes(ctx, m) },
                                label = { Text(if (m == 0) "لا" else "$m") }
                            )
                        }
                    }
                    Text("سرعة التمرير التلقائي (الوضع العمودي)")
                    Slider(
                        value = speed, valueRange = 20f..200f,
                        onValueChange = { speed = it; Prefs.setScrollSpeed(ctx, it) }
                    )
                }
            }
        )
    }
}

@Composable
private fun NoteButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick, modifier) { Text("✍️ ملاحظة المؤلف") }
}

@Composable
private fun Option(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** شبكة مصغرات للقفز إلى أي صفحة. */
@Composable
private fun PageGrid(chapterId: String, count: Int, current: Int, onPick: (Int) -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
                K7TopBar(
                    "كل الصفحات", subtitle = "$count صفحة", onBack = onClose,
                    backIcon = Icons.Default.Close, backLabel = "إغلاق",
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(100.dp),
                    state = rememberLazyGridState(initialFirstVisibleItemIndex = current),
                    contentPadding = PaddingValues(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(count) { i ->
                        val context = LocalContext.current
                        val img by produceState<ImageBitmap?>(null, chapterId, i) {
                            value = try {
                                pageBytes(context, chapterId, i)?.let {
                                    withContext(Dispatchers.Default) { Images.decode(it, 120_000)?.asImageBitmap() }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                        }
                        Box(
                            Modifier.height(150.dp).background(K7.PanelHigh)
                                .border(if (i == current) 3.dp else 0.dp, if (i == current) K7.Gold else Color.Transparent)
                                .clickable { onPick(i) },
                            Alignment.BottomCenter
                        ) {
                            img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                            Text(
                                "${i + 1}", color = Color.White,
                                modifier = Modifier.background(Color(0xAA000000)).padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private class PageResult(val image: ImageBitmap?, val problem: Problem?)

@Composable
private fun PageImage(
    chapterId: String, index: Int, zoom: Boolean, isCurrent: Boolean,
    onTap: (Float) -> Unit, onZoom: (Boolean) -> Unit,
) {
    var retry by remember { mutableIntStateOf(0) }
    val ctx = LocalContext.current
    val result by produceState<PageResult?>(null, chapterId, index, retry) {
        value = null // يظهر المؤشر أثناء إعادة المحاولة
        value = try {
            val b = withTimeout(30_000) { pageBytes(ctx, chapterId, index) }
            if (b == null) {
                PageResult(null, Problem.NOT_FOUND)
            } else {
                val bmp = withContext(Dispatchers.Default) { Images.decode(b) }
                if (bmp == null) {
                    val local = isLocalBook(chapterId)
                    if (!local) Repo.dropLocal(pagePath(chapterId, index)) // المحاولة التالية تجلب نسخة جديدة
                    PageResult(null, if (local) Problem.BAD_FILE else Problem.IMAGE)
                } else {
                    PageResult(bmp.asImageBitmap(), null)
                }
            }
        } catch (e: TimeoutCancellationException) {
            PageResult(null, if (isOnline(ctx)) Problem.SLOW else Problem.OFFLINE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PageResult(null, problemOf(ctx, e))
        }
    }
    val boxMod = if (zoom) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(420.dp)
    val r = result
    val image = r?.image
    when {
        r == null -> Box(boxMod, Alignment.Center) { K7Loader() }
        image == null -> Box(
            if (zoom) boxMod else Modifier.fillMaxWidth().height(480.dp), Alignment.Center
        ) {
            K7Problem(
                r.problem ?: Problem.UNKNOWN, onRetry = { retry++ },
                retryKey = "page-$chapterId-$index", compact = true,
            )
        }
        zoom -> ZoomImage(image, isCurrent, onTap, onZoom)
        else -> Image(
            image, null,
            Modifier.fillMaxWidth().clickable { onTap(0.5f) },
            contentScale = ContentScale.FillWidth
        )
    }
}

/** تكبير بإصبعين أو بالنقر المزدوج، دون تعطيل السحب بين الصفحات عند الحجم الطبيعي. */
@Composable
private fun ZoomImage(bmp: ImageBitmap, isCurrent: Boolean, onTap: (Float) -> Unit, onZoom: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // معالج اللمس يُنشأ مرة واحدة، فنقرأ أحدث دالة دائماً
    val tapHandler by rememberUpdatedState(onTap)

    fun apply(s: Float, o: Offset) {
        scale = s
        val mx = size.width * (s - 1f) / 2f
        val my = size.height * (s - 1f) / 2f
        offset = Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
        onZoom(s > 1f)
    }

    LaunchedEffect(isCurrent) {
        if (!isCurrent) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tapHandler(if (size.width > 0) it.x / size.width else 0.5f) },
                    onDoubleTap = { if (scale > 1f) apply(1f, Offset.Zero) else apply(2.5f, Offset.Zero) }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1 || scale > 1f) {
                            val z = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (z != 1f || pan != Offset.Zero) {
                                apply((scale * z).coerceIn(1f, 5f), offset + pan)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Image(
            bmp, null,
            Modifier.fillMaxSize().graphicsLayer(
                scaleX = scale, scaleY = scale,
                translationX = offset.x, translationY = offset.y
            ),
            contentScale = ContentScale.Fit
        )
    }
}
