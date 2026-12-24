package com.knight7.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.knight7.core.Chapter
import com.knight7.core.Images
import com.knight7.core.K7
import com.knight7.core.Repo
import com.knight7.core.wingPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * «الجناح»: مجلد من 3 صفحات إضافية يتبع الفصل.
 * يُفتح عند الوصول إلى آخر صفحة، ولا يدخل في نسبة إكمال الفصل.
 */
@Composable
fun WingDialog(c: Chapter, unlocked: Boolean, pagesLeft: Int = 0, onClose: () -> Unit) {
    if (!unlocked) {
        WingCard(onClose) {
            WingSeal(locked = true)
            Text("جناح الفصل ${c.number}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            if (c.wingTitle.isNotBlank()) Text(c.wingTitle, color = K7.Gold)
            Text(
                "${c.wingCount} صفحات إضافية مختومة. " +
                    if (pagesLeft > 0) "تبقّى $pagesLeft صفحة على فتحه." else "أنهِ الفصل لتفتحه.",
                color = K7.Muted, textAlign = TextAlign.Center,
            )
            TextButton(onClick = onClose) { Text("حسناً", color = K7.Gold) }
        }
        return
    }
    val n = c.wingCount
    val ctx = LocalContext.current
    LaunchedEffect(c.id) { Prefs.markWingOpened(ctx, c.id) }
    val state = rememberPagerState { n }
    val scope = rememberCoroutineScope()
    var zoomed by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state, Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { i ->
                WingPage(c.id, i) { zoomed = it }
            }
            // شريط علوي متدرج
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color(0xE6000000), Color.Transparent)))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(K7.Gold).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Folder, null, tint = K7.Ink, modifier = Modifier.size(16.dp))
                    Text(" جناح", color = K7.Ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        c.wingTitle.ifBlank { "الفصل ${c.number}" }, color = Color.White,
                        fontWeight = FontWeight.Bold, maxLines = 1,
                    )
                    Text("الفصل ${c.number} · ${state.currentPage + 1} / $n", color = Color(0xB3FFFFFF), style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, "إغلاق", tint = Color.White) }
            }
            // شريط مصغّرات سفلي
            Row(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                    .padding(top = 28.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                repeat(n) { i ->
                    val on = i == state.currentPage
                    Box(
                        Modifier.size(46.dp, 64.dp).clip(RoundedCornerShape(6.dp))
                            .border(if (on) 2.dp else 1.dp, if (on) K7.Gold else Color(0x55FFFFFF), RoundedCornerShape(6.dp))
                            .clickable { scope.launch { state.animateScrollToPage(i) } }
                    ) { WingThumb(c.id, i, on) }
                }
            }
        }
    }
}

/** نافذة فتح الجناح عند آخر صفحة. */
@Composable
fun WingUnlockDialog(c: Chapter, onOpen: () -> Unit, onClose: () -> Unit) {
    WingCard(onClose) {
        WingSeal(locked = false)
        Text("فُتح جناح الفصل ${c.number}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(c.wingTitle.ifBlank { "صفحات إضافية" }, color = K7.Gold)
        Text("${c.wingCount} صفحات لا تُحسب من الفصل.", color = K7.Muted, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            TextButton(onClick = onClose) { Text("لاحقاً", color = K7.Muted) }
            Button(onClick = onOpen, colors = ButtonDefaults.buttonColors(containerColor = K7.Gold, contentColor = K7.Ink)) {
                Text("افتح الجناح", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WingCard(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(K7.PanelHigh, K7.Panel)))
                .border(1.dp, K7.Gold.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** ختم دائري ذهبي: قفل قبل الفتح، ومجلد بعده. */
@Composable
private fun WingSeal(locked: Boolean) {
    Box(
        Modifier.size(84.dp).clip(CircleShape)
            .background(Brush.radialGradient(listOf(K7.Gold.copy(alpha = 0.35f), Color.Transparent)))
            .border(2.dp, K7.Gold, CircleShape),
        Alignment.Center,
    ) {
        Icon(if (locked) Icons.Default.Lock else Icons.Default.Folder, null, tint = K7.Gold, modifier = Modifier.size(38.dp))
    }
}

@Composable
private fun WingThumb(chapterId: String, index: Int, current: Boolean) {
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, chapterId, index) {
        value = runCatching {
            val b = Repo.blob(wingPath(chapterId, index), permanent = true)
            b?.let { withContext(Dispatchers.Default) { Images.decode(it) } }?.asImageBitmap()
        }.getOrNull()
    }
    val b = bmp
    if (b != null) Image(b, null, Modifier.fillMaxSize().graphicsLayer(alpha = if (current) 1f else 0.6f), contentScale = ContentScale.Crop)
}

@Composable
private fun WingPage(chapterId: String, index: Int, onZoom: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, chapterId, index) {
        value = runCatching {
            val b = Repo.blob(wingPath(chapterId, index), permanent = true) // تُحفظ للقراءة دون إنترنت
            b?.let { withContext(Dispatchers.Default) { Images.decode(it) } }?.asImageBitmap()
        }.getOrNull()
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        val b = bmp
        if (b == null) CircularProgressIndicator(color = K7.Gold)
        else Image(
            b, null,
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                        onZoom(scale > 1f)
                    })
                }
                .pointerInput(scale > 1f) {
                    if (scale > 1f) detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale <= 1f) Offset.Zero else offset + pan
                        onZoom(scale > 1f)
                    }
                }
                .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
            contentScale = ContentScale.Fit,
        )
    }
}
