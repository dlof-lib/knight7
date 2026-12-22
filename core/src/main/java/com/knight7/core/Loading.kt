package com.knight7.core

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** مؤشر صغير لصفحات القارئ. */
@Composable
fun K7Loader(modifier: Modifier = Modifier, size: Dp = 96.dp) = K7LogoLoader(size, modifier, LoadStyle.ORBIT)

/** شاشة تحميل كاملة: الشعار يُرسم، وتظهر [slowText] إن طال الانتظار. */
@Composable
fun K7Loading(
    modifier: Modifier = Modifier,
    slowText: String = "الاتصال أبطأ من المعتاد. نعتذر عن الانتظار.",
    onRetry: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(5000); slow = true }
    Column(
        modifier.fillMaxSize().padding(32.dp),
        Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        K7LogoLoader(220.dp, style = LoadingChoice.style)
        LinearProgressIndicator(Modifier.width(160.dp), color = K7.Gold, trackColor = K7.PanelHigh)
        Text(if (slow) slowText else "جاري التحميل", color = K7.Muted, textAlign = TextAlign.Center)
        if (slow && onRetry != null) OutlinedButton(onClick = onRetry) { Text("إعادة المحاولة") }
        if (slow && onBack != null) TextButton(onClick = onBack) { Text("رجوع") }
    }
}

/** لمعان يعبر العنصر من اليمين إلى اليسار. */
@Composable
private fun shimmer(): Modifier {
    val sweep = rememberInfiniteTransition(label = "shimmer").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "sweep",
    )
    return Modifier.clip(RoundedCornerShape(10.dp)).background(K7.PanelHigh).drawBehind {
        val x = size.width * (2f - 3f * sweep.value)
        drawRect(
            Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.08f), Color.Transparent),
                startX = x - size.width, endX = x + size.width,
            )
        )
    }
}

/** هيكل قائمة الفصول: بطاقة كبيرة ثم بطاقات. */
@Composable
fun ChapterListSkeleton(modifier: Modifier = Modifier) {
    // تنبيه البطء يأتي من K7Pending
    val glow = shimmer()
    Column(modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(230.dp).then(glow))
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(76.dp, 100.dp).then(glow))
                Column(Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.fillMaxWidth(0.3f).height(14.dp).then(glow))
                    Box(Modifier.fillMaxWidth(0.7f).height(18.dp).then(glow))
                    Box(Modifier.fillMaxWidth().height(12.dp).then(glow))
                }
            }
        }
    }
}

/** هيكل شبكة البطاقات للأعمال والشخصيات. */
@Composable
fun GridSkeleton(modifier: Modifier = Modifier) {
    val glow = shimmer()
    Column(modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) { Box(Modifier.weight(1f).height(200.dp).then(glow)) }
            }
        }
    }
}

/** حلقة تقدم التنزيل وفي وسطها النسبة. */
@Composable
fun K7ProgressRing(progress: Float, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), label = "ring")
    Box(modifier.size(36.dp), Alignment.Center) {
        CircularProgressIndicator(
            progress = { shown }, modifier = Modifier.fillMaxSize(),
            color = K7.Gold, trackColor = K7.PanelHigh, strokeWidth = 3.dp,
        )
        Text("${(shown * 100).toInt()}", style = MaterialTheme.typography.labelSmall, color = K7.Paper)
    }
}
