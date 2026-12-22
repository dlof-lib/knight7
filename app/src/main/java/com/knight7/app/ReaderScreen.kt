package com.knight7.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReaderScreen(chapterId: String, onBack: () -> Unit) {
    var chapter by remember { mutableStateOf<Chapter?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(chapterId) {
        try {
            chapter = Repo.chapter(chapterId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.localizedMessage ?: "تعذر تحميل الفصل"
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val c = chapter
        when {
            c != null -> ReaderContent(c, onBack)
            error != null -> Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(error ?: "", color = Color.White)
                Button(onClick = onBack) { Text("رجوع") }
            }
            else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun ReaderContent(c: Chapter, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val n = c.pageCount.coerceAtLeast(1)
    var vertical by remember { mutableStateOf(Prefs.vertical(ctx)) }
    var bars by remember { mutableStateOf(true) }
    var resume by remember { mutableIntStateOf(Prefs.lastPage(ctx, c.id).coerceIn(0, n - 1)) }
    var current by remember { mutableIntStateOf(resume) }

    Box(Modifier.fillMaxSize()) {
        if (!vertical) {
            val pager = rememberPagerState(initialPage = resume, pageCount = { n })
            LaunchedEffect(pager) {
                snapshotFlow { pager.currentPage }.collect { p ->
                    current = p
                    Prefs.setLastPage(ctx, c.id, p)
                    // تحميل مسبق للصفحتين التاليتين
                    for (k in 1..2) {
                        val j = p + k
                        if (j < n) launch { runCatching { Repo.blob(pagePath(c.id, j)) } }
                    }
                }
            }
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { i ->
                PageImage(c.id, i, zoom = true, onTap = { bars = !bars })
            }
        } else {
            val lazy = rememberLazyListState(initialFirstVisibleItemIndex = resume)
            LaunchedEffect(lazy) {
                snapshotFlow { lazy.firstVisibleItemIndex }.collect { p ->
                    current = p
                    Prefs.setLastPage(ctx, c.id, p)
                }
            }
            LazyColumn(state = lazy, modifier = Modifier.fillMaxSize()) {
                items(n) { i -> PageImage(c.id, i, zoom = false, onTap = { bars = !bars }) }
            }
        }

        AnimatedVisibility(visible = bars, modifier = Modifier.align(Alignment.TopCenter)) {
            Row(
                Modifier.fillMaxWidth().background(Color(0xCC000000)).statusBarsPadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text("الفصل ${c.number}: ${c.title}", color = Color.White, maxLines = 1)
                    Text("${current + 1} / $n", color = Color(0xFFCCCCCC))
                }
                TextButton(onClick = {
                    resume = current
                    vertical = !vertical
                    Prefs.setVertical(ctx, vertical)
                }) { Text(if (vertical) "أفقي" else "عمودي") }
            }
        }
    }
}

private class PageResult(val image: ImageBitmap?, val error: String?)

@Composable
private fun PageImage(chapterId: String, index: Int, zoom: Boolean, onTap: () -> Unit) {
    var retry by remember { mutableIntStateOf(0) }
    val result by produceState<PageResult?>(null, chapterId, index, retry) {
        value = try {
            val b = Repo.blob(pagePath(chapterId, index))
            if (b == null) {
                PageResult(null, "الصفحة غير موجودة")
            } else {
                val bmp = withContext(Dispatchers.Default) { ImageUtils.decode(b) }
                if (bmp == null) PageResult(null, "تعذر فك الصورة") else PageResult(bmp.asImageBitmap(), null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PageResult(null, e.localizedMessage ?: "خطأ في التحميل")
        }
    }
    val boxMod = if (zoom) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(420.dp)
    val r = result
    when {
        r == null -> Box(boxMod, Alignment.Center) { CircularProgressIndicator() }
        r.image == null -> Box(boxMod, Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(r.error ?: "", color = Color.White)
                Button(onClick = { retry++ }) { Text("إعادة المحاولة") }
            }
        }
        zoom -> ZoomImage(r.image, onTap)
        else -> Image(
            r.image, null,
            Modifier.fillMaxWidth().clickable(onClick = onTap),
            contentScale = ContentScale.FillWidth
        )
    }
}

/** نقرة واحدة: إظهار/إخفاء الشريط. نقرتان: تكبير 2.5x وسحب للتنقل داخل الصفحة. */
@Composable
private fun ZoomImage(bmp: ImageBitmap, onTap: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(o: Offset, s: Float): Offset {
        val mx = size.width * (s - 1f) / 2f
        val my = size.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f; offset = Offset.Zero
                        } else scale = 2.5f
                    }
                )
            }
            .then(
                if (scale > 1f) Modifier.pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val ns = (scale * zoom).coerceIn(1f, 5f)
                        scale = ns
                        offset = if (ns == 1f) Offset.Zero else clamp(offset + pan, ns)
                    }
                } else Modifier
            )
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
